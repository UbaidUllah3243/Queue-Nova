package com.ubaid.queuepilot.fragments.customer;

import android.text.Editable;
import com.ubaid.queuepilot.offline.*;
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
import com.ubaid.queuepilot.domain.Decisions;
import com.ubaid.queuepilot.views.WorkspaceNavigation;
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
    private final OfflineCatalogRepository catalogData = new OfflineCatalogRepository();
    private final VehicleRepository vehicles = new VehicleRepository();
    private final TokenRepository tokens = new TokenRepository();
    private final AppointmentRepository appointments = new AppointmentRepository();
    private final NotificationRepository notifications = new NotificationRepository();
    private final ServiceRecordRepository records = new ServiceRecordRepository();
    private final QueueRepository queues = new QueueRepository();
    private Page page = Page.HOME;
    private final WorkspaceObserver observer;
    private final WorkspaceNavigation<Page> navigation;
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
    private String visitFilter = "Active";
    private RecordFeed.Page<VehicleModel> garagePage;
    private String catalogMode="All";
    private boolean historyPicker;
    private final GarageEditor garageEditor;
    private final QueueCustomerDialogs queueDialogs;
    private final CustomerAppointmentDialogs appointmentDialogs;
    private AlertDialog garageActions;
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
        observer = new WorkspaceObserver(owner.getViewLifecycleOwner(), ui.getRoot(), "CUSTOMER", null,
                () -> {
                    if (valid(generation) && (page == Page.HOME || page == Page.BOOKINGS || page == Page.SERVICES)) open(page);
                }, recheck, () -> {
                    if (!valid(generation)) return;
                    if (page == Page.NOTIFICATIONS) open(page); else refreshInboxBadge();
                });
        navigation = new WorkspaceNavigation<>(ui.getRoot(), Page.HOME, this::open);
        navigation.tab(Page.HOME, R.id.dash_home);
        navigation.tab(Page.SERVICES, R.id.dash_services);
        navigation.tab(Page.AI, R.id.dash_ai);
        navigation.tab(Page.BOOKINGS, R.id.dash_bookings);
        navigation.tab(Page.VEHICLES, R.id.dash_garage);

        ui.dashBack.setOnClickListener(v -> handleBack());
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
        open(Page.HOME);
        if(NovaAlerts.enabled(owner.requireContext(),uid))NovaAlerts.enable(owner.requireContext(),uid);
        alertHandler.post(alertPoll);
    }
    public android.os.Bundle snapshot() {
        android.os.Bundle b=new android.os.Bundle();b.putString("uid",uid);b.putString("role","customer");b.putString("page",page.name());b.putString("orgId",orgId);b.putString("orgName",orgName);b.putString("historyVehicleId",historyVehicleId);b.putString("visitFilter", visitFilter);b.putString("catalogMode",catalogMode);b.putBoolean("historyPicker",historyPicker);navigation.save(b); return b;
    }
    public void restore(android.os.Bundle b) {
        if (b == null || !com.ubaid.queuepilot.utils.AccountAccessPolicy.restores(uid, "customer", null,
                b.getString("uid"), b.getString("role"), b.getString("scope"))) return;
        try { orgId=b.getString("orgId");orgName=b.getString("orgName");historyVehicleId=b.getString("historyVehicleId");visitFilter=b.getString("visitFilter","Active");catalogMode=b.getString("catalogMode","All");historyPicker=b.getBoolean("historyPicker",false); navigation.restore(b); open(Page.valueOf(b.getString("page","HOME"))); } catch(IllegalArgumentException e) { open(Page.HOME); }
    }
    public void close() { observer.close();
        stopFeeds();
        if(passes!=null)passes.close();
        closed = true; generation++; alertHandler.removeCallbacks(alertPoll);
        queueDialogs.close(); appointmentDialogs.close(); garageEditor.close(); if(garageActions!=null)garageActions.dismiss(); vehicleRows.clear();
        organizationRows = new ArrayList<>(); serviceRows = new ArrayList<>();
        host.removeAllViews();
    }
    private boolean valid(int request) {
        return !closed && request == generation && uid != null && owner.isAdded()
                && owner.getView() != null && Objects.equals(uid, FirebaseManager.getInstance().getCurrentUserId());
    }
    private void go(int id, Page target) {
        open(target);
    }
    public void inbox() {
        if (valid(generation)) open(Page.NOTIFICATIONS);
    }

    public boolean handleBack() {
        if (page == Page.SERVICES && orgId != null) {
            suppressSearch = true;
            navigation.clearSearch();
            suppressSearch = false;
            orgId = null;
            orgName = null;
            categoryFilter = "All";
            open(Page.SERVICES);
            return true;
        }
        return navigation.back();
    }
    private void open(Page next) {
        stopFeeds();
        if(passes!=null)passes.close();
        if (closed) return;
        if (!valid(generation)) { recheck.run(); return; }
        queueDialogs.close(); appointmentDialogs.close(); garageEditor.close(); if(garageActions!=null)garageActions.dismiss();
        suppressSearch = true;
        try { navigation.show(next); } finally { suppressSearch = false; }
        ui.dashBack.setVisibility(next == Page.HOME ? View.GONE : View.VISIBLE);
        ui.dashMark.setVisibility(next == Page.HOME ? View.VISIBLE : View.GONE);
        if(next!=Page.SERVICES || page!=Page.SERVICES) categoryFilter="All";
        if(next!=Page.VEHICLES && next!=Page.HISTORY) historyPicker=false;
        page = next; generation++; catalogLoaded = false; garageLoaded = false; vehicleRows.clear();
        ui.dashContent.removeAllViews();
        ui.dashSearchLayout.setVisibility((next == Page.SERVICES || next == Page.VEHICLES) ? View.VISIBLE : View.GONE);
        ui.dashSearchLayout.setHint(next == Page.VEHICLES ? "Search vehicles"
                : orgId == null ? "Search centers" : "Search services");
        ui.dashSearch.clearFocus();
        ui.dashScroll.scrollTo(0, 0);
        ui.dashRefresh.setVisibility(next == Page.AI || next == Page.MORE ? View.GONE : View.VISIBLE);
        switch (next) {
            case HOME: home(); refreshInboxBadge(); break;
            case SERVICES: catalog(); break;
            case BOOKINGS: bookings(); break;
            case AI: ai(); break;
            case MORE: profile(); break;
            case VEHICLES: vehicleList(); break;
            case NOTIFICATIONS: notificationList(); break;
            case PROFILE: profile(); break;
            case HISTORY: history(); break;
        }
    }
    private void heading(String title, String subtitle) { ui.dashTitle.setText(title); ui.dashSubtitle.setText(subtitle);
        ui.dashTitle.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(ui.getRoot().getContext(), R.font.plus_jakarta_bold));
        androidx.core.view.ViewCompat.setAccessibilityHeading(ui.dashTitle, true);
        androidx.core.view.ViewCompat.setAccessibilityPaneTitle(ui.dashScroll, title); }
    private ItemDashboardCardBinding card(LinearLayout parent, String eyebrow, String title, String body, String action, Runnable click) {
        ItemDashboardCardBinding row = ItemDashboardCardBinding.inflate(owner.getLayoutInflater(), parent, false);
        set(row, eyebrow, title, body, action, click); parent.addView(row.getRoot()); return row;
    }
    private void set(ItemDashboardCardBinding row, String eyebrow, String title, String body, String action, Runnable click) {
        row.cardAction.setEnabled(true);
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
    private void openVisits() { visitFilter="Upcoming"; open(Page.BOOKINGS); }
    private void openHistoryPicker() { historyPicker=true; open(Page.VEHICLES); }
    private final java.util.List<LiveRecords> feeds = new java.util.ArrayList<>();
    private com.google.firebase.firestore.ListenerRegistration rankListener;
    private int rankRequest;

    private void stopFeeds() {
        for (LiveRecords feed : feeds) feed.close();
        feeds.clear();
        stopRank();
    }

    private void stopRank() {
        rankRequest++;
        if (rankListener != null) rankListener.remove();
        rankListener = null;
    }

    private void position(TokenModel token, android.widget.TextView summary) {
        int request = generation;
        if (summary == null || token.getQueueId() == null) return;
        rankListener = FirebaseManager.getInstance().getFirestore().collection("queueSummaries")
                .document(token.getQueueId()).addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE,
                        (row, error) -> {
            if (!valid(request) || summary.getParent() == null) return;
            int stamp = ++rankRequest;
            summary.setText(R.string.workspace_rank_missing);
            if (error != null || row == null || !row.exists() || row.getMetadata().isFromCache()
                    || row.getMetadata().hasPendingWrites()) return;
            new CommandRepository().submit("position", "record", token.getTokenId()).addOnCompleteListener(done -> {
                if (stamp != rankRequest || !valid(request) || !done.isSuccessful() || !done.getResult().isSuccess()) return;
                summary.setText(summary.getResources().getString(R.string.workspace_rank, done.getResult().getData()));
            });
        });
    }

    private static String serviceLabel(java.util.Map<String,Object> snapshot) {
        Object label = snapshot == null ? null : snapshot.get("name");
        return label instanceof String ? (String) label : "Vehicle service";
    }

    private <T> void watch(RecordFeed<T> feed, LinearLayout container, Consumer<RecordFeed.Page<T>> show) {
        int request = generation;
        card(container, "SYNC", "Checking records…", "Waiting for the server.", null, null);
        feeds.add(feed.observe(owner.getViewLifecycleOwner(), result -> {
            if (!valid(request)) return;
            container.removeAllViews();
            if (result.isSuccess()) show.accept(result.getData());
            else card(container, "UNAVAILABLE", "Waiting for confirmation", result.getMessage(),
                    "Retry", () -> open(page));
        }));
    }

    private <T> void older(LinearLayout parent, RecordFeed.Page<T> current, Consumer<RecordFeed.Page<T>> append) {
        if (!current.mayHaveMore()) return;
        ItemDashboardCardBinding more = card(parent, "HISTORY", "Earlier records", "Continue from this date.", null, null);
        set(more, "HISTORY", "Earlier records", "Continue from this date.", "Load more", () -> {
            more.cardAction.setEnabled(false);
            read(current.next(), more, next -> {
                if (more.getRoot().getParent() != parent) return;
                parent.removeView(more.getRoot());
                if (next.items.isEmpty()) NovaWorkspaceUi.section(parent, "End of records");
                else append.accept(next);
            });
        });
    }

    private void home() {
        heading("Hello, " + name, "Your vehicle services, all in one place.");
        if(passes==null)passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner);
        LinearLayout pulse = section();
        watch(RecordFeed.tokens(), pulse, head -> {
            stopRank();
            java.util.List<TokenModel> list = head.items;
            ItemDashboardCardBinding token = card(pulse, "QUEUE", "Checking your tokens…", "", null, null);
            TokenModel active = null;
            for (TokenModel recent : list) {
                if (!uid.equals(recent.getUserId()) || !Decisions.terminal(recent.getStatus())) continue;
                NovaWorkspaceUi.setting(pulse, "Recent activity", text(recent.getTokenNumber(), "Queue") + " · "
                        + recent.getStatus() + " · " + serviceLabel(recent.getSnapshot())
                        + "\nIssued " + date(recent.getCreatedAt()), R.drawable.ic_nova_clock,
                        () -> { visitFilter = "Past"; open(Page.BOOKINGS); });
                break;
            }
            for (TokenModel item : list) if (uid.equals(item.getUserId()) && CustomerDashboardPolicy.activeToken(item.getStatus())) { active = item; break; }
            if (active == null) { set(token, "WELCOME", list.size()>=50?"No active token in loaded records":"Skip the waiting room.", list.size()>=50?"Only the latest 50 tokens were checked. Review bookings before joining another queue.":"Choose a service to join a queue or book a visit.", list.size()>=50?"View bookings":"Explore services", list.size()>=50?()->{visitFilter="Active";open(Page.BOOKINGS);}:()->openCatalog("All")); return; }
            final TokenModel selected = active;
            final int request = generation;
            String title = text(selected.getTokenNumber(), "Active token");
            String vehicle=text(selected.getVehicleLabel(),"Vehicle not specified");
            String status=text(selected.getStatus(),"Unknown");
            String detail=serviceLabel(selected.getSnapshot())+"\n"+vehicle+" • "+status+(selected.getCounterId()==null?"":"\nBay reference: "+selected.getCounterId());
            boolean trackable=selected.getTokenId()!=null && selected.getQueueId()!=null;
            set(token,"ACTIVE TOKEN",title,detail,trackable?"Track token":null,()->queueDialogs.track(selected,()->{if(valid(request))open(Page.HOME);}));
            compact(token);
            addTimeline(token,status,true,selected.getArrivedAt()!=null);
            if(com.ubaid.queuepilot.utils.PassPolicy.canPresentToken(status, selected.getArrivedAt() != null)&&selected.getTokenId()!=null&&selected.getTokenId().matches("[A-Za-z0-9]{20}")) NovaWorkspaceUi.secondary(token,"QR pass",()->{if(valid(request))passes.show("T",selected.getTokenId(),title);});
            if ("WAITING".equals(status)) position(selected, token.cardPanel.findViewById(R.id.customerTimelineSummary));
        });
        NovaWorkspaceUi.section(ui.dashContent,"Quick actions");
        NovaWorkspaceUi.shortcuts(ui.dashContent,new String[]{"Join queue","Book visit","Garage","History"},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_bookings,R.drawable.ic_nova_car,R.drawable.ic_nova_clock},new Runnable[]{()->openCatalog("Join queue"),()->openCatalog("Book visit"),()->{historyPicker=false;open(Page.VEHICLES);},this::openHistoryPicker});
        NovaWorkspaceUi.section(ui.dashContent,"Upcoming appointment");
        LinearLayout upcoming = section();
        watch(RecordFeed.visits(), upcoming, head -> {
            java.util.List<AppointmentModel> list = head.items;
            ItemDashboardCardBinding appointment = card(upcoming, "APPOINTMENT", "Checking visits…", "", null, null);
            AppointmentModel next = null;
            long now = System.currentTimeMillis();
            for (AppointmentModel a : list) if (uid.equals(a.getUserId())&&a.getStartTime()!=null&&("CONFIRMED".equals(a.getStatus()) || "CHECKED_IN".equals(a.getStatus()) || "SERVING".equals(a.getStatus()))&&(next==null||a.getStartTime().compareTo(next.getStartTime())<0))next=a;
            if(next==null)set(appointment,"APPOINTMENT",list.size()>=50?"No upcoming visits in loaded records":"No upcoming visits",list.size()>=50?"Only 50 appointments were checked.":"Plan your next service.","Book visit",()->openCatalog("Book visit"));
            else set(appointment,"UPCOMING VISIT",date(next.getStartTime()),serviceLabel(next.getSnapshot())+"\n"+text(next.getVehicleLabel(),"Vehicle not specified")+" • "+next.getStatus()+(list.size()>=50?" • From loaded records":""),"View appointments","CHECKED_IN".equals(next.getStatus())?()->{visitFilter="Active";open(Page.BOOKINGS);}:this::openVisits);
            compact(appointment);
        });
    }
    private int dp(int n){return Math.round(n*owner.getResources().getDisplayMetrics().density);}
    private void compact(ItemDashboardCardBinding row){
        row.cardPanel.setPadding(dp(12),dp(12),dp(12),dp(12));
        row.cardIcon.getLayoutParams().width=dp(38);row.cardIcon.getLayoutParams().height=dp(38);row.cardIcon.requestLayout();
        LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)row.cardBody.getLayoutParams();p.topMargin=dp(7);row.cardBody.setLayoutParams(p);
    }
    private void addTimeline(ItemDashboardCardBinding row,String status,boolean hero,boolean arrived){
        if(!CustomerDashboardPolicy.activeToken(status)&&!"COMPLETED".equals(status))return;
        View timeline=owner.getLayoutInflater().inflate(R.layout.item_customer_timeline,row.cardPanel,false);
        int index=row.cardPanel.indexOfChild((View)row.cardAction.getParent());row.cardPanel.addView(timeline,index);
        int phase="COMPLETED".equals(status)?4:"SERVING".equals(status)?3:arrived?2:"CALLED".equals(status)?1:0;
        int[] bars={R.id.customerStepWaiting,R.id.customerStepCalled,R.id.customerStepArrived,R.id.customerStepServing,R.id.customerStepDone};
        int[] labels={R.id.customerLabelWaiting,R.id.customerLabelCalled,R.id.customerLabelArrived,R.id.customerLabelServing,R.id.customerLabelDone};
        int inactive=hero?0xff505584:androidx.core.content.ContextCompat.getColor(owner.requireContext(),R.color.nova_outline_variant);
        int active=hero?0xff22d3ee:androidx.core.content.ContextCompat.getColor(owner.requireContext(),R.color.nova_secondary);
        int ink=hero?0xffe0e7ff:androidx.core.content.ContextCompat.getColor(owner.requireContext(),R.color.nova_on_surface_variant);
        for(int i=0;i<bars.length;i++) {timeline.findViewById(bars[i]).setBackgroundTintList(android.content.res.ColorStateList.valueOf(i<=phase?active:inactive));android.widget.TextView label=timeline.findViewById(labels[i]);label.setTextColor(ink);if(i==phase)label.setTypeface(label.getTypeface(),android.graphics.Typeface.BOLD);}
        android.widget.TextView summary=timeline.findViewById(R.id.customerTimelineSummary);summary.setTextColor(ink);
        summary.setVisibility(hero?View.VISIBLE:View.GONE);summary.setText("WAITING".equals(status)?"Personal ETA unavailable":status.equals("CALLED")?(arrived?"Arrival verified":"Your turn has been called"):"Service in progress");
        timeline.setContentDescription("Token progress: "+(phase==2?"Arrived":status));
    }
    private void catalog() {
        heading(orgId == null ? "Service centers" : "Services", orgId == null ? "Choose an automotive service center." : orgName + " • " + ("All".equals(catalogMode)?"Find the right care":catalogMode));
        ItemDashboardCardBinding loading = card("CATALOG", "Loading…", "Checking published records.", null, null);
        ConnectivityMonitor.State state = ConnectivityMonitor.current(owner.requireContext());
        if (state == ConnectivityMonitor.State.OFFLINE) {
            savedCatalog();
            return;
        }
        if (state == ConnectivityMonitor.State.UNVALIDATED) {
            card("CONNECTION", "Connection uncertain", "You can browse recent saved details.", "Browse saved", this::savedCatalog);
        }
        if (orgId == null) read(catalogData.centers(), loading, list -> {
            organizationRows = list; catalogLoaded = true; renderCatalog();
        }); else read(catalogData.services(orgId), loading, list -> {
            serviceRows = list; catalogLoaded = true; renderCatalog();
        });
    }
    private void savedCatalog() {
        generation++;
        catalogLoaded = false;
        ui.dashContent.removeAllViews();
        ui.dashSearchLayout.setVisibility(View.GONE);
        heading(orgId == null ? "Saved centers" : "Saved services", orgId == null ? "Offline catalog" : orgName);
        if (orgId != null) card("CENTER", orgName, "View other saved centers.", "Change center", () -> {
            orgId = null; orgName = null; savedCatalog();
        });
        ItemDashboardCardBinding loading = card("SAVED", "Opening recent catalog…", "", null, null);
        read(orgId == null ? catalogData.readSavedOrganizations() : catalogData.readSavedServices(orgId), loading, snapshot -> {
            String time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(new java.util.Date(snapshot.getFetchedAtMillis()));
            set(loading, "READ ONLY", "Saved " + time,
                    "Availability may have changed. Reconnect to join or book.", "Retry live catalog", () -> open(Page.SERVICES));
            if (snapshot.getEntries().isEmpty()) card("SAVED", "No published entries", "", null, null);
            for (CatalogEntry item : snapshot.getEntries()) {
                if (orgId == null) card("CENTER", item.getName(), "", "Saved services", () -> {
                    orgId = item.getId(); orgName = item.getName(); savedCatalog();
                });
                else card("SERVICE", item.getName(), item.getDurationMinutes() == null
                        ? "Duration unavailable" : item.getDurationMinutes() + " min", null, null);
            }
        });
    }

    private boolean offered(ServiceModel item) {
        return item != null && orgId != null && orgId.equals(item.getOrganizationId())
                && Boolean.TRUE.equals(item.getIsActive()) && item.getServiceId() != null
                && CustomerDashboardPolicy.offers(catalogMode, item.getSupportsWalkIns(), item.getSupportsAppointments());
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
                    suppressSearch=true; navigation.clearSearch(); suppressSearch=false;
                    categoryFilter="All"; orgId = o.getOrganizationId(); orgName = text(o.getName(), orgId); open(Page.SERVICES);
                });
            }
        } else {
            card("SELECTED CENTER", orgName, "Browse the latest published service details.", "Change center", () -> { suppressSearch=true; navigation.clearSearch(); suppressSearch=false;
                orgId = null; orgName = null; categoryFilter="All"; open(Page.SERVICES); });
            java.util.LinkedHashSet<String> cats=new java.util.LinkedHashSet<>();cats.add("All");for(ServiceModel item:serviceRows)
                if (offered(item)) cats.add(text(item.getCategory(),"Other"));
            if(!cats.contains(categoryFilter))categoryFilter="All";
            NovaWorkspaceUi.filters(ui.dashContent,cats.toArray(new String[0]),categoryFilter,selected->{categoryFilter=selected;renderCatalog();});
            for (ServiceModel s : serviceRows) {
                if (!offered(s)) continue;
                if(!"All".equals(categoryFilter)&&!categoryFilter.equals(text(s.getCategory(),"Other")))continue;
                if (!CustomerDashboardPolicy.matches(query, s.getName(), s.getCategory(), s.getDescription())) continue;
                count++;
                String duration = s.getEstimatedDurationMinutes() == null ? "Duration unavailable" : s.getEstimatedDurationMinutes() + " min estimated";
                String options = (Boolean.TRUE.equals(s.getSupportsAppointments()) ? "Appointments offered" : "No appointments offered") + " • " + (Boolean.TRUE.equals(s.getSupportsWalkIns()) ? "Walk-ins offered" : "No walk-ins offered");
                ItemDashboardCardBinding serviceCard = card(text(s.getCategory(), "SERVICE"), text(s.getName(), "Service"), CustomerDashboardPolicy.price(s.getPriceMinorUnits(), s.getCurrencyCode()) + " • " + duration + "\n" + text(s.getDescription(), "No description published.") + "\n" + options + "\nVehicles: " + (s.getSupportedVehicleTypes()==null?"Not published":android.text.TextUtils.join(", ",s.getSupportedVehicleTypes())), Boolean.TRUE.equals(s.getSupportsWalkIns()) && !"Book visit".equals(catalogMode) ? "Join queue" : null, () -> { int request=generation; queueDialogs.join(s,()->{if(valid(request)){visitFilter="Active";go(R.id.dash_bookings,Page.BOOKINGS);}}); });
                compact(serviceCard);
                if(Boolean.TRUE.equals(s.getSupportsAppointments()) && !"Join queue".equals(catalogMode)) { final int request=generation; NovaWorkspaceUi.secondary(serviceCard,"Book visit",()->{if(valid(request))appointmentDialogs.book(s,()->{if(valid(request)){visitFilter="Upcoming";go(R.id.dash_bookings,Page.BOOKINGS);}});}); }
            }
        }
        if (count == 0) card("CATALOG", query.trim().isEmpty() ? "No matching services yet" : "No matching results", query.trim().isEmpty() ? "Try another category or booking type." : "Try a different search.", null, null);
        if (orgId == null) catalogPage(organizationRows, rows -> organizationRows = rows);
        else catalogPage(serviceRows, rows -> serviceRows = rows);
    }

    private <T> void catalogPage(List<T> rows, Consumer<List<T>> replace) {
        if (!ServerPage.canContinue(rows)) return;
        ItemDashboardCardBinding more = card("CATALOG", "More results", "", null, null);
        set(more, "CATALOG", "Check the next page", "Search and filters apply to the current page. Refresh to start over.",
                "Next page", () -> {
                    catalogLoaded = false;
                    more.cardAction.setEnabled(false);
                    read(ServerPage.next(rows), more, next -> {
                        if (next.isEmpty()) {
                            set(more, "CATALOG", "End of results", "No more records.", "Start over", () -> open(page));
                            catalogLoaded = true;
                            return;
                        }
                        replace.accept(next);
                        catalogLoaded = true;
                        renderCatalog();
                        ui.dashScroll.scrollTo(0, 0);
                    });
                });
    }
    private void bookings() {
        if(passes==null)passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner);
        heading("Visits", "Your active, upcoming and past service records");
        NovaWorkspaceUi.filters(ui.dashContent, new String[]{"Active", "Upcoming", "Past"}, visitFilter, selected -> {
            visitFilter = selected;
            open(Page.BOOKINGS);
        });
        if (!"Upcoming".equals(visitFilter)) {
            LinearLayout tokens = section();
            watch(RecordFeed.tokens(), tokens, head -> tokenRows(tokens, head));
        }
        LinearLayout visits = section();
        watch(RecordFeed.visits(), visits, head -> appointmentRows(visits, head));
        NovaWorkspaceUi.setting(ui.dashContent, "Find a service", "Explore service centers",
                R.drawable.ic_nova_services, () -> openCatalog("All"));
    }

    private boolean included(String status) {
        Decisions.History bucket = Decisions.bucket(status);
        return bucket.name().equalsIgnoreCase(visitFilter)
                || (bucket == Decisions.History.REVIEW && "Past".equals(visitFilter));
    }

    private void emptyVisits(LinearLayout rows, boolean more, String type) {
        if (rows.getChildCount() == 0 && !more) {
            NovaWorkspaceUi.section(rows, "No " + visitFilter.toLowerCase(java.util.Locale.ROOT) + " " + type);
        }
    }

    private void tokenRows(LinearLayout tokenSection, RecordFeed.Page<TokenModel> batch) {
            java.util.List<TokenModel> list = batch.items;
            for (TokenModel item : list) {
                if(!uid.equals(item.getUserId()) || !included(item.getStatus()))continue;
                ItemDashboardCardBinding row=card(tokenSection,"TOKEN • "+text(item.getStatus(),"UNKNOWN"),text(item.getTokenNumber(),"Token"),serviceLabel(item.getSnapshot())+"\n"+text(item.getVehicleLabel(),"Vehicle not specified")+"\n"+date(item.getCreatedAt()),item.getTokenId()!=null&&item.getQueueId()!=null?(CustomerDashboardPolicy.activeToken(item.getStatus())?"Track service":"View details"):null,()->{int request=generation;queueDialogs.track(item,()->{if(valid(request))open(Page.BOOKINGS);});});
                compact(row);addTimeline(row,item.getStatus(),false,item.getArrivedAt()!=null);
                final int request=generation;
                if(com.ubaid.queuepilot.utils.PassPolicy.canPresentToken(item.getStatus(), item.getArrivedAt() != null)&&item.getTokenId()!=null&&item.getTokenId().matches("[A-Za-z0-9]{20}"))NovaWorkspaceUi.secondary(row,"Show QR",()->{if(valid(request))passes.show("T",item.getTokenId(),text(item.getTokenNumber(),"Token"));});
            }
            emptyVisits(tokenSection, batch.mayHaveMore(), "queue tokens");
            older(tokenSection, batch, next -> tokenRows(tokenSection, next));
    }

    private void appointmentRows(LinearLayout appointmentSection, RecordFeed.Page<AppointmentModel> batch) {
            java.util.List<AppointmentModel> list = batch.items;
            for(AppointmentModel item:list){
                if(!uid.equals(item.getUserId()) || !included(item.getStatus()))continue;
                ItemDashboardCardBinding row=card(appointmentSection,"VISIT • "+text(item.getStatus(),"UNKNOWN"),date(item.getStartTime()),serviceLabel(item.getSnapshot())+"\n"+text(item.getVehicleLabel(),"Vehicle not specified")+"\nEnd: "+date(item.getEndTime()),item.getAppointmentId()!=null?"View visit":null,()->{int request=generation;appointmentDialogs.manage(item,()->{if(valid(request))open(Page.BOOKINGS);});});
                compact(row);
                final int request=generation;
                if("CONFIRMED".equals(item.getStatus())&&item.getAppointmentId()!=null)NovaWorkspaceUi.secondary(row,"Show QR",()->{if(!valid(request))return;passes.show("A",item.getAppointmentId(),date(item.getStartTime()));});
            }
            emptyVisits(appointmentSection, batch.mayHaveMore(), "appointments");
            older(appointmentSection, batch, next -> appointmentRows(appointmentSection, next));
    }

    private LinearLayout section() {
        LinearLayout container = new LinearLayout(owner.requireContext()); container.setOrientation(LinearLayout.VERTICAL);
        ui.dashContent.addView(container, new LinearLayout.LayoutParams(-1, -2)); return container;
    }
    private void vehicleList() {
        heading(historyPicker?"Service history":"My garage", historyPicker?"Choose a vehicle to view completed services.":"Register and manage your vehicles.");
        ItemDashboardCardBinding loading = card("VEHICLES", "Loading…", "Checking your vehicles.", null, null);
        read(RecordFeed.garage().first(), loading, batch -> {
            garagePage = batch;
            vehicleRows = new ArrayList<>(batch.items); garageLoaded = true; renderGarage();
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
            String type = v.getVehicleType();
            int art = "CAR".equals(type) ? R.drawable.atelier_sedan : "SUV".equals(type) ? R.drawable.atelier_suv :
                    "PICKUP".equals(type) ? R.drawable.atelier_pickup : "MOTORCYCLE".equals(type) ? R.drawable.atelier_motorcycle : 0;
            if (art != 0) {
                android.widget.ImageView image = new android.widget.ImageView(owner.requireContext());
                image.setImageResource(art);
                image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.cardPanel.addView(image, 0, new LinearLayout.LayoutParams(-1, dp(118)));
            }
            if(!historyPicker&&v.getVehicleId()!=null)NovaWorkspaceUi.secondary(row,"More",()->{if(valid(request))vehicleActions(v,refresh,request);});
        }
        if(shown==0)card("GARAGE",vehicleRows.isEmpty()?"No vehicles registered":"No matching vehicles",vehicleRows.isEmpty()?"Add your first vehicle to get started.":"Try another search.",null,null);
        if (garagePage != null) older(ui.dashContent, garagePage, batch -> {
            garagePage = batch;
            vehicleRows.addAll(batch.items);
            renderGarage();
        });
        if (shown > 0) NovaWorkspaceUi.section(ui.dashContent, "Illustrations represent vehicle categories.");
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
        heading("Service history", "Completed services for your selected vehicle.");
        card("GARAGE", "Your vehicle", "Return to your vehicle list.", "Back to garage", () -> open(Page.VEHICLES));
        LinearLayout records = section();
        watch(RecordFeed.history(historyVehicleId), records, head -> historyRows(records, head));
    }

    private void historyRows(LinearLayout parent, RecordFeed.Page<ServiceRecordModel> batch) {
        if (batch.items.isEmpty()) card(parent, "HISTORY", "No completed services",
                "Completed records for this vehicle will appear here.", null, null);
        for (ServiceRecordModel record : batch.items) {
            if (!uid.equals(record.getUserId()) || !historyVehicleId.equals(record.getVehicleId())) continue;
            card(parent, "COMPLETED", text(record.getServiceName(), "Vehicle service"),
                    date(record.getCompletedAt()) + "\n" + text(record.getServiceNotes(), "No service notes."), null, null);
        }
        older(parent, batch, next -> historyRows(parent, next));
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
        NovaWorkspaceUi.setting(ui.dashContent,"Appearance","Midnight, Platinum or system default",R.drawable.ic_nova_moon,()->NovaWorkspaceUi.appearance(owner.requireContext()));
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","Account messages and alerts",R.drawable.ic_dash_bell,()->open(Page.NOTIFICATIONS));
        NovaWorkspaceUi.setting(ui.dashContent, "Help and support", "Using this workspace", R.drawable.ic_nova_info,
                () -> NovaWorkspaceUi.help(owner.requireContext(), "Customer"));
        NovaWorkspaceUi.setting(ui.dashContent,"Account access","Revalidate your session",R.drawable.ic_nova_shield,recheck);
        NovaWorkspaceUi.section(ui.dashContent,"Workspace & session");
        NovaWorkspaceUi.setting(ui.dashContent,"Switch workspace","Authenticate with another authorized account",R.drawable.ic_nova_switch,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Switch workspace?").setMessage("Your current session and private cached alerts will be cleared.").setPositiveButton("Continue",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
        NovaWorkspaceUi.setting(ui.dashContent,"Sign out","End your current session",R.drawable.ic_nova_shield,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Sign out?").setPositiveButton("Sign out",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
    }
    private void ai() {
        heading("Nova", "Intelligence unavailable");
        com.ubaid.queuepilot.views.NovaIntelligence.show(ui.dashContent, R.string.intelligence_customer);

    }

}
