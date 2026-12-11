
package com.ubaid.queuepilot.constants;

public final class FirestoreCollections {

    private FirestoreCollections() {
        // Prevent instantiation.
    }

    // Core platform collections
    public static final String USERS = "users";
    public static final String ORGANIZATIONS = "organizations";
    public static final String SERVICES = "services";
    public static final String QUEUES = "queues";
    public static final String TOKENS = "tokens";
    public static final String APPOINTMENTS = "appointments";
    public static final String APPOINTMENT_SLOTS = "appointment_slots";
    public static final String COUNTERS = "counters";
    public static final String NOTIFICATIONS = "notifications";
    public static final String FEEDBACK = "feedback";
    public static final String AUDIT_LOGS = "audit_logs";

    // Automotive-specific collections
    public static final String VEHICLES = "vehicles";
    public static final String SERVICE_RECORDS = "service_records";

    // Supporting subcollections
    public static final String MEMBERSHIPS = "memberships";
    public static final String ACTIVE_TOKENS = "active_tokens";
}
