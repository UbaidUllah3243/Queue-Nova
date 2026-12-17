# QueueNova · Midnight Nova Atelier
## Pre-AI engineering report · 17 December 2026

**Verdict.** The isolated Android candidate runs on the local 16 KB emulator. The main Customer, Staff and Administrator paths were exercised against the rule-protected demo backend. The [acceptance register](ACCEPTANCE_CRITERIA.md) records 32 local passes and 20 partial results among 52 original criteria. These counts distinguish verified pilot behavior from exhaustive acceptance. The remaining evidence gaps prevent unconditional sign-off. No production rollout, cloud migration, publication, external messaging or AI integration occurred.

## What shipped in the development branch

| Phase | Result | Source checkpoint |
|---|---|---|
| 2 | Native themes, common controls, bounded role navigation, Back and state restoration | a89f915 |
| 3 | Formation, Welcome, role selection, Customer registration, validation, verification, recovery, profile and edit guards | 13be570 |
| 4 | Customer Pulse, published centers, service discovery, queue position, visits, Garage and history | c5b8518 |
| 5 | Assigned workload, daily queues, walk-ins, arrival checks, visits, bay details and slot publishing | e71168e |
| 6 | Administrator operations, service and team management, audited recovery, scoped reports and CSV | 0b55da0 |
| 7 | Active-account guards, live invalidation, owned notifications, record detail and read-only catalog fallback | 92d5d80 |
| 8 | Font weights, reduced motion, haptic feedback, accessible headings and small-screen changes | fe02831 |
| 9 | Unavailable visual Nova surface with role directions, disabled input and send | f2448d6 |
| 10 | Cursor navigation, service history consistency, network handover, recovery focus, regression tests and evidence | See synchronization ledger |

The accepted Phase 1 base is `f50af89d6e6d4eee31f3875cb64b1a6888ecc43a`. The app retains Java 11, XML, min SDK 24 and compile and target SDK 37. No platform rewrite or model dependencies. See the [plan](IMPLEMENTATION_PLAN.md), [verification procedures](TEST_MATRIX.md) and [project history](PROGRESS.md).

### Cross-role results

- Customer registration used a unique fictional account and a real Auth emulator verification action. The app rejected unverified creation, invalid credentials and a false role. Profile edits kept the role. The vehicle test read back an edit, rejected a stale write and active archive, reactivated the idle vehicle and retained linked history.
- The Android queue journey used the same stored token across role changes. Staff called the FIFO head, verified arrival and started service. A wrong assignment, early start and second redemption were rejected. Administrator read actual occupancy. Completion released the bay, updated counts and linked Customer history and inbox. A second waiting token was cancelled and replay was denied.
- Appointment tests published two windows, booked, rejected a duplicate, moved with stable identity, cancelled and rebooked. Staff saw cancellation, checked in the current reservation and completed it. Administrator saw the hold and Customer saw completion. Transaction fixtures used an injected clock for rollover, expiry, carryover and missed windows.
- The additional configuration suite created a separate random synthetic center and deactivated that center only. It checked public center and service readback, eligibility flags, stale updates, bay assignment and retirement, membership suspension, 53 distinct feedback records, eight audit changes and loss of export authorization. The interactive centers, existing identities and historical records were retained.
- In-app notifications are server records. Local Android notices require opt-in and permission, use a generic private message and return through the authenticated inbox. WorkManager delivery is best effort. No production remote push service was configured. CSV is an aggregate report using the Android document picker. The authorization query and CSV values were exercised. The full storage-provider and cold alert tap matrix is pending.

## Autonomous Product Improvements

| Problem and user impact | Change | Evidence and limits |
|---|---|---|
| A sequence difference could misstate a place after cancellations | The command authority calculates the owner’s exact FIFO position and rejects missing or inconsistent state. The UI can say that a position is unavailable. | Android owner rank, foreign denial and five-token gaps. Still need visual evidence for every simultaneous milestone. |
| Duplicate refreshes could discard a Customer page or close a dialog | Keep Customer RecordFeed subscriptions, stop redundant invalidations and remove temporary access cards. Scope operator queries by role and coalesce changes. | Lifecycle and session tests. Full simultaneous UI soak remains open. |
| Long lists stopped at 50 rows | ServerPage advances from a server snapshot, checks the current UID and replaces the visible page. Added catalog, Staff visit and bay and Admin list controls. | Two distinct centers at test page size one, old cursor denied after switching, 53 feedback rows over two queries. Search applies to the visible page. |
| Interrupted users could mistake old service information for a current offer | Save only scoped public fields, identify the save time, expire snapshots, hide submission controls and recheck network status after handover. | Cache isolation, actual AVD connectivity loss and return. No offline mutation replay. |
| Fast Help navigation lost window focus | Update the existing dialog, announce the refreshed message and target dialog windows in tests. | First fast runs exposed two focus races. The no-capture regression passed after the changes. |
| Unverified privileged changes could cross account boundaries | Existing Staff only, versioned membership, service dependencies, inspected orphan repair, permission recheck after export selection. | Rules, hosted local authority and competing updates passed. Production provisioning stays separate. |
| Visual hierarchy and search hints were weak at enlarged text | Explicit Plus Jakarta weights, context-specific search prompts, accessible headings, labeled chart values, reduced motion and a contrast-safe orb. | Native captures, color calculations and sampled touch targets. Complete TalkBack and hardware checks remain pending. |

## Visual, accessibility and performance findings

[Screen mapping](SCREEN_MAPPING.md) enumerates 50 requests and 46 role-specific destinations. The local screenshots are under `build/final10/`, `build/network12/` and `build/platinum12/`. Use the ledger for individual filenames. Compared 49 route pairs with the validated dark references. The references use different fictional states and include demonstration chrome. Native controls use system dialogs, status bars, authenticated records and empty states. Onboarding finishes the profile before Garage. Help includes live recovery. Nova replaces scripted prompts with ordinary navigation directions. This was a qualitative review. No claim of exact overlay equality across all sizes.

Toolbar labels and 48 dp minimum bounds, headings, disabled input, selected tabs, nested Back and activity recreation were instrumented. Nine foreground and background pairs per theme measured at least 4.56 to 1 using sRGB relative luminance (`build/contrast10.log`). This does not evaluate every rendered state. No enabled accessibility service was available. TalkBack speech and traversal, large-font extremes and complete keyboard and modal coverage need further testing.

The emulator uses SwiftShader and lavapipe. A preliminary sample with captures flagged 43 of 46 frames. Without captures the last cumulative sample during the focus investigation showed 245 of 298 late frames, median 73 ms, 90th percentile 250 ms and 159,008 KB PSS (`build/performance10.log`). The runs differ in workload and duration. The separate restored-resolution launch sample flagged 66 of 70 frames, 121 ms median and 107,069 KB PSS in `build/restored13.log`. Frame pacing is a remaining risk. These measurements cannot establish hardware latency, memory stability, battery or thermal behavior. Pagination, coalescing and removing redundant rebuilding reduce work by design. No physical speedup is claimed.

The original Android splash drawable was fully transparent, leaving a blank interval during cold starts. The system now renders the Spark immediately. The custom drawing retains a visible mark under its strokes. A returning account now sees a progress message while its token is checked. The launch captures `build/spark1.png` and `build/spark10.png` confirm these states. They do not establish frame-by-frame motion quality.

## Build and regression record

- `build/jvm13.log` and XML results cover 199 JVM tests in 20 suites, zero failures, errors or skips, with forced task execution. `build/candidate13.log` includes both debug builds, unsigned release and lint. No lint errors. There were 134 warnings, including 99 unused resources, 17 API-dependent attributes, four compound drawable suggestions, four overdraw findings, three dependency notices, three numeric editor localization notices, two catalog suggestions, one vector warning and one plugin version notice. Retained older resources and pinned dependencies. No blanket suppression. Gradle and Java deprecation notices remain.
- `build/verify10.log` includes 12 static, 123 authorization and 85 transaction assertions. All passed. Three role listeners received revision 2 then 3. Twenty duplicate pairs and 20 competing allocations passed with nine call and eleven booking wins. Synthetic migration had seven sources, four drafts and three exceptions, zero replay additions and four restored. The 353 historical v1 checks belong to Phase 1, outside these totals.
- `build/config10.log` adds four groups of real command and rule checks. `build/outages10.log` records four successful separate probes covering Auth, Firestore, command failure and restored direct operation. The debug build has no production fallback. The emulator hub, fixture rules marker, server owner read, negative reads and unsigned command rejection were checked again after interruption.
- Across Phase 10, 21 distinct Android test methods passed. The first ten had two transient sign-in failures before writes. Both passed on retry. The remaining eleven passed separately. The subsequent 19-test runs exclude the two already completed mutating journeys on this retained fixture. The [test index](TEST_MATRIX.md) separates these runs and the focus and network failures from their corrections. No failure was counted as a pass and no repeated assertion was counted as another journey.

- The final installed run passed 19 of 19 selected tests in 85.76 seconds including actual airplane mode, saved browsing and reconnection (`build/direct13.log`). Zero final selected failures or skips. The two completed transactional journeys were not replayed on that exact APK. The 360 dp Platinum pass on the preceding build passed all three role tests with enlarged text and animation scale zero. The full-screen cold launch at the original resolution took 4175 ms with no matching fatal, ANR or mapping warning in the scoped log. An immediate post-install launch intent overlapped the package update, so the separate cold start in `build/startup13.log` is the launch evidence.

The extended `build/config13.log` run passed six groups including a five-token independent queue ledger. At capacity, the sixth admission was denied. Rank moved from 3 to 2, 1 and 0. After transfer to an assigned bay, three independent rule-scoped listeners observed revisions 2 through 6 through proof issuance, arrival, service and completion. Replaying completion produced one history entry. The final ledger had three cancelled, one missed and one completed token, no waiting token and no occupied bay.

## Artifacts and compatibility

| Local file | Bytes | SHA-256 |
|---|---:|---|
| `app/build/outputs/apk/debug/app-debug.apk` | 17,340,226 | `53db9f0538598a84917073ba01a25dc773de40d3d1b0aa7d73247b4f459a425b` |
| `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | 620,336 | `538e8f8d8527de15c33675d119693a1f0b0d4dd97a79be8b9a8969efd5c4837d` |
| `app/build/outputs/apk/release/app-release-unsigned.apk` | 12,681,905 | `30aa6976e1464a0fc7a119bb8dd193444f75ddecf1a2a5bc805ce48072ba0a52` |

Use `com.ubaid.queuepilot.local` for the isolated demo. Installed base APK hash matched the debug artifact. All three APKs passed ZIP alignment. Each app APK contains libdatastore_shared_counter.so for arm64-v8a, armeabi-v7a, x86 and x86_64. All nine LOAD segments per app passed at 16384 bytes with compatible offsets. See `build/abi13.log` and `build/align13.log`. Actual execution was on API 37 x86_64 at 16384 bytes. ARM64 verification was static only. The unsigned `com.ubaid.queuepilot` artifact is for inspection. The production command endpoint is disabled. No APK or capture was uploaded. The original AVD display, density, animation and font settings were restored. The running Firebase emulators and command authority passed the final read-only health check.

## Reproduction, production and hardware

Follow [README](README.md). On a running session check `node security-tests/ready.mjs` first. For a new independent checkout run Verify with dedicated ports free, then Start, Seed, Serve and Install in the documented terminals. Use Device only on a fresh synthetic session. The debug client uses 10.0.2.2 for Auth 9299, Firestore 8085 and commands 8189. The host services bind loopback.

The [migration contract](FIREBASE_MIGRATION.md) covers a separately authorized HTTPS authority, verified production tokens, revocation, IAM, secrets, rules, indexes, backups, ledger replay, staged cutover and rollback. Rehearse peak contention and reconnect storms, estimate reads, hosting, backup, messaging and monitoring costs, and agree on production policy and service limits before provisioning. Free emulators support local work. Obtain separate authorization for cloud changes, real data, signing, privacy review, store testing and publication.

Physical checklist remains open for ARM64 at 4 KB and 16 KB, min SDK and modern devices, camera permission denial and manual fallback, real low-light QR focus, haptics, TalkBack, display scaling and keyboards, background notification consent, cellular handover, battery, sustained performance and thermal behavior.

**AI freeze.** NovaIntelligence is an unavailable status and presentation boundary. Neither the UI nor phase completion authorizes an integration. No models, training, preprocessing, inference, intent routing, assistant actions, generated replies or external AI service were added.

## Source inventory and synchronization ledger

The application candidate `107719d18bfa1e9dd5ffe2e1b2517bbb7748a5b0` matched local HEAD, upstream and the remote branch after its push. The extended test and handoff update do not change app sources or binaries. The table below lists files added and changed since the accepted Phase 1 commit. Paths are relative to the repository root. For the live checkout use `git diff --name-status f50af89..HEAD` and `git log --oneline f50af89..HEAD`. All development checkpoints use the existing private origin and only `feature/atelier-native`. The final documentation commit cannot contain its own ID. The handoff gives its local and independently verified remote hashes.

| Folder | Added | Modified |
|---|---|---|
| `.` | `PRE_AI_FINAL_REPORT.md` | `ACCEPTANCE_CRITERIA.md`, `AGENTS.md`, `FIREBASE_MIGRATION.md`, `IMPLEMENTATION_PLAN.md`, `PROGRESS.md`, `README.md`, `SCREEN_MAPPING.md`, `TEST_MATRIX.md`, `firestore.indexes.json` |
| `app/src/androidTest/java/com/ubaid/queuepilot` | `IdentityTest.java`, `WorkspaceTest.java` | `LocalWorkflowTest.java` |
| `app/src/main/java/com/ubaid/queuepilot` | — | `MainActivity.java` |
| `app/src/main/java/com/ubaid/queuepilot/fragments/admin` | `OperationsEditor.java` | `AdminDashboardController.java`, `AnalyticsExportDialog.java`, `CatalogEditor.java` |
| `app/src/main/java/com/ubaid/queuepilot/fragments/auth` | — | `LoginFragment.java`, `WelcomeFragment.java` |
| `app/src/main/java/com/ubaid/queuepilot/fragments/customer` | — | `CustomerAppointmentDialogs.java`, `CustomerDashboardController.java`, `QueueCustomerDialogs.java` |
| `app/src/main/java/com/ubaid/queuepilot/fragments/shared` | — | `AppointmentOperationsDialogs.java`, `NovaPassDialogs.java`, `PassScannerDialogs.java`, `SharedAccount.java`, `SharedInbox.java` |
| `app/src/main/java/com/ubaid/queuepilot/fragments/staff` | — | `StaffDashboardController.java` |
| `app/src/main/java/com/ubaid/queuepilot/notifications` | — | `NovaAlerts.java` |
| `app/src/main/java/com/ubaid/queuepilot/offline` | — | `ConnectivityMonitor.java` |
| `app/src/main/java/com/ubaid/queuepilot/repositories` | `ServerPage.java`, `WorkspaceObserver.java` | `AppointmentRepository.java`, `BaseRepository.java`, `BayManagementRepository.java`, `OfflineCatalogRepository.java`, `RecordFeed.java` |
| `app/src/main/java/com/ubaid/queuepilot/viewmodels` | — | `AuthViewModel.java` |
| `app/src/main/java/com/ubaid/queuepilot/views` | `AtelierMotion.java`, `NovaIntelligence.java`, `WorkspaceNavigation.java` | `NovaFormationView.java`, `NovaWorkspaceUi.java` |
| `app/src/main/res/color` | — | `dash_navigation_tint.xml` |
| `app/src/main/res/drawable` | `atelier_orb.xml`, `atelier_orb_mark.xml`, `atelier_orbits.xml`, `ic_atelier_scan.xml` | `bg_nova_formation.xml`, `bg_nova_hero.xml`, `ic_nova_splash_placeholder.xml`, `ic_queuenova_logo.xml` |
| `app/src/main/res/drawable-nodpi` | `atelier_motorcycle.webp`, `atelier_pickup.webp`, `atelier_sedan.webp`, `atelier_suv.webp` | — |
| `app/src/main/res/layout` | — | `dialog_nova_pass.xml`, `fragment_login.xml`, `fragment_welcome.xml`, `item_customer_timeline.xml`, `item_dashboard_card.xml`, `item_nova_filter.xml`, `item_nova_metric.xml`, `item_nova_profile.xml`, `item_nova_section.xml`, `item_nova_setting.xml`, `item_nova_shortcut.xml`, `item_nova_toggle.xml`, `layout_admin_workspace.xml`, `layout_customer_workspace.xml`, `layout_nova_chat_preview.xml`, `layout_staff_workspace.xml` |
| `app/src/main/res/menu` | — | `menu_dashboard_admin.xml`, `menu_dashboard_customer.xml`, `menu_dashboard_staff.xml` |
| `app/src/main/res/values` | `atelier.xml`, `atelier_components.xml`, `intelligence.xml`, `workspace_status.xml` | `colors_nova.xml`, `colors_web_ui.xml`, `dimens_components.xml`, `strings.xml`, `strings_auth.xml`, `strings_native_v2.xml`, `strings_qa_labels.xml`, `strings_web_ui.xml`, `strings_welcome.xml`, `styles_navigation.xml`, `themes_splash.xml` |
| `app/src/main/res/values-night` | `atelier.xml` | `colors_nova.xml`, `colors_web_ui.xml` |
| `security-tests` | `workspace.test.mjs` | `transactions.test.mjs` |
| `security-tests/authority` | — | `commands.mjs`, `configuration.mjs` |
