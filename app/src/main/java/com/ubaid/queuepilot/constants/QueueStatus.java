
package com.ubaid.queuepilot.constants;

public final class QueueStatus {

    private QueueStatus() {
    }

    public static final String OPEN = "OPEN";
    public static final String PAUSED = "PAUSED";
    public static final String CLOSED = "CLOSED";

    public static boolean isValid(String status) {
        return OPEN.equals(status)
                || PAUSED.equals(status)
                || CLOSED.equals(status);
    }

    public static boolean isOpen(String status) {
        return OPEN.equals(status);
    }

    public static boolean canAcceptTokens(String status) {
        return OPEN.equals(status);
    }
}
