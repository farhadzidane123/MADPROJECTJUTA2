# PROJECT_CONTEXT.md — UM Daily Planner with Heat and Hydration Guide

> Canonical, tool-agnostic context for every teammate and every AI coding agent (Claude Code, Cursor, Codex, Copilot, Antigravity, Gemini, etc.).
> **Last reviewed:** 20 Dec 2026 against live `main` (see [`AGENT_HANDOFF_PROGRESS.md`](AGENT_HANDOFF_PROGRESS.md) for the file-by-file M1 & M3 implementation and integration hooks).
> **Summary of changes (17–20 Dec):**
> - Package naming standardised across both modules (`com.dailyplannerum` in `:app`, `com.dailyplannerum.core` in `:core`, including `HeatCalculator.kt` & tests); prototype anomalies A1–A6, A10–A12 resolved on `main` (originals preserved on `backup-teammate-prototype`).
> - Shared contracts (`SharedContracts.kt`), reusable UI components (`SharedComponents.kt`), version catalog entries (`firebase-bom`, `navigation-compose`, `work-runtime-ktx`), and root `AppNavHost` bottom navigation are merged on `main`.
> - **Module 1 (UI, CSV parser, validation, PDPA preferences)** and **Module 3 (Heat & Hydration Guide, `HeatSensitivity` personalization, Open-Meteo client, `WeatherCache`, `sample_weather.json`, 31 `:core` unit tests)** are implemented and wired together on `main`.
> - Firebase Auth (`AuthRepository`) and Firestore (`UserRepository` under `users/{uid}`) remain to be wired by Architect & Backend Dev; `app/google-services.json` is gitignored.
> - **Cloud Functions and FCM are out of scope for the 21 Dec freeze**; M4 uses local notifications only.
> **Rule of thumb:** if this file says **[PLANNED]**, it does not exist in the repo yet. Always check [`AGENT_HANDOFF_PROGRESS.md`](AGENT_HANDOFF_PROGRESS.md) and live source files before assuming something is missing.

Status tags used below:
- **[DONE]** compiled into a module and working
- **[PARTIAL]** some real code exists but the requirement is not met
- **[PROTOTYPE-UNBUILT]** code exists in the repo but sits where Gradle does not compile it
- **[PLANNED]** nothing in the repo yet

---

## 1. Project Snapshot & Academic Context

| Item | Detail |
|---|---|
| App (working name) | UM Daily Planner with Heat and Hydration Guide (Gradle root name `DailyPlannerUM`) |
| Course | WIA2007 Mobile Application Development, Sem 1 2026/2027, Universiti Malaya |
| Weight | Group project 20% = Video 10% + Report 10% |
| SDG | **SDG 13 Climate Action** |
| Primary target | **13.1** resilience and adaptive capacity to climate-related hazards (heat, sudden heavy rain) |
| Supporting target | **13.3** climate education, awareness, institutional capacity |
| Minor link only | **13.2**, only via the stretch Commute Planner's estimated CO2 figures |
| Platform | Native Android, Kotlin, Jetpack Compose |
| Hardware | None. Phone, public data feeds, one-time campus field survey |
| Team | 6 members; each codes, owns at least one testable module, logs at least 20 hours, presents their own part in the video. No documentation-only role |

**Deadlines**
- Group registration was due 21 Oct 2026 (confirm the group is registered).
- Week 5 (14–20 Dec): alerts, notifications, AI daily plan, prototype user testing.
- **Feature freeze: start of Week 6 (21 Dec)**. Week 6: testing (functional, NFR, AI evaluation, SUS usability), bug fixes.
- **Video** (10–15 min, 10%): **12:00, Sun 3 Jan 2027**.
- **Report** (10%): **12:00, Sun 10 Jan 2027**. Max 15 pages excluding appendices, max 2,500 words, 12pt Times New Roman, double-spaced except tables.
- Late submission without prior emailed approval: 5% deducted per day; zero after 3 days.

**Marking (for prioritising work)**
- Video: System Demonstration is 30% of the video mark; Overview, Design/Usability, Technical, NFR verification, Stakeholder validation, Team contributions, Closing are 10% each.
- Report: System Implementation 20%; Functional Requirements 15%; User study, Architecture, Testing, Team roles 10% each; NFRs, Impact, References 5% each; Introduction 10%.
- Individual mark = (video + report group marks) x peer-evaluation contribution factor (0 to 1.0). Keep evidence of each person's work (Git commits, Trello).
- Extra credit: stakeholder identification, surveys/interviews, engagement with a UM unit (e.g. JPPHB, Sustainability Centre, health clinic).

## 2. Real UM Problem & Users

UM students walk long distances between faculties, colleges and bus stops in intense heat and sudden heavy rain. There is no single tool that combines a student's timetable, the weather and the campus shade/shelter layout. Consequences: heat exposure, dehydration during outdoor activities, soaked bags, late or missed classes.

**Report evidence reminder:** Keep observations, photos from the campus field survey, news reports, university data, or stakeholder quotes/screenshots for **Section 1 (Introduction and Problem Context)**.

**Users**
- Student / staff user: sets up a timetable once, gets plans and alerts, routes, heat guide, (stretch) commute planner. Includes new and international students.
- Admin (team, JPPHB, Sustainability Centre, or authorised staff): maintains campus paths, shade/shelter data, refill points, safety content.
- Other stakeholders (extra credit): student organisations, JPPHB, Sustainability Centre, health clinic, sports units, event organisers.

## 3. Scope, Modules & Functional Requirements

Modules 1–5 are the core MVP (brief requires at least 5 modules x 3 functional requirements, AI covered by at least one). Module 6 is a stretch and must be cuttable without breaking the MVP.

**Proposed FR ID scheme (not in the plan, adopt or change):** `M<module>-FR<n>`, e.g. `M3-FR1`. Use these IDs in commits, PR titles, test cases, screenshots and the report.

| ID | Requirement (from the 15 Nov plan) | Status in repo |
|---|---|---|
| **Module 1 — Account & Profile** | | |
| M1-FR1 | Register/log in with UM email, reset password | **[PARTIAL — UI & validation DONE, awaiting Firebase `AuthRepository`]**. `AuthScreen.kt` + `TimetableValidator.isValidUmEmail` compiled and wired in `AppNavHost.kt` |
| M1-FR2 | Enter/import timetable once, edit later (fallback: manual entry) | **[PARTIAL — UI & CSV parser DONE, awaiting Firestore `UserRepository`]**. `TimetableModels.kt`, `TimetableParserTest.kt` (9 tests), `TimetableScreen.kt`, and `assets/sample_timetable.csv` working in `:core` & `:app` |
| M1-FR3 | Preferences: walking tolerance, usual transport, simple heat sensitivity. **No health details** | **[PARTIAL — UI & live M3 personalization DONE, awaiting Firestore `UserRepository`]**. `PreferencesScreen.kt` (3 enums + PDPA notice) wired live to `HeatGuideScreen` |
| **Module 2 — Weather-Smart Campus Routing** | | |
| M2-FR1 | Campus path map showing covered/shaded sections | [PLANNED]. No map library, no path data |
| M2-FR2 | Route recommendation weighted by weather and preferences (graph shortest-path) | [PLANNED] |
| M2-FR3 | Plain-English reason per route suggestion | [PLANNED] |
| **Module 3 — Heat & Hydration Guide** | | |
| M3-FR1 | Hourly heat risk (low to very high) from temperature and humidity, thresholds from official guidance with citation | **[DONE — threshold citation string pending]**. `HeatCalculator` (`assessHourly`, RH clamping, `HeatSensitivity` shift), `OpenMeteoParser`, `OpenMeteoClient` (`LIVE` -> `WeatherCache` -> `sample_weather.json`), and 16 unit tests passing. Replace `PLACEHOLDER thresholds` citation before report |
| M3-FR2 | Outdoor-exposed periods from timetable, hydration reminders, nearest refill point | **[DONE — using fallback UM refill list until M2 `CampusGraph` lands]**. `HydrationAdvisor` + 6 unit tests + live timetable/sensitivity wiring in `AppNavHost.kt` |
| M3-FR3 | Best-time-of-day chart, safety info with official links, **non-medical-advice disclaimer** | **[DONE]**. `HeatGuideScreen.kt` with Canvas best-time chart, accessible `RiskBadge` + `RiskGlyph`, MetMalaysia/WHO links, `LastUpdatedLabel`, `MockDataBadge`, and disclaimer |
| **Module 4 — Alerts & AI Daily Plan (AI module)** | | |
| M4-FR1 | Morning summary, rain-leave alerts, heat-window alerts | [PLANNED]. Local WorkManager notifications planned |
| M4-FR2 | LLM plain-English daily plan from timetable, weather, heat risk | [PLANNED] |
| M4-FR3 | User can adjust, schedule or mute each notification type | [PLANNED] |
| **Module 5 — Campus Data Administration** | | |
| M5-FR1 | Admin CRUD for paths (distance, covered share, shade level) | [PLANNED] |
| M5-FR2 | Admin manages refill points and safety content | [PLANNED] |
| M5-FR3 | Admin view of usage and feedback summary | [PLANNED] |
| **Module 6 — Commute Planner (STRETCH)** | | |
| M6-FR1 | Compare bus/rail/walk/ride by time, cost, estimated CO2 | [PLANNED] |
| M6-FR2 | Save frequent trips | [PLANNED] |
| M6-FR3 | Weekly estimated money/CO2 saved, **labelled as estimates** | [PLANNED] |

**Decisions after review (17–19 Dec 2026, team-reported; baseline `5ee1deef`)**
- **Auth scope: Option B, minimum viable Firebase Auth.** Keep Email/Password sign-in so Module 1 meets the brief's 5 modules x 3 requirements. Only three flows: `createUserWithEmailAndPassword`, `signInWithEmailAndPassword`, `sendPasswordResetEmail`. Owner: Member #2. A temporary dev bypass or test account lets teammates working on M2–M5 avoid login. The dev bypass must be removed or disabled right after M2–M5 integration and before the demo video is recorded, and must never ship with real credentials.
- **Firebase setup:** register the Android app with package `com.dailyplannerum`, enable Email/Password, add `google-services.json` to `app/`.
- **`google-services.json`:** do **not** commit. `app/google-services.json` is in `.gitignore`; share the file privately in the team chat.
- **Where user data lives:** **Cloud Firestore**, under `users/{uid}`, so timetable and preferences persist across devices and sessions. Owner-only Firestore security rules are in place (reported tested), which supports the Privacy NFR.
- **Package name:** `:app` standardised to lowercase `com.dailyplannerum` (`namespace`, `applicationId`, folders in `main`/`test`/`androidTest`, package declarations, imports, and the instrumented test's package assertion). `:core` namespace is `com.dailyplannerum.core`.
- **Cleanup:** `main` reverted to `5ee1deef`. The teammate's previous commit is saved on branch `backup-teammate-prototype`. Next step is to pull only what is needed (e.g. `TimetableScreen.kt`, `sample_timetable.csv`) into `:app` cleanly. `.idea/gradle.xml` and `.idea/misc.xml` stay untracked.
- **Weather source for the freeze:** Open-Meteo (free non-commercial tier, no key; cite in the final report) for live Kuala Lumpur/UM forecasts, plus a local sample JSON fallback so the app does not crash offline. Fallback data must be labelled as sample data and the "last updated" time shown.
- **Mock data in M2:** accepted. A hard-coded graph of 5–8 real UM landmarks with clearly labelled mock/sample weights is fine if the routing logic runs end to end. Say this in the video and report.
- **A4 (`:core` package):** reported fixed. `HeatCalculator.kt` and its unit test are aligned with `com.dailyplannerum.core`.
- **A7 (build):** reported done. Gradle works on the cleaned baseline. The exact JDK version is still to be written into Section 8.
- **M4 scope:** local notifications only. **Cloud Functions and FCM are deferred, out of scope for the freeze.**

**M1–M5 targets for the 21 Dec freeze**

| Module | Freeze target | Scope |
|---|---|---|
| M1 Account & Profile | Working (MVP) | Firebase Email/Password auth + timetable screen in `:app` + preferences (heat sensitivity, walking tolerance) synced to Firestore |
| M2 Routing | Simplified / mocked | Small hard-coded UM campus graph (5–8 landmarks) with shade/cover/distance weights and plain-English reasons. **Label as mock data** |
| M3 Heat & Hydration | Working (full logic) | Wire `HeatCalculator` from `:core` into `:app` using Open-Meteo plus fallback sample JSON (label sample data) |
| M4 Alerts & AI plan | Working (lite) | Daily plan from timetable + `HeatCalculator` (LLM API or deterministic template fallback) + local notifications |
| M5 Admin | Minimal / mocked | In-app admin screen to add/edit/delete paths or refill points in local memory/JSON; feedback counts |

Privacy consequence: Firebase stores the user's email address, timetable and preferences solely for app functionality and authentication. See the updated Privacy NFR in Section 4; the in-app privacy text must say the same.

**Earlier team decisions (before the 17 Dec review; superseded where noted above)**
- Weather sourcing: Open-Meteo as the primary hourly source; data.gov.my as a supplement (official warnings, daily forecasts); MetMalaysia Open API token was pending. No paid MetMalaysia historical datasets.
- Heat thresholds: MetMalaysia's heat-wave alert table (daily max temperature, three consecutive days: level 1 at 35–37°C, level 2 above 37°C, level 3 above 40°C) is to be kept separate from the app's own hourly heat advisory.
- Rain alerts: use probability plus expected rainfall.

## 4. Non-Functional Requirements (max 2 in the report)

1. **Reliability.** If an external feed fails, show last-known cached data with a clear "last updated" timestamp; core screens must still load.
   - Test: simulate feed failure (airplane mode / mocked failing client), record screen and result.
2. **Privacy (PDPA-aligned).** Firebase stores only the user's email address, timetable and preferences, solely for app functionality and authentication. No continuous location trails, no health data, no other sensitive personal data. Each user's Firestore data is readable only by that user (owner-only security rules, configured and tested). Tell users what is stored. Request the minimum Android permissions.
   - Test: review Firestore contents, security rules (try reading another user's `users/{uid}`) and manifest permissions against this requirement; keep a checklist and screenshots.
   - If the lecturer prefers a performance NFR instead: daily plan loads within 3 s with 50 concurrent users (alternative in the plan; unconfirmed).

## 5. AI Features, Guardrails & Evaluation Rules

| Feature | Rule | Evaluation |
|---|---|---|
| Short-term rain/heat prediction | Start from a public forecast feed. Only add a custom model if it demonstrably beats the feed | Compare predictions with observed weather over several weeks, or controlled scenarios |
| Route and trip ranking | Graph edge weights adjusted by weather and user tolerance. Record the reasons deterministically so the app can explain each suggestion | Spot-check against real walks; user usefulness ratings |
| Daily plan (LLM) | **The LLM only summarises/explains structured data it is given. It must never invent weather values, routes or times.** Always show the underlying numbers next to the AI text | Check output against source data; log every incorrect output and how it was handled |

Guardrails for any AI/LLM code:
- Build the prompt only from computed values (heat risk, rain probability, timetable slots). Instruct the model to use nothing else.
- Validate or post-check that numbers and times in the output match the input; fall back to a template summary if they do not.
- No API keys in source (see Section 9). Call the LLM from a backend function, not with a key embedded in the APK.
- Do not send names, emails or student IDs to the LLM.
- Label heat/hydration advice as general information, not medical advice.

## 6. Architecture & Tech Stack

### 6.1 Verified Repo Stack (17 Dec snapshot — re-verify against current `main`)

| Item | Value | Source |
|---|---|---|
| Gradle modules | `:app` (application), `:core` (Android library). Root project name `DailyPlannerUM` | `settings.gradle.kts` |
| Android Gradle Plugin | **9.5.1** | `gradle/libs.versions.toml` |
| Kotlin | **2.2.10** (Compose compiler plugin `org.jetbrains.kotlin.plugin.compose` 2.2.10). The `:app` and `:core` build files apply no separate Kotlin Android plugin | `libs.versions.toml`, module `build.gradle.kts` |
| Compose BOM | **2026.02.01**, Material 3, activity-compose 1.13.0 | `libs.versions.toml` |
| compileSdk / targetSdk / minSdk | **37 / 37 (app only) / 24** in both modules | `app/build.gradle.kts`, `core/build.gradle.kts` |
| Java | source/target compatibility 11. Daemon JVM toolchain file requests JDK **25** | `gradle/gradle-daemon-jvm.properties` |
| Gradle wrapper | **8.9** (`gradle-8.9-bin.zip`) | `gradle/wrapper/gradle-wrapper.properties` |
| Gradle settings | configuration cache ON, JVM args `-Xmx2048m`, `FAIL_ON_PROJECT_REPOS` with `google()` + `mavenCentral()`, foojay toolchain resolver 1.0.0 | `gradle.properties`, `settings.gradle.kts` |
| `:app` dependencies | Compose (BOM, ui, graphics, tooling-preview, material3), activity-compose, navigation-compose (`2.8.9`), core-ktx, lifecycle-runtime-ktx, `project(":core")`, `kotlinx-coroutines-android:1.9.0` (hard-coded). Version catalog also declares `firebase-bom` (`33.10.0`), `firebase-auth`, `firebase-firestore`, `work-runtime-ktx` (`2.10.0`), and `google-services` plugin (`4.4.2`) ready to apply | `app/build.gradle.kts`, `libs.versions.toml` |
| `:core` dependencies | appcompat, core-ktx, material; test: junit 4.13.2, `org.json:json:20240303` (hard-coded). **No Compose, no Kotlin plugin applied explicitly** | `core/build.gradle.kts` |
| Test libs | JUnit 4.13.2; androidTest: androidx junit 1.3.0, espresso 3.7.0, compose ui-test-junit4 | `libs.versions.toml` |
| Release build | `optimization { enable = true ... }` (AGP 9 DSL) | `app/build.gradle.kts` |
| Manifest | `:app` declares `INTERNET` only. No location, notification, or other permissions. `allowBackup="true"` with the unedited template backup/data-extraction rules (A8 open). `:core` manifest is empty | manifests, `res/xml/*` |

**Not yet applied in `app/build.gradle.kts` (20 Dec `main`):** `google-services` plugin + Firebase libraries (declared in `libs.versions.toml`, awaiting Backend PR), `work-runtime-ktx` (declared in `libs.versions.toml`, awaiting M4 PR), maps SDK (not needed—M2 uses Compose Canvas), LLM SDK.

**Actual app code in `:app` (20 Dec `main`) [M1 + M3 DONE, M2/M4/M5 PLANNED]:** `MainActivity` hosts `DailyPlannerApp` (`ui/navigation/AppNavHost.kt`) with a Material 3 bottom `NavigationBar` connecting `AuthScreen`, `TimetableScreen`, `HeatGuideScreen`, and `PreferencesScreen` via shared ViewModels. `data/OpenMeteoClient.kt` + `data/WeatherCache.kt` + `assets/sample_weather.json` implement the `LIVE -> CACHED -> SAMPLE` weather pipeline. `ui/components/SharedComponents.kt` provides `RiskBadge`, `InfoCard`, `MockDataBadge`, and `LastUpdatedLabel`. `ui/theme/` still uses the template palette (`dynamicColor = false` already set).

**Actual logic in `:core` (20 Dec `main`) [M1 + M3 DONE, M2/M4 PLANNED]:**
- `SharedContracts.kt` (`NodeId`, `ClassEntry`, `HourlyWeather`, `WeatherSnapshot`)
- `TimetableModels.kt` (`UserPreferences`, `WalkingTolerance`, `UsualTransport`, `HeatSensitivity`, `TimetableValidator`, `TimetableCsvParser`)
- `HeatCalculator.kt` (Rothfusz heat index, `0–100%` RH clamping, `assessHourly`, `HeatThresholds.adjustedFor(HeatSensitivity)`)
- `HydrationAdvisor.kt` (outdoor exposure window merging, 15-min lead generic reminders, `RefillPoint` matching, `HeatSensitivity` support)
- `OpenMeteoParser.kt` (JVM-testable Open-Meteo hourly JSON parser)

**Tests (20 Dec `main`):** 31 passing JVM unit tests in `:core` (`TimetableParserTest` = 9, `HeatCalculatorTest` = 11, `HydrationAdvisorTest` = 6, `OpenMeteoParserTest` = 5) and 1 passing unit test in `:app` (`ExampleUnitTest`).

### 6.2 Target Architecture & Data Model

**For the 21 Dec freeze (in scope):**
- **Client:** Android, Kotlin, Jetpack Compose (`:app` UI, `:core` pure logic).
- **Auth & user data:** Firebase Authentication (Email/Password only) and Cloud Firestore under `users/{uid}` (timetable and preferences) with owner-only security rules.
- **Weather data (M3):** Open-Meteo hourly forecast API with a local sample JSON fallback (labelled as sample data with a "last updated" timestamp for the Reliability NFR).
- **Alerts & AI daily plan (M4):** Local notifications only; deterministic template fallback for the daily plan unless a safe backend proxy is added. **No LLM API keys in the APK.**
- **Campus data & routing (M2, M5):** Small hard-coded UM campus graph (5–8 landmarks) with clearly labelled mock/sample shade, cover, and distance weights; M5 admin CRUD operates in local memory/JSON for the freeze.

**Post-freeze target [PLANNED]:**
- **Backend & automation:** Scheduled Cloud Functions to fetch weather, compute heat risk/rain probability, build daily plans, and trigger Firebase Cloud Messaging (FCM) notifications.
- **Firestore collections:** `users`, `timetable_slots`, `locations` and `paths`, `refill_points`, `weather_snapshots`, `daily_plans`, `trips` (stretch).
- **External data (verify terms, rate limits, and update frequency before citing):** Open-Meteo, data.gov.my, MetMalaysia Open API, official heat guidance (MetMalaysia/WHO), Malaysia open data portal (stretch), and the 6-zone campus field survey (obtain JPPHB permission before publishing the map). Any mock or simulated data must be labelled in the UI, tests, video, and report.

## 7. Repository Map & Anomaly Tracking

### 7.1 Map (17 Dec snapshot, before A1–A3/A5 cleanup)

```
MADPROJECTJUTA2-main/
├── settings.gradle.kts            includes :app, :core
├── build.gradle.kts               plugins applied "apply false" (android app, kotlin compose, android library)
├── gradle.properties
├── gradlew, gradlew.bat
├── .gitignore                     root ignore (see issue A10)
├── gradle/
│   ├── libs.versions.toml         the real version catalog
│   ├── gradle-daemon-jvm.properties
│   ├── wrapper/gradle-wrapper.properties
│   ├── build.gradle.kts           !! stray (A5 — reported removed)
│   ├── settings.gradle.kts        !! stray (A5 — reported removed)
│   ├── gradle.properties          !! stray (A5 — reported removed)
│   └── sample_timetable.csv       misplaced test data (A6)
├── app/                           :app (template + theme only in 17 Dec snapshot)
│   ├── .gitignore
│   └── src/{main,test,androidTest}/...  package com.dailyplannerum (renamed from com.DailyPlannerUM)
└── core/                          :core (heat logic only)
    ├── .gitignore                 (A9)
    ├── consumer-rules.keep        empty
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          empty <manifest/>
        │   ├── keepRules/rules.keep         template
        │   ├── java/com/dailyplannerum/core/HeatCalculator.kt   (aligned — A4)
        │   ├── MainActivity.kt              !! A1 (reported removed)
        │   ├── mainactivity.kt              !! A1 (reported removed)
        │   └── TimetableScreen.kt           !! A2 (reported removed)
        ├── test/java/com/dailyplannerum/core/HeatCalculatorTest.kt
        └── src aiman                        !! A3 (reported removed)
```

### 7.2 Anomaly Tracking (from 17 Dec snapshot) & Current Status

Items A1–A5 and A7 were resolved on `main` (team-reported, 17–19 Dec) by reverting to `5ee1deef`; the original prototype files remain archived on branch `backup-teammate-prototype` for reference only. Do **not** build new features on archived prototype code.

| # | Area | Summary | Current status (19 Dec, team-reported) |
|---|---|---|---|
| **A1** | `core/src/main/MainActivity.kt` & `mainactivity.kt` | Case-colliding duplicates from `com.example.umsmartday` prototype | **Resolved.** Removed from `main` (on `backup-teammate-prototype`) |
| **A2** | `core/src/main/TimetableScreen.kt` | Uncompiled Compose UI inside `:core` | **Resolved.** Removed from `main`; rebuild cleanly inside `:app` |
| **A3** | `core/src/src aiman` | Extensionless concatenated dump of older prototype files | **Resolved.** Removed from `main` |
| **A4** | `core/.../HeatCalculator.kt` & test | Declared `com.umdailyplanner.core` instead of `com.dailyplannerum.core` | **Resolved.** Aligned to `com.dailyplannerum.core` |
| **A5** | `gradle/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` | Stray nested Gradle files from older AGP 8.7.3 prototype | **Resolved.** Removed from `main` |
| **A6** | `gradle/sample_timetable.csv` | 2-row sample CSV misplaced in `gradle/` | **Resolved.** Removed from `gradle/` and placed at `app/src/main/assets/sample_timetable.csv` (labelled mock in UI) |
| **A7** | Wrapper / AGP / JDK | Gradle 8.9 vs AGP 9.5.1 / JDK 25 concern | **Resolved.** Clean baseline building and passing all 32 unit tests + `:app:assembleDebug` |
| **A8** | `app/src/main/AndroidManifest.xml` | `allowBackup="true"` with default backup rules | **Open.** Disable (`allowBackup="false"`) in Backend/Manifest PR to align with the Privacy NFR |
| **A9** | `core/.gitignore` | Ignores `.env`/keystores only inside `core/` | **Open (partial).** Mirror secret patterns in root `.gitignore` if needed |
| **A10** | Root `.gitignore` | Missing Firebase config entry | **Resolved.** `app/google-services.json` and `google-services.json` are in root `.gitignore` |
| **A11** | Prototype data collection | Stored name, faculty, and year in SharedPreferences | **Resolved.** Rebuilt `PreferencesScreen.kt` & `UserPreferences` store only 3 allowed enums + PDPA notice (zero personal/health fields) |
| **A12** | Naming mismatch | Mixed `com.DailyPlannerUM`, `com.umdailyplanner`, `com.example.umsmartday` | **Resolved.** Standardised across all `.kt` files in `:app` (`com.dailyplannerum`) and `:core` (`com.dailyplannerum.core`) |

Teammates with local clones predating the revert must reset or re-clone from `main`.

## 8. Build, Test & Run Commands

Standard Gradle/AGP task names for this module layout. Use `gradlew.bat` on Windows.

```bash
./gradlew :core:testDebugUnitTest          # HeatCalculatorTest (JVM unit tests)
./gradlew :app:testDebugUnitTest           # app unit tests
./gradlew test                             # all unit tests
./gradlew :app:assembleDebug               # build debug APK
./gradlew :app:connectedDebugAndroidTest   # instrumented tests (needs emulator/device)
```

Environment: Android Studio with an SDK that includes API 37; JDK per `gradle/gradle-daemon-jvm.properties` (25) or whatever Android Studio's Gradle JDK setting resolves (**exact working JDK version still to be recorded here**). Package under test for instrumentation: `com.dailyplannerum`.

## 9. Coding, Architecture & Accessibility Conventions

**Package naming (decided 17 Dec, team-reported):** all code uses lowercase `com.dailyplannerum...` (`:app` = `com.dailyplannerum`, `:core` = `com.dailyplannerum.core`). Do not introduce `com.DailyPlannerUM`, `com.umdailyplanner` or `com.example.umsmartday`. If a file still declares an old package, flag it to the team before changing it.

**Code style**
- `kotlin.code.style=official`. Format normally: one statement per line. The prototype's dense one-line style is hard for teammates to explain and review. Do not copy it.
- Put pure logic (heat, routing weights, exposure windows, plan facts) in `:core` with JVM unit tests. Put UI, navigation and Android APIs in `:app`.
- Add new dependencies through `gradle/libs.versions.toml`, not hard-coded strings (the two existing hard-coded ones are tech debt).
- Small functions with short comments explaining *why*. Every member must be able to explain every line they commit.
- Keep thresholds, band names and sources as data, as `HeatThresholds` does.

**Safety, honesty and privacy rules (hard constraints)**
- Heat/hydration content is **general information, not medical advice**. Show a clear disclaimer and link to official sources. Do not ask for or store health conditions.
- **No health data. No location trails.** No background location collection. Request only permissions a feature needs (notifications when alerts are built; location only if a feature truly requires one-off location, and then not stored).
- Tell users what is stored (PDPA-aligned privacy text in-app).
- **No hard-coded API keys, tokens or secrets.** Use `local.properties` / environment / backend secrets. Do not log them.
- **Never invent weather, route, campus, shade or transport data.** Anything mock or simulated must be labelled in code (`// MOCK DATA`), UI, tests, video and report.
- Estimates (CO2, money saved) must be visibly labelled as estimates with assumptions.
- Show a "last updated" time wherever cached data is shown (Reliability NFR).
- Heat thresholds must cite a source before the report. Replace the `PLACEHOLDER thresholds` string only with a real citation.

**Accessibility (diverse local and international UM users)**
- Minimum 48dp touch targets; dynamic text sizes; contrast-checked colours; do not rely on colour alone for risk levels (add icon + text label).
- `contentDescription` / semantics on switches and icons; plain, short English; avoid slang; consider Malay labels later.
- Test light and dark themes.

## 10. Team Roles, Git Workflow & Definition of Done

**Roles (from the plan; adjust to real strengths).** Names are not recorded in this file; add them in the report's Team Roles section.

| # | Role | Owns |
|---|---|---|
| 1 | Project manager and lead developer (group leader) | Module 4 alerts/notifications; Trello, code reviews and merges, integration, submissions |
| 2 | Software architect and backend developer | Firebase/backend, database design, weather-fetching functions, Reliability NFR |
| 3 | Mobile developer A | Module 1 account/profile/timetable; settings and notification screens; accessibility checks |
| 4 | Mobile developer B | Module 2 routing and map; coordinating the campus field survey |
| 5 | AI and data developer | Module 3 heat/hydration guide; forecast logic; LLM daily summary; AI evaluation and AI usage log |
| 6 | Tester and UI/UX developer | Module 5 admin screens; Module 6 (stretch); shared UI components/theme; test plan; SUS usability testing |

**Workflow (plan).** Agile, one-week sprints with a demo and Trello review; GitHub feature branches, pull requests and review before merging to `main`; Trello cards with estimated and actual hours (at least 20 hours per member). Branch naming and commit message format were to be agreed in week 1; **not recorded here, confirm** (Section 12).

**Definition of Done for a feature**
1. Code merged to `main` via reviewed PR.
2. Tested (unit test and/or manual test case mapped to its FR ID, pass/fail recorded).
3. Matches the FR ID in Section 3 (reference it in the PR).
4. Screenshot or recording saved as evidence for the report/video.
5. Entry added to the AI Usage Log if AI was used.

## 11. Academic Integrity & Mandatory AI Usage Log

UM **Level 2 (limited usage)** policy applies. Generative AI is allowed for brainstorming, structuring, refining tone, refining/debugging code, and summarising jargon. The core design, logic, testing and debugging must be the team's own explainable work. Predominantly AI-generated, unexplained or unlogged work can mean lost marks, a lowered course grade, or disciplinary action.

- **Inline AI Usage Statement (Report Section 4(c)):** Briefly state which AI tools were used during development, for what purposes, and what the team did to verify, test, and understand the output.
- **Mandatory AI Usage Log (Appendix 2(b)):** Each member keeps their own log and attaches it as a report appendix or in the repo README. Start entries now if not started.

```
| Date | Member | AI tool | Prompt / query (summary + key wording) | What the AI produced | How it was tested | What I changed / why | Files / FR ID |
|------|--------|---------|-----------------------------------------|----------------------|-------------------|----------------------|---------------|
```

Rules: record the real prompts, not tidy-ups; record what you changed or rejected; be able to explain the final code without the AI.

## 12. Open Questions / Items for the Team to Confirm

**Decided and done (team-reported, 17–19 Dec):** clean-clone build and JDK/Gradle check (A7), cleanup of A1–A3 and A5, single package `com.dailyplannerum` including `:core` (A4), Firebase Auth Option B, Firestore `users/{uid}` with owner-only rules, `google-services.json` ignored, Open-Meteo plus sample JSON fallback, mock M2 graph accepted, Cloud Functions and FCM out of scope for the freeze, Member #2 removes the dev bypass before the video.

**Still open (20 Dec `main`)**
1. **Pin the JDK version** in Section 8 if needed for teammate onboarding (daemon JVM toolchain uses JDK 25).
2. **Backend Firebase PR (Member #2):** Add `AuthRepository` (with removable dev bypass marked `// TODO: REMOVE BEFORE DEMO`) and `UserRepository` (`users/{uid}`) and wire into `AuthScreen`, `TimetableScreen`, and `PreferencesScreen`.
3. **`allowBackup="false"` (A8):** Set in `app/src/main/AndroidManifest.xml` (in-app PDPA privacy notice is already live in `PreferencesScreen.kt`).
4. **Heat thresholds:** `HeatCalculator` defaults are marked `PLACEHOLDER`. Which source drives the hourly low-to-very-high levels (the reported basis is the MetMalaysia heat-wave table, which is daily maximum temperature), and what is cited in the report?
5. **LLM for M4 without Cloud Functions:** a key inside the APK breaks the no-hard-coded-keys rule. Use the deterministic template for the freeze, or decide a safe proxy. Choose the provider and where the key lives.
6. **Timetable import:** CSV is the working fallback. Can UM's official timetable be imported at all?
7. Open-Meteo, data.gov.my and MetMalaysia: terms, token status, rate limits. Cite Open-Meteo in the report.
8. Lecturer confirmation of SDG 13 with targets 13.1/13.3, phone-only app, group registration and group name.
9. Who contacts JPPHB or the Sustainability Centre, and progress of the 6-zone field survey. Mock M2 data is accepted for the demo; real data is a post-freeze improvement.
10. Git conventions: branch names, commit format, required reviewers, and who owns each Trello card.
11. Has every teammate reset or re-cloned after the revert of `main`?
12. Flag the M1 dev bypass clearly in code so it can be found and removed.

**Schedule reality check (19 Dec 2026):** the feature freeze is 21 Dec. The team's triage (Section 3) is the plan; do not start M6 until M1–M5 meet it.