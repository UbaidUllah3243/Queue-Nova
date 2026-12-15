package com.ubaid.queuepilot.fragments.shared;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.ubaid.queuepilot.databinding.ItemDashboardCardBinding;
import com.ubaid.queuepilot.models.NotificationModel;
import com.ubaid.queuepilot.notifications.NovaAlerts;
import com.ubaid.queuepilot.repositories.NotificationRepository;
import com.ubaid.queuepilot.views.NovaWorkspaceUi;
import java.text.DateFormat;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Shared inbox. Dismissal is device-local; Firestore only permits marking owned records read. */
public final class SharedInbox {
    private SharedInbox() {}
    private static final class Entry {
        final String id,title,body; final long time; final boolean device,read;
        Entry(String id,String title,String body,long time,boolean device,boolean read){this.id=id;this.title=title;this.body=body;this.time=time;this.device=device;this.read=read;}
        String key(){return (device?"device:":"cloud:")+id;}
        boolean actionable(){return id!=null&&!id.isEmpty();}
    }
    private static String text(String s,String fallback){return s==null||s.trim().isEmpty()?fallback:s;}
    private static String scope(String uid){return "hidden_"+uid;}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("nova_inbox_visibility",Context.MODE_PRIVATE);}
    private static Set<String> hidden(Context c,String uid){return new HashSet<>(prefs(c).getStringSet(scope(uid),Collections.emptySet()));}
    private static void hide(Context c,String uid,List<Entry> entries){Set<String> keys=hidden(c,uid);for(Entry e:entries)if(e.actionable())keys.add(e.key());prefs(c).edit().putStringSet(scope(uid),keys).apply();}
    private static List<Entry> rows(Context c,String uid,List<NotificationModel> cloud,boolean local){
        Set<String> hidden=hidden(c,uid);List<Entry> result=new ArrayList<>();
        if(cloud!=null)for(NotificationModel n:cloud){if(n==null||!uid.equals(n.getUserId()))continue;Entry e=new Entry(n.getNotificationId(),text(n.getTitle(),"Notification"),text(n.getMessage(),""),n.getCreatedAt()==null?0:n.getCreatedAt().toDate().getTime(),false,Boolean.TRUE.equals(n.getIsRead()));if(!e.actionable()||!hidden.contains(e.key()))result.add(e);}
        if(local)for(NovaAlerts.Entry n:NovaAlerts.entries(c,uid)){Entry e=new Entry(n.key,n.title,"Service alert on this device",n.time,true,n.read);if(!hidden.contains(e.key()))result.add(e);}
        result.sort((a,b)->Long.compare(b.time,a.time));return result;
    }
    private static void badge(View bell,TextView badge,List<Entry> rows,boolean complete){
        int unread=0;for(Entry e:rows)if(!e.read)unread++;
        badge.setText(unread>99?"99+":String.valueOf(unread));badge.setVisibility(unread>0?View.VISIBLE:View.GONE);
        bell.setContentDescription("Notifications, "+unread+" unread in loaded inbox"+(complete?"":"; older or unavailable records not counted"));
    }
    public static void refreshBadge(Fragment owner,String uid,NotificationRepository repo,boolean local,BooleanSupplier valid,View bell,TextView badge){
        if(!valid.getAsBoolean())return;
        badge.setVisibility(View.GONE);bell.setContentDescription("Notifications");
        repo.listMyNotifications().addOnCompleteListener(t->{if(!valid.getAsBoolean())return;
            if(t.isSuccessful()&&t.getResult()!=null&&t.getResult().isSuccess()){
                List<NotificationModel> cloud=t.getResult().getData();badge(bell,badge,rows(owner.requireContext(),uid,cloud,local),cloud.size()<50);
            }else{badge(bell,badge,rows(owner.requireContext(),uid,null,local),false);}
        });
    }
    public static void show(Fragment owner,LinearLayout parent,String uid,NotificationRepository repo,boolean local,String filter,Consumer<String> setFilter,BooleanSupplier valid,View bell,TextView badge){
        LinearLayout region=new LinearLayout(parent.getContext());region.setOrientation(LinearLayout.VERTICAL);parent.addView(region,new LinearLayout.LayoutParams(-1,-2));
        new SharedInbox.Session(owner,region,uid,repo,local,filter,setFilter,valid,bell,badge).load();
    }
    private static final class Session {
        final Fragment owner; final LinearLayout region; final String uid; final NotificationRepository repo; final boolean local; final Consumer<String> setFilter; final BooleanSupplier valid; final View bell;final TextView badge;
        String filter; List<NotificationModel> cloud=Collections.emptyList(); boolean failed,busy;
        Session(Fragment owner,LinearLayout region,String uid,NotificationRepository repo,boolean local,String filter,Consumer<String> setFilter,BooleanSupplier valid,View bell,TextView badge){this.owner=owner;this.region=region;this.uid=uid;this.repo=repo;this.local=local;this.filter=filter;this.setFilter=setFilter;this.valid=valid;this.bell=bell;this.badge=badge;}
        boolean active(){return valid.getAsBoolean();}
        Context context(){return region.getContext();}
        ItemDashboardCardBinding card(String tag,String title,String body){ItemDashboardCardBinding b=ItemDashboardCardBinding.inflate(owner.getLayoutInflater(),region,false);b.cardEyebrow.setText(tag);b.cardTitle.setText(title);b.cardBody.setText(body);NovaWorkspaceUi.style(b,tag,title);region.addView(b.getRoot());return b;}
        void action(ItemDashboardCardBinding b,String label,Runnable r){b.cardAction.setText(label);b.cardAction.setVisibility(View.VISIBLE);b.cardAction.setOnClickListener(v->{if(active()&&!busy)r.run();});NovaWorkspaceUi.primary(b);}
        void load(){if(!active())return;busy=true;region.removeAllViews();card("INBOX","Loading notifications…","Checking your latest messages.");repo.listMyNotifications().addOnCompleteListener(t->{if(!active())return;busy=false;failed=!t.isSuccessful()||t.getResult()==null||!t.getResult().isSuccess();cloud=failed?Collections.emptyList():t.getResult().getData();render();});}
        void render(){if(!active())return;region.removeAllViews();List<Entry> all=rows(context(),uid,cloud,local);badge(bell,badge,all,!failed&&cloud.size()<50);
            int unread=0;List<Entry> read=new ArrayList<>(),unseen=new ArrayList<>();for(Entry e:all){if(e.read){if(e.actionable())read.add(e);}else{unread++;if(e.actionable())unseen.add(e);}}
            NovaWorkspaceUi.section(region,"Inbox · "+unread+" unread"+((failed||cloud.size()>=50)?" in loaded messages":""));
            NovaWorkspaceUi.filters(region,new String[]{"All","Unread","Read"},filter,value->{if(active()&&!busy){filter=value;setFilter.accept(value);render();}});
            if(failed){ItemDashboardCardBinding error=card("INBOX","Cloud inbox unavailable","Check your connection. Device alerts may still be visible.");action(error,"Retry",this::load);}
            if(!read.isEmpty()||!unseen.isEmpty()){
                ItemDashboardCardBinding tools=card("INBOX","Manage messages","Removal only hides messages on this device. Server records remain unchanged.");
                if(!unseen.isEmpty())action(tools,"Mark loaded as read",()->mark(unseen));
                if(!read.isEmpty()){if(unseen.isEmpty())action(tools,"Remove read",()->confirmHide(read));else NovaWorkspaceUi.secondary(tools,"Remove read",()->{if(active()&&!busy)confirmHide(read);});}
            }
            Calendar today=Calendar.getInstance();boolean todayAdded=false,earlierAdded=false,any=false;
            for(Entry e:all){if(("Unread".equals(filter)&&e.read)||("Read".equals(filter)&&!e.read))continue;any=true;
                Calendar date=Calendar.getInstance();date.setTimeInMillis(e.time);boolean isToday=e.time>0&&date.get(Calendar.YEAR)==today.get(Calendar.YEAR)&&date.get(Calendar.DAY_OF_YEAR)==today.get(Calendar.DAY_OF_YEAR);
                if(isToday&&!todayAdded){NovaWorkspaceUi.section(region,"Today");todayAdded=true;}else if(!isToday&&!earlierAdded){NovaWorkspaceUi.section(region,"Earlier");earlierAdded=true;}
                String body=e.body+(e.body.isEmpty()?"":"\n")+(e.time>0?DateFormat.getDateTimeInstance().format(new Date(e.time)):"Date unavailable");
                ItemDashboardCardBinding b=card((e.read?"READ":"UNREAD")+(e.device?" • DEVICE":""),e.title,body);
                if(e.actionable()){if(!e.read){action(b,"Mark as read",()->mark(Collections.singletonList(e)));NovaWorkspaceUi.secondary(b,"Remove",()->{if(active()&&!busy)confirmHide(Collections.singletonList(e));});}else action(b,"Remove",()->confirmHide(Collections.singletonList(e)));}
            }
            if(!any)card("INBOX",failed?"No matching loaded messages":"You're all caught up", "No messages match this filter.");
            if(cloud.size()==50)card("INBOX","Latest 50 cloud messages","Older cloud messages are not included in this view or unread count.");
        }
        void confirmHide(List<Entry> entries){new MaterialAlertDialogBuilder(context()).setTitle(entries.size()==1?"Remove message?":"Remove read messages?").setMessage("Hide "+entries.size()+" message(s) from this device only? Cloud records are not deleted.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{if(active()&&!busy){hide(context(),uid,entries);render();}}).show();}
        void mark(List<Entry> entries){if(!active()||busy)return;List<String> ids=new ArrayList<>();for(Entry e:entries)if(!e.device)ids.add(e.id);
            if(ids.isEmpty()){for(Entry e:entries)NovaAlerts.markRead(context(),uid,e.id);render();return;}
            busy=true;region.removeAllViews();card("INBOX","Updating notifications…","Confirming changes with the server.");
            repo.markAllRead(ids).addOnCompleteListener(t->{if(!active())return;busy=false;
                if(t.isSuccessful()&&t.getResult()!=null&&t.getResult().isSuccess()){for(Entry e:entries)if(e.device)NovaAlerts.markRead(context(),uid,e.id);load();}
                else{render();Snackbar.make(region,"Could not mark messages read. Try again.",Snackbar.LENGTH_LONG).show();}
            });
        }
    }
}
