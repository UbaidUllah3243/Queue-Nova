
# QueueNova — Firestore Database Architecture

## Project Information

- Application: QueueNova
- Package: com.ubaid.queuepilot
- Schema Version: 1.1
- Primary Industry: Automobile Service Centers
- Initial Deployment: Single Pilot Organization
- Future Scope: Multi-Industry Platform
- Database: Cloud Firestore Standard Edition
- Authentication: Firebase Authentication
- Billing Plan: Spark
- Android Development: Native Java/XML
- AI Deployment: TensorFlow Lite

## 1. Architecture Strategy

QueueNova is designed as a scalable queue and
appointment management platform.

The initial implementation focuses exclusively on
automobile service centers.

Core platform collections remain industry-neutral.
Automotive-specific functionality is implemented
through separate vehicle and service record modules.

Future industries can reuse the authentication,
queue, appointment, notification, analytics and
AI infrastructure with additional domain modules.

## 2. User Roles

- CUSTOMER
- STAFF
- ADMIN

Customers manage their own vehicles, tokens,
appointments, service history and feedback.

Staff process queues, manage assigned service bays,
register walk-ins and complete vehicle services.

Administrators manage their authorized organization's
services, staff, counters, bookings and analytics.

Privileged roles must be assigned through authorized
provisioning. Self-registration cannot grant staff
or administrator privileges.

## 3. Schema Conventions

- Collection names use snake_case.
- Document fields use camelCase.
- User document IDs match Firebase Auth UIDs.
- Other IDs use generated or deterministic IDs.
- Related document IDs are stored as strings.
- Dates and times use Firestore timestamps.
- Server timestamps are used for operational events.
- Integer values are mapped to Java Long where needed.
- Prices are stored as integer minor currency units.
- Nullable fields must be explicitly supported.
- Historical records must retain valid references.

## 4. Users

Collection: users
Document ID: Firebase Authentication UID

Fields:

- uid: String
- fullName: String
- email: String
- phoneNumber: String
- role: String
- profileImageUrl: String
- accountStatus: String
- createdAt: Timestamp
- updatedAt: Timestamp

Account statuses:

- ACTIVE
- SUSPENDED

The profile role is not sufficient by itself
to authorize organization-level operations.

Passwords are never stored in Firestore.

## 5. Organizations

Collection: organizations

Fields:

- organizationId: String
- name: String
- industry: String
- category: String
- description: String
- address: String
- contactNumber: String
- logoUrl: String
- timeZone: String
- isActive: Boolean
- createdAt: Timestamp

Initial industry:

- AUTOMOTIVE

Initial organization timezone:

- Asia/Karachi

## 6. Memberships

Collection path:

organizations/{organizationId}/memberships/{uid}

Fields:

- userId: String
- organizationId: String
- role: String
- isActive: Boolean
- assignedServiceIds: Array<String>
- createdAt: Timestamp

Supported roles:

- STAFF
- ADMIN

Memberships control organization-level authorization.

Staff access is restricted to assigned services.
Administrators cannot manage unrelated organizations.

## 7. Vehicles

Collection: vehicles

Fields:

- vehicleId: String
- userId: String
- manufacturer: String
- model: String
- manufacturingYear: Integer
- registrationNumber: String
- vehicleType: String
- fuelType: String
- color: String
- isActive: Boolean
- createdAt: Timestamp
- updatedAt: Timestamp

Vehicle types:

- CAR
- MOTORCYCLE
- SUV
- VAN
- PICKUP
- OTHER

Fuel types:

- PETROL
- DIESEL
- HYBRID
- ELECTRIC
- CNG
- OTHER

Customers can register multiple vehicles.

Vehicle ownership cannot be changed through
ordinary customer updates.

Vehicles referenced by historical records
are deactivated instead of permanently deleted.

Vehicle profiles are private customer information.
Staff access must be limited to authorized
service operations.

## 8. Services

Collection: services

Fields:

- serviceId: String
- organizationId: String
- name: String
- description: String
- category: String
- estimatedDurationMinutes: Integer
- priceMinorUnits: Integer
- currencyCode: String
- supportedVehicleTypes: Array<String>
- maximumDailyTokens: Integer
- supportsAppointments: Boolean
- supportsWalkIns: Boolean
- isActive: Boolean
- createdAt: Timestamp
- updatedAt: Timestamp

Initial currency:

- PKR

Initial automotive services:

- Oil Change
- Vehicle Inspection
- General Maintenance
- Tyre Services
- AC Service
- Car Wash
- Battery Services
- Engine Diagnostics
- Brake Services

Services are configurable and not hardcoded
into the application.

Service prices are informational estimates,
not payment transactions.

## 9. Queues

Collection: queues

Fields:

- queueId: String
- organizationId: String
- serviceId: String
- serviceDate: String
- status: String
- lastIssuedNumber: Integer
- currentServingNumber: Integer
- waitingCount: Integer
- completedCount: Integer
- averageWaitMinutes: Double
- openedAt: Timestamp
- closedAt: Timestamp or null
- updatedAt: Timestamp

Queue statuses:

- OPEN
- PAUSED
- CLOSED

Queue IDs are deterministic per organization,
service and local service date.

Queue documents must not contain private
customer or vehicle registration information.

Waiting times are estimates, not guarantees.

## 10. Digital Tokens

Collection: tokens

Fields:

- tokenId: String
- tokenNumber: String
- sequenceNumber: Integer
- userId: String or null
- vehicleId: String or null
- vehicleLabel: String
- organizationId: String
- serviceId: String
- queueId: String
- counterId: String or null
- appointmentId: String or null
- source: String
- status: String
- createdAt: Timestamp
- calledAt: Timestamp or null
- serviceStartedAt: Timestamp or null
- completedAt: Timestamp or null
- cancelledAt: Timestamp or null

Token sources:

- ONLINE
- WALK_IN
- APPOINTMENT

Token statuses:

- WAITING
- CALLED
- SERVING
- COMPLETED
- CANCELLED
- NO_SHOW

Normal lifecycle:

WAITING -> CALLED -> SERVING -> COMPLETED

Alternative transitions require authorization
and must follow defined business rules.

Registered customer tokens reference a vehicle
belonging to the authenticated customer.

Unregistered walk-ins may have null userId
and vehicleId, with a minimal vehicle label.

Unregistered walk-ins are created by authorized
staff and are not publicly accessible.

## 11. Active Token Locks

Collection path:

queues/{queueId}/active_tokens/{uid}

Fields:

- userId: String
- tokenId: String
- vehicleId: String
- createdAt: Timestamp

Initially, one registered customer may hold only
one active token per queue.

The lock and token are created atomically.

The lock is released when the token reaches
an authorized terminal state.

Walk-in tokens require authorized staff handling
and duplicate checking.

## 12. Appointment Slots

Collection: appointment_slots

Fields:

- slotId: String
- organizationId: String
- serviceId: String
- counterId: String
- startTime: Timestamp
- endTime: Timestamp
- status: String
- appointmentId: String or null
- createdAt: Timestamp

Slot statuses:

- AVAILABLE
- RESERVED
- BLOCKED

Each slot supports one appointment.

Slots are generated for a specific service bay
using non-overlapping scheduling intervals.

The same bay must not have conflicting reservations.

Slot reservation and appointment creation
must occur in a single transaction.

## 13. Appointments

Collection: appointments

Fields:

- appointmentId: String
- userId: String
- vehicleId: String
- vehicleLabel: String
- organizationId: String
- serviceId: String
- slotId: String
- counterId: String
- startTime: Timestamp
- endTime: Timestamp
- status: String
- notes: String
- createdAt: Timestamp
- updatedAt: Timestamp

Appointment statuses:

- CONFIRMED
- CHECKED_IN
- COMPLETED
- CANCELLED
- RESCHEDULED
- NO_SHOW

Customers can book appointments only for
their own registered vehicles.

Check-in creates or retrieves one associated
queue token without duplicating the booking.

Rescheduling must atomically release the old
reservation and reserve the replacement slot.

## 14. Counters

Collection: counters

Automotive display name: Service Bays

Fields:

- counterId: String
- organizationId: String
- serviceId: String
- counterName: String
- counterType: String
- supportedVehicleTypes: Array<String>
- assignedStaffId: String or null
- currentTokenId: String or null
- status: String
- isActive: Boolean
- updatedAt: Timestamp

Counter types:

- SERVICE_BAY
- INSPECTION_BAY
- WASH_BAY
- RECEPTION
- OTHER

Counter statuses:

- AVAILABLE
- BUSY
- ON_BREAK
- CLOSED

One service bay can process one active service
token at a time.

For the initial implementation, each service bay
is assigned to one service at a time.

Bay reassignment must respect existing reservations.

## 15. Service Records

Collection: service_records

Document ID: Completed token ID

Fields:

- recordId: String
- userId: String
- vehicleId: String
- organizationId: String
- serviceId: String
- tokenId: String
- appointmentId: String or null
- staffId: String
- counterId: String
- serviceName: String
- serviceNotes: String
- odometerKm: Integer or null
- startedAt: Timestamp
- completedAt: Timestamp
- createdAt: Timestamp

A service record is created when authorized staff
complete a registered customer's vehicle service.

The completed token ID prevents duplicate
service records for the same token.

Unregistered walk-in history remains represented
by the completed operational token.

Customers may view their own service records
but cannot directly create or modify them.

## 16. Notifications

Collection: notifications

Fields:

- notificationId: String
- userId: String
- title: String
- message: String
- type: String
- referenceId: String
- isRead: Boolean
- createdAt: Timestamp

Notification events:

- TOKEN_CREATED
- TURN_APPROACHING
- TOKEN_CALLED
- APPOINTMENT_CONFIRMED
- APPOINTMENT_REMINDER
- APPOINTMENT_CANCELLED
- APPOINTMENT_RESCHEDULED
- SERVICE_COMPLETED

Notification creation must be authorized
and linked to valid operational events.

FCM delivery is conditional on secure sending
infrastructure being available.

## 17. Feedback

Collection: feedback

Fields:

- feedbackId: String
- userId: String
- organizationId: String
- serviceId: String
- referenceId: String
- rating: Integer
- comment: String
- createdAt: Timestamp

Rating range: 1 to 5

Feedback requires a completed service belonging
to the authenticated customer.

One feedback document is allowed per completed
service token.

## 18. Audit Logs

Collection: audit_logs

Fields:

- logId: String
- organizationId: String
- performedBy: String
- action: String
- entityType: String
- entityId: String
- createdAt: Timestamp

Audit records document authorized operational
activities for administrative review.

Client-generated operational logs are not
equivalent to trusted server-side security logs.

## 19. Security Requirements

- Deny database access by default.
- Require authentication for private data.
- Prevent role escalation.
- Validate organization memberships.
- Enforce customer data ownership.
- Restrict staff to assigned services.
- Validate document fields and data types.
- Validate allowed status transitions.
- Validate related atomic writes.
- Protect vehicle registration details.
- Prevent unauthorized historical record edits.
- Never store passwords in Firestore.
- Never embed service account credentials in Android.

Security rules must enforce authorization
independently of the Android user interface.

## 20. Transaction Requirements

Use Firestore transactions for:

- Unique queue number allocation.
- Active token lock creation.
- Digital token issuance.
- Appointment slot reservation.
- Appointment rescheduling.
- Appointment check-in.
- Staff token claims.
- Counter assignment.
- Service completion and history creation.
- Token and appointment cancellation.

Related database changes must succeed together
or fail together.

Transaction logic and security rules must be
tested for concurrent and unauthorized requests.

## 21. Offline Strategy

Supported:

- Previously cached service information.
- Cached vehicle profiles.
- Cached queue information.
- Cached appointment history.
- Cached service records.
- Local AI intent recognition.

Requires online confirmation:

- Token issuance.
- Appointment booking.
- Appointment cancellation.
- Appointment rescheduling.
- Staff queue processing.
- Service completion.

Cached information must be identified as
potentially outdated.

The application must not display unconfirmed
offline operations as successful bookings.

## 22. Nova AI Architecture

Nova AI will use a custom intent classification
model trained from scratch on an original,
student-created and reviewed dataset.

Training domain:

- Automotive services.
- Queue management.
- Appointment management.
- Vehicle profiles.
- Service history.
- Customer assistance.

Initial intent categories:

- GREETING
- HELP
- SERVICE_SEARCH
- SERVICE_PRICE
- SERVICE_DURATION
- JOIN_QUEUE
- QUEUE_STATUS
- WAIT_TIME
- TOKEN_NUMBER
- CANCEL_TOKEN
- BOOK_APPOINTMENT
- APPOINTMENT_STATUS
- AVAILABLE_SLOTS
- RESCHEDULE_APPOINTMENT
- CANCEL_APPOINTMENT
- SERVICE_HISTORY
- VEHICLE_LIST
- SERVICE_BAY
- NOTIFICATIONS
- FALLBACK

The model will be exported to TensorFlow Lite
and executed locally through native Java.

The conversation engine will retrieve authorized
Firestore records to personalize responses.

Booking and cancellation requests require
explicit user confirmation.

No pretrained model, Gemini integration or
paid AI API will be used.

Private customer data will not be used for
model training.

Nova AI is a service management assistant,
not a mechanical diagnosis system.

## 23. Multi-Industry Expansion

The core application supports:

- Generic organizations.
- Configurable services.
- Organization-scoped memberships.
- Generic queues.
- Generic appointments.
- Configurable service counters.
- Shared notifications.
- Shared analytics.
- Shared AI intent infrastructure.

Automotive-specific modules:

- Vehicle management.
- Vehicle-linked bookings.
- Vehicle service history.

Future industries may introduce their own
domain-specific entities, interfaces, validation
rules and AI training examples.

Additional industries are outside the current
implementation scope.

## 24. Implementation Status

- Primary industry selected.
- Database architecture designed.
- Java data models pending.
- Repository implementation pending.
- Firestore security rules pending.
- Firestore indexes pending.
- Connectivity and security testing pending.
- Automotive feature implementation pending.
- Custom AI training pending.
