package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

public final class AppointmentRepository extends BaseRepository {
    public Task<RepositoryResult<AppointmentModel>> getAppointment(String appointmentId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(appointmentId)) return invalid();
        return read(collection("visits").document(appointmentId), AppointmentModel.class, user);
    }
    public Task<RepositoryResult<List<AppointmentModel>>> listMyAppointments() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection("visits").whereEqualTo("userId", user).orderBy("startTime", Query.Direction.DESCENDING), AppointmentModel.class, user);
    }
    public Task<RepositoryResult<List<AppointmentModel>>> listServiceAppointmentsForStaff(String organizationId, String serviceId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId)) return invalid();
        return list(collection("visits").whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereEqualTo("assignedStaffId", user).whereIn("status", java.util.Arrays.asList("CONFIRMED","CHECKED_IN","COMPLETED","NO_SHOW","CANCELLED")).orderBy("startTime", Query.Direction.DESCENDING), AppointmentModel.class, user);
    }
}
