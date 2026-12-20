# AGENT_HANDOFF_PROGRESS.md — Coding Agent Handoff & Progress Note

> **Baseline:** `main` (20 Dec 2026)
> **Scope of this handoff:** Current state of **Shared Foundation**, **Mobile Developer A (Module 1 + App Navigation Wiring)**, and **AI / Data Developer (Module 3 — Heat, Hydration & Weather Feed)**, plus exact integration hooks for remaining modules (**M2, M4, M5, and Backend**).
> **Companion Docs:** Read [`GEMINI.md`](GEMINI.md), [`ROLE_EXPLANATION.md`](ROLE_EXPLANATION.md), and [`PROJECT_CONTEXT.md`](PROJECT_CONTEXT.md).

---

## 1. Quick Build & Test Status (Verified on `main`)

- **`:core:testDebugUnitTest`**: **31 passed, 0 failed**
  - `TimetableParserTest` (9 tests)
  - `HeatCalculatorTest` (11 tests)
  - `HydrationAdvisorTest` (6 tests)
  - `OpenMeteoParserTest` (5 tests)
- **`:app:testDebugUnitTest`**: **1 passed, 0 failed**
- **`:app:assembleDebug`**: **Passing**

---

## 2. What Has Been Done

### Shared Foundation (`:core` & `:app`)
- **`core/src/main/java/com/dailyplannerum/core/SharedContracts.kt`**:
  - Canonical shared contracts: `NodeId` (`typealias String`), `ClassEntry`, `HourlyWeather`, `WeatherSnapshot`.
- **`app/src/main/java/com/dailyplannerum/ui/components/SharedComponents.kt`**:
  - Reusable Material 3 components: `RiskBadge`, `InfoCard`, `MockDataBadge`, `LastUpdatedLabel`.
- **`gradle/libs.versions.toml`**:
  - Includes version catalog entries for `firebase-bom`, `firebase-auth`, `firebase-firestore`, `androidx-navigation-compose`, and `androidx-work-runtime-ktx` (`androidx-navigation-compose` is already active in `app/build.gradle.kts`).

### Mobile Developer A (Module 1 + Navigation & Live State Wiring)
- **M1 Domain & CSV Parser (`:core`)**:
  - `core/src/main/java/com/dailyplannerum/core/TimetableModels.kt`:
    - `UserPreferences` (`WalkingTolerance`, `UsualTransport`, `HeatSensitivity` — strictly PDPA-compliant with no name, faculty, year, or health fields).
    - `TimetableValidator`: validates days (`Monday`–`Sunday`), 24h `HH:mm` times, `startTime < endTime`, required fields, and UM email domains (`@siswa.um.edu.my`, `@um.edu.my`).
    - `TimetableCsvParser`: RFC-4180 CSV parser handling UTF-8 BOM, blank lines, quoted commas, duplicate entries, and per-line errors (`TimetableParseResult`).
  - `core/src/test/java/com/dailyplannerum/core/TimetableParserTest.kt`: 9 JVM unit tests for M1-FR1 & M1-FR2.
- **M1 UI Screens & Assets (`:app`)**:
  - `app/src/main/java/com/dailyplannerum/ui/auth/AuthScreen.kt` (M1-FR1): Sign-in, Sign-up, and Reset Password modes with `AuthViewModel` and inline validation.
  - `app/src/main/java/com/dailyplannerum/ui/timetable/TimetableScreen.kt` (M1-FR2) + `app/src/main/assets/sample_timetable.csv`: Manual class entry, CSV paste/import, mock sample CSV loader, and `MockDataBadge`.
  - `app/src/main/java/com/dailyplannerum/ui/profile/PreferencesScreen.kt` (M1-FR3): 3-enum preference chips + PDPA privacy notice.
- **Root Navigation & Cross-Module State (`:app`)**:
  - `app/src/main/java/com/dailyplannerum/ui/navigation/AppNavHost.kt` & `app/src/main/java/com/dailyplannerum/MainActivity.kt`:
    - Material 3 `Scaffold` + bottom `NavigationBar` (`Account`, `Timetable`, `Heat Guide`, `Preferences`).
    - Activity/NavHost-scoped `AuthViewModel`, `TimetableViewModel`, and `PreferencesViewModel` feeding live `timetableState.entries` and `preferencesState.preferences.heatSensitivity` directly into `HeatGuideScreen`.

### AI / Data Developer (Module 3 — Heat, Hydration & Weather Feed)
- **M3 Algorithms & Parsers (`:core`)**:
  - `core/src/main/java/com/dailyplannerum/core/HeatCalculator.kt`:
    - Rothfusz heat-index formula with extreme-humidity adjustments, `0–100%` humidity clamping, `assessHourly`, and `HeatThresholds.adjustedFor(HeatSensitivity)` (`-2.0°C` shift for `HIGH`, `0.0°C` for `NORMAL`, `+2.0°C` for `LOW`).
  - `core/src/main/java/com/dailyplannerum/core/HydrationAdvisor.kt` (M3-FR2):
    - Merges overlapping/adjacent outdoor `ClassEntry` items into `ExposureWindow` blocks, computes peak `HeatRisk` & heat index, generates 15-min lead generic `HydrationReminder` items (no prescriptive `mL` volumes), matches `RefillPoint` by `NodeId`, and respects `HeatSensitivity`.
  - `core/src/main/java/com/dailyplannerum/core/OpenMeteoParser.kt` (M3-FR1):
    - Pure-Kotlin JVM-testable parser for Open-Meteo `hourly` JSON responses.
  - Unit tests: `HeatCalculatorTest.kt` (11 tests), `HydrationAdvisorTest.kt` (6 tests), `OpenMeteoParserTest.kt` (5 tests).
- **M3 Weather Client, Cache & UI (`:app`)**:
  - `app/src/main/java/com/dailyplannerum/data/OpenMeteoClient.kt`, `app/src/main/java/com/dailyplannerum/data/WeatherCache.kt`, & `app/src/main/assets/sample_weather.json`:
    - Queries UM campus coordinates (`3.1209, 101.6538`, `Asia/Kuala_Lumpur`) via `HttpURLConnection` on `Dispatchers.IO` with automatic 3-tier fallback: **`LIVE` $\rightarrow$ `CACHED` (`SharedPreferences`) $\rightarrow$ `SAMPLE` (`sample_weather.json`)**.
  - `app/src/main/java/com/dailyplannerum/ui/heat/HeatGuideScreen.kt` (M3-FR1..3):
    - Compose `Canvas` best-time bar chart, hydration reminders card, accessible hourly risk list (`RiskBadge` + shape-distinct `RiskGlyph`), `LastUpdatedLabel`, `MockDataBadge` (for sample/cached states), personalized sensitivity banner, MetMalaysia/WHO external links, and non-medical disclaimer.

---

## 3. What Is Left (Mobile Dev A & AI / Data Dev)

### A. No Blocks (Actionable Anytime)
1. **Official Heat Threshold Citation (`HeatCalculator.kt`)**:
   - Replace `source = "PLACEHOLDER thresholds"` in `HeatThresholds.DEFAULT` (`core/src/main/java/com/dailyplannerum/core/HeatCalculator.kt`) with the team's cited official guidance (e.g., NOAA/NWS Heat Index bands alongside MetMalaysia / WHO references) so code and report match.
2. **Report & Evaluation Deliverables (Non-Code)**:
   - Run ~10 controlled weather/timetable evaluation scenarios against expected heat risk bands and plan outputs; record any mismatches and mitigations for the Week 6 report.
   - Include **Open-Meteo** attribution in the report references.
   - Log real prompts, verification commands, and edits in **Appendix 2(b) AI Usage Log**.

### B. Blocked (Waiting on Other Roles / Modules)
1. **Blocked by Architect & Backend Developer**:
   - **`AuthRepository` + `app/google-services.json`**: Wire Firebase Email/Password auth into `AuthViewModel.submit` (`app/src/main/java/com/dailyplannerum/ui/auth/AuthScreen.kt`, look for `TODO`). Note: `app/google-services.json` must remain gitignored!
   - **`UserRepository` (Firestore `users/{uid}`)**: Wire timetable CRUD persistence into `TimetableViewModel` (`TimetableScreen.kt`) and preference persistence into `PreferencesViewModel` (`PreferencesScreen.kt`).
   - **`AndroidManifest.xml` Hardening**: Set `android:allowBackup="false"` (currently `true` in `app/src/main/AndroidManifest.xml`) per PDPA privacy NFR.
2. **Blocked by Mobile Developer B (Module 2 — Campus Routing)**:
   - **`CampusGraph` & Shortest-Path Distance**: Replace the temporary same-`NodeId` fallback in `HydrationAdvisor.findRefillPoint` (`HydrationAdvisor.kt`) with true walking-distance nearest-refill lookup once `CampusGraph.kt` / `RouteRecommender.kt` are added.
   - **Canonical UM `NodeId` List**: Align `sample_timetable.csv` and `DEFAULT_UM_REFILL_POINTS` (`HeatGuideScreen.kt`) with Mobile Dev B's finalized 5–8 UM landmark `NodeId`s (`FSKTM`, `UM_ARENA`, `DEWAN_TUNKU_CANSELOR`, etc.).
   - **`RouteCondition` Mapping**: Connect `HeatRisk` + `precipitationProbability` to Mobile Dev B's `RouteCondition` (`HEAT` / `RAIN` / `CLEAR`).
3. **Blocked by Tester & UI/UX Developer (Module 5 & Theme)**:
   - **`CampusDataRepository` (`campus_data_seed.json`)**: Pass live/admin-editable `RefillPoint` items from `CampusDataRepository` into `HeatGuideScreen(refillPoints = ...)` in `AppNavHost.kt`, replacing `DEFAULT_UM_REFILL_POINTS`.
   - **App Theme (`ui/theme/Theme.kt`)**: Finalize brand palette and verify `dynamicColor = false` for consistent risk-badge contrast.
4. **Blocked by PM & Lead Developer (Module 4 & Final App Integration)**:
   - **`LocalAlertScheduler` (WorkManager + `POST_NOTIFICATIONS`)**: Schedule background local Android notifications from `HydrationReminder.remindAtTime` / morning weather summaries (`androidx-work-runtime-ktx` is already in `gradle/libs.versions.toml`).
   - **`DailyPlanGenerator` & Remaining `AppNavHost` Tabs**: Plug M2 (`RouteMapScreen`), M4 (`DailyPlanScreen`, `NotificationSettingsScreen`), and M5 (`AdminScreen`) destinations into `AppDestination` / `NavHost` in `AppNavHost.kt`.

---

## 4. Quick Integration Guide for Next Coding Agents

- **Where to add new screens/tabs**: Register the route in `AppDestination` and add a `composable(...)` entry inside `DailyPlannerApp` (`app/src/main/java/com/dailyplannerum/ui/navigation/AppNavHost.kt`). Shared `timetableState` and `preferencesState` are already collected at that top level and ready to pass down.
- **Package convention**: Every file across `:app` and `:core` (including `HeatCalculator.kt`) is standardized on lowercase `com.dailyplannerum` (`:app`) and `com.dailyplannerum.core` (`:core`). Never introduce `com.DailyPlannerUM` or `com.umdailyplanner`.
- **Git & Branching**: Do not touch or delete `backup-teammate-prototype` (archived reference branch). `app/google-services.json` is in `.gitignore`—keep it out of Git (`git status` check before committing).
