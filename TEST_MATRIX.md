# QueueNova | Verification procedures and regression matrix

## Landscape review · 21 December 2026

Use -e evidence yes -e targets yes -e keyboard yes with WorkspaceTest entry, customer, staff and administrator. Restore default display and IME settings in finally. Select only the current run's capture names. Adb pull includes older files. Use a fresh output directory, validate timestamps and pass pixel dimensions, excluding the transient splash.

Run `python scripts/Check-WorkspaceTargets.py build/land44 1272x585 entry-invalid s1-manual` to reproduce the old dialog defect. The two screens yield six clickable accessibility nodes, one flag, exit 1. Each .targets file covers laid-out activity controls even behind a dialog. The .txt file records visible active-window geometry and label presence without contents. They are different populations. Exit 2 indicates possible scroll fragments requiring review. Exit 0 only covers these measurements. Check accessible order, actual label meaning, scroll reach and spoken feedback separately. A secure editor remains hidden from screenshots.

The checker also reports missing evidence and empty click sets. On fix47 the original two-screen command returned 0 with six active clicks. admin48 repeated admina-home with seven active clicks, exit 0. land44 alone had no tree for that screen.

The wide46 profile includes 20 account and return cycles per role with -e frames yes -e stress yes -e platinum yes. In Administrator, Staff and Customer order the janky and total frame pairs were 260/293, 269/313 and 185/201. All 60 cycle files recorded one root. Heap ranges in MiB were 11.1–18.7, 12.5–20.5 and 12.6–22.8. A Gradle build overlapped part of the run. Retain the slow results and compare with unloaded physical hardware.

build47, install47, release47, align47 and abi47 are the December 21 build records. Use the hashes in PRE_AI_FINAL_REPORT for these files. Build included the 12 static checks, 215 JVM tests in 23 suites with zero failures, errors or skips, and lint with zero errors and 123 warnings. Rebuilt the unsigned package after the debug checks. Rechecked variant separation, four ABIs and all three APK alignments after assembly. The earlier December 19 debug, test and unsigned hashes begin f41e5651, af484ad9 and de4bd0ed respectively.

### Distinguish app state from a visible Android window

full49 ran against the owner's fresh fictional demo. The full instrumentation command with the camera, details, keyboard, targets, evidence and catalogOffline options at 390 dp returned **20 passes and 3 failures in 208.51 seconds**. The two writing journeys, Administrator, onboarding assertions and lifecycle cases completed. Entry and Customer could not open the IME and Staff reported RootViewWithoutFocusException. Exclude the black captures from visual evidence, including onboarding. The Android input log showed SHOW_SOFT_INPUT failing at PHASE_CLIENT_VIEW_SERVED, despite the enabled AVD keyboard setting.

When a resumed activity has no input, compare `adb -s emulator-5554 shell dumpsys input` with `adb -s emulator-5554 shell dumpsys window`. Check the actual FocusedWindows entry, a visible surface and input focus events. Here the guest reported no focused window and NOT_VISIBLE for both QueueNova and the system Display settings. Both surfaces were drawn but hidden. The launcher still took focus. Cold and hot app starts, no animation and a display sleep and wake did not restore input. Do not accept am start status or a hierarchy alone as proof of visibility. Do not replay the two writing journeys on the same fixture.

After verifying the fault in system Settings too, rebooted only emulator-5554. The system UI, phone and other guest processes encountered startup timeouts. Resumed after the Wait action and verified FocusedWindows for MainActivity. The first cold launch after boot took 17,121 ms including guest startup contention. retry50 failed before tests. Android recorded a BIND APPLICATION ANR for the local instrumented process at 08:09:08, after process start at 08:08:39 and AndroidJUnitRunner newApplication at 08:09:05. No exception in app code was identified. The failure remains part of the run history. Treat startup on a loaded guest separately from the measured account-navigation cycles.

retry51 passed Entry in portrait, including the keyboard. Staff reached camera denial, manual input and Back from the unavailable panel before a system UI input dispatch timeout. The Android System UI ANR window took focus at 08:12:28. Staff then failed to find a focused root, Customer could not open the keyboard. Use retry51/entry-invalid and entry-keyboard for the visible Platinum login message. Treat subsequent captures behind the system dialog as invalid.

retry52 attempted Staff and Customer with reduced motion. Both remained blocked when the same system dialog returned after Wait. Android replaced the unresponsive emulator System UI process through its error dialog. The verification used one guest, one installation of the corrected APK pair and no changes to Firebase services or rules.

retry53 passed 2/2 in 116.484 seconds with motion restored. At 585 × 1268 pixels and density 240 use WorkspaceTest#staff and WorkspaceTest#customer with camera, details, keyboard, evidence, targets and catalogOffline set to yes. Verified camera denial, manual validation, tab and filter restoration, offline read-only Services and live return. Combine these two results with Entry from retry51 and 20 passes in full49 for 23 distinct passes on the same binary. Do not count earlier successful runs again. start54 recorded a 4,928 ms cold launch, followed by InputDispatcher and ViewRootImpl focus and 4/4 janky frames in a small sample. No second app ANR appeared after retry50. The guest retained its original size, density, font, animation, keyboard and permission settings. Direct transport had no reverse mappings.

## Final candidate checks · 19 December 2026

### Installed artifact and service recovery

The existing AVD had booted with a stale installed package. The mismatched package was excluded from testing. Use Atelier Install after a snapshot restore. It now fails if either installed base.apk hash differs from its local artifact. This uses the single-APK development build. No additional reverse mapping is required in direct mode. The owner had already reseeded the emulator. No service restart or reseed occurred in this run.

The rule hash was 2918f9850ea98b0ed63cf708c704aadc1f74c13ed31c6b50d9ba55788a3867e3. All four services listened on loopback. The UI returned HTTP 200 and ready.mjs checked the loaded marker, owner, private denials and unauthenticated commands. Atelier Outages temporarily rebuilt for reverse ports, removed each of Auth, Firestore and authority access in turn, and passed all three failure cases plus restored transport. It removed its own mappings, rebuilt for 10.0.2.2 and reinstalled both APKs. Use outages41.log for the installed hashes and full42hash.log for the test identity. The earlier build41 hashes precede that round trip.

Use align42host.log and abi42host.log for the actual direct artifacts after restoration. The sandbox SDK lookup failed in an earlier wrapper, so discard align42.log. The host rerun used the installed SDK with fail-fast error handling. The Debug, Android test and unsigned inspection APKs all passed zipalign -c -P 16 4 and all native library LOAD alignments were 16,384 across the four packaged ABIs.

### Direct candidate results

* build41.log and release41.log cover the build and unsigned assembly. outages41.log records four transport passes, the restored direct install and a 2,627 ms cold start with no scoped crash or ANR.
* full42.log passed 23/23 in 127.172 seconds, including queue and appointment writes through history, picker, denial, alerts and lifecycle. Use a fresh isolated fixture for the full writing journeys. Do not replay over existing offers. WorkspaceLifecycleTest started and stopped each role 20 times. Customer held two registrations, Staff four or eight depending on selected service and Administrator eight. Duplicate selection did not accumulate listeners. Stop and destroy cleared every tracked registration. Heap retention needs separate measurement.
* For keyboard reproduction use WorkspaceTest#customer with -e keyboard yes -e targets yes -e evidence yes and enable the software keyboard on the AVD. ime39 failed before the fix. ime40 passed after correction. large42.log passed the three role methods in 77.064 seconds at 320 dp and 200% text in Platinum.
* pulse43-host.log passed eight groups and pulse43.log passed the live Android observer in 57.568 seconds. Compare pulse-called, pulse-arrived and pulse-past in pulse43. The separate repeats are excluded from the 23-test total. The December 21 restart preserved both installed hashes and readiness passed again.

## Phase 10 closure evidence · 18 December 2026

The action and evidence columns in the original ledgers below still apply. Results in this section supersede earlier snapshots. All log and capture paths are relative to the ignored build directory. A replayed case counts once.

### Evidence carried across the shutdown

* The pending review covered 44 files before the last control fixes. The subsequent 45-file review matched after interruption. Origin still pointed to 9558fd4. No code or seed rollback.
* The directly installed debug APK at 115382db6a06eb74d45263ceefa1e8b887b3965ac5a7260bcd4d5cb56c1a920b passed all 22 tests in core20.log in 125.071 s. Includes vehicle and queue through completion, appointment booking, move, cancellation, rebooking, validation, release, restored dashboard and inbox, picker cancellation, keyboard, system appearance, saved catalog, reconnection, and alert opt-out. The unique newly registered account used its own reset code, checked reuse and verified that only the replacement password worked. The address and codes are not evidence to publish.
* pulse21.log and pulse21-host.log passed with Android C2 observing paced commits on a separate synthetic center. The screen changed through ranks 3, 2, 1, 0, called, arrived, serving, finished and Past. Each client observed token revisions 2–6, appointment revisions 1–3 and 1–4. Replayed finishes produced one history entry per record. Coverage combines authorized REST commands, three independent Firestore clients and an Android UI. The three role screens were not simultaneously displayed.
* disposable16.log used the Security action in an ignored local copy with all seven loopback ports shifted by 10000, including the matching port guards. The working suite kept its own data. The temporary run stopped after the tests. All 12 static checks, migration replay (7 sources, 4 mapped, 3 exceptions, no duplicates, 4 restored), 123 authorization checks, 85 transaction checks, 20 duplicate pairs and 20 allocation races passed. Nine calls and eleven bookings won. The original service passed ready.mjs again. Do not point destructive test runs at an interactive suite.
* The 106-item catalog stress test continued from a deactivated cursor, excluded the unpublished row and returned 50, 50 and 6 distinct items. Feedback pagination resolved 50 and 3 records. Eleven authorized event links matched the underlying records. The final center retirement denied the export authorization query.
* ac320m failed on two offscreen controls and a partially hidden Connection action. The test now scrolls and the dialog places the check above a scrollable explanation. cx390m and cx320p first failed the administrator export assertion because a historical token had no measured service start. Report coverage now distinguishes known outcome from unavailable duration. The 320 dp administrator rerun dx320p and 390 dp core20 passed. cam20 failed to locate the OS button after scanner rotation. cam21 passed cancellation with permission on the virtual scene. The denial test now reacquires the permission window.
* Geometry captures report both clipped accessibility bounds and the full native controls in .targets files. Four chart bars measured 56 × 42 dp when empty. The new minimum height is 48 dp. The permission-protected pass entry masks screenshots by design. The camera permission sheet and focusable hierarchy remain separately inspectable.


### Verification after the interruption

The port, UI, rules and ownership checks passed against the original running suite. No additional seed or service restart. core25install.log records Atelier Install, 16 KB and direct startup. core25hash.log identifies the installed application. core25.log ran all 22 instrumented cases in 169.579 s. Two checks failed. A fixed 1.8 second wait captured a null document picker root on cold startup. The emulator also had show_ime_with_hard_keyboard set to 0. Wait for the foreground package and actual IME visibility. Set show_ime_with_hard_keyboard to 1 only for the keyboard test and restore 0 in finally. target26 passed entry and camera denial. It found a second failure when Espresso sent Back to the activity under the export dialog. admin27 explicitly cancelled that dialog and passed including all chart bounds. The original app APK was unchanged throughout the test-only reruns. All 22 distinct cases passed across these runs. The earlier core20 pass is historical, not an extra 22 successes.

pulse25 and pulse25-host passed the instrumented observer and all eight backend groups. Confirmed QR presentation at call, its removal immediately after verified arrival and during service, and an issue date on Past. The record advanced through 3, 2, 1 and 0 ahead, called, arrived, serving and completion. Independent listeners, duplicate submission and release checks passed. Android, Firestore listeners and host commands used separate authenticated sessions.

### Metric reconciliation and chart targets

Before and after the two Android writing cases, an independent administrator rules-test client read the A/wash tokens, visits, counters, service records and queues from the server in pages of up to 50. All five collections fit one page each. Group status by createdAt for issues, startTime for visit cohorts and completedAt separately for finishes and history. Derive inclusive start and exclusive next midnight independently in UTC+05:00. See pre24.log and after25.log. The 1-day issue count changed from 0 to 2, with one cancellation, one token finish, one visit cancellation, one visit finish, two history entries and one occupied bay of four. No waiting, called, serving or checked-in records remained. Both longer windows went from one to three issues, two completions and one missing service start. The 7-day daily series was 0, 0, 0, 1, 0, 0, 2. Customer and Staff status, Staff Today 0 waiting and 1 completed, the queue counter 2/1, Administrator 2 issued, 1 token and 1 visit finished, 1/4 bays, Insights 3 and 2, missing duration 1 and the daily table agreed. See core25/s1-home, admina-home, admina-admin_analytics, admina-daily and LocalWorkflowTest. The 30-day value has an independent server and Java oracle. The screenshot is for 7 days.

The core25 run produced 48 target files with 643 control instances and no undersized bounds or unlabelled entries in the sampled hierarchies. Repeated toolbar controls count once per capture. Seven chart columns measured 56 dp wide and 48, 48, 48, 85, 48, 48 and 129 dp tall. The Android test separately requires a name, focusability, clickability and at least 48 dp on both axes for every column. The recorded daily table was compared with the server counts and independent tests compare the CSV.

### Notification tap, identity and process checks

On the unlocked API 37 demo AVD first record the current POST_NOTIFICATIONS permission and flags. Grant temporarily on the local app. Launch the AlertLifecycleTest method with -e leaveAlert yes. Use Home then am kill of the background .local process, confirm no PID and expand the system shade. Locate the generic QueueNova update by accessible text and tap it. Verify current identity before rendering private records. Compare task restoration after background eviction, change orientation and press Back. Repeat with the process alive. Run the normal method to sign out, cancel the notification and confirm the other account has no retained alert or data. Restore the permission and flags. Do not include the local dumps in Git.

alert27 began with no process at tap, launched MainActivity, checked identity and restored the Notifications screen after a second process eviction. The initial snapshots caught startup and verification. The restored screen and landscape state both showed Notifications. Back reached Customer home. alert28 did not meet the no-process precondition. Its cleanup passed and it contributes no cold-tap result. alert29 showed the same PID before and after the warm tap, the authorized inbox, 14 unread and keyboard traversal to Profile. A later explicit launcher invocation in this run reached Customer home, with Notifications underneath on Back, unlike the retained task in alert27. Preserve the distinction between relaunch and restoring an existing task. Both retained the verified identity. The alert is a generic inbox prompt. Linked events use record-specific authorization inside the app. No remote sender was used.

### Frame pacing and resource observations

The software-rendered API 37 AVD ran at a temporary 390 dp viewport. core25install.log recorded 6,972 ms cold start after boot and package replacement, with no scoped app crash or ANR. Android logged launcher, Telecom and System UI timeouts during the earlier cold boot. The first install attempt saw an offline AVD. It did not run any app tests. These incidents and loss of the host audio playback buffer limit performance and assistive audio conclusions.

perf26 ran all three role journeys with animations enabled, no screenshots, normal font and system dark appearance. Each named capture uses UiAutomation to reset and read package gfxinfo after idle, and records managed heap used. Over 121.701 s, 63 intervals contained 1,724 frames of which 833 were marked janky by Android. These are interval totals with short sampling windows and include instrumentation work, transitions, app callbacks and emulator scheduling. They do not constitute a production benchmark. Use the first Janky frames line, excluding the legacy counter, and the CPU frame percentiles.

| Interval | Janky / rendered | Median / 95th percentile in ms |
|---|---:|---:|
| Administrator home including launch | 56 / 162 | 32 / 250 |
| Staff home | 44 / 84 | 48 / 350 |
| Customer home | 40 / 67 | 57 / 250 |
| Nested scrolling, Admin | 14 / 36 | 32 / 150 |
| Nested scrolling, Staff | 11 / 42 | 32 / 53 |
| Nested scrolling, Customer | 14 / 38 | 34 / 48 |
| Administrator Insights | 10 / 27 | 38 / 93 |
| Staff manual pass dialog | 43 / 87 | 31 / 150 |
| Customer record detail | 13 / 15 | 81 / 117 |
| Explicit theme change | 41 / 72 | 46 / 150 |
| Follow system | 18 / 28 | 73 / 400 |
| Separate Pulse arrival | 5 / 13 | 40 / 65 |

Five account and Back cycles per role showed managed heap samples between 11.8 and 20.0 MiB. All three series fell at least once. These readings do not prove absence of leaks or count every subscription. The separate paced run pulse25 recorded 94 janky frames among 193 across ten intervals, including captures and launch. The UI uses nested scroll surfaces and native dialogs in these flows. No separate RecyclerView or bottom-sheet benchmark applies. Nova Motion is included in launch and transition intervals. The earlier reduced-motion grid skipped Formation. Neither the different renderer nor the historical samples provide a controlled before/after comparison.

App-side changes avoid the redundant first dashboard render, repeated IME work, unnecessary welcome overdraw and eager inflation of the entire inbox. Live callbacks check the current session, and workspace observers detach registrations on stop. Frame misses remain substantial, even on small scroll samples. Reproduce on stable accelerated hardware with a system trace spanning layout, render thread and GPU completion before attributing them to any one source.

### Suspension during export

After Atelier Install on the isolated AVD with no other instrumentation or document picker active, use `node security-tests/avd-revocation.test.mjs`. A new fictional administrator and private test center are created solely for this run. Their profile, membership and center are suspended while the Android chooser is in front. The host cancels the picker, then the Android test waits for Access unavailable. The expected outcome is focused recovery with no old chooser controls. No export is written. The synthetic fixture helper uses a privileged emulator setup context. Application reads and actions run as the new user against the actual rules.

revoke31 reproduced a still-visible export prompt on the blocked screen. revoke32 passed after scope checking, but final32 passed only 12/13 because authorized cancellation also removed the prompt. Mode.VERIFY briefly looked like an idle account awaiting verification. A foreground check now starts busy immediately. The chooser is disabled during revalidation, re-enabled for the same authorized scope and dismissed for lost access. The save callback checks revocation as well as the current account and server authorization. revoke33 passed in 19.822 s, showing a focused recovery screen with no previous dialog. Normal administrator cancellation passed on the same installed APK. See revoke33install, revoke33hash, build33, release33, abi33 and align33 logs. The 6,005 ms cold launch had no scoped startup crash or ANR.

stress32 separately exercised -e frames yes -e stress yes on the administrator account before the pending-state correction. Twenty Profile and Back round trips produced 221 janky frames of 560, one visible view root per cycle, and 11.2–19.4 MiB of managed heap in use. These are samples, without an exact subscription count.

### 18 December candidate

The installed SHA-256 in revoke33hash.log was 2885c4b77d053271a2b95cf4a6415563ca42eded71b74061b76f585ba198dab8. final33.log passed 20/20 cases in 158.272 seconds including all five WorkspaceTest methods, AlertLifecycleTest, identity, session, app configuration, cached catalog and the transport, cursor and inbox tests. All 61 measured hierarchies contained 771 full clickable control observations. No undersized control or missing name was flagged. The associated Staff ID label was recognized. The seven bar sizes agreed with core25. This includes normal picker cancellation, IME, scanner denial, offline catalog and reconnect. The two state-writing LocalWorkflowTest methods had already passed in core25. Their shared bay and time-window data was preserved. They are counted only once in the 22 distinct successes across closure revisions.

Run `node security-tests/avd-catalog.test.mjs` on an idle installed demo AVD after the revocation check. It creates a unique center with 251 active services, one inactive service, a Staff identity with two assignments and three distinct bays. The real Android customer searched for that center, checked all 251 expected names on six pages, scrolled every page and advanced past records 049, 099, 149, 199 and 249. Previous and subsequent page boundaries were excluded. Record 250 was the single final result without another Next page control. The inactive 251 was absent. Staff switched to the second service. Only its available bay remained, excluding the first and the unassigned service's bay. scale34.log passed both checks in 43.697 seconds. The fixture was retired. This test extended only the instrumentation APK. Its SHA-256 was c6d4f56dac2d9819d4e3a6864e77a6690bd83deee8b6a1cb1893af4ea797b81d, and ZIP alignment passed again. These are additional scenarios under existing test methods.

The six scale34 page samples reported 98 of 190 frames janky, including startup on the first page. Managed heap ranged from 16.5 to 24.0 MiB without forcing garbage collection. Page replacement bounded the visible set at 50. The measurements do not establish retained memory or listener counts.

pulse34 on the final app passed in 68.098 seconds. All eight host groups passed again. The called, arrived and Past images confirmed the removal of the invalid QR action and distinguish two Q-004 records by time. A final launch from the restored AVD configuration reported 4,913 ms. Android marked 11 of 32 frames janky and reported a 1,200 ms 95th percentile on that short cold sample. The filtered app log and event buffer showed no QueueNova crash or ANR. The emulator reported completed boot and 16 KB pages. No size or density override, reverse mappings or accessibility service remained. Camera and notification permissions returned to denied, local-network access remained granted. The running headless AVD's transient boot configuration reports 720 × 1600 at 480 dpi. No AVD configuration file was edited. The standard AVD defaults apply on its next normal start. All four host listeners remained on 127.0.0.1. The UI returned 200 and ready.mjs passed again.

### Staff suspension during capture

Use an idle sdk_gphone16k_x86_64 emulator with a virtual scene and record the initial camera grant and flags. Grant CAMERA temporarily to com.ubaid.queuepilot.local, run `node security-tests/avd-catalog.test.mjs --scanner` and restore the original grant and flags in finally. The host observes the QueueNova CaptureActivity before suspending the temporary Staff profile, center and membership, then exits scanning. scan35 passed in 24.627 s. The blocked-account heading regained window focus, no manual pass dialog survived, the new test center was retired, and camera permission returned to denied. The test-only APK after adding this variant passed ZIP alignment with SHA-256 7f06d9b869c6ef26b3bd13d9457bef745669a22beab1fd22ce1da5d7f579d073. No application source changed after 2ed9e0e.

The non-scanner variant passed again on this instrumentation APK in 42.916 seconds in scale35. Each invocation retires its own scope.

### Reproducing the final checks

Use PowerShell from the checkout. Keep the demo backend on loopback. Use the existing AVD and first verify the serial, boot completion, unlocked user, page size, disk, permissions and settings. Use `adb devices` and the loopback port inventory for 9299, 8085, 4200 and 8189, start only missing services with Start and Serve in separate consoles, and run `node security-tests/ready.mjs`. Seed only a verified empty disposable project. Use Build and Install with the documented JDK. Compare Get-FileHash for the debug build with sha256sum of the installed pm path. Never install the unsigned production artifact.

On a fresh demo only, use `adb -s emulator-5554 shell am instrument -w -e camera yes -e details yes -e evidence yes -e keyboard yes -e targets yes -e catalogOffline yes com.ubaid.queuepilot.local.test/androidx.test.runner.AndroidJUnitRunner`. The two writing journeys use real queue and appointment state. Do not loop this command against retained records. Use -e class with the specific test or method for reruns. Pull /sdcard/Android/data/com.ubaid.queuepilot.local/files to a fresh ignored directory, compare timestamps and reset only settings changed for the test. For the observer run start WorkspaceTest#customer with -e observeQueue yes -e frames yes -e evidence yes. Wait for a fresh pulse-ready.png, then run `node security-tests/workspace.test.mjs --observe-device` on the host. For motion, use each WorkspaceTest role with -e frames yes without screenshots. Measure startup separately with am start -W and gfxinfo. Inspect focused actions, TalkBack highlighting and actual IME position as well as hierarchy assertions.


---

## Integrated pilot · 17 December 2026

[Engineering report](PRE_AI_FINAL_REPORT.md) records the candidate identity. [Screen ledger](SCREEN_MAPPING.md) covers each route and [acceptance register](ACCEPTANCE_CRITERIA.md) retains each original expected result. Local evidence is under the ignored build directory. The initial test failure, retry and subsequent version are separate observations.

| Journey | Verified evidence and result | Remaining checks |
|---|---|---|
| Identity | WorkspaceTest created a random fictional account, consumed only its own Auth emulator email action and saved the verified profile. IdentityTest covered duplicate registration, reset request, wrong role and profile edit with restoration. Each role reached its home. | External email, complete reset link and background revocation permutations |
| Garage and discovery | Customer selected a center, loaded Wash A and switched appearance. LocalWorkflowTest created a vehicle, edited it, rejected stale edits and an active archive, then archived and reactivated it after completion and checked linked history. ServerPage rejected a cursor after switching accounts. | Multiple simultaneous catalog edits and deep-page visual permutations |
| Queue | Android opened the day if needed, joined, checked rank and assignment, rejected foreign access, called, verified a scoped proof, rejected double redemption, served, checked Admin occupancy and totals, completed, checked history and marked the matching message read. A new waiting token was cancelled and duplicate cancellation denied. Transactions 23–37 and 64–73 cover competing calls, next-day expiry, guest privacy and carryover. | One uninterrupted three-device overnight observation and real camera |
| Appointment | Android published offers, booked, rejected duplicate booking, preserved ID during move, cancelled, checked Staff readback, rebooked, verified, held the bay, completed and checked notifications and metrics. Transaction checks 38–56 and 74–83 include conflicting reservations, invalid moves, pass expiry and protected history. | Sustained calendar rollover on hardware |
| Configuration | workspace.test.mjs used the running loopback command server. Customer saw authorized changes, stale revisions failed, linked Staff read its assigned bay, suspension took effect, retirement removed public visibility, and the scoped audit query was denied after center deactivation. Feedback pages had 50 and 3 distinct entries. Transactions 57–58 cover orphan repair. | Full editor and stale-modal permutations |
| Insights | OperationalMetricsTest and AnalyticsReportTest, server reads at 1, 7 and 30 days, sum of daily values, service filter and CSV content without vehicle ID. Readiness for saving checked in WorkspaceTest. | End-to-end Android document provider, cancellation and simulated write failure |
| Recovery and inclusion | Four transport probes. Cache persistence, identity separation, expiry, clearing, Back, recreation, Help and real appearance change. System animation bypass and 48 dp toolbar checks. | Complete TalkBack, device permission, eviction and keyboard grid |
| Pre-AI | All role journeys checked unavailable content, disabled input and send, ordinary navigation and permanent separation. Native package evidence in report. | Hardware, deployed services and signing are outside the pilot |

### Evidence index

- `verify10.log` contains 12 static checks, the migration rehearsal, two seeds in a disposable suite, 123 rules assertions, a shared revision, 20 duplicate pairs, 20 call versus booking races, and 85 authority checks. The v1 353-check result in `phase1-legacy.log` is historical. Do not load v1 rules into the active session.
- `evidence10.log` ran ten checks. Eight passed. Two failures occurred on initial authentication before any change. Both passed in `retry10.log` against the same session. The eleven remaining tests passed in `other10.log`. These account for 21 different instrumented methods. The two writing journeys use fresh queue and slot state. They were not replayed on top of completed bookings.
- `outages10.log` records individual Auth, Firestore and command failures and restoration. The script restored normal routing. `resume-health.log` is the non-mutating preflight. `config10.log` is the additive scoped configuration test.
- `final10.log` records 19 passes with evidence. A faster repeat exposed focus races in `steady10.log` and `focus10.log`. After updating Help in place and selecting dialog roots explicitly, `direct11.log` passed 19 without captures. This set excludes only the two writing journeys. `contrast10.log` covers nine pairs per theme. Screenshot comparisons are qualitative.

### Reuse an existing session

Run `node security-tests/ready.mjs` first. Keep healthy services and existing records intact. With a demo installation and no competing instrumentation, this repeat omits the two transactions that depend on a fresh fixture. Onboarding still creates a unique fictional identity. Generated captures may include earlier files. Check timestamps before associating them with a run.

```powershell
adb -s emulator-5554 shell am instrument -w -e evidence yes -e notClass com.ubaid.queuepilot.LocalWorkflowTest#queueThroughHistory,com.ubaid.queuepilot.LocalWorkflowTest#visitThroughHistory com.ubaid.queuepilot.local.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5554 pull /sdcard/Android/data/com.ubaid.queuepilot.local/files build/review
```

The extended `build/config13.log` run passed the original four groups plus two new groups. It uses five synthetic tokens in a separate center, including one online admission for the fictional c2 vehicle. It closes the new queue after completion. The second and fifth tokens are cancelled. The first is called and missed. The third is cancelled. The fourth progresses to a verified completion. Three authenticated listeners agree at revisions two through six, the service-day queue counts reconcile, and replay does not add a second history record. These are backend listeners. Three side-by-side Android devices were unavailable.

Run `node security-tests/workspace.test.mjs` only against the ready local command server. This creates a new random synthetic center with its own feedback fixtures and assignment. It deactivates only that center at the end, retaining its test history. It does not seed or clear the shared session. For a new independent run of all tests, use the fresh-session procedure below.

### Final installed candidate

`build/direct13.log` passed 19 tests in 85.76 seconds, using the retained demo suite, excluding the two previously completed writing journeys and enabling the catalog outage check. `build/direct13-install.log` matched the installed base APK to the debug hash. The immediate post-install intent landed during Android package update, so the launch result is taken from `build/startup13.log` after the update. The original 1344 × 2992, 480 dpi display was restored. Cold MainActivity launch took 4175 ms at the original resolution. The warm intent reached the existing instance. Scoped log scan found zero startup errors. No remote service was contacted by the health probe. The AVD and original services remain up.

### Closing regression and evidence

After the first fast run, the Help check stayed in its existing window. Dialog controls now target Espresso dialog roots. The next 19-test run passed in 59.92 seconds (`direct11.log`). The first connectivity probe (`network11.log`) remained on the live list after network loss. A delayed, coalesced capability recheck and a device-state assertion corrected this. The next probe passed and produced `network12/c1-offline.png` and `network12/c1-reconnected.png`. The latter contains the live service again. All three roles passed at 360 dp, font scale 1.3, animation scale zero, Platinum (`platinum12.log`). Earlier QA copies may contain stale files from previous pulls. Use the named captures only.

The network probe is optional. It temporarily uses airplane mode only on the dedicated sdk_gphone16k_x86_64 AVD with airplane mode initially off. Wi-Fi and mobile data were both enabled before and after. Do not use it on a device shared with other work. The probe requires the direct debug build, installed test APK and seeded Wash A service.

```powershell
adb -s emulator-5554 shell am instrument -w -e evidence yes -e catalogOffline yes -e class com.ubaid.queuepilot.WorkspaceTest#customer com.ubaid.queuepilot.local.test/androidx.test.runner.AndroidJUnitRunner
```

Use `build/jvm13.log`, `build/candidate13.log`, `build/align13.log` and `build/abi13.log` for the final binaries. Build from the repository root using the installed toolchain and private local release configuration.

```powershell
.\gradlew.bat --max-workers=3 testDebugUnitTest --rerun-tasks
.\gradlew.bat --max-workers=3 assembleDebug assembleDebugAndroidTest assembleRelease lintDebug
python scripts/Check-Atelier.py
Get-ChildItem app/build/outputs/apk -Filter *.apk -Recurse | ForEach-Object {
    & "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\zipalign.exe" -c -P 16 4 $_.FullName
    if ($LASTEXITCODE) { throw 'APK alignment failed' }
    Get-FileHash -LiteralPath $_.FullName
}
```

## Phase 1 execution record · 17 December 2026

Local engineering verification by Codex on the working tree based on `883dd61`. The owner accepted Phase 1 for the isolated environment. [Phase 1 report](PHASE1_REPORT.md) lists file changes and limitations. The scenario procedures below include later-phase goals.

| Check | Actual outcome | Local evidence |
|---|---|---|
| Historical v1 | 353 passed, zero failed on original rules before replacement. Separate emulator-backed baseline. | `build/phase1-legacy.log` |
| Static configuration | 12 passed. Pinning, default denial, remaining direct writes, endpoint and variant checks. | `build/phase1-verify.log` |
| Rules v2 | 123 passed. Signed-out, unverified, inactive, forged profiles, assignment and tenant, owner, scoped lists, query caps, private and legacy paths, batch denial. | `security-tests/security.test.mjs` and verification log |
| Trusted transactions | 75 passed. Stale and omitted revisions, FIFO, parallel bays, owner claims, compatibility, conflicting intervals, proof expiry and replay, history, cross-midnight, suspension, retirement and repair. | `security-tests/transactions.test.mjs` and verification log |
| Repeated contention | 20 duplicate request pairs each created one token. 20 cross-workflow races each admitted exactly one holder or reservation. 11 calls won, 9 reservations won. Three independently authenticated rules clients observed revisions 2 then 3. | `security-tests/contention.test.mjs` and verification log |
| Schema rehearsal | 7 synthetic source rows, 4 draft mappings, 3 held for review, replay added 0. Restored 4 in memory. Separate conflicting copy quarantined. | `security-tests/migration.test.mjs` and hashes in verification log |
| Android/JVM | 199 passed across 20 suites, zero skipped, failed or errored. 178 baseline plus 17 decision and 4 metric cases. Updated legacy assertions require proof before starting service. | `app/build/test-results/testDebugUnitTest` |
| Build | assembleDebug, assembleDebugAndroidTest, testDebugUnitTest, lintDebug and assembleRelease succeeded. No release execution. | `build/phase1-gradle.log` and `build/phase1-verify.log` |
| Lint | Zero errors and 115 warnings. 72 unused resources, 17 unused attributes, 14 localization, 3 dependency, 3 overdraw, 2 compound drawable, 2 version catalog, 1 vector raster, 1 plugin version. Baseline count unchanged. Durable receipt writes now check commit results. | `app/build/reports/lint-results-debug.xml` |
| Runtime | 12 passed, zero failed. Catalog cache 4, package 1, provider and anonymous denial 2, real demo login 1, workflows 4 including live listener and session change. Customer vehicle edit, denial, call, pass, history, visit conflict/move/cancel/check-in, notifications and metrics all used Android repositories. | `build/phase1-device.log` and `build/phase1-logcat.log` |
| Recovery | 4 targeted invocations passed, counted separately from unique tests. Auth, DB and command tunnels independently removed, restored in finally, then authenticated server access rechecked. Fresh suites and idempotent seed were exercised. | `build/phase1-outages.log` |
| Package | Installed SHA256 `6f35d4d216d8dae63a56d216fb5f12e89ff6d36be084dd0989154793bf3f3143` equals workspace APK. API 37, emulator-5554, sdk_gphone16k_x86_64, 16384-byte pages. Cold launch after direct restore 3647 ms. ZIP page alignment and all four ABI ELF LOAD checks passed. No scoped fatal exception, ANR or mapper warning. | `build/phase1-identity.log`, `build/phase1-outages.log`, `build/phase1-verify.log` |
| Pending | Production IAM, signed service, index enforcement and real legacy inventory, ARM64 execution, physical camera, haptic, thermal, battery and performance verification. Full visual and navigation journeys belong to later phases. | No acceptance claimed |

### Reproduce from PowerShell at the repository root

Use PowerShell 7, JDK 25 for the pinned Gradle daemon, Java 11 source compatibility, Node 24 and npm, Python 3, the installed Android SDK 37, Build Tools 36.0.0 under `%LOCALAPPDATA%`, ADB on PATH and the isolated API 37 AVD. Reuse installed packages. On a fresh checkout install the pinned CLI and test libraries with `npm.cmd --prefix security-tests ci`. The first CLI use may require the official emulator binaries. Use a clean set of dedicated ports. Run these before starting an interactive suite.

```powershell
.\scripts\Atelier.ps1 Verify
# Optional release artifact inspection using the existing private local configuration
.\gradlew.bat --max-workers=3 assembleRelease
python scripts/Check-Atelier.py
```

`Verify` runs static checks, synthetic migration, disposable Auth and Firestore, two seeds, rules, contention, transactions, JVM, lint, APKs and offline inspection. `Security` runs only the local backend checks. `Build` runs only the static and Android checks. The compatibility launcher delegates to this workflow. Avoid running archived v1 tests against any shared suite.

```powershell
# Terminal 1, keep running
.\scripts\Atelier.ps1 Start

# Terminal 2, after the hub is ready
.\scripts\Atelier.ps1 Seed
.\scripts\Atelier.ps1 Serve

# Terminal 3, after the local authority is ready
.\scripts\Atelier.ps1 Outages
.\scripts\Atelier.ps1 Device
```

`Install` builds, installs and launches the isolated APK without running the workflow tests. `Device` also runs instrumentation and changes synthetic data. Begin a new disposable session for independent repeats because published slots, claims, notifications and history persist for that session. Stop only the service and suite you started with Ctrl+C, in that order. `Outages` requires free ADB reverse ports and restores the direct build. Auth account keys c1, c2, s1, s2, admina, adminb and blocked are fictional. The local sign-in format is in `security-tests/local.mjs`. No real accounts are required.

The host rules harness uses synthetic claims. Android uses the Auth emulator and the actual loopback command service. The three listeners in the race test are independent host Firestore contexts. Android role changes are sequential. Logs under build directories are local and regenerated. The next section is historical.

## Baseline and reusable tests

Gradle XML showed 178/178 passing across the following classes under `app/src/test/java/com/ubaid/queuepilot` and subpackages. Each count is a JUnit case, not a workflow.

| Existing test names without Test suffix and count | Reuse and gaps |
|---|---|
| AccountAccessPolicy 17, AuthFormPolicy 7, InputValidator 18, ModelValidator 14 | AU01–04, F02–03, G01. Add verification refresh, malformed profiles, version conversion and role loss. |
| AdminDashboardPolicy 8, CustomerDashboardPolicy 8, StaffDashboardPolicy 10 | S01, V05, M01. Replace raw date/status assumptions with centralized decisions and carried work. |
| GaragePolicy 13, CatalogManagementPolicy 12 | C01, G01–02, A01–03. Add dependency guards, category normalization and offer versioning. |
| QueueCustomerPolicy 10, QueueOperatorPolicy 12, StatusConstants 12 | DM01, Q01–06, V01–05. Preserve legacy characterization. Replace unconditional calledCanStart expectations with arrived/unarrived cases when migrating. |
| PassPolicy 8, AlertPolicy 8 | P01–02 and NT01–02. Keep parsing tests for historical formats without accepting them for v2 redemption. Add scoped validity, revocation and event destinations. |
| AnalyticsReport 9, CatalogSnapshot 6, RepositoryResult 5 | M01–02 and RE01–03. Add production-sized paging, partial input, stale callbacks and retry receipt tests. |
| ExampleUnit 1 | Arithmetic smoke only, no product coverage. |

Phase 0 counted the tests by source inspection. The original 353 checks were executed against disposable v1 during Phase 1. The new static, rules, transaction, Android and domain suites are reported separately above. The following fixture expansion is a plan for the broader journey matrix.

## Deterministic fixture and execution model

Use [the isolated setup](FIREBASE_MIGRATION.md) only. Seed fictional actor keys C1, C2, verified customers. S1 and S2 are active staff at center A. S1 has Wash and bay B1, S2 has Wash and B2. Add unassigned B3, inactive B4, inactive staff, unverified and suspended customers, Admin A and Admin B. Center B has separate members, service and bay. Add an explicitly assigned alternate service/bay for negative cases. Use generated local test credentials only. Never log passwords, bearer values, full QR codes or real personal data.

- X is C1's CAR, Y C2's SUV and Z an archived vehicle. Wash accepts CAR and SUV at B1, B2 supports CAR only. Add motorcycle-only and retired services. Use integer minor-unit prices 150000 and 240000, durations 45 and 90 minutes, test cap 3 except larger rank/page fixtures. Duplicate labels across centers on purpose.
- Freeze domain clock to 2026-12-16 10:00 Asia/Karachi, K = 2026-12-17 00:00 local. Use a noon slot at B1, ending 12:45. Regenerate relative dates from emulator server time for request.time tests. Do not mock server enforcement with a client clock. Run exact ±1 ms cases in pure policy and controlled trusted-handler tests, then real-time just-inside/outside integration checks with recorded actual timestamps.
- Reset only disposable fixtures between independent cases. Verify privileged host seeding is complete, then execute actions as scoped clients. Keep expected states in an independent fixture ledger. Log correlation ID, revisions, authenticated scope, command decision, related document diff and sanitized UI evidence.
- For races use two independent sessions and a barrier after both read the initial version. Release together, repeat in both orders and with dropped responses. Suggested minimum 20 iterations per contested pair. Assert accepted count, typed rejection, no duplicate receipt, negative count, orphan or partial history. Distinct eligible resources must progress independently. Never infer production contention limits from an emulator.
- For cross-role tests use one Android emulator plus separate authenticated host clients or additional isolated AVDs. Run each role on Android in turn. Observe until matching revision or bounded timeout (proposed local harness timeout 10 s, not a delivery SLA). Record latency and failure. Do not count three sequential sign-ins as a concurrent listener test.

## Scenario procedures

| ID | Setup and action | Assertion / oracle |
|---|---|---|
| B01 | Run the three commands in the audit in order from root. Parse every JUnit testsuite and lint issue. Compare APK and report paths with the audit. | All three requested commands finish with exit 0. Count failures, skips, warnings and actual APK. |
| B02 | Enumerate all APK lib entries. Run the package inspection procedure below. Verify all four datastore_shared_counter copies. | Each .so has ≥16384-byte aligned LOAD segments and compatible offset, APK passes zipalign. |
| F01 | Cold start isolated build, inspect all default SDK clients and worker. Run canaries. Repeat with wrong project, stopped Auth, stopped DB, missing rules and wrong port. Each mismatch blocks test access. Inspect release artifact for test hosts. | Only demo-queuenova reaches local Auth 9099 and rules-backed Firestore 8085. No fallback. |
| F02 | Read and list profiles, vehicles, visits, history and inbox as anonymous, unverified, suspended, C1 and C2. Try self role/status edits, foreign IDs, changed owner, extra fields, invalid timestamps and unbounded lists. | Own permitted reads and edits succeed. No private access for signed-out, unverified, inactive or other users. Zero self-promotions. |
| F03 | Compare S1, S2, unassigned staff, mismatched profile/role, Admin A and Admin B on token, counter, visit, member and audit reads/writes. Revoke membership during a request. Deny service-only access to another holder. | Only current matching center, role, active service assignment and explicitly assigned work are accessible. Admin scoped to own center. |
| F04 | Attempt partial queue, bay, history, slot, credential, notification and audit mutations as each role using disposable fixtures. Test trusted handler independently with invalid claims and stale revisions. Verify access limits and no partial commits. | Only valid authorized commands change operational records. Invalid fields, forged related writes, direct status jumps and client grants fail. |
| F05 | Load v1 and v2, legacy slot generations, no-bay holders, archived vehicles, missing time/price, unknown states and orphan references. Interrupt backfill, resume twice, compare, fence a legacy writer, rehearse rollback before and after v2 writes. | Every legacy source record maps once or has an explicit exception. Second dry run adds zero duplicate entities or effects. |
| F06 | Load 51 and 251 rows with equal timestamps. Navigate forward/back, insert between pages and refresh. Simulate missing index. Check actual composite readiness only on separately approved isolated cloud data. | Scoped navigation reaches all pages without duplicates. Missing indexes and incomplete coverage are explicit. |
| DM01 | Use K−1 ms, K and K+1 ms in Karachi with different device zones. Compare yesterday WAITING, CALLED with/without arrival, SERVING and terminal states. Repeat viewing and changing clock. Verify unchanged document revisions. | All roles return identical status at each boundary. Display produces zero writes. |
| DM02 | Retry after commit with lost response, submit concurrent duplicates, replay with altered payload, change UID during read, force stale revision, abort mid-transaction. Inspect counters, locks, receipts, history and event counts. | One operation key yields one effect and one authorized receipt. Conflicts preserve all prior state. |
| UI01 | Fresh install in isolated profile. Compare Midnight, Platinum and system switch across all primary views at 390dp. Restart and recreate. Check logos, body/metric scales, selected tabs, pulse hero, artwork and dialog contrast. | Both token sets, Plus Jakarta Sans, Nova Spark, tagline and hierarchy match approved states. System selection persists. |
| UI02 | Repeat cold, warm and restored launches three times each, interrupt Formation, rotate, use animation scale zero, run press, navigation, sheet, milestone and rejection. Check haptic requests follow settings without asserting physical quality. | Cold/warm starts reach the correct route exactly once. No artificial hold. Reduced motion removes unnecessary movement. |
| UI03 | Traverse each mapping row, aliases and role Help. Rotate on details, kill and restore background process mid-form, Back through sheet/detail/tab, open denied destination. Verify preserved safe fields, no stale route or duplicated challenge. | Only the role graph is reachable, correct tab highlighted, all mapped secondary routes return to caller with state. |
| AU01 | From Welcome submit malformed and mismatched credentials, then unique valid signup, duplicate attempt, resend cooldown, verify via emulator, restart before profile save and submit twice. Confirm one CUSTOMER and no privileged membership. | Only verified customer identity obtains one owned profile. Unverified users cannot enter a workspace. |
| AU02 | Sign in each actor. Pick Admin with C1 and Staff with Admin. Enter invalid center then valid center. Try missing membership, suspended profile and expired claim. Verify rejection and return path. | Customer, Staff and Admin reach their correct homes. Bad credentials, false role and foreign/inactive center fail safely. |
| AU03 | Request reset for known and unknown addresses. Use emulator link, retry expired link, sign in again. Test name and phone boundaries and cancelled edit. Re-read after restart and compare immutable fields. | Password reset uses a generic response. Only editable own details persist with validation. |
| AU04 | Switch C1 → S1 → A → C2 with pending callbacks. Suspend membership during camera/picker, then return. Open account, view assignment, change center, sign out and Back. Inspect UI, jobs and caches. | No old private data, actions or alerts survive switch, foreground revocation or logout. |
| C01 | Change centers, filter and clear category/search, open service detail and choose disabled mode. Try no vehicles, unsupported type, retired offer between detail and review, empty center and stale offline catalog. | Only eligible active catalog items and real prices, duration, compatibility and availability appear in scope. |
| G01 | Add vehicle with mixed-case plate and optional year per approved policy, then edit and reopen. Reject empty, malformed, year beyond next year and stale concurrent edits. Distinguish CAR from substring lookalikes. Check representative art. | Validated owner edits persist once. Exact categories and normalized registration, with no historical drift. |
| G02 | Attach a token and visit to X. Cancel just the token, try archive, then type change. Resolve visit, archive, verify absence from pickers, reopen history and reactivate. Race archive against booking. | Archive and incompatible edits fail with live token or reservation. Idle archive/reactivation preserves linked records. |
| Q01 | Open same daily queue twice, join C1 online, replay and join again from another device. Try wrong vehicle, paused/closed queue and capacity boundary. Race two users for last space. Resume, test close with and without holds. | Only open, compatible, authorized admissions below cap produce one sequence and live claim per owner/service. |
| Q02 | Cancel own waiting token twice and try foreign or called token. Issue walk-in with invalid then valid registration, retry same key. Resolve guest pass and complete. Confirm unique sequence, released holds and no invented account. | Only waiting tokens cancel. Guest issue uses explicit compatible details, no false user history or duplicate on retry. |
| Q03 | Seed sequences 1–5, cancel 2 and 5, inspect 4 with two ahead. Call 1, expect one ahead. Disconnect rank feed, reconnect, advance 4 to completion. Check each stage, recent summary and no invented ETA. | Exact ahead count and five milestones reflect effective queue state. Unknown rank yields unavailable. Terminal records move to history. |
| Q04 | Call head concurrently from two authorized sessions. Try later sequence, paused queue, inactive, incompatible, unassigned and near-term reserved bays. Call next on a separate eligible bay after first commit. Check links and counts. | Only earliest effective head and eligible bay can be claimed. One holder per bay, no skipped turn. |
| Q05 | Try start before call and before arrival. Verify twice, try no-show, start then complete twice. Separately mark an unarrived call no-show. Reject called cancellation and reopening terminal records. | Only verified called work starts. No-show only before arrival. Exactly one release, completion record and event. |
| Q06 | Run DM01 across all sessions. Process carried arrival to completion next day, attempt duplicate join and stale call. Check effective expiry immediately and explicit guarded cleanup without releasing a new holder. | Unarrived old tokens expire. Arrived and serving tokens remain operational across day change without duplicate claim. |
| V01 | Publish as assigned staff and Admin. Try wrong bay, inactive service, now, past same day, duplicate and horizon edges. Test 45- and 90-minute durations. Block/unblock empty slot, try blocking a reservation. | Only qualified publishers create valid future service-duration windows. Blocked and reserved slots cannot be reused. |
| V02 | Book with vehicle/date/time/review. Race same slot, distinct overlapping starts on same bay, same vehicle across bays/centers and spanning midnight. Test containment, touch, 1 ms overlap, changed service and duplicate submits. | Exactly one conflicting reservation commits. Different resources and adjacent endpoints can succeed. |
| V03 | Try same slot, race move against new booking, successfully move then inspect old reference. Cancel twice and inspect Past. Reject after check-in, wrong owner and out-of-policy edits. | Stable visit ID, immutable prior snapshots and revoked old pass. Failed move keeps the old allocation. Cancellation retains history. |
| V04 | Check at −30 min ±1 ms, exactly −30, +15 and +15 ±1 ms on separate fixtures. Race queue call with visit arrival. Overrun end, complete once, inspect history. Test overdue, premature missed and authorized missed at end. | Window endpoints inclusive. Check-in holds bay and vehicle until completion. No missed transition for checked-in work. |
| V05 | Mix future, grace-window, overdue, checked-in, completed, missed and cancelled visits. Open vehicle history, appointments and Staff Slots alias. Tick clock over boundaries and verify movement without stale actions. | Active, Upcoming and Past are disjoint for each record. Past and overdue visits cannot become staff priority. |
| S01 | Change selected service and assignment, inspect assigned/unassigned bays, queued and scheduled work, overnight holder, no-work and no-membership states. Check Today links to exact token, visit and bay. | Assigned counts, eligible priority, selected work and capacity agree. Unassigned work cannot be operated. |
| S02 | Seed orphan, live pointer and conflicting legacy records. Try staff repair, concurrent replacement between inspection and confirmation, and Admin release of isolated orphan. Assert one audit, correct counts and unresolved conflicts preserved. | Admin can clear only an inspected proven orphan. Staff and stale approval cannot release a live owner. |
| A01 | Create, edit price/duration, toggle walk-in/booking, test invalid capacity and stale version. Retire with live token, future visit and then idle. Verify old snapshot, retire/reactivate and customer discovery. | Validated versioned create/edit, mode controls and retirement respect commitments. Old prices and durations remain unchanged. |
| A02 | Reorder directory during selection, open exact UID, assign S1 to service/bay, try another center and self-promotion. Reject reassignment while occupied. Drain, reassign, suspend and reactivate. Verify effective permission immediately. | Only authorized Admin can link/provision staff, change service assignments or suspend/reactivate without stranding work. |
| A03 | Edit own center contacts, reject foreign/forbidden fields. Create assigned compatible bay. Reject inactive staff, changing type or disabling with future visit, then resolve and deactivate idle bay. | Only compatible, scoped updates persist. Busy/future holds prevent invalid edits. Public catalog reflects authorized changes. |
| A04 | Read in-scope history, audit and feedback across pages. Repeat without producer, with empty set, as Staff and as foreign Admin. Check no false records, loss or unauthorized detail. | Authorized history, feedback and audit reads preserve records. Missing, empty and denied states remain distinct. |
| M01 | Use metric oracle below. Include prior-day completion today, another service, guest, checked-in visit and same bay pointer. Compare current, today, previous and scoped cohorts. Reject incomplete totals. | Every Overview, Today and Insights value matches an independent scoped ledger. Daily events differ correctly from issue cohorts. |
| M02 | Inspect daily and six five-day groups, prior period, empty and partial data. Change service. Export via picker, cancel, revoke membership, simulate I/O error. Compare cells and ensure no identifiers or formula evaluation. | 1/7/30-day and service filters agree with chart, data table and aggregate CSV. Export rejects incomplete/revoked scope. |
| NT01 | Run multi-session journey below. Observe call, arrival, start, completion, reschedule, cancellation and exceptions. Stop/resume screens and replay event. Wait for bounded reconciliation and verify no stale regressions. | Three authorized views converge on each committed revision without manual refresh or duplicate events. |
| NT02 | Tap alerts for two similar records cold and warm, mark read, hide, deny Android permission, revoke access, switch user, delete fixture link and retry. Verify no sensitive lock-screen content, no duplicate work and no remote sender secrets. | Each event opens the correct authorized record or fails safely. Opt-out never disables in-app inbox. |
| P01 | Issue token and visit passes, show early/inactive state. Check mismatched role, wrong type, expired, rotated, malformed, already arrived and completed-with-arrival. Race two confirmations. Verify no secret in logs. | Random scoped proof only. At most one redemption. Invalid, revoked, terminal or stale proof makes no mutation. |
| P02 | Decode real generated payloads at 320/390/480dp. Exercise emulator camera or injected scanner result, no camera, denial, permanent denial, cancel, rotate and manual retry. Record which input path actually ran. | Same validation for camera and manual reference. Permission denial or cancellation always leaves a usable route. |
| RE01 | Try cached public data at 24 h minus 1 ms, 24 h and future. Disconnect before submit and after server commit. Restart and reconnect. Deny permission on refresh. Ensure one receipt and no cached private fallback. | Only eligible scoped recent catalog is visible offline. No unconfirmed action looks successful. |
| RE02 | Delay each port, return empty, validation error, denied, missing index, retired ID and malformed document. Inject transaction abort and lost reply. Restore connection and verify retained form, focus and single retry. | Every mapped route has meaningful loading, empty, invalid, error, denied, conflict, stale and missing recovery where applicable. |
| RE03 | Cycle role tabs and sheets 20 times, rotate, background and restore while callbacks arrive. Scroll 251 rows, change filters, export. Assert zero old-scope listeners and one subscription per visible key. Investigate repeated stalls. | No duplicate listeners, orphan requests, crash, ANR or unbounded list/render work during repeated navigation. |
| UX01 | Replay screenshot data, compare master widths and both themes, font 100/130/200%, display scaling, landscape and keyboard. Record accessible reflow exceptions and retest corrections. | All mapped destinations and states have disposition. Zero unreviewed visual differences, clipped essential content or obstructed actions. |
| UX02 | Run keyboard-only and TalkBack through login, booking, pass, queue, editor, error, inbox and export. Measure both themes, every chart control and dialog close. Confirm announced status once and no color-only information. | All actionable hit regions ≥48dp per axis. Required contrast, names, focus and text alternatives pass. |
| AI01 | Open all three role entries online/offline. Inspect disabled composer, suggestions and send. Verify navigation out, no queued text or actions and no model/service dependencies. Complete all other journeys with availability permanently false. | Role-appropriate native interface identifies unavailability. Zero inference, simulated answers, model assets, actions or external AI calls. |
| PK01 | Follow package procedure. Repeat after dependency or packaging changes. Track ARM64 static inspection and runtime separately, with no inferred physical result. | Exact isolated candidate passes ZIP and ELF checks, installs, starts and completes core flows on API 37 x86_64 at 16384 bytes. |
| E01 | Execute all journey groups below from fresh synthetic sessions, then after restart and upgrade rehearsal. Repeat every corrected defect. Separate blocked cases from successes. | All linked workflows complete with approved policies and consistent records. No unresolved critical/high core defect. |
| E02 | Rebuild and rerun mandatory suites, inspect packaged config and notices, compare source revision and APK identity to evidence. List unavailable hardware and blocked cloud checks. Review freeze and production gates. | Reproducible pre-AI APK, configuration separation, evidence and remaining limitations documented. No production change or secrets. |

## Oracles and journeys

**Metric fixture.** At time T, Wash has one yesterday-issued token completed today, one yesterday-issued still serving, and today one waiting, one cancelled and one completed walk-in. Two active bays, one serving that carried token and one holding a checked-in visit. A separate confirmed visit later today and one prior overdue. Expected issued today 3, completed today 2, completed from today's issue cohort 1, waiting 1, serving 1, busy 2/2, available 0, checked-in 1 and effective confirmed today 1. Add another service with one waiting, expect center issued 4 and waiting 2, Wash still 3 and 1. Put extra records outside the window, duplicate holder evidence and missing timestamps. Confirm no double-count, no fabricated zero and an explicit coverage warning. Compute period boundaries independently.

**Permanent defect fixtures.** Import the applicable business scenarios from `design_system/Issue_Resolution.csv` and `verification/edge_results.json` into native tests. Lock expected decisions before correcting a defect. For each new defect, retain a failing reproduction and a passing rerun against the fix.

| Validated finding IDs | Permanent regression |
|---|---|
| Atelier D01, D05, D06 | V04–05 and S01 exclude overdue scans, list placement and priority. |
| Atelier D02, D03, D20 | DM01 and Q06 cover expired and carried states at local midnight. |
| Atelier D04, D07 | P01 terminal precedence and Q03 recent completion. |
| Atelier D08, D09, D12 | V01, V02, V04 reject past slots and occupancy overlap. |
| Atelier D10, D11, D13, D14 | G01, G02, A01, A03 exact type and dependency protection. |
| Atelier D15, D16 | F02–04 and RE01–02 deny invalid actors and reconcile write failure. |
| Atelier D17 | AI01 must verify the absence of AI actions. DM02 and V03 test stale booking edits through ordinary controls. No simulated Nova action. |
| Atelier D18, D19 | V03 stable visit identity, S02 orphan repair race. |

Package evidence is external. Its recorded 500 render and 420 scaling configurations are not workflows. It reports 26 interface/QR/offline checks, 84 edge passes and one blocked origin check, 16 cross-role assertions and 10 extra interface checks. 28 sub-48px control observations remain. Durable storage, interaction coverage and physical testing were incomplete. None count as native passes.

### Mandatory non-AI journey ledger

Run end to end without enabling an assistant. Capture initial and final state plus intermediate actor views and receipt IDs. A failed step fails that journey. Count complete journeys separately from cases, renders and assertions.

1. **Identity** — AU01–04. Register, verify, recover and authenticate a customer. Try unauthorized role and center. Authenticate staff and administrator, edit profile and settings, switch appearance and account, revoke and restore access.
2. **Vehicle and discovery** — G01–02, C01. Register, edit, browse and filter, pick center, join and cancel, inspect linked activity, archive/reactivate after commitments end.
3. **Live queue** — Q01–06, S01, P01–02, NT01–02. Admin opens queue. C1 joins. S1 calls into assigned bay. C1 opens notification to exact token, shows pass, S1 verifies, starts, completes across midnight. Watch Admin totals and C1 history without refresh. Repeat with guest, no-show, cancellation and concurrent calls.
4. **Appointments** — V01–05. Admin and assigned staff manage slots. Customer books, another client attempts overlap, owner reschedules then cancels. Rebook, verify arrival, process, complete and inspect history. Repeat with missed window and overrun.
5. **Configuration and recovery** — A01–04, S01–02. Create and retire service, manage staff, change assignment and bay, edit center, check real permission change, resolve orphan and verify audit. Review supported feedback/history.
6. **Insights** — M01–02. Filter activity by period and service, inspect bars/table, compare CSV against independent fixture and handle lost authorization.
7. **Resilience and inclusion** — UI01–03, RE01–03, UX01–02. Repeat both workflows with disconnect, reconnect, unknown acknowledgement, process recreation, keyboard, TalkBack, reduced motion and theme change.
8. **Pre-AI candidate** — AI01, PK01, E01–02. Visit unavailable Nova from all roles. Re-run all essential operations with the unavailable boundary fixed. Check final APK, manifests, reports and limitations.

## Commands and package evidence

Phase 0 used the first three wrapper commands below. In later phases run them per integration milestone. Only after F01 passes, use `.\gradlew.bat connectedDebugAndroidTest` against the isolated variant or its exact variant-specific equivalent. Confirm the tested artifact identity. Never install over an existing real-user app.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest --rerun-tasks
.\gradlew.bat lintDebug
$apk = 'app/build/outputs/apk/debug/app-debug.apk'
Get-FileHash -Algorithm SHA256 -LiteralPath $apk
& "$HOME\AppData\Local\Android\Sdk\build-tools\36.0.0\zipalign.exe" -c -P 16 -v 4 $apk
adb -s emulator-5554 shell getconf PAGE_SIZE
adb -s emulator-5554 shell getprop ro.product.cpu.abi
```

Inspect all `lib/<abi>/*.so` with an ELF parser or `llvm-objdump -p` on each extracted library in a fresh output directory. For every LOAD check minimum 2**14 alignment and offset/address congruence. Record native package provenance and all ABIs. Check [Android packaging guidance](https://developer.android.com/guide/practices/page-sizes). Validate current SDK and actual hardware ABI separately.

**For subsequent candidates.** Verify project, canaries, debug variant, AVD data isolation, API, 16384 bytes and x86_64. Install the vetted file on a dedicated clean profile via `adb -s emulator-5554 install $apk`. If an existing app conflicts, stop and select a separate disposable profile. Launch `adb -s emulator-5554 shell am start -W -n com.ubaid.queuepilot.local/com.ubaid.queuepilot.MainActivity`. Capture startup, logcat diagnostics, crashes, compatibility warnings, permission and core journey results. Repeat on the final candidate, separately record ARM64 execution when available. Never claim physical camera quality, haptics, battery, thermal behavior or device responsiveness on these results.
