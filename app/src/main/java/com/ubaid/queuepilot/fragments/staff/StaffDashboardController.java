package com.ubaid.queuepilot.fragments.staff;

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
import com.ubaid.queuepilot.databinding.LayoutStaffWorkspaceBinding;
import com.ubaid.queuepilot.databinding.ItemDashboardCardBinding;
import com.ubaid.queuepilot.firebase.FirebaseManager;
import com.ubaid.queuepilot.models.*;
import com.ubaid.queuepilot.repositories.*;
import com.ubaid.queuepilot.utils.AccountAccessPolicy;
import com.ubaid.queuepilot.utils.CustomerDashboardPolicy;
import com.ubaid.queuepilot.utils.StaffDashboardPolicy;
import java.text.DateFormat;
import java.util.*;
import java.util.function.Consumer;

/** Staff workspace with transactional queue operations. */
public final class StaffDashboardController {
    private enum Page { HOME, QUEUES, TOKENS, VISITS, BAYS, NOTIFICATIONS, ACCOUNT, MORE, AI }
    private final Fragment owner;
    private final FrameLayout host;
    private final LayoutStaffWorkspaceBinding ui;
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
    private final TokenRepository tokens = new TokenRepository();
    private final AppointmentRepository appointments = new AppointmentRepository();
    private final CounterRepository counters = new CounterRepository();
    private final NotificationRepository notifications = new NotificationRepository();
    private final Map<View, String> searchRows = new LinkedHashMap<>();
    private List<String> assigned = Collections.emptyList();
    private String orgName, zoneId, selectedService, serviceName, queueId, queueDay;
    private Page page = Page.HOME;
    private Page lastPrimary=Page.HOME;
    private boolean syncingNav;
    private Page aiPrevious=Page.HOME;
    private boolean restoringPage;
    private int generation;
    private boolean closed, suppressSearch;

    public StaffDashboardController(Fragment owner, FrameLayout host, String name, String organizationId,
            Runnable changeOrganization, Runnable signOut, Runnable recheck, Runnable editProfile) {
        this.owner = owner; this.walkIns=new com.ubaid.queuepilot.fragments.shared.WalkInDialogs(owner); this.scanner=new com.ubaid.queuepilot.fragments.shared.PassScannerDialogs(owner); this.passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner); this.queueDialogs = new QueueOperationsDialogs(owner); this.visitDialogs = new AppointmentOperationsDialogs(owner); this.host = host; this.org = organizationId;
        this.uid = FirebaseManager.getInstance().getCurrentUserId(); this.name = StaffDashboardPolicy.name(name);
        this.changeOrganization = changeOrganization; this.signOut = signOut; this.recheck = recheck; this.editProfile=editProfile;
        ui = LayoutStaffWorkspaceBinding.inflate(owner.getLayoutInflater(), host, false);
        host.addView(ui.getRoot());
        ui.dashNav.setOnItemSelectedListener(item -> {
            if(syncingNav)return true;
            int id = item.getItemId();
            if (id == R.id.staff_home) open(Page.HOME);
            else if (id == R.id.staff_queues) open(Page.QUEUES);
            else if (id == R.id.staff_visits) open(Page.VISITS);
            else if (id == R.id.staff_bays) open(Page.BAYS);
            else if (id == R.id.staff_more) open(Page.MORE);
            else return false;
            return true;
        });
        ui.dashNav.setOnItemReselectedListener(item -> {
            if(syncingNav)return;
            int id = item.getItemId();
            if (id == R.id.staff_home) open(Page.HOME);
            else if (id == R.id.staff_queues) open(Page.QUEUES);
            else if (id == R.id.staff_visits) open(Page.VISITS);
            else if (id == R.id.staff_bays) open(Page.BAYS);
            else if (id == R.id.staff_more) open(Page.MORE);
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
        android.os.Bundle b=new android.os.Bundle();b.putString("uid",uid);b.putString("role","staff");b.putString("scope",org);b.putString("page",page.name());b.putString("last",lastPrimary.name());b.putString("aiPrevious",aiPrevious.name());b.putString("selectedService",selectedService);b.putString("serviceName",serviceName);b.putString("queueId",queueId);b.putString("queueDay",queueDay);b.putString("chosenQueueDay",chosenQueueDay);return b;
    }
    public void restore(android.os.Bundle b) {
        if(b==null || uid==null || !uid.equals(b.getString("uid")) || !"staff".equals(b.getString("role")) || !org.equals(b.getString("scope")))return;
        try { selectedService=b.getString("selectedService");serviceName=b.getString("serviceName");queueId=b.getString("queueId");queueDay=b.getString("queueDay");chosenQueueDay=b.getString("chosenQueueDay"); lastPrimary=Page.valueOf(b.getString("last","HOME"));aiPrevious=Page.valueOf(b.getString("aiPrevious","HOME"));restoringPage=true; try { open(Page.valueOf(b.getString("page","HOME"))); } finally { restoringPage=false; } } catch(IllegalArgumentException e) { open(Page.HOME); }
    }
    public void close() { scanner.close(); walkIns.close(); passes.close(); visitDialogs.close(); queueDialogs.close(); closed = true; generation++; searchRows.clear(); assigned = Collections.emptyList(); host.removeAllViews(); }
    private boolean valid(int request) {
        return !closed && request == generation && uid != null && owner.isAdded() && owner.getView() != null
                && uid.equals(FirebaseManager.getInstance().getCurrentUserId());
    }
    public boolean handleBack() {
        if (page == Page.HOME) return false;
        if (page == Page.AI) { open(aiPrevious == Page.AI ? Page.HOME : aiPrevious); return true; }
        if (page == Page.MORE) { open(Page.HOME); return true; }
        if (page == Page.ACCOUNT || page == Page.NOTIFICATIONS) { open(lastPrimary); return true; }

        if (page == Page.TOKENS) { open(Page.QUEUES); return true; }
        go(R.id.staff_home, Page.HOME); return true;
    }
    private void go(int id, Page target) {
        open(target);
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
        generation++; clear(); assigned = Collections.emptyList();
        heading("Access unavailable", "No new staff data can be confirmed.");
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
        if(next==Page.AI && page!=Page.AI && !restoringPage) aiPrevious=page;
        boolean primary = next == Page.HOME || next == Page.QUEUES || next == Page.VISITS || next == Page.BAYS || next == Page.MORE;
        if(primary) { lastPrimary=next; int id=ui.dashNav.getSelectedItemId(); switch(next){case HOME: id=R.id.staff_home;break;case QUEUES: id=R.id.staff_queues;break;case VISITS: id=R.id.staff_visits;break;case BAYS: id=R.id.staff_bays;break;case MORE: id=R.id.staff_more;break;default:break;} syncingNav=true; try { if(ui.dashNav.getSelectedItemId()!=id)ui.dashNav.setSelectedItemId(id); } finally { syncingNav=false; } }
        ui.dashNav.setVisibility(primary?View.VISIBLE:View.GONE);
        ui.dashBack.setVisibility(next==Page.HOME?View.GONE:View.VISIBLE);
        ui.dashTheme.setVisibility(next==Page.HOME?View.VISIBLE:View.GONE);
        ui.dashAi.setVisibility(next==Page.AI?View.GONE:View.VISIBLE);
        page = next; generation++; clear();
        suppressSearch = true; ui.dashSearch.setText(""); suppressSearch = false;
        ui.dashSearch.clearFocus(); ui.dashScroll.scrollTo(0,0);
        ui.dashSearchLayout.setVisibility(next == Page.ACCOUNT || next == Page.HOME || next == Page.NOTIFICATIONS || next == Page.MORE || next == Page.AI ? View.GONE : View.VISIBLE);
        ui.dashRefresh.setVisibility(next==Page.AI || next==Page.MORE ? View.GONE : View.VISIBLE);
        heading("Staff workspace", "Checking your service center access…");
        card("SECURE WORKSPACE", "Verifying access…", "Loading server-confirmed records.", null, null);
        if (!StaffDashboardPolicy.validId(org)) { unavailable("Invalid service center ID."); return; }
        request(users.getMyProfile(), profile -> {
            if (!uid.equals(profile.getUid()) || !"STAFF".equals(profile.getRole()) || !"ACTIVE".equals(profile.getAccountStatus())) {
                unavailable("Your staff account is not active."); return;
            }
            request(memberships.getMyMembership(org), member -> {
                if (!AccountAccessPolicy.membershipAllowed(uid, org, "STAFF", member.getUserId(), member.getOrganizationId(), member.getRole(), member.getIsActive())) {
                    unavailable("No matching active staff membership."); return;
                }
                assigned = StaffDashboardPolicy.visibleAssignments(member.getAssignedServiceIds());
                if (!StaffDashboardPolicy.assigned(assigned, selectedService)) { selectedService = assigned.isEmpty()?null:assigned.get(0); serviceName = null; queueId = null; queueDay = null; }
                request(organizations.getOrganization(org), organization -> {
                    if (!org.equals(organization.getOrganizationId()) || !Boolean.TRUE.equals(organization.getIsActive()) || !"AUTOMOTIVE".equals(organization.getIndustry())) {
                        unavailable("This service center is not active."); return;
                    }
                    orgName = text(organization.getName(), org); zoneId = organization.getTimeZone();
                    clear();
                    if (next == Page.HOME) home();
                    else if (next == Page.ACCOUNT) account();
                    else if (next == Page.NOTIFICATIONS) notificationList();
                    else if (next == Page.MORE) more();
                    else if (next == Page.AI) ai();
                    else if (selectedService == null) chooseFirst();
                    else validateService(next);
                }, r -> unavailable(error(r)));
            }, r -> unavailable(error(r)));
        }, r -> unavailable(error(r)));
    }
    private void chooseFirst() {
        heading("Choose an assigned service", orgName);
        card("SERVICE SELECTION", "Select a service first", "Open Home to choose a service assigned to your account.", "Assigned services", () -> go(R.id.staff_home, Page.HOME));
    }
    private void validateService(Page next) {
        final String id = selectedService;
        card("SERVICE", "Checking service…", "Confirming your assigned service.", null, null);
        request(services.getService(id), service -> {
            if (!id.equals(service.getServiceId()) || !StaffDashboardPolicy.scopedService(org, assigned, service.getOrganizationId(), service.getServiceId())) {
                unavailable("This service is outside the assigned workspace."); return;
            }
            serviceName = text(service.getName(), id); clear();
            switch (next) {
                case QUEUES: queueList(); break;
                case TOKENS: tokenList(); break;
                case VISITS: visitList(); break;
                case BAYS: bayList(); break;
                default: home(); break;
            }
        }, this::dataFailure);
    }
    private void home() {
        heading("Hello, " + name, orgName + " • Staff operations");
        card("OPERATIONS OVERVIEW", selectedService == null ? "No service selected" : text(serviceName, "Assigned service"),
                "Select an assigned service below to view today's queue, recent appointments and service bays.", null, null);
        NovaWorkspaceUi.section(ui.dashContent,"Quick actions");
        NovaWorkspaceUi.shortcuts(ui.dashContent,new String[]{"Queues","Visits","Bays"},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_bookings,R.drawable.ic_nova_wrench},new Runnable[]{()->go(R.id.staff_queues,Page.QUEUES),()->go(R.id.staff_visits,Page.VISITS),()->go(R.id.staff_bays,Page.BAYS)});
        if (assigned.isEmpty()) {
            card("ASSIGNMENTS", "No assigned services", "Contact your administrator to obtain a service assignment.", null, null); return;
        }
        NovaWorkspaceUi.section(ui.dashContent,"Assigned services • "+assigned.size());
        if(selectedService!=null) {
            final String day=QueueCustomerPolicy.today(System.currentTimeMillis());
            LinearLayout metrics=NovaWorkspaceUi.metrics(ui.dashContent,new String[]{"Waiting today","Completed today"},new String[]{"…","…"},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_check});
            request(queues.listServiceQueues(org,selectedService,day),list->{long waiting=0,completed=0;for(QueueModel q:list){if(!org.equals(q.getOrganizationId())||!selectedService.equals(q.getServiceId()))continue;waiting+=q.getWaitingCount()==null?0:q.getWaitingCount();completed+=q.getCompletedCount()==null?0:q.getCompletedCount();}NovaWorkspaceUi.metricValue(metrics,0,String.valueOf(waiting)+(list.size()==50?"+":""));NovaWorkspaceUi.metricValue(metrics,1,String.valueOf(completed)+(list.size()==50?"+":""));},r->{NovaWorkspaceUi.metricValue(metrics,0,"—");NovaWorkspaceUi.metricValue(metrics,1,"—");});
            LinearLayout capacity=NovaWorkspaceUi.metrics(ui.dashContent,new String[]{"Active bays","Occupied now"},new String[]{"…","…"},new int[]{R.drawable.ic_nova_services,R.drawable.ic_nova_car});
            request(counters.listServiceCounters(org,selectedService),list->{int active=0,busy=0;for(CounterModel b:list)if(org.equals(b.getOrganizationId())&&selectedService.equals(b.getServiceId())&&Boolean.TRUE.equals(b.getIsActive())){active++;if(b.getCurrentTokenId()!=null)busy++;}String suffix=list.size()==50?"+":"";NovaWorkspaceUi.metricValue(capacity,0,active+suffix);NovaWorkspaceUi.metricValue(capacity,1,busy+suffix);},e->{NovaWorkspaceUi.metricValue(capacity,0,"—");NovaWorkspaceUi.metricValue(capacity,1,"—");});
        }
        for (String id : assigned) {
            ItemDashboardCardBinding row = card("SERVICE", "Loading service…", id, null, null);
            request(services.getService(id), service -> {
                if (!id.equals(service.getServiceId()) || !StaffDashboardPolicy.scopedService(org, assigned, service.getOrganizationId(), service.getServiceId())) {
                    set(row,"UNAVAILABLE","Service unavailable","Service does not match this workspace.",null,null); return;
                }
                String title = text(service.getName(), id);
                String status = Boolean.TRUE.equals(service.getIsActive()) ? "ACTIVE" : "INACTIVE";
                String body = text(service.getDescription(), "No description") + "\n" + status;
                set(row,"ASSIGNED SERVICE",title,body,"Open service",() -> {
                    selectedService = id; serviceName = title; queueId = null; queueDay = null; go(R.id.staff_queues, Page.QUEUES);
                }); searchable(row,title,body,id);
            }, r -> set(row,"UNAVAILABLE","Couldn't load assigned service",id + "\n" + error(r),"Retry",() -> open(Page.HOME)));
        }
    }
    private void queueList() {
        final String day = chosenQueueDay == null ? QueueCustomerPolicy.today(System.currentTimeMillis()) : chosenQueueDay;
        heading("Service queues", serviceName + " • " + day);
        card("DATE","Choose service date","Open earlier queues to finish outstanding work.","Change date",()->queueDialogs.pickDate(d->{chosenQueueDay=d;open(Page.QUEUES);}));
        if(QueueCustomerPolicy.today(System.currentTimeMillis()).equals(day)) card("QUEUE","Open today’s queue","Create a queue if one does not exist.","Open queue",()->queueDialogs.openToday(org,selectedService,()->open(Page.QUEUES)));
        card("SERVICE", serviceName, "Queue summaries use recorded server counts. Select a queue to manage it.", "Change service", () -> go(R.id.staff_home, Page.HOME));
        ItemDashboardCardBinding loading = card("QUEUE", "Loading queues…", "Checking today's service date.", null, null);
        request(queues.listServiceQueues(org, selectedService, day), list -> {
            ui.dashContent.removeView(loading.getRoot());
            if (list.isEmpty()) card("QUEUE", "No queue for today", "A queue has not been opened for this service date.", null, null);
            for (QueueModel q : list) {
                if (!org.equals(q.getOrganizationId()) || !selectedService.equals(q.getServiceId()) || !day.equals(q.getServiceDate()) || !StaffDashboardPolicy.validId(q.getQueueId())) continue;
                String status = text(q.getStatus(), "Unknown status");
                String body = "Waiting: " + StaffDashboardPolicy.count(q.getWaitingCount()) + "\nCompleted: " + StaffDashboardPolicy.count(q.getCompletedCount())
                        + "\nLatest started sequence: " + StaffDashboardPolicy.count(q.getCurrentServingNumber());
                ItemDashboardCardBinding row = card("QUEUE • " + status, serviceName, body, "View tokens", () -> { queueId = q.getQueueId(); queueDay = day; open(Page.TOKENS); });
                searchable(row,status,body,q.getQueueId());
            }
        }, this::dataFailure);
    }
    private void tokenList() {
        if (!StaffDashboardPolicy.validId(queueId)) { open(Page.QUEUES); return; }
        heading("Queue tokens", serviceName + " • " + text(queueDay, "Service date"));
        card("QUEUE", "Token list", "Up to 50 active records. Call next queries the earliest waiting token separately.", "Back to queues", () -> open(Page.QUEUES));
        ItemDashboardCardBinding loading = card("TOKENS", "Loading tokens…", "Reading assigned queue records.", null, null);
        // Confirm queue linkage rather than trusting the selected ID alone.
        request(queues.getQueue(queueId), q -> {
            if (!queueId.equals(q.getQueueId()) || !org.equals(q.getOrganizationId()) || !selectedService.equals(q.getServiceId()) || !Objects.equals(queueDay,q.getServiceDate())) {
                unavailable("Queue does not belong to this selected service."); return;
            }
            queueActions(q,selectedService);
            request(queueOps.activeTokens(org, selectedService, queueId), list -> {
                ui.dashContent.removeView(loading.getRoot());
                if (list.isEmpty()) card("TOKENS", "No tokens recorded", "Confirmed tokens will appear here.", null, null);
                for (TokenModel t : list) {
                    if (!org.equals(t.getOrganizationId()) || !selectedService.equals(t.getServiceId()) || !queueId.equals(t.getQueueId())) continue;
                    String number = text(t.getTokenNumber(), "Token"), status = text(t.getStatus(), "Unknown status");
                    String body = text(t.getVehicleLabel(), "Vehicle not specified") + "\nCreated: " + date(t.getCreatedAt());
                    ItemDashboardCardBinding row = card(status,number,body,QueueOperatorPolicy.processing(q.getStatus()) ? "Manage token" : null,()->queueDialogs.token(org,selectedService,queueId,t,()->open(Page.TOKENS))); searchable(row,status,number,body); if("WALK_IN".equals(t.getSource())&&com.ubaid.queuepilot.utils.PassPolicy.tokenActive(t.getStatus()))card("GUEST PASS",number,"Show the QR reference to the guest.","Show QR",()->passes.show("T",t.getTokenId(),number));
                }
            }, this::dataFailure);
        }, this::dataFailure);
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
        heading("Appointments", serviceName + " • Recent scheduled visits");
        card("QR PASS","Verify appointment pass","Scan or enter a confirmed appointment reference.","Scan QR",()->{int request=generation;scanner.open("A",org,selectedService,null,()->valid(request),t->{},a->visitDialogs.visit(a,()->open(Page.VISITS)));});
        card("SERVICE", serviceName, "Up to 50 records, ordered by scheduled start time (latest first). Manage confirmed visits and check in customers during the scheduled window.", "Change service", () -> go(R.id.staff_home, Page.HOME));
        ItemDashboardCardBinding loading = card("VISITS", "Loading appointments…", "Reading assigned service records.", null, null);
        request(appointments.listServiceAppointmentsForStaff(org, selectedService), list -> {
            ui.dashContent.removeView(loading.getRoot());
            if (list.isEmpty()) card("VISITS", "No appointments recorded", "Confirmed visits will appear here.", null, null);
            for (AppointmentModel a : list) {
                if (!org.equals(a.getOrganizationId()) || !selectedService.equals(a.getServiceId())) continue;
                String title = text(a.getVehicleLabel(), "Vehicle not specified"), status = text(a.getStatus(), "Unknown status");
                String body = date(a.getStartTime()) + " – " + date(a.getEndTime()) + "\n" + text(a.getNotes(), "No notes");
                ItemDashboardCardBinding row = card(status,title,body,("CONFIRMED".equals(a.getStatus())||"CHECKED_IN".equals(a.getStatus()))?"Manage visit":null,()->visitDialogs.visit(a,()->open(Page.VISITS))); searchable(row,status,title,body);
            }
        }, this::dataFailure);
    }
    private void bayList() {
        heading("Service bays", serviceName + " • Server-confirmed bay records");
        card("SERVICE", serviceName, "Bay assignments are configured by your administrator. Refresh to see current bay occupancy.", "Change service", () -> go(R.id.staff_home, Page.HOME));
        ItemDashboardCardBinding loading = card("BAYS", "Loading service bays…", "Reading assigned service records.", null, null);
        request(counters.listServiceCounters(org, selectedService), list -> {
            ui.dashContent.removeView(loading.getRoot());
            if (list.isEmpty()) card("BAYS", "No service bays configured", "Ask your administrator to configure service bays.", null, null);
            for (CounterModel c : list) {
                if (!org.equals(c.getOrganizationId()) || !selectedService.equals(c.getServiceId())) continue;
                String title = text(c.getCounterName(), "Service bay"), status = text(c.getStatus(), "Unknown status");
                String body = text(c.getCounterType(), "Bay type unavailable") + "\n" + (Boolean.TRUE.equals(c.getIsActive()) ? "Active" : "Inactive")
                        + (uid.equals(c.getAssignedStaffId()) ? " • Assigned to you" : "") + "\n" + (c.getCurrentTokenId()==null?"No reserved token":"Reserved token: "+c.getCurrentTokenId()) + "\nUpdated: " + date(c.getUpdatedAt());
                ItemDashboardCardBinding row = card(status,title,body,null,null); searchable(row,status,title,body);
            }
        }, this::dataFailure);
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
        heading("My account", "Your profile and preferences");
        NovaWorkspaceUi.profile(ui.dashContent,name,"Staff workspace • "+orgName);
        NovaWorkspaceUi.section(ui.dashContent,"Account & preferences");
        NovaWorkspaceUi.setting(ui.dashContent,"Personal information","Edit your name and contact number",R.drawable.ic_dash_person,editProfile);
        NovaWorkspaceUi.setting(ui.dashContent,"Service center","Authorized center: "+org,R.drawable.ic_nova_wrench,changeOrganization);
        NovaWorkspaceUi.setting(ui.dashContent,"Appearance","Light, dark or system default",R.drawable.ic_nova_moon,()->NovaWorkspaceUi.appearance(owner.requireContext()));
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","Account messages and alerts",R.drawable.ic_dash_bell,()->open(Page.NOTIFICATIONS));
        NovaWorkspaceUi.setting(ui.dashContent,"Account access","Revalidate your session",R.drawable.ic_nova_shield,recheck);
        NovaWorkspaceUi.section(ui.dashContent,"Workspace & session");
        NovaWorkspaceUi.setting(ui.dashContent,"Switch workspace","Authenticate with another authorized account",R.drawable.ic_nova_switch,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Switch workspace?").setMessage("Your current session and private cached alerts will be cleared.").setPositiveButton("Continue",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
        NovaWorkspaceUi.setting(ui.dashContent,"Sign out","End your current session",R.drawable.ic_nova_shield,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Sign out?").setPositiveButton("Sign out",(d,w)->signOut.run()).setNegativeButton("Cancel",null).show());
    }

    private void more() {
        heading("More", "Manage your workspace and account.");
        final int request = generation;
        NovaWorkspaceUi.section(ui.dashContent,"Workspace");
        NovaWorkspaceUi.setting(ui.dashContent,"Queues","Manage assigned queues",R.drawable.ic_staff_queue,()->{if(valid(request))open(Page.QUEUES);});
        NovaWorkspaceUi.setting(ui.dashContent,"Visits","View assigned appointments",R.drawable.ic_nova_bookings,()->{if(valid(request))open(Page.VISITS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Nova AI","Your workspace assistant",R.drawable.ic_nova_ai,()->{if(valid(request))open(Page.AI);});
        NovaWorkspaceUi.section(ui.dashContent,"Account");
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","View your inbox",R.drawable.ic_dash_bell,()->{if(valid(request))open(Page.NOTIFICATIONS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Staff account","Profile and workspace settings",R.drawable.ic_dash_person,()->{if(valid(request))open(Page.ACCOUNT);});
    }
    private void ai() {
        heading("Nova AI", "Your intelligent automotive service assistant.");
        View chat=owner.getLayoutInflater().inflate(R.layout.layout_nova_chat_preview,ui.dashContent,false);
        ui.dashContent.addView(chat);
    }
}
