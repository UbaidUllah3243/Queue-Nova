package com.ubaid.queuepilot.utils;

import java.text.SimpleDateFormat;
import java.util.*;

/** Display and scope checks only; Firestore rules enforce actual authorization. */
public final class StaffDashboardPolicy {
    private StaffDashboardPolicy() {}
    public static final int MAX_ASSIGNMENTS = 50;
    public static boolean assigned(List<String> ids, String id) {
        return validId(id) && ids != null && ids.contains(id);
    }
    public static boolean validId(String id) {
        return id != null && !id.isEmpty() && id.equals(id.trim()) && id.length() <= 500
                && !id.contains("/") && !".".equals(id) && !"..".equals(id)
                && !(id.startsWith("__") && id.endsWith("__"));
    }
    public static List<String> visibleAssignments(List<String> ids) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        if (ids != null) for (String id : ids) {
            if (validId(id)) result.add(id);
            if (result.size() == MAX_ASSIGNMENTS) break;
        }
        return new ArrayList<>(result);
    }
    public static boolean scopedService(String org, List<String> assigned, String serviceOrg, String serviceId) {
        return validId(org) && org.equals(serviceOrg) && assigned(assigned, serviceId);
    }
    public static boolean upcoming(String org, String service, String user, String actualOrg,
                                   String actualService, String assignee, String stored, long start, long now) {
        return validId(org) && org.equals(actualOrg) && validId(service) && service.equals(actualService)
                && validId(user) && user.equals(assignee)
                && CustomerDashboardPolicy.upcoming(
                    com.ubaid.queuepilot.domain.Decisions.visit(stored, start, now), start, now);
    }

    public static TimeZone zone(String id) {
        if (id == null || !Arrays.asList(TimeZone.getAvailableIDs()).contains(id)) return TimeZone.getTimeZone("Asia/Karachi");
        return TimeZone.getTimeZone(id);
    }
    public static String serviceDay(long now, String zoneId) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        fmt.setTimeZone(zone(zoneId)); return fmt.format(new Date(now));
    }
    public static String count(Long n) { return n == null || n < 0 ? "Unavailable" : n.toString(); }
    public static String name(String name) { return CustomerDashboardPolicy.text(name, "Staff member"); }
}
