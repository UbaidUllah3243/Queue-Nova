package com.ubaid.queuepilot.utils;

/** Presentation/scope guards. Authorization remains the responsibility of Firestore rules. */
public final class AdminDashboardPolicy {
    private AdminDashboardPolicy() { }
    public static boolean inScope(String org, String recordOrg) {
        return StaffDashboardPolicy.validId(org) && org.equals(recordOrg);
    }
    public static boolean memberVisible(String org, String recordOrg, String role, String user) {
        return inScope(org, recordOrg) && StaffDashboardPolicy.validId(user)
                && ("ADMIN".equals(role) || "STAFF".equals(role));
    }
    public static String loadedCount(int count) {
        if (count < 0 || count > 50) return "Unavailable";
        return count == 50 ? "50 loaded (limit reached)" : count + " loaded";
    }
    public static String rating(Long value) {
        return value != null && value >= 1 && value <= 5 ? value + "/5" : "Rating unavailable";
    }
}
