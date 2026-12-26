package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class FeedbackRepository extends BaseRepository {
    public Task<RepositoryResult<Void>> submit(ServiceRecordModel record, int rating, String comment) {
        String user = uid();
        if (user == null) return signedOut();
        if (record == null || !user.equals(record.getUserId()) ||
                !validIds(record.getRecordId(),record.getOrganizationId(),record.getServiceId()) ||
                rating < 1 || rating > 5 || comment == null || comment.length() > 500) return invalid();
        java.util.Map<String,Object> fields = new java.util.HashMap<>();
        fields.put("feedbackId",record.getRecordId());
        fields.put("referenceId",record.getRecordId());
        fields.put("userId",user);
        fields.put("organizationId",record.getOrganizationId());
        fields.put("serviceId",record.getServiceId());
        fields.put("rating",rating);
        fields.put("comment",comment);
        fields.put("createdAt",com.google.firebase.firestore.FieldValue.serverTimestamp());
        // A transaction forces server acknowledgement. Creates are allowed; overwrites denied.
        return write(db.<Void>runTransaction(tx -> {
            if (!user.equals(uid())) throw new com.google.firebase.firestore.FirebaseFirestoreException(
                "Session changed",com.google.firebase.firestore.FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            tx.set(collection(FirestoreCollections.FEEDBACK).document(record.getRecordId()),fields);
            return null;
        }),user);
    }
    public Task<RepositoryResult<List<FeedbackModel>>> listMyFeedback() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection(FirestoreCollections.FEEDBACK).whereEqualTo("userId", user).orderBy("createdAt", Query.Direction.DESCENDING), FeedbackModel.class, user);
    }
    public Task<RepositoryResult<List<FeedbackModel>>> listServiceFeedbackForStaff(String organizationId, String serviceId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId)) return invalid();
        return list(collection(FirestoreCollections.FEEDBACK).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).orderBy("createdAt", Query.Direction.DESCENDING), FeedbackModel.class, user);
    }

}
