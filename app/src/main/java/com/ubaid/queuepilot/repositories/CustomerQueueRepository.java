package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.*;

public final class CustomerQueueRepository extends CommandRepository {
    public Task<RepositoryResult<String>> join(String queueId,String vehicleId) {
        if(!validIds(queueId,vehicleId)) return invalid();
        String[] parts=queueId.split("~");
        if(parts.length!=3) return invalid();
        return submit("join","org",parts[0],"sid",parts[1],"queue",queueId,"vehicle",vehicleId);
    }
    public Task<RepositoryResult<Void>> cancel(TokenModel token) {
        return change("cancelToken","org",token.getOrganizationId(),"sid",token.getServiceId(),
                "queue",token.getQueueId(),"record",token.getTokenId(),"revision",token.getRevision());
    }
}
