package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;
import com.google.firebase.firestore.DocumentReference;

public final class NotificationRepository extends BaseRepository {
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

}
