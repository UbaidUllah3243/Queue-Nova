
# QueueNova — Firestore Database Architecture

Schema Version: 1.0
Database: Cloud Firestore Standard Edition
Authentication: Firebase Authentication
Application: Native Android Java/XML
Environment: Firebase Spark Plan

## User Roles

- CUSTOMER
- STAFF
- ADMIN

## Primary Collections

- users
- organizations
- services
- queues
- tokens
- appointment_slots
- appointments
- counters
- notifications
- feedback
- audit_logs

## Supporting Subcollections

- organizations/{organizationId}/memberships/{uid}
- queues/{queueId}/active_tokens/{uid}

## Relationships

- An organization has multiple services.
- An organization has authorized staff and administrators.
- A service has queue sessions and appointment slots.
- A service can have multiple counters.
- A queue contains digital tokens.
- A customer owns their tokens and appointments.
- An appointment reserves one appointment slot.
- A notification belongs to an individual user.

## Security Principles

- Deny access by default.
- Require authentication for personal information.
- Prevent self-assignment of privileged roles.
- Enforce organization-level authorization.
- Restrict customer access to their own records.
- Validate allowed fields and status transitions.
- Never store user passwords in Firestore.
- Never embed service account credentials in the app.

## Transaction Requirements

- Digital token issuance.
- Duplicate active token prevention.
- Appointment booking.
- Appointment rescheduling.
- Queue processing and staff claims.
- Appointment and token cancellation.

Related writes must be validated by Firestore
Security Rules before being committed.

## Offline Strategy

- Cached reads are supported.
- Cached information may be outdated.
- Critical operations require server confirmation.
- Offline tokens and bookings are not confirmed.

## AI Integration

Nova AI will use a custom intent classification
model trained from scratch and exported to TFLite.

Personalized responses will retrieve authorized
Firestore data through Java repositories.

No pretrained generative AI service is required.
No private customer data will be used for training.

## Implementation Status

Architecture designed.
Java models pending.
Repositories pending.
Security rules pending.
Database connectivity testing pending.
