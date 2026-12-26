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
    private final NotificationRepository notifications = new NotificationRepository();
    private final Map<View, String> searchRows = new LinkedHashMap<>();
    private String orgName, zoneId, queueService, queueId, queueDay;
    private Page page = Page.HOME;
    private Page lastPrimary=Page.HOME;
    private boolean syncingNav, imeVisible;
    private Page aiPrevious=Page.HOME;
    private boolean restoringPage;
    private int generation;
    private int analyticsDays=7;
    private String analyticsTab="Overview";
    private boolean closed, suppressSearch;

    public AdminDashboardController(Fragment owner, FrameLayout host, String name, String organizationId,
            Runnable changeOrganization, Runnable signOut, Runnable recheck, Runnable editProfile) {
        this.owner = owner; this.bayEditor=new BayEditor(owner); this.walkIns=new com.ubaid.queuepilot.fragments.shared.WalkInDialogs(owner); this.scanner=new com.ubaid.queuepilot.fragments.shared.PassScannerDialogs(owner); this.passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner); this.queueDialogs = new QueueOperationsDialogs(owner); this.visitDialogs = new AppointmentOperationsDialogs(owner); this.catalogEditor = new CatalogEditor(owner); this.host = host; this.org = organizationId;
        this.uid = FirebaseManager.getInstance().getCurrentUserId(); this.name = CustomerDashboardPolicy.text(name, "Administrator");
        this.changeOrganization = changeOrganization; this.signOut = signOut; this.recheck = recheck; this.editProfile=editProfile;
        ui = LayoutAdminWorkspaceBinding.inflate(owner.getLayoutInflater(), host, false);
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
            if (id == R.id.admin_home) open(Page.HOME);
            else if (id == R.id.admin_operations) open(Page.OPERATIONS);
            else if (id == R.id.admin_services) open(Page.SERVICES);
            else if (id == R.id.admin_analytics) open(Page.ANALYTICS);
            else if (id == R.id.admin_more) open(Page.MORE);
            else return false;
            return true;
        });
        ui.dashNav.setOnItemReselectedListener(item -> {
            if(syncingNav)return;
            int id = item.getItemId();
            if (id == R.id.admin_home) open(Page.HOME);
            else if (id == R.id.admin_operations) open(Page.OPERATIONS);
            else if (id == R.id.admin_services) open(Page.SERVICES);
            else if (id == R.id.admin_analytics) open(Page.ANALYTICS);
            else if (id == R.id.admin_more) open(Page.MORE);
        });
        ui.dashTheme.setOnClickListener(v -> NovaWorkspaceUi.appearance(owner.requireContext()));
        ui.dashAi.setOnClickListener(v -> open(Page.AI));
        boolean night=(owner.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        ui.dashTheme.setImageResource(night?R.drawable.ic_v2_sun:R.drawable.ic_v2_moon);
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
        android.os.Bundle b=new android.os.Bundle();b.putString("uid",uid);b.putString("role","admin");b.putString("scope",org);b.putString("page",page.name());b.putString("last",lastPrimary.name());b.putString("aiPrevious",aiPrevious.name());b.putString("queueService",queueService);b.putString("queueId",queueId);b.putString("queueDay",queueDay);b.putString("chosenQueueDay",chosenQueueDay);b.putInt("analyticsDays",analyticsDays);b.putString("analyticsTab",analyticsTab);return b;
    }
    public void restore(android.os.Bundle b) {
        if(b==null || uid==null || !uid.equals(b.getString("uid")) || !"admin".equals(b.getString("role")) || !org.equals(b.getString("scope")))return;
        try { queueService=b.getString("queueService");queueId=b.getString("queueId");queueDay=b.getString("queueDay");chosenQueueDay=b.getString("chosenQueueDay");analyticsDays=b.getInt("analyticsDays",7); if(analyticsDays!=1 && analyticsDays!=7 && analyticsDays!=30)analyticsDays=7; analyticsTab=b.getString("analyticsTab","Overview"); if(!Arrays.asList("Overview","Queues","Visits","Performance").contains(analyticsTab))analyticsTab="Overview"; lastPrimary=Page.valueOf(b.getString("last","HOME"));aiPrevious=Page.valueOf(b.getString("aiPrevious","HOME"));restoringPage=true; try { open(Page.valueOf(b.getString("page","HOME"))); } finally { restoringPage=false; } } catch(IllegalArgumentException e) { open(Page.HOME); }
    }
    public void close() { bayEditor.close(); scanner.close(); walkIns.close(); passes.close(); visitDialogs.close(); queueDialogs.close(); catalogEditor.close(); closed = true; generation++; searchRows.clear(); host.removeAllViews(); }
    private boolean valid(int request) {
        return !closed && request == generation && uid != null && owner.isAdded() && owner.getView() != null
                && uid.equals(FirebaseManager.getInstance().getCurrentUserId());
    }
    public boolean handleBack() {
        if (page == Page.HOME) return false;
        if (page == Page.AI) { open(aiPrevious == Page.AI ? Page.HOME : aiPrevious); return true; }
        if (page == Page.MORE) { open(Page.HOME); return true; }
        if (page == Page.ACCOUNT || page == Page.NOTIFICATIONS) { open(lastPrimary); return true; }

        if (page == Page.TEAM) { open(Page.MORE); return true; }
        if (page == Page.ANALYTICS) { open(Page.HOME); return true; }
        if (page == Page.TOKENS) { open(Page.QUEUES); return true; }
        if (EnumSet.of(Page.QUEUES, Page.VISITS, Page.BAYS, Page.FEEDBACK, Page.RECORDS, Page.AUDIT, Page.ANALYTICS).contains(page)) {
            open(Page.OPERATIONS); return true;
        }
        go(R.id.admin_home, Page.HOME); return true;
    }
    private void go(int id, Page target) {
        open(target);
    }
    private static String text(String v, String fallback) { return CustomerDashboardPolicy.text(v, fallback); }
    private void updateNavVisibility(Page target) {
        boolean primary = target == Page.HOME || target == Page.OPERATIONS || target == Page.SERVICES || target == Page.ANALYTICS || target == Page.MORE;
        int vis = (primary && !imeVisible) ? View.VISIBLE : View.GONE;
        ui.dashNav.setVisibility(vis);
        ui.dashNavDivider.setVisibility(vis);
    }
    private void heading(String title, String subtitle) { ui.dashTitle.setText(title); ui.dashSubtitle.setText(subtitle); }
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
            unavailable("You don't have permission for this action. Check your account and membership."); return;
        }
        card("UNAVAILABLE", "Couldn't load these records", error(result), "Retry", () -> open(page));
    }
    private void open(Page requested) {
        final Page next = requested == Page.AI && !com.ubaid.queuepilot.constants.NovaFeatures.AI_READY ? Page.HOME : requested;
        scanner.close(); walkIns.close(); passes.close();
        visitDialogs.close();
        queueDialogs.close();
        if (closed) return;
        if (!valid(generation)) { recheck.run(); return; }
        if(next==Page.AI && page!=Page.AI && !restoringPage) aiPrevious=page;
        boolean primary = next == Page.HOME || next == Page.OPERATIONS || next == Page.SERVICES || next == Page.ANALYTICS || next == Page.MORE;
        if(primary) { lastPrimary=next; int id=ui.dashNav.getSelectedItemId(); switch(next){case HOME: id=R.id.admin_home;break;case OPERATIONS: id=R.id.admin_operations;break;case SERVICES: id=R.id.admin_services;break;case ANALYTICS: id=R.id.admin_analytics;break;case MORE: id=R.id.admin_more;break;default:break;} syncingNav=true; try { if(ui.dashNav.getSelectedItemId()!=id)ui.dashNav.setSelectedItemId(id); } finally { syncingNav=false; } }
        updateNavVisibility(next);
        ui.dashBack.setVisibility(next==Page.HOME?View.GONE:View.VISIBLE);
        ui.dashTheme.setVisibility(View.GONE);
        ui.dashAi.setVisibility(com.ubaid.queuepilot.constants.NovaFeatures.AI_READY && next != Page.AI ? View.VISIBLE : View.GONE);
        page = next; generation++; serviceLabels.clear(); clear();
        suppressSearch = true; ui.dashSearch.setText(""); suppressSearch = false;
        ui.dashSearch.clearFocus(); ui.dashScroll.scrollTo(0,0);
        ui.dashSearchLayout.setVisibility(next == Page.ACCOUNT || next == Page.HOME || next == Page.NOTIFICATIONS || next == Page.MORE || next == Page.AI || next == Page.OPERATIONS || next == Page.ANALYTICS ? View.GONE : View.VISIBLE);
        ui.dashRefresh.setVisibility(next==Page.AI || next==Page.MORE ? View.GONE : View.VISIBLE);
        heading("Admin workspace", "Checking your service center access…");
        card("SECURE WORKSPACE", "Verifying access…", "Loading your latest workspace data.", null, null);
        if (!StaffDashboardPolicy.validId(org)) { unavailable("Invalid service center ID."); return; }
        Task<RepositoryResult<UserModel>> profileTask=users.getMyProfile();
        Task<RepositoryResult<MembershipModel>> membershipTask=memberships.getMyMembership(org);
        Task<RepositoryResult<OrganizationModel>> organizationTask=organizations.getOrganization(org);
        request(profileTask, profile -> {
            if (!uid.equals(profile.getUid()) || !"ADMIN".equals(profile.getRole()) || !"ACTIVE".equals(profile.getAccountStatus())) {
                unavailable("Your administrator account is not active."); return;
            }
            request(membershipTask, member -> {
                if (!AccountAccessPolicy.membershipAllowed(uid, org, "ADMIN", member.getUserId(), member.getOrganizationId(), member.getRole(), member.getIsActive())) {
                    unavailable("No matching active administrator membership."); return;
                }
                request(organizationTask, organization -> {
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
        heading("Business overview", orgName + " • Today");
        ItemDashboardCardBinding activity=card("OPERATIONS OVERVIEW", "Loading today's activity…", "Reading today's queue counters.", "View analytics", () -> open(Page.ANALYTICS));
        NovaWorkspaceUi.section(ui.dashContent,"At a glance");
        LinearLayout first=NovaWorkspaceUi.metrics(ui.dashContent,new String[]{"Active services","Occupied / active bays"},new String[]{"…","…"},new int[]{R.drawable.ic_nova_wrench,R.drawable.ic_nova_services_v2});
        LinearLayout second=NovaWorkspaceUi.metrics(ui.dashContent,new String[]{"Active staff","Confirmed today"},new String[]{"…","…"},new int[]{R.drawable.ic_dash_person,R.drawable.ic_nova_bookings_v2});
        NovaWorkspaceUi.section(ui.dashContent,"Manage center");
        int requestId=generation;
        NovaWorkspaceUi.shortcuts(ui.dashContent,new String[]{"Services","Team","Bays","Queues"},new int[]{R.drawable.ic_nova_wrench,R.drawable.ic_dash_person,R.drawable.ic_nova_services_v2,R.drawable.ic_nova_ticket},new Runnable[]{()->{if(valid(requestId))open(Page.SERVICES);},()->{if(valid(requestId))open(Page.TEAM);},()->{if(valid(requestId))open(Page.BAYS);},()->{if(valid(requestId)){chosenQueueDay=null;open(Page.QUEUES);}}});
        NovaWorkspaceUi.section(ui.dashContent,"Center information");
        setting(orgName,"Edit public center details",R.drawable.ic_nova_wrench,()->catalogEditor.organization(org,currentOrganization,()->open(Page.HOME)));
        setting("Service scheduling","Configure appointment slots by service bay",R.drawable.ic_nova_bookings_v2,()->open(Page.BAYS));
        final String day=QueueCustomerPolicy.today(System.currentTimeMillis());
        request(admin.listDailyQueues(org,day),list->{
            long issued=0,waiting=0,completed=0;boolean missing=false;
            for(QueueModel q:list){if(!org.equals(q.getOrganizationId())||!day.equals(q.getServiceDate()))continue;
                Long i=q.getLastIssuedNumber(),w=q.getWaitingCount(),c=q.getCompletedCount();
                if(i==null||w==null||c==null||i<0||w<0||c<0||c>i||w>i){missing=true;continue;}
                issued+=i;waiting+=w;completed+=c;
            }
            String suffix=list.size()>=50||missing?"+":"";
            set(activity,"OPERATIONS OVERVIEW",issued+suffix+" tokens issued", "Completed: "+completed+suffix+"  •  Waiting: "+waiting+suffix+"\nToday's live queue totals."+(suffix.isEmpty()?"":" Showing latest records."),"View analytics",()->open(Page.ANALYTICS));
        },r->set(activity,"OPERATIONS OVERVIEW","Activity unavailable","Today's queue totals could not be loaded.","Retry",()->open(Page.HOME)));
        request(services.listOrganizationServices(org),list->{int n=0;for(ServiceModel x:list)if(org.equals(x.getOrganizationId())&&Boolean.TRUE.equals(x.getIsActive()))n++;NovaWorkspaceUi.metricValue(first,0,n+(list.size()>=50?"+":""));},r->NovaWorkspaceUi.metricValue(first,0,"—"));
        request(admin.listBays(org),list->{int active=0,busy=0;for(CounterModel x:list)if(org.equals(x.getOrganizationId())&&Boolean.TRUE.equals(x.getIsActive())){active++;if(x.getCurrentTokenId()!=null)busy++;}NovaWorkspaceUi.metricValue(first,1,busy+" / "+active+(list.size()>=50?"*":""));},r->NovaWorkspaceUi.metricValue(first,1,"—"));
        request(admin.listMemberships(org),list->{int n=0;for(MembershipModel x:list)if(org.equals(x.getOrganizationId())&&"STAFF".equals(x.getRole())&&Boolean.TRUE.equals(x.getIsActive()))n++;NovaWorkspaceUi.metricValue(second,0,n+(list.size()>=50?"+":""));},r->NovaWorkspaceUi.metricValue(second,0,"—"));
        request(admin.listConfirmedToday(org),list->{int n=0;for(AppointmentModel x:list)if(org.equals(x.getOrganizationId())&&"CONFIRMED".equals(x.getStatus()))n++;NovaWorkspaceUi.metricValue(second,1,n+(list.size()>=50?"+":""));},r->NovaWorkspaceUi.metricValue(second,1,"—"));
        note(ui.dashContent,"Counts marked + or * reflect the latest loaded records.");
    }
    private void setting(String title,String detail,int icon,Runnable action){
        final int requestId=generation;
        NovaWorkspaceUi.setting(ui.dashContent,title,detail,icon,()->{if(valid(requestId))action.run();});
    }
    private void operations() {
        heading("Operations", orgName + " • Manage your center");
        NovaWorkspaceUi.section(ui.dashContent,"Service management");
        setting("Digital queues","Manage daily queues and active tokens",R.drawable.ic_nova_ticket,()->{chosenQueueDay=null;open(Page.QUEUES);});
        setting("Appointments","Confirmed and past visits",R.drawable.ic_nova_bookings_v2,()->open(Page.VISITS));
        setting("Service bays & scheduling","Configure bays, staff and appointment slots",R.drawable.ic_nova_services_v2,()->open(Page.BAYS));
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
        heading("Analytics",orgName+" • Pakistan service time");
        com.ubaid.queuepilot.analytics.AnalyticsReport.Window w=new com.ubaid.queuepilot.analytics.AnalyticsReport.Window(System.currentTimeMillis(),analyticsDays);
        NovaWorkspaceUi.filters(ui.dashContent,new String[]{"Today","Last 7 days","Last 30 days"},analyticsDays==1?"Today":analyticsDays==7?"Last 7 days":"Last 30 days",selected->{if(valid(reportGeneration)){int days="Today".equals(selected)?1:"Last 7 days".equals(selected)?7:30;if(days!=analyticsDays){analyticsDays=days;open(Page.ANALYTICS);}else open(Page.ANALYTICS);}});
        note(ui.dashContent,w.days.get(0)+" to "+w.days.get(w.days.size()-1)+" • Token issue date / scheduled visit date");
        ItemDashboardCardBinding loading=card("REPORT","Loading analytics…","Gathering your latest center metrics.",null,null);
        request(new BusinessAnalyticsRepository().load(org,w),r->{
            ui.dashContent.removeView(loading.getRoot());
            if(r.partial||r.invalid>0)card("COVERAGE","Incomplete report","Some records could not be included. Totals may be lower than expected.",null,null);
            LinearLayout tabs=vertical(ui.dashContent), body=vertical(ui.dashContent);
            renderAnalyticsTabs(tabs,body,r,reportGeneration);
            note(ui.dashContent,"Summary includes up to 250 recent records per category. Cancelled appointments are excluded.");
            card("EXPORT","CSV report","Summary data with date range and coverage notes.","Save CSV",()->{
                if(owner.getChildFragmentManager().findFragmentByTag("analytics-export")==null&&!owner.getChildFragmentManager().isStateSaved())AnalyticsExportDialog.create(r.csv(),uid).show(owner.getChildFragmentManager(),"analytics-export");
            });
        },this::dataFailure);
    }
    private LinearLayout vertical(LinearLayout parent){LinearLayout child=new LinearLayout(parent.getContext());child.setOrientation(LinearLayout.VERTICAL);parent.addView(child,new LinearLayout.LayoutParams(-1,-2));return child;}
    private void note(LinearLayout parent,String message){
        android.widget.TextView t=new android.widget.TextView(parent.getContext());t.setText(message);t.setTextAppearance(R.style.TextAppearance_QueueNova_Caption);t.setTextColor(androidx.core.content.ContextCompat.getColor(parent.getContext(),R.color.nova_on_surface_variant));int pad=dp(parent,8);t.setPadding(pad,pad,pad,pad);parent.addView(t,new LinearLayout.LayoutParams(-1,-2));
    }
    private static int dp(View view,int n){return Math.round(n*view.getResources().getDisplayMetrics().density);}
    private void renderAnalyticsTabs(LinearLayout tabs,LinearLayout body,com.ubaid.queuepilot.analytics.AnalyticsReport r,int requestId){
        tabs.removeAllViews();body.removeAllViews();
        NovaWorkspaceUi.filters(tabs,new String[]{"Overview","Queues","Visits","Performance"},analyticsTab,selected->{if(valid(requestId)){analyticsTab=selected;renderAnalyticsTabs(tabs,body,r,requestId);}});
        switch(analyticsTab){
            case "Queues":
                NovaWorkspaceUi.metrics(body,new String[]{"Issued","Waiting"},new String[]{String.valueOf(r.issued),String.valueOf(r.waiting)},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_clock});
                NovaWorkspaceUi.section(body,"Queue outcomes");
                outcomeBars(body,new String[]{"Waiting","Called","Serving","Completed","Cancelled","No-show","Other"},new int[]{r.waiting,r.called,r.serving,r.completed,r.cancelled,r.noShow,Math.max(0,r.issued-r.waiting-r.called-r.serving-r.completed-r.cancelled-r.noShow)},r.issued);
                mix(body,r);break;
            case "Visits":
                NovaWorkspaceUi.metrics(body,new String[]{"Scheduled","Completed"},new String[]{String.valueOf(r.visits),String.valueOf(r.visitCompleted)},new int[]{R.drawable.ic_nova_bookings_v2,R.drawable.ic_nova_check});
                NovaWorkspaceUi.section(body,"Visit outcomes");
                outcomeBars(body,new String[]{"Confirmed","Checked in","Completed","No-show"},new int[]{r.confirmed,r.checkedIn,r.visitCompleted,r.visitNoShow},r.visits);break;
            case "Performance":
                averages(body,r);
                NovaWorkspaceUi.section(body,"Current bay occupancy");
                note(body,r.occupancy()+" • "+r.occupiedBays+" of "+r.activeBays+" active bays (live status).");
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
            android.widget.TextView text=bar.findViewById(R.id.analytics_bar_label);text.setText(total>0?owner.getString(R.string.analytics_bar_with_total,labels[i],values[i],total):owner.getString(R.string.analytics_bar_only,labels[i],values[i]));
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
        ItemDashboardCardBinding loading = card(label, "Loading records…", "Reading server-confirmed data.", null, null);
        request(task, list -> {
            ui.dashContent.removeView(loading.getRoot());
            int before = searchRows.size();
            for (T item : list) if (item != null) render.accept(item);
            int shown = searchRows.size() - before;
            if (shown == 0) card(label, "No records to display", "No matching valid records were returned.", null, null);
            else card("RESULTS",AdminDashboardPolicy.loadedCount(list.size()),"Displayed: " + shown + " • Search applies to loaded records only.",null,null);
        }, this::dataFailure);
    }
    private void serviceList() {
        heading("Service catalog", orgName + " • Active and inactive services");
        card("CATALOG", "Organization services", "Create services or edit their pricing, availability and vehicle support.","Add service",() -> catalogEditor.service(org,null,() -> open(Page.SERVICES)));
        renderList(services.listOrganizationServices(org),"SERVICES", item -> {
            if (!AdminDashboardPolicy.inScope(org,item.getOrganizationId())) return;
            String body = text(item.getDescription(),"No description") + "\n" + CustomerDashboardPolicy.price(item.getPriceMinorUnits(), item.getCurrencyCode())
                + " • " + StaffDashboardPolicy.count(item.getEstimatedDurationMinutes()) + " min";
            if (!StaffDashboardPolicy.validId(item.getServiceId())) return;
            ItemDashboardCardBinding row = card(Boolean.TRUE.equals(item.getIsActive()) ? "ACTIVE" : "INACTIVE", text(item.getName(),"Service"), body, "Edit service", () -> catalogEditor.service(org,item,() -> open(Page.SERVICES)));
            searchable(row,item.getName(),item.getCategory(),body);
            if(Boolean.TRUE.equals(item.getIsActive())) {final int request=generation;NovaWorkspaceUi.secondary(row,"Open queue",()->{if(valid(request))queueDialogs.openToday(org,item.getServiceId(),()->{if(valid(request)){chosenQueueDay=null;open(Page.QUEUES);}});});}
        });
    }
    private void teamList() {
        heading("Team management", orgName + " • Staff service permissions");
        card("TEAM", "Assign services to your staff", "Grant service access here, then assign the staff member to a compatible bay in Operations. Role changes remain restricted.",null,null);
        request(services.listOrganizationServices(org), catalog -> {
            Map<String,String> labels=new HashMap<>();
            for(ServiceModel svc:catalog)if(org.equals(svc.getOrganizationId()))labels.put(svc.getServiceId(),text(svc.getName(),"Service"));
            renderList(admin.listMemberships(org),"TEAM", member -> {
                if (!AdminDashboardPolicy.memberVisible(org,member.getOrganizationId(),member.getRole(),member.getUserId())) return;
                List<String> ids=StaffDashboardPolicy.visibleAssignments(member.getAssignedServiceIds());
                List<String> names=new ArrayList<>();
                for(String id:ids)names.add(labels.getOrDefault(id,id));
                String body="Assigned services: "+(names.isEmpty()?"None":android.text.TextUtils.join(", ",names))
                    +"\nMembership: "+member.getUserId();
                boolean editable="STAFF".equals(member.getRole())&&Boolean.TRUE.equals(member.getIsActive());
                ItemDashboardCardBinding row=card(Boolean.TRUE.equals(member.getIsActive())?"ACTIVE":"INACTIVE",
                    "STAFF".equals(member.getRole())?"Staff member":"Administrator",body,editable?"Manage services":null,
                    ()->editAssignments(member,catalog,ids));
                searchable(row,member.getUserId(),member.getRole(),body);
            });
        },this::dataFailure);
    }
    private void editAssignments(MembershipModel member,List<ServiceModel> catalog,List<String> assigned){
        final int req=generation;
        List<String> options=new ArrayList<>(), ids=new ArrayList<>();
        List<Boolean> adding=new ArrayList<>();
        for(ServiceModel svc:catalog){
            if(!org.equals(svc.getOrganizationId())||svc.getServiceId()==null||assigned.contains(svc.getServiceId())||!Boolean.TRUE.equals(svc.getIsActive()))continue;
            options.add("Assign "+text(svc.getName(),"Service"));ids.add(svc.getServiceId());adding.add(true);
        }
        for(String id:assigned){
            String label=id;
            for(ServiceModel svc:catalog)if(id.equals(svc.getServiceId()))label=text(svc.getName(),id);
            options.add("Remove "+label);ids.add(id);adding.add(false);
        }
        if(options.isEmpty()){new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setMessage("Create an active service first.").setPositiveButton("OK",null).show();return;}
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Service permissions")
            .setItems(options.toArray(new String[0]),(d,which)->{
                if(!valid(req))return;
                Runnable save=()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext())
                    .setTitle(options.get(which)+"?").setMessage("Changes take effect when the staff workspace refreshes.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(x,w)->{
                        if(!valid(req))return;
                        memberships.changeService(org,member.getUserId(),ids.get(which),adding.get(which)).addOnCompleteListener(done->{
                            if(!valid(req))return;
                            RepositoryResult<Void> result=done.isSuccessful()?done.getResult():null;
                            if(result!=null&&result.isSuccess()){open(Page.TEAM);return;}
                            new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Assignment not saved")
                              .setMessage(result==null?"Refresh and try again.":result.getMessage()).setPositiveButton("OK",null).show();
                        });
                    }).show();
                if(adding.get(which)){save.run();return;}
                request(admin.listBays(org), bays->{
                    for(CounterModel bay:bays)if(member.getUserId().equals(bay.getAssignedStaffId())&&ids.get(which).equals(bay.getServiceId())){
                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setMessage("Unassign this member from their service bay first.").setPositiveButton("OK",null).show();return;
                    }
                    if(bays.size()>=50){new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setMessage("Unable to verify all bays. Ask the administrator to review existing assignments.").setPositiveButton("OK",null).show();return;}
                    save.run();
                },this::dataFailure);
            }).setNegativeButton("Close",null).show();
    }
    private final Map<String,String> serviceLabels=new HashMap<>();
    private void serviceLabel(String id,Consumer<String> consume){
        if(id==null){consume.accept("Service");return;}
        String existing=serviceLabels.get(id);
        if(existing!=null){consume.accept(existing);return;}
        final int req=generation;
        services.getService(id).addOnCompleteListener(done->{
            if(!valid(req))return;
            RepositoryResult<ServiceModel> result=done.isSuccessful()?done.getResult():null;
            String label="Service";
            if(result!=null&&result.isSuccess()&&result.getData()!=null&&org.equals(result.getData().getOrganizationId())){
                label=text(result.getData().getName(),"Service");serviceLabels.put(id,label);
            }
            consume.accept(label);
        });
    }
    private void queueList() {
        String day = chosenQueueDay == null ? QueueCustomerPolicy.today(System.currentTimeMillis()) : chosenQueueDay;
        heading("Service queues", orgName + " • " + day);
        card("DATE","Choose service date","Open earlier queues to finish outstanding work.","Change date",()->queueDialogs.pickDate(d->{chosenQueueDay=d;open(Page.QUEUES);}));
        card("QUEUE","Open today’s queue","Choose an active service in the catalog.","Services",()->open(Page.SERVICES));
        renderList(admin.listDailyQueues(org,day),"QUEUES",q -> {
            if (!AdminDashboardPolicy.inScope(org,q.getOrganizationId()) || !day.equals(q.getServiceDate()) || !StaffDashboardPolicy.validId(q.getQueueId()) || !StaffDashboardPolicy.validId(q.getServiceId())) return;
            String body = "Waiting: " + StaffDashboardPolicy.count(q.getWaitingCount()) + "\nCompleted: " + StaffDashboardPolicy.count(q.getCompletedCount());
            ItemDashboardCardBinding row = card(text(q.getStatus(),"Unknown status"),"Service queue",body,"View tokens",() -> {
                queueId=q.getQueueId(); queueService=q.getServiceId(); queueDay=day; open(Page.TOKENS);
            }); searchable(row,q.getStatus(),body);
            serviceLabel(q.getServiceId(),label->{row.cardTitle.setText(label);searchable(row,label,q.getStatus(),body);});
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
                ItemDashboardCardBinding row=card(text(t.getStatus(),"Unknown status"),text(t.getTokenNumber(),"Token"),body,QueueOperatorPolicy.processing(q.getStatus())?"Manage token":null,()->queueDialogs.token(org,queueService,queueId,t,()->open(Page.TOKENS))); searchable(row,t.getTokenNumber(),body,t.getStatus()); if("WALK_IN".equals(t.getSource())&&com.ubaid.queuepilot.utils.PassPolicy.tokenActive(t.getStatus())){final int req=generation;NovaWorkspaceUi.secondary(row,"Show QR",()->{if(valid(req))passes.show("T",t.getTokenId(),text(t.getTokenNumber(),"Token"));});}
            });
        },this::dataFailure);
    }
    private void queueActions(QueueModel q,String service) {
        String id=q.getQueueId();String status=q.getStatus();
        if(!QueueOperatorPolicy.processing(status))return;
        if("OPEN".equals(status)&&QueueCustomerPolicy.today(System.currentTimeMillis()).equals(q.getServiceDate()))card("WALK-IN","Register walk-in","Issue a guest token for a compatible vehicle.","Add walk-in",()->{int request=generation;walkIns.issue(org,service,id,()->valid(request),()->open(Page.TOKENS));});
        card("QR PASS","Verify token pass","Scan or enter a token reference for this queue.","Scan QR",()->{int request=generation;scanner.open("T",org,service,id,()->valid(request),t->queueDialogs.token(org,service,id,t,()->open(Page.TOKENS)),a->{});});
        card("PROCESSING", "Call next customer", "The earliest waiting token is selected from the server. Choose an available bay. Multiple bays can serve simultaneously.", "Call next", ()->queueDialogs.next(org,service,id,()->open(Page.TOKENS)));
        if("OPEN".equals(status))card("QUEUE", "Pause new joins", "Existing tokens can still be processed.", "Pause",()->queueDialogs.state(org,service,id,"PAUSED",()->open(Page.TOKENS)));
        if("PAUSED".equals(status)&&QueueCustomerPolicy.today(System.currentTimeMillis()).equals(q.getServiceDate()))card("QUEUE","Resume new joins","Reopen today's paused queue.","Resume",()->queueDialogs.state(org,service,id,"OPEN",()->open(Page.TOKENS)));
        card("QUEUE","Close queue","Only an empty queue with no active processing can close. Closing is permanent for this date.","Close queue",()->queueDialogs.state(org,service,id,"CLOSED",()->open(Page.TOKENS)));
    }
    private void visitList() {
        heading("Appointments", orgName + " • Recorded visits");
        card("QR PASS","Verify appointment pass","Scan or enter a confirmed appointment reference.","Scan QR",()->{int request=generation;scanner.open("A",org,null,null,()->valid(request),t->{},a->visitDialogs.visit(a,()->open(Page.VISITS)));});
        renderList(admin.listAppointments(org),"VISITS", a -> {
            if (!AdminDashboardPolicy.inScope(org,a.getOrganizationId())) return;
            String body=date(a.getStartTime()) + " – " + date(a.getEndTime());
            ItemDashboardCardBinding row=card(text(a.getStatus(),"Unknown status"),text(a.getVehicleLabel(),"Vehicle unspecified"),body,("CONFIRMED".equals(a.getStatus())||"CHECKED_IN".equals(a.getStatus()))?"Manage visit":null,()->visitDialogs.visit(a,()->open(Page.VISITS)));searchable(row,a.getStatus(),a.getVehicleLabel(),body);serviceLabel(a.getServiceId(),label->{row.cardBody.setText(owner.getString(R.string.line_pair,label,body));searchable(row,label,a.getStatus(),a.getVehicleLabel(),body);});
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
            String body=(Boolean.TRUE.equals(b.getIsActive()) ? "Active" : "Inactive") + "\n"+(b.getAssignedStaffId()==null?"Unassigned":"Staff assigned") + "\nUpdated: " + date(b.getUpdatedAt());
            ItemDashboardCardBinding row=card(text(b.getStatus(),"Unknown status"),text(b.getCounterName(),"Service bay"),body,"Manage slots",()->visitDialogs.bay(b,()->open(Page.BAYS)));searchable(row,b.getStatus(),b.getCounterName(),body);serviceLabel(b.getServiceId(),label->{row.cardBody.setText(owner.getString(R.string.line_pair,label,body));searchable(row,label,b.getStatus(),b.getCounterName(),body);});
            if("SERVICE_BAY".equals(b.getCounterType())){final int requestId=generation;NovaWorkspaceUi.secondary(row,"Edit bay",()->{if(valid(requestId))request(admin.listMemberships(org),members->serviceLabel(b.getServiceId(),label->bayEditor.show(org,b.getServiceId(),label,b,members,()->open(Page.BAYS))),this::dataFailure);});}
        });
    }
    private void feedbackList() {
        heading("Customer feedback", orgName + " • Recorded reviews");
        renderList(admin.listFeedback(org),"FEEDBACK", f -> {
            if (!AdminDashboardPolicy.inScope(org,f.getOrganizationId())) return;
            ItemDashboardCardBinding row=card(AdminDashboardPolicy.rating(f.getRating()),"Service review",text(f.getComment(),"No comment")+"\n"+date(f.getCreatedAt()),null,null);serviceLabel(f.getServiceId(),label->{row.cardTitle.setText(label);searchable(row,label,row.cardBody.getText().toString());});
        });
    }
    private void recordsList() {
        heading("Service history", orgName + " • Completed service records");
        renderList(admin.listServiceRecords(org),"HISTORY", f -> {
            if (!AdminDashboardPolicy.inScope(org,f.getOrganizationId())) return;
            loadedRow("SERVICE RECORD",text(f.getServiceName(),"Service"),(f.getVehicleLabel()==null?"":f.getVehicleLabel()+"\n")+(f.getOdometerKm()==null?"":f.getOdometerKm()+" km\n")+"Completed: "+date(f.getCompletedAt())+(f.getServiceNotes()==null?"":"\n"+f.getServiceNotes()));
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
        NovaWorkspaceUi.setting(ui.dashContent,"Service center","Authorized center: "+text(orgName,org),R.drawable.ic_nova_wrench,changeOrganization);
        NovaWorkspaceUi.setting(ui.dashContent,"Appearance","Light, dark or system default",R.drawable.ic_v2_moon,()->NovaWorkspaceUi.appearance(owner.requireContext()));
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","Account messages and alerts",R.drawable.ic_dash_bell,()->open(Page.NOTIFICATIONS));
        NovaWorkspaceUi.setting(ui.dashContent,"Account access","Refresh your session permissions",R.drawable.ic_nova_shield,recheck);
        NovaWorkspaceUi.section(ui.dashContent,"Workspace & session");
        NovaWorkspaceUi.setting(ui.dashContent,"Switch workspace","Sign in with a different account",R.drawable.ic_nova_switch,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Switch workspace?").setMessage("Your current session and local alerts will be cleared.").setPositiveButton("Continue",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
        NovaWorkspaceUi.setting(ui.dashContent,"Sign out","End your current session",R.drawable.ic_nova_shield,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Sign out?").setPositiveButton("Sign out",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
    }

    private void more() {
        heading("More", "Manage your workspace and account.");
        final int request = generation;
        NovaWorkspaceUi.section(ui.dashContent,"Workspace");
        NovaWorkspaceUi.setting(ui.dashContent,"Team management","Manage staff access and roles",R.drawable.ic_dash_person,()->{if(valid(request))open(Page.TEAM);});
        NovaWorkspaceUi.setting(ui.dashContent,"Operations","Queues, visits and service bays",R.drawable.ic_staff_queue,()->{if(valid(request))open(Page.OPERATIONS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Business analytics","Reports and performance",R.drawable.ic_nova_chart,()->{if(valid(request))open(Page.ANALYTICS);});
        NovaWorkspaceUi.section(ui.dashContent,"Account");
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","View your inbox",R.drawable.ic_dash_bell,()->{if(valid(request))open(Page.NOTIFICATIONS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Administrator account","Profile and workspace settings",R.drawable.ic_dash_person,()->{if(valid(request))open(Page.ACCOUNT);});
    }
    private void ai() {
        heading("Nova AI", "Your service assistant");
        final int req = generation;
        com.ubaid.queuepilot.ai.NovaChat.show(owner, ui.dashContent, uid, "ADMIN", org, () -> valid(req), destination -> {
            if (!valid(req)) return;
            switch (destination) {
                case "SERVICES": open(Page.SERVICES); break;
                case "BAYS": open(Page.BAYS); break;
                case "QUEUES": open(Page.QUEUES); break;
                case "VISITS": open(Page.VISITS); break;
                case "RECORDS": open(Page.RECORDS); break;
                case "ANALYTICS": open(Page.ANALYTICS); break;
                case "TEAM": open(Page.TEAM); break;
                case "FEEDBACK": open(Page.FEEDBACK); break;
                case "AUDIT": open(Page.AUDIT); break;
                case "HOME": open(Page.HOME); break;
                case "NOTIFICATIONS": open(Page.NOTIFICATIONS); break;
                case "ACCOUNT": open(Page.ACCOUNT); break;
                default: open(Page.OPERATIONS);
            }
        });
    }
}
