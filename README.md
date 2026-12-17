# QueueNova

QueueNova is a native Android application for vehicle service queues and appointments. Midnight Nova Atelier includes Customer, Staff and Administrator workspaces for isolated development. See the [pre-AI report](PRE_AI_FINAL_REPORT.md) for evidence and remaining gates. Nova Intelligence is deliberately unavailable. The Android app uses Java, XML, Firebase Authentication and Firestore. The local command service handles operations that require trusted transactions.

## Set up a development checkout

Use `feature/atelier-native` from the [private repository](https://github.com/UbaidUllah3243/Queue-Nova). The Gradle wrapper, version catalog, Java sources, resources, rules, local index definitions, fictional Firebase client configuration and Node lockfile are included.

On Windows use PowerShell 7, JDK 25 for the pinned Gradle daemon, Android SDK 37, Build Tools 36.0.0, platform-tools, Node.js 24 with npm, and Python 3 on PATH. Set `ANDROID_HOME` to your SDK or use an ignored `local.properties`. The device script expects the standard SDK under `%LOCALAPPDATA%\Android\Sdk` and `emulator-5554`. The Java source level remains 11 and min SDK is 24.

```powershell
npm.cmd --prefix security-tests ci
.\scripts\Atelier.ps1 Verify
```

Run verification with the dedicated ports free. First use can download the Gradle distribution, dependencies and emulator binaries. The debug build uses `app/src/debug/demo-services.json` and the isolated ID `com.ubaid.queuepilot.local`. It does not require production credentials or the private design handoff. Keep release configuration and signing material outside Git. Release commands remain disabled until an approved service exists.

## Run locally

Boot an API 37 16 KB x86_64 virtual device on port 5554. This checkout was exercised with the existing Pixel_8_Pro AVD. Use the installed SDK emulator binary and check the runtime before continuing.

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Pixel_8_Pro -port 5554 -no-snapshot-save
# In a separate terminal after boot
adb -s emulator-5554 shell getconf PAGE_SIZE
```

Expect 16384. Choose an existing 16 KB system image if your local AVD has a different name. The test APK and debug APK install side by side with any production app. Never connect this suite to a production export.

Start these in separate terminals from the repository root. Wait for each service to be ready before starting the next.

```powershell
# Terminal 1
.\scripts\Atelier.ps1 Start

# Terminal 2
.\scripts\Atelier.ps1 Seed
.\scripts\Atelier.ps1 Serve

# Terminal 3
.\scripts\Atelier.ps1 Install
```

Use `Device` instead of `Install` for instrumentation with a freshly seeded suite. See [verification procedures](TEST_MATRIX.md) for outage tests and evidence. Use only fictional identities. The demo project uses Auth 9299, Firestore 8085, UI 4200 and command service 8189. The Android emulator uses 10.0.2.2. Keep the host services on loopback. Stop the command service and emulator suite with Ctrl+C in their respective terminals.

## Development and handoff

- Follow [AGENTS.md](AGENTS.md) for the permanent milestone workflow. Push reviewed changes only to `origin/feature/atelier-native`. Protect `main` and `backup/pre-atelier`.
- [Progress](PROGRESS.md), [Phase 1 report](PHASE1_REPORT.md), [test matrix](TEST_MATRIX.md) and [acceptance register](ACCEPTANCE_CRITERIA.md) distinguish local evidence from future verification.
- [Architecture audit](ARCHITECTURE_AUDIT.md), [implementation contract](MASTER_IMPLEMENTATION.md), [delivery plan](IMPLEMENTATION_PLAN.md) and [screen map](SCREEN_MAPPING.md) document design decisions and later work. The private reference package is supplied separately.
- [Firebase isolation and migration](FIREBASE_MIGRATION.md) describes transaction boundaries and production prerequisites. Deployment manifests are configuration only. No production operation, publication or AI integration is authorized by this workflow.
- Historical notes in `docs/` reflect earlier revisions. Use the current root documents and `scripts/Atelier.ps1` for development.
