# QueueNova — Step 3.8 Repository Architecture

Primary implementation: Automobile Service Centers. Future industries reuse the generic core.

## Layering
UI -> ViewModel -> Repository -> FirebaseManager -> Firebase Auth / Firestore.
Repository operations return Task<RepositoryResult<T>>. Callers must inspect isSuccess(), not merely Task.isSuccessful(). A successful Void result contains null data. Errors use user-safe messages; do not expose raw SDK exceptions or passwords. UI must prevent duplicate submissions and discard callbacks after session or lifecycle changes.

## Implemented foundation
- FirebaseManager, result/error types, error mapping and common server read/write adapters.
- Auth registration, sign-in, sign-out, reset, verification and refresh. Auth registration alone is not a complete customer account: Phase 4 must initialize the customer profile idempotently and handle partial failures. Do not sign in concurrently or navigate before checking verification, profile and authorized membership.
- User profile initialization and limited edits, membership lookup.
- Organization/service catalog reads, vehicle reads and create/edit, queue/token/active lock reads, appointment/slot reads, service bay/history reads, notification reads and mark-read, feedback and log reads.
- No privileged role writes. No unrestricted generic CRUD exposed. Database authorization is not implemented by these classes. Staff/admin queries must satisfy future organization/service rules. Never use query results to grant access without server authorization.

## Data handling decisions
- Server reads only in this step. Private cached data and logout isolation must be designed in Step 3.10. Source.SERVER can still reflect pending local writes; no queued offline writes are introduced here. Transactions are used for the limited writes to require online confirmation. After session changes, refresh before retrying writes; a completed write cannot be undone by discarding its result.
- Lists return at most 50 records (first page). History reads order by date; other lists may be in document ID order. Pagination, exact aggregate counts, real-time listeners and required composite indexes remain pending.
- A missing record returns NOT_FOUND; an empty query returns successful empty list. Permission-denied reads are errors, not empty results. Firebase production rules remain unchanged.
- Vehicle document ID should be generated once per submission and retained for retry. Vehicle owner and creation timestamp cannot be edited; deactivation is deferred until active reservation checks are implemented. Service and organization CRUD are deferred to Phase 6.
- Profile email comes from Firebase Auth. Registration does not accept role input. Profile existence and account status must be checked after authentication. Password reset UI should use a neutral response and must not reveal account existence. No service account keys in the Android project.

## Remaining implementation
- Step 3.9: security rules for every operation, denying all unrelated writes. Test authorized and adversarial requests before enabling access. Keep default production rules until then.
- Step 3.10: offline read policy; safe per-account cache behavior.
- Step 3.11: real Firebase connectivity, rules and mapping tests.
- Phases 4-12: role provisioning, service CRUD, token/appointment transactions, booking conflict prevention, QR check-in, bay claims, service record creation, feedback submission, event-based notifications and audit writes. No online payments.
- Phase 13/14: custom from-scratch TFLite model and authorized repository-backed personalization.

## Verification
Run .\gradlew testDebugUnitTest assembleDebug. Five new pure JVM result tests are provided. Build and integration results are to be recorded from the actual Android project, not assumed.
