<div align="center">

<img alt="DNledger — Offline-first student custody ledger and personal IOU tracker" src=".github/assets/masthead.svg" width="100%" style="max-width: 820px;" />

<br />

[![Version](https://img.shields.io/badge/version-1.3.13-0f5132?style=flat-square&labelColor=1a1f1a)](app/build.gradle.kts)
[![Platform](https://img.shields.io/badge/android-8.0%2B%20(API%2026--35)-1a1f1a?style=flat-square&labelColor=2c322e)](app/build.gradle.kts)
[![ABI](https://img.shields.io/badge/abi-arm64--v8a-1a1f1a?style=flat-square&labelColor=2c322e)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/kotlin-2.3.20-0f5132?style=flat-square&labelColor=1a1f1a)](gradle/libs.versions.toml)

[Capabilities](#architecture--capabilities) &ensp;·&ensp; [Architecture](#architecture) &ensp;·&ensp; [Tech Stack](#tech-stack) &ensp;·&ensp; [Build](#building-from-source) &ensp;·&ensp; [Privacy](#privacy--permissions)

</div>

---

## Overview

DNledger is a native Android application built with Kotlin and Jetpack Compose for tracking money held in trust on behalf of students alongside personal IOUs. Every balance is stored as integer paise in a local Room database to prevent floating-point rounding errors, with zero network permissions and full dark-mode support.

- **Precision arithmetic**: Integer paise storage (`PaiseBalance`) with Indian digit grouping (`₹1,23,456.00`).
- **Offline by design**: Ledger records remain strictly on-device; network access is used only when you explicitly tap *Check for updates*.
- **Reversible history**: Transactions support voiding and restoring without destructive removal.
- **Portable exports**: Generate PDF summary reports and per-student statements, or export/restore full JSON and CSV backups via the Android share sheet.

## Architecture & Capabilities

| Module | Screen / Layer | Capabilities |
|:---|:---|:---|
| **Home** | `ui/features/home` | Total custody balance card, personal IOU snapshot with directional split bar, top student balances, date-grouped recent ledger activity, tag summary sheet, and PDF summary export. |
| **Students** | `ui/features/ledger` | Searchable, filterable, sortable student roster (`Held Funds`, `Settled`, `Overdrawn`), swipe-to-archive/delete with undo, contact picker integration, transaction logging (`Received`, `Given`, `Adjustment`), overdraw resolution, and per-student PDF statements. |
| **Personal IOUs** | `ui/features/personal` | Active and settled/archived views, three-column summary card (`Net balance`, `Owed to you`, `You owe`), grouped directional sections with count badges, partial repayments with undo, optional due dates, and shareable reminders. |
| **Settings** | `ui/features/settings` | Light / Dark theme toggle, full JSON and CSV backup export, and validated JSON backup restore with confirmation dialogs. |
| **Persistence** | `data/local`, `data/repository` | Room database with type converters, DAOs for students, transactions, and personal items/repayments, and a legacy SQLite database adapter. |
| **Services** | `data/service` | Native Android PDF rendering (`PdfDrawing`, `SummaryPdfService`, `StudentStatementPdfService`), backup serialization, contact lookup, and `FileProvider`-backed sharing. |

## Architecture

```text
  Jetpack Compose UI (Material 3)
  ├── Home        ├── Students       ├── Personal       └── Settings
  │               │                  │                  │
  ▼               ▼                  ▼                  ▼
  ViewModels (StateFlow + Coroutines)
  ├── DashboardViewModel  ├── StudentsViewModel  ├── PersonalViewModel  └── SettingsViewModel
  │                       │                      │                      │
  ▼                       ▼                      ▼                      ▼
  Repositories & Services (AppContainer)
  ├── StudentRepository   ├── TransactionRepository  ├── PersonalRepository
  └── BackupService       └── PDF / Share / Contact Services
  │
  ▼
  Room (SQLite) · Integer paise storage · Local-only persistence
```

## Tech Stack

| Layer | Library / Tool | Version |
|:---|:---|---:|
| **Language** | Kotlin | `2.3.20` |
| **Build System** | Android Gradle Plugin / KSP | `8.10.1` / `2.3.6` |
| **UI Toolkit** | Jetpack Compose (`ui`, `foundation`, `animation`) | `1.10.0` |
| **Design System** | Material 3 | `1.4.0` |
| **Navigation** | Navigation Compose (type-safe routes) | `2.9.6` |
| **Lifecycle** | `lifecycle-{runtime-ktx,runtime-compose,viewmodel-compose}` | `2.9.4` |
| **Persistence** | Room (`runtime`, `ktx`, `compiler`) | `2.8.5` |
| **Concurrency** | `kotlinx-coroutines-android` | `1.9.0` |
| **Serialization** | `kotlinx-serialization-json` | `1.8.1` |

## Project Layout

```text
app/src/main/
├── AndroidManifest.xml
├── res/
│   ├── font/                  # Bundled Hanken Grotesk, Newsreader, IBM Plex Sans
│   ├── mipmap-*/              # Adaptive launcher icons
│   ├── values/                # Strings and window styles
│   └── xml/                   # FileProvider paths for export sharing
└── java/com/dnledger/dnledger/
    ├── App.kt                 # Root NavHost, tab shell, snackbar & overlay hosts
    ├── AppContainer.kt        # Manual dependency wiring
    ├── data/
    │   ├── local/             # Room DB, entities, DAOs, converters, legacy adapter
    │   ├── repository/        # Student, Transaction, Personal repositories
    │   └── service/           # PDF generators, backup, contacts, share helpers
    ├── domain/
    │   ├── model/             # Immutable models, PaiseBalance, DTOs, exceptions
    │   └── util/              # AppCurrency, AppDate, AppLogger
    └── ui/
        ├── components/        # Reusable buttons, fields, amount input, skeletons, dialogs
        ├── features/          # home, ledger, personal, settings
        ├── feedback/          # UiEffect helpers and SuccessOverlay
        ├── icons/             # Lucide-derived Compose vector icons
        ├── navigation/        # Type-safe routes and floating BottomNavBar
        ├── theme/             # Light/dark colors, typography, spacing tokens
        └── util/              # Motion & reduced-motion helpers
```

## Building from Source

### Prerequisites

- **JDK 17 or newer** (with `javac` available)
- **Android SDK** with Platform `35` and Build Tools `35.0.0`

### Steps

```bash
git clone https://github.com/leyolsy/Dnledger.git
cd Dnledger
```

Create a `local.properties` file in the project root pointing to your Android SDK (gitignored):

```properties
sdk.dir=/path/to/your/Android/Sdk
```

Build the `arm64-v8a` release APK:

```bash
./gradlew :app:assembleRelease --build-cache
```

The generated APK is written to:

```text
app/build/outputs/apk/release/app-release.apk
```

> [!NOTE]
> `buildTypes.release` currently signs locally with Android's default debug keystore so builds remain installable for personal sideloading. Configure a dedicated `signingConfigs.release` (reading credentials from environment variables or an untracked properties file) before distributing publicly or publishing to a store.

> [!TIP]
> To run a fast Kotlin compilation check without packaging the APK:
>
> ```bash
> ./gradlew :app:compileDebugKotlin --build-cache
> ```

## Privacy & Permissions

| Permission | Purpose |
|:---|:---|
| `READ_CONTACTS` | Optional. Used only when selecting a student name and phone number from the device contact picker. |
| `INTERNET` | Used only when you tap *Check for updates* in Settings to query GitHub Releases for a newer APK. |

- **No background network traffic**: No automatic polling or sync calls occur.
- **No analytics or telemetry**: No third-party tracking SDKs are included.
- **Local storage only**: Backups and PDF exports leave the device only when explicitly shared by the user via `FileProvider`.

<details>
<summary><b>Design Tokens & Build Configuration</b></summary>
<br />

| Token / Setting | Value | Notes |
|:---|:---|:---|
| **Application ID** | `com.dnledger.kotlin` | Namespace: `com.dnledger.dnledger` |
| **SDK Range** | `minSdk = 26` / `targetSdk = 35` | Android 8.0 through Android 15 |
| **Target ABI** | `arm64-v8a` | Configured via `ndk.abiFilters` |
| **JVM Target** | `17` | `sourceCompatibility` & `targetCompatibility` |
| **Primary Palette** | `#0F5132` / `#9E2A2B` | Forest green (inflow/custody) & muted terracotta (outflow) |
| **Personal Tab Surface** | `#F5F3EF` / `#FFFFFF` | Warm paper background with `#E5E3DD` hairline borders |
| **Typefaces** | `Newsreader`, `Hanken Grotesk` | Tabular numerals (`tnum`) enforced on monetary figures |

</details>
