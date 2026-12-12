# Admin dashboard — QueueNova

## Merge and deployment
This patch assumes Packages 4B, 5A and 5B are integrated. Merge app, docs, security-tests and firestore.rules at project root. LoginFragment.java is replaced (preserves customer/staff routing). firestore.rules and security-tests/rules.test.mjs are replaced. Back up custom edits before merging. No npm or Gradle dependency changes.

1. Run `./gradlew clean testDebugUnitTest assembleDebug` (Windows: `.\gradlew clean testDebugUnitTest assembleDebug`). Expected JVM count: 101 if prior 93 retained.
2. Run the existing local emulator test command from project root. Expected 99 security tests (83 + 16). Do not publish until these pass. This package has not been emulator/device-tested here.
3. Back up published rules, paste updated root firestore.rules into Firebase Console > Firestore Database > Rules > Publish. New permission only allows limited membership list reads for organization admins; writes are denied. Keep the existing verified-email and membership rules.
4. Provision a verified ADMIN test account using the trusted-console process in onboarding-and-session-routing.md, and an active AUTOMOTIVE organization and active ADMIN membership. Do not self-promote from the app. Existing staff/customer accounts should still work. Seed only fictional data if testing the development database.
5. Test each workspace tab, search, switching workspaces, back navigation, sign out, and light/dark mode. Verify foreign membership lists fail, and that suspended/unverified accounts do not enter the workspace.
6. If Firestore requests composite indexes, use its index creation link or create the exact fields: audit_logs organizationId ASC + createdAt DESC; tokens organizationId ASC + serviceId ASC + queueId ASC + sequenceNumber ASC; notifications userId ASC + createdAt DESC. Daily queues uses organizationId and serviceDate equality filters. Wait until any required index is enabled before retesting. Other org lists are unordered and limited to 50.
7. Stage only source, tests, documentation and rules. No generated emulator logs, node_modules or credentials.

## Scope and limitations
The dashboard is server-backed and rechecks the profile and active membership on every page/refresh. Only personal notification mark-as-read writes are allowed; CRUD, membership provisioning, service bay mutation, queue/appointment processing and actual analytics remain in their planned later phases. Team displays membership IDs/roles/assignments rather than unrelated user profiles. Search only covers loaded records, maximum 50 per query. Counts are not full-organization totals. Except queue-token sequence, audit and inbox order, results are unordered. No invented records or data. Audit records are operational entries, not tamper-proof security audit. No new indexes are deployed automatically. Existing moderate npm advisories remain deferred as documented earlier. Full Android build and Firebase rules tests are required locally.
