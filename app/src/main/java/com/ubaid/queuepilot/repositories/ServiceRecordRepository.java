package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class ServiceRecordRepository extends BaseRepository {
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
        return list(collection(FirestoreCollections.SERVICE_RECORDS).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereEqualTo("staffId",user).orderBy("completedAt", Query.Direction.DESCENDING), ServiceRecordModel.class, user);
    }

}
