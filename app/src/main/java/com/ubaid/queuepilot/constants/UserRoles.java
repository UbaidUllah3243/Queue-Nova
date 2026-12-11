
package com.ubaid.queuepilot.constants;

public final class UserRoles {

    private UserRoles() {
        // Prevent instantiation.
    }

    public static final String CUSTOMER = "CUSTOMER";
    public static final String STAFF = "STAFF";
    public static final String ADMIN = "ADMIN";

    public static boolean isValid(String role) {
        return CUSTOMER.equals(role)
                || STAFF.equals(role)
                || ADMIN.equals(role);
    }

    public static boolean isCustomer(String role) {
        return CUSTOMER.equals(role);
    }

    public static boolean isStaff(String role) {
        return STAFF.equals(role);
    }

    public static boolean isAdmin(String role) {
        return ADMIN.equals(role);
    }

    public static boolean isPrivileged(String role) {
        return STAFF.equals(role)
                || ADMIN.equals(role);
    }
}
