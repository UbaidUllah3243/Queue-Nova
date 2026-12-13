package com.ubaid.queuepilot.repositories;
import com.google.android.gms.tasks.Task;
import java.util.concurrent.atomic.AtomicReference;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import java.util.*;
public final class CustomerQueueRepository extends BaseRepository {
    private static FirebaseFirestoreException rejected(String msg) {return new FirebaseFirestoreException(msg,FirebaseFirestoreException.Code.FAILED_PRECONDITION);}
    private void sameUser(String user) throws FirebaseFirestoreException {if(!Objects.equals(user,uid()))throw rejected("Session changed");}
    private static Map<String,Object> fields(Object... items){Map<String,Object> m=new HashMap<>();for(int i=0;i<items.length;i+=2)m.put((String)items[i],items[i+1]);return m;}
    public Task<RepositoryResult<String>> join(String queueId,String vehicleId) {
        String user=uid(); if(user==null)return signedOut(); if(!validIds(queueId,vehicleId))return invalid();
        DocumentReference q=collection("queues").document(queueId), l=q.collection("active_tokens").document(user), v=collection("vehicles").document(vehicleId), t=collection("tokens").document();
        return adapt(joinAttempt(user,queueId,vehicleId,q,l,v,t,3),id->sessionResult(user,id));
    }
    // A stale counter can be rejected by rules before the SDK reports a retryable conflict.
    // Only retry an actual permission failure after a fresh server read proves counters changed.
    // Reuse the same generated token ID and re-run every ownership, lock and capacity check.
    private Task<String> joinAttempt(String user,String queueId,String vehicleId,DocumentReference q,DocumentReference l,DocumentReference v,DocumentReference t,int remaining) {
        AtomicReference<Long[]> observed=new AtomicReference<>();
        Task<String> attempt=db.runTransaction(tx->{
            observed.set(null);
            sameUser(user); DocumentSnapshot qs=tx.get(q), lock=tx.get(l);
            if(!qs.exists())throw rejected("Queue missing");
            if(lock.exists()) { String existing=lock.getString("tokenId"); if(!validIds(existing))throw rejected("Invalid lock"); DocumentSnapshot old=tx.get(collection("tokens").document(existing)); if(!old.exists()||!user.equals(old.getString("userId"))||!queueId.equals(old.getString("queueId"))||!Arrays.asList("WAITING","CALLED","SERVING").contains(old.getString("status")))throw rejected("Invalid lock"); return existing; }
            if(!"OPEN".equals(qs.getString("status"))||!QueueCustomerPolicy.today(System.currentTimeMillis()).equals(qs.getString("serviceDate")))throw rejected("Queue not open today");
            String sid=qs.getString("serviceId"),org=qs.getString("organizationId"); if(!validIds(sid,org)||!queueId.equals(qs.getString("queueId")))throw rejected("Invalid queue");
            DocumentSnapshot service=tx.get(collection("services").document(sid)), center=tx.get(collection("organizations").document(org)), vehicle=tx.get(v);
            Long issued=qs.getLong("lastIssuedNumber"), waiting=qs.getLong("waitingCount"); Object types=service.get("supportedVehicleTypes");
            if(!service.exists()||!org.equals(service.getString("organizationId"))||!Boolean.TRUE.equals(service.getBoolean("isActive"))||!Boolean.TRUE.equals(service.getBoolean("supportsWalkIns"))||!center.exists()||!Boolean.TRUE.equals(center.getBoolean("isActive"))||!"AUTOMOTIVE".equals(center.getString("industry"))||!vehicle.exists()||!user.equals(vehicle.getString("userId"))||!Boolean.TRUE.equals(vehicle.getBoolean("isActive"))||!(types instanceof List)||!((List<?>)types).contains(vehicle.getString("vehicleType"))||!QueueCustomerPolicy.capacity(issued,service.getLong("maximumDailyTokens"))||waiting==null||waiting<0)throw rejected("Queue full or vehicle/service unavailable");
            observed.set(new Long[]{issued,waiting});
            long n=issued+1; String label=vehicle.getString("manufacturer")+" "+vehicle.getString("model")+" • "+vehicle.getString("registrationNumber");
            tx.update(q,fields("lastIssuedNumber",n,"waitingCount",waiting+1,"updatedAt",FieldValue.serverTimestamp(),"mutationTokenId",t.getId()));
            tx.set(t,fields("tokenId",t.getId(),"tokenNumber",QueueCustomerPolicy.number(n),"userId",user,"vehicleId",vehicleId,"vehicleLabel",label,"organizationId",org,"serviceId",sid,"queueId",queueId,"counterId",null,"appointmentId",null,"source","ONLINE","status","WAITING","sequenceNumber",n,"createdAt",FieldValue.serverTimestamp(),"calledAt",null,"serviceStartedAt",null,"completedAt",null,"cancelledAt",null));
            tx.set(l,fields("userId",user,"tokenId",t.getId(),"vehicleId",vehicleId,"createdAt",FieldValue.serverTimestamp())); return t.getId();
        });
        return attempt.continueWithTask(done->{
            if(done.isSuccessful() || done.isCanceled() || remaining<=1 || !Objects.equals(user,uid()))return done;
            Exception error=done.getException(); Long[] before=observed.get();
            if(!(error instanceof FirebaseFirestoreException) || ((FirebaseFirestoreException)error).getCode()!=FirebaseFirestoreException.Code.PERMISSION_DENIED || before==null)return done;
            return q.get(Source.SERVER).continueWithTask(fresh->{
                if(!fresh.isSuccessful() || !Objects.equals(user,uid()))return done;
                DocumentSnapshot current=fresh.getResult();
                if(!current.exists() || !QueueCustomerPolicy.countersChanged(before[0],before[1],current.getLong("lastIssuedNumber"),current.getLong("waitingCount")))return done;
                return joinAttempt(user,queueId,vehicleId,q,l,v,t,remaining-1);
            });
        });
    }
    public Task<RepositoryResult<Void>> cancel(String tokenId,String queueId){
        String user=uid();if(user==null)return signedOut();if(!validIds(tokenId,queueId))return invalid();
        DocumentReference q=collection("queues").document(queueId),t=collection("tokens").document(tokenId),l=q.collection("active_tokens").document(user);
        return write(db.<Void>runTransaction(tx->{sameUser(user); DocumentSnapshot ts=tx.get(t),qs=tx.get(q),ls=tx.get(l);
            if(!ts.exists()||!user.equals(ts.getString("userId"))||!queueId.equals(ts.getString("queueId")))throw rejected("Token unavailable");
            if("CANCELLED".equals(ts.getString("status")))return null;
            Long waiting=qs.getLong("waitingCount");if(!"ONLINE".equals(ts.getString("source"))||!QueueCustomerPolicy.cancellable(ts.getString("status"))||!ls.exists()||!tokenId.equals(ls.getString("tokenId"))||waiting==null||waiting<1)throw rejected("Token no longer cancellable");
            tx.update(q,fields("waitingCount",waiting-1,"updatedAt",FieldValue.serverTimestamp(),"mutationTokenId",tokenId));
            tx.update(t,fields("status","CANCELLED","cancelledAt",FieldValue.serverTimestamp()));tx.delete(l);return null;
        }),user);
    }
}
