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

    /** Change one permission, never membership role, account status or organization. */
    public Task<RepositoryResult<Void>> changeService(String org, String staff, String service, boolean add) {
        String user=uid(); if(user==null)return signedOut();
        if(!validIds(org,staff,service))return invalid();
        com.google.firebase.firestore.DocumentReference ref=collection("organizations").document(org).collection("memberships").document(staff);
        return adapt(db.runTransaction(tx->{
            if(!user.equals(uid()))throw new IllegalStateException("Session changed");
            com.google.firebase.firestore.DocumentSnapshot snap=tx.get(ref);
            MembershipModel member=snap.toObject(MembershipModel.class);
            if(member==null||!"STAFF".equals(member.getRole())||!Boolean.TRUE.equals(member.getIsActive())
                    ||!org.equals(member.getOrganizationId())||!staff.equals(member.getUserId()))
                throw new IllegalStateException("Staff membership unavailable");
            java.util.ArrayList<String> ids=new java.util.ArrayList<>(member.getAssignedServiceIds()==null?java.util.Collections.emptyList():member.getAssignedServiceIds());
            if(add){
                ServiceModel target=tx.get(collection("services").document(service)).toObject(ServiceModel.class);
                if(target==null||!org.equals(target.getOrganizationId())||!Boolean.TRUE.equals(target.getIsActive()))
                    throw new IllegalStateException("Service unavailable");
                if(ids.contains(service))return null;
                if(ids.size()>=50)throw new IllegalStateException("Assignment limit reached");
                ids.add(service);
            } else {
                if(!ids.remove(service))return null;
            }
            tx.update(ref,"assignedServiceIds",ids); return null;
        }), ignored->sessionResult(user,null));
    }
}
