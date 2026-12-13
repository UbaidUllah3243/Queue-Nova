package com.ubaid.queuepilot.repositories;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.*;
import java.util.*;

/** One canonical slot/visit document; transactions require server confirmation. */
public final class CustomerAppointmentRepository extends BaseRepository {
    private static FirebaseFirestoreException reject(String msg){return new FirebaseFirestoreException(msg,FirebaseFirestoreException.Code.FAILED_PRECONDITION);}
    private void same(String u)throws FirebaseFirestoreException{if(!Objects.equals(u,uid()))throw reject("Session changed");}
    private static Map<String,Object> fields(Object... a){Map<String,Object> m=new HashMap<>();for(int i=0;i<a.length;i+=2)m.put((String)a[i],a[i+1]);return m;}
    private static boolean future(Timestamp t){return t!=null&&t.compareTo(Timestamp.now())>0;}
    private static boolean scope(DocumentSnapshot s,String o,String service){return s.exists()&&o.equals(s.getString("organizationId"))&&service.equals(s.getString("serviceId"));}
    private static Map<String,Object> release(){return fields("status","AVAILABLE","appointmentId",null,"userId",null,"vehicleId",null,"vehicleLabel",null,"notes","","updatedAt",FieldValue.serverTimestamp());}
    public Task<RepositoryResult<String>> book(String org,String service,String vehicle,String slot,String notes){return reserve(org,service,vehicle,slot,notes,null);}
    public Task<RepositoryResult<String>> reschedule(String org,String service,String vehicle,String slot,String notes,String previous){if(!validIds(previous)||previous.equals(slot))return invalid();return reserve(org,service,vehicle,slot,notes,previous);}
    private Task<RepositoryResult<String>> reserve(String org,String service,String vehicle,String slot,String notes,String previous){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,service,vehicle,slot)||notes==null||notes.length()>500)return invalid();
        DocumentReference ref=collection("scheduled_visits").document(slot);
        return adapt(db.runTransaction(tx->{same(u);DocumentSnapshot s=tx.get(ref),v=tx.get(collection("vehicles").document(vehicle));
            if(!scope(s,org,service)||!"AVAILABLE".equals(s.getString("status"))||!future(s.getTimestamp("startTime"))||!v.exists()||!u.equals(v.getString("userId"))||!Boolean.TRUE.equals(v.getBoolean("isActive")))throw reject("Slot or vehicle unavailable");
            DocumentReference old=null;
            if(previous!=null){old=collection("scheduled_visits").document(previous);DocumentSnapshot a=tx.get(old);if(!scope(a,org,service)||!u.equals(a.getString("userId"))||!vehicle.equals(a.getString("vehicleId"))||!"CONFIRMED".equals(a.getString("status"))||!future(a.getTimestamp("startTime")))throw reject("Old appointment no longer editable");}
            if(old!=null)tx.update(old,release());
            tx.update(ref,fields("status","CONFIRMED","appointmentId",slot,"userId",u,"vehicleId",vehicle,"vehicleLabel",v.getString("manufacturer")+" "+v.getString("model")+" • "+v.getString("registrationNumber"),"notes",notes,"updatedAt",FieldValue.serverTimestamp()));return slot;
        }),id->sessionResult(u,id));
    }
    public Task<RepositoryResult<Void>> cancel(String id){String u=uid();if(u==null)return signedOut();if(!validIds(id))return invalid();DocumentReference ref=collection("scheduled_visits").document(id);
        return write(db.<Void>runTransaction(tx->{same(u);DocumentSnapshot a=tx.get(ref);if(!a.exists()||!u.equals(a.getString("userId"))||!"CONFIRMED".equals(a.getString("status"))||!future(a.getTimestamp("startTime")))throw reject("Appointment cannot be cancelled");tx.update(ref,release());return null;}),u);
    }
}
