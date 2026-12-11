# QueueNova — Firestore security foundation

Scope: automotive pilot, Firebase Spark, default Standard Firestore database.
This is a restrictive baseline for the Step 3.8 repositories, not final production rules.
No privileged or queue/booking writes are enabled yet. Deploy expanded rules alongside each future transaction implementation, after negative and concurrency tests.

## Installation
Copy `firestore.rules` to the project root and merge `docs/` into the project.
In the QueueNova Firebase Console, Firestore Database > Rules, preserve a copy of the existing production rules, then paste the contents of `firestore.rules` and review. Run simulator checks before publishing. If validation fails, retain the previous deny-all rules. Do not use real customer data until full emulator tests pass.

## Access policy
- Authenticated users may create only their own CUSTOMER profile, including unverified accounts during onboarding. Profile reads are owner-only; only name, phone and update time are mutable by clients. Email verification gating will be designed with Phase 4.
- Operational reads/writes require an ACTIVE user profile. Suspended users may read their own profile but not edit it or access operational data.
- Customers can create and edit their own active vehicles. Owner, document ID, timestamps of creation and activation cannot change. Missing vehicle gets are permitted for the repository's create transaction; existing foreign vehicles are denied.
- Membership records are privileged, provisioned via trusted administrative access. Membership, not the profile role alone, is the authority for staff/admin access. Staff require an active membership and assigned service. Admins are scoped to their organization.
- Signed-in active users can read active automotive organizations, active services, queue summaries and available slots. Keep those documents free of private data. Queue summaries currently readable across organizations. Service/queue visibility refinements will be addressed with organization management.
- Private tokens, appointments, service records and feedback are owner- or service-operator-readable. Counters are operator-only (private staff/token IDs). A staff-wide service catalog query is not authorized unless restricted to active services; admin organization queries are permitted.
- Notifications are owner-readable; only isRead=true can be written. Audit logs are admin-only.
- All list queries require limit <= 50, matching BaseRepository. Queries must constrain owner or organization/service as appropriate; rules do not filter query results. Composite indexes may be required (see repository architecture).
- User/vehicle validation imposes initial field lengths. Phone rule checks a plausible format, not ownership or exact national validity. These limits must be reconciled with future UI. No unrestricted writes.

## Test plan (not executed)
Use Rules Playground for direct get/create/update/delete simulations or Emulator Suite for actual queries and transactions. Use fictional records only. Console edits bypass client rules; do not interpret them as successful authorization tests.

| Test | Expected |
|---|---|
| Unauthenticated get /users/customerA | DENY |
| Authenticated customerA get /users/customerA (including missing) | ALLOW |
| customerA get /users/customerB | DENY |
| customerA create own profile with role ADMIN | DENY |
| customerA create own valid CUSTOMER profile, email matches auth token, both timestamps equal request time | ALLOW |
| customerA change own role, accountStatus or uid | DENY |
| Active customerA get own vehicle | ALLOW |
| Active customerA get existing customerB vehicle | DENY |
| Active customerA get missing vehicle ID before create | ALLOW |
| Active customerA create vehicle with another user's UID | DENY |
| Active customerA change vehicle owner or activation | DENY |
| Suspended customerA query vehicles | DENY |
| Active customerA query own tokens with userId equality and limit 50 | ALLOW |
| customerA list all tokens without owner constraint | DENY |
| Staff with active org A membership and service X assignment read matching token | ALLOW |
| Same staff read org B or unassigned service token | DENY |
| Customer read a reserved slot | DENY |
| Customer read counter containing staff/token IDs | DENY |
| Customer update own notification isRead to true only | ALLOW |
| Customer edit notification title or create a notification | DENY |
| Client write queue/token/appointment/service record/membership | DENY |

For positive operational cases, seed ACTIVE user profiles and required membership/documents in an emulator using trusted test setup. Firebase rules syntax validation, query compatibility, emulator tests and concurrency/security tests are pending until performed locally. If any negative test unexpectedly allows access, revert to deny-all and investigate before continuing.

## Git
Stage firestore.rules and this document. Do not commit credentials, Firebase service account keys, or real customer data. Publishing cloud rules is separate from Git.
