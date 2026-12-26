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
    private Query activeQuery(String user) {
        return collection(FirestoreCollections.TOKENS).whereEqualTo("userId", user)
                .whereIn("status", java.util.Arrays.asList("WAITING","CALLED","SERVING"))
                .orderBy("createdAt", Query.Direction.DESCENDING);
    }
    public Task<RepositoryResult<List<TokenModel>>> listMyActiveTokens() {
        String user = uid();
        if (user == null) return signedOut();
        return list(activeQuery(user), TokenModel.class, user);
    }
    /** No cached or pending local state is presented as live operational truth. */
    public com.google.firebase.firestore.ListenerRegistration observeMyActiveTokens(
            java.util.function.Consumer<RepositoryResult<List<TokenModel>>> update) {
        String user=uid();
        if(user==null){update.accept(RepositoryResult.failure(RepositoryError.NOT_AUTHENTICATED,"Please sign in."));return ()->{};}
        return activeQuery(user).limit(PAGE_LIMIT).addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE,(snapshot,error)->{
            if(!java.util.Objects.equals(user,uid())){
                update.accept(RepositoryResult.failure(RepositoryError.SESSION_CHANGED,"Account changed."));return;
            }
            if(error!=null){update.accept(RepositoryErrorMapper.from(error));return;}
            if(snapshot==null || snapshot.getMetadata().isFromCache() || snapshot.getMetadata().hasPendingWrites()){
                update.accept(RepositoryResult.failure(RepositoryError.NETWORK,"Waiting for a live connection."));return;
            }
            try { update.accept(sessionResult(user,snapshot.toObjects(TokenModel.class))); }
            catch(RuntimeException e){update.accept(RepositoryResult.failure(RepositoryError.INVALID_DATA,"Unable to load tokens."));}
        });
    }
    public Task<RepositoryResult<List<TokenModel>>> listQueueTokensForStaff(String organizationId, String serviceId, String queueId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId, queueId)) return invalid();
        return list(collection(FirestoreCollections.TOKENS).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereEqualTo("queueId", queueId).orderBy("sequenceNumber", Query.Direction.ASCENDING), TokenModel.class, user);
    }
    public Task<RepositoryResult<ActiveTokenLockModel>> getMyActiveLock(String queueId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(queueId)) return invalid();
        return read(collection(FirestoreCollections.QUEUES).document(queueId).collection(FirestoreCollections.ACTIVE_TOKENS).document(user), ActiveTokenLockModel.class, user);
    }

}
