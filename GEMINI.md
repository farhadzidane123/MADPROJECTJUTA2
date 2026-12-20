# GEMINI.md — UM Daily Planner (WIA2007 Group Project)

> **Context & Truth Sources:** Always read [`AGENT_HANDOFF_PROGRESS.md`](AGENT_HANDOFF_PROGRESS.md) (live verified progress & integration hooks), [`PROJECT_CONTEXT.md`](PROJECT_CONTEXT.md) (canonical project state, FR IDs, verified stack, conventions), and [`ROLE_EXPLANATION.md`](ROLE_EXPLANATION.md) (file ownership & shared contracts) before planning or editing.

## 1. Agent Behavior & Verification Workflow (Antigravity)
- **Inspect before assuming:** Always read target files and Gradle configs (`gradle/libs.versions.toml`, `app/build.gradle.kts`, `core/build.gradle.kts`) before proposing or executing changes.
- **Planned vs. Implemented:** Never assume a `[PLANNED]` feature in `PROJECT_CONTEXT.md` exists (Firebase, maps, LLM, notifications). If code and docs disagree, **trust the code**, flag the discrepancy, and suggest a doc update—do not silently alter either side.
- **Role & Scope Awareness:** Before making multi-file edits, check `ROLE_EXPLANATION.md` to ensure changes stay scoped to the requested module (`M<module>-FR<n>`) and teammate's owned files. Do not edit `gradle/libs.versions.toml` or `AndroidManifest.xml` concurrently across modules without coordinating with the Architect/Backend Dev.
- **Verify after edits:** Use the integrated terminal to run the narrowest relevant Gradle check and report the exact output (`gradlew.bat` on Windows):
  - `:core` changes: `./gradlew :core:testDebugUnitTest`
  - `:app` changes: `./gradlew :app:testDebugUnitTest && ./gradlew :app:assembleDebug`
  - Never claim a build or test passed unless you executed it and saw it succeed. If skipped or blocked, state why.

## 2. Testing & Quality Assurance
When writing, updating, or reviewing code, apply the matching test layer and map tests to FR IDs (`M<module>-FR<n>`):
- **JVM Unit Tests (`:core/src/test/java/com/dailyplannerum/core/`):** Required for all pure logic (JUnit 4). Keep tests fast, deterministic, and independent of Android APIs:
  - `TimetableParserTest.kt` (M1-FR2): valid CSV, bad header, wrong column count, quoted commas, end-before-start, duplicates.
  - `RouteRecommenderTest.kt` (M2-FR2/3): heat picks shaded, rain picks covered, clear picks shortest, same start/end, no path, walking tolerance shift.
  - `HeatCalculatorTest.kt` (M3-FR1): cool day, hot/humid day, humidity monotonicity, boundary values, humidity clamping (0–100).
  - `HydrationAdvisorTest.kt` (M3-FR2): no outdoor classes, overlapping windows, high-risk hour at class start, no refill points, class outside forecast hours.
  - `DailyPlanGeneratorTest.kt` (M4-FR2): hot day, rainy day, no outdoor classes, empty timetable, and a fact-verification check ensuring no invented numbers/times appear in output.
- **Instrumented / UI Tests (`:app/src/androidTest/java/com/dailyplannerum/`):** Run with `./gradlew :app:connectedDebugAndroidTest` when an emulator/device is available. Keep package assertions on `com.dailyplannerum`.
- **NFR Verification (Evidence for Report & Video):**
  - **Reliability:** Simulate feed failure (airplane mode or mocked failing client) and verify cached/sample fallback displays with a "last updated" timestamp and sample-data badge.
  - **Privacy (PDPA):** Verify Firestore security rules deny cross-user reads on `users/{uid}/{document=**}`, `allowBackup="false"` is set, and manifest permissions are minimal (`INTERNET`, plus `POST_NOTIFICATIONS` only when alerts are enabled).
- **Functional & Usability Testing (Week 6):**
  - Maintain a test table mapping all 15 FRs (M1–M5) with columns: `FR ID | Steps | Expected | Actual | Pass/Fail | Screenshot`.
  - **AI Evaluation:** Test ~10 controlled weather/timetable scenarios against expected heat bands and plan text; log every incorrect output and how it was handled.
  - **SUS Usability:** Standard 10-question anonymous survey; calculate score as `(sum of odd items - 1 + 5 - sum of even items) * 2.5`.
- **Mock/Test Data Hygiene:** Label any simulated/test weather, route, or timetable fixtures clearly (`// MOCK DATA` or `sample_*.csv`/`.json`).

## 3. Repo Hygiene (Ask User First)
Do **not** move, rename, delete, or clean up any of the following without explicit user approval:
- Any unexpected files reappearing in `core/src/main/` outside `java/` or `kotlin/`, case-colliding filenames, or extensionless files (older prototype artifacts are archived on branch `backup-teammate-prototype`—read for reference only, never cherry-pick wholesale).
- Nested Gradle files inside `gradle/` other than `libs.versions.toml`, `wrapper/`, and `gradle-daemon-jvm.properties`.
- Package names (`com.dailyplannerum` / `com.dailyplannerum.core`), `applicationId`, Gradle wrapper version, `.gitignore`, or `libs.versions.toml`.

## 4. Architecture & Coding Rules
- **Package Naming:** Strict lowercase `com.dailyplannerum` (`:app`) and `com.dailyplannerum.core` (`:core`). Never introduce `com.DailyPlannerUM`, `com.umdailyplanner`, or `com.example.umsmartday`.
- **Module Separation:** Pure logic (heat index, routing weights, CSV parsing, daily plan generation, Open-Meteo JSON parsing) belongs in `:core` with JVM unit tests. UI, Compose, navigation, and Android APIs belong in `:app`.
- **Code Style:** Standard official Kotlin formatting (one statement per line). Write small, readable, well-commented functions so every teammate can explain every line during grading/video.
- **Dependencies:** Add all new dependencies through `gradle/libs.versions.toml` (avoid hard-coded strings).
- **21 Dec Freeze Targets:**
  - **M1 (Account/Profile/Timetable):** Firebase Email/Password only (sign up, sign in, reset password); `users/{uid}` in Firestore with owner-only rules; `app/google-services.json` stays gitignored. Clearly mark any dev bypass with `// TODO: REMOVE BEFORE DEMO`.
  - **M2 (Routing):** Hard-coded 5–8 landmark UM campus graph (`nodeId`-based, no user GPS coordinates) with `// MOCK DATA` labels.
  - **M3 (Heat & Hydration):** Open-Meteo hourly forecast via `HttpURLConnection` on `Dispatchers.IO` with local cached JSON and `sample_weather.json` fallback. Show "last updated" timestamp and sample-data badge.
  - **M4 (Alerts & AI Plan):** Local notifications only via WorkManager (Cloud Functions and FCM are **out of scope** for the freeze). Use deterministic template fallback with fact-verification check; **no LLM API keys in the APK**.
  - **M5 (Admin):** In-memory `CampusDataRepository` (`StateFlow`) seeded from `campus_data_seed.json`.
  - **M6 (Commute Planner):** Do **not** start before the 21 Dec freeze.

## 5. Hard Safety, Honesty & Privacy Constraints
- **No health data or location trails.** Do not store name, faculty, year, or health conditions. Request minimal Android permissions (`INTERNET`, plus `POST_NOTIFICATIONS` only when alerts are enabled).
- **No secrets in source:** Never hard-code API keys, tokens, or credentials in code, logs, tests, or docs.
- **Never invent data:** Label all mock/simulated weather, campus, shade, refill-point, or feedback data explicitly in code (`// MOCK DATA`), UI, tests, and docs.
- **Non-medical disclaimer:** Heat and hydration guidance is general information, **not medical advice** (no prescriptive mL amounts). Do not replace `PLACEHOLDER thresholds` in `HeatCalculator` without an official citation (MetMalaysia/WHO).
- **LLM Guardrails:** Only explain structured data passed to the model; show underlying numbers beside the text; never send personal identifiers (name, email, student ID).
- **Estimates:** Label CO2 and money figures clearly as estimates.

## 6. Academic Integrity — UM Level 2 AI Usage Log
At the end of any substantial coding, refactoring, or debugging task, remind the developer to add a real entry to their **Appendix 2(b) AI Usage Log** (tool used, summary of actual prompt, what was tested, and what they changed/rejected). Do not fabricate log entries on their behalf.