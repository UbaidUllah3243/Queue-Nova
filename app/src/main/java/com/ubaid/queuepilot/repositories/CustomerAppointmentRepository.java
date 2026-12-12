package com.ubaid.queuepilot.repositories;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.*;
import java.util.*;

/** All writes require an online transaction; rules enforce the corresponding slot/appointment changes. */
public final class CustomerAppointmentRepository extends BaseRepository {
    private static FirebaseFirestoreException reject(String msg){return new FirebaseFirestoreException(msg,FirebaseFirestoreException.Code.FAILED_PRECONDITION);}
    private void same(String user)throws FirebaseFirestoreException{if(!Objects.equals(user,uid()))throw reject("Session changed");}
    private static Map<String,Object> fields(Object... items){Map<String,Object> m=new HashMap<>();for(int i=0;i<items.length;i+=2)m.put((String)items[i],items[i+1]);return m;}
    private static boolean future(Timestamp time){return time!=null&&time.compareTo(Timestamp.now())>0;}
    private static boolean linked(DocumentSnapshot a,DocumentSnapshot s){return s.exists()&&Objects.equals(a.getString("slotId"),s.getId())&&Objects.equals(a.getString("organizationId"),s.getString("organizationId"))&&Objects.equals(a.getString("serviceId"),s.getString("serviceId"))&&Objects.equals(a.getString("counterId"),s.getString("counterId"))&&Objects.equals(a.getTimestamp("startTime"),s.getTimestamp("startTime"))&&Objects.equals(a.getTimestamp("endTime"),s.getTimestamp("endTime"));}
    public Task<RepositoryResult<String>> book(String org,String service,String vehicle,String slot,String notes){return reserve(org,service,vehicle,slot,notes,null);}
    public Task<RepositoryResult<String>> reschedule(String org,String service,String vehicle,String slot,String notes,String previous){if(!validIds(previous))return invalid();return reserve(org,service,vehicle,slot,notes,previous);}
    private Task<RepositoryResult<String>> reserve(String org,String service,String vehicle,String slot,String notes,String previous){
        String user=uid();if(user==null)return signedOut();if(!validIds(org,service,vehicle,slot)||notes==null||notes.length()>500)return invalid();
        DocumentReference sr=collection("appointment_slots").document(slot), ar=collection("appointments").document();
        return adapt(db.runTransaction(tx->{same(user);DocumentSnapshot s=tx.get(sr),v=tx.get(collection("vehicles").document(vehicle)),svc=tx.get(collection("services").document(service)),center=tx.get(collection("organizations").document(org));
            if(!s.exists()||!"AVAILABLE".equals(s.getString("status"))||s.get("appointmentId")!=null||!slot.equals(s.getString("slotId"))||!org.equals(s.getString("organizationId"))||!service.equals(s.getString("serviceId"))||!validIds(s.getString("counterId"))||!future(s.getTimestamp("startTime"))||s.getTimestamp("endTime")==null||s.getTimestamp("endTime").compareTo(s.getTimestamp("startTime"))<=0)throw reject("Slot no longer available");
            Object types=svc.get("supportedVehicleTypes");if(!v.exists()||!user.equals(v.getString("userId"))||!Boolean.TRUE.equals(v.getBoolean("isActive"))||!svc.exists()||!org.equals(svc.getString("organizationId"))||!Boolean.TRUE.equals(svc.getBoolean("isActive"))||!Boolean.TRUE.equals(svc.getBoolean("supportsAppointments"))||!(types instanceof List)||!((List<?>)types).contains(v.getString("vehicleType"))||!center.exists()||!Boolean.TRUE.equals(center.getBoolean("isActive"))||!"AUTOMOTIVE".equals(center.getString("industry")))throw reject("Service or vehicle unavailable");
            DocumentReference oldRef=null,oldSlotRef=null;
            if(previous!=null){oldRef=collection("appointments").document(previous);DocumentSnapshot old=tx.get(oldRef);if(!old.exists()||!user.equals(old.getString("userId"))||!"CONFIRMED".equals(old.getString("status"))||!future(old.getTimestamp("startTime"))||!org.equals(old.getString("organizationId"))||!service.equals(old.getString("serviceId"))||!vehicle.equals(old.getString("vehicleId"))||!validIds(old.getString("slotId"))||slot.equals(old.getString("slotId")))throw reject("Appointment cannot be rescheduled");oldSlotRef=collection("appointment_slots").document(old.getString("slotId"));DocumentSnapshot oldSlot=tx.get(oldSlotRef);if(!linked(old,oldSlot)||!"RESERVED".equals(oldSlot.getString("status"))||!previous.equals(oldSlot.getString("appointmentId")))throw reject("Old slot no longer reserved");}
            Map<String,Object> a=fields("appointmentId",ar.getId(),"userId",user,"vehicleId",vehicle,"vehicleLabel",v.getString("manufacturer")+" "+v.getString("model")+" • "+v.getString("registrationNumber"),"organizationId",org,"serviceId",service,"slotId",slot,"counterId",s.getString("counterId"),"status","CONFIRMED","notes",notes,"startTime",s.getTimestamp("startTime"),"endTime",s.getTimestamp("endTime"),"createdAt",FieldValue.serverTimestamp(),"updatedAt",FieldValue.serverTimestamp());
            if(previous!=null){a.put("previousAppointmentId",previous);tx.update(oldRef,fields("status","RESCHEDULED","replacementAppointmentId",ar.getId(),"updatedAt",FieldValue.serverTimestamp()));tx.update(oldSlotRef,fields("status","AVAILABLE","appointmentId",null));}
            tx.set(ar,a);tx.update(sr,fields("status","RESERVED","appointmentId",ar.getId()));return ar.getId();
        }),id->sessionResult(user,id));
    }
    public Task<RepositoryResult<Void>> cancel(String id){String user=uid();if(user==null)return signedOut();if(!validIds(id))return invalid();DocumentReference ar=collection("appointments").document(id);
        return write(db.<Void>runTransaction(tx->{same(user);DocumentSnapshot a=tx.get(ar);if(!a.exists()||!user.equals(a.getString("userId")))throw reject("Appointment unavailable");if("CANCELLED".equals(a.getString("status")))return null;if(!"CONFIRMED".equals(a.getString("status"))||!future(a.getTimestamp("startTime"))||!validIds(a.getString("slotId")))throw reject("Appointment cannot be cancelled");DocumentReference sr=collection("appointment_slots").document(a.getString("slotId"));DocumentSnapshot s=tx.get(sr);if(!linked(a,s)||!"RESERVED".equals(s.getString("status"))||!id.equals(s.getString("appointmentId")))throw reject("Slot no longer reserved");tx.update(ar,fields("status","CANCELLED","updatedAt",FieldValue.serverTimestamp()));tx.update(sr,fields("status","AVAILABLE","appointmentId",null));return null;}),user);
    }
}
