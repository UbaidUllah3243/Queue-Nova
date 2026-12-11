
package com.ubaid.queuepilot.constants;

public final class TokenStatus {

    private TokenStatus() {
    }

    public static final String WAITING = "WAITING";
    public static final String CALLED = "CALLED";
    public static final String SERVING = "SERVING";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";
    public static final String NO_SHOW = "NO_SHOW";

    public static boolean isValid(String status) {
        return isActive(status) || isTerminal(status);
    }

    public static boolean isActive(String status) {
        return WAITING.equals(status)
                || CALLED.equals(status)
                || SERVING.equals(status);
    }

    public static boolean isTerminal(String status) {
        return COMPLETED.equals(status)
                || CANCELLED.equals(status)
                || NO_SHOW.equals(status);
    }

    public static boolean canTransition(
            String currentStatus,
            String nextStatus) {

        if (WAITING.equals(currentStatus)) {
            return CALLED.equals(nextStatus)
                    || CANCELLED.equals(nextStatus);
        }

        if (CALLED.equals(currentStatus)) {
            return SERVING.equals(nextStatus)
                    || NO_SHOW.equals(nextStatus)
                    || CANCELLED.equals(nextStatus);
        }

        if (SERVING.equals(currentStatus)) {
            return COMPLETED.equals(nextStatus);
        }

        return false;
    }
}
