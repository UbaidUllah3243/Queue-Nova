package com.ubaid.queuepilot.notifications;

/** Pure Java event selection. No personal data in notification content. */
public final class AlertPolicy {
    private AlertPolicy() {}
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
