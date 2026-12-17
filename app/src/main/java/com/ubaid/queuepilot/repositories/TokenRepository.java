package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class TokenRepository extends BaseRepository {
    public Task<RepositoryResult<TokenModel>> getToken(String tokenId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(tokenId)) return invalid();
        return read(collection(FirestoreCollections.TOKENS).document(tokenId), TokenModel.class, user);
    }
    public Task<RepositoryResult<List<TokenModel>>> listMyTokens() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection(FirestoreCollections.TOKENS).whereEqualTo("userId", user).orderBy("createdAt", Query.Direction.DESCENDING), TokenModel.class, user);
    }
    public Task<RepositoryResult<List<TokenModel>>> listQueueTokensForStaff(String organizationId, String serviceId, String queueId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId, queueId)) return invalid();
        return list(collection(FirestoreCollections.TOKENS).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereEqualTo("assignedStaffId", user).whereEqualTo("queueId", queueId).orderBy("sequenceNumber", Query.Direction.ASCENDING), TokenModel.class, user);
    }
    public Task<RepositoryResult<ActiveTokenLockModel>> getMyActiveLock(String queueId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(queueId)) return invalid();
        return read(collection(FirestoreCollections.QUEUES).document(queueId).collection(FirestoreCollections.ACTIVE_TOKENS).document(user), ActiveTokenLockModel.class, user);
    }

}
