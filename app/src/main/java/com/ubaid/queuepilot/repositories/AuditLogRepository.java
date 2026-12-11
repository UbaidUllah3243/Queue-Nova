package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class AuditLogRepository extends BaseRepository {
    public Task<RepositoryResult<List<AuditLogModel>>> listOrganizationLogs(String organizationId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId)) return invalid();
        return list(collection(FirestoreCollections.AUDIT_LOGS).whereEqualTo("organizationId", organizationId).orderBy("createdAt", Query.Direction.DESCENDING), AuditLogModel.class, user);
    }

}
