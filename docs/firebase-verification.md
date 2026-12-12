# QueueNova — Firebase verification

Development test package. No changes to the app's runtime classes, Firebase rules, manifest, Gradle dependencies or configuration. Tests are not recorded as passed until run locally. The test suite targets the Step 3.9 rules and Step 3.10 cache interfaces; if these were independently changed, review before running.

## 1. Installation
Merge `app/`, `docs/`, `security-tests/` and `firebase.test.json` into the existing QueuePilotAI project root. Existing `firestore.rules` must be in the same root. Do not replace the published rules. Keep the Android app native Java/XML; JavaScript is used only by Firebase's development-only security rules testing SDK. No new Android runtime dependency, API key, paid service or Firebase billing is required.

## 2. Android build and JVM tests
From Android Studio PowerShell in the project root:

```powershell
.\gradlew clean testDebugUnitTest assembleDebug assembleDebugAndroidTest
Start-Process "app\build\reports\tests\testDebugUnitTest\index.html"
```
Expected existing JVM count: 56 if the original example and all previous tests are retained. Android instrumentation classes compile in this build but are not run by it.

## 3. Local Firestore rules tests
Install Node.js 22 LTS (https://nodejs.org/en/download) if unavailable. Reopen terminal after installation. Use Java JDK 21 or newer (Android Studio's bundled JBR can be used if its version is at least 21). `node --version`, `npm.cmd --version`, `java -version` check prerequisites. If Java is missing, point JAVA_HOME at the actual JDK installation and prepend its bin to PATH for this terminal. Example only, verify path first:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
```

Run from the project root (not inside security-tests):

```powershell
npm.cmd --prefix security-tests install
.\security-tests\node_modules\.bin\firebase.cmd emulators:exec --config firebase.test.json --project demo-queuenova --only firestore "npm.cmd --prefix security-tests test"
```

The first run downloads npm dependencies and the Firestore emulator. The local configuration uses 127.0.0.1:8085 and a fixed `demo-queuenova` project ID. Do not replace it with your real Firebase project ID. No firebase login, firebase init, deployment or cloud credentials are needed. The test runner refuses a non-local emulator host; uses fictional users and documents; resets only the local demo emulator; loads the root `firestore.rules` file; checks 77 expected ALLOW/DENY operations including query constraints, profile creation and vehicle transactions, organization/service scope, staff/admin isolation, suspension, notification edits and intentionally locked writes. `assertFails` checks permission denial, not arbitrary network errors. Look for `Rules test summary: 77 passed, 0 failed, 77 total.` Exit code must be zero. This is an expected result, not a claim of execution. If a test fails, save the actual output; do not weaken rules to force a pass. The emulator validates rules, not real cloud composite indexes, billing, actual Auth or Android mapping. Compare published rules with the root file separately.

## 4. Android device instrumentation tests
Use a disposable development installation, signed out, with internet enabled. Enable USB debugging and connect the phone; authorize the computer. Confirm Android Studio sees the device or run `adb devices` (if adb is on PATH). For the default variant run:

```powershell
.\gradlew connectedDebugAndroidTest
Start-Process "app\build\reports\androidTests\connected\debug\index.html"
```

Six new Android tests (two Firebase tests, four cache tests) are provided. The original sample instrumented test, if retained, also runs. The Firebase smoke test checks local configuration and requires a server `PERMISSION_DENIED` for an unauthenticated read; no cloud documents or accounts are written. A network error or timeout is a failure, not a security pass. A denial establishes a successful server response for this request only, not positive authenticated connectivity. The cache tests exercise file storage in a unique isolated test directory, including reloading, expiration, account/organization scope and deletion. No real catalog files are touched. These tests do not yet exercise actual airplane-mode network monitoring, authenticated cloud reads or logout through the UI. Do not clear a real user's data to satisfy tests.

## 5. Evidence and remaining verification
Record the actual date, device/Android version, JVM test count/failures, emulator rules test count/failures, Android instrumented test count/failures and any unresolved errors. Capture the real terminal summary and reports; no fabricated evidence. The five preliminary console denial tests are separate. Real account registration, authorized live queries, password reset and verification belong to Phase 4; catalog UI/device airplane-mode testing and cloud composite indexes remain for corresponding functional phases. Token/appointment concurrency and security tests must be added before those writes are enabled. This suite tests the restrictive foundation only and is not a guarantee of production security.

## 6. Git
Commit source tests, config, docs and the generated `security-tests/package-lock.json` after installing dependencies. Never commit node_modules, emulator logs, credentials or real data. Root emulator logs may be generated by the CLI. Remove the disposable `firestore-debug.log`, `firebase-debug.log`, `ui-debug.log` if present, or ignore them locally. Use targeted staging to avoid unrelated files:

```powershell
git add firebase.test.json security-tests app/src/androidTest/java/com/ubaid/queuepilot/FirebaseConnectionInstrumentedTest.java app/src/androidTest/java/com/ubaid/queuepilot/CatalogCacheInstrumentedTest.java docs/firebase-verification.md
git status
git commit -m "Add Firebase security regression and device connectivity tests"
git push origin main
git status
```

## Sources
- Firebase: https://firebase.google.com/docs/firestore/security/test-rules-emulator
- Emulator setup: https://firebase.google.com/docs/emulator-suite/install_and_configure
- Demo projects and emulator connections: https://firebase.google.com/docs/emulator-suite/connect_firestore
