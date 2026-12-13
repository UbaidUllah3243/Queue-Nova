package com.ubaid.queuepilot.fragments.admin;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.FrameLayout;
import androidx.fragment.app.Fragment;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.ubaid.queuepilot.R;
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
    private enum Page { HOME, SERVICES, TEAM, OPERATIONS, QUEUES, TOKENS, VISITS, BAYS, FEEDBACK, RECORDS, AUDIT, ANALYTICS, NOTIFICATIONS, ACCOUNT }
    private final Fragment owner;
    private final CatalogEditor catalogEditor;
    private final BayEditor bayEditor;
    private OrganizationModel currentOrganization;
    private final FrameLayout host;
    private final LayoutAdminWorkspaceBinding ui;
    private final String uid, org, name;
    private final Runnable changeOrganization, signOut, recheck;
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
    private int generation;
    private int analyticsDays=7;
    private boolean closed, suppressSearch;

    public AdminDashboardController(Fragment owner, FrameLayout host, String name, String organizationId,
            Runnable changeOrganization, Runnable signOut, Runnable recheck) {
        this.owner = owner; this.bayEditor=new BayEditor(owner); this.walkIns=new com.ubaid.queuepilot.fragments.shared.WalkInDialogs(owner); this.scanner=new com.ubaid.queuepilot.fragments.shared.PassScannerDialogs(owner); this.passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner); this.queueDialogs = new QueueOperationsDialogs(owner); this.visitDialogs = new AppointmentOperationsDialogs(owner); this.catalogEditor = new CatalogEditor(owner); this.host = host; this.org = organizationId;
        this.uid = FirebaseManager.getInstance().getCurrentUserId(); this.name = CustomerDashboardPolicy.text(name, "Administrator");
        this.changeOrganization = changeOrganization; this.signOut = signOut; this.recheck = recheck;
        ui = LayoutAdminWorkspaceBinding.inflate(owner.getLayoutInflater(), host, false);
        host.addView(ui.getRoot());
        ui.dashNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.admin_home) open(Page.HOME);
            else if (id == R.id.admin_services) open(Page.SERVICES);
            else if (id == R.id.admin_team) open(Page.TEAM);
            else if (id == R.id.admin_operations) open(Page.OPERATIONS);
            else return false;
            return true;
        });
        ui.dashNav.setOnItemReselectedListener(item -> {
            if (item.getItemId() == R.id.admin_home) open(Page.HOME);
            else if (item.getItemId() == R.id.admin_services) open(Page.SERVICES);
            else if (item.getItemId() == R.id.admin_team) open(Page.TEAM);
            else if (item.getItemId() == R.id.admin_operations) open(Page.OPERATIONS);
        });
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
    public void close() { bayEditor.close(); scanner.close(); walkIns.close(); passes.close(); visitDialogs.close(); queueDialogs.close(); catalogEditor.close(); closed = true; generation++; searchRows.clear(); host.removeAllViews(); }
    private boolean valid(int request) {
        return !closed && request == generation && uid != null && owner.isAdded() && owner.getView() != null
                && uid.equals(FirebaseManager.getInstance().getCurrentUserId());
    }
    public boolean handleBack() {
        if (page == Page.HOME) return false;
        if (page == Page.TOKENS) { open(Page.QUEUES); return true; }
        if (EnumSet.of(Page.QUEUES, Page.VISITS, Page.BAYS, Page.FEEDBACK, Page.RECORDS, Page.AUDIT, Page.ANALYTICS).contains(page)) {
            open(Page.OPERATIONS); return true;
        }
        go(R.id.admin_home, Page.HOME); return true;
    }
    private void go(int id, Page target) {
        if (ui.dashNav.getSelectedItemId() == id) open(target); else ui.dashNav.setSelectedItemId(id);
    }
    private static String text(String v, String fallback) { return CustomerDashboardPolicy.text(v, fallback); }
    private void heading(String title, String subtitle) { ui.dashTitle.setText(title); ui.dashSubtitle.setText(subtitle); }
    private void clear() { searchRows.clear(); ui.dashContent.removeAllViews(); }
    private ItemDashboardCardBinding card(String label, String title, String body, String action, Runnable click) {
        ItemDashboardCardBinding row = ItemDashboardCardBinding.inflate(owner.getLayoutInflater(), ui.dashContent, false);
        set(row, label, title, body, action, click); ui.dashContent.addView(row.getRoot()); return row;
    }
    private void set(ItemDashboardCardBinding row, String label, String title, String body, String action, Runnable click) {
        row.cardEyebrow.setText(label); row.cardTitle.setText(title); row.cardBody.setText(body);
        row.cardAction.setText(action == null ? "" : action);
        row.cardAction.setVisibility(action != null && click != null ? View.VISIBLE : View.GONE);
        final int request = generation;
        row.cardAction.setOnClickListener(v -> { if (click != null && valid(request)) click.run(); });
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
        scanner.close(); walkIns.close(); passes.close();
        visitDialogs.close();
        queueDialogs.close();
        if (closed) return;
        if (!valid(generation)) { recheck.run(); return; }
        page = next; generation++; clear();
        suppressSearch = true; ui.dashSearch.setText(""); suppressSearch = false;
        ui.dashSearch.clearFocus(); ui.dashScroll.scrollTo(0,0);
        ui.dashSearchLayout.setVisibility(next == Page.ACCOUNT ? View.GONE : View.VISIBLE);
        heading("Admin workspace", "Checking your service center access…");
        card("SECURE WORKSPACE", "Verifying access…", "Loading server-confirmed records.", null, null);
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
                        case HOME: home(); break;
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
                    }
                }, r -> unavailable(error(r)));
            }, r -> unavailable(error(r)));
        }, r -> unavailable(error(r)));
    }
    private void home() {
        heading("Hello, " + name, orgName + " • Administration");
        card("ORGANIZATION", orgName, "Service center ID: " + org + "\nTime zone: " + StaffDashboardPolicy.zone(zoneId).getID(), "Manage account", () -> open(Page.ACCOUNT));
        card("SETTINGS", "Service center details", "Edit the public name, description, address and contact details.", "Edit service center", () -> catalogEditor.organization(org, currentOrganization, () -> open(Page.HOME)));
        ItemDashboardCardBinding catalog = card("CATALOG", "Loading services…", "Checking the organization catalog.", null, null);
        request(services.listOrganizationServices(org), list -> {
            int count = 0, active = 0;
            for (ServiceModel item : list) if (AdminDashboardPolicy.inScope(org,item.getOrganizationId())) {
                count++; if (Boolean.TRUE.equals(item.getIsActive())) active++;
            }
            set(catalog,"CATALOG",AdminDashboardPolicy.loadedCount(count),"Active in loaded records: " + active,"View services",() -> go(R.id.admin_services, Page.SERVICES));
        }, this::dataFailure);
        ItemDashboardCardBinding today = card("TODAY", "Loading queue summaries…", "Reading today's service date.", null, null);
        String day = QueueCustomerPolicy.today(System.currentTimeMillis());
        request(admin.listDailyQueues(org, day), list -> {
            int count = 0;
            for (QueueModel q : list) if (AdminDashboardPolicy.inScope(org,q.getOrganizationId()) && day.equals(q.getServiceDate())) count++;
            set(today,"TODAY • " + day,AdminDashboardPolicy.loadedCount(count),"Recorded queues, not a lifetime total.","View operations",() -> go(R.id.admin_operations, Page.OPERATIONS));
        }, this::dataFailure);
        card("TEAM", "Organization memberships", "Inspect staff and administrator assignments.", "View team", () -> go(R.id.admin_team, Page.TEAM));
        card("OPERATIONS", "Business activity", "Review queues, appointments, bays, service history, feedback and audit entries.", "Open operations", () -> go(R.id.admin_operations, Page.OPERATIONS));
    }
    private void operations() {
        heading("Operations", orgName + " • Business activity");
        card("ANALYTICS", "Business analytics", "Review service activity, customer mix and performance reports.", "View analytics", () -> open(Page.ANALYTICS));
        card("QUEUES", "Service queues", "Manage daily queues and active tokens.", "View queues", () -> open(Page.QUEUES));
        card("VISITS", "Appointments", "Inspect confirmed and historical visit records.", "View appointments", () -> open(Page.VISITS));
        card("BAYS", "Service bays", "Create bays, assign staff and manage appointment availability.", "View bays", () -> open(Page.BAYS));
        card("HISTORY", "Completed service records", "Inspect recorded service history.", "View records", () -> open(Page.RECORDS));
        card("FEEDBACK", "Customer feedback", "Review recorded ratings and comments.", "View feedback", () -> open(Page.FEEDBACK));
        card("AUDIT", "Activity log", "Inspect available operational audit entries.", "View activity", () -> open(Page.AUDIT));
    }
    private void analytics(){
        final int reportGeneration=generation;
        heading("Business analytics",orgName+" • Pakistan service time");
        com.ubaid.queuepilot.analytics.AnalyticsReport.Window w=new com.ubaid.queuepilot.analytics.AnalyticsReport.Window(System.currentTimeMillis(),analyticsDays);
        card("PERIOD",w.days.get(0)+" to "+w.days.get(w.days.size()-1),"Token cohort by issue date; appointments by scheduled date.","Change period",()->{
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Report period").setItems(new String[]{"Today","Last 7 days","Last 30 days"},(d,i)->{if(valid(reportGeneration)){analyticsDays=new int[]{1,7,30}[i];open(Page.ANALYTICS);}}).show();
        });
        ItemDashboardCardBinding loading=card("REPORT","Loading analytics…","Reading organization records from the server.",null,null);
        request(new BusinessAnalyticsRepository().load(org,w),r->{
            ui.dashContent.removeView(loading.getRoot());
            card("COVERAGE",r.partial||r.invalid>0?"Incomplete report":"Report loaded","Up to 250 documents per collection. Data is read across separate queries, not one atomic snapshot. Invalid records: "+r.invalid+". Cancelled appointments are not retained by the booking model.",null,null);
            card("TOKEN ACTIVITY",r.issued+" issued","Completed: "+r.completed+" • Cancelled: "+r.cancelled+" • No-show: "+r.noShow+"\nWaiting: "+r.waiting+" • Called: "+r.called+" • Serving: "+r.serving,null,null);
            card("CUSTOMER MIX",r.online+" online / "+r.walkIn+" walk-in","Other sources: "+r.other,null,null);
            analyticsBar("Online",r.online,r.issued);analyticsBar("Walk-in",r.walkIn,r.issued);if(r.other>0)analyticsBar("Other",r.other,r.issued);
            card("PERFORMANCE",r.avgWait()+" min average wait","Issue to service start ("+r.waitSamples+" samples). Average service: "+r.avgService()+" min ("+r.serviceSamples+" completed samples).",null,null);
            card("SCHEDULED VISITS",r.visits+" bookings","Confirmed: "+r.confirmed+" • Checked in: "+r.checkedIn+" • Completed: "+r.visitCompleted+" • No-show: "+r.visitNoShow,null,null);
            card("BAYS NOW",r.occupancy()+" current occupancy","Occupied: "+r.occupiedBays+" / "+r.activeBays+" active • Available: "+r.availableBays+" • Other active: "+r.otherBays+" • Inactive: "+r.inactiveBays+". Not historical utilization.",null,null);
            analyticsBar("Occupied now",r.occupiedBays,r.activeBays);
            card("RECORDS",r.historyCompleted+" registered service completions","Daily queue counters: "+r.queueIssued+" issued, "+r.queueCompleted+" completed. Counters and token cohort can differ.",null,null);
            card("DAILY TREND","Tokens issued per day","Bars scaled to the busiest loaded day.",null,null);
            int max=1;for(int count:r.daily.values())max=Math.max(max,count);
            for(Map.Entry<String,Integer> e:r.daily.entrySet())analyticsBar(e.getKey(),e.getValue(),max);
            card("EXPORT","Download CSV report","Aggregate metrics only; includes range and coverage note.","Save CSV",()->{
                if(owner.getChildFragmentManager().findFragmentByTag("analytics-export")==null&&!owner.getChildFragmentManager().isStateSaved())AnalyticsExportDialog.create(r.csv(),uid).show(owner.getChildFragmentManager(),"analytics-export");
            });
        },this::dataFailure);
    }
    private void analyticsBar(String label,int value,int max){
        View bar=owner.getLayoutInflater().inflate(R.layout.item_analytics_bar,ui.dashContent,false);
        android.widget.TextView text=bar.findViewById(R.id.analytics_bar_label);text.setText(label+"  •  "+value);
        android.widget.ProgressBar progress=bar.findViewById(R.id.analytics_bar_value);progress.setMax(Math.max(1,max));progress.setProgress(value);
        ui.dashContent.addView(bar);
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
                + " • " + StaffDashboardPolicy.count(item.getEstimatedDurationMinutes()) + " min\nService ID: " + text(item.getServiceId(),"Unknown");
            if (!StaffDashboardPolicy.validId(item.getServiceId())) return;
            ItemDashboardCardBinding row = card(Boolean.TRUE.equals(item.getIsActive()) ? "ACTIVE" : "INACTIVE", text(item.getName(),"Service"), body, "Edit service", () -> catalogEditor.service(org,item,() -> open(Page.SERVICES)));
            searchable(row,item.getName(),item.getCategory(),body);
            if(Boolean.TRUE.equals(item.getIsActive())) card("QUEUE",text(item.getName(),"Service"),"Open this service’s daily queue.","Open today’s queue",()->queueDialogs.openToday(org,item.getServiceId(),()->{chosenQueueDay=null;open(Page.QUEUES);}));
        });
    }
    private void teamList() {
        heading("Team", orgName + " • Membership directory");
        card("MEMBERSHIPS", "Staff and administrators", "Displays membership UIDs and service assignments. Personal profiles and role changes are not available here.",null,null);
        renderList(admin.listMemberships(org),"TEAM", member -> {
            if (!AdminDashboardPolicy.memberVisible(org,member.getOrganizationId(),member.getRole(),member.getUserId())) return;
            List<String> ids = StaffDashboardPolicy.visibleAssignments(member.getAssignedServiceIds());
            String body = "UID: " + member.getUserId() + "\nAssigned service IDs: " + (ids.isEmpty() ? "None recorded" : android.text.TextUtils.join(", ",ids));
            loadedRow(Boolean.TRUE.equals(member.getIsActive()) ? "ACTIVE MEMBERSHIP" : "INACTIVE MEMBERSHIP",member.getRole(),body);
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
                ItemDashboardCardBinding row=card(text(t.getStatus(),"Unknown status"),text(t.getTokenNumber(),"Token"),body,QueueOperatorPolicy.processing(q.getStatus())?"Manage token":null,()->queueDialogs.token(org,queueService,queueId,t,()->open(Page.TOKENS))); searchable(row,t.getTokenNumber(),body,t.getStatus()); if("WALK_IN".equals(t.getSource())&&com.ubaid.queuepilot.utils.PassPolicy.tokenActive(t.getStatus()))card("GUEST PASS",text(t.getTokenNumber(),"Token"),"Show the QR reference to the guest.","Show QR",()->passes.show("T",t.getTokenId(),text(t.getTokenNumber(),"Token")));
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
            String body="Service: " + text(a.getServiceId(),"Unknown") + "\n" + date(a.getStartTime()) + " – " + date(a.getEndTime());
            ItemDashboardCardBinding row=card(text(a.getStatus(),"Unknown status"),text(a.getVehicleLabel(),"Vehicle unspecified"),body,("CONFIRMED".equals(a.getStatus())||"CHECKED_IN".equals(a.getStatus()))?"Manage visit":null,()->visitDialogs.visit(a,()->open(Page.VISITS)));searchable(row,a.getStatus(),a.getVehicleLabel(),body);
        });
    }
    private void bayList() {
        heading("Service bays", orgName + " • Configuration and availability");
        card("BAY CATALOG","Configure service bays","Create a bay for an active service. Existing queue processing remains single-lane.","Add bay",()->request(services.listActiveServices(org),items->{
            if(items.isEmpty()){card("BAYS","No active services","Create a service first.","Services",()->open(Page.SERVICES));return;}
            String[] labels=new String[items.size()];for(int i=0;i<items.size();i++)labels[i]=text(items.get(i).getName(),"Service");
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Select service").setItems(labels,(d,i)->{ServiceModel service=items.get(i);request(admin.listMemberships(org),members->bayEditor.show(org,service.getServiceId(),labels[i],null,members,()->open(Page.BAYS)),this::dataFailure);}).setNegativeButton("Cancel",null).show();
        },this::dataFailure));
        renderList(admin.listBays(org),"BAYS", b -> {
            if (!AdminDashboardPolicy.inScope(org,b.getOrganizationId())) return;
            String body="Service: " + text(b.getServiceId(),"Unknown") + "\n" + (Boolean.TRUE.equals(b.getIsActive()) ? "Active" : "Inactive") + "\nAssigned staff UID: " + text(b.getAssignedStaffId(),"Unassigned") + "\nUpdated: " + date(b.getUpdatedAt());
            ItemDashboardCardBinding row=card(text(b.getStatus(),"Unknown status"),text(b.getCounterName(),"Service bay"),body,"Manage slots",()->visitDialogs.bay(b,()->open(Page.BAYS)));searchable(row,b.getStatus(),b.getCounterName(),body);
            if("SERVICE_BAY".equals(b.getCounterType()))card("CONFIGURATION",text(b.getCounterName(),"Service bay"),"Edit name, staff assignment or appointment availability.","Edit bay",()->request(admin.listMemberships(org),members->bayEditor.show(org,b.getServiceId(),b.getServiceId(),b,members,()->open(Page.BAYS)),this::dataFailure));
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
    private void notificationList() {
        heading("Notifications", "Your latest account notifications");
        ItemDashboardCardBinding loading = card("INBOX", "Loading notifications…", "Reading server records.", null, null);
        request(notifications.listMyNotifications(), list -> {
            ui.dashContent.removeView(loading.getRoot());
            if (list.isEmpty()) card("INBOX", "You're all caught up", "No notifications recorded.", null, null);
            for (NotificationModel n : list) {
                if (!uid.equals(n.getUserId())) continue;
                String title = text(n.getTitle(), "Notification"), body = text(n.getMessage(), "") + "\n" + date(n.getCreatedAt());
                boolean read = Boolean.TRUE.equals(n.getIsRead());
                ItemDashboardCardBinding row = card(read ? "READ" : "UNREAD",title,body,
                        !read && StaffDashboardPolicy.validId(n.getNotificationId()) ? "Mark as read" : null,
                        () -> markRead(n.getNotificationId())); searchable(row,title,body);
            }
        }, this::dataFailure);
    }
    private void markRead(String id) {
        if (!valid(generation)) return;
        final int request = ++generation; clear(); card("INBOX", "Updating notification…", "Confirming with server.", null, null);
        notifications.markRead(id).addOnCompleteListener(done -> {
            if (!valid(request)) return;
            RepositoryResult<Void> result = done.isSuccessful() ? done.getResult() : null;
            if (result != null && result.isSuccess()) open(Page.NOTIFICATIONS); else dataFailure(result);
        });
    }
    private void account() {
        heading("Admin account", "Verified administrator workspace");
        card("PROFILE", name, orgName + "\nRole: ADMIN\nService center ID: " + org, "Check account access", recheck);
        card("WORKSPACE", "Change service center", "Only your authorized memberships can open a workspace.", "Change workspace", changeOrganization);
        card("SESSION", "Sign out securely", "Clear the current session and catalog cache.", "Sign out", signOut);
    }
}
