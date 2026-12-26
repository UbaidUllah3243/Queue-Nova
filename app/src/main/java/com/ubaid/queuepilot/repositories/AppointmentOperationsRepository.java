package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.models.AppointmentSlotModel;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import com.ubaid.queuepilot.utils.QueueOperatorPolicy;
import java.util.*;

/** Server-confirmed appointment operations. Rules are authoritative. */
public final class AppointmentOperationsRepository extends BaseRepository {
    private static final long HOUR=3600000L;
    private static FirebaseFirestoreException reject(String m){return new FirebaseFirestoreException(m,FirebaseFirestoreException.Code.FAILED_PRECONDITION);}
    private static Map<String,Object> map(Object... a){Map<String,Object> m=new HashMap<>();for(int i=0;i<a.length;i+=2)m.put((String)a[i],a[i+1]);return m;}
    private void session(String u)throws FirebaseFirestoreException{if(!Objects.equals(u,uid()))throw reject("Session changed");}
    private static boolean scope(DocumentSnapshot s,String org,String sid){return s.exists()&&org.equals(s.getString("organizationId"))&&sid.equals(s.getString("serviceId"));}
    public Task<RepositoryResult<List<AppointmentSlotModel>>> slots(String org,String sid,String bay){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,bay))return invalid();
        return list(collection("scheduled_visits").whereEqualTo("organizationId",org).whereEqualTo("serviceId",sid).whereEqualTo("counterId",bay).whereGreaterThan("startTime",Timestamp.now()).orderBy("startTime"),AppointmentSlotModel.class,u);
    }
    public Task<RepositoryResult<Void>> publish(String org,String sid,String bay,long start){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,bay)||bay.contains("~")||start%HOUR!=0||start<=System.currentTimeMillis()||start>System.currentTimeMillis()+90L*24*HOUR)return invalid();
        String id=bay+"~"+start;if(!validIds(id))return invalid();DocumentReference slot=collection("scheduled_visits").document(id);
        // Transaction reads existing accessible bay; rules permit only creation, not overwrite.
        return write(db.<Void>runTransaction(tx->{session(u);DocumentSnapshot b=tx.get(collection("counters").document(bay)),s=tx.get(collection("services").document(sid));
            Long minutes=s.getLong("estimatedDurationMinutes");
            if(!scope(b,org,sid)||!scope(s,org,sid)||!Boolean.TRUE.equals(b.getBoolean("isActive"))||!Boolean.TRUE.equals(s.getBoolean("isActive"))||!Boolean.TRUE.equals(s.getBoolean("supportsAppointments"))||minutes==null||minutes<1||minutes>60)throw reject("Active appointment-enabled service and bay required; duration must be 1–60 minutes");
            tx.set(slot,map("slotId",id,"organizationId",org,"serviceId",sid,"counterId",bay,"status","AVAILABLE","appointmentId",null,"startTime",new Timestamp(new Date(start)),"endTime",new Timestamp(new Date(start+HOUR)),"createdAt",FieldValue.serverTimestamp(),"updatedAt",FieldValue.serverTimestamp(),"userId",null,"vehicleId",null,"vehicleLabel",null,"notes",""));return null;
        }),u);
    }
    public Task<RepositoryResult<Void>> block(String org,String sid,String id,boolean block){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,id))return invalid();DocumentReference ref=collection("scheduled_visits").document(id);
        return write(db.<Void>runTransaction(tx->{session(u);DocumentSnapshot s=tx.get(ref);if(!scope(s,org,sid)||!(block?"AVAILABLE":"BLOCKED").equals(s.getString("status"))||s.get("appointmentId")!=null||s.getTimestamp("startTime")==null||s.getTimestamp("startTime").toDate().getTime()<=System.currentTimeMillis())throw reject("Slot is no longer editable");tx.update(ref,map("status",block?"BLOCKED":"AVAILABLE","updatedAt",FieldValue.serverTimestamp()));return null;}),u);
    }
    public Task<RepositoryResult<Void>> noShow(String org,String sid,String id){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,id))return invalid();DocumentReference a=collection("scheduled_visits").document(id);
        return write(db.<Void>runTransaction(tx->{session(u);DocumentSnapshot s=tx.get(a);if(!scope(s,org,sid)||!"CONFIRMED".equals(s.getString("status"))||s.getTimestamp("endTime")==null||s.getTimestamp("endTime").toDate().getTime()>System.currentTimeMillis())throw reject("No-show is available only after the appointment ends");tx.update(a,map("status","NO_SHOW","updatedAt",FieldValue.serverTimestamp()));return null;}),u);
    }
    public Task<RepositoryResult<Void>> checkIn(String org,String sid,String id){return transition(org,sid,id,"CONFIRMED","CHECKED_IN","",null);}
    public Task<RepositoryResult<Void>> complete(String org,String sid,String id){return complete(org,sid,id,"",null);}
    public Task<RepositoryResult<Void>> complete(String org,String sid,String id,String notes,Long odometerKm){
        if(!com.ubaid.queuepilot.utils.JobCompletionPolicy.valid(notes,odometerKm))return invalid();
        return transition(org,sid,id,"CHECKED_IN","COMPLETED",notes,odometerKm);
    }
    private Task<RepositoryResult<Void>> transition(String org,String sid,String id,String before,String after,String notes,Long odometerKm){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,id))return invalid();DocumentReference ref=collection("scheduled_visits").document(id);
        return write(db.<Void>runTransaction(tx->{session(u);DocumentSnapshot a=tx.get(ref);if(!scope(a,org,sid)||!before.equals(a.getString("status")))throw reject("Visit state changed");Object now=FieldValue.serverTimestamp();
            if ("COMPLETED".equals(after)) {
                DocumentSnapshot service=tx.get(collection("services").document(sid));
                if(!scope(service,org,sid)||service.getString("name")==null||a.getTimestamp("updatedAt")==null)
                    throw reject("Service or check-in information unavailable");
                tx.set(collection("service_records").document(id),map("recordId",id,
                    "userId",a.getString("userId"),"vehicleId",a.getString("vehicleId"),
                    "organizationId",org,"serviceId",sid,"tokenId",null,"appointmentId",id,
                    "staffId",u,"counterId",a.getString("counterId"),"serviceName",service.getString("name"),
                    "vehicleLabel",a.getString("vehicleLabel"),"serviceNotes",notes,"odometerKm",odometerKm,
                    "startedAt",a.getTimestamp("updatedAt"),"completedAt",now,"createdAt",now));
            }
            tx.update(ref,map("status",after,"updatedAt",now));return null;}),u);
    }
}
