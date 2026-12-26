package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class ServiceRecordRepository extends BaseRepository {
    public static final class Page {
        public final List<ServiceRecordModel> items;
        public final com.google.firebase.firestore.DocumentSnapshot cursor;
        public final boolean more;
        Page(List<ServiceRecordModel> items,com.google.firebase.firestore.DocumentSnapshot cursor,boolean more){
            this.items=items;this.cursor=cursor;this.more=more;
        }
    }
    public Task<RepositoryResult<Page>> pageMyVehicleHistory(String vehicleId,com.google.firebase.firestore.DocumentSnapshot cursor) {
        String user=uid();
        if(user==null)return signedOut();
        if(!validIds(vehicleId))return invalid();
        Query query=collection(FirestoreCollections.SERVICE_RECORDS).whereEqualTo("userId",user)
            .whereEqualTo("vehicleId",vehicleId).orderBy("completedAt",Query.Direction.DESCENDING);
        if(cursor!=null)query=query.startAfter(cursor);
        return adapt(query.limit(PAGE_LIMIT).get(com.google.firebase.firestore.Source.SERVER), s -> sessionResult(user,
            new Page(s.toObjects(ServiceRecordModel.class),s.isEmpty()?cursor:s.getDocuments().get(s.size()-1),s.size()==PAGE_LIMIT)));
    }
    public Task<RepositoryResult<ServiceRecordModel>> getServiceRecord(String recordId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(recordId)) return invalid();
        return read(collection(FirestoreCollections.SERVICE_RECORDS).document(recordId), ServiceRecordModel.class, user);
    }
    public Task<RepositoryResult<List<ServiceRecordModel>>> listMyVehicleHistory(String vehicleId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(vehicleId)) return invalid();
        return list(collection(FirestoreCollections.SERVICE_RECORDS).whereEqualTo("userId", user).whereEqualTo("vehicleId", vehicleId).orderBy("completedAt", Query.Direction.DESCENDING), ServiceRecordModel.class, user);
    }
    public Task<RepositoryResult<List<ServiceRecordModel>>> listServiceRecordsForStaff(String organizationId, String serviceId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId)) return invalid();
        return list(collection(FirestoreCollections.SERVICE_RECORDS).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).orderBy("completedAt", Query.Direction.DESCENDING), ServiceRecordModel.class, user);
    }

}
