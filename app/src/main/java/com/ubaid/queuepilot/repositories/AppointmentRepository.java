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
        return read(collection("scheduled_visits").document(appointmentId), AppointmentModel.class, user);
    }
    public Task<RepositoryResult<List<AppointmentModel>>> listMyAppointments() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection("scheduled_visits").whereEqualTo("userId", user).orderBy("startTime", Query.Direction.DESCENDING), AppointmentModel.class, user);
    }
    public Task<RepositoryResult<List<AppointmentModel>>> listMyUpcomingAppointments() {
        String user = uid();
        if (user == null) return signedOut();
        return list(collection("scheduled_visits").whereEqualTo("userId", user)
                .whereEqualTo("status", "CONFIRMED")
                .whereGreaterThanOrEqualTo("startTime", com.google.firebase.Timestamp.now())
                .orderBy("startTime"), AppointmentModel.class, user);
    }
    public Task<RepositoryResult<List<AppointmentModel>>> listServiceAppointmentsForStaff(String organizationId, String serviceId) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(organizationId, serviceId)) return invalid();
        return list(collection("scheduled_visits").whereEqualTo("organizationId", organizationId).whereEqualTo("serviceId", serviceId).whereIn("status", java.util.Arrays.asList("CONFIRMED","CHECKED_IN","COMPLETED","NO_SHOW")).orderBy("startTime", Query.Direction.DESCENDING), AppointmentModel.class, user);
    }

    public Task<RepositoryResult<String>> getPass(String id) {
        String user=uid(); if(user==null)return signedOut(); if(!validIds(id))return invalid();
        return adapt(collection("scheduled_visits").document(id).get(com.google.firebase.firestore.Source.SERVER), snap -> {
            com.google.firebase.Timestamp stamp=snap.getTimestamp("updatedAt");
            if(!snap.exists()||!user.equals(snap.getString("userId"))||!"CONFIRMED".equals(snap.getString("status"))||stamp==null)
                return RepositoryResult.failure(RepositoryError.INVALID_DATA,"Confirmed booking unavailable.");
            return sessionResult(user,com.ubaid.queuepilot.utils.PassPolicy.appointmentReference(id,stamp.getSeconds(),stamp.getNanoseconds()));
        });
    }
    public Task<RepositoryResult<AppointmentModel>> resolvePass(String ref) {
        String user=uid(); if(user==null)return signedOut();
        if(!com.ubaid.queuepilot.utils.PassPolicy.valid("QN1:A:"+ref))return invalid();
        String id=ref.substring(0,ref.indexOf(':')); if(!validIds(id))return invalid();
        return adapt(collection("scheduled_visits").document(id).get(com.google.firebase.firestore.Source.SERVER), snap -> {
            com.google.firebase.Timestamp stamp=snap.getTimestamp("updatedAt");
            if(!snap.exists()||stamp==null||!"CONFIRMED".equals(snap.getString("status"))||!ref.equals(com.ubaid.queuepilot.utils.PassPolicy.appointmentReference(id,stamp.getSeconds(),stamp.getNanoseconds())))
                return RepositoryResult.failure(RepositoryError.INVALID_DATA,"Booking changed or pass expired.");
            return sessionResult(user,snap.toObject(AppointmentModel.class));
        });
    }
}
