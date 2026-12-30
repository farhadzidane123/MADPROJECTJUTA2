# Appendix 2(b) — AI Usage Log

Maintained for UM Daily Planner, WIA2007. Created 25 December 2026.

## Recording rules

Each member must review and complete their own entries using real prompts, verification, and changes or rejections. Git history establishes code changes but cannot establish which AI tool was used, the prompt, or a member's understanding. Earlier changes below are a history reference awaiting their authors' AI records. No AI involvement is inferred from a commit.

## Verified assistance in this conversation

Member identification currently uses the role supplied by the user. The member should add their name before submission. Earlier conversation dates were not reliably recorded per message, so retrospective entries use the recording date.

| Recorded date | Member | AI tool | Actual prompt / query summary | AI output | Verification | Member changes / rejection | Files / FR ID |
|---|---|---|---|---|---|---|---|
| 2026-12-25 | Mobile Developer B | OpenAI Codex in Android Studio | Read GEMINI.md, AGENT_HANDOFF_PROGRESS.md, PROJECT_CONTEXT.md and ROLE_EXPLANATION.md, then explain the starting point for Mobile Developer B. | Read project instructions and proposed graph, route calculation, tests, then UI integration. | Read the four documents through IDE tools. | User chose to begin with code and Gradle inspection. | Four context documents; M2-FR1..3 |
| 2026-12-25 | Mobile Developer B | OpenAI Codex in Android Studio | Inspect current code and Gradle files and explain the process simply. | Identified shared NodeId, weather and walking-tolerance types, existing campus repository and mock seed, and missing routing implementation. | Inspected source files, module build files, version catalog and Git status. Found that the campus repository existed despite older documentation. | No user edits reported for this inspection. | SharedContracts.kt, TimetableModels.kt, HydrationAdvisor.kt, CampusDataRepository.kt, campus_data_seed.json, Gradle files; M2-FR1..3 |
| 2026-12-25 | Mobile Developer B | OpenAI Codex in Android Studio | Explain whether GPS, Google Maps SDK and Routes API are needed for distance estimation and testing. | Explained location, map display and route-estimation responsibilities and an optional later integration. | Consulted official Google Maps and Routes documentation. No Google integration was implemented or tested. | User selected mock data first and deferred the Google/GPS decision until after reviewing calculations. | M2-FR1..3 |
| 2026-12-25 | Mobile Developer B | OpenAI Codex in Android Studio | Create CampusGraph.kt and tests, create RouteRecommender.kt and tests using mock data, then explain the calculation. Create a branch first. | Five-landmark mock graph, validated undirected paths, Dijkstra route selection, distance-weighted cover/shade summaries, reason text and 17 new test methods. Formula uses distance × (1 + penalty × exposure). Prototype tolerance penalties are 0.5 / 1 / 2. | Ran gradlew.bat :core:testDebugUnitTest. Observed BUILD SUCCESSFUL and successful production/test Kotlin compilation. Tested clear, rain, heat, tolerance, invalid graph data, same endpoint, disconnected graph, reverse travel and weighted summaries. | User interrupted the first attempt to require a feature branch. Verified feature/m2-mock-campus-routing before successful file creation. User-specific code modifications have not been reported. | CampusGraph.kt, RouteRecommender.kt, CampusGraphTest.kt, RouteRecommenderTest.kt; M2-FR1..3 |
| 2026-12-25 | Mobile Developer B | OpenAI Codex in Android Studio | Create a Markdown AI Usage Log folder on main and record past changes using GitHub history. | This log with session-backed entries and a separate commit-history reference. | Fetched origin, inspected Git history and checked main against origin/main. Documentation-only change. | Member review and identification remain required before academic submission. | AI_USAGE_LOG/README.md |
| 2026-12-29 | Mobile Developer B | OpenAI Codex in Android Studio | Continue with the Routes screen on my mock routing branch and explain the files afterward. | Added landmark pickers, a highlighted schematic, route details, Demo weather selection, and Forecast mode using Open-Meteo, shared campus data and preferences. Added the Routes navigation entry. | Core and app unit-test tasks and debug assembly succeeded. APK installed and launched. The automated emulator walkthrough did not confirm all three weather choices. | Asked to keep the work on the existing Module 2 branch. | RouteMapScreen.kt, AppNavHost.kt; M2-FR1..3; [d211097](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/d211097) |
| 2026-12-29 | Mobile Developer B | OpenAI Codex in Android Studio | Open recommended walking directions in Google Maps. Explain coordinates, checkpoints, and current-location options. | Added a directions link with the selected start, destination and supported waypoints. Prototyped a second button using Google Maps’ current-location start, then removed it. | Debug assembly succeeded after the final change. Verified the handoff code builds a Maps URL. Exact pin placement and on-device behavior were not verified. | Chose the single Open in Google Maps button and deferred on-device verification to the testing phase. | RouteMapScreen.kt; M2-FR1..3; [14a6c8e](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/14a6c8e) |
| 2026-12-29 | Mobile Developer B | OpenAI Codex in Android Studio | Check for conflicts, recap the Module 2 work, then merge the feature branch into main. | Verified the actual branch name, previewed the merge, recapped the three commits, and performed a direct merge and push to main. | Git merge preview and whitespace check passed. Push to origin/main succeeded. No pull request review was recorded. | Authorized the merge after the conflict check. Deferred integrated on-device testing and bug evidence. | Module 2 integration; [5c2cfa2](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/5c2cfa2) |

The four routing foundation files were committed and pushed as [a29aadd](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/a29aadd). The feature branch was `feature/m2-mock-campus-routing`. The merge is now on `main`.

**Original release checkpoint.** Integrated device testing was pending when the first Module 2 merge was recorded. Later checks and changes appear below.

## Module 2 development notes

**From a mock graph to a usable screen.** Mobile Developer B asked Codex to start with fixed campus landmarks and mock distances so the team could test the routing logic without an external mapping service. The first implementation validated paths and used Dijkstra’s algorithm to compare walking distance, rain cover and shade. The user asked for the scoring to be explained and for the work to stay on a feature branch. The team then added the Routes screen, a repeatable weather demo, and forecast-based routing using the existing Open-Meteo feed. These changes were integrated in [5c2cfa2](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/5c2cfa2).

**Google Maps handoff.** The user wanted other students to be able to open walking directions from the suggested itinerary. Codex added a Maps URL that sends the selected start, destination and supported intermediate landmarks. The user tried the idea of a separate current-location link, then chose to keep only the original handoff. DailyPlannerUM does not read device location for this. Google Maps computes its own walk between the landmarks and can choose different walkways. The user later reported checking the three original demo scenarios and the handoff. No revision or screenshots were supplied for that check, so it is recorded as member-reported verification of the earlier screen.

**Interactive map and campus estimates.** The user chose osmdroid inside Compose AndroidView and supplied coordinates for FSKTM, UM Arena, DTC and UM Library. The map displays and labels those pins. It has no measured walkway geometry and does not calculate directions. The user supplied five walking reference estimates, confirmed student access from campus experience and estimated shade and cover. The Perdanasiswa shortcut is a sixth connection with a provisional 324 m straight-line estimate. The two library-to-DTC options keep separate cover and shade values. Codex applied the supplied values, kept the mock graph for automated tests and removed Demo from the regular screen at the user’s request. The forecast card explains when rain cover or shade affects the recommendation and when the app falls back to distance.

**Integration on 31 December.** The initial merge preview identified a conflict in RouteMapScreen.kt because main had received a newer Routes design. The resolution kept the styled landmark controls, route summary and Google Maps button from main, while using the interactive map, updated path estimates and single forecast view from the feature branch. The conflict was resolved on the feature branch and the preview was rerun before merging. The reconciled branch passed `:core:testDebugUnitTest`, `:app:testDebugUnitTest` and `:app:assembleDebug`. Its source tree matched the resulting merge on main. The updated map and routes still need an on-device check after integration, including pin placement, tile loading, path labels, forecast fallback and the Google Maps handoff. Record the actual revision, observations, screenshots and any defect fixes in the testing phase.

## Repository history reference

Baseline inspected after fetching origin: [a0f9b09](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/a0f9b09). Dates below are Git commit dates. These rows describe repository changes, not verified AI usage or freshly rerun historical tests.

| Date | Commit | Recorded change | AI usage evidence |
|---|---|---|---|
| 2026-11-06 | 0a735ee | Initial commit | Author to supply tool, prompt and verification |
| 2026-11-15 | 6bd92ee | Heat calculator setup and testing, according to commit subject | Author to supply actual testing and AI record |
| 2026-11-22 | 5ee1dee | Initial baseline commit later referenced by project documents | Author to supply AI record |
| 2026-12-09 | 06115c4, 0aa926b | Timetable and SmartDay UI prototype work | Author to supply AI record; archived prototype work must be distinguished from compiled main code |
| 2026-12-17 | ee00e75 | Standardized app package and applicationId | Author to supply AI record |
| 2026-12-19 | af694ed | Shared contracts, dependencies and shared UI foundation | Author to supply AI record |
| 2026-12-19 | b0063dc | M1 parser, tests and UI screens | Author to supply AI record |
| 2026-12-20 | d1572c5 | M3 heat/hydration guide and Open-Meteo feed | Author to supply AI record |
| 2026-12-20 | 92e7953 | Heat-sensitivity personalization | Author to supply AI record |
| 2026-12-20 | e4459af | Weather cache, navigation and live M1-to-M3 state wiring | Author to supply AI record |
| 2026-12-20 | e05765e, e8269c7 | Handoff, package alignment and context/ownership documentation updates | Author to supply AI record |
| 2026-12-22 | 0d80c51 | Campus repository and seed data | Author to supply AI record |
| 2026-12-23 | 19f8409 | Navy/slate/cyan UI redesign and app icon | Author to supply AI record |
| 2026-12-23 | a0f9b09 | Merged PR #4, feature/m5-admin | Integration evidence; author to supply AI record |
| 2026-12-25 | [3b78136](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/3b78136) | Created Appendix 2(b) AI Usage Log | Verified session entry above |
| 2026-12-25 | [a29aadd](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/a29aadd) | Added the mock campus graph, route calculator, and core tests | Verified Mobile Developer B entry above |
| 2026-12-29 | [d211097](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/d211097) | Added the Routes screen, navigation entry, and Forecast mode | Verified Mobile Developer B entry above |
| 2026-12-29 | [14a6c8e](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/14a6c8e) | Added the Google Maps walking directions handoff | Verified Mobile Developer B entry above |
| 2026-12-29 | [5c2cfa2](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/5c2cfa2) | Merged Module 2 into main | Verified Mobile Developer B entry above |
| 2026-12-30 | [2bb1ad1](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/2bb1ad1) | Added the osmdroid campus map and four pins | See Module 2 development notes |
| 2026-12-31 | [9926743](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/9926743) | Added six path estimates, removed Demo from Routes, and clarified the forecast card | See Module 2 development notes |
| 2026-12-31 | [136599c](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/136599c) | Resolved the Routes screen conflict with the newer main UI on the feature branch | Final conflict preview and integrated checks passed |
| 2026-12-31 | [12dbaf4](https://github.com/farhadzidane123/MADPROJECTJUTA2/commit/12dbaf4) | Merged the interactive campus map and path estimates into main | Merged source tree matches the tested feature branch |

Commit details are available at https://github.com/farhadzidane123/MADPROJECTJUTA2/commits/main/.

## Future entry template

| Date | Member | AI tool | Prompt / query summary and key wording | AI output | How it was tested | What I changed / rejected and why | Files / FR ID |
|---|---|---|---|---|---|---|---|
| | | | | | | | |
