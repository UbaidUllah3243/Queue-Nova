package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class ServiceRepository extends BaseRepository {
    public Task<RepositoryResult<ServiceModel>> getService(String serviceId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(serviceId)) return invalid();
        return read(collection(FirestoreCollections.SERVICES).document(serviceId), ServiceModel.class, user);
    }
    public Task<RepositoryResult<List<ServiceModel>>> listActiveServices(String organizationId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId)) return invalid();
        return list(collection(FirestoreCollections.SERVICES).whereEqualTo("organizationId", organizationId).whereEqualTo("isActive", true), ServiceModel.class, user);
    }
    public Task<RepositoryResult<List<ServiceModel>>> listAllActiveServices() {
        String user=uid();if(user==null)return signedOut();
        return list(collection(FirestoreCollections.SERVICES).whereEqualTo("isActive",true),ServiceModel.class,user);
    }
    public Task<RepositoryResult<List<ServiceModel>>> listOrganizationServices(String organizationId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId)) return invalid();
        return list(collection(FirestoreCollections.SERVICES).whereEqualTo("organizationId", organizationId), ServiceModel.class, user);
    }

}
