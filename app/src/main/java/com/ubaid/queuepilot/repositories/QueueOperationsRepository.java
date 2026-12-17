package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.*;

public final class QueueOperationsRepository extends CommandRepository {
    public Task<RepositoryResult<Void>> openToday(String org,String sid) {
        return change("open","org",org,"sid",sid);
    }
    public Task<RepositoryResult<Void>> state(String org,String sid,String id,Long revision,String next) {
        return change("queueState","org",org,"sid",sid,"queue",id,"revision",revision,"next",next);
    }
    private Query scoped(String org,String sid,String q) {
        return collection("dispatch").whereEqualTo("organizationId",org).whereEqualTo("serviceId",sid)
                .whereEqualTo("queueId",q);
    }
    public Task<RepositoryResult<List<TokenModel>>> activeTokens(String org,String sid,String q) {
        String user=uid();
        if(user==null)return signedOut();
        if(!validIds(org,sid,q))return invalid();
        Query base=collection("tokens").whereEqualTo("organizationId",org).whereEqualTo("serviceId",sid)
                .whereEqualTo("queueId",q);
        Query waiting=scoped(org,sid,q);
        return list(waiting,TokenModel.class,user).onSuccessTask(first->{
            if(!first.isSuccess())return com.google.android.gms.tasks.Tasks.forResult(first);
            Query work=base.whereIn("status",Arrays.asList("CALLED","SERVING"));
            return operatorList(work,TokenModel.class,user,"assignedStaffId").continueWith(done->{
                RepositoryResult<List<TokenModel>> result=done.getResult();
                if(!result.isSuccess())return result;
                List<TokenModel> tokens=new ArrayList<>(result.getData());
                tokens.addAll(first.getData());
                tokens.sort(Comparator.comparingInt(t->com.ubaid.queuepilot.domain.Decisions.priority(
                        t.getStatus(),t.getArrivedAt()!=null,true,true)));
                return sessionResult(user,tokens);
            });
        });
    }
    public Task<RepositoryResult<List<TokenModel>>> nextWaiting(String org,String sid,String q) {
        String user=uid();
        if(user==null)return signedOut();
        if(!validIds(org,sid,q))return invalid();
        return adapt(scoped(org,sid,q)
                .limit(1).get(Source.SERVER),rows->sessionResult(user,rows.toObjects(TokenModel.class)));
    }
    public Task<RepositoryResult<Void>> move(String org,String sid,String id,TokenModel token,
                                              String next,String notes,String... bay) {
        String action;
        switch(next) {
            case "CALLED": action="call"; break;
            case "SERVING": action="start"; break;
            case "COMPLETED": action="finishToken"; break;
            case "CANCELLED": action="cancelToken"; break;
            case "NO_SHOW": action="noShowToken"; break;
            case "EXPIRED": action="expire"; break;
            default:return invalid();
        }
        return change(action,"org",org,"sid",sid,"queue",id,"record",token.getTokenId(),
                "revision",token.getRevision(),"notes",notes,"bay",bay.length==0?null:bay[0]);
    }
}
