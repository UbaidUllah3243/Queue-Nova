package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.*;

public final class AppointmentOperationsRepository extends CommandRepository {
    public Task<RepositoryResult<List<AppointmentSlotModel>>> slots(String org,String sid,String bay) {
        if(!validIds(org,sid,bay))return invalid();
        return list(collection("availability").whereEqualTo("organizationId",org).whereEqualTo("serviceId",sid)
                .whereEqualTo("counterId",bay).whereGreaterThan("startTime",Timestamp.now()).orderBy("startTime"),
                AppointmentSlotModel.class,uid());
    }
    public Task<RepositoryResult<Void>> publish(String org,String sid,String bay,long start) {
        return change("publish","org",org,"sid",sid,"bay",bay,"start",start);
    }
    public Task<RepositoryResult<Void>> block(String org,String sid,AppointmentSlotModel slot,boolean block) {
        return change("block","org",org,"sid",sid,"record",slot.getSlotId(),"revision",slot.getRevision(),"block",block);
    }
    public Task<RepositoryResult<Void>> noShow(AppointmentModel visit) {return transition("missVisit",visit);}
    public Task<RepositoryResult<Void>> complete(AppointmentModel visit) {return transition("finishVisit",visit);}
    private Task<RepositoryResult<Void>> transition(String action,AppointmentModel visit) {
        return change(action,"org",visit.getOrganizationId(),"sid",visit.getServiceId(),
                "record",visit.getAppointmentId(),"revision",visit.getRevision());
    }
}
