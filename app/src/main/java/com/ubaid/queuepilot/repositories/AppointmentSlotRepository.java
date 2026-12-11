package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class AppointmentSlotRepository extends BaseRepository {
    public Task<RepositoryResult<AppointmentSlotModel>> getSlot(String slotId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(slotId)) return invalid();
        return read(collection(FirestoreCollections.APPOINTMENT_SLOTS).document(slotId), AppointmentSlotModel.class, user);
    }
    public Task<RepositoryResult<List<AppointmentSlotModel>>> listAvailableSlots(String organizationId, String serviceId, com.google.firebase.Timestamp from) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId) || from == null) return invalid();
        return list(collection(FirestoreCollections.APPOINTMENT_SLOTS).whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereEqualTo("status", "AVAILABLE").whereGreaterThanOrEqualTo("startTime", from).orderBy("startTime", Query.Direction.ASCENDING), AppointmentSlotModel.class, user);
    }

}
