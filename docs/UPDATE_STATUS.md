# QueueNova integrated candidate — implementation and risk record

## Evidence

| Check | Outcome |
|---|---|
| Java source parsing | All 123 Java files under app/src parsed with the JDK JavacTask parser in Java 11 language mode; 0 syntax errors. This is not Android dependency/type checking. |
| XML parsing | All 139 XML source/resource files parsed as well-formed XML. Not an AAPT or visual-rendering test. |
| Pure Java smoke tests | 16/16 checks passed for completion input bounds, queue transition/capacity and analytics date/time logic. See tools/PolicySmoke.java. |
| JavaScript syntax | node --check security-tests/rules.test.mjs passed. |
| Existing and added Firestore tests | Written/updated but NOT RUN: offline npm install failed because zod-to-json-schema and other dependencies were not cached. No local emulator execution or Firestore rules compilation verified. |
| Android build/unit tests/lint | NOT RUN: Gradle 9.6.0 wrapper download failed with network unreachable. SDK/toolchain/dependency resolution did not begin. |
| Release, APK, instrumentation, device and 16 KB | NOT VERIFIED: no built APK and no Android SDK/device in this environment. |

No successful build, rules execution, live synchronization test, or physical screen rendering is claimed. The current version is not ready for deployment.

## Consolidated issue tracker

| Issue | Severity | Current status and evidence |
|---|---|---|
| QN-01 queue atomic issue and counters | Critical | Baseline transactional implementation retained. Existing security suite not run; concurrency and FIFO authorization still require runtime tests. |
| QN-02 duration >60 min and overlapping bookings | Critical | **Partial mitigation only.** Customer catalog/editor prevents advertising unsupported long appointment booking. Variable durations, overlapping vehicle/technician reservations and configurable hours/buffers require an interval-reservation migration. No unsafe duration relaxation made. |
| QN-03 appointment/queue physical capacity | Critical | Open: canonical visit and token occupancy remain separate. A trusted multi-resource reservation protocol and migration are required. Do not use scheduling and walk-ins concurrently on the same bay in production. |
| QN-04 complete history | High | Implemented source: queue completion requires one linked immutable service record including anonymous guests; appointment completion creates one linked record. New tests for missing records and ownership. Appointment start timestamp represents existing check-in timestamp, not a distinct service-start event. No historical backfill. |
| QN-05 odometer + notes | High | Implemented form and rules validation; 0–10,000,000 km or null, 0–1000 note characters. Pure validator smoke tests passed. Next service recommendations and actual cost fields not implemented. |
| QN-06 bay reactivation | High | Implemented: inactive-to-active update may refresh current service's supported types; other compatibility mutations rejected. Tests added, emulator pending. Multi-service bays, controlled maintenance state and protection of future bookings unresolved. |
| QN-07 session reads | High | Partially implemented: profile, membership and organization server checks launched in parallel on staff and admin pages. Full session cache, revocation observers and staff service optimization remain open. |
| QN-08 live synchronization | High | Source implementation of Customer home token snapshot listener; server-only metadata; detached on view/page stop and close. Existing live token tracking kept. Staff/admin reactive dashboards and booking/inbox subscriptions remain open; two-device test needed. |
| QN-09 RecyclerView | High | Real native RecyclerView/ListAdapter/DiffUtil added to vehicle history; dedicated scrolling container outside NestedScrollView. Other collections retain baseline rendering and require conversion. |
| QN-10 pagination | High | Cursor-based vehicle history pages up to 50 per request, retry and end states. Other screens and comprehensive search need pagination. |
| QN-11 filtered metrics | High | Added source-level active/upcoming query, today's confirmed appointments, date-filtered analytics. Existing bounds and non-atomic limitations disclosed. Accurate full current/historical metrics across unlimited volume remain open. |
| QN-12 feedback | High | Implemented immutable deterministic record-linked customer review with validated rating/comments. Owner/cross-owner/duplicate rule cases added; emulator not run. Existing legacy review IDs may require deduplication migration. |
| QN-13 unfinished AI | High | Feature gate disabled across customer home/navigation and staff/admin links; welcome chip hidden. No valid training artifacts attached. TFLite integration not implemented. |
| QN-14 UI/UX | Medium | Shorter splash, no toolbar appearance/AI clutter, admin service labels, compact guest pass, history/feedback forms. Full screen redesign, staff floor live labels/timer, advanced forms, login role picker, raw staff identifiers, insets and all-screen visual verification remain open. |
| QN-15 notifications and audit | High | Open. Existing WorkManager reminders retained; FCM/Cloud Functions/trusted shared inbox generation and audit records not implemented. No paid services enabled. |
| QN-16 onboarding and accounts | High | Open. Prior authenticated role/membership workflow retained; trusted invites, staff permission management, privacy-aware account deletion and data retention require backend work. |
| QN-17 production hardening | High | New index manifest. Existing dependencies/build IDs/settings preserved. R8/Crashlytics/App Check/camera migration/tablet/16 KB certification not completed. |
| QN-18 recovery and historical cancellation | High | Baseline state transitions retained; reschedule/cancellation historical retention, priority overrides, late arrivals and hold/reassign recovery need redesign. |
| QN-19 queue estimate | Medium | No fabricated ETA. Current display communicates an upper bound on earlier waiting vehicles; genuine resource-aware ETA unavailable. |
| QN-20 verification | Critical | Android and rules execution are blocked; must complete the included local procedures. |

## Compatibility and migration

- Existing token, visit, service and bay IDs unchanged; package ID unchanged.
- New service records use the pre-existing schema plus optional `vehicleLabel`. Online and historical records lacking this field remain readable. A walk-in keeps null user/vehicle IDs; an appointment uses null token ID and the visit ID as record/appointment ID.
- New security rules require records in queue and appointment completion transactions. Older clients omitting these writes will be denied. Before deploying, take a backup, test on a test database, upgrade operators together, and verify real transaction access-call limits using the emulator; do not weaken rules to accommodate old app versions.
- Existing legacy history does not get automatically rewritten. Review existing records and feedback IDs before choosing a deduplication/backfill plan. Do not assign customer identities to anonymous guests.
- Appointment slots remain hourly; there is no schema conversion or reservation migration. Existing long-duration services and older published appointments need manual reconciliation before production.
- The index manifest is a proposed configuration derived from query source. Compare with already deployed indexes in a test project. Merge any missing existing entries instead of deleting them. Confirm cloud indexes finish building before using new queries.
- Rollback: retain the original ZIP and backed-up rules/index manifest. If already testing in a dedicated project, restore the previous rules and client **together**. Preserve new service records and reviews; do not delete operational data to force compatibility. Do not roll back a live database without reviewed migration procedures.

## Windows / physical-device test sequence

1. Build, unit tests and lint; resolve every failure before any deployment.
2. Run local demo Firestore emulator suite. Confirm completion plus record is atomic, no permission leak, guest completion anonymous, duplicate review denied, bay edits constrained.
3. In a separate test Firebase project, configure Auth and test roles/memberships; install the updated APK on two devices.
4. Register customer, verify email, recover password, sign in/out, switch accounts. Confirm listeners and cached account data cannot leak.
5. Issue concurrent tokens, retry duplicate joins, enforce daily limit, call/start/finish/no-show, pause and close queue, scan QR and attempt cross-organization scans. Verify counters and bay release.
6. Complete online, guest, and checked-in appointment jobs. Check record ownership and optional odometer/notes. Test duplicate completion, invalid mileage and denied writes. Test reactivation after service type change.
7. Review history with over 50 records; load subsequent pages, rotate screen, simulate network loss; submit valid and duplicate reviews.
8. Observe customer home across two devices when staff call/start/complete; switch account, navigate away/back, background/foreground and reconnect. Confirm no stale data masquerades as live.
9. Check date rollover in Pakistan time, today/out-of-range dashboard data, report coverage markers, and all composite queries.
10. Test light/dark, small display, large fonts, gesture and three-button nav, IME, rotation and process recreation. No current screenshots or rendering evidence.
11. For release/16 KB, inspect actual APK/AAB and native libraries using Android Studio APK Analyzer and the installed build-tools zipalign `-c -P 16 -v 4` check; where native libraries exist, also inspect ELF segment alignment and test on a 16 KB Android environment. Merely setting target SDK is not proof.
12. Do not ship until remaining high/critical items are implemented, tested and approved.

Original detailed schema notes under docs were retained as baseline reference; this update status supersedes them for the changes listed above.
