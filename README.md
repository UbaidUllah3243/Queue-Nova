# QueueNova

[![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024%E2%80%9337)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Language](https://img.shields.io/badge/Language-Java%2011%20%2B%20XML-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![UI](https://img.shields.io/badge/UI-Material%203%20%2B%20ViewBinding-6366F1?logo=materialdesign&logoColor=white)](https://m3.material.io/)
[![Backend](https://img.shields.io/badge/Backend-Firebase%20Auth%20%2B%20Firestore-FFCA28?logo=firebase&logoColor=black)](https://firebase.google.com/)
[![On-Device AI](https://img.shields.io/badge/AI-LiteRT%20(TFLite)-22D3EE)](https://ai.google.dev/edge/litert)

A native Android automotive service center application (`com.ubaid.queuepilot`) for managing digital customer queues, scheduled appointments, service bays, vehicle service history, and role-based operations.

---

## Features

### Authentication & Onboarding
- **Animated Cold-Launch Splash Screen:** 1.8-second non-blocking hold (`SPLASH_MIN_DURATION_MS = 1800L`) using `androidx.core:core-splashscreen` (`SplashScreen.setKeepOnScreenCondition`), custom vector formation rendering (`NovaFormationView`), and lifecycle-safe cleanup in `MainActivity.onDestroy()`.
- **Email & Password Authentication:** Role-aware sign-in, account registration with live password strength validation (`AuthFormPolicy`), email verification checks, and password reset via Firebase Auth.
- **Sign in with Google:** Integrated through AndroidX Credential Manager (`GetGoogleIdOption` + `GoogleIdTokenCredential` → `GoogleAuthProvider.getCredential` → `signInWithCredential`) with clean handling for user cancellation, missing device accounts, and unavailable configuration.
- **First-Time Google Profile Provisioning:** Automatically initializes a Firestore `CUSTOMER` profile on first Google sign-in using the verified display name (`UserRepository.initializeCustomerProfile`), falling back gracefully to the profile completion form if the display name is absent or invalid.
- **Role & Organization Access Routing:** Enforced on the client via `AccountAccessPolicy` (`CUSTOMER`, `STAFF`, `ADMIN`, or `BLOCKED`) and verified against active organization memberships before opening Staff or Admin workspaces.

### Customer Workspace
- **Live Queue Tracking:** Real-time Firestore listener on active queue tokens with a 4-step progress timeline (`Waiting` → `Called` → `Serving` → `Done`), live wait-position bounds, and high-contrast scannable QR passes (`NovaPassDialogs`).
- **Service Discovery & Offline Cache:** Browse active automotive service centers and services with search, category filters, and local catalog caching (`OfflineCatalogRepository`, `CatalogCache`, `ConnectivityMonitor`).
- **Digital Queues & Appointments:** Join active queues (`QueueCustomerDialogs`) or reserve published appointment slots (`CustomerAppointmentDialogs`).
- **Vehicle Garage & Service History:** Manage registered vehicles (`GarageEditor`), inspect paginated completed service records (`VehicleHistoryAdapter`), and submit post-service ratings (`FeedbackRepository`).
- **Notifications & Alerts:** Unified in-app inbox (`SharedInbox`) with optional WorkManager-backed background service reminders (`NovaAlerts`, `NovaAlertWorker`).
- **Nova AI Assistant:** On-device LiteRT intent classification and dialogue guidance (`NovaChat`) for read-only status lookups and quick navigation across services, bookings, vehicles, and history.

### Staff Workspace
- **Service Floor Overview:** Quick access to assigned services, live waiting/completed counts, bay availability, and upcoming confirmed visits.
- **Queue & Walk-In Operations:** Open daily queues, call next tokens, advance/complete jobs (`QueueOperationsDialogs`), register walk-in customers (`WalkInDialogs`), and scan customer QR passes with ZXing (`PassScannerDialogs`).
- **Appointment Check-In & Completion:** Process scheduled visits and record job completion details (optional odometer reading and notes) via `JobCompletionDialog`, committing service history atomically.
- **Service Bays & Assistant:** Monitor bay occupancy and technician assignments (`CounterRepository`), plus one-tap access to Nova AI from the top app bar.

### Admin Workspace
- **Operations Overview:** Real-time daily queue totals, active service/bay/staff/appointment metrics, and public service center profile editing (`CatalogEditor`).
- **Service Catalog Management:** Create, edit, and retire services (PKR pricing, duration, daily token limits, supported vehicle types, walk-in and appointment toggles) via `CatalogManagementRepository`.
- **Service Bays & Team Permissions:** Configure service bays, assign technicians, manage appointment slots (`BayEditor`, `BayManagementRepository`), and grant or revoke individual staff service permissions.
- **Business Analytics & Audit Logs:** Date-scoped analytics (`Today`, `Last 7 days`, `Last 30 days`) with trend charts (`AdminTrendView`), CSV export (`AnalyticsExportDialog`), customer feedback review, and operational audit logs (`AuditLogRepository`).
- **Nova AI Assistant:** One-tap top app bar entry point scoped to Admin operations.

### UI & Design System
- **Material 3 DayNight Theme:** Supports Dark, Light, and System Default modes with dedicated `values/` and `values-night/` color, status pill, and drawable tokens (while keeping QR pass surfaces light and high-contrast in dark mode).
- **Unified Typography:** Consistent `Plus Jakarta Sans` type scale (`styles_typography.xml`, `dimens_typography.xml`) across layouts and dynamically inflated views.
- **ViewBinding & Edge-to-Edge Insets:** Type-safe ViewBinding throughout fragments, dialogs, and reusable `NovaWorkspaceUi` components, with single-source `WindowInsetsCompat` handling and keyboard-aware bottom navigation visibility.

---

## Tech Stack & Dependencies

Exact versions configured in `gradle/libs.versions.toml` and `app/build.gradle`:

| Category | Library / Tool | Version |
| --- | --- | --- |
| **Build Toolchain** | Android Gradle Plugin (`agp`) / Gradle Wrapper | `9.4.1` / `9.6.0` |
| **Android SDK** | `compileSdk` / `targetSdk` / `minSdk` | `37` / `37` / `24` |
| **Java Compatibility** | Source & Target Compatibility (Daemon Toolchain) | Java `11` (JDK `25`) |
| **Firebase** | `com.google.firebase:firebase-bom` (`firebase-auth`, `firebase-firestore`) | `35.2.0` |
| **Google Services** | `com.google.gms.google-services` | `4.6.0` |
| **Google Sign-In** | `androidx.credentials:credentials` & `credentials-play-services-auth` | `1.6.0` |
| **Google ID** | `com.google.android.libraries.identity.googleid:googleid` | `1.2.1` |
| **UI & Material** | `com.google.android.material:material` | `1.14.0` |
| **AndroidX Core UI** | `appcompat` (`1.8.0`), `activity-ktx` (`1.13.0`), `constraintlayout` (`2.2.2`), `fragment` (`1.9.1`), `recyclerview` (`1.4.0`) | See left |
| **Navigation** | `navigation-fragment` & `navigation-ui` | `2.10.2` |
| **Splash Screen** | `androidx.core:core-splashscreen` | `1.2.0` |
| **On-Device AI** | `com.google.ai.edge.litert:litert` | `1.4.2` |
| **Background & QR** | `androidx.work:work-runtime` (`2.10.1`), `com.journeyapps:zxing-android-embedded` (`4.3.0`) | See left |
| **Testing** | `junit:junit` (`4.13.2`), `androidx.test.ext:junit` (`1.3.0`), `espresso-core` (`3.7.0`) | See left |

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml
├── assets/
│   ├── nova/                        # On-device Nova AI TFLite model, vocabularies & policy files
│   └── plus_jakarta_sans_license.txt
├── java/com/ubaid/queuepilot/
│   ├── MainActivity.java            # Single-activity host, 1.8s splash hold & WindowInsets setup
│   ├── ai/                          # NovaChat, NovaClassifier, NovaDialogue, NovaKnowledge, NovaVectorizer
│   ├── analytics/                   # AnalyticsReport aggregation & CSV generation
│   ├── constants/                   # Status enums, roles, Firestore collection & operational constants
│   ├── firebase/                    # FirebaseManager singleton wrapper
│   ├── fragments/
│   │   ├── admin/                   # AdminDashboardController, AdminTrendView, BayEditor, CatalogEditor, AnalyticsExportDialog
│   │   ├── auth/                    # WelcomeFragment, LoginFragment, SessionResume
│   │   ├── customer/                # CustomerDashboardController, GarageEditor, VehicleHistoryAdapter & dialogs
│   │   ├── shared/                  # SharedInbox, SharedAccount, Queue/Appointment/WalkIn/QR/JobCompletion dialogs
│   │   └── staff/                   # StaffDashboardController
│   ├── models/                      # Firestore POJOs (User, Organization, Membership, Service, Queue, Token, Appointment, Counter, Vehicle, ServiceRecord, Feedback, Notification, AuditLog)
│   ├── notifications/               # NovaAlerts, NovaAlertWorker, AlertPolicy
│   ├── offline/                     # CatalogCache, CatalogEntry, CatalogSnapshot, ConnectivityMonitor
│   ├── repositories/                # Auth, User, Organization, Membership, Service, Queue, Token, Appointment, Bay, Analytics, Audit, Feedback, Notification & Offline repositories
│   ├── utils/                       # AccountAccessPolicy, AuthFormPolicy, role/feature *Policy classes, InputValidator, ModelValidator
│   ├── viewmodels/                  # AuthViewModel (session, Google/email auth, profile & organization state)
│   └── views/                       # NovaFormationView, NovaWorkspaceUi
└── res/
    ├── color/                       # Adaptive tint & button ColorStateLists
    ├── drawable/ & drawable-night/  # Material surfaces, tonal buttons, unified v2 vector icons, Google icon & dark-mode overrides
    ├── font/                        # Plus Jakarta Sans font family
    ├── layout/                      # Auth, splash, workspace, dialog, Nova AI chat & list item XMLs
    ├── menu/                        # Customer, Staff & Admin bottom navigation menus
    ├── navigation/                  # nav_graph.xml
    └── values/ & values-night/      # Material 3 themes, typography, status colors & localized strings
```

---

## Local Setup & Configuration

### Prerequisites
- **Android Studio** with Android SDK **37** installed (minimum device/emulator API **24**).
- **JDK 25** configured for the Gradle daemon toolchain (Java 11 language level).
- A **Firebase project** with Cloud Firestore and Firebase Authentication enabled.

### 1. Configure Firebase Authentication
1. Open the [Firebase Console](https://console.firebase.google.com/) and select your project.
2. Go to **Authentication → Sign-in method**.
3. Enable **Email/Password**.
4. Enable **Google** and configure a project support email.

### 2. Register Your Debug SHA-1 Fingerprint
1. From the repository root in PowerShell, generate your local signing report:
   ```powershell
   .\gradlew signingReport
   ```
2. Copy the `SHA1` fingerprint under the `debug` variant.
3. In Firebase Console, go to **Project Settings → Your apps**, register or select the Android app with package name `com.ubaid.queuepilot`, and add the debug SHA-1 fingerprint (add your release / Play App Signing SHA-1 before publishing).

### 3. Add `google-services.json`
1. After enabling Google Sign-In and saving your SHA-1 fingerprint, download the updated `google-services.json` from **Project Settings → Your apps**.
2. Place the file at:
   ```text
   app/google-services.json
   ```
3. Verify that the downloaded file contains an OAuth entry with `"client_type": 3` inside `oauth_client` so the Google Services plugin generates `default_web_client_id` for Credential Manager.

### 4. Build & Run Unit Tests
From the project root:

```powershell
.\gradlew assembleDebug testDebugUnitTest
```

To run the app on a connected device or emulator, open the project in Android Studio, sync Gradle, and run the `app` configuration.

---

## Security Notes

- **Never commit Firebase credentials or signing keys:** `app/google-services.json`, `*service-account*.json`, `*firebase-adminsdk*.json`, `*.jks`, `*.keystore`, and `.env` files are explicitly listed in `.gitignore` and must never be committed to version control.
- **Layered Access Control:** Client-side workspace routing is governed by `AccountAccessPolicy` (verifying account role, active status, and organization membership), while authoritative data protection and schema enforcement are enforced server-side by `firestore.rules` (requiring verified email claims, active user profiles, strict field validation, and active `STAFF`/`ADMIN` organization memberships).

---

## Author

**Muhammad Ubaid Ullah**
