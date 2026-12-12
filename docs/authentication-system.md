# QueueNova authentication system — Package 4A

## Installation
Merge `app` and `docs` into the existing QueuePilotAI root. This patch replaces only `app/src/main/java/com/ubaid/queuepilot/fragments/auth/LoginFragment.java` and `app/src/main/res/layout/fragment_login.xml`; the remaining files are new. Review `git status` before and after merging. Keep package ID `com.ubaid.queuepilot`, Firebase config, WelcomeFragment, nav graph, theme, icon, existing repositories and published rules unchanged.

## Architecture
Existing WelcomeFragment sends `registration_requested` via the existing `action_welcome_to_login`. LoginFragment is a single auth navigation destination with five screen states (login, registration, reset, verify, verified). AuthViewModel uses existing AuthRepository, retaining busy/result state across rotation. Passwords are not put into saved state or ViewModel fields. The password checklist measures policy requirements, not password entropy. Firebase performs account creation, login, email delivery and refresh. Registration sends verification automatically; a failed send can be retried without creating another account. Verification requires a successful reload and token refresh. A local resend cooldown is only UX protection; Firebase enforces service limits. Logout uses the existing repository, including catalog cache clearing.

## Boundaries
This package creates Firebase Authentication accounts only, not Firestore user profiles. Verified confirmation is a genuine intermediate screen with return-to-welcome and sign-out actions. Package 4B will add idempotent customer profile creation and recovery, account status checks and role routing. Existing auth sessions are recognized on entering the auth destination; automatic startup routing will be implemented in 4B. No privileged self-registration. Email verification is currently an app navigation requirement, not a server-side authorization condition in the existing rules. Strengthen and test that boundary when introducing profile initialization/role routing. Do not relax the Firestore rules. Test with your own disposable email address; not a real customer account.

## Build
From the project root run `./gradlew clean testDebugUnitTest assembleDebug` (PowerShell: `.\gradlew clean testDebugUnitTest assembleDebug`). Check actual test counts and install/run on a device. Seven new policy tests are supplied. No new external dependencies or Firebase rules changes are expected; existing Fragment/Lifecycle dependencies and branding resources are assumed. A full Android build has not been executed in the patch-generation environment.

## Manual acceptance tests
1. Welcome Sign In opens login; Get Started opens registration. System back and in-screen back work.
2. Empty/invalid email, empty login password, weak registration password and mismatched confirmation show field errors. Password toggles work. Test small screens, keyboard and large fonts.
3. Register with a new test email. Confirm Auth console account exists. Open verification link from email; return and tap Check verification. Verify that confirmation only appears after successful refresh. If email delivery fails, retry. Check spam and provider configuration.
4. Sign out, sign in with correct credentials; incorrect credentials are rejected. Existing unverified account stays on verification state. Verified account requires online refresh before confirmation.
5. Request password reset; confirm generic message, then follow email link and sign in with changed password. Test Firebase rate limits without repeated spam requests.
6. Rotate during loading and after results. Confirm no duplicate submissions, no stored password text, and no crash. Test dark/light system themes and disabled animations.
7. Disconnect internet before signing in or checking verification. Confirm no false success. Reconnect and retry. Sign out clears local catalog cache through existing AuthRepository.
8. Confirm no Firestore `users` document was created by this package. Keep a test account for 4B or delete only your disposable test account from Firebase console.

## Source references
- https://firebase.google.com/docs/auth/android/manage-users
- https://developer.android.com/topic/libraries/architecture/viewmodel

## Git
Stage only patch paths and inspect status. Commit: `Implement Firebase authentication and email verification screens`.
