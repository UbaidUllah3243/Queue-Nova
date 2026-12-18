package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import com.ubaid.queuepilot.utils.InputValidator;

public final class AuthRepository extends BaseRepository {
    public Task<RepositoryResult<FirebaseUser>> register(String email, String password) {
        if (!InputValidator.isValidEmail(email) || !InputValidator.isValidPassword(password)) return invalid();
        if (uid() != null) return failure(RepositoryError.CONFLICT, "Sign out before creating another account.");
        return adapt(manager.getAuth().createUserWithEmailAndPassword(email.trim(), password), result -> {
            FirebaseUser user = result.getUser();
            return user == null ? RepositoryResult.failure(RepositoryError.INVALID_DATA, "Account response unavailable.")
                    : sessionResult(user.getUid(), user);
        });
    }
    public Task<RepositoryResult<FirebaseUser>> signIn(String email, String password) {
        if (!InputValidator.isValidEmail(email) || password == null || password.isEmpty()) return invalid();
        if (uid() != null) return failure(RepositoryError.CONFLICT, "Sign out before switching accounts.");
        return adapt(manager.getAuth().signInWithEmailAndPassword(email.trim(), password), result -> {
            FirebaseUser user = result.getUser();
            return user == null ? RepositoryResult.failure(RepositoryError.INVALID_DATA, "Account response unavailable.")
                    : sessionResult(user.getUid(), user);
        });
    }
    public Task<RepositoryResult<Void>> sendPasswordReset(String email) {
        if (!InputValidator.isValidEmail(email)) return invalid();
        return adapt(manager.getAuth().sendPasswordResetEmail(email.trim()), ignored -> RepositoryResult.success(null));
    }
    public Task<RepositoryResult<Void>> sendVerificationEmail() {
        FirebaseUser user = manager.getCurrentUser();
        if (user == null) return signedOut();
        return adapt(user.sendEmailVerification(), ignored -> sessionResult(user.getUid(), null));
    }
    public Task<RepositoryResult<Boolean>> refreshVerification() {
        FirebaseUser user = manager.getCurrentUser();
        if (user == null) return signedOut();
        // Refresh token after reload so email_verified rules see the updated claim.
        return adapt(user.reload().onSuccessTask(ignored -> user.getIdToken(true)),
                ignored -> sessionResult(user.getUid(), user.isEmailVerified()));
    }
    public FirebaseUser getCurrentUser() { return manager.getCurrentUser(); }
    public void signOut() {
        com.ubaid.queuepilot.notifications.NovaAlerts.disable(manager.getFirebaseApp().getApplicationContext());
        manager.getAuth().signOut();
        new com.ubaid.queuepilot.offline.CatalogCache(
                manager.getFirebaseApp().getApplicationContext()).clear();
    }
}
