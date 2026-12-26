package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.*;
import java.util.*;

/** Catalog edits are server transactions. Rules independently validate every write. */
public final class BayManagementRepository extends BaseRepository {
    private static FirebaseFirestoreException reject(String m){return new FirebaseFirestoreException(m,FirebaseFirestoreException.Code.FAILED_PRECONDITION);}
    public Task<RepositoryResult<Void>> save(String org,String sid,String id,Timestamp version,String name,String staff,boolean active){
        String u=uid();if(u==null)return signedOut();
        if(!validIds(org,sid)||id!=null&&!validIds(id)||staff!=null&&!validIds(staff)||name==null||name.trim().length()<2||name.length()>80||id==null&&!active)return invalid();
        DocumentReference ref=id==null?collection("counters").document():collection("counters").document(id);
        return write(db.<Void>runTransaction(tx->{
            if(!Objects.equals(u,uid()))throw reject("Session changed");
            Map<String,Object> fields=new HashMap<>();
            fields.put("counterName",name.trim());fields.put("assignedStaffId",staff);fields.put("isActive",active);fields.put("status",active?"AVAILABLE":"INACTIVE");fields.put("updatedAt",FieldValue.serverTimestamp());
            if(id==null){
                DocumentSnapshot service=tx.get(collection("services").document(sid));
                if(!service.exists()||!org.equals(service.getString("organizationId"))||!sid.equals(service.getString("serviceId"))||!Boolean.TRUE.equals(service.getBoolean("isActive")))throw reject("Service is unavailable");
                Object types=service.get("supportedVehicleTypes");if(!(types instanceof List)||((List<?>)types).isEmpty())throw reject("Service vehicle types are missing");
                fields.put("counterId",ref.getId());fields.put("organizationId",org);fields.put("serviceId",sid);fields.put("counterType","SERVICE_BAY");fields.put("currentTokenId",null);fields.put("supportedVehicleTypes",types);tx.set(ref,fields);
            }else{
                DocumentSnapshot old=tx.get(ref);
                if(!old.exists()||!id.equals(old.getString("counterId"))||!org.equals(old.getString("organizationId"))||!sid.equals(old.getString("serviceId"))||!"SERVICE_BAY".equals(old.getString("counterType"))||old.get("currentTokenId")!=null||!Objects.equals(version,old.getTimestamp("updatedAt")))throw reject("Bay changed or is busy. Refresh before editing.");
                if (active && !Boolean.TRUE.equals(old.getBoolean("isActive"))) {
                    DocumentSnapshot service=tx.get(collection("services").document(sid));
                    if(!service.exists() || !org.equals(service.getString("organizationId"))
                            || !Boolean.TRUE.equals(service.getBoolean("isActive")))
                        throw reject("Service is unavailable");
                    Object types=service.get("supportedVehicleTypes");
                    if(!(types instanceof List)||((List<?>)types).isEmpty())throw reject("Service vehicle types are missing");
                    fields.put("supportedVehicleTypes",types);
                }
                tx.update(ref,fields);
            }
            return null;
        }),u);
    }
}
