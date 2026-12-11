
package com.ubaid.queuepilot.constants;

public final class AppointmentStatus {

    private AppointmentStatus() {
    }

    public static final String CONFIRMED = "CONFIRMED";
    public static final String CHECKED_IN = "CHECKED_IN";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";
    public static final String RESCHEDULED = "RESCHEDULED";
    public static final String NO_SHOW = "NO_SHOW";

    public static boolean isValid(String status) {
        return isActive(status) || isTerminal(status);
    }

    public static boolean isActive(String status) {
        return CONFIRMED.equals(status)
                || CHECKED_IN.equals(status);
    }

    public static boolean isTerminal(String status) {
        return COMPLETED.equals(status)
                || CANCELLED.equals(status)
                || RESCHEDULED.equals(status)
                || NO_SHOW.equals(status);
    }

    public static boolean canCancel(String status) {
        return CONFIRMED.equals(status);
    }

    public static boolean canReschedule(String status) {
        return CONFIRMED.equals(status);
    }

    public static boolean canTransition(
            String currentStatus,
            String nextStatus) {

        if (CONFIRMED.equals(currentStatus)) {
            return CHECKED_IN.equals(nextStatus)
                    || CANCELLED.equals(nextStatus)
                    || RESCHEDULED.equals(nextStatus)
                    || NO_SHOW.equals(nextStatus);
        }

        if (CHECKED_IN.equals(currentStatus)) {
            return COMPLETED.equals(nextStatus)
                    || CANCELLED.equals(nextStatus);
        }

        return false;
    }
}
