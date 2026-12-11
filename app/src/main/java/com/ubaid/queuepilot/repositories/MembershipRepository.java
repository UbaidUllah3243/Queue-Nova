package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class MembershipRepository extends BaseRepository {
    public Task<RepositoryResult<MembershipModel>> getMyMembership(String organizationId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId)) return invalid();
        return read(collection(FirestoreCollections.ORGANIZATIONS).document(organizationId).collection(FirestoreCollections.MEMBERSHIPS).document(user), MembershipModel.class, user);
    }

}
