# QueueNova | Dependency and delivery plan

**Phase 10 closure update · 21 December 2026.** The implementation through 29ad110 is available on feature/atelier-native. The [acceptance register](ACCEPTANCE_CRITERIA.md) tracks 44 local passes, four external checks and four locally incomplete evidence sets. Additional test harnesses cover a 251-service catalog and access loss during camera and document selection. Follow [the current handoff](PRE_AI_FINAL_REPORT.md) for remaining verification. No production rollout or AI work is authorized.

**Execution through Phase 10, 17 December 2026.** The owner accepted the isolated Phase 1 baseline and authorized Phases 2–10. The sections below preserve the planned scope. Consult the [engineering report](PRE_AI_FINAL_REPORT.md), [acceptance results](ACCEPTANCE_CRITERIA.md) and [pilot contract](FIREBASE_MIGRATION.md) for the actual implementation.

The retained Java/XML workspaces use WorkspaceNavigation and NovaWorkspaceUi. Phase 3 hardened entry and recovery, Phase 4 added Customer workflows, Phase 5 assigned Staff work and Phase 6 Administrator operations and reports. Phase 7 connected event listeners, record detail and saved catalogs. Phase 8 refined native motion, type and scaling. Phase 9 permits an unavailable visual surface only. Phase 10 checks the integrated candidate. No phase or UI approval lifts the AI freeze. Deployment, paid hosting, live migration, publication and AI remain unauthorized.

Use the [master contract](MASTER_IMPLEMENTATION.md), [screen inventory](SCREEN_MAPPING.md), [persistence plan](FIREBASE_MIGRATION.md), [acceptance register](ACCEPTANCE_CRITERIA.md) and [test matrix](TEST_MATRIX.md) together. File targets below are proposed. Keep the single existing module, package, Java 11 and supported SDKs. Characterize working paths before extracting them. Keep changes reviewable by feature.

## Dependencies

```text
0 evidence → owner review → 1a isolation → 1b policy / 1c authority → 1d contracts
                                                ↓
2 components + session-aware graph → 3 identity → 4 customer → 5 staff → 6 admin
                                    1d supplies real command paths to each role
4 + 5 + 6 → 7 integrated journeys → 8 interaction/accessibility → 9 unavailable Nova
1–9 accepted together → 10 candidate verification and handoff
11 ON HOLD
```

Authorization, concurrency, accessibility and failure recovery begin with the first affected slice. Phase 7 proves cross-role behavior, Phase 8 refines interactions. Deferring those fundamentals until polish would leave earlier slices untestable.

## Phase 0 · Audit complete

Baseline B01–02, dispositions and risk register recorded in [architecture audit](ARCHITECTURE_AUDIT.md). Owner accepted the Phase 0 audit. The original APK was inspection-only. Use the isolated Phase 1 build for runtime work.

## Phase 1 · Backend and architecture foundation

The following table records the original plan. Actual delivery uses `scripts/Atelier.ps1` to preserve the existing verification script, `domain/BusinessClock` and `Decisions` with the original policy adapters, `CommandRepository` plus local Node handlers, v2 models, `RecordFeed` and `LiveRecords`. Repositories retain their Android task contract. The privileged boundary has no production endpoint. The local pilot tests protected edits, membership suspension, holder recovery, contention, outages and server-confirmed workflows. Production decisions in [the migration plan](FIREBASE_MIGRATION.md) remain separate. Existing views use compatibility adapters. Route-wide observable paging, full visual coverage and physical-device signoff remain in the later phases.

| Work package | Inputs and concrete output | Exit and rollback |
|---|---|---|
| 1a Local safety | Review both emulator configs. Extend repository `firebase.test.json`, `security-tests/rules.test.mjs` and `scripts/Verify-QueueNova.ps1`. Add fail-closed debug-only composition in `app/src/debug`, release verification and disposable fixtures. Guard FirebaseConnectionInstrumentedTest, Worker and direct default Auth use. | F01 and negative outage tests first. If bootstrap fails, disable connected execution. Never revert a running tester to production. |
| 1b Characterize and unify | Retain existing policy tests as baseline. Create `domain/model`, `domain/policy` and semantic fixtures. Implement BusinessClock, TokenPolicy, VisitPolicy, AssignmentPolicy, AvailabilityService, CredentialValidator, PriorityPolicy, metric definitions and legacy mappers. | DM01, decision matrices and old/new differences reviewed. Compare read-only projections on fixtures. Leave older UI on its prior adapter until the complete slice works. |
| 1c Authority and schema | Agree trusted command hosting and cost model. Implement local-only handlers, schema version and stale-revision guards, reservation ledgers, claims, FIFO, occupancy, credentials, operation receipts and event contract. Update root rules and index manifests locally. | F02–06 and DM02, negative direct-client tests, races Q04/V02/V04 and two dry runs with restore evidence. If a guard cannot be enforced, block that command. No partial version switch. |
| 1d Adapters | Introduce `domain/ports` and constructor-bound `repositories`. Keep RepositoryResult and existing reads. Add paging, scoped subscriptions, safe DTO parsing, command reconciliation and catalog freshness. | Prove successful, invalid, stale, denied and interrupted cases through actual emulator adapters. Preserve read compatibility. Return to fenced read-only mode on divergence. |

**Gate before UI writes:** authorized backend design for the affected flow, tested rules and handler, failure evidence and deterministic test fixtures. Approval of a local prototype is separate from production hosting. Pending provider decisions can coexist with pure Java and local emulator work. No production rollout until the migration runbook is approved.

## Phase 2 · Native Atelier system

- Update semantic colors, appearances, styles, font mappings, dimensions, Spark vectors and motion tokens in `res/values*`, `drawable` and `font`. Reuse licensed assets. Build typed view bindings, toolbar, navigation, row, form, status, dialog, sheet, chart, Pulse and pass primitives.
- Refactor MainActivity and `res/navigation/nav_graph.xml` incrementally. Introduce WorkspaceHost, SessionRouter, role graphs, `menu_dashboard_*` and state panels. Preserve system splash, safe insets and Back. Keep destination ownership explicit during controller extraction.
- Exit UI01–03 component and navigation portion with reference overlays and small-screen proof. Record review deviations. Risk is route regression or theme contrast. Keep compatible old bindings until their consumers move, with no duplicate active hosts.

## Phase 3 · Identity and account management

Extract L modes from [screen mapping](SCREEN_MAPPING.md) into role selector, sign-in, registration, verification, recovery, onboarding and center entry. Preserve AuthRepository, UserRepository and MembershipRepository guardrails. Put scope generation, foreground validation and logout in SessionViewModel. Adopt shared account, profile, theme, alert preferences, motion, help and guarded pending routes.

Exit AU01–04, UI03 and F02–03 with cold, warm, background, account-switch and role-denial evidence. Risk is private-state leakage. On failure return to a cleared authentication gate, never default to an authorized home.

## Phase 4 · Customer

1. Migrate CustomerDashboardController catalog, center selection, Garage, vehicle editor/profile and linked history to scoped lists. Add category artwork and disclosure.
2. Connect joining, Pulse, tracking, cancellation and pass presentation to QueuePort. Use live rank and receipt handling.
3. Build the booking wizard, Visits tabs, detail, stable edits and cancellation against VisitPort. Test denied writes, historical snapshots, old data and interrupted drafts.

Exit C01, G01–02, customer Q01–03, V02–05 and P01 contracts against real seeded transactions. Risks include duplicated issuance and disappearing bookings. Disable an unsafe submit while preserving reads and receipt lookup. Do not fall back to the old mutable slot writer.

## Phase 5 · Staff

Extract StaffDashboardController into Today, Queues, Scan, Visits and Bays. Add assignment-aware selectors, priorities and exception information. Connect WalkInDialogs, shared queue actions, arrival gate, service notes and completion. Implement manual and camera verification using existing ZXing in a lifecycle-owned launcher. Add authorized publication, check-in, missed resolution and detail flows. Use Admin seed data before the Admin UI exists.

Exit S01, staff S02, Q01–06, V01/V04/V05, P01–02 and F03–04. Risk is stale assignment, duplicate confirmation or occupied bay. Keep current state visible and disable a disputed action. Reconcile holders before reopening writes. Record hardware verification pending.

## Phase 6 · Administrator

Extract AdminDashboardController into Overview, Operations, Insights and Manage. Reuse the Staff operational use cases with explicit Admin scope. Add center, team, service, bay and slot editors, membership controls, dependency review and audited orphan recovery. Retain real audit, feedback and service history reads. Refactor AnalyticsReport, BusinessAnalyticsRepository, AdminTrendView and AnalyticsExportDialog to share filters, coverage, chart/table and authorized CSV.

Exit A01–04, S02, V01, M01–02 and negative foreign-center tests. Risk is overbroad access or destructive catalog edits. Disable affected command or export, preserve readable history and record outstanding discrepancies.

## Phase 7 · Integrated behavior

Wire event delivery and subscriptions across active screens. Extend SharedInbox, NovaAlerts, NovaAlertWorker and NotificationRepository. Add per-record routing after reauthentication, opt-in local notification handling, listener teardown and state reconciliation. Rehearse mid-transaction failures, lost acknowledgements, concurrent role sessions, midnight rollover, paging and restore. Inspect read/write volumes. Remote push needs separately authorized trusted delivery and cost review.

Exit NT01–02, RE01–03, Q03/Q06, DM02, P01 and M01 across simultaneous clients. If delivery fails, preserve event receipts and show degraded sync. Never repeat a business mutation to reproduce an alert.

## Phase 8 · Interaction, visual fidelity and accessibility

Compare each mapped route with equivalent validated captures. Finish Formation, transitions, native feedback, reduced motion, 48dp targets, chart alternatives, large text, TalkBack, landscape, IME and responsive pass presentation. Run camera permission, manual fallback, QR decode and lifecycle tests. Profile representative lists, charts and cold launch. Do not defer implementation for lack of hardware.

Exit UI02, UX01–02, P02 and RE03 with documented differences and physical limitations. Revert an animation or decorative treatment independently of the underlying authorized action. Keep accessible text and controls.

## Phase 9 · Nova Intelligence interface only

Use `ui/nova/NovaIntelligenceFragment`, `fragment_nova_intelligence.xml` and an availability-only interface. Match the orbital visual hierarchy, mark assistance unavailable, disable sending and suggestions, and preserve normal navigation. No model work or scripted replies.

Exit AI01 plus all ordinary journeys with availability permanently false. Remove any unintended dependency or interaction before acceptance. The freeze remains in force.

## Phase 10 · Pre-AI verification and handoff

Run the full acceptance register on the final isolated candidate. Repeat build, forced JVM tests, lint, Android instrumentation, rules, trusted-handler, contention, migrations, workflows, visual and accessibility checks. Inventory libraries and ABIs, verify ELF and ZIP and run the exact APK on 16 KB x86_64. Separate ARM64 static evidence and runtime limitations. Record corrected-defect regressions, actual executed totals, failures and untested paths.

Deliver reproducible source revision/change inventory, build environment, artifact digest, pre-AI APK, test ledger, redacted screenshots, migration rehearsal and rollback notes, release limitations, permissions and dependency inventory. Exit PK01/E01/E02 only when final criteria hold. A failed check holds the candidate. Keep the prior compatible artifact and fenced data. No release publication.

## Phase 11 · STRICTLY ON HOLD

Separate explicit owner authorization required. No implementation work is planned.

## Owner decisions and checkpoints

| Decision | Needed before | Proposed safe course while unresolved |
|---|---|---|
| Phase 1 authorization | Received for local A–E | No authority for deployment, release or Phase 2. |
| Trusted processing host, access model, credentials, rate limits and ongoing cost | Production-facing command design sign-off | Use isolated prototypes only. Keep infeasible writes blocked. |
| Approve center policy values, pause/reopen, grace-period edits and missed handling, horizon and duration, staff slot permissions, assignment/provisioning authority, category equivalents and optional year | Enable affected production behavior | Use labeled fixture defaults in master specification. Preserve stricter safeguards for disputed actions. |
| Validate reference deviations, artwork and accessibility changes | Visual acceptance | Keep Atelier identity and document platform adaptations. |
| Cloud inspection, backup/restore, index and rule deployment, migrations, billing, account or production changes | Each external operation separately | No automatic cloud step. Follow [migration safeguards](FIREBASE_MIGRATION.md). |
| Physical test availability and release acceptance | Hardware claims or publication | Keep pending matrix and emulator-only limitations visible. |

After every authorized work package, update PROGRESS and affected acceptance rows with exact changed paths, executed checks, failures, outstanding decisions and evidence. Re-run impacted tests immediately and the full suite at integration gates. Never stage local secrets, change branches or commit automatically.
