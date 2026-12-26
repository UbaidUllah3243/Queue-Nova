package com.ubaid.queuepilot.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;

public final class FirebaseManager {
    private static FirebaseManager instance;
    @Nullable private final FirebaseApp firebaseApp;
    @Nullable private final FirebaseAuth firebaseAuth;
    @Nullable private final FirebaseFirestore firestore;

    private FirebaseManager() {
        FirebaseApp app = null;
        FirebaseAuth auth = null;
        FirebaseFirestore db = null;
        try {
            app = FirebaseApp.getInstance();
            auth = FirebaseAuth.getInstance(app);
            db = FirebaseFirestore.getInstance(app);
            // Configure before any database operations are started.
            db.setFirestoreSettings(new FirebaseFirestoreSettings.Builder(
                    db.getFirestoreSettings())
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build());
        } catch (IllegalStateException ignored) {
            // Firebase is not initialized (e.g. google-services.json not added yet).
            app = null;
            auth = null;
            db = null;
        }
        this.firebaseApp = app;
        this.firebaseAuth = auth;
        this.firestore = db;
    }

    @NonNull public static synchronized FirebaseManager getInstance() {
        if (instance == null) instance = new FirebaseManager();
        return instance;
    }

    public boolean isConfigured() {
        return firebaseApp != null && firebaseAuth != null && firestore != null;
    }

    @Nullable public FirebaseApp getFirebaseApp() { return firebaseApp; }
    @Nullable public FirebaseAuth getAuth() { return firebaseAuth; }
    @Nullable public FirebaseFirestore getFirestore() { return firestore; }

    @Nullable public FirebaseUser getCurrentUser() {
        return firebaseAuth == null ? null : firebaseAuth.getCurrentUser();
    }

    @Nullable public String getCurrentUserId() {
        FirebaseUser user = getCurrentUser();
        return user == null ? null : user.getUid();
    }

    public boolean isSignedIn() { return getCurrentUser() != null; }

    public boolean isEmailVerified() {
        FirebaseUser user = getCurrentUser();
        return user != null && user.isEmailVerified();
    }
}
