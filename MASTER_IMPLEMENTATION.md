# QueueNova | Midnight Nova Atelier native implementation specification

**Phase 10 implementation note · 18 December 2026.** Keep the verified account and center as the boundary for dashboard state, record links and document export. Disable the chooser during revalidation. Dismiss it on loss of authorization and retain the server check before writing. A verified arrival ends the presentation of a queue pass. Analytics separates missing durations from known outcomes and provides a daily text table. See the [current acceptance register](ACCEPTANCE_CRITERIA.md) for evidence and limitations. This note records implementation behavior. The original criteria, production approvals and AI freeze remain in force.

**Scope:** entire pre-AI product, proposed in Phase 0. Subsequent implementation needs owner authorization. The same Android project and identity must serve a customer, an assigned technician and a center administrator from consistent records.

This document governs behavior. [Audit](ARCHITECTURE_AUDIT.md) records existing facts. [Screen mapping](SCREEN_MAPPING.md) specifies route-level Java/XML changes. [Firebase contract](FIREBASE_MIGRATION.md) defines persistence, trust and rollout. [Implementation plan](IMPLEMENTATION_PLAN.md) orders work. [Acceptance register](ACCEPTANCE_CRITERIA.md) and [test matrix](TEST_MATRIX.md) control sign-off. Follow AGENTS.md and log outcomes in PROGRESS.md.

## Product boundaries

- Retain `com.ubaid.queuepilot`, Java 11 application sources, XML, min SDK 24, compile/target 37, existing wrapper, Firebase Auth and Cloud Firestore. Preserve data, history, applicable workflows and repository boundaries. No Kotlin app code, Compose, hybrid/WebView UI, Flutter, React Native, new project, paid APIs or billing without approval. Prefer existing native and open-source facilities. Check asset licenses and dependency provenance before release.
- Use only `_references/Atelier/prototype/QueueNova_Midnight_Nova_Atelier_Validated.html`, current screenshots, `source/stability.js`, current design system, flows, motion and stabilized Android handoff. Follow owner constraints first, then stabilization corrections over inherited components. Preserve QueueNova, Nova Spark, “Time is yours”, Midnight and Platinum. No demo selectors, fictional product records, session banners, artificial startup delay or simulated authentication/scanning.
- **AI freeze overrides every source.** Phase 9 only may provide a native visual shell and read-only availability boundary. No model archive request, model work, dependencies, LiteRT/TFLite, vocabulary, preprocessing, inference, classification, action dispatch, conversation logic, scripts, Gemini, OpenAI or other AI services. No phase, release, UI approval or model availability grants permission. Phase 11 is on hold.

## Architecture and responsibility

Continue within `app/src/main/java/com/ubaid/queuepilot`. Package names are proposed seams, not a module split. Use constructor injection with a small application composition root and ViewModel factories. Leave working classes in place behind interfaces until each route switches.

```text
MainActivity + navigation/SessionRouter → ui/{auth,customer,staff,admin,shared}
  Fragment + XML + ListAdapter → viewmodels/{feature}ViewModel + SavedStateHandle
    → domain/usecase (observe, validate, submit, reconcile)
      → domain/model + domain/policy (pure Java, injected BusinessClock)
      → domain/ports (typed reads, commands, subscriptions, Session, Metrics)
          ↑ implemented by repositories/ + firebase/ + offline/
          ↑ implemented by notifications/ for alerts and routing
  ui/nova → NovaAvailability (unavailable only, no mutation or data ports)
```

| Existing | Target responsibility |
|---|---|
| MainActivity, WelcomeFragment, LoginFragment, AuthViewModel | Keep inset/splash and Auth operations. Router owns session guards, initial route, role graphs, Back and pending notification. Auth forms own their UI. SessionViewModel exposes only confirmed identity, scope, generation and recheck state. |
| Customer/Staff/AdminDashboardController | Incrementally extract each mapped destination. Feature ViewModels own immutable lists, selected IDs, filters, refresh and pending command receipts. XML renders state. DialogFragments return results to owner. No business decisions in row binders. |
| NovaWorkspaceUi, item_dashboard_card, AdminTrendView | Retain binding helpers where useful. Use typed StatusUi, semantic colors and reusable rows, metric groups, charts, sheets and focus behavior. |
| TokenStatus, AppointmentStatus, QueueCustomerPolicy, QueueOperatorPolicy and dashboard policies | Fold lifecycle decisions into TokenPolicy, VisitPolicy, AvailabilityService, AssignmentPolicy, CredentialValidator and PriorityPolicy. Keep pure formatting and validated constants. No second UI-specific transition table. |
| GaragePolicy, InputValidator, ModelValidator, CatalogManagementPolicy | Share normalization and typed validation across forms and use cases. Map malformed legacy fields to explicit unknown state. Validate input again at trusted write boundary. |
| BaseRepository, RepositoryResult, FirebaseManager, existing repositories | Keep typed errors, server-confirmed reads, session checks and transaction expertise. Introduce SessionPort, CatalogPort, QueuePort, VisitPort, ResourcePort, InboxPort and MetricRepository. Translate Firestore DTOs to immutable domain records via versioned mappers. Isolate SDK callbacks, paging and command transport. |
| AnalyticsReport, NovaAlerts, SharedInbox and CatalogCache | Centralize windowed calculations, event deduplication, safe destination parsing, opted-in local alerts and scoped read-only fallback. |

**Read flow**
```text
verified session + destination ID → authorized query/listener → source + pending flags
→ mapper → record snapshot + scope + center clock → policy projection → UI state
→ lifecycle observer → bound XML row, enabled actions and explanation
```

**Mutation flow**
```text
intent + record ID + expected revision → shared eligibility decision → confirm
→ one request ID → trusted reread + authorization + transaction
→ receipt + new revision + history/event → scoped listeners → all three workspaces
timeout → pending reconciliation → read same receipt or safely replay same request
```

Trusted processing must independently enforce the contract in [Firebase migration](FIREBASE_MIGRATION.md). Share versioned input/expected-decision fixtures across Java, rules and trusted implementations. Prefer sharing pure Java logic where compatible. Client previews never grant rights.

## Session, lifecycle and reliability

1. Offer role selection before sign-in. Public registration creates a customer only. Validate email, password/confirmation and profile using the existing policies. Support reset without account enumeration, verification resend cooldown, reload and refreshed claims. Missing verified customer profile may resume onboarding. A missing privileged profile may not self-provision. Reject incorrect role, inactive account, invalid center, mismatched or revoked membership.
2. Validate server session on resume, camera/picker return, identity change, protected navigation and consequential writes. Blank old private state while scope is unconfirmed. Switching workspace requires authentication. Changing staff center requires fresh authorization. Cancel prior users' subscriptions, pending routes, alert jobs and private caches. Do not replay an action after account switch.
3. Use a NavHost with separate role graphs, primary tab back stacks and toolbar secondary routes. Route by stable IDs including team members. Close sheet before popping destination. Back restores caller, selected item, filters and scroll. Guard unsaved edits. Preserve non-sensitive draft fields and current wizard step on rotation/process recreation, revalidate before commit. Never save passwords or QR secrets in Bundles, logs or persistent drafts.
4. Render loading, active data, explicit empty with next action, invalid field with correction, stale, submitting, pending confirmation, denied, missing/retired, conflict, network failure and retry. Disable duplicate submits. Preserve safe input on failure. No confirmation based on pending writes, cache or timeout. Conflict refreshes authoritative data and requests a new decision. Missing index is an operational error. Unknown outcome reuses the same receipt. Distinguish user cancellation from failure.
5. Bind listeners at STARTED and remove at stop/destroy or scope change. Drop callbacks with old generation or revision. Reattach with server reconciliation on reconnect. Use cursors and stable ordering. Explicitly label partial lists. Keep private cache memory-only. A previously authorized, UID/center-scoped public catalog may display with origin and timestamp while offline for less than 24 hours. Reject future timestamps, stale data and permission failures. Never book, issue, scan, approve or infer live availability offline. No silent queued consequential writes.

## Central state and policy contract

Every decision consumes persisted record, dependencies, actor, center policy version and one evaluation instant. Return stored state, effective state, permitted actions, reason, next time boundary and any evidence gap. Recompute at boundary, foreground, clock change and snapshot replacement. Reads never write business state. Device time is provisional. Server checks trusted time at commit. Use tested Java 11/API 24-compatible time utilities or approved desugaring, explicit zones and injectable instants.

**Status of policy values:** implement the following validated defaults in isolated fixtures. They are design defaults pending owner confirmation for production. Preserve stricter existing safeguards while a decision remains unresolved.

| Topic | Initial behavior and conflict resolution |
|---|---|
| Clock | Asia/Karachi, local midnight inclusive to next midnight exclusive. Store instants in UTC, derive center day with zone rules. Missing nonpilot zone blocks consequential decisions. Device zone changes never move a booking. |
| Tokens | Older-day WAITING and unarrived CALLED become effectively EXPIRED at midnight. Arrived CALLED and SERVING survive. Terminal status wins over dates and arrival. Unknown or contradictory data goes to review. |
| Visits | Accept arrival from start −30 minutes through start +15 minutes, both inclusive. Earlier means too early. Later unarrived CONFIRMED means OVERDUE. CHECKED_IN stays active until completed. Replace native −15 to end only with matching backend and fixtures. |
| Editing | Prototype permits cancel/reschedule while effectively confirmed, native requires future start. Use stricter future-only customer edits pending explicit decision for the grace window. Retain explicit missed resolution at or after scheduled end as proposed legacy safeguard. Overdue is derived independently. |
| Capacity and slot grid | Retain configured daily cap and pilot 90-day publication horizon pending approval. Replace fixed whole-hour inventory with service-duration intervals. Existing catalog range 5–480 minutes is the proposed native validation range. No invented rounding. Snapshot price, currency, duration, category, service revision and name. |
| Categories and registration | Match exact normalized enum values, never substrings. Preserve CAR, SUV, MOTORCYCLE, VAN, PICKUP and OTHER. Demo Truck may map to PICKUP only after approval. Provide neutral art for unmapped categories. Optional manufacturing year per design requires synchronized validator and rules changes. Presently required. Do not silently merge duplicate registrations. |
| Queue availability | Require active center and an enabled service. OPEN admits and calls. PAUSED stops admission and new calls but allows safe completion, cancellation and no-show resolution. Close only once all live tokens and holds are resolved. Resume same-day PAUSED, keep CLOSED terminal for that daily ID pending approval. Prototype allows broader reopening. |
| Authorization | Active matching profile and membership, exact center and assigned service plus explicit eligible bay for staff. No default grant for unassigned bays. Admin may operate only within own center. An Admin role alone grants no global access. |

### Action authority

The same policy controls visible affordances, command preflight and trusted acceptance. Require the matching environment, active identity, current center and object scope for every operation. Deny actions outside the listed grants.

| Resource | Customer | Staff | Administrator |
|---|---|---|---|
| Identity and inbox | Own profile, settings, reset and read state | Same for self, read own assignments | Same for self, separate audited staffing commands in own center |
| Vehicles and history | Own create, edit, archive, reactivate, read history | Minimal assigned job details, append completion through command | Scoped service history, no customer vehicle ownership changes |
| Queue | Own join, track, pass and waiting cancellation | Assigned service with eligible bay, intake, state, FIFO call, verify, start, no-show, cancel waiting, finish | Same operational commands in center, plus inspected orphan recovery |
| Booking | Own confirm, pass, cancel and move | Assigned visit verification, processing and completion, assigned slot publication | In-center processing and slot management including block/unblock |
| Settings and reports | Public catalog and availability only | Assignment-limited operations and sanitized totals | Center details, services, team, assignment, bays, authorized audit and feedback, Insights and export |

### Input contracts

Preserve the following local pilot limits until a coordinated change is approved. Mirror field validation in trusted code and rules where applicable, test each limit and one value outside it, and reject unknown fields. Use the exact allowed vehicle and fuel sets from `firestore.rules:35–44`.

- Full name 2–100 trimmed characters, email up to 254 and valid per Auth, registration password 8–4096 with upper/lowercase, digit, special character and matching confirmation per InputValidator. Keep current 60-second resend cooldown after successful send. Never apply new signup complexity checks to existing sign-in credentials. Proposed phone policy allows empty or 7–15 digits after removing spaces and hyphens, with optional leading plus. Align existing rule discrepancy before enforcement.
- Vehicle make/model 1–80 each, color up to 50, uppercase registration 2–20 letters/digits/spaces/hyphens including an alphanumeric. If supplied, year 1900 through agreed current year + 1. Guest intake validates registration and type without disclosing customer records.
- Service name 2–100, category 2–80, description up to 1000, PKR price 0–100000000 minor units with no rounding beyond two decimals, daily cap 1–1000, 1–6 distinct categories. Active service requires a supported mode. Keep appointment notes ≤500 and queue service notes ≤1000. Prevent unsupported references, invalid dates and negative amounts from reaching write paths.

### Queue and Nova Pulse

- Admit a customer only with an owned active compatible vehicle, active service supporting this queue, current open day and capacity. Enforce one live claim per customer/center/service across days. Replay only the identical accepted operation. Authorized guest intake requires validated type and registration, no synthetic account or fake history. Generate monotonic sequence under contention. Format Q-002-style display independently of credential.
- WAITING → CALLED only for the earliest effective waiting sequence, by qualified operator at an available compatible assigned bay. No bypass on a blocked head. Explain conflict and offer safe resolution. WAITING → CANCELLED by owner or scoped operator with confirmation. Maintain waiting links and counts even for non-head cancellation.
- CALLED → arrival verified via one trusted action storing actor and timestamp while persisted status remains CALLED. Unarrived CALLED → NO_SHOW only after explicit confirmation, before expiry. Verified CALLED → SERVING only while owning the bay. SERVING → COMPLETED records history, completion event and release atomically. Old no-bay work requires supervised drain. No new no-bay calls. Expired or terminal work cannot advance, scan, cancel again or reopen. No other transitions.
- Pulse shows service, vehicle, reference, state and five milestones Queued / Called / Arrived / In service / Ready. Derive exact ahead count from effective earlier waiting records via private calculation and owner-safe projection at matching queue revision. Exclude cancellations, other queues and called holders. Show unavailable when stale. No fabricated ETA. Surface ongoing work across days, then relevant visit and recent completion with links. A terminal pass is inactive.

### Visits, Garage and resource integrity

- Offer active compatible service, owned vehicle, authorized center, accessible future slot and clear price/duration review. Support vehicle → date/time → review → confirm, retain Back edits, recheck on submit. Intervals are [start,end). Same bay or same vehicle conflict if each starts before the other ends, including across days or services. Adjacent endpoints are valid. Reject same-slot reschedule, stale revision, unavailable service, wrong category and a past or exact-now start.
- Check live queue commitments against both bay and vehicle near-term reservations. Prototype compares now through the later of now + duration and called/started + duration. Apply that conservative horizon, snapshot duration and real occupancy at dispatch and booking. Refuse double use even after a holder overruns. Re-evaluate on start and check-in.
- CONFIRMED → CHECKED_IN via eligible arrival and occupancy → COMPLETED via scoped operator. Checked-in represents active visit processing. No extra appointment serving status. CONFIRMED → CANCELLED or reschedule remaining CONFIRMED under the policy above. Keep stable ID, retain old snapshot/event, issue new revision and revoke prior pass. Unarrived overdue → explicit NO_SHOW under the agreed missed policy. Preserve historical MISSED/RESCHEDULED labels in adapters. All other edges denied.
- Active includes live tokens and checked-in work. Upcoming includes unarrived confirmed visits through the valid grace period with explicit “arrive now” where applicable. Past includes resolved or effectively expired/overdue records and linked history. Distinguish derived from stored state in details. Never make an overdue record the next actionable arrival.
- Vehicle details link service history and active commitments. Archive/reactivate instead of deleting. Block archive, incompatible type changes, retirement, deactivation or reassignment that invalidate active/future work. Revalidate existing offers on service revisions. Protect stored historical snapshots. Admin may release a proven stale bay pointer with reason, audit and revision check. Unknown inconsistencies remain visible and blocked.
- Staff Today prioritizes actionable in-progress or arrived work, pending verification, next eligible queue head and eligible scheduled arrivals within assignment. Break ties by actionable time then ID. This ordering is proposed for review. Exclude expired, unauthorized and overdue work from action priority. Keep exceptions separately discoverable. Manage supports safe staff provisioning/linking, active membership and service assignment changes via trusted workflow, bay assignment and conflict review. No self-escalation or direct client role writes.

### Nova Pass

Keep native QR generation and ScanContract. Use a proposed ≥128-bit cryptographically random opaque, versioned, short-lived credential with server-held digest, record kind, scope, validity and revocation. Manual entry accepts the same reference with grouped readable characters. Do not substitute token numbers or slot IDs. Confirm customer/vehicle at reception. Display early appointment or waiting passes with eligibility guidance. Only unarrived CALLED or in-window eligible CONFIRMED may be redeemed. Terminal, stale, consumed, wrong kind, wrong center, unassigned, too early and overdue outcomes fail safely. First validate, show scoped preview, then explicitly commit once. Rotate on change or reissue, revalidate on resume and conceal expired QR. Never log codes. Rate-limit attempts at trusted boundary. Ask camera permission in context, support deny, permanent denial, absent camera, cancel, invalid input and manual retry. Verification never silently starts service.

### Events and reports

Foreground listeners propagate commits, calls, arrivals, starts, terminal changes, visit edits and exceptions. Persist a scoped in-app inbox independent of Android notification permission. Each event has unique ID, target type, record ID, organization and recipient. Mark read idempotently and support local hiding. On tap authenticate and reauthorize the exact destination, falling back to a safe message if removed or denied. Never trust intent extras. Save only safe pending identifiers.

Local alerts use opt-in channels and Android 13+ permission, minimal lock-screen text and immutable per-event intents. Worker reconciliation is delayed, so do not promise instant background calls. In-app listeners and device alerts fit the existing stack subject to Firestore quotas. Remote push is a separate capability. [FCM messaging is a no-cost Firebase product](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans) and [requires a trusted sender](https://firebase.google.com/docs/cloud-messaging/server-environment). Assess sender hosting, quotas and approval separately. No embedded server credentials, implied delivery or dependence on push.

| Metric | Authoritative definition |
|---|---|
| Issued today / completed today | Center token issue instant in local day / queue completion event in that day regardless of issue day. Include valid guests. Do not mix visit completion into this number. |
| Waiting / serving now | Effective WAITING / SERVING across issuance dates. CALLED reported separately. Staff active work is assigned live tokens. Center waiting may be shared only as explicitly labeled sanitized aggregate. |
| Reserved or busy / available | Distinct active bays held by live reservation, called/serving token or checked-in visit. Flag orphan pointers and keep unavailable until resolved. Available assigned bays require explicit assignment, active and free. Zero denominator means unavailable. |
| Visits | Today's effective CONFIRMED by center start date, CHECKED_IN separately live across dates. Historical scheduled activity by start within period, with cancelled, missed and overdue distinguished. |
| Insights | Today, 7 or 30 center days ending today. Compare equal preceding period. Service filter applies to both periods and export. Historical completed cohort counts completed tokens **issued** in range. Daily bars or six five-day buckets for 30 days. Show timestamps, valid wait/service sample counts, coverage and exceptions. Exclude invalid/negative durations and report exclusions. |

Use one metric implementation for Overview, Today, Insights, chart table and supported aggregate CSV. Export only current authorized scope with filter, window, units, coverage and as-of time. Recheck permission after picker. Escape CSV cells, neutralize formulas and omit identifiers and personal details. Suppress definitive numbers and export on incomplete totals. Never infer revenue.

## Native visual and interaction contract

Create semantic resources in `res/values` and `values-night` from `design_system/Design_Tokens.json`. Preserve Plus Jakarta Sans 400/500/600/700, tabular numbers where supported, 15sp body, 13sp support, 28sp title, 32sp metric and 40sp token. Use 4/8/12/16/20/24/32dp rhythm, 12–18dp gutters and radii 11 input, 12 panel, 14 vehicle, 18 hero. Respect user scaling. No fixed text heights.

| Semantic role | Midnight | Platinum |
|---|---|---|
| Background / surface / secondary | #090C14 / #121722 / #202936 | #F4F6FA / #FFFFFF / #E8EDF5 |
| Text / muted / border | #F1F5F9 / #A6B0C3 / #30394D | #172033 / #526176 / #CBD5E1 |
| Signature Indigo action / on-action / accent | #818CF8 / #090C14 / #A5B4FC | #4338CA / #FFFFFF / #4338CA |
| Glacier Cyan live / success / warning / error | #67E8F9 / #6EE7B7 / #FBBF24 / #FDA4AF | #08768A / #096B4C / #86510A / #B42346 |

Both themes retain dark Pulse hero #151B2C, text #F1F5F9, muted #BDC9E1, action #A5B4FC over #090C14 ink. Compare Nova Spark vector geometry against all three SVGs. Keep existing licensed font files. Default Midnight on fresh install, honor saved Midnight, Platinum or system. Use compact brand toolbar, divider-led rows, scoped panels and restrained grouping. Build shared native buttons, labeled fields, chip filters, icon/text status, metric grids, QR quiet zone, chart/table, accessible confirmations, bottom sheets, progress, empty and retry panels. Use real values. See [screen mapping](SCREEN_MAPPING.md) for component choices.

Nova Formation targets 800–1200 ms interruptible when ready. Press 80–120 ms ripple or 0.985 scale, selection 120–180, navigation 180–220, content 220–280 with 4–8dp displacement, sheet 250–320, vehicle 300–400 optional, success 400–600 nonblocking, milestone 300–450 ms on confirmed changes. Interrupt safely on navigation. Respect system animation scale and reduced-motion preference. No fake processing or blocked input. Use native haptics for deliberate selection, verified success and rejection per settings. Avoid scroll/background feedback.

Target [≥48dp hit regions](https://support.google.com/accessibility/android/answer/7101858), [text contrast](https://support.google.com/accessibility/android/answer/7158390) ≥4.5:1 normal and ≥3:1 large, meaningful control contrast ≥3:1. Enlarge thin bars via scrollable selectable columns and equivalent table. Provide logical focus, heading semantics compatible with API 24, visible focus, contextual action names, text plus icon, polite one-time state announcements and error focus. Hide decorative art from accessibility services. Restore focus after sheets. Test TalkBack, keyboard, insets, display scaling, 200% font and rotation. Compare matching data at 320/360/390/412/480dp across themes, account for system bars and fonts. Any visible difference needs disposition.

## Completion rule

All intended non-AI journeys and acceptance rows require implementation **and** current evidence. No open critical or high core workflow defect, unverified authorization, partial integrity path, untested 16 KB candidate or misleading AI state qualifies. Record environment limitations, especially hardware and ARM64, release artifact identity and reproducible results. Do not conflate pre-AI emulator acceptance with physical certification or publication approval.
