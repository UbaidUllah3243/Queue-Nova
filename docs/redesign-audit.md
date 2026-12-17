# QueueNova redesign audit and implementation notes

Historical archive notes retained for context. See [the Phase 1 report](../PHASE1_REPORT.md) for the current implementation and [AGENTS.md](../AGENTS.md) for the active workflow and AI freeze.

## Baseline and root-cause findings

Source: supplied `QueuePilot-AI-main.zip` archive revision fefd454f4128f2d7e16b78e8f08678fa8aa4f189 and approved `QueueNova_Interactive_Prototype(1).html`. Existing phone screenshots and the user's first-install report establish the observed UI symptoms; they do not establish an Android runtime stack trace.

- All three original dashboard controllers inflated `item_dashboard_card.xml`, a uniform outlined card with a full-width outlined button. The prototype instead contains gradient hero cards, metric grids, shortcuts, compact service/booking cards and distinct settings. The difference was largely missing native visual implementation, not a browser rendering or font bug.
- `LoginFragment` already routed verified profiles to three existing controllers, but no explicit role picker or account switch existed. Staff/admin access requires a trusted, matching active membership and center; only Customer is available through public signup.
- `MainActivity` installed an overlay and began the custom splash animation only from `setOnExitAnimationListener`. `WelcomeFragment` also hid its content until that overlay disappeared. This creates a plausible indefinite-overlay failure path if the system callback is skipped. A definitive cause of the reported launch requires Logcat and fresh-install testing.
- Secondary pages opened directly inside controllers while the bottom navigation retained its selected item. Background revalidation rebuilt controllers at Home. This caused mismatched navigation context and lost page selection.
- The supplied archive lacks `firestore.indexes.json` and `firebase.indexes.deploy.json` even though the previous conversation's deployment succeeded. The prior 13-index configuration is included unchanged. No server configuration was changed by the authoring environment.

## Implementation changes

- Keep native Java/XML, Activity/Fragment navigation and real repositories; no WebView, no fictional app records. Existing font and official logo retained. Midnight Nova dark palette defaults on fresh install, with persistent Light/Dark/System preferences. Native material layouts, gradients, vector icons, hero/profile cards, quick-action grid, two-column operational metrics, colored status labels, compact dual-action cards, filters and a real notification switch. Reuses the existing backend calls and editor dialogs rather than replacing them with static mockups.
- Start splash animation once from either the normal system callback or a posted fallback. A 3.5-second application-overlay watchdog removes it even if the animator completion is missed, provided the UI thread can run. Welcome remains visible under overlay; existing entrance animation retained. This is a candidate fix, not proof of device behavior.
- Role picker before sign-in, explicit expected role comparison after verified profile load, mismatched role signs out; existing profile/organization checks remain authoritative. Customer signup unchanged. Account switch signs out, closes controllers/dialogs/listeners, cancels account alert jobs and clears catalog cache. Add profile editing for all roles using existing own-profile update rule, theme settings and account switch in all account pages. Disable app backup/transfer of private app files.
- Selected nav synced to primary screen; secondary screens hide navigation and include visible back. Preserve scoped navigation context across configuration change/foreground session recheck, re-read data from server, discard previous user context on logout. Android system back uses existing dispatcher. Refresh is a compact icon. New confirmation dialogs are native. Some existing dialogs remain conventional Android modal layouts.
- Customer: active-token hero and live tracker shortcut, queue/booking/garage/AI shortcuts, next appointment and actual active vehicle summary, category filter and search, same-card queue/appointment actions, separate booking views, grouped QR actions, account/settings screen, notification toggle and categorized local/cloud inbox, disabled chat composer with honest pending AI message.
- Staff: operation hero, authorized service selection, selected-service waiting/completion/current bay metrics and shortcuts, existing scoped queue/date selection, token processing, guest/QR and visits, bay occupancy details, account/preferences.
- Admin: center hero, compact metrics from bounded authorized queries, shortcuts, catalog CRUD and queue opening in same card, team directory, bay configuration and slots in same card, operations lists, analytics date filter and metric tiles plus existing horizontal charts and CSV export. Counts marked '+' at the page cap, unavailable values shown as dash. No fake lifetime totals.

## Screen inventory (source-based, not device-tested)

| Role | Screen / destination | Route and business logic |
|---|---|---|
| Shared | Welcome, login / role picker, signup, reset, email verification, session check, profile, organization entry | MainActivity + WelcomeFragment + LoginFragment + AuthViewModel; Firebase auth and server profile/membership |
| Customer | Home | CustomerDashboardController; own tokens, visits, vehicles, notifications |
| Customer | Services / centers | OrganizationRepository and ServiceRepository, search/category filter |
| Customer | Queue join / tracking / cancellation / QR | QueueCustomerDialogs, CustomerQueueRepository, NovaPassDialogs |
| Customer | Bookings / appointment manage / QR | CustomerAppointmentDialogs, CustomerAppointmentRepository, AppointmentRepository |
| Customer | My Garage / vehicle editor / history | GarageEditor, VehicleRepository, ServiceRecordRepository |
| Customer | Notifications / account / appearance | NovaAlerts, NotificationRepository, AuthViewModel |
| Customer | Nova AI | Native pending-integration preview, disabled input |
| Staff | Home / assigned service | StaffDashboardController and membership-scoped ServiceRepository |
| Staff | Queues / tokens / call / bay selection / start / complete / no-show | QueueOperationsDialogs, QueueOperationsRepository |
| Staff | Walk-in / QR | WalkInDialogs, PassScannerDialogs, NovaPassDialogs, WalkInRepository |
| Staff | Visits / bay directory / available slots | AppointmentOperationsDialogs, AppointmentOperationsRepository, CounterRepository |
| Staff | Notifications / account | NotificationRepository, AuthViewModel |
| Admin | Home / organization editor | AdminDashboardController, CatalogEditor, AdminDashboardRepository |
| Admin | Services / create/edit/retire / open queue | CatalogEditor, CatalogManagementRepository, QueueOperationsDialogs |
| Admin | Team | Read-only authorized membership list, console provisioning |
| Admin | Operations / queues / tokens / visits / bays | Existing operational dialogs, BayEditor and repositories |
| Admin | Feedback / service records / audit | Existing organization-scoped repositories |
| Admin | Business analytics / CSV | BusinessAnalyticsRepository, AnalyticsReport, AnalyticsExportDialog |
| Admin | Notifications / account | NotificationRepository, AuthViewModel |

## Explicit remaining limitations

- This is not exact pixel-for-pixel parity: native screens use shared XML components and existing native dialogs; not every prototype panel, timeline, chart or bottom sheet is reproduced. No Android rendered screenshot is claimed. More device-level visual tuning is needed, including accessibility font scaling, keyboard, system bars and transitions. Native back gesture works through system back; no custom swipe-back gesture or pull-to-refresh dependency was added.
- Existing policies provide upper-bound waiting workload in live tracking, not guaranteed personal ETA; automatic bay selection, continuous occupancy streams and scheduled-visit/queue shared occupancy locks remain out of scope. Customer can see a bay reference from their token, not private bay documents. Native service catalog shows published fields only, not fictional recommendations or opening hours. Appointment cancellation releases slots; not all cancellations are retained in history.
- Staff/admin account creation and service assignment require trusted Firebase Console. No arbitrary privilege writes added. Some account preference options (e.g. device notification reminders) apply only to customer alerts. No guaranteed push; WorkManager remains best-effort. No historical utilization claims, no unbounded analytics or unique lifetime customer counts. Bounded dashboard metrics are not atomic snapshots.
- The Firestore cache is memory-only and server reads remain required for private data; do not claim full offline private CRUD. No new permissions or changes to security rules or dependencies. AI V2 training not included or modified, no model integrated, no fabricated response or score.
- Full Android SDK/Gradle build, emulator regression execution, PowerShell execution, physical device tests, visual parity and APK 16 KB verification not available here. The installer has not been executed in Windows in this environment. Follow the acceptance checklist. Fixes are candidate changes until tested.

## Actually executed checks

- JDK parser: 115 Java files, zero parse errors. Not Java type checking or Android compilation.
- XML parser: 100 XML files, including manifest; no malformed XML. Local resource reference scan: zero misses. Not AAPT2 or View Binding generation.
- Standalone JDK harness: 28 assertions passed for expected-role comparisons, account and membership rejection, waiting-bound and analytics smoke cases. Five new JUnit role-policy tests added, not run with Gradle here.
- Node syntax check of original `security-tests/rules.test.mjs`: pass. Existing 353 regression cases and dependency lock preserved byte-for-byte, not re-executed in this environment.
- Firestore rules SHA-256: `967a86ea68b231e1ce0e65eea216cdb94bc3b915035f8b7fce52e2f3c9c0c1d8`; regression source SHA-256: `22aa5e0b69dcb1e5213d230c6c880355fe42f37d13b9dcdf2cc5fbc77be8043f` (source archive bytes). Gradle app config and package-lock unchanged. Existing 13-index definitions retained.
- Verification and safe install scripts provided; no automatic cloud publishing or Git pushing. Archive integrity checked on packaging.
