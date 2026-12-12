# QueueNova — secure onboarding and account routing

## Installation
Merge `app`, `docs`, `security-tests`, and `firestore.rules` at the existing QueuePilotAI project root. Replace the matching Package 4A files and the Phase 3 rules/test source. Do not replace `security-tests/package.json`, `package-lock.json`, node_modules, `firebase.test.json`, gradle configuration, or google-services.json. Those are not included. Commit or back up local modifications first.

For automatic session restoration, open `app/src/main/java/com/ubaid/queuepilot/fragments/auth/WelcomeFragment.java`. If it has an `onResume()` method, add `SessionResume.openIfSignedIn(this);` after its existing logic, retaining the `super.onResume()` call. If it does not, add the following method inside the class (not inside another method):

```java
@Override public void onResume() {
    super.onResume();
    SessionResume.openIfSignedIn(this);
}
```

No import is needed because SessionResume is in the same package. The helper uses the existing welcomeFragment and action_welcome_to_login navigation IDs. Keep the original animations and navigation graph. Sign-out returns to login; Android back exits the authenticated screen instead of looping through welcome. Existing sessions are revalidated against the server on entry and on return from background while on an account landing screen. No offline role grants. Customer profile drafts are intentionally not persisted across process death; profile creation is idempotent, so a previously verified account without a Firestore profile can resume onboarding.

## Build and test before deployment
From the project root in PowerShell:

```powershell
.\gradlew clean testDebugUnitTest assembleDebug
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\security-tests\node_modules\.bin\firebase.cmd emulators:exec --config firebase.test.json --project demo-queuenova --only firestore "npm.cmd --prefix security-tests test"
```

Expected: 83 rules tests (77 original + 6 unverified-email checks) and 75 JVM tests if all previous 63 are retained. These are expected counts, not observed passing results. If a test fails, stop and inspect the output before deploying rules.

## Publish rules after regression tests pass
Back up the currently deployed rules. In Firebase Console > Firestore Database > Rules, paste the entire updated local `firestore.rules` file, then Publish. The change adds `request.auth.token.email_verified == true` to business-data access and own-profile get/create. Profile update already uses the active-account check. Unverified users can still use Firebase Authentication email verification and password recovery (these do not use Firestore). Existing authenticated test fixtures must simulate verified email. All other previous restrictions, including unfinished queue and appointment writes, remain in place.

## Account flow and test checklist
- Fresh sign-up with a test email: create account, receive link, confirm email, check verification. Complete full name and optional phone; verify the `users/{uid}` document is CUSTOMER, ACTIVE, with server timestamps and UID/email from Auth. Existing verified 4A accounts without a profile resume here. No client can select a privileged role.
- Sign out, sign in, edit profile, reopen app with a persisted Firebase session. No duplicate user document. Name and phone are editable; UID, email, role and account status are not editable by the client. Verify launch routes to the account page, not a welcome loop.
- Turn off internet and refresh account: show retry/error; no newly confirmed role access from cached data. Restore internet and retry. Verify signed-out state after logout and app restart.
- In Firebase Console, change only a dedicated test user's accountStatus to SUSPENDED. Refresh account and verify access is unavailable. Restore ACTIVE after test. Unverified accounts remain in verification flow. Do not test with production customer data.
- Privileged accounts are provisioned only by a trusted administrator using the Firebase Console at this stage. Create a separate verified test account and complete a normal profile first. Create an active `organizations/{organizationId}` document conforming to docs/firestore-schema.md, with industry AUTOMOTIVE. Change the test user's `users/{uid}.role` to STAFF or ADMIN in the console, and create `organizations/{organizationId}/memberships/{uid}` with userId matching uid, organizationId matching the document ID, role matching the profile, isActive true, assignedServiceIds an array of assigned service IDs (empty for admin if appropriate), createdAt a timestamp. Use real test service IDs for staff assignments. The app never creates privileged memberships. Enter that service center's document ID in the workspace screen. A matching active membership and active automotive organization are required before showing staff/admin landing. Reopen to recheck saved organization; disable membership and refresh to confirm denial. Test wrong org IDs and mismatched roles. Revoke test privileges afterward if not needed.
- Current account landing screens provide actual profile/session operations but are not the full Phase 5 dashboards. The staff/admin workspace selector accepts a provided document ID as a temporary pilot provisioning mechanism. The membership document remains the backend authority for privileged reads; UI profile role matching is an additional routing restriction, not the server authorization boundary. No queue or appointment writes are enabled here.

## Dependency and verification limitations
No new dependencies are added. Retain the already upgraded local testing dependencies and tar override. Last user-reported npm audit: 0 critical, 0 high, 13 moderate, deferred for local-only testing with trusted inputs; review periodically. Do not force downgrade or approve scripts merely to suppress warnings. Use the same demo-queuenova emulator command, not a live project. This patch has only static source and pure Java policy checks in the generation environment. Full Android compilation, emulator security regression, actual cloud rules deployment, email and device testing must be performed by the student. Do not report these as passed until observed.
