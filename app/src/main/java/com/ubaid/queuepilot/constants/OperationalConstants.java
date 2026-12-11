
package com.ubaid.queuepilot.constants;

public final class OperationalConstants {

    private OperationalConstants() {
    }

    public static final class AccountStatus {

        private AccountStatus() {
        }

        public static final String ACTIVE = "ACTIVE";
        public static final String SUSPENDED = "SUSPENDED";

        public static boolean isValid(String status) {
            return ACTIVE.equals(status)
                    || SUSPENDED.equals(status);
        }
    }

    public static final class TokenSource {

        private TokenSource() {
        }

        public static final String ONLINE = "ONLINE";
        public static final String WALK_IN = "WALK_IN";
        public static final String APPOINTMENT = "APPOINTMENT";

        public static boolean isValid(String source) {
            return ONLINE.equals(source)
                    || WALK_IN.equals(source)
                    || APPOINTMENT.equals(source);
        }
    }

    public static final class SlotStatus {

        private SlotStatus() {
        }

        public static final String AVAILABLE = "AVAILABLE";
        public static final String RESERVED = "RESERVED";
        public static final String BLOCKED = "BLOCKED";

        public static boolean isValid(String status) {
            return AVAILABLE.equals(status)
                    || RESERVED.equals(status)
                    || BLOCKED.equals(status);
        }
    }

    public static final class CounterStatus {

        private CounterStatus() {
        }

        public static final String AVAILABLE = "AVAILABLE";
        public static final String BUSY = "BUSY";
        public static final String ON_BREAK = "ON_BREAK";
        public static final String CLOSED = "CLOSED";

        public static boolean isValid(String status) {
            return AVAILABLE.equals(status)
                    || BUSY.equals(status)
                    || ON_BREAK.equals(status)
                    || CLOSED.equals(status);
        }
    }

    public static final class NotificationType {

        private NotificationType() {
        }

        public static final String TOKEN_CREATED =
                "TOKEN_CREATED";

        public static final String TURN_APPROACHING =
                "TURN_APPROACHING";

        public static final String TOKEN_CALLED =
                "TOKEN_CALLED";

        public static final String APPOINTMENT_CONFIRMED =
                "APPOINTMENT_CONFIRMED";

        public static final String APPOINTMENT_REMINDER =
                "APPOINTMENT_REMINDER";

        public static final String APPOINTMENT_CANCELLED =
                "APPOINTMENT_CANCELLED";

        public static final String APPOINTMENT_RESCHEDULED =
                "APPOINTMENT_RESCHEDULED";

        public static final String SERVICE_COMPLETED =
                "SERVICE_COMPLETED";

        public static boolean isValid(String type) {
            return TOKEN_CREATED.equals(type)
                    || TURN_APPROACHING.equals(type)
                    || TOKEN_CALLED.equals(type)
                    || APPOINTMENT_CONFIRMED.equals(type)
                    || APPOINTMENT_REMINDER.equals(type)
                    || APPOINTMENT_CANCELLED.equals(type)
                    || APPOINTMENT_RESCHEDULED.equals(type)
                    || SERVICE_COMPLETED.equals(type);
        }
    }
}
