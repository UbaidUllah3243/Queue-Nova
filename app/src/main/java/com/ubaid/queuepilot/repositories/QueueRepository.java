package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class QueueRepository extends BaseRepository {
    public Task<RepositoryResult<QueueModel>> getQueue(String queueId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(queueId)) return invalid();
        return read(collection(FirestoreCollections.QUEUES).document(queueId), QueueModel.class, user);
    }
    public Task<RepositoryResult<List<QueueModel>>> listServiceQueues(String organizationId, String serviceId, String serviceDate) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId) || serviceDate == null || !serviceDate.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return invalid();
        return list(collection(FirestoreCollections.QUEUES).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereEqualTo("serviceDate", serviceDate), QueueModel.class, user);
    }

}
