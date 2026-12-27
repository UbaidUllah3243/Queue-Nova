package com.ubaid.queuepilot.viewmodels;

import android.os.SystemClock;
import android.app.Application;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import com.ubaid.queuepilot.models.UserModel;
import com.ubaid.queuepilot.models.MembershipModel;
import com.ubaid.queuepilot.models.OrganizationModel;
import com.ubaid.queuepilot.repositories.UserRepository;
import com.ubaid.queuepilot.repositories.MembershipRepository;
import com.ubaid.queuepilot.repositories.OrganizationRepository;
import com.ubaid.queuepilot.utils.AccountAccessPolicy;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseUser;
import com.ubaid.queuepilot.repositories.AuthRepository;
import com.ubaid.queuepilot.repositories.RepositoryError;
import com.ubaid.queuepilot.repositories.RepositoryResult;
import com.ubaid.queuepilot.utils.AuthFormPolicy;
import com.ubaid.queuepilot.utils.InputValidator;
import java.util.function.Consumer;

/** Retained during rotation; never stores passwords or an Activity/View. Main-thread methods. */
public final class AuthViewModel extends AndroidViewModel {
    public enum Mode { LOGIN, REGISTER, RESET, VERIFY, SESSION, PROFILE, ORGANIZATION, CUSTOMER, STAFF, ADMIN, BLOCKED, EDIT_PROFILE }
    public static final class State {
        public final Mode mode;
        public final boolean busy, error;
        public final String message, email;
        private State(Mode mode, boolean busy, boolean error, String message, String email) {
            this.mode = mode; this.busy = busy; this.error = error;
            this.message = message; this.email = email;
        }
    }
    private final AuthRepository auth = new AuthRepository();
    private final UserRepository users = new UserRepository();
    private final MembershipRepository memberships = new MembershipRepository();
    private final OrganizationRepository organizations = new OrganizationRepository();
    private final SharedPreferences preferences;
    private UserModel profile;
    private String organizationId = "", organizationName = "";
    public AuthViewModel(@NonNull Application application) {
        super(application);
        preferences = application.getSharedPreferences("queuenova_session", 0);
    }
    public String profileName() { return profile == null ? "" : profile.getFullName(); }
    public String profilePhone() { return profile == null ? "" : profile.getPhoneNumber(); }
    public String suggestedDisplayName() {
        FirebaseUser u = auth.getCurrentUser();
        String display = u == null ? null : u.getDisplayName();
        return display == null ? "" : display.trim();
    }
    private boolean isGoogleSignedIn() {
        FirebaseUser u = auth.getCurrentUser();
        if (u == null) return false;
        for (com.google.firebase.auth.UserInfo info : u.getProviderData()) {
            if ("google.com".equals(info.getProviderId())) return true;
        }
        return false;
    }
    public String selectedOrganization() { return organizationId; }
    public boolean hasSession() { return auth.getCurrentUser() != null; }
    private String uid() { FirebaseUser u = auth.getCurrentUser(); return u == null ? null : u.getUid(); }
    private boolean same(String expected) { return expected != null && expected.equals(uid()); }
    private boolean validSession(String expected) {
        if (same(expected)) return true;
        profile = null; organizationId = ""; organizationName = "";
        publish(Mode.SESSION, false, true, "Account changed. Check your session again.", accountEmail());
        return false;
    }
    private void sessionFailure(String message) {
        profile = null;
        publish(Mode.SESSION, false, true, message, accountEmail());
    }
    public void recheckSession() {
        if (busy()) return;
        if (!hasSession()) { signOut(); return; }
        profile = null;
        publish(Mode.VERIFY, false, false, "", accountEmail());
        refreshVerification();
    }
    public void onForeground() {
        State current = current();
        if (current == null || current.busy) return;
        switch (current.mode) {
            case CUSTOMER: case STAFF: case ADMIN: case BLOCKED: recheckSession(); break;
            default: break;
        }
    }
    private void loadProfile() {
        final String expected = uid();
        if (expected == null) { publish(Mode.LOGIN, false, false, "Sign in to continue.", ""); return; }
        publish(Mode.SESSION, true, false, "Checking account access…", accountEmail());
        observeTask(users.getMyProfile(), result -> {
            if (!validSession(expected)) return;
            if (!result.isSuccess()) {
                if (result.getError() == RepositoryError.NOT_FOUND) {
                    if (requestedRole != null && !"CUSTOMER".equals(requestedRole)) { rejectRole(); return; }
                    profile = null;
                    String displayName = suggestedDisplayName();
                    if (isGoogleSignedIn() && InputValidator.isValidFullName(displayName)) {
                        publish(Mode.SESSION, true, false, "Setting up your customer profile…", accountEmail());
                        observeTask(users.initializeCustomerProfile(displayName, ""), created -> {
                            if (!validSession(expected)) return;
                            if (created.isSuccess()) {
                                loadProfile();
                            } else {
                                publish(Mode.PROFILE, false, false, "Complete your customer profile to continue.", accountEmail());
                            }
                        });
                    } else {
                        publish(Mode.PROFILE, false, false, "Your email is verified. Complete your customer profile.", accountEmail());
                    }
                } else sessionFailure(result.getMessage());
                return;
            }
            profile = result.getData();
            if (profile == null || !InputValidator.isValidFullName(profile.getFullName())) {
                sessionFailure("Profile data is incomplete. Contact support or try again."); return;
            }
            if (!AccountAccessPolicy.requestedRoleMatches(requestedRole,profile.getRole())) { rejectRole(); return; }
            switch (AccountAccessPolicy.route(expected, profile.getUid(), profile.getRole(), profile.getAccountStatus())) {
                case CUSTOMER:
                    organizationId = ""; organizationName = "";
                    publish(Mode.CUSTOMER, false, false, "Welcome, " + profile.getFullName() + ". Your customer account is ready.", accountEmail());
                    break;
                case ORGANIZATION:
                    organizationId = preferences.getString("org_" + expected, "");
                    if (organizationId == null) organizationId = "";
                    publish(Mode.ORGANIZATION, false, false, "Enter the service center ID supplied by your administrator.", accountEmail());
                    if (!organizationId.isEmpty()) selectOrganization(organizationId);
                    break;
                default:
                    publish(Mode.BLOCKED, false, true, "This account is not active or its access is invalid. Contact your administrator.", accountEmail());
            }
        });
    }
    public void saveProfile(String name, String phone) {
        if (busy() || current() == null || (current().mode != Mode.PROFILE && current().mode != Mode.EDIT_PROFILE)) return;
        Mode mode = current().mode;
        final String expected = uid();
        if (!hasSession()) { signOut(); return; }
        String normalizedPhone = phone == null ? "" : phone.trim().replace(" ", "").replace("-", "");
        if (!InputValidator.isValidFullName(name) || (!normalizedPhone.isEmpty() && !InputValidator.isValidPhoneNumber(normalizedPhone))) {
            publish(mode, false, true, "Enter a valid full name and optional phone number.", accountEmail()); return;
        }
        publish(mode, true, false, "", accountEmail());
        Task<RepositoryResult<Void>> task = mode == Mode.PROFILE
                ? users.initializeCustomerProfile(name, normalizedPhone) : users.updateMyProfile(name, normalizedPhone);
        observeTask(task, result -> {
            if (!validSession(expected)) return;
            if (!result.isSuccess()) { publish(mode, false, true, result.getMessage(), accountEmail()); return; }
            loadProfile();
        });
    }
    public void editProfile() {
        if (busy() || profile == null || current() == null || (current().mode != Mode.CUSTOMER && current().mode != Mode.STAFF && current().mode != Mode.ADMIN)) return;
        publish(Mode.EDIT_PROFILE, false, false, "", accountEmail());
    }
    public void selectOrganization(String id) {
        if (busy() || current() == null || current().mode != Mode.ORGANIZATION || profile == null) return;
        final String expected = uid();
        final String org = id == null ? "" : id.trim();
        final String role = profile.getRole();
        if (!InputValidator.isValidDocumentId(org)) {
            publish(Mode.ORGANIZATION, false, true, "Enter a valid service center ID.", accountEmail()); return;
        }
        publish(Mode.ORGANIZATION, true, false, "Checking assigned access…", accountEmail());
        observeTask(memberships.getMyMembership(org), result -> {
            if (!validSession(expected)) return;
            MembershipModel member = result.getData();
            if (!result.isSuccess() || member == null || !AccountAccessPolicy.membershipAllowed(expected, org, role,
                    member.getUserId(), member.getOrganizationId(), member.getRole(), member.getIsActive())) {
                preferences.edit().remove("org_" + expected).apply();
                publish(Mode.ORGANIZATION, false, true, !result.isSuccess() && result.getError() == RepositoryError.NETWORK
                        ? result.getMessage() : "No matching active membership. Check the ID with your administrator.", accountEmail()); return;
            }
            observeTask(organizations.getOrganization(org), organization -> {
                if (!validSession(expected)) return;
                OrganizationModel data = organization.getData();
                if (!organization.isSuccess() || data == null || !org.equals(data.getOrganizationId())
                        || !Boolean.TRUE.equals(data.getIsActive()) || !"AUTOMOTIVE".equals(data.getIndustry())) {
                    preferences.edit().remove("org_" + expected).apply();
                    publish(Mode.ORGANIZATION, false, true, "Unable to confirm an active automotive service center.", accountEmail()); return;
                }
                organizationId = org; organizationName = data.getName() == null ? org : data.getName();
                preferences.edit().putString("org_" + expected, org).apply();
                publish("ADMIN".equals(role) ? Mode.ADMIN : Mode.STAFF, false, false,
                        "Welcome, " + profile.getFullName() + ". Authorized for " + organizationName + ".", accountEmail());
            });
        });
    }
    public void changeOrganization() {
        if (busy() || profile == null || current() == null || (current().mode != Mode.ADMIN && current().mode != Mode.STAFF)) return;
        if (uid() != null) preferences.edit().remove("org_" + uid()).apply();
        organizationId = ""; organizationName = "";
        publish(Mode.ORGANIZATION, false, false, "Enter your assigned service center ID.", accountEmail());
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private boolean initialized, cleared;
    private String requestedRole;
    public String requestedRole() { return requestedRole; }
    public void chooseRole(String role) {
        if (busy() || hasSession() || !("CUSTOMER".equals(role)||"STAFF".equals(role)||"ADMIN".equals(role))) return;
        requestedRole=role; publish(Mode.LOGIN,false,false,"", "");
    }
    public void clearRole() { if (!busy() && !hasSession()) { requestedRole=null; publish(Mode.LOGIN,false,false,"", ""); } }
    private long nextResendAt;
    public LiveData<State> getState() { return state; }
    public State current() { return state.getValue(); }
    private boolean busy() { return current() != null && current().busy; }
    private String accountEmail() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null || user.getEmail() == null ? "" : user.getEmail();
    }
    private void publish(Mode mode, boolean busy, boolean error, String message, String email) {
        if (!cleared) state.setValue(new State(mode, busy, error, message, email == null ? "" : email));
    }
    public void initialize(boolean register) {
        if (initialized) return;
        initialized = true;
        if (auth.getCurrentUser() != null) {
            publish(Mode.VERIFY, false, false, "", accountEmail());
            refreshVerification();
        } else { requestedRole=register?"CUSTOMER":null; publish(register ? Mode.REGISTER : Mode.LOGIN, false, false, "", ""); }
    }
    public void switchMode(Mode mode, String email) {
        if (busy() || auth.getCurrentUser() != null) return;
        if (mode == Mode.REGISTER) requestedRole="CUSTOMER";
        if (mode == Mode.LOGIN || mode == Mode.REGISTER || mode == Mode.RESET)
            publish(mode, false, false, "", email);
    }
    private <T> void observeTask(Task<RepositoryResult<T>> task, Consumer<RepositoryResult<T>> result) {
        task.addOnCompleteListener(done -> {
            if (cleared) return;
            if (done.isSuccessful() && done.getResult() != null) result.accept(done.getResult());
            else result.accept(RepositoryResult.failure(RepositoryError.UNKNOWN, "Unable to complete the request. Try again."));
        });
    }
    public void submit(String email, String password, String confirmation) {
        if (busy() || current() == null) return;
        Mode mode = current().mode;
        if (mode != Mode.LOGIN && mode != Mode.REGISTER && mode != Mode.RESET) return;
        email = email == null ? "" : email.trim();
        final String address = email;
        if (!InputValidator.isValidEmail(address)) {
            publish(mode, false, true, "Enter a valid email address.", address); return;
        }
        if (mode == Mode.REGISTER && !AuthFormPolicy.canRegister(address, password, confirmation)) {
            publish(mode, false, true, "Meet the password requirements and confirm your password.", address); return;
        }
        if (mode == Mode.LOGIN && (password == null || password.isEmpty())) {
            publish(mode, false, true, "Enter your password.", address); return;
        }
        publish(mode, true, false, "", address);
        if (mode == Mode.RESET) {
            observeTask(auth.sendPasswordReset(address), result -> {
                // Generic outcome avoids exposing whether an account exists.
                boolean generic = result.isSuccess() || result.getError() == RepositoryError.INVALID_CREDENTIALS
                        || result.getError() == RepositoryError.NOT_FOUND;
                publish(Mode.RESET, false, !generic, generic
                        ? "If an account exists for this email, a reset link will be sent. Check your inbox and spam folder."
                        : "Unable to request a reset link. Check your connection and try again later.", address);
            });
            return;
        }
        Task<RepositoryResult<FirebaseUser>> task = mode == Mode.REGISTER
                ? auth.register(address, password) : auth.signIn(address, password);
        observeTask(task, result -> {
            if (!result.isSuccess()) {
                if (auth.getCurrentUser() != null) {
                    publish(Mode.VERIFY, false, true, "Account signed in. Check verification to continue.", accountEmail());
                } else publish(mode, false, true, result.getMessage(), address);
                return;
            }
            nextResendAt = 0;
            publish(Mode.VERIFY, false, false, "", accountEmail());
            if (mode == Mode.REGISTER) resendVerification();
            else refreshVerification();
        });
    }
    public boolean beginGoogleSignIn() {
        if (busy() || current() == null) return false;
        Mode mode = current().mode;
        if (mode != Mode.LOGIN && mode != Mode.REGISTER) return false;
        if (hasSession()) return false;
        publish(mode, true, false, "", current().email);
        return true;
    }
    public void finishGoogleSignInError(String message, boolean isError) {
        if (current() == null) return;
        Mode mode = current().mode;
        if (mode != Mode.LOGIN && mode != Mode.REGISTER) return;
        publish(mode, false, isError, message == null ? "" : message, current().email);
    }
    public void completeGoogleSignIn(String idToken) {
        if (current() == null) return;
        Mode mode = current().mode;
        if (mode != Mode.LOGIN && mode != Mode.REGISTER) return;
        publish(mode, true, false, "", current().email);
        observeTask(auth.signInWithGoogle(idToken), result -> {
            if (!result.isSuccess()) {
                if (auth.getCurrentUser() != null) {
                    publish(Mode.VERIFY, false, true, "Account signed in. Check verification to continue.", accountEmail());
                } else {
                    publish(mode, false, true, result.getMessage(), current().email);
                }
                return;
            }
            nextResendAt = 0;
            FirebaseUser user = auth.getCurrentUser();
            if (user != null && user.isEmailVerified()) {
                loadProfile();
            } else {
                publish(Mode.VERIFY, false, false, "", accountEmail());
                refreshVerification();
            }
        });
    }
    public void resendVerification() {
        if (busy() || current() == null || current().mode != Mode.VERIFY) return;
        if (auth.getCurrentUser() == null) { signOut(); return; }
        long remaining = nextResendAt - SystemClock.elapsedRealtime();
        if (remaining > 0) {
            publish(Mode.VERIFY, false, false, "Please wait " + ((remaining + 999) / 1000) + " seconds before resending.", accountEmail()); return;
        }
        publish(Mode.VERIFY, true, false, "", accountEmail());
        observeTask(auth.sendVerificationEmail(), result -> {
            if (result.isSuccess()) nextResendAt = SystemClock.elapsedRealtime() + 60000;
            publish(Mode.VERIFY, false, !result.isSuccess(), result.isSuccess()
                    ? "Verification link sent. Open your email, then return and check verification."
                    : result.getMessage(), accountEmail());
        });
    }
    public void refreshVerification() {
        if (busy() || current() == null || current().mode != Mode.VERIFY) return;
        if (auth.getCurrentUser() == null) { signOut(); return; }
        publish(Mode.VERIFY, true, false, "", accountEmail());
        observeTask(auth.refreshVerification(), result -> {
            if (!result.isSuccess()) {
                publish(Mode.VERIFY, false, true, result.getMessage(), accountEmail()); return;
            }
            boolean verified = Boolean.TRUE.equals(result.getData());
            if (verified) loadProfile();
            else publish(Mode.VERIFY, false, false, "Email not verified yet. Open the link in your inbox and try again.", accountEmail());
        });
    }
    private void rejectRole() {
        com.ubaid.queuepilot.notifications.NovaAlerts.disable(getApplication());
        com.ubaid.queuepilot.ai.NovaChat.clearSession();
        String oldUid=uid(); auth.signOut(); if(oldUid!=null)preferences.edit().remove("org_"+oldUid).apply(); profile=null; organizationId=""; organizationName=""; requestedRole=null; nextResendAt=0;
        publish(Mode.LOGIN,false,true,"This account is not authorized for the selected workspace. Choose the correct role and sign in again.","");
    }
    public void signOut() {
        if (busy()) return;
        com.ubaid.queuepilot.ai.NovaChat.clearSession();
        String oldUid = uid();
        auth.signOut();
        if (oldUid != null) preferences.edit().remove("org_" + oldUid).apply();
        profile = null; organizationId = ""; organizationName = "";
        nextResendAt = 0; requestedRole=null;
        publish(Mode.LOGIN, false, false, "Signed out securely.", "");
    }
    @Override protected void onCleared() { cleared = true; }
}
