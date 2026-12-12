# QueueNova — Staff and Admin Queue Operations

## Integration
Merge the app and docs folders, security-tests/rules.test.mjs, and firestore.rules into the project root after Package 7A. Replaced source: StaffDashboardController.java and AdminDashboardController.java. Retain the existing npm dependency lock and Firebase configuration. This patch was developed against the supplied prior ZIP archives, not the live checkout. No new dependencies.

## Workflow
- Admin: Services → select an active service's Open today's queue action. Staff: Home → Open service → Queues → Open queue. Opening is idempotent; an existing closed queue is never reset. Queue IDs are `organizationId~serviceId~yyyy-MM-dd` (Pakistan service date; IDs cannot contain `~`). Production creation uses server date validation. No manually seeded or legacy alternate-ID queue should exist for the same service/date; reconcile such fixtures with trusted administration before using this feature. The emulator fixtures are isolated.
- Customer: Services → join a digital queue with a compatible active registered vehicle (7A).
- Staff or Admin: Queues → View tokens → Call next. The earliest waiting token is fetched using a server query. Confirm; then Manage token → Start service → Complete service. Completion accepts optional notes up to 1000 characters and writes the immutable service record at the token ID.
- A CALLED token may be marked NO_SHOW. A WAITING token may be cancelled by staff or its owner. Terminal actions release the customer's active-token lock; no-show uses cancelledAt as the terminal timestamp. Completed records preserve the original token/vehicle/service references.
- Pause prevents new joins but existing tokens may continue processing. Resume is available only on the current Pakistan service date and only if the catalog remains active. Close requires zero waiting tokens and a free processing lane; closed queues cannot reopen. Use Change date to process outstanding earlier queues.

## Atomic invariants and boundaries
Queue processing is single-lane in this phase: `processingTokenId` on the queue identifies the called/serving token. Calling decrements waitingCount; starting sets currentServingNumber; completing increments completedCount and atomically releases the lock and writes service history. Each mutation links `mutationTokenId`, the token status, server timestamps, and relevant queue changes. The lane and queue mutation reference are opaque token IDs in the existing customer-visible queue summary; neither is a customer identity. Token and history documents remain private. Do not put private fields in queue summaries. No parallel physical bay processing until Phase 10; counterId in these online tokens and completion records is null. Staff must have an active assigned membership; admins need an active matching membership. Rules check profile role and membership role. Service catalog activation is checked on opening/resume; staff can finish previously issued tokens if a service is retired. The UI selects the earliest waiting token, but rules cannot enforce ordering across arbitrary query results: strict anti-bypass FIFO is not guaranteed against a modified authorized operator client. The active list is limited to 50 rows; Call next queries the earliest waiting token separately. Active lists are refreshed after operations, not continuous staff listeners. Existing 7A customer live tracking remains in place. No appointment/check-in, walk-in, bay assignment, notification creation, measured ETA or paid backend in this patch.

## Composite indexes
If Firestore returns FAILED_PRECONDITION with a create-index link, follow the link in the correct Firebase project. Both active-token and next-waiting queries use collection `tokens`, organizationId ascending, serviceId ascending, queueId ascending, status ascending, sequenceNumber ascending. Query scope collection. Existing history indexes remain necessary. Index creation may take time; wait for Enabled status in Firebase before device testing. Rules require query limit ≤50.

## Verification gate
From project root in PowerShell:
```
.\gradlew clean testDebugUnitTest assembleDebug
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\security-tests\node_modules\.bin\firebase.cmd emulators:exec --config firebase.test.json --project demo-queuenova --only firestore "npm.cmd --prefix security-tests test"
```
Expected JVM test count 146 (134 prior + 12), security case count 211 (172 prior + 39). Counts assume no changes to earlier tests. Local checks performed: JDK parse-only syntax validation of 6 Java source files, 12 standalone policy checks executed with a minimal JUnit-compatible harness, `node --check` on rules.test.mjs. These are not Android compilation or Firestore Rules execution. No Android SDK, Firebase emulator, or live production records are available in this environment. Publish the new rules only if the complete emulator suite passes; if it fails, keep previous production rules and share the failing cases/logs. The completion transaction uses several document reads; emulator verification of the rules access-call budget is essential.

After successful automated tests, back up published Firestore rules, copy the new local firestore.rules into Firebase Console, and publish. Manual catalog, org, staff, vehicle data can be deferred until end-to-end testing. Use real verified test accounts and authorized membership provisioning; never create test users or fake customer records in a real production environment without authorization. For final verification, use two customers joining one queue, confirm one lane, completion record, no-show release, and denied foreign access. Confirm customer live tracking, staff refresh, and app navigation.

This corrected 7B archive carries forward the 7A concurrency hotfix (two extra JVM policy tests, expected total 148; security test count unchanged at 211). Apply only after 7A passes all 172 cases.
