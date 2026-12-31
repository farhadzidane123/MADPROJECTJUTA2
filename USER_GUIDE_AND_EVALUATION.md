# UM Daily Planner — User Guide and Evaluation

WIA2007 Mobile Application Development | EXTUZZ OCC10

Documentation contribution: Aiman (Mobile Developer A / Documentation Lead). Prepared with AI assistance for team review. This guide complements the implementation documentation; it does not claim authorship of existing code or commits.

## 1. Purpose

This guide explains the student-facing workflow and provides a reproducible evaluation plan for the climate-aware campus planner. It is based on the application screenshots dated 30 December 2026 and the project report. Screenshots demonstrate interface availability, not successful execution of every operation.

## 2. User guide

### 2.1 Account access

1. Open the Account tab.
2. Select Sign Up for a new account or Sign In for an existing account.
3. Enter a Universiti Malaya email and password, then select the corresponding action.
4. For forgotten credentials, select Reset Password and enter the UM email. Follow the instructions provided by the app or email service.

The supplied screens show email validation and the three account forms. Successful authentication and password-reset delivery still require runtime verification.

### 2.2 Manual timetable entry

1. Open My Timetable and choose a day.
2. Enter start and end times in HH:mm format.
3. Enter the course code, class title and campus location ID.
4. Select Outdoor class / activity if applicable.
5. Press Add Class and inspect the Scheduled Classes section.

Example test entry: Monday, 09:00–11:00, WIA2007, Mobile Application Development, FSKTM. Use fictional schedules when recording evidence.

### 2.3 CSV timetable import

1. Scroll to Import CSV on the Timetable screen.
2. Paste CSV rows including the header, using the format supported by the current build. Alternatively, select Load Mock CSV to inspect the built-in sample.
3. Select Parse CSV as needed and review the resulting scheduled classes and any validation messages.
4. Confirm that the imported day, time and location match the source data.

The screenshots show an empty schedule and import controls; they do not establish that a CSV was imported successfully.

### 2.4 Preferences

Open Preferences, select walking tolerance (Low, Medium or High), usual transport and heat sensitivity. Review the privacy notice and select Save Preferences. Reopen the screen to check whether the choices persist. The notice describes intended data handling; it is not independent evidence of privacy compliance.

### 2.5 Climate-aware features

The Heat Guide displays an hourly forecast, recommended outdoor time, heat-risk labels and hydration information. Use Refresh to request updated information. The guidance is informational, not medical advice.

The Routes tab allows users to select a start and destination and view route distance, coverage and shade. The screenshot explicitly labels the campus graph as mock data and not to scale. Google Maps may choose a different walkway. Do not treat the example distances or shade percentages as surveyed measurements.

## 3. Fact-finding survey and design implications

The project report describes a supplied survey dataset of 100 records. The following are descriptive figures from that report, not independently authenticated participant responses.

| Reported finding | Count / base | Design implication |
| --- | ---: | --- |
| Frequent heat disruption | 76/100 | Provide heat-risk information and outdoor timing guidance. |
| Frequent rain disruption | 87/100 | Prioritise weather-aware planning and covered routes. |
| Rain alerts selected | 88/100 | Make rain information easy to find. |
| Departure-time suggestions selected | 60/100 | Consider schedule-aware departure guidance. |
| Willing to use automated planning (Yes) | 81/100 | Keep planning workflows simple and accessible. |

Source: project report, Appendix B. The survey informs design priorities; it does not demonstrate that a feature has been implemented or is effective.

## 4. Feedback evaluation and limitations

The project report, Appendix F, describes 22 supplied feedback records, including generated/example responses. The aggregate values below are illustrative only. They must not be represented as results from 22 real users or as verified usability outcomes.

| Metric | Illustrative value |
| --- | ---: |
| Mean across seven rating items | 4.27/5 |
| Weather-smart routing | 4.36/5 |
| Daily planning | 4.27/5 |
| Heat guide | 4.00/5 |
| Weather readiness | 4.55/5 |
| Regular-use intention | 18/22 (81.8%) |

For a valid user evaluation, separate simulated records from genuine responses, verify participant recruitment and consent, then recompute all metrics from eligible records. Record which features each participant actually tried. Do not publish raw student emails, identifiers or individual responses in the repository.

## 5. Proposed usability and acceptance checks

All checks below are proposed, not executed results.

| ID | Task | Expected observation | Status |
| --- | --- | --- | --- |
| U01 | Locate account registration and password reset | User can find the appropriate form without assistance | Not run |
| U02 | Add a valid fictional class manually | Correct class details appear in the schedule | Not run |
| U03 | Try an invalid time range | App provides understandable feedback | Not run |
| U04 | Load and parse a valid sample CSV | Schedule reflects the source rows | Not run |
| U05 | Try a malformed CSV row | Error is understandable; invalid data is not silently accepted | Not run |
| U06 | Change and save preferences, then reopen | Selected values persist | Not run |
| U07 | Identify a low-risk forecast hour | User correctly interprets the risk label | Not run |
| U08 | Select campus landmarks and interpret the route | User identifies distance, shade and coverage and understands mock-data limitation | Not run |

For each session, record build/commit, device, date, anonymous participant code, task completion, assistance, actual outcome and any issue. Collect a short post-task rating and improvement suggestion. Attach redacted screenshots only when useful.

## 6. Evidence and maintenance

Existing screenshots cover account forms, timetable entry and CSV controls, preferences, heat guidance and route display. Additional evidence should show a successfully saved class, parsed CSV results, persisted preferences and actual validation messages. Keep the guide aligned with the current build and project report. Review it with the team before merging.

This document adds end-user instructions and evaluation procedures rather than duplicating application source code. Existing repository documentation should be checked before merging. No prior commit attribution is changed by adding this guide.
