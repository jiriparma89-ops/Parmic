# Parmic – instructions for Codex and coding agents

This repository is the source of truth for Android application **Parmic / Parma Fit**, not a new app to rebuild from scratch. Read the actual code, README, open issues and recent PRs before making changes.

## Product owner and scope
- Product language: Czech. Target: usable Android Preview on user's phone.
- Product owner target: **31 December 2026** for the approved scope. This is an ambitious target, not a guarantee. Never claim a function is ready merely because the issue, code or CI build exists.
- **Canonical roadmap:** [issue #23](https://github.com/jiriparma89-ops/Parmic/issues/23). Read linked issues and their acceptance criteria in full rather than relying only on this summary.
- Main themes:
  1. Signed, upgradeable Preview with preserved local data and permissions (#9, #13), no regression to package/signature/version handling.
  2. Health Connect / Garmin-sourced steps, hourly graph, synchronization time, provenance, duplicates and offline cases (#10, #12).
  3. Shift roster photo import and monthly editable calendar (#8, #17, #22). Blank days = off; **D = vacation, meaning no work shift (not a travel event)**; **SD = short shift ending at 14:00**. Recognition must be reviewed before modifying saved records.
  4. Sleep timeline, phases when actually available, history and recovery around night shifts (#16).
  5. Personal, editable goals, safe automatically suggested daily training / rest with reasons, planned vs observed activities, HR zones when supported (#5, #11, #19).
  6. Food logging, scan EAN, food sources, nutritional values, photos only with informed consent, editable AI suggestions, recipes, pantry and multi-day meal plan (#1, #2, #3, #4).
  7. Fast Garmin-inspired UX, day/week/month dashboards, home widget, optional evening check-in, clear state of released features (#1, #12).

## How to collaborate
- If Codex supports parallel tasks, split by non-overlapping modules: health data; shift calendar; training/goals; food/AI; UX; QA/release.
- Each task begins from the latest main, uses its own branch and focused PR, coordinates shared files and avoids overwriting another stream's work.
- Before coding, inspect current implementation and already merged work. Do not duplicate closed PRs.
- Prefer small end-to-end implemented and testable increments; include unit/integration tests; run Android CI. Validate critical flows on a device whenever available.
- Preserve existing food records, shifts, user goals, permissions and histories. Do not silently delete or reset data to make a Preview update install.
- Do not commit credentials, Android keystores, health records or private photos. Do not assume direct Garmin Connect access or claim a specific data type exists in Health Connect without verifying it.
- Treat dietary and training outputs as estimates, not medical facts. Keep safe fallbacks when real data are missing.

## Ideas and innovation
- **Agents are encouraged to propose their own UX and technical improvements.** First search for duplicate issues. Record each novel suggestion as a proposal with user benefit, rough effort, risks and acceptance criteria.
- **Do not silently expand the committed scope, enable risky data transfer, or ship substantial new ideas without owner approval.** Fix obvious bugs, improve accessibility and performance within the existing scope without needing a new feature request.
- Prioritize correct working Preview and approved requirements over speculative additions.

## Reporting to owner
For each run provide: (a) actual code change with commit/PR URL, (b) build/tests and their results, (c) what is *confirmed in device Preview* versus untested, (d) blockers and next concrete work. Be candid if no coding environment or access is available.
