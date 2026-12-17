package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.*;

public final class CatalogManagementRepository extends CommandRepository {
    public Task<RepositoryResult<Void>> updateOrganization(String org,Long revision,String name,String description,
                                                             String address,String contact) {
        return change("center","org",org,"revision",revision,"name",name,"description",description,
                "address",address,"contact",contact);
    }
    public Task<RepositoryResult<Void>> saveService(String org,String serviceId,Timestamp expectedUpdate,
            String name,String description,String category,Long price,Long duration,Long capacity,
            List<String> types,boolean appointments,boolean walkIns,boolean active) {
        return change("service","org",org,"record",serviceId,"updated",millis(expectedUpdate),"name",name,
                "description",description,"category",category,"price",price,"duration",duration,"capacity",capacity,
                "types",types,"book",appointments,"walk",walkIns,"active",active);
    }
}
