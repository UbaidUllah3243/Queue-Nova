# QueueNova — Nova AI V19 integrated candidate

**Status: updated source package, not yet Android-build or device-certified.** See FINAL_SETUP.md before running.

QueueNova is a native Java/XML automotive workshop application with separate customer, staff and administrator workspaces, Firebase Authentication and Cloud Firestore. The package name remains `com.ubaid.queuepilot`.

This archive updates the previously delivered QueueNova_Updated_Source.zip and includes the supplied Nova AI V19 model and training artifacts. No external project revision was fetched.

## Open on Windows

1. Extract the ZIP to a **new folder**, keeping your existing Android project as a backup.
2. Open the enclosed `QueueNova` directory in Android Studio (the directory with `settings.gradle`).
3. The project retains the baseline Gradle wrapper, dependencies, SDK 37, Java 11 source compatibility, min SDK 24, and Gradle daemon JDK 25 configuration. Install these versions and use the Android Studio Gradle JDK appropriate to the project.
4. Copy your existing Firebase Android configuration, registered for `com.ubaid.queuepilot`, to `app/google-services.json`. Do not place service-account keys in the app or commit the configuration. Firebase Auth/Firestore must be configured in your own project. The existing onboarding, email verification, roles and organization membership model are unchanged.
5. Sync Gradle and run the checks below. For real Firestore testing, use a **separate test Firebase project**, not a production database. The new repositories require the corresponding rules/indexes to work, especially completion and feedback. Do not deploy them until the emulator suite succeeds and regression testing is complete.

## Verification commands

From the project root in PowerShell:

```powershell
.\Verify-QueueNova.ps1
```

Or manually:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:assembleRelease
.\gradlew.bat :app:connectedDebugAndroidTest
```

The last command requires an Android device/emulator and the project's test configuration. The release APK is not production-signed; configure your own signing separately. Build reports are generated beneath `app/build/reports`, APKs under `app/build/outputs/apk`. Do not treat a successful build as a full functional test.

Test Firestore rules using only the local demo emulator:

```powershell
Push-Location security-tests
npm ci
Pop-Location
.\security-tests\node_modules\.bin\firebase.cmd emulators:exec --only firestore --project demo-queuenova --config firebase.test.json "npm --prefix security-tests test"
```

Requires Node/npm, a supported Java runtime and first-run internet access to download the emulator. The rules suite is not a cloud index or Android device test. All fixtures are fictional. No cloud deployment is performed by these commands.

## What's changed

- Nova AI now exposes a Java/XML chat with the supplied V19 TFLite model, matching TF-IDF preprocessing, confidence gate, read-only Firebase routes and explicit navigation to existing confirmation screens. Android execution is not yet verified.
- Team management now grants or revokes one active staff service permission at a time, with narrow Firestore rules.
- Live customer active-token card uses scoped Firestore snapshots and rejects cached/pending data as live. Listener detaches on navigation, backgrounding and controller close.
- Customer home queries active tokens independently of token history and future confirmed appointments independently of historical appointments. The admin confirmed-visit count is scoped to the Pakistan service day.
- Queue and appointment completion write service history in the same transaction. Guest completion writes anonymous operational records. The completion form supports bounded optional mileage and notes.
- Logbook uses a dedicated RecyclerView/ListAdapter with cursor pagination. Customers can create one immutable rating linked to their own completed record.
- Inactive bay reactivation refreshes compatibility from its current service, with narrow matching security rules. Walk-in bay picker filters known incompatible vehicle types.
- Selected admin rows resolve service names and guest QR stays within the token row. Appearance is accessible through Account settings instead of the top bar. Startup animation is shorter.
- Analytics queries are source-level date constrained; bounded report coverage is still disclosed. Composite index configuration is included.
- Staff/admin authorization reads run concurrently while retaining the existing independent checks. They are not a fully cached session.

See `FINAL_SETUP.md` for the new implementation, verification and remaining work. `docs/UPDATE_STATUS.md` is retained as historical baseline, not current evidence. This candidate does **not** satisfy every requested market-ready feature.

## Firebase rollout caution

Review `docs/UPDATE_STATUS.md` before any deployment. The existing one-hour slot architecture is intentionally retained because variable durations require server-enforced interval reservations and unified bay occupancy. The editor and customer catalog no longer misleadingly offer online booking for services over 60 minutes. These longer jobs currently require the walk-in workflow. Old clients and new rules should not be mixed for completion operations; use a controlled test database. No Firebase rules, indexes, billing or customer data were changed on a live project.
