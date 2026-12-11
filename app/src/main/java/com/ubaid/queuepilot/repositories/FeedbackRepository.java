package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class FeedbackRepository extends BaseRepository {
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
