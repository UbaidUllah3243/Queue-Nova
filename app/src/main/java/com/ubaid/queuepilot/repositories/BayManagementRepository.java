package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.*;

public final class BayManagementRepository extends CommandRepository {
    public Task<RepositoryResult<Void>> save(String org,String sid,String id,Timestamp version,
                                               String name,String staff,boolean active) {
        return change("bay","org",org,"sid",sid,"record",id,"updated",millis(version),
                "name",name,"staff",staff,"active",active);
    }
    public Task<RepositoryResult<Void>> repair(CounterModel bay,String reason) {
        return change("repair","org",bay.getOrganizationId(),"record",bay.getCounterId(),
                "revision",bay.getRevision(),"reason",reason);
    }
    public Task<RepositoryResult<Void>> link(String org, String account, List<String> services, boolean active) {
        return change("membership", "org", org, "record", account, "revision", 0L,
                "services", services, "active", active);
    }
    public Task<RepositoryResult<Void>> assign(MembershipModel member,List<String> services,boolean active) {
        return change("membership","org",member.getOrganizationId(),"record",member.getUserId(),
                "revision",member.getRevision(),"services",services,"active",active);
    }
}
