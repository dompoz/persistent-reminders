# Build plan

## Stack (controller decision; owner not asked, per intake rules)

- Kotlin 2.0, Jetpack Compose + Material 3 (BOM 2026.05.01), single activity,
  Navigation Compose. Same toolchain and versions as the owner's
  `uv-australia-app` (AGP 8.13.2, Gradle 8.13 wrapper, JDK 17, minSdk 29,
  target/compile 36).
- Room (KSP) for tasks, reminders, events; DataStore Preferences for settings.
- AlarmManager exact alarms (`SCHEDULE_EXACT_ALARM`, never `USE_EXACT_ALARM`)
  with inexact fallback; a `specialUse` foreground service holding a runtime
  receiver for `USER_PRESENT`/`SCREEN_OFF`/`SCREEN_ON` and the interval timer.
- A 15-minute inexact repeating watchdog alarm while any reminder needs the
  service (spec B4), plus `START_STICKY`.
- No network permission. No third-party libraries beyond AndroidX/Kotlin.
- Tests: JUnit4 unit tests for the pure domain engine (JVM), Robolectric only
  if needed for Room DAO tests. One runner: `./gradlew testDebugUnitTest`.
- Rationale: native is required (unlock detection); this is the boring,
  documented path and matches the owner's other app, so conventions carry over.

## Architecture

```
domain/   pure Kotlin, no Android imports: model, Schedule expansion,
          ReminderPlanner (task + day -> reminders with stage instants and
          cutoff), StageResolver (reminder + now -> current stage/status),
          TaskDay (day-start arithmetic). Fully unit-tested.
data/     Room entities/DAOs, converters, SettingsStore (DataStore),
          Repository.
engine/   ReminderEngine.reconcile(trigger): materialise reminders for the
          current and previous task day, advance statuses, post/cancel
          notifications via Notifier, schedule the next alarm via AlarmScheduler,
          start/stop WatchService. Every entry point (alarm, unlock, action,
          boot, time change, app open, edit) calls reconcile.
          WatchService, receivers (Alarm, Action, Boot/TimeChange, Watchdog).
ui/       theme (DESIGN.md tokens), today/, tasks/, editor/, settings/, setup/,
          sheet/.
```

Spike lessons applied (HANDOVER §10): debounce USER_PRESENT 2 s; re-post a
non-swipeable notification silently from its delete intent; START_STICKY.

## Milestones

### M1: thin end-to-end slice
- [W] W1 domain model + TaskDay + ReminderPlanner + StageResolver + unit tests
  (spec rules pasted in the brief).
- [W] W2 Room entities, DAOs, converters, Repository, SettingsStore.
- [C] Gradle app module, manifest, theme, navigation shell.
- [C] Engine: reconcile, Notifier (channels quiet/urgent/watch), AlarmScheduler,
  WatchService, ActionReceiver (Done), Boot receiver.
- [C] Task editor (daily schedule, stages with times and styles).
- [C] Today screen: lead band + compact bands + later/done rows; Done in app.

### M2: full behaviour
- [W] W3 extend planner tests: every-N, several-times offsets, one-off, end
  date, pause/archive effects, missed cutoffs (if not done in W1).
- [C] Later, Snooze, swipe/non-swipeable, event history, reminder sheet,
  Skip/Undo/Mark done late, day stepper + date picker, pause/archive/restore/
  delete, validation, unsaved-changes prompt.

### M3: setup, settings, robustness, polish
- [C] Settings (day start, snooze duration, version), setup checklist, Today
  banner, permission-change rescheduling, watchdog alarm, time-change handling.
- [W] W4 debug-only sample-task seeding (exact data from HANDOVER §3.5).
- [W] W5 build.sh (build/deploy/deploy-release), README section in AGENTS.md.
- [C] Dark theme, TalkBack labels, 200% font scale, polish.

## Verification

Emulator `Play_Store_Screenshot_Phone` (API 37, 1080x1920) driven by adb from
the evaluator. Phone test checklist delivered at the end (Q1).
