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
        return read(collection("queueSummaries").document(queueId), QueueModel.class, user);
    }
    public Task<RepositoryResult<List<QueueModel>>> listServiceQueues(String organizationId, String serviceId, String serviceDate) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId) || serviceDate == null || !serviceDate.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return invalid();
        return list(collection("queueSummaries").whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereEqualTo("serviceDate", serviceDate), QueueModel.class, user);
    }


    public Task<RepositoryResult<Long>> finishedOn(String org, String service, String day) {
        String user=uid();
        if(user==null)return signedOut();
        if(!validIds(org,service)||day==null||!day.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))return invalid();
        return adapt(collection("serviceDays").whereEqualTo("organizationId",org)
                .whereEqualTo("serviceId",service).whereEqualTo("serviceDate",day)
                .limit(2).get(com.google.firebase.firestore.Source.SERVER),rows->{
            Long count=rows.isEmpty()?Long.valueOf(0):rows.getDocuments().get(0).getLong("finished");
            if(rows.size()>1||count==null||count<0)
                return RepositoryResult.failure(RepositoryError.INVALID_DATA,"Invalid completion total.");
            return sessionResult(user,count);
        });
    }
}
