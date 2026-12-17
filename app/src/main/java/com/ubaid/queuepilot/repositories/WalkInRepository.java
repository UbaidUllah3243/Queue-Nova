package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.*;

public final class WalkInRepository extends CommandRepository {
    public Task<RepositoryResult<String>> issue(String org,String service,String queue,String type,String registration) {
        return submit("guest","org",org,"sid",service,"queue",queue,"type",type,"plate",registration);
    }
}
