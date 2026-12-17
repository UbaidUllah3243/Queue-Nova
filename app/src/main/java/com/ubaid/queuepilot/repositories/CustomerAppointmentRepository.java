package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import com.ubaid.queuepilot.models.*;
import java.util.*;

public final class CustomerAppointmentRepository extends CommandRepository {
    public Task<RepositoryResult<String>> book(String org,String service,String vehicle,AppointmentSlotModel slot,String notes) {
        return submit("book","org",org,"sid",service,"vehicle",vehicle,"slot",slot.getSlotId(),
                "offerRevision",slot.getRevision(),"notes",notes);
    }
    public Task<RepositoryResult<String>> reschedule(String org,String service,String vehicle,AppointmentSlotModel slot,
                                                    String notes,AppointmentModel previous) {
        return submit("reschedule","org",org,"sid",service,"vehicle",vehicle,"slot",slot.getSlotId(),
                "offerRevision",slot.getRevision(),"notes",notes,
                "record",previous.getAppointmentId(),"revision",previous.getRevision());
    }
    public Task<RepositoryResult<Void>> cancel(AppointmentModel visit) {
        return change("cancelVisit","record",visit.getAppointmentId(),"revision",visit.getRevision());
    }
}
