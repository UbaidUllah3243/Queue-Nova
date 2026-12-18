package com.ubaid.queuepilot.utils;

/** Pure routing policy. Firestore rules, not this class, enforce access. */
public final class AccountAccessPolicy {
    private AccountAccessPolicy() {}
    public static boolean requestedRoleMatches(String requested,String actual) {
        return requested==null || (("CUSTOMER".equals(requested)||"STAFF".equals(requested)||"ADMIN".equals(requested))&&requested.equals(actual));
    }
    /** Check a saved trail against the newly verified identity before reading any filters. */
    public static boolean restores(String uid, String role, String org, String savedUid,
                                   String savedRole, String savedOrg) {
        if (uid == null || uid.isEmpty() || !uid.equals(savedUid) || role == null || !role.equals(savedRole))
            return false;
        if ("customer".equals(role)) return org == null && savedOrg == null;
        return ("staff".equals(role) || "admin".equals(role)) && org != null && !org.isEmpty() && org.equals(savedOrg);
    }

    public enum Route { CUSTOMER, ORGANIZATION, BLOCKED }
    public static Route route(String authUid, String profileUid, String role, String status) {
        if (authUid == null || authUid.isEmpty() || !authUid.equals(profileUid) || !"ACTIVE".equals(status)) return Route.BLOCKED;
        if ("CUSTOMER".equals(role)) return Route.CUSTOMER;
        if ("STAFF".equals(role) || "ADMIN".equals(role)) return Route.ORGANIZATION;
        return Route.BLOCKED;
    }
    public static boolean membershipAllowed(String uid, String org, String role,
            String memberUid, String memberOrg, String memberRole, Boolean active) {
        return uid != null && org != null && ("STAFF".equals(role) || "ADMIN".equals(role))
                && uid.equals(memberUid) && org.equals(memberOrg) && role.equals(memberRole)
                && Boolean.TRUE.equals(active);
    }
}
