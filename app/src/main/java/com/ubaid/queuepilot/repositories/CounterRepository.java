package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class CounterRepository extends BaseRepository {
    public Task<RepositoryResult<CounterModel>> getCounter(String counterId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(counterId)) return invalid();
        return read(collection(FirestoreCollections.COUNTERS).document(counterId), CounterModel.class, user);
    }
    public Task<RepositoryResult<List<CounterModel>>> listServiceCounters(String organizationId, String serviceId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId)) return invalid();
        return operatorList(collection(FirestoreCollections.COUNTERS).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId), CounterModel.class, user, "assignedStaffId");
    }

}
