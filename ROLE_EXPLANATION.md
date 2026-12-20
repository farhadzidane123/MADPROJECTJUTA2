# Role Explanation & File Ownership — UM Daily Planner (WIA2007)

Detailed breakdown of what each of the six team members owns, builds, and touches before the **21 Dec feature freeze**. All paths follow the standardised lowercase package naming: `com.dailyplannerum` (`:app`) and `com.dailyplannerum.core` (`:core`).

Assuming the package fix and prototype cleanup are done, anything marked *suggested* is a design proposal rather than something already in the project docs.

---

## Proposed File Structure (Reference)

```text
DailyPlannerUM/
├── gradle/
│   └── libs.versions.toml                     # Catalog: Firebase, nav-compose, WorkManager [DONE]
├── core/
│   └── src/
│       ├── main/java/com/dailyplannerum/core/
│       │   ├── SharedContracts.kt             # Shared: ClassEntry, HourlyWeather, WeatherSnapshot, NodeId [DONE]
│       │   ├── DailyPlanGenerator.kt          # PM & Lead Dev (M4-FR2) [PLANNED]
│       │   ├── TimetableModels.kt             # Mobile Dev A (M1-FR2/3: UserPreferences, validate, parseCsv) [DONE]
│       │   ├── CampusGraph.kt                 # Mobile Dev B (M2-FR1: // MOCK DATA) [PLANNED]
│       │   ├── RouteRecommender.kt            # Mobile Dev B (M2-FR2, M2-FR3: Dijkstra + reason) [PLANNED]
│       │   ├── HeatCalculator.kt              # AI & Data Dev (M3-FR1: assessHourly + HeatSensitivity) [DONE]
│       │   ├── HydrationAdvisor.kt            # AI & Data Dev (M3-FR2: exposure windows + refill lookup) [DONE]
│       │   └── OpenMeteoParser.kt             # AI & Data Dev (M3-FR1: JVM-testable JSON parser) [DONE]
│       └── test/java/com/dailyplannerum/core/
│           ├── DailyPlanGeneratorTest.kt      # PM & Lead Dev [PLANNED]
│           ├── TimetableParserTest.kt         # Mobile Dev A [DONE]
│           ├── RouteRecommenderTest.kt        # Mobile Dev B [PLANNED]
│           ├── HeatCalculatorTest.kt          # AI & Data Dev [DONE]
│           ├── HydrationAdvisorTest.kt        # AI & Data Dev [DONE]
│           └── OpenMeteoParserTest.kt         # AI & Data Dev [DONE]
└── app/
    ├── google-services.json                   # Architect & Backend (gitignored, share privately)
    └── src/main/
        ├── AndroidManifest.xml                # Architect & Backend (allowBackup="false") + PM & Lead Dev (POST_NOTIFICATIONS)
        ├── assets/
        │   ├── sample_timetable.csv           # Mobile Dev A [DONE]
        │   ├── sample_weather.json            # AI & Data Dev [DONE]
        │   └── campus_data_seed.json          # Tester & UI/UX Dev (seed for CampusDataRepository) [PLANNED]
        └── java/com/dailyplannerum/
            ├── MainActivity.kt                # Root Activity hosting DailyPlannerApp [DONE]
            ├── data/
            │   ├── OpenMeteoClient.kt         # AI & Data Dev (HttpURLConnection on Dispatchers.IO) [DONE]
            │   ├── WeatherCache.kt            # Local JSON + fetchedAtEpochMs cache for Reliability NFR [DONE]
            │   ├── auth/
            │   │   └── AuthRepository.kt      # Architect & Backend (M1-FR1, removable dev bypass) [PLANNED]
            │   ├── firestore/
            │   │   └── UserRepository.kt      # Architect & Backend (users/{uid} prefs + timetable subcollection) [PLANNED]
            │   └── campus/
            │       └── CampusDataRepository.kt # Tester & UI/UX Dev (StateFlow in-memory store for M2 & M5) [PLANNED]
            ├── notifications/
            │   └── LocalAlertScheduler.kt     # PM & Lead Dev (M4-FR1: WorkManager + 3 channels) [PLANNED]
            └── ui/
                ├── navigation/
                │   └── AppNavHost.kt          # Root NavHost + bottom bar sharing M1 state into M3 (extend for M2/M4/M5) [DONE]
                ├── theme/                     # Tester & UI/UX Dev (colors, typography, dynamicColor = false)
                ├── components/                # SharedComponents.kt: RiskBadge, InfoCard, MockDataBadge, LastUpdatedLabel [DONE]
                ├── auth/
                │   └── AuthScreen.kt          # Mobile Dev A (M1-FR1) [DONE - awaiting AuthRepository]
                ├── timetable/
                │   └── TimetableScreen.kt     # Mobile Dev A (M1-FR2) [DONE - awaiting UserRepository]
                ├── profile/
                │   └── PreferencesScreen.kt   # Mobile Dev A (M1-FR3 + PDPA notice) [DONE - awaiting UserRepository]
                ├── routing/
                │   └── RouteMapScreen.kt      # Mobile Dev B (M2-FR1–3: Canvas schematic) [PLANNED]
                ├── heat/
                │   └── HeatGuideScreen.kt     # AI & Data Dev (M3-FR1–3: chart, links, disclaimer) [DONE]
                ├── alerts/
                │   ├── DailyPlanScreen.kt     # PM & Lead Dev (M4-FR2) [PLANNED]
                │   └── NotificationSettingsScreen.kt # PM & Lead Dev (M4-FR3) [PLANNED]
                └── admin/
                    └── AdminScreen.kt         # Tester & UI/UX Dev (M5-FR1–3) [PLANNED]
```

---

## Shared Contracts (Live in `:core` — `SharedContracts.kt` & `HydrationAdvisor.kt`)

These contracts are already compiled on `main` (`minSdk = 24` compatible, no `java.time` desugaring required):

- **`NodeId`**: `typealias NodeId = String`
- **`ClassEntry`** (`SharedContracts.kt`): `dayOfWeek: String, startTime: String, endTime: String, courseCode: String, title: String, locationNodeId: NodeId, isOutdoor: Boolean = false`
- **`HourlyWeather`** (`SharedContracts.kt`): `hourIso: String, tempC: Double, humidityPercent: Double, precipitationMm: Double, precipitationProbability: Int = 0`
- **`WeatherSnapshot`** (`SharedContracts.kt`): `hourly: List<HourlyWeather>, fetchedAtEpochMs: Long, source: String ("LIVE" | "CACHED" | "SAMPLE"), isSampleData: Boolean = false`
- **`RefillPoint`** (`HydrationAdvisor.kt`): `id: String, name: String, nodeId: NodeId` (refers to campus landmarks by `nodeId`, never user GPS coordinates, protecting the Privacy NFR).
- **Gradle catalog (`libs.versions.toml`)**: Already includes `firebase-bom`, `firebase-auth`, `firebase-firestore`, `google-services`, `androidx-navigation-compose` (applied in `:app`), and `androidx-work-runtime-ktx`. Coordinate before editing `libs.versions.toml`.

---

## Project Manager & Lead Developer — Module 4 (Alerts & AI Daily Plan, lite)

- **`DailyPlanGenerator.kt`**: takes a `DailyPlanFacts` object (heat-risk hours, high-risk windows, outdoor classes, rain windows) and returns `DailyPlan(text, facts)`. The text comes from templates, so every number or time in it comes straight from the facts. Add a `verify(plan)` check that re-extracts numbers from the text and compares them to the facts. This satisfies the "never invent data" rule.
- **`DailyPlanGeneratorTest.kt`**: hot day, rainy day, no outdoor classes, empty timetable, and a test that fails if the text contains a time not in the input.
- **`DailyPlanScreen.kt`**: shows the plan text with a numbers panel beside it, the "last updated" label and the sample-data badge.
- **`NotificationSettingsScreen.kt`**: one toggle and one time per alert type, stored locally.
- **`LocalAlertScheduler.kt`**: create three notification channels (morning, rain, heat) so each can be muted at the OS level too. Ask for `POST_NOTIFICATIONS` only when the first alert is enabled. WorkManager is simpler than exact alarms and avoids the exact-alarm permission.
- **`MainActivity.kt`**: a NavHost wiring all screens, a PR review checklist, and confirming the dev bypass is gone before recording.

---

## Software Architect & Backend Developer — Firebase, Data Layer & Reliability NFR

- **Gradle and `google-services.json`**: apply the plugin in the root and app build files. The JSON stays out of Git.
- **`AuthRepository.kt`**: three suspend functions returning a sealed `AuthResult` (Success / Error with a readable message). Put the dev bypass behind one constant marked `// TODO: REMOVE BEFORE DEMO`.
- **`UserRepository.kt`**: use a `users/{uid}` document for preferences and a `timetable` subcollection under it. The rule `match /users/{uid}/{document=**}` with `request.auth.uid == uid` covers both, so check the rules cover subcollections.
- **`WeatherCache.kt`**: store the last `WeatherSnapshot` as JSON in local storage, not Firestore, with a `fetchedAt` time. This is what the Reliability NFR test depends on.
- **Manifest (A8)**: set `allowBackup="false"` and keep permissions to `INTERNET`, plus `POST_NOTIFICATIONS` once the PM & Lead Dev needs it. Coordinate, since both of you touch the manifest.
- **NFR evidence**: screenshot the rules test (reading another user's doc is denied), the manifest permissions, and the airplane-mode run.

---

## Mobile Developer A — Module 1 (Account, Profile & Timetable)

- **`TimetableModels.kt`**: `ClassEntry`, `validate()`, and a `parseCsv()` that returns a result with valid rows plus per-line errors, not all-or-nothing. Keep the prototype's rules (valid day, `HH:mm`, start before end) and handle quoted fields containing commas, a BOM and blank lines.
- **`TimetableParserTest.kt`**: good file, bad header, wrong column count, quoted comma, end before start, duplicates.
- **`AuthScreen.kt`**: login, sign-up and reset modes, with inline errors and a loading state. Accept UM email domains (for example `siswa.um.edu.my`), checked client-side.
- **`TimetableScreen.kt`**: keep logic out of composables and use ViewModel state. Save through `UserRepository`. Move the sample CSV to `assets/` and label it mock.
- **`PreferencesScreen.kt`**: three enums only (walking tolerance, usual transport, heat sensitivity "I get hot easily"). No name, faculty, year or health fields. Add the PDPA text: email, timetable and preferences are stored for the app and sign-in only.

---

## Mobile Developer B — Module 2 (Weather-Smart Campus Routing)

- **`CampusGraph.kt`**: 5–8 real UM landmarks with edges `(from, to, distanceM, coveredShare 0–1, shadeLevel 0–1)`. Mark every number `// MOCK DATA`.
- **`RouteRecommender.kt`**: Dijkstra where edge cost is distance times a weather multiplier. In heat, the multiplier rises as shade falls. In rain, it rises as cover falls. In clear weather it is 1. Walking tolerance scales the penalty. Build the reason string from numbers, comparing against the shortest route, for example "+120 m, but 80% covered vs 20%".
- **`RouteRecommenderTest.kt`**: heat picks shaded, rain picks covered, clear picks shortest, same start and end, no path, tolerance change.
- **`RouteMapScreen.kt`**: a schematic Compose Canvas drawing of nodes and the chosen path. This needs no map SDK, API key or location permission. Add the "Mock campus data" badge.
- **Dependency:** the condition (HEAT / RAIN / CLEAR) comes from the AI & Data Dev's heat risk and rain probability. Agree a small `RouteCondition` mapping function.

---

## AI & Data Developer — Module 3 (Heat & Hydration Guide + Weather Feed)

- **`HeatCalculator.kt`**: add `assessHourly(List<HourlyWeather>)` returning hourly results, and clamp humidity to 0–100. Cite the source in the `source` string before the report.
- **`HydrationAdvisor.kt`**: input is today's classes, hourly heat results, refill points and a config. Output is exposure windows (outdoor classes), the peak risk in each, reminder times (for example before a window when risk is MODERATE or higher), and the nearest refill point. "Nearest" works by graph distance between node IDs, so it depends on Mobile Dev B's graph. For the freeze, a simple same-node-or-lookup version is fine. Reminder text should be generic, with **no ml amounts**, since that would drift into medical advice.
- **`HydrationAdvisorTest.kt`**: no outdoor classes, overlapping windows, high-risk hour at class start, no refill points, a class outside the forecast hours.
- **`OpenMeteoClient.kt`**: the parser goes in `:core` (JVM-testable) and the HTTP call in `:app` using `HttpURLConnection` on `Dispatchers.IO`, so no new dependency. The query takes hourly temperature, humidity and precipitation for the campus's fixed coordinates, not the user's. Fall back to `sample_weather.json`, kept in the same format as the API response so one parser handles both. Order: try live, save to cache, then cached, then sample. Check Open-Meteo's attribution terms and cite it in the report.
- **`HeatGuideScreen.kt`**: hourly list with icon plus text per risk level, a best-time bar chart (Canvas), "last updated" and source banner, official links (MetMalaysia, WHO), and the disclaimer.
- **Evaluation**: use about 10 controlled scenarios with expected heat bands and plan text (since weeks of observed weather aren't available before the freeze). Log every wrong output and how it was handled. Keep your own AI Usage Log entries with real prompts.

---

## Tester & UI/UX Developer — Module 5, Theme & Testing

- **`ui/theme/`**: replace the purple/pink template. Turn dynamic colour off so risk colours and contrast stay consistent. Build the shared components others need first: `RiskBadge`, `InfoCard`, `MockDataBadge`, `LastUpdatedLabel` and a 48dp primary button. **Ship these today** or the other screens will each invent their own.
- **`AdminScreen.kt`**: an in-memory `CampusDataRepository` (StateFlow) seeded from a JSON asset. CRUD for paths with validation (distance above 0, covered 0–1), refill points and safety content. Add a feedback counter that is clearly labelled mock. Mobile Dev B's graph should read from this repository so M2 and M5 share one source. Gate the screen behind a simple admin flag.
- **Test table**: columns FR ID, steps, expected, actual, pass/fail, screenshot. Cover all 15 FRs in M1–M5.
- **SUS**: the standard 10 questions, anonymous responses. Score = (sum of odd items minus 1, plus 5 minus even items) × 2.5.
- **M6**: don't touch it before the freeze.