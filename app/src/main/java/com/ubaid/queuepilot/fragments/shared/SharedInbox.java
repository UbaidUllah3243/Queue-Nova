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
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.models.AppointmentModel;
import com.ubaid.queuepilot.models.TokenModel;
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
        RecordFeed.Page<NotificationModel> page;
        private static final int VISIBLE_MESSAGES = 8;
        private int offset;
        String filter; List<NotificationModel> cloud=new ArrayList<>(); boolean failed,busy;
        Session(Fragment owner,LinearLayout region,String uid,NotificationRepository repo,boolean local,String filter,Consumer<String> setFilter,BooleanSupplier valid,View bell,TextView badge){this.owner=owner;this.region=region;this.uid=uid;this.repo=repo;this.local=local;this.filter=filter;this.setFilter=setFilter;this.valid=valid;this.bell=bell;this.badge=badge;}
        boolean active(){return valid.getAsBoolean();}
        Context context(){return region.getContext();}
        ItemDashboardCardBinding card(String tag,String title,String body){ItemDashboardCardBinding b=ItemDashboardCardBinding.inflate(owner.getLayoutInflater(),region,false);b.cardEyebrow.setText(tag);b.cardTitle.setText(title);b.cardBody.setText(body);NovaWorkspaceUi.style(b,tag,title);region.addView(b.getRoot());return b;}
        void action(ItemDashboardCardBinding b,String label,Runnable r){b.cardAction.setText(label);b.cardAction.setVisibility(View.VISIBLE);b.cardAction.setOnClickListener(v->{if(active()&&!busy)r.run();});NovaWorkspaceUi.primary(b);}
        void load() {
            if (!active()) return;
            busy = true;
            region.removeAllViews();
            card("INBOX", "Loading notifications…", "Checking your latest messages.");
            RecordFeed.inbox().first().addOnCompleteListener(done -> {
                if (!active()) return;
                busy = false;
                failed = !done.isSuccessful() || !done.getResult().isSuccess();
                page = failed ? null : done.getResult().getData();
                cloud.clear();
                if (page != null) cloud.addAll(page.items);
                render();
            });
        }

        boolean more() { return page != null && page.mayHaveMore(); }

        void next() {
            if (!active() || !more() || busy) return;
            busy = true;
            page.next().addOnCompleteListener(done -> {
                if (!active()) return;
                busy = false;
                if (!done.isSuccessful() || !done.getResult().isSuccess()) {
                    Snackbar.make(region, "Older messages unavailable. Retry when connected.", Snackbar.LENGTH_LONG).show();
                    return;
                }
                page = done.getResult().getData();
                cloud.addAll(page.items);
                render();
            });
        }

        void linked(NotificationModel link) {
            if (!active() || !uid.equals(link.getUserId())) return;
            String id = link.getRecordId();
            if (!com.ubaid.queuepilot.notifications.AlertPolicy.linked(uid, link.getUserId(),
                    link.getEventId(), link.getNotificationId(), link.getRecordType(),
                    link.getOrganizationId(), id, link.getReferenceId())) {
                unavailable();
                return;
            }
            busy = true;
            if ("TOKEN".equals(link.getRecordType())) {
                new TokenRepository().getToken(id).addOnCompleteListener(done -> {
                    if (!active()) return;
                    busy = false;
                    TokenModel token = done.isSuccessful() ? done.getResult().getData() : null;
                    if (token == null || !uid.equals(token.getUserId()) || !id.equals(token.getTokenId())
                            || !link.getOrganizationId().equals(token.getOrganizationId())) { unavailable(); return; }
                    details(link, token.getTokenNumber(), token.getStatus(), token.getVehicleLabel());
                });
            } else if ("VISIT".equals(link.getRecordType())) {
                new AppointmentRepository().getAppointment(id).addOnCompleteListener(done -> {
                    if (!active()) return;
                    busy = false;
                    AppointmentModel visit = done.isSuccessful() ? done.getResult().getData() : null;
                    if (visit == null || !uid.equals(visit.getUserId()) || !id.equals(visit.getAppointmentId())
                            || !link.getOrganizationId().equals(visit.getOrganizationId())) { unavailable(); return; }
                    String time = visit.getStartTime() == null ? "Appointment" :
                            DateFormat.getDateTimeInstance().format(visit.getStartTime().toDate());
                    details(link, time, visit.getStatus(), visit.getVehicleLabel());
                });
            } else {
                busy = false;
                unavailable();
            }
        }

        void details(NotificationModel notification, String title, String state, String vehicle) {
            androidx.appcompat.app.AlertDialog details = new MaterialAlertDialogBuilder(context())
                    .setTitle(text(title, "Service record"))
                    .setMessage(text(notification.getTitle(), "Service") + "\n" + text(vehicle, "Vehicle unavailable")
                            + "\nCurrent status · " + text(state, "Unavailable"))
                    .setPositiveButton("Close", null).show();
            // Logout or a revoked workspace can detach this region while the dialog has focus.
            View.OnAttachStateChangeListener guard = new View.OnAttachStateChangeListener() {
                @Override public void onViewDetachedFromWindow(View view) { details.dismiss(); }
                @Override public void onViewAttachedToWindow(View view) { }
            };
            region.addOnAttachStateChangeListener(guard);
            details.setOnDismissListener(ignored -> region.removeOnAttachStateChangeListener(guard));
        }

        void unavailable() {
            Snackbar.make(region, "Record unavailable. Check your access and connection.", Snackbar.LENGTH_LONG).show();
        }
        void render(){if(!active())return;region.removeAllViews();List<Entry> all=rows(context(),uid,cloud,local);badge(bell,badge,all,!failed&&!more());
            int unread=0;List<Entry> read=new ArrayList<>(),unseen=new ArrayList<>();for(Entry e:all){if(e.read){if(e.actionable())read.add(e);}else{unread++;if(e.actionable())unseen.add(e);}}
            NovaWorkspaceUi.section(region,"Inbox · "+unread+" unread"+((failed||more())?" in loaded messages":""));
            NovaWorkspaceUi.filters(region,new String[]{"All","Unread","Read"},filter,value->{if(active()&&!busy){filter=value;offset=0;setFilter.accept(value);render();}});
            if(failed){ItemDashboardCardBinding error=card("INBOX","Cloud inbox unavailable","Check your connection. Device alerts may still be visible.");action(error,"Retry",this::load);}
            if(!read.isEmpty()||!unseen.isEmpty()){
                ItemDashboardCardBinding tools=card("INBOX","Manage messages","Removal only hides messages on this device. Server records remain unchanged.");
                if(!unseen.isEmpty())action(tools,unseen.size()>50?"Mark first 50 as read":"Mark loaded as read",()->mark(unseen.subList(0,Math.min(50,unseen.size()))));
                if(!read.isEmpty()){if(unseen.isEmpty())action(tools,"Remove read",()->confirmHide(read));else NovaWorkspaceUi.secondary(tools,"Remove read",()->{if(active()&&!busy)confirmHide(read);});}
            }
            Calendar today=Calendar.getInstance();boolean todayAdded=false,earlierAdded=false,any=false;
            Map<String, NotificationModel> links = new HashMap<>();
            for (NotificationModel n : cloud) if (uid.equals(n.getUserId())) links.put(n.getNotificationId(), n);
            List<Entry> matching = new ArrayList<>();
            for (Entry entry : all) {
                if (("Unread".equals(filter) && entry.read) || ("Read".equals(filter) && !entry.read)) continue;
                matching.add(entry);
            }
            // Keep the badge and bulk actions scoped to loaded messages, but inflate only one slice.
            offset = Math.min(offset, Math.max(0, matching.size() - 1) / VISIBLE_MESSAGES * VISIBLE_MESSAGES);
            int end = Math.min(matching.size(), offset + VISIBLE_MESSAGES);
            if (matching.size() > VISIBLE_MESSAGES)
                NovaWorkspaceUi.section(region, "Messages " + (offset + 1) + "–" + end + " of " + matching.size() + " loaded");
            if (offset > 0) action(card("INBOX", "More recent messages", "Return to the previous group."),
                    "Newer messages", () -> move(-VISIBLE_MESSAGES));
            for(Entry e:matching.subList(offset, end)){any=true;
                Calendar date=Calendar.getInstance();date.setTimeInMillis(e.time);boolean isToday=e.time>0&&date.get(Calendar.YEAR)==today.get(Calendar.YEAR)&&date.get(Calendar.DAY_OF_YEAR)==today.get(Calendar.DAY_OF_YEAR);
                if(isToday&&!todayAdded){NovaWorkspaceUi.section(region,"Today");todayAdded=true;}else if(!isToday&&!earlierAdded){NovaWorkspaceUi.section(region,"Earlier");earlierAdded=true;}
                String body=e.body+(e.body.isEmpty()?"":"\n")+(e.time>0?DateFormat.getDateTimeInstance().format(new Date(e.time)):"Date unavailable");
                ItemDashboardCardBinding b=card((e.read?"READ":"UNREAD")+(e.device?" • DEVICE":""),e.title,body);
                NotificationModel link = e.device ? null : links.get(e.id);
                if (link != null && link.getRecordId() != null) {
                    action(b, "View record", () -> linked(link));
                    NovaWorkspaceUi.secondary(b, e.read ? "Remove" : "Mark as read", () -> {
                        if (!active() || busy) return;
                        if (e.read) confirmHide(Collections.singletonList(e)); else mark(Collections.singletonList(e));
                    });
                } else if(e.actionable()){if(!e.read){action(b,"Mark as read",()->mark(Collections.singletonList(e)));NovaWorkspaceUi.secondary(b,"Remove",()->{if(active()&&!busy)confirmHide(Collections.singletonList(e));});}else action(b,"Remove",()->confirmHide(Collections.singletonList(e)));}
            }
            if(!any)card("INBOX",failed?"No matching loaded messages":"You're all caught up", "No messages match this filter.");
            if (end < matching.size()) action(card("INBOX", "Earlier messages", "Show the next group."),
                    "Older messages", () -> move(VISIBLE_MESSAGES));
            else if (more()) action(card("INBOX", "Older updates", "Unread count covers loaded messages."),
                    "Load more", this::next);
        }
        private void move(int delta) {
            offset = Math.max(0, offset + delta);
            render();
            region.post(() -> {
                if (active()) region.requestRectangleOnScreen(new android.graphics.Rect(0, 0, 1, 1), true);
            });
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
