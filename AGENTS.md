# QueueNova engineering instructions

These instructions apply throughout this repository. Upgrade the existing QueueNova Android app in place to Midnight Nova Atelier. Work only on the phase the owner has requested. Preserve working functionality, existing user data, historical records and Git history.

## Strict AI implementation freeze

Nova AI is out of scope until the owner explicitly authorizes AI integration. UI approval, completion of any phase, older project plans and the Atelier handoff do not lift this freeze.

- Do not integrate Nova AI V19 or another model. Do not train, retrain or modify models.
- Do not add TensorFlow Lite inference, model-specific dependencies or preprocessing, intent classification, AI action dispatch, Gemini or OpenAI APIs.
- Do not simulate intelligence or copy scripted prototype responses into the app.
- Only in a later requested UI phase, implement the Nova Intelligence visual interface and a model-independent integration boundary. Clearly state that AI is unavailable. Keep every other feature usable independently of AI.
- Record conflicting guidance in `PROGRESS.md` and apply this freeze. The model documentation, labels and scripted demo are reference material only.

## Autonomous product improvement

Within each authorized phase, proactively fix meaningful defects and improve usability, design fidelity, accessibility, reliability, security, performance and maintainability. Review real workflows across roles, small screens and unreliable connections. Retain tested behavior and centralized policies. Verify improvements, add regression coverage and record the problem, benefit, changes, evidence, limitations and precise next task in PROGRESS.md. Follow the milestone workflow below. This mandate survives interruptions and grants no additional scope, business policy, infrastructure, production or AI authority.

## Before making changes

1. Read `PROGRESS.md`. Verify the repository root, branch, HEAD, baseline and staged, unstaged and untracked files. Development started on `feature/atelier-native` at `883dd61`. Never modify `backup/pre-atelier`.
2. Preserve local documentation, scripts and untracked files. Never delete untracked files, reset the repository or run destructive Git commands. Switch branches only with authorization. Follow the authorized milestone workflow below.
3. Keep `_references/` excluded from Git and read-only. Never disclose or commit `docs/presentation-accounts.md`. Check local exclusions in each checkout. Protect credentials, signing material, local configuration and user data. Inspect scripts and documentation for sensitive data before proposing staging.
4. Audit the affected functionality before modifying it. Retain suitable components and refactor incompatible ones systematically. Avoid unrelated rewrites, new applications and unnecessary dependency changes. Prefer free and open-source dependencies.

## Development branch synchronization

The owner authorizes routine commits and pushes for reviewed QueueNova work after each meaningful milestone. Use the existing private origin `https://github.com/UbaidUllah3243/Queue-Nova.git` and only `feature/atelier-native`. These instructions apply to subsequent authorized phases. This is an agent workflow, without a background job or Git hook.

1. Implement the authorized slice and run the relevant tests. Investigate failures, correct significant regressions and rerun affected checks. Keep the evidence tied to the tested state.
2. Check the current branch, HEAD, origin fetch and push URLs, remote refs, status including untracked and ignored paths, and all staged and unstaged diffs. Preserve unrelated work and any pre-existing index entries.
3. Review each proposed file and pending commit for secrets, personal data, credentials, private references, training data, emulator exports, generated binaries and caches. Keep only reproducible sources, appropriate documentation and fictional fixtures. Respect exclusions and never force-add ignored files.
4. Stage an explicit reviewed list using `git add -- <paths>`. Inspect the staged diff and run `git diff --cached --check`. Create a descriptive commit for the verified milestone. Avoid broad staging, history rewriting and empty checkpoints.
5. Push with `git push origin feature/atelier-native`. When establishing initial tracking use `git push -u origin feature/atelier-native`. Confirm `git rev-parse HEAD` equals the exact head returned by `git ls-remote --heads origin refs/heads/feature/atelier-native`. Check the upstream and remaining local changes.
6. Record the commit ID, included work, tests, remote comparison and limitations in `PROGRESS.md`. Include this record in the next commit or a final documentation checkpoint. Verify that push too and report its own hash in the handoff, avoiding a self-referential commit.
7. Continue the authorized task automatically without pausing for routine owner approval. Respect environment permission checks. If the branch, remote or index is unexpected, authentication fails, or histories diverge, protect local work and investigate. Report unresolved blockers without secrets and continue independent work. Never claim synchronization on a failed or unverified push.

Never push or merge to `main`, modify `backup/pre-atelier`, force-push, delete branches, change visibility or rewrite history. Separate authorization is required for any change to protected-branch policy. Git synchronization grants no cloud, publication, production-data, AI or new phase authorization.

## Native product and design

- Keep application ID `com.ubaid.queuepilot`, Java application sources, XML layouts, Firebase Authentication and Cloud Firestore. Preserve supported Android versions and 16 KB memory page compatibility. The baseline uses min SDK 24, compile and target SDK 37, and Java 11 source and target compatibility. A newer build JDK is no reason to change Java compatibility.
- Do not introduce Kotlin application sources, Flutter, React Native or a WebView replacement.
- Use only the validated `_references/Atelier/` package as the design and product reference. Start with `prototype/QueueNova_Midnight_Nova_Atelier_Validated.html`, the screenshots, design system and Android handoff. Respect the stabilization addendum and current business rules, metrics, state transitions and role matrix. Ignore older editions and `source/base/` as implementation references.
- Preserve Atelier branding, typography, motion, accessibility and native layout fidelity. Compare native screens against equivalent reference states, themes and widths. Provide meaningful loading, empty, error, retry and recovery states.
- Distinguish demonstration defaults from approved production policy. Keep fictional records, demo controls, simulated authentication, scanning and browser storage out of production.

## State, data and authorization

- Separate presentation, UI state, business logic and repositories. Centralize rules and consequential mutations so Customer, Staff and Administrator see consistent state. Avoid duplicate implementations.
- Use stable document IDs. Validate identity, role, center, ownership, assignment and record eligibility independently of UI visibility. Enforce authorization through Firebase rules and trusted operations.
- Recheck current state and conflicts in appropriate Firestore transactions. Keep related changes atomic and retries idempotent. Preserve service snapshots and history. Distinguish current state, daily events and historical cohorts.
- Use the isolated `demo-queuenova` Firebase emulators for testing. From the Android emulator use `10.0.2.2` for host services. Confirm the actual application rules are loaded before authorization tests. Permissive emulator results cannot establish security.
- Do not change production Firebase records, deploy rules or indexes, or run cloud migrations without explicit authorization.

## Verification and reporting

- Test success, invalid inputs, boundaries, permission denials, contention and failure recovery. Exercise cross-role workflows with emulator data. Run relevant build, lint and test tasks for implementation changes.
- Verify the actual APK on a 16 KB emulator. Check packaged ABIs, APK alignment and ELF load segment alignment for all native libraries. Measuring the emulator page size alone is insufficient.
- Implement hardware-dependent behavior in the appropriate phase. Keep physical camera performance, haptic quality, battery performance and physical-device acceptance pending until tested on hardware.
- Update `PROGRESS.md` with changes, checks actually run, outcomes, open questions and blockers. Separate supplied evidence from local results. Never claim an unexecuted test passed.
