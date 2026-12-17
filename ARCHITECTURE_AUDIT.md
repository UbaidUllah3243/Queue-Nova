# QueueNova | Phase 0 architecture audit

**Decision:** retain the existing native project. Put an isolated, enforceable write path ahead of role UI expansion. The JVM suite is green. It cannot demonstrate that several users can safely share a queue, bay or vehicle.

## Evidence boundary

Inspected the working tree on `feature/atelier-native` at `883dd6147506c0ca1375a7fdbf9d58816f7c0055`, identical to the protected backup. Includes the six pre-existing untracked inputs listed in [PROGRESS](PROGRESS.md). Claims below are local source findings, build results or clearly marked proposals. No live cloud schema, deployed rules, index readiness, native visual capture or device workflow was inspected. No app launch, connected test, security suite or reference test was run. The account document is excluded.

Paths below use `J = app/src/main/java/com/ubaid/queuepilot/` and `R = app/src/main/res/`. Class names resolve to the named subpackage and `.java`. Line numbers refer to this baseline. [Screen mapping](SCREEN_MAPPING.md) gives the route-level evidence. [Firebase migration](FIREBASE_MIGRATION.md) gives the fields, indexes and write contract.

## Measured baseline

Ran the three requested commands in order at the repository root using the existing wrapper and host caches. No compilation errors or task failures.

| Command | Exit | Observed outcome |
|---|---:|---|
| `.\gradlew.bat assembleDebug` | 0 | 9 s, 38 tasks up-to-date. Incremental result, no clean build claim. |
| `.\gradlew.bat testDebugUnitTest --rerun-tasks` | 0 | 26 s, all 25 tasks executed. 178 passed, zero failed, errored or skipped. Compiler flagged deprecated API use in `OfflineCatalogRepository.java`. |
| `.\gradlew.bat lintDebug` | 0 | 3 s, 1 task executed and 29 up-to-date. Report has 0 errors and 115 warnings. |

Evidence under `app/build/test-results/testDebugUnitTest/TEST-*.xml`, `app/build/reports/tests/testDebugUnitTest/index.html` and `app/build/reports/lint-results-debug.xml`. Counts use the XML, including one example arithmetic test. [Test matrix](TEST_MATRIX.md) breaks down all 18 suites. Build outputs are regenerable and can be overwritten by the next run.

| Lint group | Count | Disposition |
|---|---:|---|
| UnusedResources | 72 | Trace references before removal. Start with unused older navigation and artwork. |
| UnusedAttribute | 17 | Check older APIs, especially accessibility headings in `fragment_login.xml` on API 24–27. |
| SetTextI18n | 14 | Extract formatted strings and plurals, e.g. AdminDashboardController:361. |
| Overdraw | 3 | Repeated workspace backgrounds. Inspect GPU overdraw after shell extraction. |
| GradleDependency, AndroidGradlePluginVersion | 2 + 1 | Report suggests Work 2.12.0, Firebase BoM 35.3.0 and AGP 9.5.3. Review separately with regression evidence. |
| UseCompoundDrawables, UseTomlInstead | 2 + 2 | Review metric layout and inline dependencies at next relevant edit. |
| VectorRaster, MonochromeLauncherIcon | 1 + 1 | Check large orbit vector and adaptive icon geometry/monochrome variant. |

All runs reported deprecated features incompatible with Gradle 10. `build/reports/problems/problems-report.html` identifies Groovy property assignment syntax. Use warning-mode diagnostics before upgrading. No dependency change is required to reproduce this result.

**Actual artifact** `app/build/outputs/apk/debug/app-debug.apk`, 15,634,314 bytes, SHA-256 `1948635b1042e6b395995e6cfcccceeee5e48a3f811069fdc250562968e0c3fd`. Build Tools 36.0.0 `zipalign -c -P 16 -v 4` returned 0. Read APK entries and parsed ELF32/ELF64 program headers directly. For each PT_LOAD, p_align = 16384 and (p_offset − p_vaddr) mod 16384 = 0.

| ABI | Only library per ABI | ZIP data offset | LOAD segments |
|---|---|---:|---:|
| arm64-v8a | libdatastore_shared_counter.so | 12697600 | 3 |
| armeabi-v7a | same | 12713984 | 2 |
| x86 | same | 12730368 | 2 |
| x86_64 | same | 12746752 | 2 |

Static alignment passed for this debug file only. The [Android 16 KB guide](https://developer.android.com/guide/practices/page-sizes) also calls for runtime testing. No 16 KB installation, startup, workflow or ARM64 execution result exists here. The default Firebase configuration is non-demo and no emulator wiring exists. Repeat on the actual isolated candidate before any runtime claim.

## Existing architecture

`settings.gradle` includes only `:app`. `app/build.gradle` and `gradle/libs.versions.toml` use AGP 9.4.1, Google Services 4.6.0, Java 11, 24/37/37 SDKs, View Binding, Material 1.14.0, Fragment 1.9.1, Navigation 2.10.2, RecyclerView 1.4.0, splashscreen 1.2.0, WorkManager 2.10.1, JourneyApps ZXing 4.3.0 and Firebase BoM 35.2.0 with Auth/Firestore. Activity KTX is a library dependency. No Kotlin app sources or need for another UI toolkit. Release optimization is disabled. Record the resolved dependency tree, notices, native transitive libraries and variant behavior before a release or upgrade.

`app/src/main/AndroidManifest.xml` has one launcher, MainActivity, resize on IME, no app backup, network and notification permissions. Merged debug manifest also includes FirebaseInitProvider, CAMERA, optional camera features and ZXing CaptureActivity. No custom Application coordinates environment selection. `firebase/FirebaseManager:19–28` gets default instances, then sets memory cache. `fragments/shared/QueueOperationsDialogs:60` also calls default Auth directly. A repository-only emulator override would leave other paths unprotected.

```text
System splash → MainActivity → NavHost (WelcomeFragment → LoginFragment)
  LoginFragment ↔ AuthViewModel → Auth/User/Membership/Organization repositories
  LoginFragment.customerDashboardHost → one of three dashboard controllers
  controllers → dynamic card bindings, dialogs, policies, concrete repositories
  dialogs → Task callbacks / direct listeners → manual render or reopen page
  repositories → BaseRepository → FirebaseManager → default Auth + Firestore
  WorkManager → NovaAlertWorker → direct Firestore reads → local alerts
```

97 main Java files (8,795 lines), 30 layout XMLs. `R/navigation/nav_graph.xml` contains just welcome and login. `fragments/auth/LoginFragment:88,196–236,325–353` observes view lifecycle, creates controllers and restores their Bundles. Foreground revalidation has a camera-return exception. Controllers have generation checks and teardown, but dialog state, data lifetime, role navigation and action callbacks share a login view. No role Fragments, RecyclerView usages or RecyclerView adapters in main Java. Editors use simple array adapters. Only `viewmodels/AuthViewModel` owns screen state as a ViewModel. `R/layout/layout_*_workspace.xml`, `item_dashboard_card.xml` and `views/NovaWorkspaceUi:39–102` create a common scroll-and-card model. English tag matching chooses icon, hero and tone. Translation or wording changes can alter presentation.

## Operations traced from controls to effects

At launch, `fragments/auth/SessionResume.openIfSignedIn:14–27` posts navigation from the resumed welcome screen to login only if the destination is still current. Preserve this idempotent handoff. Continue to distinguish a cached sign-in from verified access.

1. **Sign-in and signup.** `LoginFragment.primary` → `AuthViewModel.submit:218` → `repositories/AuthRepository` → verification reload and forced token refresh (:39–40) → `loadProfile:80` and `utils/AccountAccessPolicy`. A missing customer profile uses `UserRepository.initializeCustomerProfile`. `selectOrganization:137–167` validates UID, active membership, role, organization and industry before render. Rejected roles sign out. Preserve the guards, verify again for mutations and clear all affected state on revocation.
2. **Join and track.** `fragments/customer/CustomerDashboardController.renderCatalog:307` → `QueueCustomerDialogs:44` → `CustomerQueueRepository.joinAttempt:19–45` reads queue, per-queue UID lock, center, service and vehicle. One transaction increments sequence/waiting, creates token and lock. Up to three outer attempts reuse the token reference on counter drift after a denial. Existing lock returns a token before day or vehicle comparison. Tracking (:56–68) subscribes to token and queue with metadata checks, detaches on close and estimates a bound from counters. Cancellation (:74 → repository:49–58) decrements waiting and releases lock atomically. Home polls the bounded token list separately.
3. **Call and complete.** `fragments/staff/StaffDashboardController.homeCallNext` or Admin queue actions → `shared/QueueOperationsDialogs:46–78` reads next waiting outside the mutation, sorts bay candidates and offers a no-bay lane. `QueueOperationsRepository.move:47–83` checks queue, token and optional bay, updates counters, reserves/releases bay and deletes owner lock on terminal transition. Registered completion writes `service_records/{tokenId}` using the current service name. Dialog refreshes the selected page. Guest `WalkInRepository.issue:11–20` uses an auto-ID with no durable retry key or owner history.
4. **Booking.** `CustomerAppointmentDialogs:34–73` loads vehicle and availability, confirms and calls `CustomerAppointmentRepository.reserve:17–26`. Reads target slot, vehicle and optionally old reservation. Writes CONFIRMED onto slot ID and clears old slot in one transaction. `cancel:28–29` restores AVAILABLE and erases owner/notes. `AppointmentRepository.listMyAppointments` consequently loses that booking. `AppointmentOperationsDialogs:33–38` → `AppointmentOperationsRepository.transition:42–44` updates only status and timestamp. No shared occupancy or appointment completion history write.
5. **Vehicle and catalog.** `GarageEditor:67,75` → `VehicleRepository:34–95` validates data, ownership and stale edit conditions, then updates that vehicle. `fragments/admin/CatalogEditor` → `CatalogManagementRepository:30–51` checks organization and expected update timestamp. `BayEditor` → `BayManagementRepository:20–27` checks service and idle token fields. Return paths refresh local lists. None jointly checks all accepted commitments.
6. **Credential.** `NovaPassDialogs` renders a QR. `shared/PassScannerDialogs:26–44` unifies manual entry and ScanContract, checks format, loads token or `AppointmentRepository.resolvePass:37–45`, compares current workspace and opens Manage. `utils/PassPolicy:6–12` binds a token ID or slot + update timestamp. There is no consumed arrival proof. A later mutation must recheck the exact inspected version.
7. **Reporting and alerts.** `AdminDashboardController.analytics:302–316` → `BusinessAnalyticsRepository.page:17–43` → `analytics/AnalyticsReport` → `AnalyticsExportDialog:18–26`. Window and CSV are useful, but the picker rechecks UID only and writes synchronously. `shared/SharedInbox` merges device and cloud entries and invokes `NotificationRepository.markAllRead`. `notifications/NovaAlertWorker:21–32` separately polls up to 50 tokens and visits for active customers. `NovaAlerts:36,63–65` schedules 15-minute work and opens the launcher. No record routing or trusted event producer was found.

## Prioritized findings

Severity is design impact against Atelier, not a claim about deployed systems. Critical items block an integrated pilot. High items block affected workflows and final acceptance. Medium items require regression review.

| ID | Risk and evidence | Required disposition |
|---|---|---|
| C1 Critical | Default Firebase and unguarded `app/src/androidTest/.../FirebaseConnectionInstrumentedTest:28–42` use a server read. External 8080 lacks rules. | Isolate before any connected verification. Require deny canaries and stop on mismatch. |
| C2 Critical | `firestore.rules:14–25,241–245,287–290,382–383,457–461,487–488` use different membership/profile predicates. Queue reads allow any active account, counter scope is service-wide, unassigned bays are usable, visit processing checks service without assigned bay. | Separate public availability from private operations. Apply one scope contract across rules and trusted commands. |
| C3 Critical | `QueueOperatorPolicy:9–17`, `QueueOperationsDialogs:74` and rules :318–354 permit start directly from called, no arrived guard or authoritative head check. PAUSED still permits processing. The daily lock cannot cover a live prior day. | Enforce arrival, FIFO, cross-day lock, closed/paused semantics and one occupancy owner. |
| C4 Critical | `AppointmentOperationsRepository:22–29,42–44` and rules :421–475 enforce a whole hour, 90 days, ≤60-minute service, Admin publish and −15 minutes through before end. No vehicle interval lock or occupied-bay transition. Catalog policy accepts 5–480 minutes. | Separate inventory from visits. Serialize bay and vehicle intervals, protect overrun and versioned changes. |
| C5 Critical | `firestore.rules:113–138,531–535` and trace 5 lack future commitment guards. Slot reuse loses cancelled history. | Deterministic dependency guards, immutable visit identity and append-only events before destructive edits. |
| H1 High | `TokenStatus:41–44` permits called cancellation, `AppointmentStatus:51–53` permits checked-in cancellation, conflicting with operational paths. `CustomerDashboardPolicy:24–28` ignores expiry and treats start as upcoming cutoff. `StaffDashboardController:288–325` selects by day and service. | Shared effective-state engine, cross-midnight visibility, consistent permissions and clock. |
| H2 High | `QueueModel` omits processingTokenId, mutationTokenId and activeBayCount. `QueueCustomerPolicy:11–12` cannot calculate exact rank after cancellations. Pass status relies on raw values. | Versioned mappers, owner-safe position projection, server validity and redacted credentials. |
| H3 High | `BaseRepository:21,64–76` caps server lists at 50. Reports read up to 5 × 50 per collection by document ID before date filtering. `AdminDashboardController:265–279` sums same-day queue counters, and bay counts omit visits. | Paginate by business keys, separate live/issue/completion windows, expose gaps, refuse misleading exports. |
| H4 High | Only `QueueCustomerDialogs` calls addSnapshotListener. Manual reload and worker polling cannot synchronize three workspaces. `OfflineCatalogRepository` has no main Java caller. | Lifecycle subscriptions, freshness, deduplicated events, reconcile retries, wire scoped catalog fallback. |
| H5 High | `AdminDashboardController.teamList:397–405` is UID directory only. Membership rules :101–104 have no client writes. `BayEditor` does not provision staff. | Retain deny-by-default rules. Provide restricted staffing workflow through a trusted operator. |
| H6 High | `PassScannerDialogs:18–33` uses transient registry keys and camera-return tracking. `LoginFragment:328` skips one foreground check after camera. | Restore pending request by stable ID, revalidate on result, check exact role and target again at commit. |
| M1 Medium | `MainActivity:76–87,189,269` includes 400/3500 ms fallbacks, 1250 ms formation and delayed fade. Night background #080B16 and day #F3F5FB in colors_nova differ from tokens. Four steps in `item_customer_timeline.xml`. | Interruptible motion, actual themed tokens and five milestones. Inspect effective colors on device. |
| M2 Medium | `RepositoryErrorMapper:40–49` groups state/index errors. `NovaAlertWorker:32` eventually returns success after exceptions. Search and filters operate on rendered subsets. | Preserve causes privately, present safe recovery, observable sync health, bounded paginated search. |
| M3 Medium | `InputValidator:125–136` checks 7–15 normalized phone digits. Rules :28–33 allow empty or a different formatted length including internal separators. `GaragePolicy:14–23` takes current year, the rules use request.time.year(), and the design permits no year. | Adopt shared fixtures for optionality, normalization, bounds and year rollover. Preserve legacy values on unrelated edits. |
| M4 Medium | `CustomerDashboardController:265` describes personal assistance, while `layout_nova_chat_preview.xml` disables send. | Review all entry copy during UI work. Explicitly mark unavailable without implying live service. |

## Disposition by responsibility

| Classification | Existing → target and rationale |
|---|---|
| RETAIN | `MainActivity` host and inset handling, View Binding, existing fonts and license, AuthRepository verification, AccountAccessPolicy, RepositoryResult, server timestamps, ownership checks, AnalyticsReport window math, ZXing and document picker. Preserve tested behavior. |
| REFACTOR | `fragments/{customer,staff,admin}/*DashboardController` → destination Fragments and ViewModels. `AuthViewModel` → session state plus auth forms. `BaseRepository` → injected clients and paging. `Queue*Policy`, `GaragePolicy`, `ModelValidator`, `InputValidator` → shared typed decisions with legacy adapters. |
| EXTEND | `models/*Model` mappers, `QueueOperationsRepository` transaction invariants, `CatalogCache` 24 h freshness, ConnectivityMonitor, SharedInbox, NovaAlertWorker, NovaFormationView, AdminTrendView, security assertions and existing JVM tests. |
| REPLACE | Slot-as-booking writes, no-bay mode for new work, status-string styling, reusable ID credentials and controller-only navigation. Each fails a specific identity, authority or presentation requirement above. Keep historical readers. |
| CREATE | Scoped command handler, clock, allocation ledger, credential and event policies, owner-safe projections, route guard, row adapters, session-aware subscriptions, deterministic fixtures and isolated debug composition. |
| REMOVE | After usage and parity tests, retire conflicting transition helpers, legacy lane choice for new calls, redundant menu_customer_navigation/layout_customer_bottom_navigation if unreferenced, and obsolete script assumptions. Preserve source history, stored records and legitimate reads. No removal in Phase 0. |

## Local infrastructure and specification precedence

`firebase.test.json` uses 8085 and the root rules. `security-tests/rules.test.mjs:7–14,43` pins loopback, loads those rules and clears the emulator. There are 353 static `await check` calls including concurrent sequence/lane tests. No 353-pass claim. `scripts/Verify-QueueNova.ps1` checks a specific non-demo app configuration, may select Studio JBR, runs that Firestore-only suite then a clean build and ZIP inventory. It does not wire Android to emulators. Do not run it against shared fixtures. The external suite has Auth/UI but no rules entry. The untracked index manifest contains 13 definitions. `firebase.deploy.json` and `firebase.indexes.deploy.json` are separate deployment inputs, excluded from the test path.

Reviewed README, device-verification, redesign-audit, application and feature notes under `docs/` excluding the sensitive file. `appointment-recovery.md` explains the canonical visit path over historical schema notes. `parallel-processing.md` explains optional bay count. `rules-compiler-compact-v2.md` and `rules-scope-hotfix.md` describe prior compiler work, so include rule compilation and access budgets. The older dashboard, auth, QR, analytics, notifications, offline and installation instructions describe historical behavior. Use current code as baseline and only validated Atelier as target. Supplied browser evidence and discrepancies are separated in [screen mapping](SCREEN_MAPPING.md) and [test matrix](TEST_MATRIX.md).
