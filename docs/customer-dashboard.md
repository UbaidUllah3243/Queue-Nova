# QueueNova — Customer workspace (Package 5A)

## Install
Prerequisite: Package 4B merged, session hook added to WelcomeFragment, tests passed, and updated Firestore rules published. Back up or commit local changes first. Merge app and docs into QueuePilotAI. This patch replaces only LoginFragment.java and fragment_login.xml from 4B. It adds the customer controller, two layouts, menu, icons, strings, display policy and tests. No changes to Firestore rules, Gradle, WelcomeFragment, npm dependencies or Firebase configuration.

Run `.\gradlew clean testDebugUnitTest assembleDebug`. Expect 83 JVM tests if all 75 previous tests remain. Run the existing 83 Firestore rules checks again if they were not run for 4B. No new rules changes are needed.

## Actual scope
The existing AuthViewModel remains the account and role gate. Customer workspace is shown only for its confirmed CUSTOMER state. The old auth form is hidden while the workspace is visible; changing role, signing out, editing profile or session revalidation destroys the workspace and invalidates in-flight callbacks. Staff and admin landing views are unchanged. Native bottom navigation (Home, Services, Bookings, Nova AI), account and notifications shortcuts, search, back navigation, and theme-aware cards. Server reads only, no invented catalog records, no fake metrics or AI replies. The selected service center is transient and resets when the session is revalidated. Back from a non-home page returns home; back from service list returns to centers; back from history returns to garage. Profile editing reuses the validated 4B flow.

Home displays the latest loaded token, total queue waiting count when available, upcoming appointment from the bounded result set, recent notification summary and vehicle count. Exact personal position, people ahead, ETA, real-time listeners, appointment and token writes, vehicle CRUD, QR, notification generation and AI inference are deferred to their planned feature modules. The AI tab explicitly states availability. No offline dashboard access yet: 4B revalidates session on foreground, and the private data repositories are server-only. The earlier offline catalog cache is preserved for future catalog UI integration. Data is limited to 50 per query, and search filters those loaded results. Dates use device locale and time zone. Pilot prices use PKR minor units. New static dashboard labels are partly Java strings; localization can be completed before release.

## Firebase composite indexes
Existing repositories order records by timestamps. If a query reports an index error, use Firestore Console > Indexes > Composite to create the corresponding collection-scope index (all equality fields ascending; ordered field descending). Existing indexes can be reused. Do not change rules to bypass errors. These queries may need:
- tokens: userId ASC, createdAt DESC
- appointments: userId ASC, startTime DESC
- notifications: userId ASC, createdAt DESC
- service_records: userId ASC, vehicleId ASC, completedAt DESC
Wait for indexes to be enabled, then refresh the relevant page. The emulator may not enforce the same index requirements as the live database. No automatic index deployment is included.

## Acceptance tests
Sign in as an existing verified ACTIVE customer; dashboard should open automatically. Try Home, Services, Bookings, Nova AI and the profile/inbox buttons. If no organizations or records exist, genuine empty states should appear. For catalog data use an administrator-provisioned automotive test organization and valid active service documents as defined in docs/firestore-schema.md; no fake production records are shipped. Check local search, service descriptions, prices, navigation/back and font scaling in both themes. Check profile edit, logout, relaunch, and offline/retry behavior. Test notification mark-as-read with a trusted test fixture. Verify a STAFF or ADMIN account continues to its own authorized landing and never gets this customer screen. Verify a suspended customer cannot access dashboard on reentry. Inspect UI screenshots on your own device. Do not mark functionality passed until observed.

## Git
Stage only app/src/main, app/src/test and docs/customer-dashboard.md. Commit message: Implement customer workspace and service catalog dashboard. No phase numbers. Existing npm audit limitations remain documented in docs/firebase-verification.md.

## Verification limitations
This is a source patch built against the delivered 4B and repository source files, not a complete Android project. Android SDK build and runtime are not available in the generation environment. Unit test logic, XML parsing and source integration are checked locally where possible; device compilation and actual Firebase reads remain student verification. No rules changes or new backend writes are added beyond the preexisting notification/profile operations.
