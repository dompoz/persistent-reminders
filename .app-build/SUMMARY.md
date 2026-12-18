# Persist: build summary (2026-12-15)

## What was built
**Persist** is a native Android reminder app (Kotlin + Jetpack Compose, Room, exact
alarms, and a foreground service that runs only while needed). It re-notifies an
unfinished reminder on every phone unlock.

- **Tasks** can be daily, every N days, several times a day, or one-off, each with an
  optional end date. Tasks can be paused, archived, restored or deleted.
- **Reminder plans** are an ordered list of Quiet, Unlock, and Unlock + repeat stages.
- **Notification actions** are Done, Later (per task), and Snooze (global length).
- **Recorded outcomes**: swipe-away is recorded as "Dismissed, not done", and a task can be
  set so its notification can't be swiped away. Missed and late-done reminders are
  recorded too.
- **Day start** is a single global setting (default 04:00).
- **History**: each reminder has an event history, and Today can step back through
  earlier days.
- **Setup**: a first-run checklist covers the phone settings the app needs, including the
  Sony power-saving exception and Do Not Disturb override. Today shows a banner when a
  needed setting is off.
- **Look**: the owner chose the "Next Sign" design. The most urgent reminder is a large
  sky-blue band, with other active reminders as compact bands that expand on tap. Light
  and dark mode follow the system.
- **Debug build only**: a "Load sample tasks" action adds the nine examples from
  HANDOVER.md.

## How to run it
- `./build.sh test`: runs 59 unit tests.
- `./build.sh deploy [device]`: installs the debug build without wiping data.
- `./build.sh`: builds the debug APK and the release bundle.
- `./build.sh deploy-release`: needs `keystore.properties`.
- **Phone test**: `.app-build/phone-test-checklist.md`.

## Ledger
20/20 features pass on evaluator evidence (`ledger.py status`):
- F1-F6 in M1, round 3.
- F7-F14 in M2, round 2.
- F15-F20 in the final walkthrough, round 1, plus confirmation round 2.

## Assumed (not asked)
See every `[ASSUMED]` tag in `SPEC.md`. The main ones:
- **Statuses**: Pending is split into Upcoming and Active, and Skipped is a separate status.
- **Late completion**: a missed reminder can be marked "Done late", which records the date.
- **Snooze**: when a snooze ends while the screen is on, the reminder pops at once. Snooze
  is not offered on Quiet notifications.
- **Day start changes** apply at once to reminders that aren't finished.
- **Pausing or archiving** a task skips today's open reminder for it.
- **Today's order**: pop-up stages first, then Quiet, then snoozed. Within each group,
  reminders are in time order.
- **Limits**: interval 1-120 min, N between 2 and 30, 2-8 dose times, at most 5 stages,
  names up to 80 characters.
- **Validation** shows when Save is tapped. Save is not disabled.
- **Sony exception**: the app can't check this setting, so you tick it yourself.
- **History** is kept forever.

## Could not be verified here
- **Real-phone behaviour.** Battery management on the Xperia over hours locked, Stamina
  mode, and Sony's power saving can only be checked on the phone. See the phone checklist.
- **Sound.** The emulator has no audio. The evaluator confirmed the right notification
  settings for sound, but nobody heard it. Android 15+ may soften repeated sounds.
- **Do Not Disturb override** on a real phone.
- **Android 10-11 (API 29-30).** The crash that would have happened there is fixed, but
  nothing ran on those versions.
- **Landscape and tablet.** Not targets, so not tested.

## Open findings
None at P0-P2.
- Lint shows 0 errors and 29 warnings: dependency-version notices and safely guarded
  newer-Android constants.
- The design audit scored 15/20; the weakest area is adaptivity (phone-portrait only by
  design).

## Deviations from the process
- **No commits.** AGENTS.md says not to commit unless the owner asks, so checkpoints were
  staged with `git add` instead.
- **The GLM-5.4 second review did not happen.** The zai account had insufficient balance.
  A fresh Gemini 4 Neon instance did the code review instead. That is still a different
  company from the controller (Anthropic), but the same model as the evaluator, so there
  was no third model family. It found 20 issues with proofs; all were fixed and covered by
  regression tests.
- **Pilot check.** `pilot.sh` reported the emulator as missing, but the SDK emulator and
  AVDs were present and used.
- **Platform rules.** The spec was refined twice to match Android's limits: Today's band
  ordering, and validation shown on Save.

## Models and cost (from Crush's session costs)
Total about **US$93 of the US$150 budget**:
- **Controller (Opus 5.5)**: about $63.
- **Gemini 4 Neon** (9 evaluation rounds, spec check, code review): about $30. You haven't
  checked Crush's Gemini figures yet, so this one is unconfirmed.
- **DeepSeek Flash** (4 worker tasks): under $0.10.
- **GLM-5.4**: about $0.01 (pilot only).

Dispatch-by-dispatch record: `.app-build/log.md`.
