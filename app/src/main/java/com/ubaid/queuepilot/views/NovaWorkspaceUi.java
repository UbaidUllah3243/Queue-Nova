package com.ubaid.queuepilot.views;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.RelativeSizeSpan;
import com.google.android.material.button.MaterialButton;
import android.view.*;
import android.widget.*;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatDelegate;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.offline.ConnectivityMonitor;
import com.ubaid.queuepilot.databinding.ItemDashboardCardBinding;
import com.ubaid.queuepilot.databinding.ItemNovaShortcutBinding;
import java.util.Locale;

/** Shared native XML components; controllers retain ownership of repository actions. */
public final class NovaWorkspaceUi {
    private NovaWorkspaceUi() {}
    public static void applyTheme(Context c) {
        int mode=c.getSharedPreferences("nova_appearance",0).getInt("mode",AppCompatDelegate.MODE_NIGHT_YES);
        AppCompatDelegate.setDefaultNightMode(mode);
    }
    public static void help(Context context, String role) {
        String instructions = "Customer".equals(role)
                ? "Add a vehicle in Garage. Choose a center and service in Services. Open Visits to track work or show your private pass to staff."
                : "Staff".equals(role)
                ? "Select an assigned service in Today. Call from Queues and verify arrival in Scan. Check Visits and Bays before starting work."
                : "Use Operations to review active work, Insights for reporting and Manage to configure the center and assignments.";
        // Material stacks the neutral action below a scrolling button strip at 200% text.
        // Put the check in the body so it remains reachable alongside a single fixed exit.
        ScrollView scroll = new ScrollView(context);
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(context, 24), dp(context, 8), dp(context, 24), dp(context, 12));
        scroll.addView(body);
        Button connection = new MaterialButton(context);
        connection.setText(R.string.workspace_connection);
        connection.setMinimumHeight(dp(context, 48));
        body.addView(connection, new LinearLayout.LayoutParams(-1, -2));
        TextView message = new TextView(context);
        message.setTextAppearance(androidx.appcompat.R.style.TextAppearance_AppCompat_Body1);
        message.setTextColor(color(context, R.color.nova_on_surface));
        message.setTextSize(15);
        message.setText(context.getString(R.string.workspace_help_body, instructions));
        body.addView(message);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(context).setTitle(role + " help")
                .setView(scroll).setPositiveButton("Done", null).show();
        connection.setOnClickListener(view -> {
            dialog.setTitle(R.string.workspace_recovery);
            String status = connectionMessage(context);
            message.setText(status);
            scroll.scrollTo(0, 0);
            connection.setText(R.string.workspace_recheck);
            connection.announceForAccessibility(status);
        });
    }

    private static String connectionMessage(Context context) {
        String status;
        switch (ConnectivityMonitor.current(context)) {
            case ONLINE: status = "Network connected. Individual services may still be unavailable."; break;
            case UNVALIDATED: status = "Network found. Internet access is unconfirmed."; break;
            case OFFLINE: status = "Offline. Reconnect to load current records."; break;
            default: status = "Network status unavailable. Check your device settings.";
        }
        return status + "\n\nIf loading fails, reconnect and refresh. If a change was interrupted, check the latest record before trying again."
                + "\n\nNo results? Clear filters and check the selected center. If access changed, sign in again or contact your center.";
    }

    public static void appearance(Context c) {
        int[] modes={AppCompatDelegate.MODE_NIGHT_YES,AppCompatDelegate.MODE_NIGHT_NO,AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM};
        int mode=c.getSharedPreferences("nova_appearance",0).getInt("mode",modes[0]);
        int selected=mode==modes[1]?1:mode==modes[2]?2:0;
        new MaterialAlertDialogBuilder(c).setTitle("Appearance").setSingleChoiceItems(new String[]{"Midnight","Platinum","System"},selected,(d,i)->{
            d.dismiss();c.getSharedPreferences("nova_appearance",0).edit().putInt("mode",modes[i]).apply();AppCompatDelegate.setDefaultNightMode(modes[i]);
        }).setNegativeButton("Cancel",null).show();
    }
    public static int icon(String label) {
        String s=label.toUpperCase(Locale.ROOT);
        if(s.equals("NOVA AI")||s.equals("AI"))return R.drawable.ic_nova_ai;
        if(s.contains("VISIT")||s.contains("APPOINTMENT"))return R.drawable.ic_nova_bookings;
        if(s.contains("TOKEN")||s.contains("QUEUE")||s.contains("PASS"))return R.drawable.ic_nova_ticket;
        if(s.contains("VEHICLE")||s.contains("GARAGE"))return R.drawable.ic_nova_car;
        if(s.contains("INBOX")||s.contains("READ")||s.contains("ALERT")||s.contains("NOTIFICATION"))return R.drawable.ic_dash_bell;
        if(s.contains("ANALYTIC")||s.contains("TODAY")||s.contains("REPORT"))return R.drawable.ic_nova_chart;
        if(s.contains("SECUR")||s.contains("ACCESS"))return R.drawable.ic_nova_shield;
        if(s.contains("PROFILE")||s.contains("TEAM")||s.contains("STAFF"))return R.drawable.ic_dash_person;
        if(s.contains("WORKSPACE")||s.contains("SESSION"))return R.drawable.ic_nova_switch;
        if(hasStatus(s,"COMPLETED","CONFIRMED"))return R.drawable.ic_nova_check;
        if(hasStatus(s,"WAITING","PAUSED","CALLED"))return R.drawable.ic_nova_clock;
        if(s.contains("ERROR")||s.contains("UNAVAILABLE"))return R.drawable.ic_nova_info;
        if(s.contains("BAY")||s.contains("SERVICE")||s.contains("REPAIR")||s.contains("MAINTENANCE")||s.contains("DIAGNOSTIC"))return R.drawable.ic_nova_wrench;
        return R.drawable.ic_nova_services;
    }
    private static int color(Context c,int res) { return ContextCompat.getColor(c,res); }
    private static int dp(Context c,int value) { return Math.round(value*c.getResources().getDisplayMetrics().density); }
    private static GradientDrawable rounded(Context c,int fill,int radius) {
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(c,radius));return d;
    }
    private static boolean hasStatus(String tag,String... states) {
        // Match complete status words, not substrings such as INACTIVE / ACTIVE.
        for(String state:states) if(tag.equals(state)||tag.endsWith("• "+state)||tag.startsWith(state+" •")||tag.startsWith(state+" VEHICLE"))return true;
        return false;
    }
    private static int[] tone(String tag) {
        if(hasStatus(tag,"CANCELLED","CLOSED","NO_SHOW","INACTIVE","ARCHIVED","REJECTED")||tag.contains("UNAVAILABLE")||tag.contains("ERROR"))return new int[]{R.color.nova_red_tile,R.color.nova_red};
        if(hasStatus(tag,"WAITING","PAUSED","PENDING","CALLED","CHECKED_IN","MAINTENANCE"))return new int[]{R.color.nova_amber_tile,R.color.nova_warn};
        if(hasStatus(tag,"COMPLETED","CONFIRMED","AVAILABLE","OPEN","ACTIVE"))return new int[]{R.color.nova_green_tile,R.color.nova_good};
        if(tag.contains("TOKEN")||tag.contains("VISIT")||tag.contains("APPOINTMENT")||tag.contains("GARAGE")||tag.contains("VEHICLE")||tag.startsWith("UNREAD")||hasStatus(tag,"SERVING","OCCUPIED"))return new int[]{R.color.nova_cyan_tile,R.color.nova_secondary};
        return new int[]{R.color.nova_tile_fill,R.color.nova_primary};
    }
    private static boolean isHero(String tag) { return tag.equals("ACTIVE TOKEN")||tag.equals("WELCOME")||tag.equals("OPERATIONS OVERVIEW"); }
    public static void style(ItemDashboardCardBinding b,String label,String title) {
        Context c=b.getRoot().getContext();String tag=label.toUpperCase(Locale.ROOT);
        boolean hero=isHero(tag);
        String lower=title.toLowerCase(Locale.ROOT);
        boolean pending=lower.startsWith("loading")||lower.startsWith("checking")||lower.startsWith("verifying");
        b.cardProgress.setVisibility(pending?View.VISIBLE:View.GONE);
        b.cardIcon.setImageResource(icon(label));
        int[] tone=tone(tag);int fill=color(c,tone[0]),ink=color(c,tone[1]);
        if(hero){fill=color(c,R.color.atelier_hero_secondary);ink=color(c,R.color.atelier_hero_live);}
        b.cardIcon.setBackground(rounded(c,fill,13));b.cardIcon.setImageTintList(ColorStateList.valueOf(ink));
        b.cardEyebrow.setBackground(rounded(c,fill,8));
        b.cardPanel.setBackground(hero?ContextCompat.getDrawable(c,R.drawable.bg_nova_hero):null);
        int padding=dp(c,14);b.cardPanel.setPadding(padding,padding,padding,padding);
        b.getRoot().setRadius(dp(c,hero?18:12));
        b.getRoot().setStrokeColor(hero?color(c,R.color.nova_hero_border):color(c,tag.startsWith("UNREAD")?R.color.nova_primary:R.color.nova_outline_variant));
        b.cardTitle.setTextColor(hero?color(c,R.color.nova_hero_text):color(c,R.color.nova_on_surface));
        b.cardBody.setTextColor(hero?color(c,R.color.nova_hero_muted):color(c,R.color.nova_on_surface_variant));
        b.cardEyebrow.setTextColor(ink);
        b.cardTitle.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(c, R.font.plus_jakarta_bold));
        androidx.core.view.ViewCompat.setAccessibilityHeading(b.cardTitle, true);
        if (tag.equals("ACTIVE TOKEN") || tag.contains("UNAVAILABLE"))
            b.cardBody.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        b.cardTitle.setTextSize(tag.equals("ACTIVE TOKEN")?34:hero?25:16);
        // Emphasize the actual published price and never introduce synthetic data.
        String body=b.cardBody.getText().toString();
        if(body.startsWith("PKR ")) {
            int end=body.indexOf(" • ");if(end<0)end=body.indexOf('\n');if(end<0)end=body.length();
            SpannableString styled=new SpannableString(body);
            styled.setSpan(new ForegroundColorSpan(color(c,R.color.nova_primary)),0,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new StyleSpan(Typeface.BOLD),0,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new RelativeSizeSpan(1.25f),0,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);b.cardBody.setText(styled);
        }
    }
    private static ColorStateList enabledColors(Context c,int enabled,int disabled) {
        return new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{disabled,enabled});
    }
    private static void actionStyle(MaterialButton button,boolean hero,boolean secondary) {
        Context c=button.getContext();String label=button.getText().toString().toLowerCase(Locale.ROOT);
        boolean danger=label.startsWith("cancel")||label.startsWith("archive")||label.startsWith("remove")||label.startsWith("delete")||label.startsWith("sign out")||label.startsWith("no-show")||label.startsWith("close queue");
        int background=hero?(secondary?color(c,R.color.atelier_hero_secondary):color(c,R.color.atelier_hero_action)):color(c,secondary?R.color.nova_surface_container:R.color.nova_button_fill);
        int foreground=hero?(secondary?Color.WHITE:color(c,R.color.atelier_hero_ink)):color(c,secondary?R.color.nova_on_surface:R.color.nova_button_ink);
        if(danger){background=color(c,R.color.nova_red_tile);foreground=color(c,R.color.nova_red);}
        button.setBackgroundTintList(enabledColors(c,background,color(c,R.color.nova_surface_highest)));
        button.setTextColor(enabledColors(c,foreground,color(c,R.color.nova_on_surface_variant)));
        button.setStrokeWidth(dp(c,secondary||danger?1:0));button.setStrokeColor(ColorStateList.valueOf(hero?color(c,R.color.atelier_hero_action):color(c,R.color.nova_outline)));
        button.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(c, R.font.plus_jakarta_semibold));
        button.setMinHeight(dp(c,48));button.setAllCaps(false);button.setSingleLine(false);
    }
    public static void primary(ItemDashboardCardBinding row) {
        actionStyle(row.cardAction,isHero(row.cardEyebrow.getText().toString().toUpperCase(Locale.ROOT)),false);
        arrangeActions(row);
    }
    private static void arrangeActions(ItemDashboardCardBinding row) {
        Context c=row.getRoot().getContext();LinearLayout group=(LinearLayout)row.cardAction.getParent();
        boolean both=row.cardAction.getVisibility()==View.VISIBLE&&row.cardActionSecondary.getVisibility()==View.VISIBLE;
        boolean stack=c.getResources().getConfiguration().screenWidthDp<360||c.getResources().getConfiguration().fontScale>1.2f;
        group.setOrientation(stack?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        for(View v:new View[]{row.cardActionSecondary,row.cardAction}){
            LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)v.getLayoutParams();p.width=both&&!stack?0:ViewGroup.LayoutParams.MATCH_PARENT;p.weight=both&&!stack?1:0;
            p.setMarginEnd(both&&!stack&&v==row.cardActionSecondary?dp(c,8):0);v.setLayoutParams(p);
        }
    }
    public static void section(LinearLayout parent,String title) {
        TextView v=(TextView)LayoutInflater.from(parent.getContext()).inflate(R.layout.item_nova_section,parent,false); v.setText(title);
        v.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(parent.getContext(), R.font.plus_jakarta_bold));
        androidx.core.view.ViewCompat.setAccessibilityHeading(v, true);
        parent.addView(v);
    }
    public static void shortcuts(LinearLayout parent,String[] labels,int[] icons,Runnable[] actions) {
        Context c=parent.getContext();boolean narrow=c.getResources().getConfiguration().screenWidthDp<360||c.getResources().getConfiguration().fontScale>1.2f;
        int columns=narrow?2:4;LinearLayout row=null;
        int[] fills={R.color.nova_tile_fill,R.color.nova_cyan_tile,R.color.nova_green_tile,R.color.nova_amber_tile};
        int[] inks={R.color.nova_primary,R.color.nova_secondary,R.color.nova_good,R.color.nova_warn};
        for(int i=0;i<labels.length;i++){
            if(i%columns==0){row=new LinearLayout(c);row.setOrientation(LinearLayout.HORIZONTAL);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            ItemNovaShortcutBinding b=ItemNovaShortcutBinding.inflate(LayoutInflater.from(c),row,false);
            b.shortcutTitle.setText(labels[i]);b.shortcutIcon.setImageResource(icons[i]);b.shortcutIcon.setBackground(rounded(c,color(c,fills[i%4]),11));b.shortcutIcon.setImageTintList(ColorStateList.valueOf(color(c,inks[i%4])));
            final Runnable action=actions[i];b.getRoot().setOnClickListener(v->action.run());row.addView(b.getRoot());
        }
    }
    public static LinearLayout metrics(LinearLayout parent,String[] labels,String[] values,int[] icons) {
        Context c=parent.getContext();
        boolean stack=c.getResources().getConfiguration().screenWidthDp<360||c.getResources().getConfiguration().fontScale>1.2f;
        LinearLayout row=new LinearLayout(c);row.setOrientation(stack?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<labels.length;i++){
            com.ubaid.queuepilot.databinding.ItemNovaMetricBinding b=com.ubaid.queuepilot.databinding.ItemNovaMetricBinding.inflate(LayoutInflater.from(parent.getContext()),row,false);
            b.metricTitle.setText(labels[i]);b.metricValue.setText(values[i]);b.metricIcon.setImageResource(icons[i]);
            if(stack){LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)b.getRoot().getLayoutParams();p.width=ViewGroup.LayoutParams.MATCH_PARENT;p.weight=0;b.getRoot().setLayoutParams(p);}
            row.addView(b.getRoot());
        }
        return row;
    }
    public static void metricValue(LinearLayout row,int index,String value) { ((TextView)row.getChildAt(index).findViewById(R.id.metricValue)).setText(value); }
    public static void filters(LinearLayout parent,String[] labels,String selected,java.util.function.Consumer<String> onChoice) {
        HorizontalScrollView scroll=new HorizontalScrollView(parent.getContext());scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row=new LinearLayout(parent.getContext());row.setOrientation(LinearLayout.HORIZONTAL);scroll.addView(row,new android.widget.FrameLayout.LayoutParams(-2,-2));parent.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        for(String label:labels){com.google.android.material.chip.Chip chip=(com.google.android.material.chip.Chip)LayoutInflater.from(parent.getContext()).inflate(R.layout.item_nova_filter,row,false);chip.setText(label);chip.setCheckable(true);chip.setEnsureMinTouchTargetSize(true);chip.setChecked(label.equals(selected));chip.setOnClickListener(v->{
            for(int i=0;i<row.getChildCount();i++) ((com.google.android.material.chip.Chip)row.getChildAt(i)).setChecked(row.getChildAt(i)==chip);
            onChoice.accept(label);
        });row.addView(chip);}
    }
    public static void profile(LinearLayout parent,String name,String details){
        com.ubaid.queuepilot.databinding.ItemNovaProfileBinding b=com.ubaid.queuepilot.databinding.ItemNovaProfileBinding.inflate(LayoutInflater.from(parent.getContext()),parent,false);
        b.profileName.setText(name);b.profileDetail.setText(details);StringBuilder initials=new StringBuilder();for(String part:name.trim().split("\\s+")){if(!part.isEmpty()&&initials.length()<2)initials.append(part.substring(0,1).toUpperCase(Locale.ROOT));}b.profileAvatar.setText(initials.length()==0?"QN":initials.toString());parent.addView(b.getRoot());
    }
    public static void setting(LinearLayout parent,String title,String body,int icon,Runnable action){
        com.ubaid.queuepilot.databinding.ItemNovaSettingBinding b=com.ubaid.queuepilot.databinding.ItemNovaSettingBinding.inflate(LayoutInflater.from(parent.getContext()),parent,false);
        b.settingTitle.setText(title);b.settingBody.setText(body);b.settingIcon.setImageResource(icon);b.getRoot().setOnClickListener(v->action.run());parent.addView(b.getRoot());
    }
    public static void secondary(ItemDashboardCardBinding row,String label,Runnable action){
        row.cardActionSecondary.setText(label);row.cardActionSecondary.setVisibility(View.VISIBLE);row.cardActionSecondary.setOnClickListener(v->action.run());
        actionStyle(row.cardActionSecondary,isHero(row.cardEyebrow.getText().toString().toUpperCase(Locale.ROOT)),true);
        arrangeActions(row);
    }
}
