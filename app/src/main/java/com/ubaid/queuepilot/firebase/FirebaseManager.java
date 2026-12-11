package com.ubaid.queuepilot.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public final class FirebaseManager {
    private static FirebaseManager instance;
    private final FirebaseApp firebaseApp;
    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    private FirebaseManager() {
        firebaseApp = FirebaseApp.getInstance();
        firebaseAuth = FirebaseAuth.getInstance(firebaseApp);
        firestore = FirebaseFirestore.getInstance(firebaseApp);
    }
    @NonNull public static synchronized FirebaseManager getInstance() {
        if (instance == null) instance = new FirebaseManager();
        return instance;
    }
    @NonNull public FirebaseApp getFirebaseApp() { return firebaseApp; }
    @NonNull public FirebaseAuth getAuth() { return firebaseAuth; }
    @NonNull public FirebaseFirestore getFirestore() { return firestore; }
    @Nullable public FirebaseUser getCurrentUser() { return firebaseAuth.getCurrentUser(); }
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
