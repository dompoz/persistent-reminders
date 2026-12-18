# Final Adversarial Code & Security Review

Reviewed commit/index state (`git diff --cached --stat`) against `SPEC.md`, `AGENTS.md`, and `HANDOVER.md` §10.
Baseline unit tests (`JAVA_HOME=/usr/lib/jvm/java-17-temurin ./gradlew :app:testDebugUnitTest`) passed; Android lint (`:app:lintDebug`) failed with 3 errors and 30 warnings. Throwaway reproduction tests were compiled and run out-of-tree under `/tmp/review-proof` via a Gradle init script without modifying the repository.

## Summary Table

| # | Severity | File:Line | Issue |
|---|---|---|---|
| 1 | P0 | `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:84` | Unconditional `AlarmManager.canScheduleExactAlarms()` crashes with `NoSuchMethodError` on API 29–30 (`minSdk = 29`) and fails `:app:lintDebug` |
| 2 | P0 | `app/src/main/res/xml/backup_rules.xml:3` | Backup/device-transfer rules include `persist.db` without `-wal`/`-shm` while Room uses WAL mode, losing uncheckpointed data on restore |
| 3 | P0 | `app/src/main/java/com/pinktakhyper/persist/engine/WatchService.kt:56` | Start/stop race conditions between `WatchService` and `AndroidPlatform.setWatcher` leave the unlock watcher permanently dead or stuck running |
| 4 | P1 | `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:140` | `popQueue` is not cleared on silent updates (`pop = false`) and races unsynchronized with `cancel()`/`lastPopAt`, popping stale notifications for snoozed/edited/cancelled reminders |
| 5 | P1 | `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:152` | Plan/schedule edits violate SPEC R6 (immediate pop-up on edit, Active `TIMES_PER_DAY` doses overwritten, new doses dropped after Done) and leak ghost notifications when stages move to the future |
| 6 | P1 | `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:112` | `materialise` only refreshes `today - 1` and `today`, so westward timezone shifts fire tomorrow's reminders today (SPEC B2) and forward `dayStart` shifts leave open reminders stale (SPEC R7) |
| 7 | P1 | `app/src/main/java/com/pinktakhyper/persist/domain/Planner.kt:34` | Changing `dayStart` across an existing task's stage times yields unsorted `stageStarts`, causing `nextWake` to skip earlier alarms and making stage 0 unreachable |
| 8 | P1 | `app/src/main/java/com/pinktakhyper/persist/domain/TaskDay.kt:16` | DST fall-back with `dayStart` in the repeated hour moves `TaskDay.of` backwards and computes a past `nextWake`, triggering a 1-second exact-alarm storm |
| 9 | P1 | `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:95` | Without `SCHEDULE_EXACT_ALARM` (or battery exemption), Android 12+ blocks `WatchService` start from both wake and watchdog `setAndAllowWhileIdle` alarms, breaking SPEC B3/B4 |
| 10 | P2 | `app/src/main/java/com/pinktakhyper/persist/engine/WatchService.kt:69` | `ACTION_SCREEN_ON` is not registered, so waking within the keyguard lock delay (or Smart Lock / no lock) kills the `UNLOCK_INTERVAL` repeat timer until watchdog |
| 11 | P2 | `app/src/main/AndroidManifest.xml:43` | Exported `SystemReceiver` ignores `intent.action` validation, allowing third-party apps to spoof broadcasts and trigger `reconcile(Trigger.BOOT)` |
| 12 | P2 | `app/src/main/java/com/pinktakhyper/persist/domain/Validation.kt:44` | `BadInterval` is validated on `QUIET`/`UNLOCK` stages whose interval input is hidden in `EditorScreen`, blocking Save with an unfixable error |
| 13 | P2 | `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:65` | `endSnooze()` double-pops when a stage advanced during snooze, pops reminders past cutoff, and uses stale `lastSnoozeMinutes` after process restart |
| 14 | P2 | `app/src/main/java/com/pinktakhyper/persist/ui/editor/EditorViewModel.kt:28` | New-task editor sets `_loaded = true` while `init` suspends on DataStore, clobbering early user input when `init` completes |
| 15 | P2 | `app/src/main/java/com/pinktakhyper/persist/engine/WatchService.kt:64` | Swallowed `Exception` in `ServiceCompat.startForeground` kills `WatchService` with zero logging |
| 16 | P3 | `app/src/main/java/com/pinktakhyper/persist/engine/Receivers.kt:27` | `actionIntent` request-code hash collides for `ACTION_LATER` and `ACTION_SNOOZE` (both `mod 8 == 5`) |
| 17 | P3 | `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:89` | `undo()` on a `SKIPPED` reminder of a paused/archived task immediately re-skips it and appends duplicate `UNDONE`/`SKIPPED` events |
| 18 | P3 | `app/src/main/java/com/pinktakhyper/persist/MainActivity.kt:20` | `onCreate` re-reads `EXTRA_REMINDER` on configuration changes, re-opening a dismissed `ReminderSheet` on rotation |
| 19 | P3 | `app/src/debug/java/com/pinktakhyper/persist/debug/SampleTasks.kt:21` | `SampleTasks.load` uses `LocalDate.now()` instead of `TaskDay.of(...)`, scheduling all 9 sample tasks for tomorrow when loaded between `00:00` and `dayStart` |
| 20 | P3 | `app/src/test/java/com/pinktakhyper/persist/engine/ReminderEngineTest.kt:1` | Missing unit tests for edit/dayStart/timezone/DST/`endSnooze`/`AndroidPlatform`/`WatchService`/`Receivers`/backup, and `ValidationTest` encodes the `BadInterval`-on-`UNLOCK` bug |

---

## Findings

### 1. [P0] Unconditional `AlarmManager.canScheduleExactAlarms()` crashes on API 29–30 (`minSdk = 29`)

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:84`, `:92`, `:108` (`app/build.gradle.kts:30`)
- **Defect:** `app/build.gradle.kts:30` sets `minSdk = 29` (Android 10), and `SetupChecks.kt:37` guards `canScheduleExactAlarms()` with `Build.VERSION.SDK_INT < 31`. However, `AndroidPlatform.canScheduleExact()`, `scheduleWake()`, and `setWatchdog()` call `alarms.canScheduleExactAlarms()` unconditionally without an API 31 guard. `AlarmManager.canScheduleExactAlarms()` was introduced in API 31 (Android 12).
- **Concrete scenario:** Install and launch the app on any Android 10 (API 29) or Android 11 (API 30) device. `MainActivity.onResume()` triggers `engine.reconcile(Trigger.APP)` -> `platform.scheduleWake(...)` -> `alarms.canScheduleExactAlarms()`, throwing `java.lang.NoSuchMethodError` on the first frame and crashing the process.
- **Proof:**
  1. Command: `JAVA_HOME=/usr/lib/jvm/java-17-temurin ./gradlew :app:lintDebug` fails with 3 `[NewApi]` errors at `AndroidPlatform.kt:84`, `:92`, `:108`:
     `Error: Call requires API level 31 (current min is 29): android.app.AlarmManager#canScheduleExactAlarms [NewApi]`
  2. Robolectric test `@Config(sdk = [29])` calling `AndroidPlatform(context).canScheduleExact()` (`ReviewApi29ProofTest.proof_01_api29_canScheduleExactAlarms_throwsNoSuchMethodError`) failed with:
     `java.lang.NoSuchMethodError: 'boolean android.app.AlarmManager.canScheduleExactAlarms()'`
- **Fix:** Guard `canScheduleExact()` with `Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()` and call `canScheduleExact()` from `scheduleWake()` and `setWatchdog()`.

---

### 2. [P0] Backup and device-transfer rules exclude Room WAL files, causing silent data loss on restore

- **Location:** `app/src/main/res/xml/backup_rules.xml:3`, `app/src/main/res/xml/data_extraction_rules.xml:4`, `:8`, `app/src/main/java/com/pinktakhyper/persist/data/PersistDatabase.kt:16`
- **Defect:** `PersistDatabase.build(context)` uses Room's default `JournalMode.AUTOMATIC`, which enables SQLite Write-Ahead Logging (`WAL`) on API 29+. Committed writes accumulate in `persist.db-wal` until a checkpoint occurs. Both `backup_rules.xml` and `data_extraction_rules.xml` specify `<include domain="database" path="persist.db" />`, which backs up only `persist.db` and omits `persist.db-wal` and `persist.db-shm`. Because Android Auto Backup force-stops the app without cleanly checkpointing SQLite WAL, all uncheckpointed tasks, reminders, and event history are excluded from backup and lost on restore (violating SPEC B6).
- **Concrete scenario:** User creates tasks and logs reminder history on their phone; writes live in `persist.db-wal`. Android runs Auto Backup or device-to-device transfer, copying only `persist.db`. On restore to a new phone, the restored database is empty or missing all recent data.
- **Proof:** Robolectric test (`WalCheckTest.checkWalFiles`) opened `PersistDatabase.build(context)`, inserted a task, inspected `databases/`, copied only `persist.db` to a restored path, and reopened it via Room:
  `AssertionError: path=.../databases/persist.db files=[persist.db-shm=32768, persist.db-wal=65952, persist.db=4096] liveCount=1 restoredCount=0 expected:<1> but was:<0>`
- **Fix:** Either switch `PersistDatabase.build` to `.setJournalMode(RoomDatabase.JournalMode.TRUNCATE)` (so all committed data lives in `persist.db`) or include the entire database directory (`<include domain="database" path="." />`) so `-wal`/`-shm` are backed up together while the process is stopped.

---

### 3. [P0] Start/stop race conditions in `WatchService` lifecycle leave the unlock watcher dead or stuck running

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/WatchService.kt:56-100`, `:132-151`, `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:118-135`
- **Defect:** `AndroidPlatform.setWatcher()` coordinates with `WatchService` using unsynchronized `@Volatile` static fields (`WatchService.instance`, `WatchService.pending`) and asynchronous main-looper posts (`stop()`, `update()`) plus asynchronous `ContextCompat.startForegroundService()`. Two deterministic races occur when two `reconcile()` calls run back-to-back (e.g., user marks a reminder Done right as another urgent stage starts or immediately taps Undo):
  1. **Stop -> Start race (watcher permanently dead):** `setWatcher(needed = false)` calls `running.stop()`, posting `stopForeground` + `stopSelf()` to `WatchService.handler`. Until `onDestroy()` actually executes, `WatchService.instance` remains non-null. A subsequent `setWatcher(needed = true)` sees `running != null`, calls `running.update(...)` (queued behind `stop()`), and returns **without calling `startForegroundService()`**. When `stop()` runs, `stopSelf()` destroys the service and `onDestroy()` cancels pending callbacks. No `WatchService` is running despite an active Unlock reminder; all `ACTION_USER_PRESENT` unlocks and interval ticks are missed until the 15-minute watchdog.
  2. **Start -> Stop race (watcher stuck running):** `setWatcher(needed = true)` writes `WatchService.pending = State(1, ...)` and calls `startForegroundService()`. Before `WatchService.onCreate()` executes, `setWatcher(needed = false)` sees `WatchService.instance == null` and returns early without clearing `pending` or cancelling startup. `onCreate()` then runs, reads stale `pending`, and runs the foreground service with `"Watching for unlock"` indefinitely while 0 reminders need it (violating SPEC B1).
- **Proof:**
  1. Robolectric `ReviewProofTest.proof_02_watchService_stopThenStartRace_leavesWatcherDead` paused the main looper, called `setWatcher(false)` then `setWatcher(true)`, idled the main looper, and failed:
     `AssertionError: WatchService was stopped by self even though last setWatcher(needed=true)`
  2. Robolectric `ReviewProofTest.proof_03_watchService_startThenStopRace_leavesWatcherStuckRunning` paused the main looper, called `setWatcher(true)` then `setWatcher(false)`, delivered `onCreate`/`onStartCommand`, and failed:
     `AssertionError: WatchService should have stopped because needed=false`
- **Fix:** Maintain a single synchronized desired state (e.g. `desiredNeeded`, `desiredState`) owned by `WatchService`, drive transitions via `startForegroundService` / `Intent` commands handled in `onStartCommand` (always calling `startForeground` before checking `!desiredNeeded -> stopSelf()`), and never skip `startForegroundService` based on a stale `instance` reference when a stop has been requested.

---

### 4. [P1] `AndroidPlatform.popQueue` is not cleared on silent updates and races unsynchronized with `cancel()`/`lastPopAt`

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:61-74`, `:140-164`, `:219-223`
- **Defect:**
  1. **Stale queued pop overwrites snoozed/edited notification (deterministic):** `AndroidPlatform.show(notice, pop = false)` (lines 141–143) posts silently and returns immediately without removing `notice.reminderId` from `popQueue`. When a reminder is snoozed (or edited) within `POP_SPACING_MS` (5.5 s) of being queued, `ReminderEngine` calls `show(snoozedNotice, pop = false)` (never `cancel()`). When `drain` fires on the main thread, `stillShown` is true (same `(NOTIFICATION_TAG, id)`), so `drain` calls `post(staleUnsnoozedNotice, alert = true)`, loudly popping the snoozed reminder and overwriting `"Snoozed until HH:MM"` with the old un-snoozed notice and Snooze button.
  2. **Unsynchronized `lastPopAt` and `drain`/`cancel` race (UNPROVEN under live thread contention; verified by code inspection):** `lastPopAt` (line 62) is a plain `Long` read/written across coroutine worker threads (`show()`) and the main thread (`drain.run()`) outside `synchronized(popQueue)`. Furthermore, `drain.run()` checks `stillShown` (line 66) and calls `post(next, alert = true)` (line 68) without holding any lock shared with `cancel()` (lines 219–223), so if `cancel()` runs between lines 66 and 68 (e.g., user taps Done or cutoff fires), `drain` re-posts a zombie heads-up notification for a completed/missed reminder.
- **Concrete scenario:** Two reminders (Lexapro, Finasteride) unlock-pop together at 12:00:00. Lexapro pops immediately; Finasteride is queued in `popQueue` for 12:00:05.5 and shown silently in the shade. At 12:00:02, the user taps Snooze on Finasteride; the shade updates to `"Snoozed until 13:00"`. At 12:00:05.5, `drain` fires and loudly pops Finasteride with `"Pops on every unlock since 12:00"` and a Snooze button.
- **Proof:** Robolectric `ReviewProofTest.proof_04_popQueue_snoozeWhileQueued_popsStaleUnsnoozedNotification` reproduced this deterministically:
  `ComparisonFailure: Snoozed notification was overwritten by stale queued pop! expected:<[Snoozed until 13]:00> but was:<[Pops on every unlock since 12]:00>`
- **Fix:** Remove `notice.reminderId` from `popQueue` in `show(notice, pop = false)` as well; guard `popQueue`, `lastPopAt`, `posted`, `post()`, and `cancel()` under a single lock (or serialize all platform notification operations on one dispatcher/handler) and track cancelled IDs/generations so `drain` cannot resurrect a cancelled or superseded notice.

---

### 5. [P1] Plan and schedule edits violate SPEC R6, corrupt/drop `TIMES_PER_DAY` doses, and leak ghost notifications

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:140`, `:152-168`, `:235-247`
- **Defect:** `reconcileLocked(Trigger.EDIT)` and `materialise()` have three coupled defects on task edits:
  1. **Immediate pop-up on edit (SPEC R6 violation — "An edit does not cause an immediate pop-up"):**
     - Editing an active `QUIET` stage to `UNLOCK_INTERVAL` while unlocked hits lines 164–167: `r.lastPopAt` is `null` (`0L`), so `due = 1970-01-01T00:05:00Z <= now`, setting `pop = true` immediately on `Trigger.EDIT`.
     - Editing a later `UNLOCK`/`UNLOCK_INTERVAL` stage earlier than `now` (e.g., moving `15:00 Unlock` to `12:00 Unlock` at `13:00`) leaves `announcedStage < idx`, hitting line 155 (`pop = true`) immediately on `Trigger.EDIT`.
  2. **Ghost notification never cancelled when stage moves to the future:** If an edit moves an active reminder's first stage later than `now` (making it Upcoming again, `idx = -1`), line 140 (`if (idx < 0) continue`) skips `platform.cancel(r.id)`. The old notification remains stuck in the shade.
  3. **Schedule edits on `TIMES_PER_DAY` overwrite Active reminders and silently drop new doses:** `ReminderEntity` is keyed by `(taskId, day, occurrenceIndex)` (the 0-based sorted position of `doseTimes`), and `materialise()` (lines 235–247) overwrites any `OPEN` reminder regardless of whether it has already started (violating SPEC R6: "Editing the schedule affects only reminders still Upcoming"). Worse, if dose 0 (`10:00`) was already marked `DONE` and the user edits doses `10:00, 16:00` -> `14:00, 20:00`, the new `14:00` dose maps to `occurrenceIndex = 0`, collides with the `DONE` row in `byKey`, and is **silently never created** (missed dose). Adding an earlier dose (`08:00, 10:00, 16:00`) shifts `10:00` into `occurrenceIndex = 1`, overwriting the open `16:00` row and re-alerting an already-taken dose.
- **Proof:** Five Robolectric tests in `ReviewProofTest` failed against expected SPEC R6 behavior:
  - `proof_09a_editPlan_quietToUnlockInterval_popsImmediately_violatesR6`: `expected:<0> but was:<1>`
  - `proof_09b_editPlan_moveUnlockEarlier_popsImmediately_violatesR6`: `expected:<0> but was:<1>`
  - `proof_10_editPlanMovesStageToFuture_leavesGhostNotification`: `AssertionError: Ghost notification was NOT cancelled when edit moved active reminder back to Upcoming!`
  - `proof_11a_editTimesPerDaySchedule_corruptsActiveReminder_violatesR6`: `expected:<2026-05-01T00:00:00Z> but was:<2026-05-01T04:00:00Z>`
  - `proof_11b_editTimesPerDaySchedule_afterDone_silentlyDropsNewDose`: `AssertionError: 14:00 dose was silently dropped because occurrenceIndex=0 was already DONE! Open=[2026-05-01T10:00:00Z]`
- **Fix:**
  - When `trigger == Trigger.EDIT`, suppress `pop` (and initialize `lastPopAt = now` if entering `UNLOCK_INTERVAL` silently so the next interval counts forward from the edit rather than firing immediately). Also execute `Repository.save()` under the engine mutex so concurrent triggers cannot observe a half-applied edit as a non-`EDIT` trigger.
  - At `ReminderEngine.kt:140`, if `idx < 0` and `r.id in visible`, call `platform.cancel(r.id)`.
  - For `TIMES_PER_DAY`, key occurrences by dose clock-time (e.g. minutes-since-midnight instead of sorted list index) and only update/replace reminders whose `firstStage > now` on schedule edits (keeping already-started reminders intact and updating only their stage offsets/plan).

---

### 6. [P1] `materialise` skips open reminders on `day > today`, breaking westward timezone changes and forward `dayStart` shifts

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:112-113`, `:207-262`
- **Defect:** `reconcileLocked()` only calls `materialise()` for `today.minusDays(1)` and `today`, yet line 122 processes **all** `db.reminders().open()` rows across all days. Any open reminder whose `day > today` is never recomputed for the new timezone or `dayStart`, while its stale UTC timestamps are actively evaluated against `now`.
- **Concrete scenarios:**
  1. **Westward timezone change (SPEC B2):** User in `Asia/Tokyo` (UTC+9) at 2026-05-02 08:00 JST (`2026-05-01T23:00Z`) gets a `May 2` reminder with Tokyo instants (`00:00Z` Quiet, `03:00Z` Unlock). User flies to `America/Los_Angeles` (UTC-7); at `2026-05-02T03:05Z` (2026-05-01 20:05 PDT), `TIMEZONE_CHANGED` runs `reconcile(Trigger.BOOT)`. `today` is `May 1`, so `materialise` runs only for `Apr 30` and `May 1`. The open `May 2` reminder retains its Tokyo timestamps and **pops on May 1 evening** (16 hours early).
  2. **Forward `dayStart` change (SPEC R7):** With `dayStart = 04:00`, at `May 2 05:00` (`today = May 2`), a day-start reminder is created for `May 2` (`04:00`, cutoff `May 3 04:00`). At `05:30`, the user changes `dayStart` to `06:00`. `today` becomes `May 1`, so `materialise` skips `May 2`, leaving the open `May 2` reminder on the old `04:00` start and `04:00` cutoff.
- **Proof:**
  - `ReviewProofTest.proof_05_westwardTimezoneChange_firesTomorrowsReminderToday`:
    `AssertionError: Tomorrow's (May 2) reminder popped on May 1 evening after westward timezone change! expected:<0> but was:<1>`
  - `ReviewProofTest.proof_06_dayStartMovedForward_doesNotUpdateOpenFutureDayReminder`:
    `AssertionError: May 2 open reminder was NOT updated when dayStart changed from 04:00 to 06:00 expected:<2026-05-01T20:00:00Z> but was:<2026-05-01T18:00:00Z>`
- **Fix:** Collect the union of `{today.minusDays(1), today}` plus all distinct `LocalDate.ofEpochDay(r.day)` from `db.reminders().open()`, and run `materialise()` (and cutoff/snooze clamping) for every day in that set.

---

### 7. [P1] Changing `dayStart` across an existing task's stage times yields unsorted `stageStarts` and skips wake alarms

- **Location:** `app/src/main/java/com/pinktakhyper/persist/domain/Planner.kt:34-41`, `:49-55`, `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:139`
- **Defect:** Stage order is validated in `EditorValidation` against `dayStart` at save time, not when `dayStart` later changes in Settings. If the user changes `dayStart` so that it falls between two stage clock times of an existing task (e.g., task has Stage 0 `05:00` Quiet and Stage 1 `07:00` Unlock under `dayStart = 04:00`, and user changes `dayStart` to `06:00`; or `23:00` + `01:00` when `dayStart` changes `04:00 -> 00:00`), `TaskDay.clockOn` places `05:00` on `day + 1` and `07:00` on `day`. `stageStarts` becomes `[May 2 05:00, May 1 07:00]` (out of chronological order).
  - `ReminderEngine.kt:139` calls `starts.firstOrNull { it.isAfter(now) }` assuming sorted order. At `May 1 06:30`, `starts[0]` (`May 2 05:00`) is `> now`, so `nextWake` picks `May 2 05:00` and **completely misses the `May 1 07:00` Unlock alarm**.
  - `Planner.currentStageIndex` (lines 49–55) iterates in index order and overwrites `current` whenever `!stageStarts[index].isAfter(now)`. At `May 2 05:00`, index 0 matches (`current = 0`), then index 1 (`May 1 07:00 <= now`) overwrites `current = 1`, making Stage 0 permanently unreachable.
- **Proof:** `ReviewProofTest.proof_08_dayStartChangeAcrossStages_skipsWakeAlarm`:
  `AssertionError: nextWake skipped 07:00 Unlock stage because stageStarts became unsorted after dayStart change! expected:<2026-04-30T21:00:00Z> but was:<2026-05-01T19:00:00Z>`
- **Fix:** In `ReminderEngine.kt:139`, use `starts.filter { it.isAfter(now) }.minOrNull()` instead of `firstOrNull`. In `Planner.plan()`, enforce monotonic stage instants (either placing any stage earlier than the previous stage on the next day / clamping, or sorting/flagging affected tasks when `dayStart` changes) and compute `currentStageIndex` by latest `stageStart <= now` rather than highest list index.

---

### 8. [P1] DST fall-back with `dayStart` in the repeated hour moves `TaskDay.of` backwards and causes a 1-second alarm storm

- **Location:** `app/src/main/java/com/pinktakhyper/persist/domain/TaskDay.kt:16-20`, `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:119`, `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:90`
- **Defect:** `TaskDay.startOf(day, dayStart, zone)` uses `day.atTime(dayStart).atZone(zone).toInstant()`, which picks the **earlier** UTC offset during a DST fall-back overlap. `TaskDay.of(instant, dayStart, zone)` compares only wall-clock `local.toLocalTime().isBefore(dayStart)`. When `dayStart` lies inside the repeated hour (e.g. `02:30` in `Australia/Sydney`, where 2026-04-05 repeats `02:00..02:59`; or `01:30` in US/EU zones):
  1. At `02:35 AEDT` (first pass), `TaskDay.of` returns `2026-04-05`.
  2. Thirty minutes later at `02:05 AEST` (second pass, strictly later in time), `local.toLocalTime()` is `02:05 < 02:30`, so `TaskDay.of` jumps **backwards** to `2026-04-04`.
  3. `ReminderEngine.kt:119` sets `nextWake = TaskDay.startOf(today.plusDays(1), dayStart, zone)` = `2026-04-05 02:30 AEDT` — **35 minutes in the past**.
  4. `AndroidPlatform.scheduleWake` clamps `ms = maxOf(at.toEpochMilli(), System.currentTimeMillis() + 1000)`, scheduling an exact `RTC_WAKEUP` alarm 1 second later. Each firing recomputes the same past `nextWake` and reschedules `+1 s` for the entire remaining overlap (~1,500 consecutive exact alarms in 25 minutes).
- **Proof:** `ReviewProofTest.proof_07_dstFallback_dayStartInOverlap_causesBackwardTaskDayAndPastWake`:
  `AssertionError: TaskDay went backwards (2026-04-05 -> 2026-04-04) and nextWake (2026-04-04T15:30:00Z) is <= now (2026-04-04T16:05:00Z), causing 1s alarm storm!`
- **Fix:** Define `TaskDay.of` in terms of `TaskDay.startOf` so the invariant `instant >= startOf(d) <=> of(instant) >= d` always holds (compare `instant` against `startOf(localDate, dayStart, zone)` instead of comparing `LocalTime`), and ensure `nextWake` in `ReminderEngine` is strictly after `now`.

---

### 9. [P1] Without `SCHEDULE_EXACT_ALARM` (and battery exemption), Android 12+ blocks `WatchService` on both wake and watchdog alarms (SPEC B3/B4)

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/AndroidPlatform.kt:95`, `:111`, `:130-134`
- **Defect:** When `canScheduleExactAlarms()` is false, both `scheduleWake()` (line 95) and `setWatchdog()` (line 111) fall back to inexact `alarms.setAndAllowWhileIdle()`. On Android 12+ (API 31+, `targetSdk = 36`), only **exact** alarms grant a background foreground-service start exemption (`HANDOVER.md` §4.3); inexact alarms (`setAndAllowWhileIdle`) do **not**, nor do `TIME_SET` / `TIMEZONE_CHANGED` broadcasts in `SystemReceiver`. When a task transitions from Quiet to Unlock while the phone is locked and battery optimization has not been exempted, `ContextCompat.startForegroundService(WatchService)` throws `ForegroundServiceStartNotAllowedException`. `AndroidPlatform.kt:131-134` catches and swallows it with the comment `"the watchdog or next exempt entry point retries"`, but the watchdog also fires via `setAndAllowWhileIdle()` and fails the same way. `WatchService` never starts, `ACTION_USER_PRESENT` is never received, and unlock pop-ups completely fail — contradicting SPEC B3 ("If precise alarms are not allowed, stage starts may be late (up to about an hour); the app still works").
- **Verification status:** **UNPROVEN** on live Android 12+ AMS (adb prohibited by review rules); verified by code inspection against Android 12+ FGS background-start exemption rules and `HANDOVER.md` §4.3.
- **Concrete scenario:** User skips "Allow precise alarms" and "Don't optimise battery" during setup (both optional/recommended per SPEC 3.3). Lexapro transitions from Quiet to Unlock at 12:00 while locked. Inexact wake alarm fires at 12:20 -> `startForegroundService` throws `ForegroundServiceStartNotAllowedException` -> swallowed. Watchdog fires every 15 min via inexact alarm -> throws again. User unlocks at 15:00 -> no pop-up.
- **Fix:** Surface a clear warning on the Today banner/setup when both exact alarms and battery exemption are off (explaining unlock pop-ups require at least one of them on Android 12+), and on `ForegroundServiceStartNotAllowedException` still post a high-importance notification / fallback alert when the stage transitions rather than silently losing the unlock watcher with no user feedback.

---

### 10. [P2] `WatchService` ignores `ACTION_SCREEN_ON`, killing the `UNLOCK_INTERVAL` timer on quick screen wake / Smart Lock

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/WatchService.kt:36-52`, `:69-72`
- **Defect:** `WatchService.screenReceiver` registers only `ACTION_USER_PRESENT` and `ACTION_SCREEN_OFF`. When the screen times out (`ACTION_SCREEN_OFF`), `WatchService` cancels `tick` and calls `reconcile(Trigger.SCREEN_OFF)`, setting `nextTick = null`. On Android, screen timeout has a default 5-second lock delay before the keyguard engages (and Smart Lock / Extend Unlock / no-PIN lock never engages keyguard). If the user wakes the screen before keyguard locks, Android broadcasts `ACTION_SCREEN_ON` and **never** broadcasts `ACTION_USER_PRESENT`. Because `WatchService` ignores `ACTION_SCREEN_ON`, `tick` is never rescheduled while the screen stays on and unlocked, halting `UNLOCK_INTERVAL` repeats until the 15-minute watchdog or a full lock/unlock cycle.
- **Verification status:** Code path verified (`WatchService.kt:69-72` omits `ACTION_SCREEN_ON`); live keyguard-delay timing **UNPROVEN** without adb.
- **Fix:** Register `Intent.ACTION_SCREEN_ON` in `WatchService.screenReceiver`; on `ACTION_SCREEN_ON`, if `!keyguardManager.isKeyguardLocked`, reconcile to re-arm `nextTick` (debounced with `ACTION_USER_PRESENT`).

---

### 11. [P2] Exported `SystemReceiver` does not validate `intent.action` (Intent spoofing)

- **Location:** `app/src/main/AndroidManifest.xml:43-51`, `app/src/main/java/com/pinktakhyper/persist/engine/Receivers.kt:69-73`
- **Defect:** `SystemReceiver` is declared `android:exported="true"` with no permission and handles only protected system broadcasts (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`), yet `onReceive()` unconditionally runs `app.engine.reconcile(Trigger.BOOT)` without checking `intent.action`. Any third-party app on the device can send explicit broadcasts with arbitrary or null actions to `com.pinktakhyper.persist/.engine.SystemReceiver` to repeatedly wake the process, query Room, rewrite alarms, and attempt FGS starts.
- **Proof:**
  1. `:app:lintDebug` flags `Receivers.kt:70` with `[UnsafeProtectedBroadcastReceiver]`.
  2. `ReviewExtraProofTest.proof_15_systemReceiver_executesOnSpoofedAction` sent `Intent(context, SystemReceiver::class.java).setAction("com.attacker.SPOOF")` and executed `runAsync` / `reconcile(Trigger.BOOT)` without rejection.
- **Fix:** Return immediately in `SystemReceiver.onReceive` unless `intent.action` is in the exact set of 5 expected protected actions (Android enforces that non-system apps cannot send protected broadcast actions).

---

### 12. [P2] `BadInterval` is validated on `QUIET`/`UNLOCK` stages where the interval field is hidden

- **Location:** `app/src/main/java/com/pinktakhyper/persist/domain/Validation.kt:44`, `app/src/main/java/com/pinktakhyper/persist/ui/editor/EditorScreen.kt:496-510`
- **Defect:** `Validation.validateStages()` checks `if (stage.intervalMinutes !in 1..120)` unconditionally for all `StageStyle`s, even though `EditorScreen.kt:496` only renders the `"Repeat every"` `NumberField` when `stage.style == StageStyle.UNLOCK_INTERVAL`.
- **Concrete scenario:** User adds a stage as `Repeat`, clears `"Repeat every"` (so `NumberField` reports `0`) or types `200`, then changes the segmented control to `Quiet` or `Unlock`. The interval field disappears. Tapping Save fails with `"Stage 1: repeat every 1 to 120 minutes"` and no input control exists to fix it unless the user switches back to `Repeat`.
- **Proof:** `ReviewProofTest.proof_13_validation_badIntervalBlocksHiddenQuietStage`:
  `AssertionError: Hidden intervalMinutes=0 blocked saving a QUIET stage: EditorErrors(..., stages={0=Stage 1: repeat every 1 to 120 minutes}, plan=null)`
- **Fix:** Guard `Validation.kt:44` with `if (stage.style == StageStyle.UNLOCK_INTERVAL && stage.intervalMinutes !in 1..120)`.

---

### 13. [P2] `endSnooze()` double-pops when a stage advanced during snooze, pops past cutoff, and uses stale `lastSnoozeMinutes`

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:65-69`, `:98-102`, `:195-205`, `:270`, `:286`
- **Defect:** `endSnooze()` calls `popIfUnlocked(r.id, now)` directly inside `act()`, and `act()` immediately runs `reconcileLocked(Trigger.ACTION)`:
  1. If a new stage started while snoozed and the alarm had not yet updated `announcedStage`, `popIfUnlocked` pops once and logs `POPPED`, then `reconcileLocked` sees `idx > r.announcedStage` and pops a **second time** (`POPPED` count = 2 for one tap).
  2. `popIfUnlocked` does not check `now.toEpochMilli() >= r.cutoff`, so tapping End snooze after cutoff (if the alarm was delayed) pops a heads-up notification and logs `POPPED` immediately before `reconcileLocked` marks the reminder `MISSED` and cancels it.
  3. Both `endSnooze` (`popIfUnlocked`) and `swiped` (`nonSwipeable`) call `notice()` before `reconcileLocked` refreshes `lastSnoozeMinutes` from `settings()`, so after a process restart they render the hardcoded default `"Snooze 1 h"` (`60`) even if the user configured 15/30/120 min.
- **Proof:**
  - `ReviewProofTest.proof_12a_endSnooze_doublePopsWhenStageAdvancedDuringSnooze`: `expected:<1> but was:<2>`
  - `ReviewProofTest.proof_12b_endSnooze_popsAfterCutoffBeforeMarkingMissed`: `expected:<0> but was:<1>`
- **Fix:** Remove `popIfUnlocked` and let `reconcileLocked` perform the single pop (e.g., via a `Trigger.SNOOZE_ENDED` or passing the target reminder ID into `reconcileLocked`) after cutoff, stage advancement, and `settings()` have been evaluated.

---

### 14. [P2] `EditorViewModel` exposes `_loaded = true` for new tasks before `init` completes, clobbering early user input

- **Location:** `app/src/main/java/com/pinktakhyper/persist/ui/editor/EditorViewModel.kt:28`, `:37-49`
- **Defect:** `_loaded` is initialized to `isNew` (`true` for new tasks), so `EditorScreen` immediately renders editable fields while `init` suspends on `app.settings.current()` (DataStore disk I/O). When `init` resumes, `_state.value = initial` unconditionally replaces the entire state, discarding any text or schedule choices the user already entered.
- **Verification status:** **UNPROVEN** in a runtime UI test; verified by code inspection.
- **Concrete scenario:** On cold start, user taps "Add task" and immediately starts typing the task name before DataStore finishes its first read. When `app.settings.current()` returns, the name field resets to blank.
- **Fix:** Initialize `_loaded = MutableStateFlow(false)` for both new and existing tasks, or only update `startDate` in `init` when `isNew` and `_state.value == original`.

---

### 15. [P2] Swallowed `Exception` in `WatchService.startForeground` kills the service silently

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/WatchService.kt:62-68`
- **Defect:** The `catch (e: Exception)` block around `ServiceCompat.startForeground(...)` resets `instance = null` and calls `stopSelf()` with **no `Log.e`/`Log.w`** and no state update. Any foreground-service start failure (e.g., `ForegroundServiceStartNotAllowedException`, `SecurityException`, OEM restriction on Xperia) disappears completely from logcat, making field failures impossible to diagnose.
- **Verification status:** Verified by code inspection.
- **Fix:** Log the exception with stack trace (`Log.e(TAG, "WatchService.startForeground failed", e)`) before `stopSelf()`.

---

### 16. [P3] `Receivers.actionIntent` request-code hash collides for `ACTION_LATER` and `ACTION_SNOOZE`

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/Receivers.kt:26-33`
- **Defect:** `val code = (reminderId * 8 + action.hashCode().mod(8)).toInt()` produces the exact same `requestCode` (`reminderId * 8 + 5`) for both `ACTION_LATER` (`hash = 1789377269`, `mod 8 = 5`) and `ACTION_SNOOZE` (`hash = -151608707`, `mod 8 = 5`). Android currently avoids overwriting one with the other only because `PendingIntent` keys on `(requestCode, Intent.filterEquals)` and the two intents carry distinct `action` strings, but the request-code scheme is broken and fragile.
- **Proof:** `ReviewProofTest.proof_16_actionIntent_requestCodeCollisionBetweenLaterAndSnooze`:
  `AssertionError: ACTION_LATER and ACTION_SNOOZE collide on requestCode=13!. Actual: 13` (also verified `piLater != piSnooze` in `proof_15` due to `filterEquals`).
- **Fix:** Assign explicit fixed offsets (`when (action) { ACTION_DONE -> 0; ACTION_LATER -> 1; ACTION_SNOOZE -> 2; ACTION_DELETED -> 3; else -> 4 }`).

---

### 17. [P3] `undo()` on a `SKIPPED` reminder of a paused/archived task immediately re-skips it and pollutes history

- **Location:** `app/src/main/java/com/pinktakhyper/persist/engine/ReminderEngine.kt:89-96`, `:126-130`, `app/src/main/java/com/pinktakhyper/persist/ui/today/ReminderSheet.kt:117`
- **Defect:** `ReminderSheet` displays an `Undo` button for any `SKIPPED` reminder regardless of `task.state`. Tapping `Undo` when the task is `PAUSED` or `ARCHIVED` writes `OPEN` + `EventType.UNDONE`, then `reconcileLocked` immediately sees `task.state != TaskState.ACTIVE`, flips it back to `SKIPPED`, and inserts a duplicate `EventType.SKIPPED` event.
- **Proof:** `ReviewExtraProofTest.proof_18_undoOnPausedTask_immediatelyReSkipsAndPollutesHistory`:
  `AssertionError: Undo on paused task polluted history with UNDONE + duplicate SKIPPED! expected:<1> but was:<2>`
- **Fix:** Disable/hide `Undo` for `SKIPPED` reminders when `task.state != TaskState.ACTIVE` (or reject `undo` in `ReminderEngine` when `task.state != TaskState.ACTIVE`).

---

### 18. [P3] `MainActivity` re-opens a dismissed notification `ReminderSheet` on configuration changes

- **Location:** `app/src/main/java/com/pinktakhyper/persist/MainActivity.kt:17-20`, `:44-47`
- **Defect:** `onCreate()` unconditionally calls `handle(intent)` even when `savedInstanceState != null`, and `handle()` never clears `EXTRA_REMINDER` from `intent`. After tapping a notification to open a reminder sheet and dismissing it, rotating the device (or changing dark mode/font scale) recreates `MainActivity` with the original `intent` and re-opens the sheet.
- **Verification status:** **UNPROVEN** in runtime UI test; verified by code inspection.
- **Fix:** Only call `handle(intent)` in `onCreate` when `savedInstanceState == null` (or remove `EXTRA_REMINDER` from `intent` in `handle()`).

---

### 19. [P3] `SampleTasks.load` uses `LocalDate.now()` instead of `TaskDay.of(...)`

- **Location:** `app/src/debug/java/com/pinktakhyper/persist/debug/SampleTasks.kt:21`
- **Defect:** `SampleTasks.load()` calls `build(LocalDate.now())` instead of computing the current task day via `TaskDay.of(Instant.now(), app.settings.current().dayStart, ZoneId.systemDefault())`. Between `00:00` and `dayStart` (e.g., `02:00` with default `04:00` day start), `LocalDate.now()` is one day ahead of the current task day, so all 9 sample tasks get `startDate = tomorrow` and none appear on Today.
- **Verification status:** Verified by code inspection (contrast with `EditorViewModel.kt:40`, which correctly uses `TaskDay.of`).
- **Fix:** Pass `TaskDay.of(Instant.now(), app.settings.current().dayStart, ZoneId.systemDefault())` to `SampleTasks.build(...)`.

---

### 20. [P3] Critical test coverage gaps and inverted validation test

- **Location:** `app/src/test/java/com/pinktakhyper/persist/engine/ReminderEngineTest.kt:1`, `app/src/test/java/com/pinktakhyper/persist/domain/ValidationTest.kt:74-91`
- **Defect:**
  - `ValidationTest.intervalsMustBeWithinOneToHundredTwenty` (`ValidationTest.kt:74-91`) passes `unlock(720, interval = 0)` (`StageStyle.UNLOCK`), actively asserting the bug in Finding #12 instead of testing `StageStyle.UNLOCK_INTERVAL` vs non-interval styles.
  - Zero unit/Robolectric tests exist for `Trigger.EDIT` (plan edits, schedule edits, `dayStart` changes), `endSnooze()`, `DONE_LATE` + `undo()` past cutoff, stage advancement while snoozed, timezone changes, DST fall-back, `EditorValidation`, `AndroidPlatform`, `WatchService`, `Receivers`, `Repository`, or `PersistDatabase` backup/WAL behavior — directly allowing Findings #1–#17 to pass CI undetected.
- **Verification status:** Verified by inspecting all 6 files under `app/src/test` and `app/src/testDebug`.
- **Fix:** Add unit/Robolectric coverage for the scenarios proven in Findings #1–#17, and fix `ValidationTest` to assert `BadInterval` only on `StageStyle.UNLOCK_INTERVAL`.

---

## Controller triage (2026-12-15)

All 20 findings were checked against the code; the reviewer's proofs were concrete. Resolution:

| # | Decision | Fix |
|---|---|---|
| 1 | Accepted | API 31 guard in `canScheduleExact()`; scheduling paths use it. Lint now 0 errors. |
| 2 | Accepted | Room journal mode TRUNCATE so backups of `persist.db` are complete. |
| 3 | Accepted | Watcher converges on a single published desired state; start/stop applied on the main thread; self-restart if killed while needed. |
| 4 | Accepted | All notification state confined to the main thread; silent updates replace queued pops (snoozed ones drop out of the queue). |
| 5 | Accepted | EDIT never pops (interval counts from the edit); Upcoming reminders' notifications are cancelled; started reminders keep their first-stage start; doses keyed by minute of day. Regression tests added. |
| 6 | Accepted | Every day with an open reminder is re-planned. Test added. |
| 7 | Accepted | Next wake = earliest future stage; current stage = most recently started. Test added. |
| 8 | Accepted | `TaskDay.of` compares instants; wake never in the past. Test added. |
| 9 | Partly accepted (platform limit) | Cannot start an FGS without an exemption; Today banner now warns when precise alarms and battery exemption are both off; start failures logged. Spec 3.1 updated. |
| 10 | Accepted | SCREEN_ON registered; reconciles to re-arm the timer. |
| 11 | Accepted | SystemReceiver ignores unexpected actions. |
| 12 | Accepted | Interval validated only on repeat stages; the worker test that encoded the old rule was corrected (the brief was wrong, not the worker). |
| 13 | Accepted | endSnooze ends the snooze and lets reconcile do one pop after cutoff/stage checks; label refreshed from settings. Test added. |
| 14 | Accepted | Editor shows fields only after initial state loads. |
| 15 | Accepted | Logged. |
| 16 | Accepted | Fixed per-action slots. |
| 17 | Accepted | Undo refused for paused/archived tasks. Test added. |
| 18 | Accepted | Extra handled once and removed; not re-read on recreate. |
| 19 | Accepted | Uses current task day. |
| 20 | Accepted | 8 regression tests added (55 total, all passing). |
