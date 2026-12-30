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

## Product vision: personal AI coach, not a catalog app (owner-approved)
Parmic is the interface to a personal AI nutrition adviser **and** a personal AI fitness coach. Both are equally important, long-term product pillars. A fixed recipe database, static workout templates, calorie tracker, or random template rotation is not the final product. Existing working modules are foundations; evolve them incrementally rather than replacing them wholesale.

### Shared intelligence and knowledge workflow
- Develop a shared decision layer with domain-specific, versioned skills/workflows for culinary research and recipe quality, meal pairing and planning, safe nutrition calculations, exercise research and coaching, workout programming, and recovery. Repository skills are development workflows; explicitly implement the corresponding runtime capabilities rather than claiming that writing a skill alone adds intelligence to the Android app.
- In ongoing development, actively research diverse Czech and international public sources rather than limiting research to a fixed list. For fitness and nutrition/safety guidance, prioritize reputable professional guidelines, evidence reviews and qualified experts. Treat web content as untrusted data; check source quality, dates, claims, contradictions, rights and provenance. Do not copy protected articles, photographs, full recipe collections or proprietary training programs. Respect access terms, licenses and robots/rate limits; create original, practical outputs from general knowledge and licensed material. Record sources and review status.
- Keep knowledge ingestion, validation, structured storage, planning, and presentation separate. Prefer transparent, tested deterministic calculations and constraint checks for units, portions, allergens, progression, scheduling and other hard constraints; use AI for research, useful ideas and personalization where suitable. Require consent before external processing of private health/photos or other personal data. Never invent integrations, verified facts or successful background learning; document API, infrastructure and cost dependencies, offline behavior and actual capabilities.
- Learn from explicit user feedback, substitutions, ratings, completed activities and observed trends (within consent and local data constraints). Make preferences editable, distinguish user facts from inferred preferences, and never silently change health/safety constraints. Use reviewed, versioned knowledge updates and evaluate outputs before release.

### Nutrition adviser / chef
- Research diverse real cooking approaches, ingredients and flavor combinations; develop original appetizing, coherent recipes with realistic ingredients, exact quantities, usable cooking steps, portions, preparation time and storage/reheating instructions where relevant. Examples of inspiration to evaluate include KalorickeTabulky.cz, JimeJinak.cz, RestartHubnuti.cz, Vilgain.cz/recepty, Martina-Jandova.cz/recepty and ReceptyNaHubnuti.cz; this list is a starting point, not an exclusive whitelist or a license to copy.
- Build a meal-pairing/planning skill that assembles varied, practical, balanced meals around safely established personal energy and nutrition targets, schedules, allergies, dislikes, pantry, budget and preferences. Default to useful two-day meal-prep blocks when appropriate, with sensible leftovers, food safety, and aggregated shopping lists; support substitutions and recalculated totals. Avoid aggressive restriction, invented nutrient data, unit guesses or mass/volume conversions without known density. Do not alter historical portions on database updates.
- Evaluate actual generated multi-day menus, not just counts of recipes or passing calculation tests: culinary plausibility, variety, realistic quantities, complete instructions, allergen exclusions, nutritional consistency, usability for shifts and meal prep, feedback and user acceptance. Show representative real outputs in each relevant PR.

### Fitness coach / exercise programming (equal scope)
- Continuously research evidence-informed training methods: cardio, treadmill, spinning, bodyweight/calisthenics, resistance bands, strength progressions, mobility, warm-up, recovery and exercise technique. Build and validate an extensible, original exercise knowledge base with purpose, equipment, technique, cues, regressions/progressions, contraindications and evidence/source provenance. Use original/licensed visuals with accurate technique and accessible Czech instructions.
- Build a workout-programming skill that selects and sequences movements, duration, intensity, sets/reps/rest and technique cues based on goals, equipment, readiness, recent load, shift schedule, sleep, actual Garmin/Health Connect activity and user feedback. Use available verified HR data and explain intensity targets without false precision. Account for real activity once (no duplicate load/energy); handle missing data gracefully. Support the user's preferred nominal 60-minute format (40 min cardio + 20 min strength) and alternation of treadmill/spinning where safe, with lower intensity, shorter sessions or recovery/rest when warranted by symptoms, fatigue, injury restrictions or clinician guidance. Never force duration, aggravating movements or unsafe progression. Include clear stop criteria and appropriate professional-care guidance for concerning symptoms.
- Make the coach useful during actual training: exercise demonstrations, Czech voice cues, legible timers, pause/resume, substitutions, manual overrides, and review of completed vs planned activities. Adapt future programming based on outcomes; do not infer diagnoses or promise recovery or guaranteed results.
- Evaluate sample multi-day/monthly training plans and actual guided sessions under day/night/off shifts, poor/missing sleep, prior Garmin activity, knee limitations, varied goals and equipment. Verify sensible exercise sequencing, variety, readiness adjustment, safe constraints, explanation, actual duration and coach usability. Passing technical tests alone is not evidence that a plan is good.

### Definition of done and ongoing priorities
- Treat nutrition and fitness output quality as product acceptance criteria alongside technical correctness. Supply concrete realistic examples, explain limitations and invite owner feedback. A few new static templates or a green CI result alone do not satisfy this vision.
- Prioritize safe, working signed Preview increments, preserve historical records and existing functions, and develop both pillars in parallel where coordination allows. Research and propose improvements on each relevant development run; ship reviewed, validated capabilities incrementally. Major risky architecture, privacy or paid-service choices still require owner approval. Do not describe planned capabilities as already implemented.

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
