# QueueNova Phase 1 engineering report

17 December 2026 · Local working tree on `feature/atelier-native` · Reviewed by Codex

**Verdict.** The five local work packages have been implemented and tested on the isolated pilot. The release command service is deliberately disabled. The owner has accepted the isolated local implementation. Production cutover remains pending. No approval for Phase 2, cloud changes or AI is implied.

## Delivery by work package

| Package | Implementation and evidence |
|---|---|
| A · Isolation | One repository manifest and local CLI. A separate debug package uses fixed demo options and API 37 local-network permission. Auth and Firestore canaries, repeatable fictional fixtures, gated test entry points and command preflight were exercised. The pre-existing suite was preserved. |
| B · Java decisions | `BusinessClock` and `Decisions` centralize effective and stored state, calendar windows, transitions, scope, dependency, overlap, credential and priority decisions. Existing Java policies delegate common checks. Waiting and unverified called work expire at center midnight. Verified arrivals, serving and checked-in work carry forward. UI reads cause no expiry writes. |
| C · Data and operations | Stable visits separate from availability, immutable accepted snapshot history, offer revisions, deterministic claims, day ledgers, paired bay and vehicle occupancy, safe edits, audited membership/recovery, owner-specific notification events and history. Android commands retain request IDs across ambiguous failures. Feeds expose session-bound cursor and lifecycle APIs. |
| D · Authorization | Default-deny v2 rules. Verified owner profile creation, narrow profile updates and own read receipts remain direct writes. Rules protect customer records, admin center, assigned staff, service dispatch, inventory and private ledgers. The local authority rechecks revisions, roles, assignments, lifecycle and proof before commit. Pass inspection and redemption share the same random credential for manual or QR input. |
| E · Integration | Existing customer, staff and admin adapters call the new boundary. Android workflows covered registration of a vehicle, edits, issuance, queue operation, proof, history, conflict, stable move, cancellation, appointment completion, notifications, completion-day and filtered metrics. Recovery tests disconnect the local services independently. The default build was restored and its installed digest verified. |

## Verification

[Full test methods, logs and reproduction commands](TEST_MATRIX.md) · [Schema, transactions and migration gates](FIREBASE_MIGRATION.md) · [52-row acceptance register](ACCEPTANCE_CRITERIA.md) · [Progress](PROGRESS.md)

| Group | Final evidence |
|---|---|
| JVM | 199/199, 20 suites, no failures, errors or skips. All 178 baseline cases retained. |
| Security | 12 static checks, 123 actual emulator rules checks and 75 trusted transaction checks passed. The earlier 353/353 baseline was run on v1 before replacement. |
| Concurrency | 20 duplicate pairs and 20 mixed booking/call races passed with one effect or winner per pair. Three concurrent role listeners saw matching revisions. |
| Android | 12/12 instrumentation tests, plus four separate transport probes, passed. The probes reuse a test method. No fatal, ANR or mapper warnings in the inspected final process log. |
| Build and lint | assembleDebug, assembleDebugAndroidTest, testDebugUnitTest, lintDebug and assembleRelease succeeded. Zero lint errors, 115 warnings, matching the original warning count. Dependency and future Gradle deprecation notices remain. |
| Packaging | ZIP verified with zipalign -P 16. The packaged shared counter library passed ELF offset and alignment checks for x86, x86_64, armeabi-v7a and arm64-v8a. Actual x86_64 Android 17 AVD page size 16384 bytes. |
| Rehearsal | Seven synthetic legacy samples mapped to four drafts and three exceptions. Zero new mappings on replay. An in-memory backup restored four records. No cloud reads or writes. |

Generated artifacts are local build outputs.

- [Isolated debug APK](app/build/outputs/apk/debug/app-debug.apk) · `com.ubaid.queuepilot.local` · installed SHA256 `6f35d4d216d8dae63a56d216fb5f12e89ff6d36be084dd0989154793bf3f3143`
- [Test APK](app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk) · AndroidJUnitRunner
- [Unsigned release inspection build](app/build/outputs/apk/release/app-release-unsigned.apk) · `com.ubaid.queuepilot` · SHA256 `58d457ff550f13bc0d67480f5dcb7f370be8f1f98ea1b02fcf83bcd143f42f41` · never installed or launched
- [Local rules](firestore.rules) · SHA256 `2918f9850ea98b0ed63cf708c704aadc1f74c13ed31c6b50d9ba55788a3867e3`

## Corrections, compatibility and remaining limits

- Corrected startup ordering, cached production resources in an early debug build, the API 37 LAN permission, Auth connection-refusal classification, a reserved rule identifier and acknowledgement persistence. Earlier failed attempts were rerun. Added a negative expired-proof assertion when a controlled clock crossed the proof lifetime. No final local test failure remains.
- Closed unverified service start, direct check-in, the legacy no-bay lane, forged writes, mutable appointment identity and stale inventory reuse. Separated completion events from issue cohorts, including overnight work and guests. Reservation failure preserves the prior booking and ledger. The old QN1 parser has no authorization path.
- Preserved the single module, Java 11, native XML layouts, minimum 24 and compile/target 37, wrapper, Firebase Auth/Firestore, customer garage, cache, policies, manual pass option, calendar, analytics, history and dashboards. No new application dependency. User-supplied references, existing verification script and independent emulator directory were left intact.
- **Production blocker.** The privileged Node transport uses emulator trust. It must never be exposed to a network or deployed. A signed server, scoped IAM, production policy, capacity and cost approval, real index checks, migration inventory, backups and rollback are outstanding. The release command adapter fails closed. The production build is unsuitable for publication.
- **Coverage boundaries.** The pilot is fixed to Asia/Karachi and the demonstrated policy. Inventory and report queries are bounded. The compatibility screens still contain first-page lists. Cursor verification covers scoped backend paging and the inbox, not every future screen. Legacy data outside the synthetic rehearsal remains unclassified. Global identity administration, automated cleanup, remote delivery, end-to-end camera scans, full navigation and redesign are outside this verification. Tests exercise repositories, live clients and native startup. Physical camera performance, haptics, battery, thermal behavior, device performance and ARM64 execution remain unverified.
- **Next decision.** Review the local evidence and outstanding deployment gates. The next authorized design step would be Phase 2 native components and session-aware navigation. Phase 2 has not started. No AI, billing, production account, deployment, publication, migration or Git history operation was performed.

## Working tree inventory at Phase 1 handoff

HEAD and protected backup both remain `883dd6147506c0ca1375a7fdbf9d58816f7c0055`. The index is unchanged. No branch switch, staging, commit or push occurred. Paths below are relative to the repository. Generated artifacts, installed dependencies and unrelated pre-existing untracked files are excluded.

### Created in Phase 1 (32)

- [PHASE1_REPORT.md](PHASE1_REPORT.md)
- [app/src/androidTest/java/com/ubaid/queuepilot/LocalSessionTest.java](app/src/androidTest/java/com/ubaid/queuepilot/LocalSessionTest.java)
- [app/src/androidTest/java/com/ubaid/queuepilot/LocalWorkflowTest.java](app/src/androidTest/java/com/ubaid/queuepilot/LocalWorkflowTest.java)
- [app/src/debug/AndroidManifest.xml](app/src/debug/AndroidManifest.xml)
- [app/src/debug/demo-services.json](app/src/debug/demo-services.json)
- [app/src/debug/java/com/ubaid/queuepilot/firebase/CommandEndpoint.java](app/src/debug/java/com/ubaid/queuepilot/firebase/CommandEndpoint.java)
- [app/src/debug/java/com/ubaid/queuepilot/firebase/DemoApplication.java](app/src/debug/java/com/ubaid/queuepilot/firebase/DemoApplication.java)
- [app/src/debug/res/xml/demo_network.xml](app/src/debug/res/xml/demo_network.xml)
- [app/src/main/java/com/ubaid/queuepilot/domain/BusinessClock.java](app/src/main/java/com/ubaid/queuepilot/domain/BusinessClock.java)
- [app/src/main/java/com/ubaid/queuepilot/domain/Decisions.java](app/src/main/java/com/ubaid/queuepilot/domain/Decisions.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/CommandRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/CommandRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/LiveRecords.java](app/src/main/java/com/ubaid/queuepilot/repositories/LiveRecords.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/RecordFeed.java](app/src/main/java/com/ubaid/queuepilot/repositories/RecordFeed.java)
- [app/src/release/java/com/ubaid/queuepilot/firebase/CommandEndpoint.java](app/src/release/java/com/ubaid/queuepilot/firebase/CommandEndpoint.java)
- [app/src/test/java/com/ubaid/queuepilot/DecisionsTest.java](app/src/test/java/com/ubaid/queuepilot/DecisionsTest.java)
- [app/src/test/java/com/ubaid/queuepilot/analytics/OperationalMetricsTest.java](app/src/test/java/com/ubaid/queuepilot/analytics/OperationalMetricsTest.java)
- [scripts/Atelier.ps1](scripts/Atelier.ps1)
- [scripts/Check-Atelier.py](scripts/Check-Atelier.py)
- [security-tests/authority/commands.mjs](security-tests/authority/commands.mjs)
- [security-tests/authority/configuration.mjs](security-tests/authority/configuration.mjs)
- [security-tests/authority/store.mjs](security-tests/authority/store.mjs)
- [security-tests/authority/workflows.mjs](security-tests/authority/workflows.mjs)
- [security-tests/contention.test.mjs](security-tests/contention.test.mjs)
- [security-tests/legacy-v1.rules](security-tests/legacy-v1.rules)
- [security-tests/local.mjs](security-tests/local.mjs)
- [security-tests/migration.test.mjs](security-tests/migration.test.mjs)
- [security-tests/ready.mjs](security-tests/ready.mjs)
- [security-tests/security.test.mjs](security-tests/security.test.mjs)
- [security-tests/seed.mjs](security-tests/seed.mjs)
- [security-tests/server.mjs](security-tests/server.mjs)
- [security-tests/static.test.mjs](security-tests/static.test.mjs)
- [security-tests/transactions.test.mjs](security-tests/transactions.test.mjs)

### Updated pre-existing local artifacts (6)

- [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md)
- [FIREBASE_MIGRATION.md](FIREBASE_MIGRATION.md)
- [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md)
- [PROGRESS.md](PROGRESS.md)
- [TEST_MATRIX.md](TEST_MATRIX.md)
- [firestore.indexes.json](firestore.indexes.json)

### Modified tracked files (60)

- [app/build.gradle](app/build.gradle)
- [app/src/androidTest/java/com/ubaid/queuepilot/ExampleInstrumentedTest.java](app/src/androidTest/java/com/ubaid/queuepilot/ExampleInstrumentedTest.java)
- [app/src/androidTest/java/com/ubaid/queuepilot/FirebaseConnectionInstrumentedTest.java](app/src/androidTest/java/com/ubaid/queuepilot/FirebaseConnectionInstrumentedTest.java)
- [app/src/main/java/com/ubaid/queuepilot/analytics/AnalyticsReport.java](app/src/main/java/com/ubaid/queuepilot/analytics/AnalyticsReport.java)
- [app/src/main/java/com/ubaid/queuepilot/constants/AppointmentStatus.java](app/src/main/java/com/ubaid/queuepilot/constants/AppointmentStatus.java)
- [app/src/main/java/com/ubaid/queuepilot/constants/FirestoreCollections.java](app/src/main/java/com/ubaid/queuepilot/constants/FirestoreCollections.java)
- [app/src/main/java/com/ubaid/queuepilot/constants/TokenStatus.java](app/src/main/java/com/ubaid/queuepilot/constants/TokenStatus.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/admin/AdminDashboardController.java](app/src/main/java/com/ubaid/queuepilot/fragments/admin/AdminDashboardController.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/admin/CatalogEditor.java](app/src/main/java/com/ubaid/queuepilot/fragments/admin/CatalogEditor.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/customer/CustomerAppointmentDialogs.java](app/src/main/java/com/ubaid/queuepilot/fragments/customer/CustomerAppointmentDialogs.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/customer/CustomerDashboardController.java](app/src/main/java/com/ubaid/queuepilot/fragments/customer/CustomerDashboardController.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/customer/QueueCustomerDialogs.java](app/src/main/java/com/ubaid/queuepilot/fragments/customer/QueueCustomerDialogs.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/shared/AppointmentOperationsDialogs.java](app/src/main/java/com/ubaid/queuepilot/fragments/shared/AppointmentOperationsDialogs.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/shared/NovaPassDialogs.java](app/src/main/java/com/ubaid/queuepilot/fragments/shared/NovaPassDialogs.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/shared/PassScannerDialogs.java](app/src/main/java/com/ubaid/queuepilot/fragments/shared/PassScannerDialogs.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/shared/QueueOperationsDialogs.java](app/src/main/java/com/ubaid/queuepilot/fragments/shared/QueueOperationsDialogs.java)
- [app/src/main/java/com/ubaid/queuepilot/fragments/staff/StaffDashboardController.java](app/src/main/java/com/ubaid/queuepilot/fragments/staff/StaffDashboardController.java)
- [app/src/main/java/com/ubaid/queuepilot/models/AppointmentModel.java](app/src/main/java/com/ubaid/queuepilot/models/AppointmentModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/AppointmentSlotModel.java](app/src/main/java/com/ubaid/queuepilot/models/AppointmentSlotModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/CounterModel.java](app/src/main/java/com/ubaid/queuepilot/models/CounterModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/MembershipModel.java](app/src/main/java/com/ubaid/queuepilot/models/MembershipModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/NotificationModel.java](app/src/main/java/com/ubaid/queuepilot/models/NotificationModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/OrganizationModel.java](app/src/main/java/com/ubaid/queuepilot/models/OrganizationModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/QueueModel.java](app/src/main/java/com/ubaid/queuepilot/models/QueueModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/ServiceModel.java](app/src/main/java/com/ubaid/queuepilot/models/ServiceModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/ServiceRecordModel.java](app/src/main/java/com/ubaid/queuepilot/models/ServiceRecordModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/TokenModel.java](app/src/main/java/com/ubaid/queuepilot/models/TokenModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/UserModel.java](app/src/main/java/com/ubaid/queuepilot/models/UserModel.java)
- [app/src/main/java/com/ubaid/queuepilot/models/VehicleModel.java](app/src/main/java/com/ubaid/queuepilot/models/VehicleModel.java)
- [app/src/main/java/com/ubaid/queuepilot/notifications/NovaAlertWorker.java](app/src/main/java/com/ubaid/queuepilot/notifications/NovaAlertWorker.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/AdminDashboardRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/AdminDashboardRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/AppointmentOperationsRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/AppointmentOperationsRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/AppointmentRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/AppointmentRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/AppointmentSlotRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/AppointmentSlotRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/BaseRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/BaseRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/BayManagementRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/BayManagementRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/BusinessAnalyticsRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/BusinessAnalyticsRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/CatalogManagementRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/CatalogManagementRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/CounterRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/CounterRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/CustomerAppointmentRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/CustomerAppointmentRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/CustomerQueueRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/CustomerQueueRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/NotificationRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/NotificationRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/QueueOperationsRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/QueueOperationsRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/QueueRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/QueueRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/RepositoryErrorMapper.java](app/src/main/java/com/ubaid/queuepilot/repositories/RepositoryErrorMapper.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/ServiceRecordRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/ServiceRecordRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/TokenRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/TokenRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/VehicleRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/VehicleRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/repositories/WalkInRepository.java](app/src/main/java/com/ubaid/queuepilot/repositories/WalkInRepository.java)
- [app/src/main/java/com/ubaid/queuepilot/utils/CustomerDashboardPolicy.java](app/src/main/java/com/ubaid/queuepilot/utils/CustomerDashboardPolicy.java)
- [app/src/main/java/com/ubaid/queuepilot/utils/GaragePolicy.java](app/src/main/java/com/ubaid/queuepilot/utils/GaragePolicy.java)
- [app/src/main/java/com/ubaid/queuepilot/utils/PassPolicy.java](app/src/main/java/com/ubaid/queuepilot/utils/PassPolicy.java)
- [app/src/main/java/com/ubaid/queuepilot/utils/QueueCustomerPolicy.java](app/src/main/java/com/ubaid/queuepilot/utils/QueueCustomerPolicy.java)
- [app/src/main/java/com/ubaid/queuepilot/utils/QueueOperatorPolicy.java](app/src/main/java/com/ubaid/queuepilot/utils/QueueOperatorPolicy.java)
- [app/src/test/java/com/ubaid/queuepilot/QueueOperatorPolicyTest.java](app/src/test/java/com/ubaid/queuepilot/QueueOperatorPolicyTest.java)
- [app/src/test/java/com/ubaid/queuepilot/StatusConstantsTest.java](app/src/test/java/com/ubaid/queuepilot/StatusConstantsTest.java)
- [firebase.test.json](firebase.test.json)
- [firestore.rules](firestore.rules)
- [security-tests/package.json](security-tests/package.json)
- [security-tests/rules.test.mjs](security-tests/rules.test.mjs)
