package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;
import com.google.firebase.firestore.DocumentReference;

public final class NotificationRepository extends BaseRepository {
    public LiveRecords observe(androidx.lifecycle.LifecycleOwner owner,
            java.util.function.Consumer<RepositoryResult<com.google.firebase.firestore.QuerySnapshot>> observer) {
        return new LiveRecords(owner,collection(FirestoreCollections.NOTIFICATIONS)
                .whereEqualTo("userId",uid()).orderBy("createdAt",Query.Direction.DESCENDING),observer);
    }

    public Task<RepositoryResult<List<NotificationModel>>> listMyNotifications() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection(FirestoreCollections.NOTIFICATIONS).whereEqualTo("userId", user).orderBy("createdAt", Query.Direction.DESCENDING), NotificationModel.class, user);
    }
    public Task<RepositoryResult<Void>> markRead(String notificationId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(notificationId)) return invalid();
        DocumentReference ref = collection(FirestoreCollections.NOTIFICATIONS).document(notificationId);
        return write(db.<Void>runTransaction(tx -> {
            com.google.firebase.firestore.DocumentSnapshot old = tx.get(ref);
            if (!old.exists()) throw new com.google.firebase.firestore.FirebaseFirestoreException("Not found", com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND);
            if (!user.equals(old.getString("userId"))) throw new com.google.firebase.firestore.FirebaseFirestoreException("Owner mismatch", com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED);
            tx.update(ref, "isRead", true);
            return null;
        }), user);
    }

    /** Mark only the supplied, currently owned inbox documents as read. */
    public Task<RepositoryResult<Void>> markAllRead(List<String> notificationIds) {
        String user = uid();
        if (user == null) return signedOut();
        if (notificationIds == null || notificationIds.size() > PAGE_LIMIT) return invalid();
        java.util.List<DocumentReference> refs = new java.util.ArrayList<>();
        for (String id : new java.util.LinkedHashSet<>(notificationIds)) {
            if (!validIds(id)) return invalid();
            refs.add(collection(FirestoreCollections.NOTIFICATIONS).document(id));
        }
        return write(db.<Void>runTransaction(tx -> {
            if (!user.equals(uid())) throw new com.google.firebase.firestore.FirebaseFirestoreException("Session changed", com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED);
            for (DocumentReference ref : refs) {
                com.google.firebase.firestore.DocumentSnapshot old = tx.get(ref);
                if (!old.exists() || !user.equals(old.getString("userId")))
                    throw new com.google.firebase.firestore.FirebaseFirestoreException("Inbox record unavailable", com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED);
            }
            for (DocumentReference ref : refs) tx.update(ref, "isRead", true);
            return null;
        }), user);
    }
}
