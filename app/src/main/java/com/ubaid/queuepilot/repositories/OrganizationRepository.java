package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class OrganizationRepository extends BaseRepository {
    public Task<RepositoryResult<OrganizationModel>> getOrganization(String organizationId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId)) return invalid();
        return read(collection(FirestoreCollections.ORGANIZATIONS).document(organizationId), OrganizationModel.class, user);
    }
    public Task<RepositoryResult<List<OrganizationModel>>> listActiveAutomotiveOrganizations() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection(FirestoreCollections.ORGANIZATIONS).whereEqualTo("isActive", true).whereEqualTo("industry", "AUTOMOTIVE"), OrganizationModel.class, user);
    }

}
