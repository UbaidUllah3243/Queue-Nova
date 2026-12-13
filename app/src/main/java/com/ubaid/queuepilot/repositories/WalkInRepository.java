package com.ubaid.queuepilot.repositories;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.utils.PassPolicy;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import java.util.*;
/** Guest registration and issuance: only an authorized operator may commit these writes. */
public final class WalkInRepository extends BaseRepository {
    private static FirebaseFirestoreException reject(String m){return new FirebaseFirestoreException(m,FirebaseFirestoreException.Code.FAILED_PRECONDITION);}
    private static Map<String,Object> map(Object... a){Map<String,Object> m=new HashMap<>();for(int i=0;i<a.length;i+=2)m.put((String)a[i],a[i+1]);return m;}
    public Task<RepositoryResult<String>> issue(String org,String service,String queue,String type,String registration){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,service,queue))return invalid();final String label;try{label=PassPolicy.label(type,registration);}catch(IllegalArgumentException e){return invalid();}
        DocumentReference qr=collection("queues").document(queue),tr=collection("tokens").document();
        return adapt(db.runTransaction(tx->{if(!Objects.equals(u,uid()))throw reject("Session changed");DocumentSnapshot q=tx.get(qr),s=tx.get(collection("services").document(service));
            if(!q.exists()||!s.exists()||!org.equals(q.getString("organizationId"))||!service.equals(q.getString("serviceId"))||!org.equals(s.getString("organizationId"))||!"OPEN".equals(q.getString("status"))||!QueueCustomerPolicy.today(System.currentTimeMillis()).equals(q.getString("serviceDate"))||!Boolean.TRUE.equals(s.getBoolean("isActive"))||!Boolean.TRUE.equals(s.getBoolean("supportsWalkIns")))throw reject("Today's walk-in queue is unavailable");
            Object types=s.get("supportedVehicleTypes");if(!(types instanceof List)||!((List<?>)types).contains(type))throw reject("Vehicle type not supported");
            Long issued=q.getLong("lastIssuedNumber"),waiting=q.getLong("waitingCount"),cap=s.getLong("maximumDailyTokens");if(issued==null||waiting==null||cap==null||issued<0||waiting<0||issued>=cap)throw reject("Daily token limit reached or queue invalid");long next=issued+1;Object now=FieldValue.serverTimestamp();
            tx.update(qr,map("lastIssuedNumber",next,"waitingCount",waiting+1,"mutationTokenId",tr.getId(),"updatedAt",now));
            tx.set(tr,map("tokenId",tr.getId(),"tokenNumber","Q-"+next,"userId",null,"vehicleId",null,"vehicleLabel",label,"organizationId",org,"serviceId",service,"queueId",queue,"counterId",null,"appointmentId",null,"source","WALK_IN","status","WAITING","sequenceNumber",next,"createdAt",now,"calledAt",null,"serviceStartedAt",null,"completedAt",null,"cancelledAt",null));return tr.getId();
        }),id->sessionResult(u,id));
    }
}
