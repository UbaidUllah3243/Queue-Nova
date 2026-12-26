package com.ubaid.queuepilot.fragments.customer;

import android.text.Editable;
import com.ubaid.queuepilot.notifications.NovaAlerts;
import android.os.Handler;
import android.os.Looper;
import android.text.TextWatcher;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.views.NovaWorkspaceUi;
import com.ubaid.queuepilot.databinding.LayoutCustomerWorkspaceBinding;
import com.ubaid.queuepilot.databinding.ItemDashboardCardBinding;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.CustomerDashboardPolicy;
import com.ubaid.queuepilot.utils.GaragePolicy;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import androidx.appcompat.app.AlertDialog;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** UI owned by LoginFragment's view lifecycle. No account data persisted here. */
public final class CustomerDashboardController {
    private enum Page { HOME, SERVICES, BOOKINGS, AI, VEHICLES, NOTIFICATIONS, PROFILE, HISTORY, MORE }
    private final Fragment owner;
    private final FrameLayout host;
    private final LayoutCustomerWorkspaceBinding ui;
    private final String uid, name;
    private com.ubaid.queuepilot.fragments.shared.NovaPassDialogs passes;
    private final Runnable editProfile, signOut, recheck;
    private final OrganizationRepository organizations = new OrganizationRepository();
    private final ServiceRepository services = new ServiceRepository();
    private final VehicleRepository vehicles = new VehicleRepository();
    private final TokenRepository tokens = new TokenRepository();
    private final AppointmentRepository appointments = new AppointmentRepository();
    private final NotificationRepository notifications = new NotificationRepository();
    private final ServiceRecordRepository records = new ServiceRecordRepository();
    private final QueueRepository queues = new QueueRepository();
    private Page page = Page.HOME;
    private Page lastPrimary=Page.HOME;
    private boolean syncingNav, imeVisible;
    private Page aiPrevious=Page.HOME;
    private boolean restoringPage;
    private String orgId, orgName, historyVehicleId;
    private boolean closed, suppressSearch;
    private final Handler alertHandler=new Handler(Looper.getMainLooper());
    private final Runnable alertPoll=new Runnable(){@Override public void run(){
        if(closed)return;
        if(owner.isAdded() && owner.getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) && valid(generation)) NovaAlerts.refresh(owner.requireContext(),uid);
        alertHandler.postDelayed(this,120000L);
    }};
    private int generation;
    private List<OrganizationModel> organizationRows = new ArrayList<>();
    private List<ServiceModel> serviceRows = new ArrayList<>();
    private boolean catalogLoaded;
    private String categoryFilter="All";
    private boolean visitTab;
    private String catalogMode="All";
    private boolean historyPicker;
    private final GarageEditor garageEditor;
    private final QueueCustomerDialogs queueDialogs;
    private final CustomerAppointmentDialogs appointmentDialogs;
    private AlertDialog garageActions;
    private AlertDialog feedbackDialog;
    private com.google.firebase.firestore.ListenerRegistration homeTokens;
    private boolean homeNeedsResume;
    private final androidx.lifecycle.DefaultLifecycleObserver homeLifecycle=new androidx.lifecycle.DefaultLifecycleObserver(){
        @Override public void onStop(androidx.lifecycle.LifecycleOwner ignored){
            if(page==Page.HOME){homeNeedsResume=true;stopHomeTokens();}
        }
        @Override public void onStart(androidx.lifecycle.LifecycleOwner ignored){
            if(homeNeedsResume && page==Page.HOME && valid(generation)){homeNeedsResume=false;open(Page.HOME);}
        }
    };
    private void stopHomeTokens(){if(homeTokens!=null){homeTokens.remove();homeTokens=null;}}

    private View historyView;
    private final FeedbackRepository feedback=new FeedbackRepository();
    private List<VehicleModel> vehicleRows = new ArrayList<>();
    private boolean garageLoaded;

    public CustomerDashboardController(Fragment owner, FrameLayout host, String name,
                                       Runnable editProfile, Runnable signOut, Runnable recheck) {
        this.owner = owner; this.host = host; this.name = CustomerDashboardPolicy.name(name);
        this.uid = FirebaseManager.getInstance().getCurrentUserId();
        garageEditor = new GarageEditor(owner, vehicles, uid);
        queueDialogs = new QueueCustomerDialogs(owner,uid);
        appointmentDialogs = new CustomerAppointmentDialogs(owner,uid);
        this.editProfile = editProfile; this.signOut = signOut; this.recheck = recheck;
        ui = LayoutCustomerWorkspaceBinding.inflate(owner.getLayoutInflater(), host, false);
        host.addView(ui.getRoot());
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(ui.dashNav, (v, insets) -> {
            v.setPadding(0, 0, 0, 0);
            return androidx.core.view.WindowInsetsCompat.CONSUMED;
        });
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(ui.getRoot(), (v, insets) -> {
            boolean open = insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
                    || insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom > 0;
            if (open != imeVisible) {
                imeVisible = open;
                updateNavVisibility(page);
                if (open && page == Page.AI) ui.dashScroll.post(() -> ui.dashScroll.fullScroll(View.FOCUS_DOWN));
            }
            return insets;
        });
        androidx.core.view.ViewCompat.requestApplyInsets(ui.getRoot());
        ui.dashNav.setOnItemSelectedListener(item -> {
            if(syncingNav)return true;
            int id = item.getItemId();
            if (id == R.id.dash_home) open(Page.HOME);
            else if (id == R.id.dash_services) { catalogMode="All"; open(Page.SERVICES); }
            else if (id == R.id.dash_ai) open(Page.AI);
            else if (id == R.id.dash_bookings) open(Page.BOOKINGS);
            else if (id == R.id.dash_more) open(Page.MORE);
            else return false;
            return true;
        });
        ui.dashTheme.setOnClickListener(v -> NovaWorkspaceUi.appearance(owner.requireContext()));
        ui.dashNav.setItemIconTintList(null);
        ui.dashNav.getMenu().findItem(R.id.dash_ai).setVisible(com.ubaid.queuepilot.constants.NovaFeatures.AI_READY);
        boolean night=(owner.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        ui.dashTheme.setImageResource(night?R.drawable.ic_v2_sun:R.drawable.ic_v2_moon);
        ui.dashBack.setOnClickListener(v -> handleBack());
        ui.dashNav.setOnItemReselectedListener(item -> {
            if(syncingNav)return;
            int id = item.getItemId();
            if (id == R.id.dash_home) open(Page.HOME);
            else if (id == R.id.dash_services) { catalogMode="All"; open(Page.SERVICES); }
            else if (id == R.id.dash_ai) open(Page.AI);
            else if (id == R.id.dash_bookings) open(Page.BOOKINGS);
            else if (id == R.id.dash_more) open(Page.MORE);
        });
        ui.dashProfile.setOnClickListener(v -> open(Page.PROFILE));
        ui.dashNotifications.setOnClickListener(v -> open(Page.NOTIFICATIONS));
        ui.dashRefresh.setOnClickListener(v -> {
            if (page == Page.PROFILE) recheck.run(); else open(page);
        });
        ui.dashSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!suppressSearch && page == Page.SERVICES && catalogLoaded && valid(generation)) renderCatalog();
                if (!suppressSearch && page == Page.VEHICLES && garageLoaded && valid(generation)) renderGarage();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        owner.getViewLifecycleOwner().getLifecycle().addObserver(homeLifecycle);
        open(Page.HOME);
        if(NovaAlerts.enabled(owner.requireContext(),uid))NovaAlerts.enable(owner.requireContext(),uid);
        alertHandler.post(alertPoll);
    }
    public android.os.Bundle snapshot() {
        android.os.Bundle b=new android.os.Bundle();b.putString("uid",uid);b.putString("role","customer");b.putString("page",page.name());b.putString("last",lastPrimary.name());b.putString("aiPrevious",aiPrevious.name());b.putString("orgId",orgId);b.putString("orgName",orgName);b.putString("historyVehicleId",historyVehicleId);b.putBoolean("visitTab",visitTab);b.putString("catalogMode",catalogMode);b.putBoolean("historyPicker",historyPicker);return b;
    }
    public void restore(android.os.Bundle b) {
        if(b==null || uid==null || !uid.equals(b.getString("uid")) || !"customer".equals(b.getString("role")))return;
        try { orgId=b.getString("orgId");orgName=b.getString("orgName");historyVehicleId=b.getString("historyVehicleId");visitTab=b.getBoolean("visitTab",false);catalogMode=b.getString("catalogMode","All");historyPicker=b.getBoolean("historyPicker",false); lastPrimary=Page.valueOf(b.getString("last","HOME"));aiPrevious=Page.valueOf(b.getString("aiPrevious","HOME"));restoringPage=true; try { open(Page.valueOf(b.getString("page","HOME"))); } finally { restoringPage=false; } } catch(IllegalArgumentException e) { open(Page.HOME); }
    }
    public void close() {
        if(passes!=null)passes.close();
        if(feedbackDialog!=null)feedbackDialog.dismiss();
        closed = true; generation++; stopHomeTokens(); owner.getViewLifecycleOwner().getLifecycle().removeObserver(homeLifecycle); alertHandler.removeCallbacks(alertPoll);
        queueDialogs.close(); appointmentDialogs.close(); garageEditor.close(); if(garageActions!=null)garageActions.dismiss(); vehicleRows.clear();
        organizationRows.clear(); serviceRows.clear();
        host.removeAllViews();
    }
    private boolean valid(int request) {
        return !closed && request == generation && uid != null && owner.isAdded()
                && owner.getView() != null && Objects.equals(uid, FirebaseManager.getInstance().getCurrentUserId());
    }
    private void go(int id, Page target) {
        open(target);
    }
    public boolean handleBack() {
        if (page == Page.HOME) return false;
        if (page == Page.AI) { open(aiPrevious == Page.AI ? Page.HOME : aiPrevious); return true; }
        if (page == Page.MORE) { open(Page.HOME); return true; }
        if (page == Page.PROFILE || page == Page.NOTIFICATIONS || page == Page.VEHICLES) { open(lastPrimary); return true; }

        if (page == Page.HISTORY) { open(Page.VEHICLES); return true; }
        if (page == Page.SERVICES && orgId != null) { orgId = null; orgName = null; categoryFilter="All"; open(Page.SERVICES); return true; }
        go(R.id.dash_home, Page.HOME); return true;
    }
    private void open(Page requested) {
        final Page next = requested == Page.AI && !com.ubaid.queuepilot.constants.NovaFeatures.AI_READY ? Page.HOME : requested;
        if(passes!=null)passes.close();
        stopHomeTokens();homeNeedsResume=false;
        if (closed) return;
        if (!valid(generation)) { recheck.run(); return; }
        queueDialogs.close(); appointmentDialogs.close(); garageEditor.close(); if(garageActions!=null)garageActions.dismiss();
        if(next==Page.AI && page!=Page.AI && !restoringPage) aiPrevious=page;
        boolean primary = next == Page.HOME || next == Page.SERVICES || next == Page.AI || next == Page.BOOKINGS || next == Page.MORE;
        if(primary) { if(next!=Page.AI) lastPrimary=next; int id=ui.dashNav.getSelectedItemId(); switch(next){case HOME: id=R.id.dash_home;break;case SERVICES: id=R.id.dash_services;break;case AI: id=R.id.dash_ai;break;case BOOKINGS: id=R.id.dash_bookings;break;case MORE: id=R.id.dash_more;break;default:break;} syncingNav=true; try { if(ui.dashNav.getSelectedItemId()!=id)ui.dashNav.setSelectedItemId(id); } finally { syncingNav=false; } }
        page = next;
        updateNavVisibility(next);
        ui.dashBack.setVisibility(next==Page.HOME?View.GONE:View.VISIBLE);
        ui.dashTheme.setVisibility(View.GONE);
        if(next!=Page.SERVICES || page!=Page.SERVICES) categoryFilter="All";
        if(next!=Page.VEHICLES && next!=Page.HISTORY) historyPicker=false;
        page = next; generation++; catalogLoaded = false; garageLoaded = false; vehicleRows.clear();
        if(feedbackDialog!=null){feedbackDialog.dismiss();feedbackDialog=null;}
        if(historyView!=null){((android.view.ViewGroup)historyView.getParent()).removeView(historyView);historyView=null;}
        ui.dashScroll.setVisibility(View.VISIBLE);
        ui.dashContent.removeAllViews();
        ui.dashSearchLayout.setVisibility((next == Page.SERVICES || next == Page.VEHICLES) ? View.VISIBLE : View.GONE);
        ui.dashSearchLayout.setHint(next == Page.VEHICLES ? "Search vehicles" : owner.getString(R.string.dash_search));
        suppressSearch = true; ui.dashSearch.setText(""); suppressSearch = false;
        ui.dashSearch.clearFocus();
        ui.dashScroll.scrollTo(0, 0);
        ui.dashRefresh.setVisibility(next == Page.AI || next == Page.MORE ? View.GONE : View.VISIBLE);
        switch (next) {
            case HOME: home(); refreshInboxBadge(); break;
            case SERVICES: catalog(); break;
            case BOOKINGS: bookings(); break;
            case AI: ai(); break;
            case MORE: more(); break;
            case VEHICLES: vehicleList(); break;
            case NOTIFICATIONS: notificationList(); break;
            case PROFILE: profile(); break;
            case HISTORY: history(); break;
        }
    }
    private void updateNavVisibility(Page target) {
        boolean primary = target == Page.HOME || target == Page.SERVICES || target == Page.AI || target == Page.BOOKINGS || target == Page.MORE;
        int vis = (primary && !imeVisible) ? View.VISIBLE : View.GONE;
        ui.dashNav.setVisibility(vis);
        ui.dashNavDivider.setVisibility(vis);
    }
    private void heading(String title, String subtitle) { ui.dashTitle.setText(title); ui.dashSubtitle.setText(subtitle); }
    private ItemDashboardCardBinding card(LinearLayout parent, String eyebrow, String title, String body, String action, Runnable click) {
        ItemDashboardCardBinding row = ItemDashboardCardBinding.inflate(owner.getLayoutInflater(), parent, false);
        set(row, eyebrow, title, body, action, click); parent.addView(row.getRoot()); return row;
    }
    private void set(ItemDashboardCardBinding row, String eyebrow, String title, String body, String action, Runnable click) {
        row.cardEyebrow.setText(eyebrow); row.cardTitle.setText(title); row.cardBody.setText(body);
        NovaWorkspaceUi.style(row,eyebrow,title);
        row.cardAction.setVisibility(action != null && click != null ? View.VISIBLE : View.GONE);
        row.cardAction.setText(action == null ? "" : action);
        final int request = generation;
        row.cardAction.setOnClickListener(v -> { if (click != null && valid(request)) click.run(); });
        NovaWorkspaceUi.primary(row);
    }
    private ItemDashboardCardBinding card(String eyebrow, String title, String body, String action, Runnable click) {
        return card(ui.dashContent, eyebrow, title, body, action, click);
    }
    private static String text(String value, String fallback) { return CustomerDashboardPolicy.text(value, fallback); }
    private String date(Timestamp value) { return value == null ? "Date unavailable" : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(value.toDate()); }
    private <T> void read(Task<RepositoryResult<T>> task, ItemDashboardCardBinding placeholder, Consumer<T> success) {
        int request = generation;
        task.addOnCompleteListener(done -> {
            if (!valid(request)) return;
            RepositoryResult<T> result = done.isSuccessful() ? done.getResult() : null;
            if (result == null || !result.isSuccess()) {
                if (result != null && (result.getError() == RepositoryError.PERMISSION_DENIED || result.getError() == RepositoryError.NOT_AUTHENTICATED || result.getError() == RepositoryError.SESSION_CHANGED || result.getError() == RepositoryError.ACCOUNT_UNAVAILABLE)) {
                    // Do not automatically recheck and reopen this page indefinitely on a denied query.
                    set(placeholder, "ACCESS UNAVAILABLE", "Unable to confirm access", "Check your account and published security rules.", "Check access", recheck);
                    return;
                }
                set(placeholder, "UNAVAILABLE", "Couldn't load this section", result == null ? "Check your connection and try again." : text(result.getMessage(), "Try again."), "Retry", () -> open(page));
            } else if (result.getData() == null) {
                set(placeholder, "UNAVAILABLE", "No data returned", "Try refreshing this page.", "Retry", () -> open(page));
            } else success.accept(result.getData());
        });
    }
    private void openCatalog(String mode) { catalogMode=mode; open(Page.SERVICES); }
    private void openVisits() { visitTab=true; open(Page.BOOKINGS); }
    private void openHistoryPicker() { historyPicker=true; open(Page.VEHICLES); }
    private void home() {
        heading("Hello, " + name, "Your vehicle services, all in one place.");
        if(passes==null)passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner);
        LinearLayout liveCard=section();
        card(liveCard,"QUEUE","Connecting…","Checking your active tokens.",null,null);
        final int liveRequest=generation;
        if(owner.getViewLifecycleOwner().getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)){
        homeTokens=tokens.observeMyActiveTokens(result -> {
            if(!valid(liveRequest) || !owner.getViewLifecycleOwner().getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED))return;
            liveCard.removeAllViews();
            ItemDashboardCardBinding token=card(liveCard,"QUEUE","Connecting…","Checking active tokens.",null,null);
            if(!result.isSuccess()||result.getData()==null){
                set(token,"UNAVAILABLE","Live updates unavailable",result.getMessage(),"Reconnect",()->open(Page.HOME));return;
            }
            List<TokenModel> list=result.getData();
            TokenModel active = null;
            for (TokenModel item : list) if (uid.equals(item.getUserId()) && CustomerDashboardPolicy.activeToken(item.getStatus())) { active = item; break; }
            if (active == null) { set(token, "WELCOME", list.size()>=50?"No active token in loaded records":"Skip the waiting room.", list.size()>=50?"Some active tokens may not have loaded. Review bookings before joining another queue.":"Choose a service to join a queue or book a visit.", list.size()>=50?"View bookings":"Explore services", list.size()>=50?()->{visitTab=false;open(Page.BOOKINGS);}:()->openCatalog("All")); return; }
            final TokenModel selected = active;
            final int request = generation;
            String title = text(selected.getTokenNumber(), "Active token");
            String vehicle=text(selected.getVehicleLabel(),"Vehicle not specified");
            String status=text(selected.getStatus(),"Unknown");
            String detail=vehicle+" • "+status+(selected.getCounterId()==null?"":"\nBay assigned • Check with reception");
            boolean trackable=selected.getTokenId()!=null && selected.getQueueId()!=null;
            set(token,"ACTIVE TOKEN",title,detail,trackable?"Track token":null,()->queueDialogs.track(selected,()->{if(valid(request))open(Page.HOME);}));
            compact(token);
            addTimeline(token,status,true);
            if(com.ubaid.queuepilot.utils.PassPolicy.tokenActive(status)&&selected.getTokenId()!=null&&selected.getTokenId().matches("[A-Za-z0-9]{20}")) NovaWorkspaceUi.secondary(token,"QR pass",()->{if(valid(request))passes.show("T",selected.getTokenId(),title);});
            if(selected.getServiceId()!=null) services.getService(selected.getServiceId()).addOnCompleteListener(done->{
                if(!valid(request)||!done.isSuccessful()||done.getResult()==null||!done.getResult().isSuccess())return;
                ServiceModel service=done.getResult().getData();
                if(service!=null&&Objects.equals(service.getOrganizationId(),selected.getOrganizationId())) token.cardBody.setText(owner.getString(R.string.service_detail_pair,text(service.getName(),"Vehicle service"),detail));
            });
            if("WAITING".equals(status)&&selected.getQueueId()!=null)queues.getQueue(selected.getQueueId()).addOnCompleteListener(done->{
                if(!valid(request)||!done.isSuccessful()||done.getResult()==null||!done.getResult().isSuccess())return;
                QueueModel q=done.getResult().getData(); if(q==null||!Objects.equals(selected.getQueueId(),q.getQueueId())||!Objects.equals(selected.getOrganizationId(),q.getOrganizationId())||!Objects.equals(selected.getServiceId(),q.getServiceId()))return;
                long bound=com.ubaid.queuepilot.utils.QueueCustomerPolicy.earlierBound(selected.getSequenceNumber(),q.getWaitingCount());
                android.widget.TextView summary=token.cardPanel.findViewById(R.id.customerTimelineSummary);
                if(summary!=null&&bound==0)summary.setText(R.string.queue_wait_next);
                else if(summary!=null&&bound>0)summary.setText(owner.getString(R.string.queue_wait_bound,bound));
            });
        });
        } else homeNeedsResume=true;
        NovaWorkspaceUi.section(ui.dashContent,"Quick actions");
        NovaWorkspaceUi.shortcuts(ui.dashContent,new String[]{"Join queue","Book visit","Garage","History"},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_bookings_v2,R.drawable.ic_nova_car,R.drawable.ic_nova_clock},new Runnable[]{()->openCatalog("Join queue"),()->openCatalog("Book visit"),()->{historyPicker=false;open(Page.VEHICLES);},this::openHistoryPicker});
        if (com.ubaid.queuepilot.constants.NovaFeatures.AI_READY) NovaWorkspaceUi.setting(ui.dashContent,"How can Nova help?","Your personal service assistant",R.drawable.ic_v2_ai_signature,()->open(Page.AI));
        NovaWorkspaceUi.section(ui.dashContent,"Upcoming appointment");
        ItemDashboardCardBinding appointment = card("APPOINTMENT", "Checking upcoming visits…", "Loading your appointments.", null, null);
        read(appointments.listMyUpcomingAppointments(), appointment, list -> {
            AppointmentModel next = null;
            long now = System.currentTimeMillis();
            for (AppointmentModel a : list) if (uid.equals(a.getUserId())&&a.getStartTime()!=null&&CustomerDashboardPolicy.upcoming(a.getStatus(),a.getStartTime().toDate().getTime(),now)&&(next==null||a.getStartTime().compareTo(next.getStartTime())<0))next=a;
            if(next==null)set(appointment,"APPOINTMENT","No upcoming visits",list.size()>=50?"Check your bookings tab for additional visits.":"Plan your next service.","Book visit",()->openCatalog("Book visit"));
            else set(appointment,"UPCOMING VISIT",date(next.getStartTime()),text(next.getVehicleLabel(),"Vehicle not specified")+" • Confirmed","View appointments",this::openVisits);
            compact(appointment);
        });
    }
    private int dp(int n){return Math.round(n*owner.getResources().getDisplayMetrics().density);}
    private void compact(ItemDashboardCardBinding row){
        row.cardPanel.setPadding(dp(12),dp(12),dp(12),dp(12));
        row.cardIcon.getLayoutParams().width=dp(38);row.cardIcon.getLayoutParams().height=dp(38);row.cardIcon.requestLayout();
        LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)row.cardBody.getLayoutParams();p.topMargin=dp(7);row.cardBody.setLayoutParams(p);
    }
    private void addTimeline(ItemDashboardCardBinding row,String status,boolean hero){
        if(!CustomerDashboardPolicy.activeToken(status)&&!"COMPLETED".equals(status))return;
        View timeline=owner.getLayoutInflater().inflate(R.layout.item_customer_timeline,row.cardPanel,false);
        int index=row.cardPanel.indexOfChild((View)row.cardAction.getParent());row.cardPanel.addView(timeline,index);
        int phase="COMPLETED".equals(status)?3:"SERVING".equals(status)?2:"CALLED".equals(status)?1:0;
        int[] bars={R.id.customerStepWaiting,R.id.customerStepCalled,R.id.customerStepServing,R.id.customerStepDone};
        int[] labels={R.id.customerLabelWaiting,R.id.customerLabelCalled,R.id.customerLabelServing,R.id.customerLabelDone};
        int inactive=hero?0xff505584:androidx.core.content.ContextCompat.getColor(owner.requireContext(),R.color.nova_outline_variant);
        int active=hero?0xff22d3ee:androidx.core.content.ContextCompat.getColor(owner.requireContext(),R.color.nova_secondary);
        int ink=hero?0xffe0e7ff:androidx.core.content.ContextCompat.getColor(owner.requireContext(),R.color.nova_on_surface_variant);
        for(int i=0;i<4;i++) {timeline.findViewById(bars[i]).setBackgroundTintList(android.content.res.ColorStateList.valueOf(i<=phase?active:inactive));android.widget.TextView label=timeline.findViewById(labels[i]);label.setTextColor(ink);if(i==phase){android.graphics.Typeface bold=androidx.core.content.res.ResourcesCompat.getFont(owner.requireContext(),R.font.plus_jakarta_bold);if(bold!=null)label.setTypeface(bold);}}
        android.widget.TextView summary=timeline.findViewById(R.id.customerTimelineSummary);summary.setTextColor(ink);
        summary.setVisibility(hero?View.VISIBLE:View.GONE);summary.setText("WAITING".equals(status)?R.string.queue_wait_pending:status.equals("CALLED")?R.string.queue_status_called:R.string.queue_status_serving);
        timeline.setContentDescription("Token progress: "+status);
    }
    private void catalog() {
        heading(orgId == null ? "Service centers" : "Services", orgId == null ? "Choose an automotive service center." : orgName + " • " + ("All".equals(catalogMode)?"Find the right care":catalogMode));
        ItemDashboardCardBinding loading = card("CATALOG", "Loading…", "Checking available services.", null, null);
        if (orgId == null) read(organizations.listActiveAutomotiveOrganizations(), loading, list -> {
            organizationRows = new ArrayList<>(list); catalogLoaded = true; renderCatalog();
        }); else read(services.listActiveServices(orgId), loading, list -> {
            serviceRows = new ArrayList<>(list); catalogLoaded = true; renderCatalog();
        });
    }
    private void renderCatalog() {
        ui.dashContent.removeAllViews();
        String query = ui.dashSearch.getText() == null ? "" : ui.dashSearch.getText().toString();
        int count = 0;
        NovaWorkspaceUi.filters(ui.dashContent,new String[]{"All","Join queue","Book visit"},catalogMode,mode->{catalogMode=mode;heading(orgId==null?"Service centers":"Services",orgId==null?"Choose an automotive service center.":orgName+" • "+("All".equals(mode)?"Find the right care":mode));renderCatalog();});
        if (orgId == null) {
            for (OrganizationModel o : organizationRows) {
                if (o.getOrganizationId() == null || !CustomerDashboardPolicy.matches(query, o.getName(), o.getAddress(), o.getCategory())) continue;
                count++;
                card("SERVICE CENTER", text(o.getName(), "Automotive service center"), text(o.getAddress(), "Address not published") + "\n" + text(o.getDescription(), "Browse available services."), "View services", () -> {
                    categoryFilter="All"; orgId = o.getOrganizationId(); orgName = text(o.getName(), orgId); open(Page.SERVICES);
                });
            }
        } else {
            card("SELECTED CENTER", orgName, "Browse the latest published service details.", "Change center", () -> { orgId = null; orgName = null; categoryFilter="All"; open(Page.SERVICES); });
            java.util.LinkedHashSet<String> cats=new java.util.LinkedHashSet<>();cats.add("All");for(ServiceModel item:serviceRows)cats.add(text(item.getCategory(),"Other"));
            if(!cats.contains(categoryFilter))categoryFilter="All";
            NovaWorkspaceUi.filters(ui.dashContent,cats.toArray(new String[0]),categoryFilter,selected->{categoryFilter=selected;renderCatalog();});
            for (ServiceModel s : serviceRows) {
                if("Join queue".equals(catalogMode)&&!Boolean.TRUE.equals(s.getSupportsWalkIns()))continue;
                boolean canBook=Boolean.TRUE.equals(s.getSupportsAppointments())&&s.getEstimatedDurationMinutes()!=null&&s.getEstimatedDurationMinutes()<=60;
                if("Book visit".equals(catalogMode)&&!canBook)continue;
                if(!"All".equals(categoryFilter)&&!categoryFilter.equals(text(s.getCategory(),"Other")))continue;
                if (!CustomerDashboardPolicy.matches(query, s.getName(), s.getCategory(), s.getDescription())) continue;
                count++;
                String duration = s.getEstimatedDurationMinutes() == null ? "Duration unavailable" : s.getEstimatedDurationMinutes() + " min estimated";
                String options = (canBook ? "Appointments offered" : "Online appointments unavailable") + " • " + (Boolean.TRUE.equals(s.getSupportsWalkIns()) ? "Walk-ins offered" : "No walk-ins offered");
                ItemDashboardCardBinding serviceCard = card(text(s.getCategory(), "SERVICE"), text(s.getName(), "Service"), CustomerDashboardPolicy.price(s.getPriceMinorUnits(), s.getCurrencyCode()) + " • " + duration + "\n" + text(s.getDescription(), "No description published.") + "\n" + options + "\nVehicles: " + (s.getSupportedVehicleTypes()==null?"Not published":android.text.TextUtils.join(", ",s.getSupportedVehicleTypes())), Boolean.TRUE.equals(s.getSupportsWalkIns()) && !"Book visit".equals(catalogMode) ? "Join queue" : null, () -> { int request=generation; queueDialogs.join(s,()->{if(valid(request)){visitTab=false;go(R.id.dash_bookings,Page.BOOKINGS);}}); });
                compact(serviceCard);
                if(canBook && !"Join queue".equals(catalogMode)) { final int request=generation; NovaWorkspaceUi.secondary(serviceCard,"Book visit",()->{if(valid(request))appointmentDialogs.book(s,()->{if(valid(request)){visitTab=true;go(R.id.dash_bookings,Page.BOOKINGS);}});}); }
            }
        }
        if (count == 0) card("CATALOG", query.trim().isEmpty() ? "No matching services yet" : "No matching results", query.trim().isEmpty() ? "Try another category or booking type." : "Try a different search.", null, null);
        if ((orgId == null ? organizationRows.size() : serviceRows.size()) == 50) card("RESULT LIMIT", "Showing up to 50 records", "Search filters the loaded records only.", null, null);
    }
    private void bookings() {
        if(passes==null)passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner);
        heading("My bookings", "Your latest tokens and appointments. Open a token for live tracking.");
        NovaWorkspaceUi.filters(ui.dashContent,new String[]{"Queue tokens","Appointments"},visitTab?"Appointments":"Queue tokens",selected->{visitTab="Appointments".equals(selected);open(Page.BOOKINGS);});
        LinearLayout tokenSection = section(); LinearLayout appointmentSection = section();
        tokenSection.setVisibility(visitTab?View.GONE:View.VISIBLE);appointmentSection.setVisibility(visitTab?View.VISIBLE:View.GONE);
        ItemDashboardCardBinding t = card(tokenSection, "TOKENS", "Loading tokens…", "Checking your records.", null, null);
        read(tokens.listMyTokens(), t, list -> {
            tokenSection.removeAllViews();
            if (list.isEmpty()) card(tokenSection, "TOKENS", "No tokens yet", "Your confirmed tokens will appear here.", null, null);
            for (TokenModel item : list) {
                if(!uid.equals(item.getUserId()))continue;
                ItemDashboardCardBinding row=card(tokenSection,"TOKEN • "+text(item.getStatus(),"UNKNOWN"),text(item.getTokenNumber(),"Token"),text(item.getVehicleLabel(),"Vehicle not specified")+"\n"+date(item.getCreatedAt()),item.getTokenId()!=null&&item.getQueueId()!=null?(com.ubaid.queuepilot.utils.PassPolicy.tokenActive(item.getStatus())?"Track token":"View details"):null,()->{int request=generation;queueDialogs.track(item,()->{if(valid(request))open(Page.BOOKINGS);});});
                compact(row);addTimeline(row,item.getStatus(),false);
                final int request=generation;
                if(com.ubaid.queuepilot.utils.PassPolicy.tokenActive(item.getStatus())&&item.getTokenId()!=null&&item.getTokenId().matches("[A-Za-z0-9]{20}"))NovaWorkspaceUi.secondary(row,"Show QR",()->{if(valid(request))passes.show("T",item.getTokenId(),text(item.getTokenNumber(),"Token"));});
            }
            if (list.size() == 50) card(tokenSection, "RESULT LIMIT", "Latest 50 tokens", "Older records are not shown yet.", null, null);
        });
        ItemDashboardCardBinding a = card(appointmentSection, "APPOINTMENTS", "Loading visits…", "Checking your records.", null, null);
        read(appointments.listMyAppointments(), a, list -> {
            appointmentSection.removeAllViews();
            if (list.isEmpty()) card(appointmentSection, "APPOINTMENTS", "No appointments yet", "Your confirmed appointments will appear here.", null, null);
            for(AppointmentModel item:list){
                if(!uid.equals(item.getUserId()))continue;
                ItemDashboardCardBinding row=card(appointmentSection,"VISIT • "+text(item.getStatus(),"UNKNOWN"),date(item.getStartTime()),text(item.getVehicleLabel(),"Vehicle not specified")+"\nEnd: "+date(item.getEndTime()),item.getAppointmentId()!=null?"View visit":null,()->{int request=generation;appointmentDialogs.manage(item,()->{if(valid(request))open(Page.BOOKINGS);});});
                compact(row);
                final int request=generation;
                if("CONFIRMED".equals(item.getStatus())&&item.getAppointmentId()!=null)NovaWorkspaceUi.secondary(row,"Show QR",()->{if(!valid(request))return;appointments.getPass(item.getAppointmentId()).addOnCompleteListener(done->{if(!valid(request))return;RepositoryResult<String> result=done.isSuccessful()?done.getResult():null;if(result!=null&&result.isSuccess())passes.show("A",result.getData(),date(item.getStartTime()));else android.widget.Toast.makeText(owner.requireContext(),"Booking changed or pass unavailable. Refresh bookings.",android.widget.Toast.LENGTH_LONG).show();});});
            }
            if (list.size() == 50) card(appointmentSection, "RESULT LIMIT", "50 appointments shown", "Older records are not shown yet.", null, null);
        });
    }
    private LinearLayout section() {
        LinearLayout container = new LinearLayout(owner.requireContext()); container.setOrientation(LinearLayout.VERTICAL);
        ui.dashContent.addView(container, new LinearLayout.LayoutParams(-1, -2)); return container;
    }
    private void vehicleList() {
        heading(historyPicker?"Service history":"My garage", historyPicker?"Choose a vehicle to view completed services.":"Register and manage your vehicles.");
        ItemDashboardCardBinding loading = card("VEHICLES", "Loading…", "Checking your vehicles.", null, null);
        read(vehicles.listMyVehicles(), loading, list -> {
            vehicleRows = new ArrayList<>(list); garageLoaded = true; renderGarage();
        });
    }
    private void renderGarage(){
        ui.dashContent.removeAllViews();
        final int request=generation;
        Runnable refresh=()->{if(valid(request))open(Page.VEHICLES);};
        if(!historyPicker)NovaWorkspaceUi.setting(ui.dashContent,"Add vehicle","Register a vehicle for service bookings",R.drawable.ic_nova_car,()->garageEditor.edit(null,refresh));
        String query=ui.dashSearch.getText()==null?"":ui.dashSearch.getText().toString();
        int shown=0;
        for(VehicleModel v:vehicleRows){
            boolean active=Boolean.TRUE.equals(v.getIsActive());
            if(!GaragePolicy.matches(query,v.getManufacturer(),v.getModel(),v.getRegistrationNumber(),v.getVehicleType(),v.getFuelType(),v.getColor(),String.valueOf(v.getManufacturingYear()),active?"active":"archived"))continue;
            shown++;
            ItemDashboardCardBinding row=card(active?"ACTIVE VEHICLE":"ARCHIVED VEHICLE",text(v.getManufacturer(),"Vehicle")+" "+text(v.getModel(),""),
                text(v.getRegistrationNumber(),"Registration unavailable")+" • "+text(v.getVehicleType(),"Type unavailable")+"\n"+String.valueOf(v.getManufacturingYear()==null?"Year unavailable":v.getManufacturingYear())+" • "+text(v.getFuelType(),"Fuel unspecified")+" • "+text(v.getColor(),"Color unspecified"),
                v.getVehicleId()==null?null:historyPicker?"View history":active?"Edit vehicle":"Reactivate",()->{if(historyPicker){historyVehicleId=v.getVehicleId();open(Page.HISTORY);}else if(active)garageEditor.edit(v,refresh);else garageEditor.lifecycle(v,refresh);});
            compact(row);
            if(!historyPicker&&v.getVehicleId()!=null)NovaWorkspaceUi.secondary(row,"More",()->{if(valid(request))vehicleActions(v,refresh,request);});
        }
        if(shown==0)card("GARAGE",vehicleRows.isEmpty()?"No vehicles registered":"No matching vehicles",vehicleRows.isEmpty()?"Add your first vehicle to get started.":"Try another search.",null,null);
        if(vehicleRows.size()==50)card("RESULT LIMIT","50 records loaded","Search is limited to the loaded vehicles.",null,null);
    }
    private void vehicleActions(VehicleModel v,Runnable refresh,int request){
        boolean active=Boolean.TRUE.equals(v.getIsActive());
        String[] choices=active?new String[]{"Edit vehicle","Archive vehicle","Service history"}:new String[]{"Reactivate vehicle","Service history"};
        garageActions=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(text(v.getRegistrationNumber(),"Vehicle"))
            .setItems(choices,(d,which)->{
                if(!valid(request))return;
                if(active&&which==0)garageEditor.edit(v,refresh);
                else if((active&&which==1)||(!active&&which==0))garageEditor.lifecycle(v,refresh);
                else{historyVehicleId=v.getVehicleId();open(Page.HISTORY);}
            }).setNegativeButton("Close",null).create();garageActions.show();
    }
    private void history() {
        final int request=generation;
        LinearLayout root=(LinearLayout)ui.getRoot();
        historyView=owner.getLayoutInflater().inflate(R.layout.layout_vehicle_history,root,false);
        root.addView(historyView,root.indexOfChild(ui.dashScroll));
        ui.dashScroll.setVisibility(View.GONE);
        androidx.recyclerview.widget.RecyclerView list=historyView.findViewById(R.id.historyList);
        android.widget.TextView status=historyView.findViewById(R.id.historyStatus);
        android.widget.Button load=historyView.findViewById(R.id.historyLoad);
        VehicleHistoryAdapter adapter=new VehicleHistoryAdapter(record->{if(valid(request))showFeedback(record,request);});
        list.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(owner.requireContext()));
        list.setAdapter(adapter);
        final String vehicle=historyVehicleId;
        final List<ServiceRecordModel> all=new ArrayList<>();
        class Loader implements Runnable {
            com.google.firebase.firestore.DocumentSnapshot cursor;
            boolean busy=false, more=true;
            @Override public void run() {
                if(busy||!more||!valid(request))return;
                busy=true;load.setEnabled(false);status.setText(R.string.history_loading_short);
                records.pageMyVehicleHistory(vehicle,cursor).addOnCompleteListener(done->{
                    if(!valid(request))return;
                    busy=false;RepositoryResult<ServiceRecordRepository.Page> result=done.isSuccessful()?done.getResult():null;
                    if(result==null||!result.isSuccess()||result.getData()==null){
                        all.clear();adapter.submitList(new ArrayList<>());cursor=null;
                        status.setText(R.string.history_error_confirm);
                        load.setText(R.string.history_retry);load.setEnabled(true);return;
                    }
                    ServiceRecordRepository.Page page=result.getData();cursor=page.cursor;more=page.more;
                    all.addAll(page.items);adapter.submitList(new ArrayList<>(all));
                    status.setText(all.isEmpty()?"No completed services yet":all.size()+" completed service"+(all.size()==1?"":"s")+(more?" • More available":""));
                    load.setText(R.string.history_load_more);load.setVisibility(more?View.VISIBLE:View.GONE);load.setEnabled(more);
                });
            }
        }
        Loader loader=new Loader();load.setOnClickListener(v->loader.run());loader.run();
    }
    private void showFeedback(ServiceRecordModel record,int request){
        if(!valid(request)||!uid.equals(record.getUserId()))return;
        if(feedbackDialog!=null)feedbackDialog.dismiss();
        View view=owner.getLayoutInflater().inflate(R.layout.dialog_service_feedback,null,false);
        android.widget.RadioGroup group=view.findViewById(R.id.feedbackRating);
        android.widget.EditText comment=view.findViewById(R.id.feedbackComment);
        AlertDialog d=new MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Rate "+text(record.getServiceName(),"your service"))
                .setView(view).setNegativeButton("Cancel",null).setPositiveButton("Submit",null).create();
        feedbackDialog=d;d.show();d.getButton(-1).setOnClickListener(v->{
            int chosen=group.getCheckedRadioButtonId(),rating=0;
            int[] ids={R.id.rating1,R.id.rating2,R.id.rating3,R.id.rating4,R.id.rating5};
            for(int i=0;i<ids.length;i++)if(ids[i]==chosen)rating=i+1;
            if(rating==0){android.widget.Toast.makeText(owner.requireContext(),"Select a rating",android.widget.Toast.LENGTH_SHORT).show();return;}
            d.getButton(-1).setEnabled(false);d.getButton(-2).setEnabled(false);d.setCancelable(false);
            feedback.submit(record,rating,comment.getText().toString().trim()).addOnCompleteListener(done->{
                if(!valid(request)||!d.isShowing())return;
                RepositoryResult<Void> result=done.isSuccessful()?done.getResult():null;
                d.dismiss();
                android.widget.Toast.makeText(owner.requireContext(),result!=null&&result.isSuccess()?"Thank you for your feedback":
                    result!=null&&result.getError()==RepositoryError.PERMISSION_DENIED?"Review not accepted. It may already exist, or your access could not be confirmed.":
                    "Unable to submit feedback. Try again.",android.widget.Toast.LENGTH_LONG).show();
            });
        });
    }
    private void refreshInboxBadge() {
        final int request = generation;
        com.ubaid.queuepilot.fragments.shared.SharedInbox.refreshBadge(owner,uid,notifications,true, () -> valid(request),ui.dashNotifications,ui.dashUnreadBadge);
    }
    private String inboxFilter = "All";
    private void notificationList() {
        heading("Notifications", "Service updates and account messages");
        renderLocalAlerts();
        final int request = generation;
        com.ubaid.queuepilot.fragments.shared.SharedInbox.show(owner, ui.dashContent, uid, notifications,
                true, inboxFilter, value -> inboxFilter = value,
                () -> valid(request), ui.dashNotifications, ui.dashUnreadBadge);
    }
    private void renderLocalAlerts(){
        android.content.Context c=owner.requireContext(); boolean enabled=NovaAlerts.enabled(c,uid);
        com.ubaid.queuepilot.databinding.ItemNovaToggleBinding toggle=com.ubaid.queuepilot.databinding.ItemNovaToggleBinding.inflate(owner.getLayoutInflater(),ui.dashContent,false);
        toggle.toggleTitle.setText(com.ubaid.queuepilot.R.string.qa_message_service_alerts);toggle.toggleBody.setText(com.ubaid.queuepilot.R.string.qa_message_foreground_checks_and_best_effort_background_reminders_inter);toggle.toggleSwitch.setChecked(enabled);
        final int request=generation;toggle.toggleSwitch.setOnCheckedChangeListener((button,on)->{if(!valid(request))return;if(on)NovaAlerts.enable(c,uid);else NovaAlerts.disable(c);open(Page.NOTIFICATIONS);});ui.dashContent.addView(toggle.getRoot());
        if(enabled){
            card("ANDROID PERMISSION",NovaAlerts.allowed(c)?"Notifications allowed":"Notifications disabled",
                "The in-app inbox works even without Android notification permission.",NovaAlerts.allowed(c)?null:"Allow notifications",()->{
                    if(android.os.Build.VERSION.SDK_INT>=33 && androidx.core.content.ContextCompat.checkSelfPermission(c,android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                        androidx.core.app.ActivityCompat.requestPermissions(owner.requireActivity(),new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7442);
                    else {android.content.Intent intent;if(android.os.Build.VERSION.SDK_INT>=26){intent=new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);intent.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.getPackageName());}else{intent=new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+c.getPackageName()));}owner.startActivity(intent);}
                });
            NovaAlerts.refresh(c,uid);

        }
    }
    private void profile() {
        heading("My account", "Your profile and preferences");
        NovaWorkspaceUi.profile(ui.dashContent,name,"Customer workspace");
        final int profileRequest = generation;
        com.ubaid.queuepilot.fragments.shared.SharedAccount.details(owner, ui.dashContent, uid, () -> valid(profileRequest));
        NovaWorkspaceUi.section(ui.dashContent,"Account & preferences");
        NovaWorkspaceUi.setting(ui.dashContent,"Personal information","Edit your name and contact number",R.drawable.ic_dash_person,editProfile);
        NovaWorkspaceUi.setting(ui.dashContent,"Password management","Send a secure password reset email",R.drawable.ic_nova_shield,()->com.ubaid.queuepilot.fragments.shared.SharedAccount.resetPassword(owner,uid,()->valid(profileRequest)));
        NovaWorkspaceUi.setting(ui.dashContent,"Appearance","Light, dark or system default",R.drawable.ic_v2_moon,()->NovaWorkspaceUi.appearance(owner.requireContext()));
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","Account messages and alerts",R.drawable.ic_dash_bell,()->open(Page.NOTIFICATIONS));
        NovaWorkspaceUi.setting(ui.dashContent,"Account access","Refresh your session permissions",R.drawable.ic_nova_shield,recheck);
        NovaWorkspaceUi.section(ui.dashContent,"Workspace & session");
        NovaWorkspaceUi.setting(ui.dashContent,"Switch workspace","Sign in with a different account",R.drawable.ic_nova_switch,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Switch workspace?").setMessage("Your current session and local alerts will be cleared.").setPositiveButton("Continue",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
        NovaWorkspaceUi.setting(ui.dashContent,"Sign out","End your current session",R.drawable.ic_nova_shield,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Sign out?").setPositiveButton("Sign out",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
    }
    private void ai() {
        heading("Nova AI", "Your service assistant");
        final int req=generation;
        com.ubaid.queuepilot.ai.NovaChat.show(owner,ui.dashContent,uid,"CUSTOMER",orgId,()->valid(req),destination->{
            if(!valid(req))return;
            switch(destination){case "SERVICES": open(Page.SERVICES);break;case "BOOKINGS":open(Page.BOOKINGS);break;case "VEHICLES":open(Page.VEHICLES);break;case "HISTORY":openHistoryPicker();break;case "NOTIFICATIONS":open(Page.NOTIFICATIONS);break;default:open(Page.PROFILE);}
        });
    }

    private void more() {
        heading("More", "Manage your workspace and account.");
        final int request = generation;
        NovaWorkspaceUi.section(ui.dashContent,"Workspace");
        NovaWorkspaceUi.setting(ui.dashContent,"My garage","Manage your vehicles",R.drawable.ic_nova_car,()->{if(valid(request))open(Page.VEHICLES);});
        NovaWorkspaceUi.setting(ui.dashContent,"Service history","Choose a vehicle to view its history",R.drawable.ic_nova_bookings_v2,()->{if(valid(request))openHistoryPicker();});
        if (com.ubaid.queuepilot.constants.NovaFeatures.AI_READY) NovaWorkspaceUi.setting(ui.dashContent,"Nova AI","Your service assistant",R.drawable.ic_v2_ai_signature,()->{if(valid(request))open(Page.AI);});
        NovaWorkspaceUi.section(ui.dashContent,"Account");
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","View your inbox",R.drawable.ic_dash_bell,()->{if(valid(request))open(Page.NOTIFICATIONS);});
        NovaWorkspaceUi.setting(ui.dashContent,"My account","Profile and settings",R.drawable.ic_dash_person,()->{if(valid(request))open(Page.PROFILE);});
    }
}
