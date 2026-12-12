package com.ubaid.queuepilot.viewmodels;

import android.os.SystemClock;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseUser;
import com.ubaid.queuepilot.repositories.AuthRepository;
import com.ubaid.queuepilot.repositories.RepositoryError;
import com.ubaid.queuepilot.repositories.RepositoryResult;
import com.ubaid.queuepilot.utils.AuthFormPolicy;
import com.ubaid.queuepilot.utils.InputValidator;
import java.util.function.Consumer;

/** Retained during rotation; never stores passwords or an Activity/View. Main-thread methods. */
public final class AuthViewModel extends ViewModel {
    public enum Mode { LOGIN, REGISTER, RESET, VERIFY, VERIFIED }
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
    private final MutableLiveData<State> state = new MutableLiveData<>();
    private boolean initialized, cleared;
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
        } else publish(register ? Mode.REGISTER : Mode.LOGIN, false, false, "", "");
    }
    public void switchMode(Mode mode, String email) {
        if (busy() || auth.getCurrentUser() != null) return;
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
            publish(verified ? Mode.VERIFIED : Mode.VERIFY, false, false,
                    verified ? "" : "Email not verified yet. Open the link in your inbox and try again.", accountEmail());
        });
    }
    public void signOut() {
        if (busy()) return;
        auth.signOut();
        nextResendAt = 0;
        publish(Mode.LOGIN, false, false, "Signed out securely.", "");
    }
    @Override protected void onCleared() { cleared = true; super.onCleared(); }
}
