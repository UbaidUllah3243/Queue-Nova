# Device acceptance checklist

Use [the current local test procedure](../TEST_MATRIX.md) and fictional accounts. Run `.\scripts\Atelier.ps1 Verify` before starting the isolated suite. The default debug build targets the Android emulator. Physical checks remain pending until a separately authorized isolated device setup is available. Do not use a production project for device checks.

## Startup and UI

- [ ] Fresh uninstall/install from Android Studio USB. Launch immediately; Nova Formation logo then welcome/login, no manual restart. Repeat at least three times. If stuck, capture Logcat with ActivityTaskManager/AndroidRuntime and app process around launch.
- [ ] Cold launch, warm resume, rotation/background/foreground; no permanent overlay, navigation dead ends or duplicate screens. Disabled animation scale; application still usable.
- [ ] All three workspaces: theme changes persist, secondary header Back/system back work, selected tabs match screens, keyboard does not hide inputs, small and large screens and increased font size remain usable. App has no custom gesture interception; Android gestures use system Back.
- [ ] Visual review against approved HTML, actual phone screenshots, no fake sample data. Empty, loading, error and retry states meaningful.

## Authentication and security

- [ ] Register customer, verify email, create/update profile; reset password. Invalid credentials and invalid inputs handled. Customer cannot log in as Admin/Staff even with valid customer credentials.
- [ ] Separate admin/staff account memberships, correct center ID accepted, wrong center and inactive membership rejected. Switch Customer → Staff → Admin → Customer on one device. Previous private data/alerts not shown; previous listeners and background work closed. Recheck access after suspend/reactivate test membership. Sign out, relaunch, confirm signed-out state.
- [ ] Network loss and retry; no unconfirmed offline writes reported successful. No role escalation through modified client requests. No secrets committed.

## Functional lifecycle

- [ ] Admin creates service, updates price/duration/booking settings, creates two compatible bays, assigns authorized staff, publishes slots, opens today's queue. Retire/reactivate idle configuration where allowed.
- [ ] Customer adds vehicle, searches/filter services, views price/duration/compatible type, joins queue, views live token and QR, checks actual status; duplicate token and foreign vehicle denied. Cancel another waiting token and verify lock/count. Book, reschedule, cancel and check appointment pass.
- [ ] Staff uses authorized service and queue, registers guest, scans valid QR (camera permission), rejects unrelated/invalid/stale QR, calls waiting token, selects compatible bay, verifies arrival, starts and completes service. Call another token in a second bay; verify conflict rejection and automatic independent release. Verify no-show releases bay and records are consistent. No fake history for walk-in guest.
- [ ] Admin views queue/bay status and appointments, service history, team directory, analytics period filters and aggregate CSV. Current occupancy versus history clearly distinguished. Confirm metrics match actual test data. Check all dashboard filters, actions and dialogs.
- [ ] Customer checks token completed status and vehicle service history, local alert preference, notification permission allowed/denied, read/unread inbox. Background checks may be delayed; no exact reminder delivery promised.
- [ ] Test no service center/no records and all index states. If Firestore `FAILED_PRECONDITION` remains, inspect the exact Logcat error/link rather than broadening rules. Document missing indexes for separate review.

## APK and submission

- [ ] Analyze actual `app/build/outputs/apk/debug/app-debug.apk`. Verification script lists native `lib/*.so` entries if any. If any exist, use Android SDK build-tools `zipalign -c -P 16 -v 4` and ELF alignment inspection for each native library; run on a 16 KB page-size emulator/device. No claim of verified alignment until tested. Target/compile SDK 37 and Java 11 retained from baseline.
- [ ] Retain APK evidence locally. Follow [AGENTS.md](../AGENTS.md) for verified development commits and remote checks.
- [ ] Keep AI integration frozen. No model or inference testing is authorized.
