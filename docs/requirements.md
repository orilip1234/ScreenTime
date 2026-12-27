# Initial project requirements

## Goal

Understand what the user does on their Android phone, for how long, with more granular insights than the phone's standard screen-time report.

## Confirmed scope

- Android only; one personal device.
- App-level activity and detailed website-level activity wherever technically possible; prioritize websites for the first iteration.
- Activity classification: productive, neutral, and unproductive.
- Firebase data storage.
- Personal use; no Instagram-specific tracking.

## Proposed technical direction (not yet finalized)

- Kotlin and native Android.
- Usage access for app-level activity; investigate browser-specific, consent-based options for website-level duration.
- Store activity sessions locally and synchronize with Firebase when available.
- Record only the minimum data needed for the analytics. Avoid collecting page contents, messages, passwords, or form inputs.
- Enforce owner-only access to personal usage data, and allow tracking to be paused.

## Open questions

- Which browser(s) must support website tracking?
- What granularity is reliable on the target phone (domain, page, or session)?
- Which calendar views, charts and comparisons are most useful?
- How should overlapping sessions, background activity and missing data be handled?
- Which Firebase project and authentication setup should be used?

## Quality criteria

- Screen-time totals are based on observable activity and do not double-count overlapping sessions.
- Unknown activity stays visible as unknown rather than being guessed.
- Category assignments can be edited without changing the original recorded sessions.
- Tracking and synchronization failures are visible.
- All test fixtures contain synthetic, non-personal data.
