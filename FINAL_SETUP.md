# QueueNova + Nova AI V19 — Windows handoff

## Start here

This ZIP is a new copy of the updated QueueNova project, with the supplied V19 assets and implementation fixes. Package ID remains com.ubaid.queuepilot; Firebase credentials are not bundled. This is an integrated source candidate, NOT a verified final APK.

1. Extract into a new directory; keep QueueNovaUpdated as a backup.
2. Open PowerShell in the enclosed QueueNova directory.
3. Run:

    Set-ExecutionPolicy -Scope Process Bypass
    .\Build-QueueNova.ps1

The script copies the existing matching Firebase configuration if needed, runs assembleDebug, testDebugUnitTest and lintDebug, and copies the debug APK into Downloads only after successful checks. You may pass -FirebaseConfig with its exact path. Existing google-services.json is not overwritten.

To install on one connected, USB-debugging-enabled Android device and launch:

    .\Build-QueueNova.ps1 -Install

If ADB shows unauthorized, unlock the phone and accept the USB debugging prompt. An existing app signed by a different key cannot be updated in place; do not uninstall until you have considered local data loss.

## Firestore: REQUIRED for the issues in the recordings

The required composite index manifest was already present in the previous archive; merely installing an APK does not deploy it. Review the manifest against the existing cloud project and preserve additional deployed definitions. The manifest covers active tokens, upcoming visits, today counts, analytics and service history. Exact cloud failures must be confirmed from logs. No Firebase data or settings were changed here.

Use a separate test Firebase project, install npm dependencies and run the rules tests first:

    Push-Location security-tests
    npm ci
    Pop-Location
    .\security-tests\node_modules\.bin\firebase.cmd emulators:exec --only firestore --project demo-queuenova --config firebase.test.json "npm --prefix security-tests test"

Use the Firebase console to back up deployed rules and index configuration. After verifying the correct target (the user's earlier project was queuenova-4d0f0) and reviewing index differences, deploy indexes with:

    .\Deploy-Firebase.ps1 -ProjectId queuenova-4d0f0

Do not delete preexisting cloud indexes if prompted. Wait for all required indexes to finish building in console. In a controlled test rollout only, after emulator tests pass, back up rules and upgrade operators together, use:

    .\Deploy-Firebase.ps1 -ProjectId queuenova-4d0f0 -Rules

The script asks for the project ID and explicit rules-verification confirmation. Old operators may be denied by newer completion requirements; don't mix versions on a live database. No automatic data reset or production deployment is performed.

Diagnostics:

    adb logcat -d | Select-String -Pattern "QueueNovaFirestore|FAILED_PRECONDITION|PERMISSION_DENIED|requires an index|NovaAI"

## Staff assignment

Admin > Operations > Team management > Staff member > Manage services > Assign a service > Confirm. Then Operations > Service bays & scheduling > Edit bay > choose eligible staff > Save. On the staff device, use Home > Refresh; selected service, queues, visits and bays should populate.

The membership rule validates same-org active service assignment and does not permit role or membership provisioning edits. Removal is guarded in the app when a matching bay is assigned; rules enforce permission revocation but do not query all bay occupancy, so administrators must unassign an idle bay first. Staff names are not retrieved from private profiles, because the existing schema lacks a safe organization-scoped profile directory. The membership identifier remains visible for disambiguation.

## AI

- Model is the user's original nova_v19.tflite, SHA256 de30e4b70794082873707f74d1215aafd7afd8b669ce4be8b7bbd883a1062ef8.
- 23,409 float32 input features and 40 output intents; binary word/character TF-IDF, NFKC normalized English/Roman Urdu, per-block L2 norm, V19 confidence thresholds.
- On-device inference uses LiteRT Interpreter; no external LLM or Gemini, no paid AI service. Chat appears in customer navigation and staff/admin More.
- Model classification is offline; account records require authorized server reads. Ambiguous inputs offer explicit topic choices. Book/cancel/edit actions only open the existing screens; no AI-controlled writes or fabricated successful actions.
- The native router implements a subset of the supplied Python dialogue's behavior, including confidence/clarification and the V19 ambiguous next-token guard. It does not port the full multi-turn entity/draft state machine or every dialogue regression case. Training files, dataset, evaluation records and original export report remain included for reproducibility and viva evidence. Dataset provenance is as supplied; do not claim all examples are student-authored without reviewing it.
- Run on physical device:

    .\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.ubaid.queuepilot.NovaModelInstrumentedTest

The new test compares 12 chosen Android classifier decisions against the supplied NumPy weights. Unit test checks TF-IDF binary feature normalization.

## Verification status (this archive)

PASS: reference NumPy parity rerun: 486 rows, 0 top-1 mismatches, 0 policy mismatches, max probability error 2.8810603558415693e-07. See docs/V19_NUMPY_RECHECK.json. Supplied TFLite bytes hashed and match the author's verified export report. The new local parity rerun did not execute TFLite.

PASS: all 139 source XML files are well-formed. Security-test JS syntax checked. ZIP integrity verified at packaging.

NOT RUN: Android compilation, unit tests, lint, device tests, emulator rules tests, 16 KB certification. The execution environment lacks the Android SDK/JDK compiler and cannot download Gradle (network unreachable). This is not proof of build correctness. Test locally before sharing the APK.

## Remaining limitations

Do not treat the source package as production ready until verified. The baseline's unresolved unified queue/appointment bay reservation, multi-hour slots, historical migration, trusted staff provisioning, private profile directory, full cross-role live subscriptions, unlimited metrics, FCM/audit backend, 16 KB checks and device UI verification remain. Explicitly test staff assignment, bay allocation, queue issue/call/start/complete, customer updates, appointments, analytics, feedback and AI. Older booking data is retained. No broad public Firestore permissions were introduced.
