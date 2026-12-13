package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.*;
import com.ubaid.queuepilot.models.TokenModel;
import com.ubaid.queuepilot.utils.QueueCustomerPolicy;
import com.ubaid.queuepilot.utils.QueueOperatorPolicy;
import java.util.*;

/** All mutations are atomic, server-confirmed, and independently restricted by Firestore rules. */
public final class QueueOperationsRepository extends BaseRepository {
    private static FirebaseFirestoreException reject(String m){return new FirebaseFirestoreException(m,FirebaseFirestoreException.Code.FAILED_PRECONDITION);}
    private static Map<String,Object> map(Object... a){Map<String,Object> m=new HashMap<>();for(int i=0;i<a.length;i+=2)m.put((String)a[i],a[i+1]);return m;}
    private void session(String u)throws FirebaseFirestoreException{if(!Objects.equals(u,uid()))throw reject("Session changed");}
    private static boolean scope(DocumentSnapshot s,String org,String sid){return s.exists()&&org.equals(s.getString("organizationId"))&&sid.equals(s.getString("serviceId"));}
    private static long count(DocumentSnapshot s,String key)throws FirebaseFirestoreException{Long n=s.getLong(key);if(n==null||n<0)throw reject("Invalid queue counts");return n;}
    public Task<RepositoryResult<Void>> openToday(String org,String sid){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid))return invalid();
        String day=QueueCustomerPolicy.today(System.currentTimeMillis()), id;
        try{id=QueueOperatorPolicy.dailyId(org,sid,day);}catch(IllegalArgumentException e){return invalid();}
        if(!validIds(id))return invalid();DocumentReference q=collection("queues").document(id);
        return write(db.<Void>runTransaction(tx->{session(u);DocumentSnapshot old=tx.get(q);
            if(old.exists()){if(!scope(old,org,sid)||!day.equals(old.getString("serviceDate")))throw reject("Queue ID conflict");return null;}
            DocumentSnapshot service=tx.get(collection("services").document(sid)), center=tx.get(collection("organizations").document(org));
            if(!scope(service,org,sid)||!Boolean.TRUE.equals(service.getBoolean("isActive"))||!(Boolean.TRUE.equals(service.getBoolean("supportsWalkIns"))||Boolean.TRUE.equals(service.getBoolean("supportsAppointments")))||!center.exists()||!Boolean.TRUE.equals(center.getBoolean("isActive"))||!"AUTOMOTIVE".equals(center.getString("industry")))throw reject("Service or center unavailable");
            Object now=FieldValue.serverTimestamp();tx.set(q,map("queueId",id,"organizationId",org,"serviceId",sid,"serviceDate",day,"status","OPEN","lastIssuedNumber",0L,"currentServingNumber",0L,"waitingCount",0L,"completedCount",0L,"averageWaitMinutes",0.0,"openedAt",now,"closedAt",null,"updatedAt",now,"processingTokenId",null));return null;
        }),u);
    }
    public Task<RepositoryResult<Void>> state(String org,String sid,String id,String next){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,id))return invalid();DocumentReference q=collection("queues").document(id);
        return write(db.<Void>runTransaction(tx->{session(u);DocumentSnapshot s=tx.get(q);
            if(!scope(s,org,sid)||!id.equals(s.getString("queueId"))||!QueueOperatorPolicy.canState(s.getString("status"),next,count(s,"waitingCount"),s.getString("processingTokenId"),QueueCustomerPolicy.today(System.currentTimeMillis()).equals(s.getString("serviceDate"))))throw reject("Queue cannot change state");
            tx.update(q,map("status",next,"updatedAt",FieldValue.serverTimestamp(),"closedAt","CLOSED".equals(next)?FieldValue.serverTimestamp():null));return null;
        }),u);
    }
    public Task<RepositoryResult<List<TokenModel>>> activeTokens(String org,String sid,String q){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,q))return invalid();
        return list(collection("tokens").whereEqualTo("organizationId",org).whereEqualTo("serviceId",sid).whereEqualTo("queueId",q).whereIn("status",Arrays.asList("WAITING","CALLED","SERVING")).orderBy("sequenceNumber"),TokenModel.class,u);
    }
    public Task<RepositoryResult<List<TokenModel>>> nextWaiting(String org,String sid,String q){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,q))return invalid();
        return adapt(collection("tokens").whereEqualTo("organizationId",org).whereEqualTo("serviceId",sid).whereEqualTo("queueId",q).whereEqualTo("status","WAITING").orderBy("sequenceNumber").limit(1).get(Source.SERVER),x->sessionResult(u,x.toObjects(TokenModel.class)));
    }
    public Task<RepositoryResult<Void>> move(String org,String sid,String id,String token,String next,String notes){
        String u=uid();if(u==null)return signedOut();if(!validIds(org,sid,id,token)||notes==null||notes.length()>1000)return invalid();
        DocumentReference q=collection("queues").document(id), t=collection("tokens").document(token);
        return write(db.<Void>runTransaction(tx->{session(u);DocumentSnapshot qs=tx.get(q),ts=tx.get(t);
            if(!scope(qs,org,sid)||!scope(ts,org,sid)||!id.equals(qs.getString("queueId"))||!token.equals(ts.getString("tokenId"))||!id.equals(ts.getString("queueId"))||!("ONLINE".equals(ts.getString("source"))||("WALK_IN".equals(ts.getString("source"))&&ts.get("userId")==null&&ts.get("vehicleId")==null))||ts.get("counterId")!=null||ts.get("appointmentId")!=null||!QueueOperatorPolicy.processing(qs.getString("status"))||!QueueOperatorPolicy.canMove(ts.getString("status"),next))throw reject("Token or queue state changed");
            String customer=ts.getString("userId"),vehicle=ts.getString("vehicleId"),lane=qs.getString("processingTokenId");
            boolean guest="WALK_IN".equals(ts.getString("source"));
            if(!guest&&!validIds(customer,vehicle))throw reject("Invalid token owner or vehicle");
            long waiting=count(qs,"waitingCount"),completed=count(qs,"completedCount"),started=count(qs,"currentServingNumber"),sequence=count(ts,"sequenceNumber");
            if(sequence<1||sequence>count(qs,"lastIssuedNumber"))throw reject("Invalid sequence");
            String timeField;Object now=FieldValue.serverTimestamp();DocumentSnapshot service=null;
            switch(next){
                case "CALLED": if(lane!=null||waiting<1)throw reject("Another token is processing or queue changed");lane=token;waiting--;timeField="calledAt";break;
                case "SERVING": if(!token.equals(lane))throw reject("Token not in processing lane");started=sequence;timeField="serviceStartedAt";break;
                case "COMPLETED": if(!token.equals(lane)||ts.getTimestamp("serviceStartedAt")==null)throw reject("Token not serving");service=tx.get(collection("services").document(sid));if(!scope(service,org,sid)||service.getString("name")==null)throw reject("Service unavailable");lane=null;completed++;timeField="completedAt";break;
                case "NO_SHOW": if(!token.equals(lane))throw reject("Token not called");lane=null;timeField="cancelledAt";break;
                case "CANCELLED": if(waiting<1)throw reject("Queue changed");waiting--;timeField="cancelledAt";break;
                default: throw reject("Invalid transition");
            }
            tx.update(q,map("processingTokenId",lane,"waitingCount",waiting,"completedCount",completed,"currentServingNumber",started,"mutationTokenId",token,"updatedAt",now));
            tx.update(t,map("status",next,timeField,now));
            if(!guest&&QueueOperatorPolicy.terminal(next))tx.delete(q.collection("active_tokens").document(customer));
            if(!guest&&"COMPLETED".equals(next))tx.set(collection("service_records").document(token),map("recordId",token,"userId",customer,"vehicleId",vehicle,"organizationId",org,"serviceId",sid,"tokenId",token,"appointmentId",null,"staffId",u,"counterId",null,"serviceName",service.getString("name"),"serviceNotes",notes,"odometerKm",null,"startedAt",ts.getTimestamp("serviceStartedAt"),"completedAt",now,"createdAt",now));
            return null;
        }),u);
    }
}
