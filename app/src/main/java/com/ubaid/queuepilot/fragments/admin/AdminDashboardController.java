package com.ubaid.queuepilot.fragments.admin;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.ubaid.queuepilot.R;
import com.ubaid.queuepilot.views.WorkspaceNavigation;
import com.ubaid.queuepilot.views.NovaWorkspaceUi;
import com.ubaid.queuepilot.fragments.shared.QueueOperationsDialogs;
import com.ubaid.queuepilot.fragments.shared.AppointmentOperationsDialogs;
import com.ubaid.queuepilot.utils.QueueOperatorPolicy;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import com.ubaid.queuepilot.databinding.LayoutAdminWorkspaceBinding;
import com.ubaid.queuepilot.databinding.ItemDashboardCardBinding;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.AccountAccessPolicy;
import com.ubaid.queuepilot.utils.CustomerDashboardPolicy;
import com.ubaid.queuepilot.utils.StaffDashboardPolicy;
import com.ubaid.queuepilot.utils.AdminDashboardPolicy;
import java.text.DateFormat;
import java.util.*;
import java.util.function.Consumer;

/** Organization administration workspace with transactional queue operations. */
public final class AdminDashboardController {
    private enum Page { HOME, SERVICES, TEAM, OPERATIONS, QUEUES, TOKENS, VISITS, BAYS, FEEDBACK, RECORDS, AUDIT, ANALYTICS, NOTIFICATIONS, ACCOUNT, MORE, AI }
    private final Fragment owner;
    private final CatalogEditor catalogEditor;
    private final BayEditor bayEditor;
    private OrganizationModel currentOrganization;
    private final FrameLayout host;
    private final LayoutAdminWorkspaceBinding ui;
    private final String uid, org, name;
    private final Runnable changeOrganization, signOut, recheck, editProfile;
    private final UserRepository users = new UserRepository();
    private final MembershipRepository memberships = new MembershipRepository();
    private final OrganizationRepository organizations = new OrganizationRepository();
    private final ServiceRepository services = new ServiceRepository();
    private final QueueRepository queues = new QueueRepository();
    private final QueueOperationsRepository queueOps = new QueueOperationsRepository();
    private final QueueOperationsDialogs queueDialogs;
    private final AppointmentOperationsDialogs visitDialogs;
    private final com.ubaid.queuepilot.fragments.shared.WalkInDialogs walkIns;
    private final com.ubaid.queuepilot.fragments.shared.PassScannerDialogs scanner;
    private final com.ubaid.queuepilot.fragments.shared.NovaPassDialogs passes;
    private String chosenQueueDay;
    private final AdminDashboardRepository admin = new AdminDashboardRepository();
    private final AuditLogRepository audit = new AuditLogRepository();
    private final TokenRepository tokens = new TokenRepository();
    private final NotificationRepository notifications = new NotificationRepository();
    private final Map<View, String> searchRows = new LinkedHashMap<>();
    private String orgName, zoneId, queueService, queueId, queueDay;
    private Page page = Page.HOME;
    private final WorkspaceObserver observer;
    private final WorkspaceNavigation<Page> navigation;
    private int generation;
    private int analyticsDays=7;
    private String analyticsService;
    private final OperationsEditor editor;
    private String analyticsTab="Overview";
    private boolean closed, suppressSearch;

    public AdminDashboardController(Fragment owner, FrameLayout host, String name, String organizationId,
            Runnable changeOrganization, Runnable signOut, Runnable recheck, Runnable editProfile) {
        this.owner = owner; this.editor = new OperationsEditor(owner.requireContext()); this.bayEditor=new BayEditor(owner); this.walkIns=new com.ubaid.queuepilot.fragments.shared.WalkInDialogs(owner); this.scanner=new com.ubaid.queuepilot.fragments.shared.PassScannerDialogs(owner); this.passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner); this.queueDialogs = new QueueOperationsDialogs(owner); this.visitDialogs = new AppointmentOperationsDialogs(owner); this.catalogEditor = new CatalogEditor(owner); this.host = host; this.org = organizationId;
        this.uid = FirebaseManager.getInstance().getCurrentUserId(); this.name = CustomerDashboardPolicy.text(name, "Administrator");
        this.changeOrganization = changeOrganization; this.signOut = signOut; this.recheck = recheck; this.editProfile=editProfile;
        ui = LayoutAdminWorkspaceBinding.inflate(owner.getLayoutInflater(), host, false);
        host.addView(ui.getRoot());
        observer = new WorkspaceObserver(owner.getViewLifecycleOwner(), ui.getRoot(), "ADMIN", org,
                () -> {
                    if (valid(generation) && (page == Page.HOME || page == Page.VISITS || page == Page.QUEUES || page == Page.TOKENS || page == Page.BAYS || page == Page.ANALYTICS)) open(page);
                }, recheck, () -> {
                    if (!valid(generation)) return;
                    if (page == Page.NOTIFICATIONS) open(page); else refreshInboxBadge();
                });
        navigation = new WorkspaceNavigation<>(ui.getRoot(), Page.HOME, this::open);
        navigation.tab(Page.HOME, R.id.admin_home);
        navigation.tab(Page.OPERATIONS, R.id.admin_operations);
        navigation.tab(Page.ANALYTICS, R.id.admin_analytics);
        navigation.tab(Page.MORE, R.id.admin_more);

        ui.dashAi.setOnClickListener(v -> open(Page.AI));
        ui.dashBack.setOnClickListener(v -> handleBack());
        ui.dashProfile.setOnClickListener(v -> open(Page.ACCOUNT));
        ui.dashNotifications.setOnClickListener(v -> open(Page.NOTIFICATIONS));
        ui.dashRefresh.setOnClickListener(v -> open(page));
        ui.dashSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { if (!suppressSearch) filter(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        open(Page.HOME);
    }
    public android.os.Bundle snapshot() {
        android.os.Bundle b=new android.os.Bundle();b.putString("uid",uid);b.putString("role","admin");b.putString("scope",org);b.putString("page",page.name());b.putString("queueService",queueService);b.putString("queueId",queueId);b.putString("queueDay",queueDay);b.putString("chosenQueueDay",chosenQueueDay);b.putInt("analyticsDays",analyticsDays);b.putString("analyticsService",analyticsService);b.putString("analyticsTab",analyticsTab);navigation.save(b); return b;
    }
    public void restore(android.os.Bundle b) {
        if (b == null || !com.ubaid.queuepilot.utils.AccountAccessPolicy.restores(uid, "admin", org,
                b.getString("uid"), b.getString("role"), b.getString("scope"))) return;
        try { queueService=b.getString("queueService");queueId=b.getString("queueId");queueDay=b.getString("queueDay");chosenQueueDay=b.getString("chosenQueueDay");analyticsService=b.getString("analyticsService");analyticsDays=b.getInt("analyticsDays",7); if(analyticsDays!=1 && analyticsDays!=7 && analyticsDays!=30)analyticsDays=7; analyticsTab=b.getString("analyticsTab","Overview"); if(!Arrays.asList("Overview","Queues","Visits","Performance").contains(analyticsTab))analyticsTab="Overview"; navigation.restore(b); open(Page.valueOf(b.getString("page","HOME"))); } catch(IllegalArgumentException e) { open(Page.HOME); }
    }
    public void close() { observer.close(); editor.close(); bayEditor.close(); scanner.close(); walkIns.close(); passes.close(); visitDialogs.close(); queueDialogs.close(); catalogEditor.close(); closed = true; generation++; searchRows.clear(); host.removeAllViews(); }
    private boolean valid(int request) {
        return !closed && request == generation && uid != null && owner.isAdded() && owner.getView() != null
                && uid.equals(FirebaseManager.getInstance().getCurrentUserId());
    }
    public void inbox() {
        if (valid(generation)) open(Page.NOTIFICATIONS);
    }

    public boolean handleBack() {
        return navigation.back();
    }
    private void go(int id, Page target) {
        open(target);
    }
    private static String text(String v, String fallback) { return CustomerDashboardPolicy.text(v, fallback); }
    private void heading(String title, String subtitle) { ui.dashTitle.setText(title); ui.dashSubtitle.setText(subtitle);
        ui.dashTitle.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(ui.getRoot().getContext(), R.font.plus_jakarta_bold));
        androidx.core.view.ViewCompat.setAccessibilityHeading(ui.dashTitle, true);
        androidx.core.view.ViewCompat.setAccessibilityPaneTitle(ui.dashScroll, title); }
    private void clear() { searchRows.clear(); ui.dashContent.removeAllViews(); }
    private ItemDashboardCardBinding card(String label, String title, String body, String action, Runnable click) {
        ItemDashboardCardBinding row = ItemDashboardCardBinding.inflate(owner.getLayoutInflater(), ui.dashContent, false);
        set(row, label, title, body, action, click); ui.dashContent.addView(row.getRoot()); return row;
    }
    private void set(ItemDashboardCardBinding row, String label, String title, String body, String action, Runnable click) {
        row.cardEyebrow.setText(label); row.cardTitle.setText(title); row.cardBody.setText(body);
        NovaWorkspaceUi.style(row,label,title);
        row.cardAction.setText(action == null ? "" : action);
        row.cardAction.setVisibility(action != null && click != null ? View.VISIBLE : View.GONE);
        final int request = generation;
        row.cardAction.setOnClickListener(v -> { if (click != null && valid(request)) click.run(); });
        NovaWorkspaceUi.primary(row);
    }
    private void searchable(ItemDashboardCardBinding row, String... fields) {
        StringBuilder combined = new StringBuilder();
        for (String field : fields) if (field != null) combined.append(field).append(' ');
        searchRows.put(row.getRoot(), combined.toString()); filter();
    }
    private void filter() {
        if (!valid(generation)) return;
        String query = ui.dashSearch.getText() == null ? "" : ui.dashSearch.getText().toString();
        for (Map.Entry<View,String> e : searchRows.entrySet()) e.getKey().setVisibility(
                CustomerDashboardPolicy.matches(query, e.getValue()) ? View.VISIBLE : View.GONE);
    }
    private String date(Timestamp stamp) {
        if (stamp == null) return "Time unavailable";
        DateFormat fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        fmt.setTimeZone(StaffDashboardPolicy.zone(zoneId)); return fmt.format(stamp.toDate());
    }
    private <T> void request(Task<RepositoryResult<T>> task, Consumer<T> success, Consumer<RepositoryResult<T>> failure) {
        final int request = generation;
        task.addOnCompleteListener(done -> {
            if (!valid(request)) return;
            RepositoryResult<T> result = done.isSuccessful() ? done.getResult() : null;
            if (result != null && result.isSuccess() && result.getData() != null) success.accept(result.getData());
            else failure.accept(result);
        });
    }
    private String error(RepositoryResult<?> result) { return result == null ? "Check your connection and try again." : text(result.getMessage(), "Try again."); }
    private void unavailable(String message) {
        generation++; clear();
        heading("Access unavailable", "No new administrator data can be confirmed.");
        card("ACCESS", "Could not verify this workspace", message, "Check account access", recheck);
        card("ACCOUNT", "Sign out securely", "Return to the sign-in screen.", "Sign out", signOut);
    }
    private void dataFailure(RepositoryResult<?> result) {
        generation++; clear();
        if (result != null && (result.getError() == RepositoryError.PERMISSION_DENIED || result.getError() == RepositoryError.NOT_AUTHENTICATED
                || result.getError() == RepositoryError.SESSION_CHANGED || result.getError() == RepositoryError.ACCOUNT_UNAVAILABLE)) {
            unavailable("The server did not authorize this request. Check your membership and account."); return;
        }
        card("UNAVAILABLE", "Couldn't load these records", error(result), "Retry", () -> open(page));
    }
    private void open(Page next) {
        editor.close();
        bayEditor.close();
        catalogEditor.close();
        scanner.close(); walkIns.close(); passes.close();
        visitDialogs.close();
        queueDialogs.close();
        if (closed) return;
        if (!valid(generation)) { recheck.run(); return; }
        suppressSearch = true;
        try { navigation.show(next); } finally { suppressSearch = false; }
        ui.dashBack.setVisibility(next == Page.HOME ? View.GONE : View.VISIBLE);
        ui.dashMark.setVisibility(next == Page.HOME ? View.VISIBLE : View.GONE);
        ui.dashAi.setVisibility(next==Page.AI?View.GONE:View.VISIBLE);
        page = next; generation++; clear();
        ui.dashSearch.clearFocus(); ui.dashScroll.scrollTo(0,0);
        ui.dashSearchLayout.setVisibility(next == Page.ACCOUNT || next == Page.HOME || next == Page.NOTIFICATIONS || next == Page.MORE || next == Page.AI || next == Page.OPERATIONS || next == Page.ANALYTICS ? View.GONE : View.VISIBLE);
        ui.dashRefresh.setVisibility(next==Page.AI || next==Page.MORE ? View.GONE : View.VISIBLE);
        heading("Admin workspace", "Checking your service center access…");
        // The heading already reports the access check. Avoid inflating a temporary
        // action card for every navigation while the three server reads are in flight.
        if (!StaffDashboardPolicy.validId(org)) { unavailable("Invalid service center ID."); return; }
        request(users.getMyProfile(), profile -> {
            if (!uid.equals(profile.getUid()) || !"ADMIN".equals(profile.getRole()) || !"ACTIVE".equals(profile.getAccountStatus())) {
                unavailable("Your administrator account is not active."); return;
            }
            request(memberships.getMyMembership(org), member -> {
                if (!AccountAccessPolicy.membershipAllowed(uid, org, "ADMIN", member.getUserId(), member.getOrganizationId(), member.getRole(), member.getIsActive())) {
                    unavailable("No matching active administrator membership."); return;
                }
                request(organizations.getOrganization(org), organization -> {
                    if (!org.equals(organization.getOrganizationId()) || !Boolean.TRUE.equals(organization.getIsActive()) || !"AUTOMOTIVE".equals(organization.getIndustry())) {
                        unavailable("This service center is not active."); return;
                    }
                    currentOrganization = organization; orgName = text(organization.getName(), org); zoneId = organization.getTimeZone();
                    clear();
                    switch (next) {
                        case HOME: home(); refreshInboxBadge(); break;
                        case SERVICES: serviceList(); break;
                        case TEAM: teamList(); break;
                        case OPERATIONS: operations(); break;
                        case QUEUES: queueList(); break;
                        case TOKENS: tokenList(); break;
                        case VISITS: visitList(); break;
                        case BAYS: bayList(); break;
                        case FEEDBACK: feedbackList(); break;
                        case RECORDS: recordsList(); break;
                        case AUDIT: auditList(); break;
                        case ANALYTICS: analytics(); break;
                        case NOTIFICATIONS: notificationList(); break;
                        case ACCOUNT: account(); break;
                        case MORE: more(); break;
                        case AI: ai(); break;
                    }
                }, r -> unavailable(error(r)));
            }, r -> unavailable(error(r)));
        }, r -> unavailable(error(r)));
    }
    private void home() {
        heading("Center overview", orgName + " · Today");
        ItemDashboardCardBinding activity=card("OPERATIONS OVERVIEW", "Loading today's activity…", "Reading today's queue counters.", "View analytics", () -> open(Page.ANALYTICS));
        NovaWorkspaceUi.section(ui.dashContent,"At a glance");
        LinearLayout first=NovaWorkspaceUi.metrics(ui.dashContent,new String[]{"Active services","Occupied / active bays"},new String[]{"…","…"},new int[]{R.drawable.ic_nova_wrench,R.drawable.ic_nova_services});
        LinearLayout second=NovaWorkspaceUi.metrics(ui.dashContent,new String[]{"Active staff","Confirmed visits"},new String[]{"…","…"},new int[]{R.drawable.ic_dash_person,R.drawable.ic_nova_bookings});
        NovaWorkspaceUi.section(ui.dashContent, "Requires attention");
        ItemDashboardCardBinding attention = card("BAYS", "Checking holds…", "Reviewing bay references", null, null);
        request(admin.listBays(org), bays -> {
            int unresolved = 0;
            for (CounterModel bay : bays) {
                if (org.equals(bay.getOrganizationId()) && bay.getCurrentTokenId() != null && bay.getOccupancy() == null) unresolved++;
            }
            set(attention, "BAYS", unresolved == 0 ? "No unresolved references found" : unresolved + " references to review",
                    bays.size() == 50 ? "First 50 bays checked." : "Current bay records for this center.",
                    "Review bays", () -> open(Page.BAYS));
        }, failure -> set(attention, "BAYS", "Checks unavailable", error(failure), "Retry", () -> open(Page.HOME)));
        NovaWorkspaceUi.section(ui.dashContent,"Manage center");
        int requestId=generation;
        NovaWorkspaceUi.shortcuts(ui.dashContent,new String[]{"Services","Team","Bays","Queues"},new int[]{R.drawable.ic_nova_wrench,R.drawable.ic_dash_person,R.drawable.ic_nova_services,R.drawable.ic_nova_ticket},new Runnable[]{()->{if(valid(requestId))open(Page.SERVICES);},()->{if(valid(requestId))open(Page.TEAM);},()->{if(valid(requestId))open(Page.BAYS);},()->{if(valid(requestId)){chosenQueueDay=null;open(Page.QUEUES);}}});
        NovaWorkspaceUi.section(ui.dashContent,"Center information");
        setting(orgName,"Edit public center details",R.drawable.ic_nova_wrench,()->catalogEditor.organization(org,currentOrganization,()->open(Page.HOME)));
        setting("Service scheduling","Configure appointment slots by service bay",R.drawable.ic_nova_bookings,()->open(Page.BAYS));
        com.ubaid.queuepilot.analytics.AnalyticsReport.Window today=
                new com.ubaid.queuepilot.analytics.AnalyticsReport.Window(System.currentTimeMillis(),1);
        request(new BusinessAnalyticsRepository().load(org,today),report->{
            boolean incomplete=report.partial||report.invalid>0;
            String detail="Finished today "+report.tokensFinished+" • Waiting now "+report.currentWaiting
                    +"\nCalled "+report.currentCalled+" • Serving "+report.currentServing+"\nChecked in "+report.currentVisits+" • Visits completed today "+report.visitsFinished;
            set(activity,"OPERATIONS OVERVIEW",incomplete?"Partial activity":report.issued+" tokens issued today",
                    incomplete?"Review data coverage in analytics.":detail,"View analytics",()->open(Page.ANALYTICS));
            NovaWorkspaceUi.metricValue(first,1,incomplete?"—":report.occupiedBays+" / "+report.activeBays);
            NovaWorkspaceUi.metricValue(second,1,incomplete?"—":String.valueOf(report.confirmed));
        },r->{
            set(activity,"OPERATIONS OVERVIEW","Activity unavailable","Refresh to check activity.","Retry",()->open(Page.HOME));
            NovaWorkspaceUi.metricValue(first,1,"—");
            NovaWorkspaceUi.metricValue(second,1,"—");
        });
        request(services.listOrganizationServices(org),list->{int n=0;for(ServiceModel x:list)if(org.equals(x.getOrganizationId())&&Boolean.TRUE.equals(x.getIsActive()))n++;NovaWorkspaceUi.metricValue(first,0,n+(list.size()>=50?"+":""));},r->NovaWorkspaceUi.metricValue(first,0,"—"));
        request(admin.listMemberships(org),list->{int n=0;for(MembershipModel x:list)if(org.equals(x.getOrganizationId())&&"STAFF".equals(x.getRole())&&Boolean.TRUE.equals(x.getIsActive()))n++;NovaWorkspaceUi.metricValue(second,0,n+(list.size()>=50?"+":""));},r->NovaWorkspaceUi.metricValue(second,0,"—"));
        note(ui.dashContent,"Confirmed visits use today’s center date. A plus sign indicates a partial list.");
    }
    private void setting(String title,String detail,int icon,Runnable action){
        final int requestId=generation;
        NovaWorkspaceUi.setting(ui.dashContent,title,detail,icon,()->{if(valid(requestId))action.run();});
    }
    private void operations() {
        heading("Operations", orgName + " • Manage your center");
        NovaWorkspaceUi.section(ui.dashContent,"Service management");
        setting("Digital queues","Manage daily queues and active tokens",R.drawable.ic_nova_ticket,()->{chosenQueueDay=null;open(Page.QUEUES);});
        setting("Appointments","Confirmed and historical visits",R.drawable.ic_nova_bookings,()->open(Page.VISITS));
        setting("Service bays & scheduling","Configure bays, staff and appointment slots",R.drawable.ic_nova_services,()->open(Page.BAYS));
        setting("Service catalog","Manage pricing and availability",R.drawable.ic_nova_wrench,()->open(Page.SERVICES));
        NovaWorkspaceUi.section(ui.dashContent,"Organization");
        setting("Team management","View staff and administrator assignments",R.drawable.ic_dash_person,()->open(Page.TEAM));
        setting("Center details","Edit public name, address and contact details",R.drawable.ic_nova_wrench,()->catalogEditor.organization(org,currentOrganization,()->open(Page.OPERATIONS)));
        NovaWorkspaceUi.section(ui.dashContent,"Reports & activity");
        setting("Business analytics","Trends, performance and CSV export",R.drawable.ic_nova_chart,()->open(Page.ANALYTICS));
        setting("Service history","Completed service records",R.drawable.ic_nova_check,()->open(Page.RECORDS));
        setting("Customer feedback","Recorded ratings and comments",R.drawable.ic_dash_person,()->open(Page.FEEDBACK));
        setting("Activity log","Operational audit entries",R.drawable.ic_nova_shield,()->open(Page.AUDIT));
    }
    private void analytics(){
        final int reportGeneration=generation;
        heading("Insights", orgName + " · Pakistan service time");
        setting(analyticsService == null ? "All services" : "Service · " + analyticsService,
                "Change report scope", R.drawable.ic_nova_wrench, () ->
                request(services.listOrganizationServices(org), items -> {
                    String[] choices = new String[items.size() + 1];
                    choices[0] = "All services";
                    for (int i = 0; i < items.size(); i++) {
                        ServiceModel item = items.get(i);
                        choices[i + 1] = item.getName() + " · " + item.getServiceId();
                    }
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext())
                            .setTitle("Service filter").setItems(choices, (dialog, index) -> {
                                if (!valid(reportGeneration)) return;
                                analyticsService = index == 0 ? null : items.get(index - 1).getServiceId();
                                open(Page.ANALYTICS);
                            }).setNegativeButton("Cancel", null).show();
                }, this::dataFailure));
        com.ubaid.queuepilot.analytics.AnalyticsReport.Window w=new com.ubaid.queuepilot.analytics.AnalyticsReport.Window(System.currentTimeMillis(),analyticsDays);
        NovaWorkspaceUi.filters(ui.dashContent,new String[]{"Today","Last 7 days","Last 30 days"},analyticsDays==1?"Today":analyticsDays==7?"Last 7 days":"Last 30 days",selected->{if(valid(reportGeneration)){int days="Today".equals(selected)?1:"Last 7 days".equals(selected)?7:30;if(days!=analyticsDays){analyticsDays=days;open(Page.ANALYTICS);}else open(Page.ANALYTICS);}});
        note(ui.dashContent,w.days.get(0)+" to "+w.days.get(w.days.size()-1)+" • Token issue date / scheduled visit date");
        ItemDashboardCardBinding loading=card("REPORT","Loading analytics…","Reading organization records from the server.",null,null);
        request(new BusinessAnalyticsRepository().load(org,analyticsService,w),r->{
            ui.dashContent.removeView(loading.getRoot());
            note(ui.dashContent, "Previous " + analyticsDays + (analyticsDays == 1 ? " day" : " days")
                    + " · " + r.precedingIssued + " issued · " + r.precedingCompleted + " completed from that cohort");
            if (r.excludedDurations > 0) note(ui.dashContent, "Completed tokens without usable duration: " + r.excludedDurations);
            if(r.partial||r.invalid>0)card("COVERAGE","Incomplete report","Some records were not returned or were invalid. Invalid records: "+r.invalid+". Totals may be understated.",null,null);
            if (!r.partial && r.invalid == 0 && r.issued == 0 && r.visits == 0 && r.tokensFinished == 0 && r.visitsFinished == 0)
                note(ui.dashContent, "No recorded activity in this date range. Current capacity is shown separately.");
            LinearLayout tabs=vertical(ui.dashContent), body=vertical(ui.dashContent);
            renderAnalyticsTabs(tabs,body,r,reportGeneration);
            note(ui.dashContent,"Server pages are read separately. Cancellations remain in the scheduled cohort.");
            if(r.exportable())card("EXPORT","CSV report","Aggregate data with range and coverage notes.","Save CSV",()->{
                if(owner.getChildFragmentManager().findFragmentByTag(AnalyticsExportDialog.TAG)==null&&!owner.getChildFragmentManager().isStateSaved())AnalyticsExportDialog.create(r.csv(),uid,org,analyticsService).show(owner.getChildFragmentManager(),AnalyticsExportDialog.TAG);
            });
        },this::dataFailure);
    }
    private LinearLayout vertical(LinearLayout parent){LinearLayout child=new LinearLayout(parent.getContext());child.setOrientation(LinearLayout.VERTICAL);parent.addView(child,new LinearLayout.LayoutParams(-1,-2));return child;}
    private void note(LinearLayout parent,String message){
        android.widget.TextView t=new android.widget.TextView(parent.getContext());t.setText(message);t.setTextSize(12);t.setTextColor(androidx.core.content.ContextCompat.getColor(parent.getContext(),R.color.nova_on_surface_variant));int pad=dp(parent,8);t.setPadding(pad,pad,pad,pad);parent.addView(t,new LinearLayout.LayoutParams(-1,-2));
    }
    private static int dp(View view,int n){return Math.round(n*view.getResources().getDisplayMetrics().density);}
    private void renderAnalyticsTabs(LinearLayout tabs,LinearLayout body,com.ubaid.queuepilot.analytics.AnalyticsReport r,int requestId){
        tabs.removeAllViews();body.removeAllViews();
        NovaWorkspaceUi.filters(tabs,new String[]{"Overview","Queues","Visits","Performance"},analyticsTab,selected->{if(valid(requestId)){analyticsTab=selected;renderAnalyticsTabs(tabs,body,r,requestId);}});
        switch(analyticsTab){
            case "Queues":
                NovaWorkspaceUi.metrics(body,new String[]{"Issued","Waiting cohort"},new String[]{String.valueOf(r.issued),String.valueOf(r.waiting)},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_clock});
                NovaWorkspaceUi.section(body,"Queue outcomes");
                outcomeBars(body,new String[]{"Waiting","Called","Serving","Completed","Cancelled","No-show","Other status"},new int[]{r.waiting,r.called,r.serving,r.completed,r.cancelled,r.noShow,Math.max(0,r.issued-r.waiting-r.called-r.serving-r.completed-r.cancelled-r.noShow)},r.issued);
                mix(body,r);break;
            case "Visits":
                NovaWorkspaceUi.metrics(body,new String[]{"Scheduled","Completed"},new String[]{String.valueOf(r.visits),String.valueOf(r.visitCompleted)},new int[]{R.drawable.ic_nova_bookings,R.drawable.ic_nova_check});
                NovaWorkspaceUi.section(body,"Visit outcomes");
                outcomeBars(body,new String[]{"Confirmed","Checked in","Completed","No-show","Overdue","Cancelled"},new int[]{r.confirmed,r.checkedIn,r.visitCompleted,r.visitNoShow,r.overdue,r.visitCancelled},r.visits);break;
            case "Performance":
                averages(body,r);
                NovaWorkspaceUi.section(body,"Current bay occupancy");
                note(body,r.occupancy()+" • "+r.occupiedBays+" of "+r.activeBays+" active bays; not historical utilization.");
                outcomeBars(body,new String[]{"Occupied","Available","Other active"},new int[]{r.occupiedBays,r.availableBays,r.otherBays},r.activeBays);
                note(body,"Inactive bays: "+r.inactiveBays+" • Registered service completions: "+r.historyCompleted+". Queue counters: "+r.queueIssued+" issued / "+r.queueCompleted+" completed. Counters and token cohort may differ.");
                trend(body,r);break;
            default:
                NovaWorkspaceUi.metrics(body,new String[]{"Tokens issued","Completed"},new String[]{String.valueOf(r.issued),String.valueOf(r.completed)},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_check});
                averages(body,r);trend(body,r);mix(body,r);break;
        }
    }
    private void averages(LinearLayout parent,com.ubaid.queuepilot.analytics.AnalyticsReport r){
        NovaWorkspaceUi.metrics(parent,new String[]{"Avg. wait","Avg. service"},new String[]{r.waitSamples==0?"—":r.avgWait()+"m",r.serviceSamples==0?"—":r.avgService()+"m"},new int[]{R.drawable.ic_nova_clock,R.drawable.ic_nova_wrench});
        note(parent,"Wait: "+r.waitSamples+" issue-to-start samples • Service: "+r.serviceSamples+" completed samples.");
    }
    private void mix(LinearLayout parent,com.ubaid.queuepilot.analytics.AnalyticsReport r){
        NovaWorkspaceUi.section(parent,"Customer mix");
        outcomeBars(parent,new String[]{"Online","Walk-in","Other"},new int[]{r.online,r.walkIn,r.other},r.issued);
    }
    private void outcomeBars(LinearLayout parent,String[] labels,int[] values,int total){
        for(int i=0;i<labels.length;i++){
            View bar=owner.getLayoutInflater().inflate(R.layout.item_analytics_bar,parent,false);
            android.widget.TextView text=bar.findViewById(R.id.analytics_bar_label);text.setText(total > 0
                    ? text.getResources().getString(R.string.workspace_chart_fraction, labels[i], values[i], total)
                    : text.getResources().getString(R.string.workspace_chart_value, labels[i], values[i]));
            android.widget.ProgressBar progress=bar.findViewById(R.id.analytics_bar_value);progress.setMax(Math.max(1,total));progress.setProgress(values[i]);
            progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);parent.addView(bar);
        }
    }
    private void trend(LinearLayout parent,com.ubaid.queuepilot.analytics.AnalyticsReport r){
        NovaWorkspaceUi.section(parent,"Token activity");
        AdminTrendView.add(parent,r.daily);
    }
    private void loadedRow(String label, String title, String body) {
        ItemDashboardCardBinding row = card(label,title,body,null,null); searchable(row,label,title,body);
    }
    private <T> void renderList(Task<RepositoryResult<List<T>>> task, String label, Consumer<T> render) {
        int start = ui.dashContent.getChildCount();
        renderPage(task, label, render, start);
    }
    private <T> void renderPage(Task<RepositoryResult<List<T>>> task, String label, Consumer<T> render, int start) {
        ItemDashboardCardBinding loading = card(label, "Loading records…", "Reading server-confirmed data.", null, null);
        request(task, list -> {
            if (ui.dashContent.indexOfChild(loading.getRoot()) != start) ui.dashScroll.scrollTo(0, 0);
            while (ui.dashContent.getChildCount() > start + 1) {
                View row = ui.dashContent.getChildAt(start);
                searchRows.remove(row);
                ui.dashContent.removeViewAt(start);
            }
            ui.dashContent.removeView(loading.getRoot());
            int before = searchRows.size();
            for (T item : list) if (item != null) render.accept(item);
            int shown = searchRows.size() - before;
            if (shown == 0) card(label, "No records to display", "No matching valid records were returned.", null, null);
            else card("RESULTS",AdminDashboardPolicy.loadedCount(list.size()),"Displayed: " + shown + " • Search applies to loaded records only.",null,null);
            if (ServerPage.canContinue(list)) {
                ItemDashboardCardBinding more = ItemDashboardCardBinding.inflate(
                        owner.getLayoutInflater(), ui.dashContent, false);
                set(more, "RESULTS", "Check the next page",
                        "Filters apply to this page. Refresh to start over.", "Next page", () -> {
                            more.cardAction.setEnabled(false);
                            renderPage(ServerPage.next(list), label, render, start);
                        });
                ui.dashContent.addView(more.getRoot());
            }

        }, this::dataFailure);
    }
    private void serviceList() {
        heading("Service catalog", orgName + " • Active and inactive services");
        card("CATALOG", "Organization services", "Create services or edit their pricing, availability and vehicle support.","Add service",() -> catalogEditor.service(org,null,() -> open(Page.SERVICES)));
        renderList(services.listOrganizationServices(org),"SERVICES", item -> {
            if (!AdminDashboardPolicy.inScope(org,item.getOrganizationId())) return;
            String body = text(item.getDescription(),"No description") + "\n" + CustomerDashboardPolicy.price(item.getPriceMinorUnits(), item.getCurrencyCode())
                + " • " + StaffDashboardPolicy.count(item.getEstimatedDurationMinutes()) + " min\nService ID: " + text(item.getServiceId(),"Unknown");
            if (!StaffDashboardPolicy.validId(item.getServiceId())) return;
            ItemDashboardCardBinding row = card(Boolean.TRUE.equals(item.getIsActive()) ? "ACTIVE" : "INACTIVE", text(item.getName(),"Service"), body, "Edit service", () -> catalogEditor.service(org,item,() -> open(Page.SERVICES)));
            searchable(row,item.getName(),item.getCategory(),body);
            if(Boolean.TRUE.equals(item.getIsActive())) {final int request=generation;NovaWorkspaceUi.secondary(row,"Open queue",()->{if(valid(request))queueDialogs.openToday(org,item.getServiceId(),()->{if(valid(request)){chosenQueueDay=null;open(Page.QUEUES);}});});}
        });
    }
    private void editMembership(MembershipModel member) {
        final int request = generation;
        request(services.listOrganizationServices(org), items ->
                editor.member(org, member, items, () -> valid(request), () -> open(Page.TEAM)), this::dataFailure);
    }

    private void teamList() {
        heading("Team", orgName + " • Membership directory");
        card("MEMBERSHIPS", "Staff and administrators",
                "Link existing Staff accounts by ID. Global roles stay unchanged.",
                "Link staff", () -> editMembership(null));
        renderList(admin.listMemberships(org),"TEAM", member -> {
            if (!AdminDashboardPolicy.memberVisible(org,member.getOrganizationId(),member.getRole(),member.getUserId())) return;
            List<String> ids = StaffDashboardPolicy.visibleAssignments(member.getAssignedServiceIds());
            String body = "UID: " + member.getUserId() + "\nAssigned service IDs: " + (ids.isEmpty() ? "None recorded" : android.text.TextUtils.join(", ",ids));
            boolean staff = "STAFF".equals(member.getRole());
            String state = Boolean.TRUE.equals(member.getIsActive()) ? "ACTIVE MEMBERSHIP" : "INACTIVE MEMBERSHIP";
            ItemDashboardCardBinding row = card(state, member.getRole(), body,
                    staff ? "Edit assignments" : null, () -> editMembership(member));
            searchable(row, state, member.getRole(), body);
        });
    }
    private void queueList() {
        String day = chosenQueueDay == null ? QueueCustomerPolicy.today(System.currentTimeMillis()) : chosenQueueDay;
        heading("Service queues", orgName + " • " + day);
        card("DATE","Choose service date","Open earlier queues to finish outstanding work.","Change date",()->queueDialogs.pickDate(d->{chosenQueueDay=d;open(Page.QUEUES);}));
        card("QUEUE","Open today’s queue","Choose an active service in the catalog.","Services",()->open(Page.SERVICES));
        renderList(admin.listDailyQueues(org,day),"QUEUES",q -> {
            if (!AdminDashboardPolicy.inScope(org,q.getOrganizationId()) || !day.equals(q.getServiceDate()) || !StaffDashboardPolicy.validId(q.getQueueId()) || !StaffDashboardPolicy.validId(q.getServiceId())) return;
            String body = "Service: " + q.getServiceId() + "\nWaiting: " + StaffDashboardPolicy.count(q.getWaitingCount()) + "\nCompleted: " + StaffDashboardPolicy.count(q.getCompletedCount());
            ItemDashboardCardBinding row = card(text(q.getStatus(),"Unknown status"),q.getQueueId(),body,"View tokens",() -> {
                queueId=q.getQueueId(); queueService=q.getServiceId(); queueDay=day; open(Page.TOKENS);
            }); searchable(row,q.getQueueId(),q.getStatus(),body);
        });
    }
    private void tokenList() {
        heading("Queue tokens", orgName + " • " + text(queueDay,"Service date"));
        if (!StaffDashboardPolicy.validId(queueId) || !StaffDashboardPolicy.validId(queueService)) { open(Page.QUEUES); return; }
        request(queues.getQueue(queueId), q -> {
            if (!AdminDashboardPolicy.inScope(org,q.getOrganizationId()) || !queueId.equals(q.getQueueId()) || !queueService.equals(q.getServiceId()) || !Objects.equals(queueDay,q.getServiceDate())) {
                unavailable("The selected queue no longer matches this organization."); return;
            }
            queueActions(q,queueService);
            renderList(queueOps.activeTokens(org,queueService,queueId),"TOKENS", t -> {
                if (!AdminDashboardPolicy.inScope(org,t.getOrganizationId()) || !queueService.equals(t.getServiceId()) || !queueId.equals(t.getQueueId())) return;
                String body=text(t.getVehicleLabel(),"Vehicle unspecified") + "\nCreated: " + date(t.getCreatedAt());
                ItemDashboardCardBinding row=card(text(t.getStatus(),"Unknown status"),text(t.getTokenNumber(),"Token"),body,QueueOperatorPolicy.processing(q.getStatus())?"Manage token":null,()->queueDialogs.token(org,queueService,queueId,t,()->open(Page.TOKENS))); searchable(row,t.getTokenNumber(),body,t.getStatus()); if("WALK_IN".equals(t.getSource())&&com.ubaid.queuepilot.utils.PassPolicy.canPresentToken(t.getStatus(), t.getArrivedAt() != null))card("GUEST PASS",text(t.getTokenNumber(),"Token"),"Show the QR reference to the guest.","Show QR",()->passes.show("T",t.getTokenId(),text(t.getTokenNumber(),"Token")));
            });
        },this::dataFailure);
    }
    private void queueActions(QueueModel q,String service) {
        String id=q.getQueueId();String status=q.getStatus();
        if(!QueueOperatorPolicy.processing(status))return;
        if("OPEN".equals(status)&&QueueCustomerPolicy.today(System.currentTimeMillis()).equals(q.getServiceDate()))card("WALK-IN","Register walk-in","Issue a guest token for a compatible vehicle.","Add walk-in",()->{int request=generation;walkIns.issue(org,service,id,()->valid(request),()->open(Page.TOKENS));});
        card("QR PASS","Verify token pass","Scan or enter a token reference for this queue.","Scan QR",()->{int request=generation;scanner.open("T",org,service,id,()->valid(request),t->queueDialogs.token(org,service,id,t,()->open(Page.TOKENS)),a->{});});
        card("PROCESSING", "Call next customer", "The earliest waiting token is selected from the server. Choose an available bay. Multiple bays can serve simultaneously.", "Call next", ()->queueDialogs.next(org,service,id,()->open(Page.TOKENS)));
        if("OPEN".equals(status))card("QUEUE", "Pause new joins", "Existing tokens can still be processed.", "Pause",()->queueDialogs.state(org,service,id,q.getRevision(),"PAUSED",()->open(Page.TOKENS)));
        if("PAUSED".equals(status)&&QueueCustomerPolicy.today(System.currentTimeMillis()).equals(q.getServiceDate()))card("QUEUE","Resume new joins","Reopen today's paused queue.","Resume",()->queueDialogs.state(org,service,id,q.getRevision(),"OPEN",()->open(Page.TOKENS)));
        card("QUEUE","Close queue","Only an empty queue with no active processing can close. Closing is permanent for this date.","Close queue",()->queueDialogs.state(org,service,id,q.getRevision(),"CLOSED",()->open(Page.TOKENS)));
    }
    private void visitList() {
        heading("Appointments", orgName + " • Recorded visits");
        card("QR PASS","Verify appointment pass","Scan or enter a confirmed appointment reference.","Scan QR",()->{int request=generation;scanner.open("A",org,null,null,()->valid(request),t->{},a->visitDialogs.visit(a,()->open(Page.VISITS)));});
        renderList(admin.listAppointments(org),"VISITS", a -> {
            if (!AdminDashboardPolicy.inScope(org,a.getOrganizationId())) return;
            String body="Service: " + text(a.getServiceId(),"Unknown") + "\n" + date(a.getStartTime()) + " – " + date(a.getEndTime());
            ItemDashboardCardBinding row=card(text(a.getStatus(),"Unknown status"),text(a.getVehicleLabel(),"Vehicle unspecified"),body,("CONFIRMED".equals(a.getStatus())||"OVERDUE".equals(a.getStatus())||"CHECKED_IN".equals(a.getStatus()))?"Manage visit":null,()->visitDialogs.visit(a,()->open(Page.VISITS)));searchable(row,a.getStatus(),a.getVehicleLabel(),body);
        });
    }
    private void bayList() {
        heading("Service bays", orgName + " • Configuration and availability");
        card("BAY CATALOG","Configure service bays","Create a compatible bay for parallel queue processing and scheduled visits.","Add bay",()->request(services.listActiveServices(org),items->{
            if(items.isEmpty()){card("BAYS","No active services","Create a service first.","Services",()->open(Page.SERVICES));return;}
            String[] labels=new String[items.size()];for(int i=0;i<items.size();i++)labels[i]=text(items.get(i).getName(),"Service");
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Select service").setItems(labels,(d,i)->{ServiceModel service=items.get(i);request(admin.listMemberships(org),members->bayEditor.show(org,service.getServiceId(),labels[i],null,members,()->open(Page.BAYS)),this::dataFailure);}).setNegativeButton("Cancel",null).show();
        },this::dataFailure));
        renderList(admin.listBays(org),"BAYS", b -> {
            if (!AdminDashboardPolicy.inScope(org,b.getOrganizationId())) return;
            String body="Service: " + text(b.getServiceId(),"Unknown") + "\n" + (Boolean.TRUE.equals(b.getIsActive()) ? "Active" : "Inactive") + "\nAssigned staff UID: " + text(b.getAssignedStaffId(),"Unassigned") + "\nUpdated: " + date(b.getUpdatedAt());
            if (b.getOccupancy() != null) {
                body += "\nHeld for " + b.getOccupancy().get("kind") + " · " + b.getOccupancy().get("recordId");
            } else if (b.getCurrentTokenId() != null && "BUSY".equals(b.getStatus())) {
                final int request = generation;
                ItemDashboardCardBinding review = card("REVIEW", text(b.getCounterName(), "Service bay"),
                        "Token reference without a matching hold. Verify before making changes.\n" + body,
                        "Inspect reference", () -> editor.repair(b, () -> valid(request), () -> open(Page.BAYS)));
                searchable(review, "Review", b.getCounterName(), body);
                return;
            }
            ItemDashboardCardBinding row=card(text(b.getStatus(),"Unknown status"),text(b.getCounterName(),"Service bay"),body,"Manage slots",()->visitDialogs.bay(b,()->open(Page.BAYS)));searchable(row,b.getStatus(),b.getCounterName(),body);
            if("SERVICE_BAY".equals(b.getCounterType())){final int requestId=generation;NovaWorkspaceUi.secondary(row,"Edit bay",()->{if(valid(requestId))request(admin.listMemberships(org),members->bayEditor.show(org,b.getServiceId(),b.getServiceId(),b,members,()->open(Page.BAYS)),this::dataFailure);});}
        });
    }
    private void feedbackList() {
        heading("Customer feedback", orgName + " • Recorded reviews");
        renderList(admin.listFeedback(org),"FEEDBACK", f -> {
            if (!AdminDashboardPolicy.inScope(org,f.getOrganizationId())) return;
            loadedRow(AdminDashboardPolicy.rating(f.getRating()),"Service: " + text(f.getServiceId(),"Unknown"),text(f.getComment(),"No comment") + "\n" + date(f.getCreatedAt()));
        });
    }
    private void recordsList() {
        heading("Service history", orgName + " • Completed service records");
        renderList(admin.listServiceRecords(org),"HISTORY", f -> {
            if (!AdminDashboardPolicy.inScope(org,f.getOrganizationId())) return;
            loadedRow("SERVICE RECORD",text(f.getServiceName(),"Service"),"Vehicle ID: " + text(f.getVehicleId(),"Unknown") + "\nCompleted: " + date(f.getCompletedAt()));
        });
    }
    private void auditList() {
        heading("Activity log", orgName + " • Operational entries (not tamper-proof)");
        renderList(audit.listOrganizationLogs(org),"ACTIVITY", a -> {
            if (!AdminDashboardPolicy.inScope(org,a.getOrganizationId())) return;
            loadedRow(text(a.getEntityType(),"Activity"),text(a.getAction(),"Unknown action"),"Entity: " + text(a.getEntityId(),"Unknown") + "\n" + date(a.getCreatedAt()));
        });
    }
    private void refreshInboxBadge() {
        final int request = generation;
        com.ubaid.queuepilot.fragments.shared.SharedInbox.refreshBadge(owner,uid,notifications,false, () -> valid(request),ui.dashNotifications,ui.dashUnreadBadge);
    }
    private String inboxFilter = "All";
    private void notificationList() {
        heading("Notifications", "Service updates and account messages");
        final int request = generation;
        com.ubaid.queuepilot.fragments.shared.SharedInbox.show(owner, ui.dashContent, uid, notifications,
                false, inboxFilter, value -> inboxFilter = value,
                () -> valid(request), ui.dashNotifications, ui.dashUnreadBadge);
    }
    private void account() {
        heading("My account", "Your profile and preferences");
        NovaWorkspaceUi.profile(ui.dashContent,name,"Admin workspace • "+orgName);
        final int profileRequest = generation;
        com.ubaid.queuepilot.fragments.shared.SharedAccount.details(owner, ui.dashContent, uid, () -> valid(profileRequest));
        NovaWorkspaceUi.section(ui.dashContent,"Account & preferences");
        NovaWorkspaceUi.setting(ui.dashContent,"Personal information","Edit your name and contact number",R.drawable.ic_dash_person,editProfile);
        NovaWorkspaceUi.setting(ui.dashContent,"Password management","Send a secure password reset email",R.drawable.ic_nova_shield,()->com.ubaid.queuepilot.fragments.shared.SharedAccount.resetPassword(owner,uid,()->valid(profileRequest)));
        NovaWorkspaceUi.setting(ui.dashContent,"Service center","Authorized center: "+org,R.drawable.ic_nova_wrench,changeOrganization);
        NovaWorkspaceUi.setting(ui.dashContent,"Appearance","Midnight, Platinum or system default",R.drawable.ic_nova_moon,()->NovaWorkspaceUi.appearance(owner.requireContext()));
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","Account messages and alerts",R.drawable.ic_dash_bell,()->open(Page.NOTIFICATIONS));
        NovaWorkspaceUi.setting(ui.dashContent, "Help and support", "Using this workspace", R.drawable.ic_nova_info,
                () -> NovaWorkspaceUi.help(owner.requireContext(), "Administrator"));
        NovaWorkspaceUi.setting(ui.dashContent,"Account access","Revalidate your session",R.drawable.ic_nova_shield,recheck);
        NovaWorkspaceUi.section(ui.dashContent,"Workspace & session");
        NovaWorkspaceUi.setting(ui.dashContent,"Switch workspace","Authenticate with another authorized account",R.drawable.ic_nova_switch,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Switch workspace?").setMessage("Your current session and private cached alerts will be cleared.").setPositiveButton("Continue",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
        NovaWorkspaceUi.setting(ui.dashContent,"Sign out","End your current session",R.drawable.ic_nova_shield,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Sign out?").setPositiveButton("Sign out",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
    }

    private void more() {
        heading("Manage", orgName);
        setting("Center details", "Edit public information", R.drawable.ic_nova_info,
                () -> catalogEditor.organization(org, currentOrganization, () -> open(Page.MORE)));
        NovaWorkspaceUi.setting(ui.dashContent, "Service catalog", "Availability, duration and pricing", R.drawable.ic_nova_wrench, () -> open(Page.SERVICES));
        NovaWorkspaceUi.setting(ui.dashContent, "Service bays", "Capacity and assignments", R.drawable.ic_nova_services, () -> open(Page.BAYS));
        final int request = generation;
        NovaWorkspaceUi.section(ui.dashContent,"Workspace");
        NovaWorkspaceUi.setting(ui.dashContent,"Team management","Manage organization memberships",R.drawable.ic_dash_person,()->{if(valid(request))open(Page.TEAM);});
        NovaWorkspaceUi.setting(ui.dashContent,"Operations","Queues, visits and service bays",R.drawable.ic_staff_queue,()->{if(valid(request))open(Page.OPERATIONS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Business analytics","Reports and performance",R.drawable.ic_nova_chart,()->{if(valid(request))open(Page.ANALYTICS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Nova AI","Intelligence unavailable",R.drawable.ic_nova_ai,()->{if(valid(request))open(Page.AI);});
        NovaWorkspaceUi.section(ui.dashContent,"Account");
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","View your inbox",R.drawable.ic_dash_bell,()->{if(valid(request))open(Page.NOTIFICATIONS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Administrator account","Profile and workspace settings",R.drawable.ic_dash_person,()->{if(valid(request))open(Page.ACCOUNT);});
    }
    private void ai() {
        heading("Nova", "Intelligence unavailable");
        com.ubaid.queuepilot.views.NovaIntelligence.show(ui.dashContent, R.string.intelligence_admin);
    }
}
