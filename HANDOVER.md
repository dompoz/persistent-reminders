# Handover: Persistent Reminders (working title)

Written at the end of a feasibility and scoping session. No code exists yet. The
repo contains only this document, `AGENTS.md` and `.gitignore`. Your job is to
pick up from here: validate the one risky assumption with a prototype, then build
the app. Do not re-research what is already settled below, but do note which
claims are verified and which are only inferred (see "Research status").

## 1. What the app is

A personal Android reminder app for recurring and one-off day-to-day tasks, with
a per-task, multi-stage notification escalation plan. Primary motivating case is
taking pills, but it must work for general tasks. Mostly for the owner's own use
(sideloaded), with possible later publication on Google Play, so avoid design
choices that make Play publication impossible where it is cheap to do so.

Existing Play Store reminder apps already cover basic reminders. The reason this
app exists is that they all re-notify on a **fixed time interval**, which fails in
this scenario: the phone is locked and out of reach when the notification fires,
the notification lands silently in the shade, and nothing pops up when the owner
later unlocks the phone. Re-notification must therefore be able to key off
**screen unlock**, not only elapsed time. If unlock-triggered re-notification
turns out to be unworkable, the owner would simply use an existing app and this
project is pointless. That is why the prototype in section 6 comes first.

## 2. Target device

Sony Xperia 1 IV (owner's phone). Android version not yet confirmed; ask or check
with `adb shell getprop ro.build.version.release`. Sony's skin is close to stock
Android but has "Stamina" battery mode and a "Power saving feature" exception
list (see section 5, risks).

Dev machine: Linux (CachyOS), Android SDK at `~/Android/Sdk` (platforms
android-35 and android-36, emulator and cmdline-tools installed), `adb` and
`java` on PATH, no system `gradle` (use a Gradle wrapper). A sibling project at
`~/Documents/My Projects/uv-australia-app` is a Kotlin + Jetpack Compose app by
the same owner with a `build.sh`, `AGENTS.md`, signing setup and Play
publishing history; reuse its conventions (Gradle Kotlin DSL, wrapper, `.gitignore`,
`build.sh` with build/deploy commands) where sensible. Its `AGENTS.md` is a good
template for the one you should grow here. Suggested stack: Kotlin, Jetpack
Compose, Room, AlarmManager, a foreground service. minSdk 29 and targetSdk 35 or
36 matches the sibling project, but check what the real device runs.

## 3. Product requirements

### 3.1 Tasks

Each task has:
- A name and optional notes.
- A **schedule**: recurring (once daily, every N days such as every other day,
  several fixed times per day such as 10 AM / 4 PM / 10 PM) or **one-off** on a
  specific date.
- A **notification plan**: an ordered list of stages (section 3.2), chosen
  **per task**.
- Per-task options (section 3.4).

Each scheduled occurrence of a task on a day is a separate **task instance** with
its own status and history (e.g. the 4 PM antipyretic dose is distinct from the
10 AM dose).

### 3.2 Notification stages

A stage has a **start time** and a **style**. Stages run in order; each stage
supersedes the previous one when its start time arrives, until the instance is
marked done. There are exactly three styles:

1. **Quiet**: a single notification that appears only as an icon in the status
   bar / shade. No heads-up pop-up, no sound. Fires once at the stage start.
2. **Unlock**: re-notify on unlock. While the instance is outstanding, every time
   the phone is unlocked, a loud heads-up pop-up notification is shown.
3. **Unlock + interval**: everything in Unlock, plus a heads-up pop-up every N
   minutes (default 5) for as long as the screen stays continuously unlocked
   (timer starts at unlock, stops at screen off).

The plan for a task is **any ordered subset** that makes sense, chosen by the
user. It is NOT fixed to quiet -> unlock -> unlock+interval. Some tasks have one
stage only, with no escalation and no de-escalation. The interval length should
be configurable (per stage or per task; default 5 minutes).

Canonical example (pills): 9 AM quiet; 12 PM Unlock; 2 PM Unlock + interval. The
safe window for the pills is several hours, so the morning notification is
deliberately non-urgent.

### 3.3 Notification actions and dismissal

- **Done** button on every notification. Marks that instance as completed,
  dismisses the notification, stops all further re-notification and the
  escalation, and writes a "completed at HH:MM" mark on that day's entry for the
  task. The owner can later open the app and see why a notification vanished
  (completed vs merely swiped away).
- **Later** button (optional per task). Does not mark done. Dismisses the current
  notification and the instance continues re-notifying per the plan.
- **Swipe-dismiss** is allowed by default, to declutter the shade. It must be
  recorded as its own state, "dismissed, not done", distinct from "completed".
  Swiping must not stop the escalation.
- **Non-swipeable option**, per task: the notification cannot be swiped away;
  the only ways out are Done (completed, no more re-notification) or Later (not
  completed, continues on the schedule). Use `setOngoing(true)` on the task
  notification itself (not on the foreground service's own notification).
- Main app screen shows each day's task entries with their status: pending,
  completed (with time), dismissed-not-done, missed. There is a history view so
  past days can be checked.

### 3.4 Per-task options

- Notification plan (stages, start times, styles, interval).
- Show Later button: yes/no.
- Non-swipeable: yes/no.

### 3.5 Use cases that must be expressible (scope anchors)

These are the owner's real examples. Use them as acceptance tests for the
data model and as seed data in a debug build.

| Task | Schedule | Notification plan |
|---|---|---|
| Take Lexapro | daily | 3-stage: quiet at day start, Unlock at 12 PM, Unlock+interval at 2 PM (2 PM is assumed from the canonical pills example; the owner only stated "escalation beginning at 12 PM") |
| Take Finasteride | daily | same 3-stage plan, escalation beginning at 12 PM |
| Meditate | daily or every other day | quiet from day start, then Unlock starting at 3 PM |
| Weigh myself | daily | Unlock only, from day start |
| Take antipyretics | 3x daily at 10 AM, 4 PM, 10 PM | Unlock+interval |
| Take antibiotics | 2x daily at 10 AM, 6 PM | Unlock+interval |
| Bring laptop to friend's house | one-off, this Thursday | Unlock, starting at 5 PM |
| Ask about payment | one-off, this Friday | Quiet, starting at 7 PM |
| Buy t-shirt | one-off, this Sunday | Quiet, at day start |

"Day start" is the owner's term for the start-of-day time used whenever a stage
has no explicit start time (see 3.7).

### 3.7 Day start

A global setting, "beginning of the day", default **4 AM** (owner's suggestion,
"perhaps 4 AM"), configurable. It is the start time for any stage the user does not
give an explicit time, which is the case for several of the examples above
(Lexapro and Finasteride quiet stage, Meditate quiet stage, Weigh myself, Buy
t-shirt). It also suggests a natural meaning for the calendar day used by the
history view and the "missed" cutoff: a task day runs from day start to the next
day start, so a late-night dose still belongs to the right day (see 3.6, "When
does an instance end?").

### 3.6 Open questions the spec does not settle

These were not decided. Decide sensibly, or ask the owner, and record the answers
in this document.

- **Stage start-time model.** For once-daily tasks, stage times are clock times
  (12 PM). For multi-dose tasks (antipyretics at 10 AM / 4 PM / 10 PM) a clock
  time per stage doesn't generalise, so an offset from the occurrence time may
  be better (stage 1 at +0, stage 2 at +3h). A reasonable approach: store stages
  as offsets from the occurrence time, and let the UI present them as clock
  times for single-occurrence tasks.
- **Missing start times in the examples.** Settled: they use the global day start
  (default 4 AM), see 3.7. Still open: whether a task may override day start
  with its own default, and whether a 4 AM quiet notification should be silenced
  by the phone's usual night mode (it is quiet already, so probably fine).
- **One-off with no date after "this Thursday".** Needs a date picker, not
  natural-language parsing.
- **When does an instance end?** Escalation continues until Done, but what
  happens at midnight, or when the next occurrence of the same task starts? A
  suggested default is that an unfinished instance becomes "missed" at a
  configurable cutoff, stops re-notifying, and stays in the history.
- **Overlapping instances**, e.g. several tasks escalating at once. A heads-up
  notification per task is probably fine, but think about how a flood on unlock
  is handled (grouping vs separate).
- **Every-other-day anchoring.** Which day is "day one", and what happens if a
  run is skipped?

## 4. Technical design (as determined by research)

### 4.1 Detecting unlock

- `Intent.ACTION_USER_PRESENT` is sent when the keyguard is dismissed after the
  device wakes. `ACTION_SCREEN_ON` / `ACTION_SCREEN_OFF` give screen state.
- These cannot be received by manifest-declared receivers. The docs state this
  explicitly for `ACTION_SCREEN_ON` (quoted: "You cannot receive this through
  components declared in manifests, only by explicitly registering for it with
  Context.registerReceiver()"). `ACTION_USER_PRESENT` is not on the list of
  implicit broadcasts exempt from the manifest restriction, so it should be
  treated as runtime-registered only (inference; the doc page does not say this
  explicitly for it).
- So a **running process with a runtime-registered receiver** is required. The
  standard way is a foreground service.

### 4.2 Showing the pop-up on unlock

When the receiver fires, post (cancel and re-post is the safer choice over
updating in place) the task notification on a **high-importance channel** with
alerting enabled (`setOnlyAlertOnce(false)`), so it shows as a heads-up. This is
what fixes the owner's original problem: the notification is posted at unlock
time, so it pops up, instead of being a stale entry in the shade.

Use separate notification channels for Quiet (low or default importance, no sound
or peek) and for the urgent styles (high importance). Note that Android notification
channel importance is fixed once created and can only be changed by the user, so
design the channels up front and do not rely on changing them in code.

### 4.3 Foreground service

- The foreground service exists only to keep the process alive for the receiver
  and the 5-minute timer. **Do not run it all day.** Start it when the first
  Unlock or Unlock+interval stage becomes active, stop it when no instance
  needs it. The Quiet stage needs no service.
- Android 12+ forbids starting foreground services from the background, with
  exemptions. Relevant ones from the docs: tapping a notification or a
  notification action button; an exact alarm used for a user-requested action;
  `BOOT_COMPLETED`; the app being exempted from battery optimization; app has a
  visible activity.
- Android 14+ requires a declared service type. `specialUse` is the best fit
  (needs `FOREGROUND_SERVICE_SPECIAL_USE` and a `<property
  android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" ...>` explanation).
  `specialUse` has no runtime timeout (unlike `dataSync`, `mediaProcessing` and
  `shortService`); this is believed correct but should be confirmed in the
  prototype.
- The service shows its own persistent "reminders active" notification while it
  runs. That is the accepted cost. Make it low importance.
- Fallback if the service is killed while the phone is locked: schedule a
  periodic inexact alarm (about every 15 minutes) that restarts the service and
  re-registers the receiver. Not yet validated.

### 4.4 Timing the stage start

- Use exact alarms for stage start times, with permission `SCHEDULE_EXACT_ALARM`.
  It is denied by default on Android 14+ for new installs targeting 13+, so the app needs a
  one-time setup screen that sends the user to Settings > Special app access >
  Alarms & reminders, and must call `AlarmManager.canScheduleExactAlarms()` before
  scheduling. If the user revokes it, the system deletes the app's exact alarms
  **without sending a broadcast**, so check on every app open and when
  rescheduling. The system does send
  `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` on grant; handle it by
  rescheduling.
- **Do not use `USE_EXACT_ALARM`.** It is auto-granted but Google Play restricts
  it to alarm, timer and calendar apps; reminder / to-do / medication apps
  explicitly do not qualify, and the app could be rejected from Play for
  declaring it.
- Alarms do not survive reboot: add a `BOOT_COMPLETED` receiver (also handle
  `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`) that reschedules.
- Acceptable degradation: the owner is open to **less accurate start times for
  escalated stages**. Inexact alarms (`setAndAllowWhileIdle`) on Android 12+ may
  be delayed by up to about an hour, more under Doze or battery saver. Exact
  alarms are preferred but the app must work in a degraded mode if the
  permission is denied.
- Design shortcut, **not verified**: on every unlock the app can compare the
  current time with the task's stage times and choose the right stage then,
  instead of depending on the alarm firing precisely. This makes the unlock path
  robust even when alarms are late. Alarms still matter for the first pop-up when
  the phone is already unlocked, and for the Quiet stage.
- Doze limits: `setExactAndAllowWhileIdle` fires at most once per 9 minutes per
  app while in Doze; `setAndAllowWhileIdle` once per 15 minutes. These do not
  affect the 5-minute interval, which runs while the screen is on and unlocked
  (the device is not in Doze then).

### 4.5 Done / Later / delete actions

- Notification action buttons deliver `PendingIntent`s to a broadcast receiver
  (or the service). The tap is an exempt path for starting a foreground service
  from the background. The handler writes the instance state to the database,
  cancels the notification and the instance's pending alarms, and stops the
  service if nothing else needs it.
- Swipe-dismiss is detected with `setDeleteIntent`, recorded as "dismissed, not
  done".
- Android 14 made foreground-service notifications swipeable by default again.
  Ordinary `setOngoing(true)` notifications that are not the service's own
  notification should stay non-swipeable. This was **not verified**; test it on
  the device.

## 5. Risks

1. **Process killing on Sony.** dontkillmyapp.com rates Sony poorly (single
   source, not verified on the Xperia 1 IV). The harshest behaviour described is
   on older devices (Stamina mode killed background processes and alarms). On
   recent Android, Stamina by default behaves like standard Battery saver. The
   opt-in **"Prefer battery time"** Stamina setting is aggressive; keep it off.
   The "Intelligence Engine" feature on some Sony phones may break background
   tasks. Have the app guide the user to: Settings > Battery > Battery
   optimisation (set the app to not optimised) and Special app access > Power
   saving feature (set the app to "Excepted").
2. **Do Not Disturb / focus modes** suppress heads-up notifications. For pill
   reminders the user can grant this app DND bypass for the urgent channel
   (channel-level `setBypassDnd`, needs the user to grant Notification Policy
   access). Surface this in the setup screen.
3. **Android 15+ notification cooldown.** Rapid repeated notifications from one
   app may have their sound and vibration reduced. Unknown whether the visual
   heads-up is affected. Test with a 5-minute repeat on the device.
4. **Gap between locked and unlock** if the service is killed. See the fallback in
   4.3.
5. **Sideloading rules.** The Android docs now list "Developer Verification" in
   the navigation. The page was not readable during research. Check whether
   installing the owner's own debug or release APK is affected on the device.
6. **Play publication of `specialUse`.** See section 7.

## 6. Recommended first step: a throwaway feasibility prototype

Before building the real app, build one minimal Android app that proves this
chain on the owner's phone (or an emulator first, then the phone, because the
Xperia's battery management is the real unknown):

1. Exact alarm (or a manual button for the first iteration) starts a
   `specialUse` foreground service.
2. The service registers a runtime receiver for `ACTION_USER_PRESENT` and
   `ACTION_SCREEN_OFF`.
3. On unlock it posts a heads-up notification on a high-importance channel with a
   Done button; on Done it stops the service.
4. A 5-minute repeat runs while the screen stays unlocked and stops at screen off.
5. Leave the phone locked and idle for several hours, then unlock. Confirm that a
   pop-up appears, and record how often the service has been killed.
6. Also check: whether cancel-and-re-post vs update-in-place pops reliably;
   `setOngoing(true)` swipe behaviour; whether the Android 15+ cooldown
   suppresses the pop-up on repeated posts; DND bypass; behaviour with Stamina
   mode on/off.

On the emulator, `adb shell input keyevent KEYCODE_POWER` and
`adb shell input keyevent 82` (menu to dismiss the keyguard) simulate screen off
and unlock, which makes the receiver logic testable without waiting. The Doze and
OEM killing behaviour can only be judged on the real phone.

Report the findings in this document (update section 4 and 5) and then proceed to
the real app. If step 5 fails in a way that cannot be mitigated, tell the owner:
the core premise is broken, and an existing app is the right answer.

## 7. Publishing to Google Play (optional, later)

- Apps targeting Android 14+ must submit a **foreground service declaration** in
  Play Console (App content) for each type: functionality description, what
  happens to the user if the task is deferred or interrupted, and a demo video.
- `specialUse` gets extra scrutiny as the catch-all type. Review can take up to
  several weeks, with the release held in "pending publication". Reviewers may say
  the use case can be done with alarms and notifications alone, which is the main
  rejection risk here. Common rejection reasons listed in the docs include
  inadequate explanation and using `specialUse` where a standard type or other API
  would do. If rejected, revise the declaration or remove the service and resubmit.
- Justification to offer: medication reminders where a missed dose matters; the
  service runs only while a reminder is outstanding and the user has opted in.
- Options if rejected: ship a reduced Play build without unlock re-notification
  (loses the core feature), or distribute via GitHub releases or F-Droid.
- Do not declare `USE_EXACT_ALARM` (see 4.4). `SCHEDULE_EXACT_ALARM` needs no
  Play declaration.
- Sideloaded personal builds are not subject to any of this.

## 8. Research status: what is verified and what is not

Sources: Android Developers docs (several pages), Google Play Help pages, and
dontkillmyapp.com. Many pages were summarised by an AI fetch tool because the
raw fetch returned only site navigation, so the summaries were not all checked
against raw text. **Nothing has been tested on a device.**

Verified by direct quote from the docs:
- `ACTION_SCREEN_ON` cannot be received by manifest receivers, only
  `registerReceiver()`.

Taken from docs summaries (reasonably reliable, re-check if a decision depends on
them):
- `ACTION_USER_PRESENT` is not on the implicit-broadcast exemption list.
- Foreground service background-start restrictions and their exemption list.
- Foreground service types and `specialUse` requirements.
- `SCHEDULE_EXACT_ALARM` vs `USE_EXACT_ALARM` rules, Play policy that reminder
  and medication apps do not qualify for `USE_EXACT_ALARM`.
- Play foreground service declaration and review process, `specialUse` scrutiny.
- Inexact alarm delays (up to about an hour on Android 12+), Doze alarm limits (9
  and 15 minutes), alarm deletion on permission revocation.

Inferred or from memory, not confirmed in any source:
- That `ACTION_USER_PRESENT` is runtime-only (see 4.1).
- That cancel-and-re-post reliably produces a heads-up on every unlock.
- That `specialUse` has no timeout.
- That `setOngoing(true)` notifications remain non-swipeable on Android 14+.
- That the Xperia 1 IV behaves reasonably on recent Android under the Sony
  settings listed.
- The Android 15+ notification cooldown effect on the heads-up pop-up.
- The periodic fallback alarm design.

## 9. Housekeeping

- The directory `~/Documents/My Projects/persistent-reminders` was created with
  `git init` (branch `main`), a `.crush/` directory (git-ignored internally), a
  `.gitignore` modelled on the sibling Android project, `AGENTS.md`, and this
  file. No commits have been made yet.
- The working title "Persistent Reminders" and the directory name are
  placeholders. Choose a real application id and name when scaffolding.
- Keep this document up to date as decisions are made. Move settled open
  questions out of 3.6 and into the relevant section.

## 10. Feasibility prototype findings (2026-12-15, emulator only)

Throwaway module `spike/` (to be deleted once the real app covers it). Run on the
`Play_Store_Screenshot_Phone` AVD: Android 17 (API 37), PIN lock 1234. Evidence
in `.app-build/evidence/spike-*.png` (git-ignored). **Not yet run on the Xperia.**

Verified on the emulator:
- An exact alarm (`setExactAndAllowWhileIdle`, permission granted via appops)
  fired while the screen was off and locked, and its broadcast receiver started
  a `specialUse` foreground service from the background without error.
- A runtime-registered receiver in the service receives `ACTION_USER_PRESENT`
  and `ACTION_SCREEN_OFF`. **`USER_PRESENT` arrived twice, about 0.6 s apart, on
  every unlock**: debounce (ignore repeats within ~2 s).
- On unlock, posting the task notification on an IMPORTANCE_HIGH channel shows
  a heads-up every time. Cancel-and-re-post, update-in-place (same id,
  `setOnlyAlertOnce(false)`), and a new id each time all produced a heads-up on
  every unlock and every interval tick (20 s and 30 s intervals, 3 to 4 ticks).
  SystemUI's "avalanche" controller shortens a heads-up to 1 s when another from
  the same app follows within ~1 s, which the debounce also avoids.
- Interval timer stops at `SCREEN_OFF` and restarts at unlock.
- **`setOngoing(true)` does NOT stop swiping on API 37**: the task notification
  was swiped away and its delete intent fired. Mitigation verified: on the
  delete intent, re-post it silently (`setSilent(true)`), which restores it with
  no heads-up. "Can't be swiped away" is implemented that way.
- Done action (broadcast) cancels the notification and stops the service.
- `kill -9` of the process while locked: `START_STICKY` restarted the service in
  ~1 s and it re-registered the receiver.
- Forced deep Doze for 60 s with screen off: process stayed alive; the next
  unlock popped.

Not verifiable on the emulator (moved to the phone checklist): multi-hour
locked idle on the Xperia, Stamina / power-saving behaviour, Android 15+
notification cooldown on sound/vibration (the visual heads-up was not
suppressed at 20 s spacing), DND bypass, sideloading restrictions.

Verdict: the core premise holds on stock Android. Proceeding to the real app.

## 11. Build outcome (2026-12-15)

The app is built ("Bindii", formerly the placeholder "Persist", `com.pinktakhyper.persist`). Product decisions from the
owner interview live in `.app-build/intake.md`; the full spec is `SPEC.md` (it
supersedes section 3 and settles every open question in 3.6). Design direction "Next
Sign" chosen by the owner (`DESIGN.md`). Process summary: `.app-build/SUMMARY.md`.

Settled open questions (3.6), briefly: stage starts are clock times for single-occurrence
schedules and offsets after each dose for several-times-a-day tasks; unfinished reminders
become Missed at the next day start (multi-dose: when the next dose starts); one pop-up
per reminder, shown one after another; every-N-days anchored to the start date; one-off
dates via a date picker; day start is global only.

Additional platform findings during the build (emulator, API 37):
- Several heads-ups posted together are throttled by SystemUI ("avalanche"): some are
  dropped. Bindii spaces pop-ups ~5.5 s apart.
- Re-posting an unchanged notification silently cuts short a heads-up on screen; Bindii
  skips identical silent updates.
- With a screen-lock PIN, BOOT_COMPLETED arrives only after the first unlock; Bindii treats
  boot-while-unlocked as an unlock.
- Android 12+ refuses to start the unlock watcher from an inexact alarm; without precise
  alarms and without the battery exemption, unlock pop-ups can fail while the app is
  closed. Today shows a banner in that case.
- `setOngoing` does not stop swipes; non-swipeable reminders are re-posted silently.

Still to verify on the Xperia: `.app-build/phone-test-checklist.md`.

## 12. Phone test results and follow-up changes (2026-12-16)

The owner ran the checklist on the Xperia 1 IV: setup, section 3 (also under Stamina mode) and
the overnight test (section 4) all passed; no missed notifications or dropped watcher over 16 h.
Changes made from the feedback:
- Battery setup step opens Bindii's own battery page (`android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL`).
  The detection only counts "Unrestricted" (not the default "Optimised"/"Allow background
  usage"), so that step stays unticked until it is changed there.
- The Sony power-saving setup step was removed (no such page on this phone).
- Delete shown for every task state; long-press menu on the Tasks list (pause/resume,
  archive/restore, duplicate, edit, delete).
- Editor "When" section tidied (2-by-2 type chips); date/time values are now tonal buttons
  with icons; a "First reminder: ..." line shows the effect of a start time before saving.
- New recurring tasks whose pop-up time already passed start tomorrow; new one-off tasks for
  a passed time start a minute after saving.
- The watcher's foreground notification first used a fully transparent icon, which left a
  blank gap in the Xperia's status bar next to other silent notifications (the channel is
  already IMPORTANCE_MIN and the Xperia still shows it). It now uses a half-scale, 50% alpha
  Bindii mark (`ic_stat_watcher.xml`); confirm how it looks on the Xperia.
- Later button and non-swipeable have global defaults (Settings) with per-task Default/On/Off
  overrides (stored in the existing integer columns, 0/1/2; no DB migration).
- Editing a task whose reminder is already Done, to a later time today, reopens it (R6a).

