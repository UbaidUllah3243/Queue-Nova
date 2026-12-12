package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.utils.CatalogManagementPolicy;
import java.util.*;

/** Writes are server-confirmed transactions. No offline queueing of catalog edits. */
public final class CatalogManagementRepository extends BaseRepository {
    private FirebaseFirestoreException problem(String message,FirebaseFirestoreException.Code code) {
        return new FirebaseFirestoreException(message,code);
    }
    private void session(String expected) throws FirebaseFirestoreException {
        if(!Objects.equals(expected,uid())) throw problem("Session changed",FirebaseFirestoreException.Code.UNAUTHENTICATED);
    }
    private void activeOrg(DocumentSnapshot snap,String org) throws FirebaseFirestoreException {
        if(!snap.exists()||!org.equals(snap.getString("organizationId"))||!Boolean.TRUE.equals(snap.getBoolean("isActive"))||!"AUTOMOTIVE".equals(snap.getString("industry")))
            throw problem("Organization unavailable",FirebaseFirestoreException.Code.FAILED_PRECONDITION);
    }
    public Task<RepositoryResult<Void>> updateOrganization(String org, String name,String description,String address,String contact) {
        String user=uid(); if(user==null)return signedOut();
        if(!validIds(org)||!CatalogManagementPolicy.organization(name,description,address,contact))return invalid();
        DocumentReference ref=collection("organizations").document(org);
        Map<String,Object> fields=new HashMap<>();
        fields.put("name",CatalogManagementPolicy.clean(name)); fields.put("description",CatalogManagementPolicy.clean(description));
        fields.put("address",CatalogManagementPolicy.clean(address)); fields.put("contactNumber",CatalogManagementPolicy.clean(contact));
        return write(db.<Void>runTransaction(tx->{session(user); activeOrg(tx.get(ref),org); tx.update(ref,fields); return null;}),user);
    }
    public Task<RepositoryResult<Void>> saveService(String org,String serviceId,Timestamp expectedUpdate,String name,String description,String category,Long price,Long duration,Long capacity,List<String> types,boolean appointments,boolean walkIns,boolean active) {
        String user=uid(); if(user==null)return signedOut();
        if(!validIds(org)||(serviceId!=null&&!validIds(serviceId))||!CatalogManagementPolicy.service(name,description,category,price,duration,capacity,types,appointments,walkIns,active))return invalid();
        boolean creating=serviceId==null;
        DocumentReference ref=creating?collection("services").document():collection("services").document(serviceId);
        DocumentReference orgRef=collection("organizations").document(org);
        Map<String,Object> fields=new HashMap<>();
        fields.put("name",CatalogManagementPolicy.clean(name)); fields.put("description",CatalogManagementPolicy.clean(description));
        fields.put("category",CatalogManagementPolicy.clean(category)); fields.put("priceMinorUnits",price);
        fields.put("estimatedDurationMinutes",duration); fields.put("maximumDailyTokens",capacity);
        fields.put("supportedVehicleTypes",new ArrayList<>(types)); fields.put("supportsAppointments",appointments);
        fields.put("supportsWalkIns",walkIns); fields.put("isActive",active); fields.put("updatedAt",FieldValue.serverTimestamp());
        if(creating){fields.put("serviceId",ref.getId());fields.put("organizationId",org);fields.put("currencyCode","PKR");fields.put("createdAt",FieldValue.serverTimestamp());}
        return write(db.<Void>runTransaction(tx->{
            session(user); activeOrg(tx.get(orgRef),org);
            if(creating)tx.set(ref,fields);
            else{
                DocumentSnapshot current=tx.get(ref);
                if(!current.exists())throw problem("Service not found",FirebaseFirestoreException.Code.NOT_FOUND);
                if(!org.equals(current.getString("organizationId"))||!ref.getId().equals(current.getString("serviceId")))throw problem("Invalid organization",FirebaseFirestoreException.Code.PERMISSION_DENIED);
                if(!Objects.equals(expectedUpdate,current.getTimestamp("updatedAt")))throw problem("Record changed",FirebaseFirestoreException.Code.ABORTED);
                tx.update(ref,fields);
            }
            return null;
        }),user);
    }
}
