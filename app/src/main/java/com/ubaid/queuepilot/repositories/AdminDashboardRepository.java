package com.ubaid.queuepilot.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.Query;
import com.ubaid.queuepilot.constants.FirestoreCollections;
import com.ubaid.queuepilot.models.*;
import java.util.List;

/** Organization-scoped server reads. Firestore rules enforce authorization. */
public final class AdminDashboardRepository extends BaseRepository {
    private <T> Task<RepositoryResult<List<T>>> scoped(String collectionName, String org, Class<T> type) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(org)) return invalid();
        return list(collection(collectionName).whereEqualTo("organizationId", org), type, user);
    }
    public Task<RepositoryResult<List<MembershipModel>>> listMemberships(String org) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(org)) return invalid();
        return list(collection(FirestoreCollections.ORGANIZATIONS).document(org)
                .collection(FirestoreCollections.MEMBERSHIPS), MembershipModel.class, user);
    }
    public Task<RepositoryResult<List<QueueModel>>> listDailyQueues(String org, String day) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(org) || day == null || !day.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return invalid();
        return list(collection(FirestoreCollections.QUEUES).whereEqualTo("organizationId", org)
                .whereEqualTo("serviceDate", day), QueueModel.class, user);
    }
    public Task<RepositoryResult<List<AppointmentModel>>> listAppointments(String org) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(org)) return invalid();
        return list(collection("scheduled_visits").whereEqualTo("organizationId",org).whereIn("status",java.util.Arrays.asList("CONFIRMED","CHECKED_IN","COMPLETED","NO_SHOW")), AppointmentModel.class,user);
    }
    public Task<RepositoryResult<List<AppointmentModel>>> listConfirmedToday(String org) {
        String user = uid();
        if (user == null) return signedOut();
        if (!validIds(org)) return invalid();
        com.ubaid.queuepilot.analytics.AnalyticsReport.Window w =
                new com.ubaid.queuepilot.analytics.AnalyticsReport.Window(System.currentTimeMillis(), 1);
        return list(collection("scheduled_visits").whereEqualTo("organizationId", org)
                .whereEqualTo("status", "CONFIRMED")
                .whereGreaterThanOrEqualTo("startTime", new com.google.firebase.Timestamp(new java.util.Date(w.start)))
                .whereLessThan("startTime", new com.google.firebase.Timestamp(new java.util.Date(w.end)))
                .orderBy("startTime"), AppointmentModel.class, user);
    }
    public Task<RepositoryResult<List<CounterModel>>> listBays(String org) {
        return scoped(FirestoreCollections.COUNTERS, org, CounterModel.class);
    }
    public Task<RepositoryResult<List<FeedbackModel>>> listFeedback(String org) {
        return scoped(FirestoreCollections.FEEDBACK, org, FeedbackModel.class);
    }
    public Task<RepositoryResult<List<ServiceRecordModel>>> listServiceRecords(String org) {
        return scoped(FirestoreCollections.SERVICE_RECORDS, org, ServiceRecordModel.class);
    }
}
