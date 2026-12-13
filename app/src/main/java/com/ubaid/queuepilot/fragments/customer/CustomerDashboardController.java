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
    private enum Page { HOME, SERVICES, BOOKINGS, AI, VEHICLES, NOTIFICATIONS, PROFILE, HISTORY }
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
        ui.dashNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.dash_home) open(Page.HOME);
            else if (id == R.id.dash_services) open(Page.SERVICES);
            else if (id == R.id.dash_bookings) open(Page.BOOKINGS);
            else if (id == R.id.dash_ai) open(Page.AI);
            else return false;
            return true;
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
        open(Page.HOME);
        if(NovaAlerts.enabled(owner.requireContext(),uid))NovaAlerts.enable(owner.requireContext(),uid);
        alertHandler.post(alertPoll);
    }
    public void close() {
        if(passes!=null)passes.close();
        closed = true; generation++; alertHandler.removeCallbacks(alertPoll);
        queueDialogs.close(); appointmentDialogs.close(); garageEditor.close(); if(garageActions!=null)garageActions.dismiss(); vehicleRows.clear();
        organizationRows.clear(); serviceRows.clear();
        host.removeAllViews();
    }
    private boolean valid(int request) {
        return !closed && request == generation && uid != null && owner.isAdded()
                && owner.getView() != null && Objects.equals(uid, FirebaseManager.getInstance().getCurrentUserId());
    }
    private void go(int id, Page target) {
        if (ui.dashNav.getSelectedItemId() == id) open(target); else ui.dashNav.setSelectedItemId(id);
    }
    public boolean handleBack() {
        if (page == Page.HOME) return false;
        if (page == Page.HISTORY) { open(Page.VEHICLES); return true; }
        if (page == Page.SERVICES && orgId != null) { orgId = null; orgName = null; open(Page.SERVICES); return true; }
        go(R.id.dash_home, Page.HOME); return true;
    }
    private void open(Page next) {
        if(passes!=null)passes.close();
        if (closed) return;
        if (!valid(generation)) { recheck.run(); return; }
        queueDialogs.close(); appointmentDialogs.close(); garageEditor.close(); if(garageActions!=null)garageActions.dismiss();
        page = next; generation++; catalogLoaded = false; garageLoaded = false; vehicleRows.clear();
        ui.dashContent.removeAllViews();
        ui.dashSearchLayout.setVisibility((next == Page.SERVICES || next == Page.VEHICLES) ? View.VISIBLE : View.GONE);
        ui.dashSearchLayout.setHint(next == Page.VEHICLES ? "Search vehicles" : owner.getString(R.string.dash_search));
        suppressSearch = true; ui.dashSearch.setText(""); suppressSearch = false;
        ui.dashSearch.clearFocus();
        ui.dashScroll.scrollTo(0, 0);
        ui.dashRefresh.setVisibility(next == Page.AI ? View.GONE : View.VISIBLE);
        switch (next) {
            case HOME: home(); break;
            case SERVICES: catalog(); break;
            case BOOKINGS: bookings(); break;
            case AI: ai(); break;
            case VEHICLES: vehicleList(); break;
            case NOTIFICATIONS: notificationList(); break;
            case PROFILE: profile(); break;
            case HISTORY: history(); break;
        }
    }
    private void heading(String title, String subtitle) { ui.dashTitle.setText(title); ui.dashSubtitle.setText(subtitle); }
    private ItemDashboardCardBinding card(LinearLayout parent, String eyebrow, String title, String body, String action, Runnable click) {
        ItemDashboardCardBinding row = ItemDashboardCardBinding.inflate(owner.getLayoutInflater(), parent, false);
        set(row, eyebrow, title, body, action, click); parent.addView(row.getRoot()); return row;
    }
    private void set(ItemDashboardCardBinding row, String eyebrow, String title, String body, String action, Runnable click) {
        row.cardEyebrow.setText(eyebrow); row.cardTitle.setText(title); row.cardBody.setText(body);
        row.cardAction.setVisibility(action != null && click != null ? View.VISIBLE : View.GONE);
        row.cardAction.setText(action == null ? "" : action);
        final int request = generation;
        row.cardAction.setOnClickListener(v -> { if (click != null && valid(request)) click.run(); });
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
    private void home() {
        heading("Hello, " + name, "Your vehicle services, all in one place.");
        card("SERVICE CENTER", orgName == null ? "Find your service center" : orgName, "Explore the automotive services available to you.", "Explore services", () -> go(R.id.dash_services, Page.SERVICES));
        ItemDashboardCardBinding token = card("QUEUE", "Checking your tokens…", "Loading latest server records.", null, null);
        read(tokens.listMyTokens(), token, list -> {
            TokenModel active = null;
            for (TokenModel item : list) if (CustomerDashboardPolicy.activeToken(item.getStatus())) { active = item; break; }
            if (active == null) set(token, "QUEUE", "No active token in recent records", "Choose a service to join an open queue.", "View bookings", () -> go(R.id.dash_bookings, Page.BOOKINGS));
            else {
                TokenModel selected = active;
                String title = text(selected.getTokenNumber(), "Active token");
                String body = text(selected.getStatus(), "Status unavailable") + " • " + text(selected.getVehicleLabel(), "Vehicle not specified") + "\nOpen bookings to track the token live.";
                set(token, "ACTIVE TOKEN", title, body, "View bookings", () -> go(R.id.dash_bookings, Page.BOOKINGS));
                if (selected.getQueueId() != null) {
                    int request = generation;
                    queues.getQueue(selected.getQueueId()).addOnCompleteListener(done -> {
                        if (!valid(request) || !done.isSuccessful() || done.getResult() == null || !done.getResult().isSuccess()) return;
                        QueueModel q = done.getResult().getData();
                        if (q == null) return;
                        String waiting = q.getWaitingCount() == null ? "Unavailable" : String.valueOf(q.getWaitingCount());
                        set(token, "ACTIVE TOKEN", title, body + "\nTotal queue waiting: " + waiting, "View bookings", () -> go(R.id.dash_bookings, Page.BOOKINGS));
                    });
                }
            }
        });
        ItemDashboardCardBinding appointment = card("APPOINTMENT", "Checking upcoming visits…", "Loading latest server records.", null, null);
        read(appointments.listMyAppointments(), appointment, list -> {
            AppointmentModel next = null;
            long now = System.currentTimeMillis();
            for (AppointmentModel a : list) if (a.getStartTime() != null && CustomerDashboardPolicy.upcoming(a.getStatus(), a.getStartTime().toDate().getTime(), now)
                    && (next == null || a.getStartTime().compareTo(next.getStartTime()) < 0)) next = a;
            if (next == null) set(appointment, "APPOINTMENT", "No upcoming visit in recent records", "View your appointment history.", "My bookings", () -> go(R.id.dash_bookings, Page.BOOKINGS));
            else set(appointment, "UPCOMING VISIT", date(next.getStartTime()), text(next.getVehicleLabel(), "Vehicle not specified") + " • Confirmed", "My bookings", () -> go(R.id.dash_bookings, Page.BOOKINGS));
        });
        ItemDashboardCardBinding vehicle = card("GARAGE", "Checking your vehicles…", "Loading your registered vehicles.", "My vehicles", () -> open(Page.VEHICLES));
        read(vehicles.listMyVehicles(), vehicle, list -> set(vehicle, "GARAGE", list.size() == 50 ? "50+ vehicle records" : list.size() + " vehicle records", "View your saved vehicles and service history.", "My vehicles", () -> open(Page.VEHICLES)));
        ItemDashboardCardBinding notification = card("INBOX", "Checking notifications…", "Loading your latest messages.", "Open inbox", () -> open(Page.NOTIFICATIONS));
        read(notifications.listMyNotifications(), notification, list -> {
            int unread = 0; for (NotificationModel n : list) if (!Boolean.TRUE.equals(n.getIsRead())) unread++;
            set(notification, "INBOX", unread + " unread in recent messages", list.isEmpty() ? "No messages yet." : text(list.get(0).getTitle(), "New message"), "Open inbox", () -> open(Page.NOTIFICATIONS));
        });
        card("NOVA AI", "Your intelligent service assistant", "Personalized assistance will be enabled when the custom-trained model is integrated.", "Nova AI", () -> go(R.id.dash_ai, Page.AI));
    }
    private void catalog() {
        heading(orgId == null ? "Service centers" : "Available services", orgId == null ? "Choose an automotive service center." : orgName + " • Server catalog");
        ItemDashboardCardBinding loading = card("CATALOG", "Loading…", "Checking published records.", null, null);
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
        if (orgId == null) {
            for (OrganizationModel o : organizationRows) {
                if (o.getOrganizationId() == null || !CustomerDashboardPolicy.matches(query, o.getName(), o.getAddress(), o.getCategory())) continue;
                count++;
                card("SERVICE CENTER", text(o.getName(), "Automotive service center"), text(o.getAddress(), "Address not published") + "\n" + text(o.getDescription(), "Browse available services."), "View services", () -> {
                    orgId = o.getOrganizationId(); orgName = text(o.getName(), orgId); open(Page.SERVICES);
                });
            }
        } else {
            card("SELECTED CENTER", orgName, "Browse the latest published service details.", "Change center", () -> { orgId = null; orgName = null; open(Page.SERVICES); });
            for (ServiceModel s : serviceRows) {
                if (!CustomerDashboardPolicy.matches(query, s.getName(), s.getCategory(), s.getDescription())) continue;
                count++;
                String duration = s.getEstimatedDurationMinutes() == null ? "Duration unavailable" : s.getEstimatedDurationMinutes() + " min estimated";
                String options = (Boolean.TRUE.equals(s.getSupportsAppointments()) ? "Appointments offered" : "No appointments offered") + " • " + (Boolean.TRUE.equals(s.getSupportsWalkIns()) ? "Walk-ins offered" : "No walk-ins offered");
                card(text(s.getCategory(), "SERVICE"), text(s.getName(), "Service"), CustomerDashboardPolicy.price(s.getPriceMinorUnits(), s.getCurrencyCode()) + " • " + duration + "\n" + text(s.getDescription(), "No description published.") + "\n" + options, Boolean.TRUE.equals(s.getSupportsWalkIns()) ? "Join queue" : null, () -> { int request=generation; queueDialogs.join(s,()->{if(valid(request))go(R.id.dash_bookings,Page.BOOKINGS);}); });
                if(Boolean.TRUE.equals(s.getSupportsAppointments())) card("APPOINTMENTS",text(s.getName(),"Service"),"Select an available visit time for your vehicle.","Book appointment",()->{int request=generation;appointmentDialogs.book(s,()->{if(valid(request))go(R.id.dash_bookings,Page.BOOKINGS);});});
            }
        }
        if (count == 0) card("CATALOG", query.trim().isEmpty() ? "Nothing published yet" : "No matching results", query.trim().isEmpty() ? "Your administrator will publish the catalog. Refresh when ready." : "Try a different search.", null, null);
        if ((orgId == null ? organizationRows.size() : serviceRows.size()) == 50) card("RESULT LIMIT", "Showing up to 50 records", "Search filters the loaded records only.", null, null);
    }
    private void bookings() {
        if(passes==null)passes=new com.ubaid.queuepilot.fragments.shared.NovaPassDialogs(owner);
        heading("My bookings", "Your latest tokens and appointments. Open a token for live tracking.");
        LinearLayout tokenSection = section(); LinearLayout appointmentSection = section();
        ItemDashboardCardBinding t = card(tokenSection, "TOKENS", "Loading tokens…", "Checking your records.", null, null);
        read(tokens.listMyTokens(), t, list -> {
            tokenSection.removeAllViews();
            if (list.isEmpty()) card(tokenSection, "TOKENS", "No tokens yet", "Your confirmed tokens will appear here.", null, null);
            for (TokenModel item : list) card(tokenSection, "TOKEN • " + text(item.getStatus(), "UNKNOWN"), text(item.getTokenNumber(), "Token"), text(item.getVehicleLabel(), "Vehicle not specified") + "\n" + date(item.getCreatedAt()), item.getTokenId()!=null && item.getQueueId()!=null ? "Track token" : null, ()->{int request=generation;queueDialogs.track(item,()->{if(valid(request))open(Page.BOOKINGS);});});
            for(TokenModel item:list)if(uid.equals(item.getUserId())&&com.ubaid.queuepilot.utils.PassPolicy.tokenActive(item.getStatus())&&item.getTokenId()!=null&&item.getTokenId().matches("[A-Za-z0-9]{20}"))card(tokenSection,"QR PASS",text(item.getTokenNumber(),"Token"),"Show your token reference at reception.","Show QR",()->passes.show("T",item.getTokenId(),text(item.getTokenNumber(),"Token")));
            if (list.size() == 50) card(tokenSection, "RESULT LIMIT", "Latest 50 tokens", "Older records are not shown yet.", null, null);
        });
        ItemDashboardCardBinding a = card(appointmentSection, "APPOINTMENTS", "Loading visits…", "Checking your records.", null, null);
        read(appointments.listMyAppointments(), a, list -> {
            appointmentSection.removeAllViews();
            if (list.isEmpty()) card(appointmentSection, "APPOINTMENTS", "No appointments yet", "Your confirmed appointments will appear here.", null, null);
            for (AppointmentModel item : list) card(appointmentSection, "VISIT • " + text(item.getStatus(), "UNKNOWN"), date(item.getStartTime()), text(item.getVehicleLabel(), "Vehicle not specified") + "\nEnd: " + date(item.getEndTime()), item.getAppointmentId()!=null?"View appointment":null, ()->{int request=generation;appointmentDialogs.manage(item,()->{if(valid(request))open(Page.BOOKINGS);});});
            for(AppointmentModel item:list)if(uid.equals(item.getUserId())&&"CONFIRMED".equals(item.getStatus())&&item.getAppointmentId()!=null)card(appointmentSection,"QR PASS","Appointment pass",date(item.getStartTime()),"Show QR",()->{int request=generation;appointments.getPass(item.getAppointmentId()).addOnCompleteListener(done->{if(!valid(request))return;RepositoryResult<String> result=done.isSuccessful()?done.getResult():null;if(result!=null&&result.isSuccess())passes.show("A",result.getData(),date(item.getStartTime()));else android.widget.Toast.makeText(owner.requireContext(),"Booking changed or pass unavailable. Refresh bookings.",android.widget.Toast.LENGTH_LONG).show();});});
            if (list.size() == 50) card(appointmentSection, "RESULT LIMIT", "50 appointments shown", "Older records are not shown yet.", null, null);
        });
    }
    private LinearLayout section() {
        LinearLayout container = new LinearLayout(owner.requireContext()); container.setOrientation(LinearLayout.VERTICAL);
        ui.dashContent.addView(container, new LinearLayout.LayoutParams(-1, -2)); return container;
    }
    private void vehicleList() {
        heading("My Garage", "Register, edit and manage your vehicles.");
        ItemDashboardCardBinding loading = card("VEHICLES", "Loading…", "Checking your vehicles.", null, null);
        read(vehicles.listMyVehicles(), loading, list -> {
            vehicleRows = new ArrayList<>(list); garageLoaded = true; renderGarage();
        });
    }
    private void renderGarage(){
        ui.dashContent.removeAllViews();
        final int request=generation;
        Runnable refresh=()->{if(valid(request))open(Page.VEHICLES);};
        card("GARAGE", "Register a vehicle", "Add your vehicle details for future service bookings.", "Add vehicle", ()->garageEditor.edit(null,refresh));
        String query=ui.dashSearch.getText()==null?"":ui.dashSearch.getText().toString();
        int shown=0;
        for(VehicleModel v:vehicleRows){
            boolean active=Boolean.TRUE.equals(v.getIsActive());
            if(!GaragePolicy.matches(query,v.getManufacturer(),v.getModel(),v.getRegistrationNumber(),v.getVehicleType(),v.getFuelType(),v.getColor(),String.valueOf(v.getManufacturingYear()),active?"active":"archived"))continue;
            shown++;
            card(active?"ACTIVE VEHICLE":"ARCHIVED VEHICLE",text(v.getManufacturer(),"Vehicle")+" "+text(v.getModel(),""),
                text(v.getRegistrationNumber(),"Registration unavailable")+" • "+text(v.getVehicleType(),"Type unavailable")+"\n"+String.valueOf(v.getManufacturingYear()==null?"Year unavailable":v.getManufacturingYear())+" • "+text(v.getFuelType(),"Fuel unspecified")+" • "+text(v.getColor(),"Color unspecified"),
                v.getVehicleId()==null?null:"Manage vehicle",()->vehicleActions(v,refresh,request));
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
        heading("Service history", "Completed services for your selected vehicle.");
        card("GARAGE", "Your vehicle", "Return to your vehicle list.", "Back to garage", () -> open(Page.VEHICLES));
        LinearLayout section = section(); ItemDashboardCardBinding loading = card(section, "HISTORY", "Loading…", "Checking service records.", null, null);
        read(records.listMyVehicleHistory(historyVehicleId), loading, list -> {
            section.removeAllViews();
            if (list.isEmpty()) card(section, "HISTORY", "No completed services", "Completed service records will appear here.", null, null);
            for (ServiceRecordModel item : list) card(section, "COMPLETED", text(item.getServiceName(), "Vehicle service"), date(item.getCompletedAt()) + "\n" + text(item.getServiceNotes(), "No service notes."), null, null);
            if (list.size() == 50) card(section, "RESULT LIMIT", "Latest 50 records", "Older records are not shown yet.", null, null);
        });
    }
    private void notificationList() {
        heading("Notifications", "Messages from QueueNova and your service center.");
        renderLocalAlerts();
        LinearLayout remote=section();
        ItemDashboardCardBinding loading = card(remote,"INBOX", "Loading…", "Checking your messages.", null, null);
        read(notifications.listMyNotifications(), loading, list -> {
            remote.removeAllViews();
            if (list.isEmpty()) card(remote,"INBOX", "You're all caught up", "New notifications will appear here.", null, null);
            for (NotificationModel item : list) {
                boolean seen = Boolean.TRUE.equals(item.getIsRead());
                ItemDashboardCardBinding row = card(remote,seen ? "READ" : "UNREAD", text(item.getTitle(), "Notification"), text(item.getMessage(), "") + "\n" + date(item.getCreatedAt()), null, null);
                if (!seen && item.getNotificationId() != null) {
                    int request = generation;
                    set(row, "UNREAD", text(item.getTitle(), "Notification"), text(item.getMessage(), "") + "\n" + date(item.getCreatedAt()), "Mark as read", () -> {
                        row.cardAction.setEnabled(false);
                        notifications.markRead(item.getNotificationId()).addOnCompleteListener(done -> {
                            if (!valid(request)) return;
                            if (done.isSuccessful() && done.getResult() != null && done.getResult().isSuccess()) open(Page.NOTIFICATIONS);
                            else { row.cardAction.setEnabled(true); row.cardBody.setText(text(item.getMessage(), "") + "\nUnable to mark read. Try again."); }
                        });
                    });
                }
            }
            if (list.size() == 50) card(remote,"RESULT LIMIT", "Latest 50 notifications", "Older messages are not shown yet.", null, null);
        });
    }
    private void renderLocalAlerts(){
        android.content.Context c=owner.requireContext(); boolean enabled=NovaAlerts.enabled(c,uid);
        card("DEVICE ALERTS",enabled?"Service alerts enabled":"Enable service alerts",
            "Checks while you use QueueNova and periodically in the background. Internet required; alerts may be delayed.",enabled?"Turn off":"Turn on",()->{
                if(enabled)NovaAlerts.disable(c);else NovaAlerts.enable(c,uid);open(Page.NOTIFICATIONS);
            });
        if(enabled){
            card("ANDROID PERMISSION",NovaAlerts.allowed(c)?"Notifications allowed":"Notifications disabled",
                "The in-app inbox works even without Android notification permission.",NovaAlerts.allowed(c)?null:"Allow notifications",()->{
                    if(android.os.Build.VERSION.SDK_INT>=33 && androidx.core.content.ContextCompat.checkSelfPermission(c,android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                        androidx.core.app.ActivityCompat.requestPermissions(owner.requireActivity(),new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7442);
                    else {android.content.Intent intent;if(android.os.Build.VERSION.SDK_INT>=26){intent=new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);intent.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.getPackageName());}else{intent=new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+c.getPackageName()));}owner.startActivity(intent);}
                });
            NovaAlerts.refresh(c,uid);
            java.util.List<NovaAlerts.Entry> events=NovaAlerts.entries(c,uid);
            if(events.isEmpty())card("LOCAL ALERTS","No device alerts yet","Refresh this screen after the next service check.",null,null);
            for(NovaAlerts.Entry e:events)card(e.read?"READ • DEVICE":"UNREAD • DEVICE",e.title,DateFormat.getDateTimeInstance().format(new java.util.Date(e.time)),e.read?null:"Mark as read",()->{NovaAlerts.markRead(c,uid,e.key);open(Page.NOTIFICATIONS);});
        }
    }
    private void profile() {
        heading("My account", "Manage your personal information and session.");
        card("PROFILE", name, "Update your full name and contact number.", "Edit profile", editProfile);
        card("SECURITY", "Account access", "Revalidate your current session against the server.", "Check access", recheck);
        card("SESSION", "Sign out", "Return to the sign-in screen and clear your saved catalog.", "Sign out", signOut);
    }
    private void ai() {
        heading("Nova AI", "Your intelligent automotive service assistant.");
        card("COMING LATER", "Personalized assistance", "Nova AI will use our own trained TensorFlow Lite model. Chat and personalized actions are not available until the AI integration package is installed.", "Explore services", () -> go(R.id.dash_services, Page.SERVICES));
    }
}
