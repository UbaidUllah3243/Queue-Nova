package com.ubaid.queuepilot.ai;

import java.util.*;

/**
 * Pure-Java QueueNova knowledge base, role-aware intent guide, and offline/FAQ answer engine.
 * Covers all 40 V19 intents across Customer, Staff, and Admin workspaces without fabricating
 * live account data or bypassing user-confirmed forms.
 */
public final class NovaKnowledge {

    public static final class TopicAnswer {
        public final String message;
        public final String destination;

        TopicAnswer(String message, String destination) {
            this.message = message;
            this.destination = destination;
        }
    }

    private NovaKnowledge() {}

    public static String welcomeMessage(String role) {
        if ("ADMIN".equals(role)) {
            return "Hi! I'm Nova AI, your QueueNova Admin assistant. Ask me about today's queues, appointments, service catalog, bays, team memberships, analytics, customer feedback, or service records.";
        }
        if ("STAFF".equals(role)) {
            return "Hi! I'm Nova AI, your QueueNova Staff assistant. Ask me about your assigned service bays, today's queue status, upcoming appointments, walk-ins, QR pass scanning, or workspace tools.";
        }
        return "Hi! I'm Nova AI, your personal QueueNova automotive assistant. Ask me about services, prices, queue status, wait position, appointments, your garage, service history, QR passes, or account settings.";
    }

    public static String helpMessage(String role) {
        if ("ADMIN".equals(role)) {
            return "Here is what I can help with in your Admin workspace:\n"
                    + "• Queues & Operations — check today's open queues, waiting counts, and walk-in guidance\n"
                    + "• Service Bays — inspect active/available bays and bay configuration\n"
                    + "• Services & Catalog — list organization services, prices, durations, and vehicle compatibility\n"
                    + "• Visits & Records — summarize appointments, completed service records, and customer feedback\n"
                    + "• Team & Analytics — jump directly to Team Management, Business Analytics, Activity Log, or Account settings";
        }
        if ("STAFF".equals(role)) {
            return "Here is what I can help with in your Staff workspace:\n"
                    + "• Assigned Bays — view your assigned and available service bays\n"
                    + "• Today's Queues — check open/paused queues, waiting counts, and walk-in registration steps\n"
                    + "• Visits & QR Passes — check upcoming appointments and scan customer QR passes\n"
                    + "• Services — view prices, durations, and vehicle types for workshop services\n"
                    + "• Account & Alerts — check your profile details and notifications";
        }
        return "Here is what I can help with in QueueNova:\n"
                + "• Live Queue & Tokens — check token status, vehicles ahead, QR pass, or how to join/cancel a queue\n"
                + "• Appointments — view upcoming visits, check hourly slots, book, reschedule, or cancel\n"
                + "• Services & Centers — search services, PKR pricing, estimated duration, walk-in support, addresses, and phone numbers\n"
                + "• My Garage & History — list registered vehicles, manage vehicles, view completed service records, and rate services\n"
                + "• Account & Alerts — check profile details, notifications, reminders, and password reset";
    }

    /** Human-readable label for any of the 40 V19 intents. */
    public static String friendlyIntent(String intent) {
        if (intent == null) return "";
        switch (intent) {
            case "ACCOUNT_PROFILE": return "Account profile";
            case "APPOINTMENT_HISTORY": return "Appointment history";
            case "APPOINTMENT_STATUS": return "Appointment status";
            case "BAY_ASSIGNMENT": return "Bay assignment";
            case "BAY_AVAILABILITY": return "Bay availability";
            case "BOOK_APPOINTMENT": return "Book appointment";
            case "CANCEL_APPOINTMENT": return "Cancel appointment";
            case "CANCEL_TOKEN": return "Cancel token";
            case "CENTER_ADDRESS": return "Center address";
            case "CENTER_CONTACT": return "Center contact";
            case "CENTER_LIST": return "Service centers";
            case "EDIT_VEHICLE": return "Edit vehicle";
            case "GOODBYE": return "Goodbye";
            case "GREETING": return "Greeting";
            case "HELP": return "Help";
            case "JOIN_QUEUE": return "Join queue";
            case "NOTIFICATIONS": return "Notifications";
            case "OPENING_HOURS": return "Opening hours";
            case "OUT_OF_DOMAIN": return "Outside QueueNova scope";
            case "PASSWORD_RESET": return "Password reset";
            case "QR_PASS": return "QR pass";
            case "QUEUE_POSITION": return "Queue position";
            case "REGISTER_VEHICLE": return "Register vehicle";
            case "REMINDER_SETTINGS": return "Reminder settings";
            case "REMOVE_VEHICLE": return "Remove vehicle";
            case "RESCHEDULE_APPOINTMENT": return "Reschedule appointment";
            case "SERVICE_COMPATIBILITY": return "Vehicle compatibility";
            case "SERVICE_DURATION": return "Service duration";
            case "SERVICE_HISTORY": return "Service history";
            case "SERVICE_LIST": return "Available services";
            case "SERVICE_PRICE": return "Service prices";
            case "SERVICE_STATUS": return "Service status";
            case "SLOT_AVAILABILITY": return "Available slots";
            case "SUPPORT": return "Center support";
            case "THANKS": return "Thanks";
            case "TOKEN_HISTORY": return "Token history";
            case "TOKEN_STATUS": return "Token status";
            case "VIEW_VEHICLES": return "Registered vehicles";
            case "WAITING_TIME": return "Waiting time";
            case "WALK_IN": return "Walk-in services";
            default: return NovaDialogue.label(intent);
        }
    }

    /** Human-readable label for a workspace navigation destination key. */
    public static String destinationLabel(String destination) {
        if (destination == null) return "Workspace";
        switch (destination) {
            case "SERVICES": return "Services";
            case "BOOKINGS": return "Bookings";
            case "VEHICLES": return "My Garage";
            case "HISTORY": return "Service History";
            case "NOTIFICATIONS": return "Notifications";
            case "ACCOUNT": return "Account";
            case "BAYS": return "Service Bays";
            case "QUEUES": return "Queues";
            case "VISITS": return "Appointments";
            case "OPERATIONS": return "Operations";
            case "ANALYTICS": return "Analytics";
            case "TEAM": return "Team Management";
            case "RECORDS": return "Service Records";
            case "FEEDBACK": return "Customer Feedback";
            case "AUDIT": return "Activity Log";
            case "HOME": return "Home";
            default: return NovaDialogue.label(destination);
        }
    }

    /** Role-aware workspace navigation target for every V19 intent. */
    public static String destinationFor(String intent, String role) {
        if (intent == null) return null;
        boolean admin = "ADMIN".equals(role);
        boolean staff = "STAFF".equals(role);
        if (admin || staff) {
            switch (intent) {
                case "BAY_ASSIGNMENT":
                case "BAY_AVAILABILITY": return "BAYS";
                case "NOTIFICATIONS": return "NOTIFICATIONS";
                case "ACCOUNT_PROFILE":
                case "PASSWORD_RESET":
                case "REMINDER_SETTINGS": return "ACCOUNT";
                case "SERVICE_LIST":
                case "SERVICE_PRICE":
                case "SERVICE_DURATION":
                case "SERVICE_COMPATIBILITY":
                case "WALK_IN":
                case "OPENING_HOURS":
                case "CENTER_LIST":
                case "CENTER_ADDRESS":
                case "CENTER_CONTACT":
                case "SUPPORT": return admin ? "SERVICES" : "HOME";
                case "TOKEN_STATUS":
                case "SERVICE_STATUS":
                case "TOKEN_HISTORY":
                case "QUEUE_POSITION":
                case "WAITING_TIME":
                case "JOIN_QUEUE":
                case "CANCEL_TOKEN":
                case "QR_PASS": return "QUEUES";
                case "APPOINTMENT_STATUS":
                case "APPOINTMENT_HISTORY":
                case "SLOT_AVAILABILITY":
                case "BOOK_APPOINTMENT":
                case "CANCEL_APPOINTMENT":
                case "RESCHEDULE_APPOINTMENT": return "VISITS";
                case "SERVICE_HISTORY": return admin ? "RECORDS" : "QUEUES";
                case "VIEW_VEHICLES":
                case "REGISTER_VEHICLE":
                case "EDIT_VEHICLE":
                case "REMOVE_VEHICLE": return admin ? "OPERATIONS" : "QUEUES";
                default: return null;
            }
        }
        switch (intent) {
            case "SERVICE_LIST":
            case "SERVICE_PRICE":
            case "SERVICE_DURATION":
            case "SERVICE_COMPATIBILITY":
            case "WALK_IN":
            case "JOIN_QUEUE":
            case "BOOK_APPOINTMENT":
            case "SLOT_AVAILABILITY":
            case "OPENING_HOURS":
            case "CENTER_LIST":
            case "CENTER_ADDRESS":
            case "CENTER_CONTACT":
            case "SUPPORT": return "SERVICES";
            case "TOKEN_STATUS":
            case "SERVICE_STATUS":
            case "TOKEN_HISTORY":
            case "QUEUE_POSITION":
            case "WAITING_TIME":
            case "APPOINTMENT_STATUS":
            case "APPOINTMENT_HISTORY":
            case "CANCEL_TOKEN":
            case "CANCEL_APPOINTMENT":
            case "RESCHEDULE_APPOINTMENT":
            case "QR_PASS":
            case "BAY_ASSIGNMENT":
            case "BAY_AVAILABILITY": return "BOOKINGS";
            case "VIEW_VEHICLES":
            case "REGISTER_VEHICLE":
            case "EDIT_VEHICLE":
            case "REMOVE_VEHICLE": return "VEHICLES";
            case "SERVICE_HISTORY": return "HISTORY";
            case "NOTIFICATIONS": return "NOTIFICATIONS";
            case "ACCOUNT_PROFILE":
            case "PASSWORD_RESET":
            case "REMINDER_SETTINGS": return "ACCOUNT";
            default: return null;
        }
    }

    /** Complete, accurate explanation for every single one of the 40 V19 intents. */
    public static String explainIntent(String intent, String role) {
        if (intent == null) {
            return "Ask about any QueueNova service, queue, appointment, vehicle, bay, or account setting.";
        }
        boolean operator = "STAFF".equals(role) || "ADMIN".equals(role);
        switch (intent) {
            case "ACCOUNT_PROFILE":
                return "Your Account screen displays your verified name, email, phone number, and workspace role, and lets you update your contact information or switch workspace.";
            case "APPOINTMENT_HISTORY":
                return operator
                        ? "Open Appointments to inspect recorded confirmed, checked-in, completed, and no-show visits for your center."
                        : "Open Bookings and switch to the Appointments tab to view your past and upcoming scheduled visits.";
            case "APPOINTMENT_STATUS":
                return operator
                        ? "Open Appointments to see confirmed and checked-in visits, scan customer passes, or complete visits."
                        : "Open Bookings -> Appointments to verify whether your visit is Confirmed, Checked In, Completed, or Cancelled.";
            case "BAY_ASSIGNMENT":
                return operator
                        ? "Open Service Bays to see which bays are assigned to you or other staff members, along with active token reservations."
                        : "A service bay is assigned automatically when workshop staff call or start your token. Check your active booking card or ask reception.";
            case "BAY_AVAILABILITY":
                return operator
                        ? "Open Service Bays to view which bays are Available, Occupied, or Unavailable in real time."
                        : "Bay availability is managed live by workshop operators and reflected through open queues and published appointment slots.";
            case "BOOK_APPOINTMENT":
                return "Open Services, pick a workshop and an appointment-enabled service (up to 60 minutes), select your compatible vehicle, choose an available 1-hour slot, and confirm.";
            case "CANCEL_APPOINTMENT":
                return "Open Bookings -> Appointments, tap a Confirmed future visit, choose Manage appointment -> Cancel appointment, and confirm. The slot is released immediately.";
            case "CANCEL_TOKEN":
                return "Open Bookings -> Queue tokens, tap your active waiting token to open Track token, and confirm cancellation there.";
            case "CENTER_ADDRESS":
                return "Service center addresses are published on every center card inside the Services tab.";
            case "CENTER_CONTACT":
                return "Workshop phone numbers are published on each service center card inside the Services tab.";
            case "CENTER_LIST":
                return "Open Services to browse all active automotive service centers, filter by name or area, and explore their catalog.";
            case "EDIT_VEHICLE":
                return "Open My Garage, select an active vehicle, tap Edit vehicle, update the details (manufacturer, model, year, color, fuel, type), and save.";
            case "GOODBYE":
                return "You can return to Nova AI anytime — your session stays available until you clear chat or sign out.";
            case "GREETING":
                return welcomeMessage(role);
            case "HELP":
                return helpMessage(role);
            case "JOIN_QUEUE":
                return operator
                        ? "Open an OPEN queue for today in Queues and tap Register walk-in to issue a guest token for a compatible vehicle."
                        : "Open Services, choose a workshop and walk-in service, pick your registered vehicle, and confirm to receive a live queue token.";
            case "NOTIFICATIONS":
                return "Open Notifications (bell icon in the top bar) to view unread service updates, filter messages, and toggle local reminder alerts.";
            case "OPENING_HOURS":
                return "Exact opening hours vary by service center and are reflected in each center's published hourly appointment slots and open daily queues. Check Services or contact the center directly.";
            case "OUT_OF_DOMAIN":
                return "I focus exclusively on QueueNova automotive service workflows — queues, appointments, services, vehicles, bays, and account settings.";
            case "PASSWORD_RESET":
                return "Open Account -> Password management to request a secure password reset email sent directly to your registered address.";
            case "QR_PASS":
                return operator
                        ? "Open Queues or Appointments and tap Scan QR to verify a customer's Token (T) or Appointment (A) pass against live server status."
                        : "Open Bookings and tap QR pass / Show QR on any active token or confirmed appointment to display your scannable pass for reception.";
            case "QUEUE_POSITION":
                return operator
                        ? "Open Queues to inspect every waiting, called, and serving token in FIFO order."
                        : "Open Home or Bookings -> Track token to see your live status and the upper bound on earlier waiting vehicles.";
            case "REGISTER_VEHICLE":
                return "Open My Garage (from More or Home -> Garage), tap Add vehicle, enter registration number, make, model, vehicle type (Car, Motorcycle, SUV, Van, Pickup, Other), fuel type, year, and color, then save.";
            case "REMINDER_SETTINGS":
                return "Open Notifications to toggle Service Alerts on or off and grant Android notification permission if needed.";
            case "REMOVE_VEHICLE":
                return "QueueNova preserves vehicle service history by archiving vehicles instead of hard-deleting them. Open My Garage -> More -> Archive vehicle (and you can reactivate anytime).";
            case "RESCHEDULE_APPOINTMENT":
                return "Open Bookings -> Appointments, tap a Confirmed future visit, choose Reschedule appointment, pick a new available hourly slot, and confirm.";
            case "SERVICE_COMPATIBILITY":
                return "Every service lists its supported vehicle types (Car, Motorcycle, SUV, Van, Pickup, Other). Open Services to compare compatibility against your registered vehicles.";
            case "SERVICE_DURATION":
                return "Estimated duration in minutes is displayed on each service card. Services up to 60 minutes can support hourly online appointments; longer jobs use walk-in queues.";
            case "SERVICE_HISTORY":
                return "ADMIN".equals(role)
                        ? "Open Operations -> Service history to view all completed service records with odometer readings and technician notes."
                        : "STAFF".equals(role)
                        ? "A permanent service record (with optional odometer km and service notes) is recorded atomically whenever you complete a token or checked-in appointment."
                        : "Open Service History (from Home -> History or More), choose one of your vehicles, browse completed jobs, and rate any service.";
            case "SERVICE_LIST":
                return "Open Services to browse active services by category, filter by Join queue or Book visit, and check PKR prices, durations, and vehicle compatibility.";
            case "SERVICE_PRICE":
                return "Published PKR prices are highlighted on each service card inside the Services tab.";
            case "SERVICE_STATUS":
                return "Service progress follows four stages: Waiting -> Called -> Serving -> Completed. Track live progress from Home or Bookings.";
            case "SLOT_AVAILABILITY":
                return "Published 1-hour appointment slots are shown live when you choose an appointment-enabled service and compatible vehicle in Services -> Book visit.";
            case "SUPPORT":
                return "Contact your service center using the phone number listed in Services, or revalidate your session from Account -> Account access.";
            case "THANKS":
                return "Always happy to help with QueueNova!";
            case "TOKEN_HISTORY":
                return operator
                        ? "Open Queues and choose a service date to inspect tokens issued on that day."
                        : "Open Bookings -> Queue tokens to review your active and past queue tokens (up to the latest 50 records).";
            case "TOKEN_STATUS":
                return operator
                        ? "Open Queues to view today's OPEN/PAUSED queues, waiting counts, and individual token states."
                        : "Open Home or Bookings to check whether your token is Waiting, Called, Serving, Completed, or Cancelled.";
            case "VIEW_VEHICLES":
                return "Open My Garage (Home -> Garage or More -> My garage) to view all active and archived vehicles, search by plate/model, or check each vehicle's history.";
            case "WAITING_TIME":
                return "QueueNova never fabricates wait times. Your Home card and Track token screen show an honest upper bound of earlier waiting vehicles and live queue progress as bays advance.";
            case "WALK_IN":
                return "Walk-in services let you join today's live queue without a prior appointment. Filter Services by Join queue to see every walk-in-enabled service.";
            default:
                return "Open the relevant workspace screen to view verified records or confirm changes.";
        }
    }

    /** Helpful, honest fallback when a live Firestore read cannot complete (offline or unreachable). */
    public static String offlineGuide(String intent, String role, Map<String, Object> entities) {
        StringBuilder sb = new StringBuilder();
        sb.append("I couldn't reach live records right now, so I can't verify real-time account data.\n\n");
        sb.append(explainIntent(intent, role));
        if (entities != null && !entities.isEmpty()) {
            Object services = entities.get("service_candidates");
            if (services instanceof List<?> && !((List<?>) services).isEmpty()) {
                sb.append("\nNoted service topic: ").append(services);
            }
        }
        return sb.toString();
    }

    /**
     * Direct local answers for general QueueNova product, workflow, and feature questions
     * when the V19 classifier does not yield a confident single intent.
     * Returns null for out-of-domain or genuinely ambiguous requests so V19 safety guards remain intact.
     */
    public static TopicAnswer answerTopicQuestion(String rawText, String role) {
        String s = NovaDialogue.normalize(rawText);
        if (s.isEmpty()) return null;

        boolean admin = "ADMIN".equals(role);
        boolean staff = "STAFF".equals(role);

        // Identity / capability questions
        if (matches(s, "\\b(?:who are you|what are you|your name|what is nova|about nova|what can you do|how can you help|capabilities|features)\\b")) {
            return new TopicAnswer(helpMessage(role), null);
        }

        // Feedback / rating / review
        if (matches(s, "\\b(?:rate|rating|review|reviews|feedback|stars?)\\b")) {
            if (admin) {
                return new TopicAnswer(
                        "Customer ratings (1 to 5 stars) and comments are linked to completed service records. Open Customer Feedback to review all submitted ratings for your center.",
                        "FEEDBACK");
            }
            if (staff) {
                return new TopicAnswer(
                        "Customers can rate completed services (1 to 5 stars plus an optional comment) directly from their Vehicle Service History after a job is marked Completed.",
                        "QUEUES");
            }
            return new TopicAnswer(
                    "To rate a completed service, open Service History (Home -> History or More -> Service history), pick your vehicle, and tap Rate service on any completed job to submit a 1–5 star rating and optional comment.",
                    "HISTORY");
        }

        // Appearance / dark mode / theme
        if (matches(s, "\\b(?:dark mode|light mode|theme|appearance|night mode|midnight)\\b")) {
            return new TopicAnswer(
                    "You can switch between Midnight Nova (Dark), Nova Light, and System default anytime from Account -> Appearance"
                            + (staff || admin ? " or the sun/moon button in the top bar." : "."),
                    "ACCOUNT");
        }

        // Analytics / reports / metrics (Admin)
        if (matches(s, "\\b(?:analytics|report|reports|metrics|statistics|performance|kpi|dashboard stats)\\b")) {
            if (admin) {
                return new TopicAnswer(
                        "Open Analytics from the bottom navigation bar to view Today, Last 7 days, or Last 30 days reports across Overview, Queues, Visits, and Performance.",
                        "ANALYTICS");
            }
            return new TopicAnswer(
                    "Business analytics and performance reports are available in the Administrator workspace.",
                    null);
        }

        // Team / staff management (Admin)
        if (matches(s, "\\b(?:team|staff member|memberships?|assign staff|manage staff|employees?)\\b")) {
            if (admin) {
                return new TopicAnswer(
                        "Open Team Management (from More -> Team management) to view active staff memberships and assign or unassign services for each staff member.",
                        "TEAM");
            }
            return new TopicAnswer(
                    "Staff memberships and service assignments are managed by your workshop administrator.",
                    staff ? "ACCOUNT" : null);
        }

        // Audit / activity log (Admin)
        if (matches(s, "\\b(?:audit|activity log|logs|history log)\\b")) {
            if (admin) {
                return new TopicAnswer(
                        "Open Operations -> Activity log to review recent operational entries for your service center.",
                        "AUDIT");
            }
            return new TopicAnswer(
                    "Operational activity logs are restricted to authorized workshop administrators.",
                    null);
        }

        // Vehicle types supported
        if (matches(s, "\\b(?:vehicle types?|what vehicles|which vehicles|supported vehicles|car motorcycle suv van pickup)\\b")) {
            return new TopicAnswer(
                    "QueueNova supports six vehicle types: Car, Motorcycle, SUV, Van, Pickup, and Other. Each service specifies which of these vehicle types it accepts.",
                    admin ? "SERVICES" : (staff ? "HOME" : "SERVICES"));
        }

        // Odometer / job completion workflow
        if (matches(s, "\\b(?:odometer|mileage|km|complete job|complete service|finish job|service notes|call next|no show|pause queue|close queue)\\b")) {
            if (staff || admin) {
                return new TopicAnswer(
                        "In Queues, open a service queue to Call next, Start service, Complete (with optional 0–10,000,000 km odometer and up to 1,000-char notes), mark No-show, Pause, or Close the queue. Completing a job creates its linked service record atomically.",
                        "QUEUES");
            }
            return new TopicAnswer(
                    "When workshop staff complete your token or checked-in appointment, they can record your odometer reading (km) and service notes, which appear permanently in your Vehicle Service History.",
                    "HISTORY");
        }

        // Switch workspace / sign out / logout
        if (matches(s, "\\b(?:sign out|logout|log out|switch workspace|switch account|change account)\\b")) {
            return new TopicAnswer(
                    "Open Account -> Workspace & session to Sign out or Switch workspace. Signing out clears your local session, private cached alerts, and Nova AI conversation.",
                    "ACCOUNT");
        }

        // Email verification / onboarding
        if (matches(s, "\\b(?:verify email|email verification|verification link|resend email)\\b")) {
            return new TopicAnswer(
                    "New accounts must verify their email address before entering a workspace. Use the verification screen to resend the link or tap Check status once confirmed.",
                    "ACCOUNT");
        }

        // How QueueNova works (general)
        if (matches(s, "\\b(?:how does queuenova|how queuenova|how does this app|how to use|getting started|guide|tutorial)\\b")) {
            return new TopicAnswer(helpMessage(role), "HOME");
        }

        return null;
    }

    private static boolean matches(String normalized, String regex) {
        return java.util.regex.Pattern.compile(regex).matcher(normalized).find();
    }
}
