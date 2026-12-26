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
    private final AppointmentRepository appointments = new AppointmentRepository();
    private final CounterRepository counters = new CounterRepository();
    private final NotificationRepository notifications = new NotificationRepository();
    private final Map<View, String> searchRows = new LinkedHashMap<>();
    private final Map<View, String> rowStatuses = new LinkedHashMap<>();
    private final Map<View, Timestamp> visitStarts = new LinkedHashMap<>();
    private final List<LinearLayout> bayRows = new ArrayList<>();
    private String statusFilter = "All", visitDateFilter = "All dates";
    private android.widget.TextView noFilterResults;
    private List<String> assigned = Collections.emptyList();
    private String orgName, zoneId, selectedService, serviceName, queueId, queueDay;
    private Page page = Page.HOME;
    private Page lastPrimary=Page.HOME;
    private boolean syncingNav, imeVisible;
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
    private void updateNavVisibility(Page target) {
        boolean primary = target == Page.HOME || target == Page.QUEUES || target == Page.VISITS || target == Page.BAYS || target == Page.MORE;
        int vis = (primary && !imeVisible) ? View.VISIBLE : View.GONE;
        ui.dashNav.setVisibility(vis);
        ui.dashNavDivider.setVisibility(vis);
    }
    private void heading(String title, String subtitle) { ui.dashTitle.setText(title); ui.dashSubtitle.setText(subtitle); }
    private void clear() { searchRows.clear(); rowStatuses.clear(); visitStarts.clear(); bayRows.clear(); noFilterResults=null; ui.dashContent.removeAllViews(); }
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
    private void registerRow(View view,String status,Timestamp start,String... fields) {
        StringBuilder combined=new StringBuilder();
        for(String field:fields)if(field!=null)combined.append(field).append(' ');
        searchRows.put(view,combined.toString());rowStatuses.put(view,status);
        if(start!=null)visitStarts.put(view,start);
        filter();
    }
    private void statusControls(String... options) {
        android.widget.HorizontalScrollView scroll=new android.widget.HorizontalScrollView(owner.requireContext());scroll.setHorizontalScrollBarEnabled(false);
        com.google.android.material.chip.ChipGroup group=new com.google.android.material.chip.ChipGroup(owner.requireContext());group.setSingleLine(true);group.setSingleSelection(true);group.setSelectionRequired(true);
        scroll.addView(group,new android.widget.FrameLayout.LayoutParams(-2,-2));ui.dashContent.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        for(String option:options){com.google.android.material.chip.Chip chip=(com.google.android.material.chip.Chip)owner.getLayoutInflater().inflate(R.layout.item_nova_filter,group,false);chip.setId(View.generateViewId());chip.setText(option);chip.setCheckable(true);chip.setEnsureMinTouchTargetSize(true);group.addView(chip);if(option.equals(statusFilter))group.check(chip.getId());chip.setOnClickListener(v->{statusFilter=option;group.check(chip.getId());filter();});}
    }
    private void visitDateControls(){
        com.google.android.material.chip.ChipGroup group=new com.google.android.material.chip.ChipGroup(owner.requireContext());group.setSingleSelection(true);group.setSelectionRequired(true);ui.dashContent.addView(group,new LinearLayout.LayoutParams(-1,-2));
        for(String option:new String[]{"All dates","Today","Upcoming"}){com.google.android.material.chip.Chip chip=(com.google.android.material.chip.Chip)owner.getLayoutInflater().inflate(R.layout.item_nova_filter,group,false);chip.setId(View.generateViewId());chip.setText(option);chip.setCheckable(true);chip.setEnsureMinTouchTargetSize(true);group.addView(chip);if(option.equals(visitDateFilter))group.check(chip.getId());chip.setOnClickListener(v->{visitDateFilter=option;group.check(chip.getId());filter();});}
    }
    private void finishFilters(){noFilterResults=new android.widget.TextView(owner.requireContext());noFilterResults.setText(com.ubaid.queuepilot.R.string.qa_message_no_records_match_your_filters);noFilterResults.setTextColor(androidx.core.content.ContextCompat.getColor(owner.requireContext(),R.color.nova_on_surface_variant));noFilterResults.setPadding(dp(12),dp(12),dp(12),dp(12));ui.dashContent.addView(noFilterResults);filter();}
    private void filter() {
        if (!valid(generation)) return;
        String query = ui.dashSearch.getText() == null ? "" : ui.dashSearch.getText().toString();
        int visible=0;long now=System.currentTimeMillis();
        for (Map.Entry<View,String> e : searchRows.entrySet()) {
            View view=e.getKey();String status=rowStatuses.get(view);Timestamp start=visitStarts.get(view);
            boolean dateMatches=page!=Page.VISITS||"All dates".equals(visitDateFilter)||(start!=null&&("Today".equals(visitDateFilter)?StaffDashboardPolicy.serviceDay(now,zoneId).equals(StaffDashboardPolicy.serviceDay(start.toDate().getTime(),zoneId)):start.toDate().getTime()>=now));
            boolean show=CustomerDashboardPolicy.matches(query,e.getValue())&&(status==null||"All".equals(statusFilter)||statusFilter.replace(' ','_').equalsIgnoreCase(status))&&dateMatches;
            view.setVisibility(show?View.VISIBLE:View.GONE);if(show)visible++;
        }
        for(LinearLayout row:bayRows){boolean any=false;for(int i=0;i<row.getChildCount();i++)if(row.getChildAt(i).getVisibility()==View.VISIBLE)any=true;row.setVisibility(any?View.VISIBLE:View.GONE);}
        if(noFilterResults!=null)noFilterResults.setVisibility(visible==0&&!searchRows.isEmpty()?View.VISIBLE:View.GONE);
    }
    private int dp(int n){return Math.round(n*owner.getResources().getDisplayMetrics().density);}
    private void compact(ItemDashboardCardBinding row){row.cardPanel.setPadding(dp(12),dp(12),dp(12),dp(12));row.cardIcon.getLayoutParams().width=dp(36);row.cardIcon.getLayoutParams().height=dp(36);row.cardIcon.requestLayout();LinearLayout.LayoutParams body=(LinearLayout.LayoutParams)row.cardBody.getLayoutParams();body.topMargin=dp(6);row.cardBody.setLayoutParams(body);}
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
        boolean primary = next == Page.HOME || next == Page.QUEUES || next == Page.VISITS || next == Page.BAYS || next == Page.MORE;
        if(primary) { lastPrimary=next; int id=ui.dashNav.getSelectedItemId(); switch(next){case HOME: id=R.id.staff_home;break;case QUEUES: id=R.id.staff_queues;break;case VISITS: id=R.id.staff_visits;break;case BAYS: id=R.id.staff_bays;break;case MORE: id=R.id.staff_more;break;default:break;} syncingNav=true; try { if(ui.dashNav.getSelectedItemId()!=id)ui.dashNav.setSelectedItemId(id); } finally { syncingNav=false; } }
        updateNavVisibility(next);
        ui.dashBack.setVisibility(next==Page.HOME?View.GONE:View.VISIBLE);
        ui.dashTheme.setVisibility(View.GONE);
        ui.dashAi.setVisibility(com.ubaid.queuepilot.constants.NovaFeatures.AI_READY && next != Page.AI ? View.VISIBLE : View.GONE);
        if(page!=next){statusFilter="All";visitDateFilter="All dates";}
        page = next; generation++; clear();
        suppressSearch = true; ui.dashSearch.setText(""); suppressSearch = false;
        ui.dashSearch.clearFocus(); ui.dashScroll.scrollTo(0,0);
        ui.dashSearchLayout.setVisibility(next == Page.ACCOUNT || next == Page.HOME || next == Page.NOTIFICATIONS || next == Page.MORE || next == Page.AI ? View.GONE : View.VISIBLE);
        ui.dashRefresh.setVisibility(next==Page.AI || next==Page.MORE ? View.GONE : View.VISIBLE);
        heading("Staff workspace", "Checking your service center access…");
        card("SECURE WORKSPACE", "Verifying access…", "Loading your latest workspace data.", null, null);
        if (!StaffDashboardPolicy.validId(org)) { unavailable("Invalid service center ID."); return; }
        Task<RepositoryResult<UserModel>> profileTask=users.getMyProfile();
        Task<RepositoryResult<MembershipModel>> membershipTask=memberships.getMyMembership(org);
        Task<RepositoryResult<OrganizationModel>> organizationTask=organizations.getOrganization(org);
        request(profileTask, profile -> {
            if (!uid.equals(profile.getUid()) || !"STAFF".equals(profile.getRole()) || !"ACTIVE".equals(profile.getAccountStatus())) {
                unavailable("Your staff account is not active."); return;
            }
            request(membershipTask, member -> {
                if (!AccountAccessPolicy.membershipAllowed(uid, org, "STAFF", member.getUserId(), member.getOrganizationId(), member.getRole(), member.getIsActive())) {
                    unavailable("No matching active staff membership."); return;
                }
                assigned = StaffDashboardPolicy.visibleAssignments(member.getAssignedServiceIds());
                if (!StaffDashboardPolicy.assigned(assigned, selectedService)) { selectedService = assigned.isEmpty()?null:assigned.get(0); serviceName = null; queueId = null; queueDay = null; }
                request(organizationTask, organization -> {
                    if (!org.equals(organization.getOrganizationId()) || !Boolean.TRUE.equals(organization.getIsActive()) || !"AUTOMOTIVE".equals(organization.getIndustry())) {
                        unavailable("This service center is not active."); return;
                    }
                    orgName = text(organization.getName(), org); zoneId = organization.getTimeZone();
                    clear();
                    if (next == Page.HOME) { home(); refreshInboxBadge(); }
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
    private boolean scopedQueue(QueueModel q,String sid,String day){return org.equals(q.getOrganizationId())&&sid.equals(q.getServiceId())&&day.equals(q.getServiceDate())&&StaffDashboardPolicy.validId(q.getQueueId());}
    private boolean scopedBay(CounterModel b,String sid){return org.equals(b.getOrganizationId())&&sid.equals(b.getServiceId());}
    private String bayStatus(CounterModel b){if(!Boolean.TRUE.equals(b.getIsActive()))return "Unavailable";if(b.getCurrentTokenId()!=null||"BUSY".equals(b.getStatus()))return "Occupied";return "AVAILABLE".equals(b.getStatus())?"Available":"Unavailable";}
    private void todayQueues(Consumer<List<QueueModel>> action){
        if(selectedService==null){open(Page.HOME);return;}String sid=selectedService,day=QueueCustomerPolicy.today(System.currentTimeMillis());
        request(queues.listServiceQueues(org,sid,day),list->{List<QueueModel> eligible=new ArrayList<>();for(QueueModel q:list)if(scopedQueue(q,sid,day)&&QueueOperatorPolicy.processing(q.getStatus()))eligible.add(q);action.accept(eligible);},this::dataFailure);
    }
    private void chooseTodayQueue(Consumer<QueueModel> action){todayQueues(list->{
        if(list.isEmpty()){final int current=generation;new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("No active queue today").setMessage("Open or select a queue before processing a token.").setPositiveButton("View queues",(d,w)->{if(valid(current)){chosenQueueDay=null;open(Page.QUEUES);}}).setNegativeButton("Close",null).show();return;}
        if(list.size()==1){action.accept(list.get(0));return;}
        final int req=generation;String[] labels=new String[list.size()];for(int i=0;i<labels.length;i++)labels[i]=list.get(i).getQueueId()+" • "+text(list.get(i).getStatus(),"Unknown");
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Select today's queue").setItems(labels,(d,w)->{if(valid(req))action.accept(list.get(w));}).setNegativeButton("Cancel",null).show();
    });}
    private void homeCallNext(){chooseTodayQueue(q->queueDialogs.next(org,selectedService,q.getQueueId(),()->open(Page.HOME)));}
    private void scanHome(){final int req=generation;new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle("Scan QueueNova pass").setItems(new String[]{"Queue token","Appointment"},(d,w)->{
        if(!valid(req))return;
        if(w==0)chooseTodayQueue(q->scanner.open("T",org,selectedService,q.getQueueId(),()->valid(req),t->queueDialogs.token(org,selectedService,q.getQueueId(),t,()->open(Page.HOME)),a->{}));
        else scanner.open("A",org,selectedService,null,()->valid(req),t->{},a->visitDialogs.visit(a,()->open(Page.HOME)));
    }).setNegativeButton("Cancel",null).show();}
    private void home() {
        heading("Service floor", "Good to see you, " + name + ". • " + orgName);
        if (assigned.isEmpty()) {card("ASSIGNMENTS", "No assigned services", "Contact your administrator to obtain a service assignment.", null, null);return;}
        final String sid=selectedService;final int req=generation;
        ItemDashboardCardBinding hero=card("OPERATIONS OVERVIEW","Checking service…","Loading your assigned service.",null,null);
        request(services.getService(sid),service->{
            if(!sid.equals(service.getServiceId())||!StaffDashboardPolicy.scopedService(org,assigned,service.getOrganizationId(),service.getServiceId())){unavailable("This service is outside the assigned workspace.");return;}
            serviceName=text(service.getName(),sid);
            set(hero,"OPERATIONS OVERVIEW",serviceName,"Today's service floor", "Call next",this::homeCallNext);compact(hero);
            NovaWorkspaceUi.secondary(hero,"Scan pass",()->{if(valid(req))scanHome();});
            hero.cardAction.setEnabled(false);
            final String day=QueueCustomerPolicy.today(System.currentTimeMillis());
            LinearLayout metrics=NovaWorkspaceUi.metrics(ui.dashContent,new String[]{"Waiting today","Completed today"},new String[]{"…","…"},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_check});
            request(queues.listServiceQueues(org,sid,day),list->{long waiting=0,completed=0;boolean known=true,completeKnown=true,canCall=false;for(QueueModel q:list){if(!scopedQueue(q,sid,day))continue;Long w=q.getWaitingCount(),c=q.getCompletedCount();if(w==null||w<0)known=false;else waiting+=w;if(c==null||c<0)completeKnown=false;else completed+=c;if(QueueOperatorPolicy.processing(q.getStatus()))canCall=true;}String suffix=list.size()>=50?"+":"";NovaWorkspaceUi.metricValue(metrics,0,known?waiting+suffix:"—");NovaWorkspaceUi.metricValue(metrics,1,completeKnown?completed+suffix:"—");hero.cardAction.setEnabled(canCall);},e->{NovaWorkspaceUi.metricValue(metrics,0,"—");NovaWorkspaceUi.metricValue(metrics,1,"—");});
            NovaWorkspaceUi.section(ui.dashContent,"Quick actions");
            NovaWorkspaceUi.shortcuts(ui.dashContent,new String[]{"Walk-in","Visits","Bays","Queues"},new int[]{R.drawable.ic_nova_ticket,R.drawable.ic_nova_bookings_v2,R.drawable.ic_nova_wrench,R.drawable.ic_staff_queue},new Runnable[]{()->{if(valid(req))chooseTodayQueue(q->{if(!"OPEN".equals(q.getStatus())){new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setMessage("This queue is paused. New walk-ins are unavailable.").setPositiveButton("OK",null).show();return;}walkIns.issue(org,sid,q.getQueueId(),()->valid(req),()->open(Page.HOME));});},()->open(Page.VISITS),()->open(Page.BAYS),()->{chosenQueueDay=null;open(Page.QUEUES);}});
            NovaWorkspaceUi.section(ui.dashContent,"Service bays");
            ItemDashboardCardBinding capacity=card("BAYS","Checking capacity…","Loading bay records.",null,null);
            request(counters.listServiceCounters(org,sid),list->{int free=0,busy=0;for(CounterModel b:list)if(scopedBay(b,sid)){String status=bayStatus(b);if("Available".equals(status))free++;else if("Occupied".equals(status))busy++;}String suffix=list.size()>=50?"+":"";set(capacity,"BAYS",free+suffix+" available",busy+suffix+" occupied","View bays",()->open(Page.BAYS));compact(capacity);},e->{set(capacity,"BAYS","Capacity unavailable",error(e),"Retry",()->open(Page.HOME));compact(capacity);});
            NovaWorkspaceUi.section(ui.dashContent,"Upcoming appointment");
            ItemDashboardCardBinding visit=card("VISITS","Checking appointments…","Loading scheduled visits.",null,null);
            request(appointments.listServiceAppointmentsForStaff(org,sid),list->{AppointmentModel next=null;long now=System.currentTimeMillis();for(AppointmentModel a:list)if(org.equals(a.getOrganizationId())&&sid.equals(a.getServiceId())&&"CONFIRMED".equals(a.getStatus())&&a.getStartTime()!=null&&a.getStartTime().toDate().getTime()>=now&&(next==null||a.getStartTime().compareTo(next.getStartTime())<0))next=a;if(next==null)set(visit,"VISITS","No upcoming visits","Check appointments for more details.","View visits",()->open(Page.VISITS));else set(visit,"CONFIRMED",text(next.getVehicleLabel(),"Vehicle not specified"),date(next.getStartTime()),"View visits",()->open(Page.VISITS));compact(visit);},e->{set(visit,"VISITS","Appointments unavailable",error(e),"Retry",()->open(Page.HOME));compact(visit);});
            NovaWorkspaceUi.section(ui.dashContent,"Assigned services • "+assigned.size());
            for(String id:assigned){ItemDashboardCardBinding row=card("SERVICE","Loading service…","",null,null);request(services.getService(id),item->{if(!id.equals(item.getServiceId())||!StaffDashboardPolicy.scopedService(org,assigned,item.getOrganizationId(),item.getServiceId())){set(row,"UNAVAILABLE","Service unavailable","Service does not match this workspace.",null,null);return;}String title=text(item.getName(),id);set(row,"ASSIGNED SERVICE",title,(Boolean.TRUE.equals(item.getIsActive())?"Active":"Inactive")+(id.equals(sid)?" • Selected":""),"Open service",()->{selectedService=id;serviceName=title;queueId=null;queueDay=null;chosenQueueDay=null;open(Page.QUEUES);});compact(row);},r->set(row,"UNAVAILABLE","Couldn't load assigned service",error(r),"Retry",()->open(Page.HOME)));}
        },this::dataFailure);
    }
    private void queueList() {
        final String day = chosenQueueDay == null ? QueueCustomerPolicy.today(System.currentTimeMillis()) : chosenQueueDay;
        heading("Service queues", serviceName + " • " + day);
        compact(card("DATE",day,"Select a date to manage queues.","Change date",()->queueDialogs.pickDate(d->{chosenQueueDay=d;open(Page.QUEUES);})));
        if(QueueCustomerPolicy.today(System.currentTimeMillis()).equals(day)) card("QUEUE","Open today’s queue","Create a queue if one does not exist.","Open queue",()->queueDialogs.openToday(org,selectedService,()->open(Page.QUEUES)));
        NovaWorkspaceUi.setting(ui.dashContent,"Assigned service",serviceName,R.drawable.ic_nova_wrench,()->open(Page.HOME));
        statusControls("All","Open","Paused","Closed");
        ItemDashboardCardBinding loading = card("QUEUE", "Loading queues…", "Checking today's service date.", null, null);
        request(queues.listServiceQueues(org, selectedService, day), list -> {
            ui.dashContent.removeView(loading.getRoot());
            if (list.isEmpty()) card("QUEUE", "No queue for this date", "A queue has not been opened for this service date.", null, null);
            for (QueueModel q : list) {
                if (!org.equals(q.getOrganizationId()) || !selectedService.equals(q.getServiceId()) || !day.equals(q.getServiceDate()) || !StaffDashboardPolicy.validId(q.getQueueId())) continue;
                String status = text(q.getStatus(), "Unknown status");
                String body = "Waiting: " + StaffDashboardPolicy.count(q.getWaitingCount()) + "\nCompleted: " + StaffDashboardPolicy.count(q.getCompletedCount())
                        + "\nNow serving: #" + StaffDashboardPolicy.count(q.getCurrentServingNumber());
                ItemDashboardCardBinding row = card("QUEUE • " + status, serviceName, body, "View tokens", () -> { queueId = q.getQueueId(); queueDay = day; open(Page.TOKENS); });
                compact(row);registerRow(row.getRoot(),status,null,status,body,q.getQueueId());
            }
            finishFilters();
        }, this::dataFailure);
    }
    private void tokenList() {
        if (!StaffDashboardPolicy.validId(queueId)) { open(Page.QUEUES); return; }
        heading("Queue tokens", serviceName + " • " + text(queueDay, "Service date"));
        NovaWorkspaceUi.setting(ui.dashContent,"Back to queues",text(queueDay,"Service date"),R.drawable.ic_staff_queue,()->open(Page.QUEUES));
        ItemDashboardCardBinding loading = card("TOKENS", "Loading tokens…", "Reading assigned queue records.", null, null);
        // Confirm queue linkage rather than trusting the selected ID alone.
        request(queues.getQueue(queueId), q -> {
            if (!queueId.equals(q.getQueueId()) || !org.equals(q.getOrganizationId()) || !selectedService.equals(q.getServiceId()) || !Objects.equals(queueDay,q.getServiceDate())) {
                unavailable("Queue does not belong to this selected service."); return;
            }
            queueActions(q,selectedService);
            statusControls("All","Waiting","Called","Serving");
            request(queueOps.activeTokens(org, selectedService, queueId), list -> {
                ui.dashContent.removeView(loading.getRoot());
                if (list.isEmpty()) card("TOKENS", "No tokens recorded", "Confirmed tokens will appear here.", null, null);
                for (TokenModel t : list) {
                    if (!org.equals(t.getOrganizationId()) || !selectedService.equals(t.getServiceId()) || !queueId.equals(t.getQueueId())) continue;
                    String number = text(t.getTokenNumber(), "Token"), status = text(t.getStatus(), "Unknown status");
                    String body=text(t.getVehicleLabel(),"Vehicle not specified")+" • "+("WALK_IN".equals(t.getSource())?"Walk-in":"Online")+"\nCreated: "+date(t.getCreatedAt())+(t.getCounterId()==null?"":"\nBay assigned");
                    ItemDashboardCardBinding row=card(status,number,body,QueueOperatorPolicy.processing(q.getStatus())?"Manage token":null,()->queueDialogs.token(org,selectedService,queueId,t,()->open(Page.TOKENS)));compact(row);
                    if("WALK_IN".equals(t.getSource())&&com.ubaid.queuepilot.utils.PassPolicy.tokenActive(t.getStatus())&&StaffDashboardPolicy.validId(t.getTokenId())){final int req=generation;NovaWorkspaceUi.secondary(row,"Show QR",()->{if(valid(req))passes.show("T",t.getTokenId(),number);});}
                    registerRow(row.getRoot(),status,null,status,number,body);
                }
                finishFilters();
            }, this::dataFailure);
        }, this::dataFailure);
    }
    private void queueActions(QueueModel q,String service) {
        String id=q.getQueueId();String status=q.getStatus();
        if(!QueueOperatorPolicy.processing(status))return;
        final int req=generation;
        ItemDashboardCardBinding actions=card("OPERATIONS OVERVIEW","Process queue","Call the earliest waiting customer or verify a pass.","Call next",()->queueDialogs.next(org,service,id,()->open(Page.TOKENS)));compact(actions);
        NovaWorkspaceUi.secondary(actions,"Scan pass",()->{if(valid(req))scanner.open("T",org,service,id,()->valid(req),t->queueDialogs.token(org,service,id,t,()->open(Page.TOKENS)),a->{});});
        if("OPEN".equals(status)&&QueueCustomerPolicy.today(System.currentTimeMillis()).equals(q.getServiceDate()))NovaWorkspaceUi.setting(ui.dashContent,"Register walk-in","Issue a guest token",R.drawable.ic_nova_ticket,()->{if(valid(req))walkIns.issue(org,service,id,()->valid(req),()->open(Page.TOKENS));});
        if("OPEN".equals(status))card("QUEUE", "Pause new joins", "Existing tokens can still be processed.", "Pause",()->queueDialogs.state(org,service,id,"PAUSED",()->open(Page.TOKENS)));
        if("PAUSED".equals(status)&&QueueCustomerPolicy.today(System.currentTimeMillis()).equals(q.getServiceDate()))card("QUEUE","Resume new joins","Reopen today's paused queue.","Resume",()->queueDialogs.state(org,service,id,"OPEN",()->open(Page.TOKENS)));
        card("QUEUE","Close queue","Only an empty queue with no active processing can close. Closing is permanent for this date.","Close queue",()->queueDialogs.state(org,service,id,"CLOSED",()->open(Page.TOKENS)));
    }
    private void visitList() {
        heading("Appointments", serviceName + " • Recent scheduled visits");
        card("QR PASS","Verify appointment pass","Scan or enter a confirmed appointment reference.","Scan QR",()->{int request=generation;scanner.open("A",org,selectedService,null,()->valid(request),t->{},a->visitDialogs.visit(a,()->open(Page.VISITS)));});
        NovaWorkspaceUi.setting(ui.dashContent,"Assigned service",serviceName,R.drawable.ic_nova_wrench,()->open(Page.HOME));
        statusControls("All","Confirmed","Checked in","Completed","No show");visitDateControls();
        ItemDashboardCardBinding loading = card("VISITS", "Loading appointments…", "Reading assigned service records.", null, null);
        request(appointments.listServiceAppointmentsForStaff(org, selectedService), list -> {
            ui.dashContent.removeView(loading.getRoot());
            if (list.isEmpty()) card("VISITS", "No appointments recorded", "Confirmed visits will appear here.", null, null);
            List<AppointmentModel> ordered=new ArrayList<>(list);ordered.sort(Comparator.comparing(AppointmentModel::getStartTime,Comparator.nullsLast(Comparator.naturalOrder())));
            for (AppointmentModel a : ordered) {
                if (!org.equals(a.getOrganizationId()) || !selectedService.equals(a.getServiceId())) continue;
                String title = text(a.getVehicleLabel(), "Vehicle not specified"), status = text(a.getStatus(), "Unknown status");
                String body = date(a.getStartTime()) + " – " + date(a.getEndTime()) + "\n" + text(a.getNotes(), "No notes");
                ItemDashboardCardBinding row = card(status,title,body,("CONFIRMED".equals(a.getStatus())||"CHECKED_IN".equals(a.getStatus()))?"Manage visit":null,()->visitDialogs.visit(a,()->open(Page.VISITS))); compact(row);registerRow(row.getRoot(),status,a.getStartTime(),status,title,body);
            }
            finishFilters();
        }, this::dataFailure);
    }
    private void bayList() {
        heading("Service bays",serviceName+" • Current capacity");
        NovaWorkspaceUi.setting(ui.dashContent,"Assigned service",serviceName,R.drawable.ic_nova_wrench,()->open(Page.HOME));
        statusControls("All","Available","Occupied","Unavailable");
        ItemDashboardCardBinding loading=card("BAYS","Loading service bays…","Reading assigned service records.",null,null);
        request(counters.listServiceCounters(org,selectedService),list->{
            ui.dashContent.removeView(loading.getRoot());int count=0;LinearLayout line=null;
            boolean narrow=owner.getResources().getConfiguration().screenWidthDp<360||owner.getResources().getConfiguration().fontScale>1.2f;int columns=narrow?1:2;
            for(CounterModel c:list){if(!scopedBay(c,selectedService))continue;
                if(count%columns==0){line=new LinearLayout(owner.requireContext());line.setOrientation(LinearLayout.HORIZONTAL);line.setWeightSum(columns);ui.dashContent.addView(line,new LinearLayout.LayoutParams(-1,-2));bayRows.add(line);}
                String title=text(c.getCounterName(),"Service bay"),status=bayStatus(c),type="Service bay";
                View tile=owner.getLayoutInflater().inflate(R.layout.item_staff_bay_tile,line,false);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1f);lp.setMargins(dp(3),0,dp(3),dp(8));line.addView(tile,lp);count++;
                android.widget.TextView nameView=tile.findViewById(R.id.staffBayName),state=tile.findViewById(R.id.staffBayState),detail=tile.findViewById(R.id.staffBayDetail);
                nameView.setText(title);state.setText(status);detail.setText(uid.equals(c.getAssignedStaffId())?owner.getString(R.string.staff_bay_assigned,type):type);
                int tone="Available".equals(status)?R.color.nova_good:"Occupied".equals(status)?R.color.nova_secondary:R.color.nova_warn;
                int ink=androidx.core.content.ContextCompat.getColor(owner.requireContext(),tone);state.setTextColor(ink);((com.google.android.material.card.MaterialCardView)tile).setStrokeColor(ink);
                final int req=generation;tile.setOnClickListener(v->{if(valid(req))new com.google.android.material.dialog.MaterialAlertDialogBuilder(owner.requireContext()).setTitle(title).setMessage(status+"\n"+type+"\n"+(Boolean.TRUE.equals(c.getIsActive())?"Active":"Inactive")+(uid.equals(c.getAssignedStaffId())?" • Assigned to you":"")+"\n"+(c.getCurrentTokenId()==null?"No reserved token":"Reserved token: "+c.getCurrentTokenId())+"\nUpdated: "+date(c.getUpdatedAt())).setPositiveButton("Close",null).show();});
                registerRow(tile,status,null,title,status,type,c.getCurrentTokenId());
            }
            if(count==0)card("BAYS","No service bays configured","Ask your administrator to configure service bays.",null,null);finishFilters();
        },this::dataFailure);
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
        NovaWorkspaceUi.profile(ui.dashContent,name,"Staff workspace • "+orgName);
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
        NovaWorkspaceUi.setting(ui.dashContent,"Queues","Manage assigned queues",R.drawable.ic_staff_queue,()->{if(valid(request))open(Page.QUEUES);});
        NovaWorkspaceUi.setting(ui.dashContent,"Visits","View assigned appointments",R.drawable.ic_nova_bookings_v2,()->{if(valid(request))open(Page.VISITS);});
        NovaWorkspaceUi.section(ui.dashContent,"Account");
        NovaWorkspaceUi.setting(ui.dashContent,"Notifications","View your inbox",R.drawable.ic_dash_bell,()->{if(valid(request))open(Page.NOTIFICATIONS);});
        NovaWorkspaceUi.setting(ui.dashContent,"Staff account","Profile and workspace settings",R.drawable.ic_dash_person,()->{if(valid(request))open(Page.ACCOUNT);});
    }
    private void ai() {
        heading("Nova AI", "Your service assistant");
        final int req = generation;
        com.ubaid.queuepilot.ai.NovaChat.show(owner, ui.dashContent, uid, "STAFF", org, selectedService, () -> valid(req), destination -> {
            if (!valid(req)) return;
            switch (destination) {
                case "BAYS": open(Page.BAYS); break;
                case "QUEUES":
                case "OPERATIONS": open(Page.QUEUES); break;
                case "VISITS": open(Page.VISITS); break;
                case "NOTIFICATIONS": open(Page.NOTIFICATIONS); break;
                case "ACCOUNT": open(Page.ACCOUNT); break;
                default: open(Page.HOME);
            }
        });
    }
}
