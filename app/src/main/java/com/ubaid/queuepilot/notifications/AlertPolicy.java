package com.ubaid.queuepilot.notifications;

/** Pure Java event selection. No personal data in notification content. */
public final class AlertPolicy {
    private AlertPolicy() {}
    /** A malformed notification remains readable but cannot open another record. */
    public static boolean linked(String uid, String owner, String event, String notification, String type,
                                 String org, String record, String reference) {
        return uid != null && !uid.isEmpty() && uid.equals(owner)
                && notification != null && !notification.isEmpty()
                && (event == null || event.equals(notification))
                && ("TOKEN".equals(type) || "VISIT".equals(type))
                && org != null && !org.isEmpty() && record != null && !record.isEmpty()
                && record.equals(reference) && record.indexOf('/') < 0;
    }

    public static String token(String status, long completed, long now) {
        if ("CALLED".equals(status)) return "Your turn has been called";
        if ("SERVING".equals(status)) return "Service has started";
        if ("COMPLETED".equals(status) && completed > 0 && completed <= now && now-completed <= 86400000L) return "Service completed";
        return null;
    }
    public static String appointment(String status, long start, long now) {
        return "CONFIRMED".equals(status) && start > now && start-now <= 3600000L ? "Appointment within one hour" : null;
    }
}
