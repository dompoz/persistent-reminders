# Bindii: product specification

Tags: `[H]` = the owner's brief `HANDOVER.md` (restated in the read-back the
owner approved on 2026-12-15); `[Qn]` = intake question n in
`.app-build/intake.md`; `[ASSUMED]` = decided by the builder. Items marked
`[ASSUMED, read-back]` were stated as assumptions in the approved read-back.

## 1. Users and job

- One user: the owner, on a Sony Xperia 1 IV, installing the app directly
  (sideloading). [H]
- Job: be reminded of recurring and one-off daily tasks (pills first, general
  tasks too) so that a reminder that fired while the phone was locked and out of
  reach pops up again when the phone is next unlocked. [H]
- Must not make a later Google Play release impossible: the app avoids
  permissions or background mechanisms that Play's policy reserves for other
  app categories. [H]
- App name: **Bindii**. [Q13]

## 2. Scope

### 2.1 Tasks

- T1. A task has a name (required, 1 to 80 characters) and optional notes. [H]
  [ASSUMED for length limit]
- T2. Schedule types [H]:
  - **Daily**, once a day.
  - **Every N days** (N from 2 to 30), anchored to a chosen start date; the
    pattern is fixed to the calendar and neither a missed nor a skipped day
    shifts it. [Q6] [ASSUMED for N range]
  - **Several times a day**: a list of 2 to 8 fixed dose times (e.g. 10:00,
    16:00, 22:00), every day. [ASSUMED for 2 to 8]
  - **One-off** on a specific date chosen with a date picker. [H]
- T3. A recurring task may have an optional end date (on or after its start
  date), after which no new reminders are created. [Q8]
- T4. A task can be paused and resumed. While paused it creates no new
  reminders; any reminder of it that is Upcoming or Active today becomes
  **Skipped** and its notification is removed. Resuming creates reminders from
  the next scheduled occurrence that has not yet reached its missed cutoff
  (reminders already Skipped stay Skipped). [Q8] [ASSUMED for effect on today's
  reminder]
- T4a. A newly created task starts with its current occurrence if that
  occurrence's missed cutoff has not passed and its pop-up stage has not yet
  started, so a pill task added at 13:00 for a 18:00 pop-up is active today. A
  recurring task whose pop-up time today has already passed starts with its next
  occurrence instead (it never fires the moment it is saved). A Quiet stage that
  is already running does not delay the task. A one-off task for today whose
  first stage time has passed starts a minute after saving (later stages that
  also passed are dropped). The editor shows "First reminder: ..." before saving.
  [ASSUMED, owner feedback after phone test]
- T5. A task can be archived; archived tasks create no reminders, are listed
  only under "Archived", and their history stays visible. Archiving affects
  today's reminders like pausing. An archived task can be restored (as
  active) or deleted permanently with confirmation, which also deletes its
  history. [Q8] [ASSUMED for restore and delete]
- T6. Per-task options: notification plan, "Show Later button" and "Can't be
  swiped away". Each has a global default in Settings (both off at first); a
  task either follows it ("Default") or overrides it with On or Off. [H]
  [ASSUMED for defaults] [owner feedback after phone test]
- T6a. Delete is available from the edit screen for a task in any state and
  from Tasks list selection, always with confirmation. [owner feedback]
- T6b. Long-pressing a task on the Tasks list selects it; while any task is
  selected, tapping a task toggles it instead of opening it. The navigation
  bar is replaced by actions that fit the selection (Pause, Resume, Archive,
  Restore, Delete; Edit and Duplicate under More when exactly one is
  selected). Pause, Resume, Archive and Restore apply at once with an Undo
  snackbar; Delete asks first. Back, the close button, or deselecting the last
  task ends selection. Select all covers only visible tasks (collapsed
  archived tasks are never selected). [owner feedback]
- T7. Auto-archive (Settings, on by default): an active task that has a last
  day (a one-off's date, or any schedule's end date) is archived once that
  task day is over and none of its reminders is still open. Restoring such a
  task keeps it active. [owner feedback]

### 2.2 Notification plan

- P1. A plan is an ordered list of 1 to 5 stages; each stage has a start and a
  style. Any ordered combination of styles is allowed, including a single
  stage. [H] [ASSUMED for max 5]
- P2. Styles [H]:
  - **Quiet**: one notification in the status bar/shade, no pop-up, no sound,
    posted once when the stage starts.
  - **Unlock**: while the reminder is outstanding, every unlock shows a pop-up
    (heads-up) notification with sound.
  - **Unlock + interval**: Unlock, plus a pop-up every N minutes while the
    screen stays on and unlocked; the timer starts at unlock and stops when the
    screen turns off. N is set per stage, default 5, range 1 to 120 minutes.
    [H default 5] [ASSUMED for per-stage and range]
- P3. Stage starts:
  - Daily, every-N-days and one-off tasks: each stage starts at a clock time on
    the task's day [Q2]. A stage left without a time starts at day start [H §3.7].
    Only the first stage may be left without a time. [ASSUMED]
  - Several-times-a-day tasks: each stage starts at an offset after each dose
    time (e.g. +0 min, +1 h) [Q2]; the first stage defaults to +0 [ASSUMED].
- P4. Stage starts must be strictly increasing in task-day order (clock times
  after midnight but before day start count as late in the day, e.g. with day
  start 04:00, 01:00 is after 23:00). The editor refuses to save otherwise and
  says which stage is out of order. [ASSUMED]
- P5. When a stage starts it supersedes the previous one. [H]
- P6. Pop-ups use the phone's default notification sound. [ASSUMED, read-back]
- P7. A reminder's **scheduled time** (shown in Today and used for ordering) is
  its first stage's start time; ties are ordered by task name. [ASSUMED]

### 2.3 Reminders

- R1. Each scheduled occurrence of a task is its own reminder with its own
  status and history (a several-times-a-day task has one reminder per dose).
  [H]
- R2. Statuses [H "pending, completed, dismissed-not-done, missed", refined]:
  - **Upcoming**: before its first stage. [ASSUMED split of "pending"]
  - **Active**: a stage has started; not done. [ASSUMED split of "pending"]
  - **Snoozed until HH:MM**: active but silenced. [Q18]
  - **Dismissed, not done**: active; its notification was last swiped away. [H]
  - **Done at HH:MM** (or **Done late at HH:MM, date** when marked done after
    it was missed). [H] [ASSUMED for done late]
  - **Skipped**: the owner chose not to do it, or its task was paused/archived.
    [ASSUMED, read-back]
  - **Missed**: it reached its cutoff not done. [Q3]
- R3. A reminder becomes **Missed** at the next day start if not done. For
  several-times-a-day tasks it becomes Missed when the next dose of the same
  task becomes due (or at the next day start, whichever is first). Missed
  reminders stop notifying and their notification is removed. [Q3]
- R4. An unfinished reminder keeps popping on unlock until it ends (including
  late at night). [Q5]
- R5. Several outstanding reminders each get their own pop-up and own Done
  button. [Q4]
- R6a. If a reminder was already Done today and the task is edited so that its
  pop-up starts at a later time today, the reminder reopens (event "Reopened")
  and pops at that time, never at the edit. Edits that leave the time passed,
  or change other fields, leave it Done. [owner feedback]
- R6. Editing a task's plan or options applies to its today's reminders that
  are Upcoming, Active, Snoozed or Dismissed. An edit does not cause an
  immediate pop-up and does not cancel a snooze. Editing the schedule affects
  only reminders still Upcoming. [Q10] [ASSUMED for options and schedule]
- R7. Day start: one global setting, default 04:00. A task day runs from day
  start to the next day start; a reminder belongs to the task day in which it is
  scheduled. Changing day start applies at once to reminders that are not yet
  finished; finished reminders and past history are not regrouped. [Q7] [H §3.7]
  [ASSUMED for change behaviour]
- R8. Each reminder keeps an event history: stage started, pop-up shown, swiped
  away, Later, snoozed (until when), done, undone, skipped, missed, each with
  its time. Repeated pop-ups are recorded as a count per stage rather than
  individually. [ASSUMED]

### 2.4 Notification actions

- N1. **Done** on every reminder notification: marks done with the time, removes
  the notification, stops all further notifications for that reminder. [H]
- N2. **Later** (only if enabled for the task): removes the current notification
  without marking done. It comes back at the next unlock (Unlock stage); at the
  next interval or unlock, whichever is first (Unlock + interval); or when the
  next stage starts (Quiet stage). [H] [ASSUMED, read-back]
- N3. **Snooze** (on Unlock and Unlock + interval notifications only, labelled
  with its duration, e.g. "Snooze 1 h"): no pop-ups for that reminder for the
  snooze duration. The notification stays in the shade as a quiet entry reading
  "Snoozed until HH:MM". When the snooze ends: if the screen is on and
  unlocked, it pops immediately; otherwise it pops at the next unlock. A stage
  that starts during the snooze does not end it. A snooze never runs past the
  reminder's missed cutoff. Duration is one global setting: 15, 30, 60
  (default) or 120 minutes. [Q18] [ASSUMED for expiry while unlocked]
- N4. **Swipe away** (when allowed): recorded as "Dismissed, not done"; does not
  stop the plan; the next unlock, interval or stage pops it again. [H]
- N5. "Can't be swiped away" option: the notification cannot be swiped away;
  only Done and Later remove it. Snooze keeps it in the shade (still not
  swipeable) as the quiet "Snoozed until" entry. [H] [Q18]
- N6. Tapping the notification body opens the app on that reminder's detail.
  [ASSUMED]
- N7. Quiet notifications carry Done (and Later if enabled), not Snooze, since
  they never pop. [ASSUMED]

### 2.5 Background behaviour

- B1. While any reminder is in an Unlock or Unlock + interval stage (including
  while snoozed, so the end of a snooze is caught), the app shows a small low-priority "Watching for unlock"
  notification, as Android requires; it is not shown at other times. [H]
- B2. Reminders keep working after a phone restart, app update, and time or
  time-zone changes. [H]
- B3. If precise alarms are not allowed, stage starts may be late (up to about
  an hour); the app still works. Whatever the alarm timing, a pop-up shown on
  unlock always reflects the stage that should be active at that moment.
  Permission changes (granted, or revoked and noticed when the app opens) cause
  all upcoming reminders to be rescheduled. [H]
- B4. If Android stops the app's background watcher while the phone is locked,
  the app recovers on its own within about 15 minutes, so the next unlock still
  pops. [H]
- B5. Urgent pop-ups can break through Do Not Disturb if the owner grants it in
  setup. [H] [Q11]
- B6. The app never uses the network: no internet access, no analytics, no
  tracking. Data is included in Android's standard backup. No export in v1.
  [Q12]

## 3. Screens and behaviours

### 3.1 Today [Q9]

- Shows the current task day: every reminder in scheduled-time order with task
  name, scheduled time, current stage style, and status (text, not colour
  alone). [Q9]
- Layout (owner's design choice, Next Sign): reminders that need action now
  (Active, Dismissed, Snoozed) come first as bands, the first as a large lead
  band and the rest as compact bands that expand on tap; within the bands,
  reminders in a pop-up stage (Unlock, Unlock + interval) come first, then Quiet
  ones, then snoozed ones; each group in scheduled-time order (ties by name),
  so the lead band is always the most urgent thing to do now.
  Then "Later today" (Upcoming) and "Done" (Done, Skipped, Missed), each in
  scheduled-time order. [Q15] [ASSUMED for ordering within sections]
- Previous/next day controls and a date picker move between days; past days are
  history, future days show what is scheduled as Upcoming. [Q9 "step back"]
  [ASSUMED for next/future days and date picker]
- Tapping a reminder opens its detail: task name, notes, plan with the current
  stage marked, event history (R8), and the actions allowed for its status
  [Q9] [ASSUMED for plan and history display]:
  - Upcoming: Skip.
  - Active / Dismissed: Done, Skip, Snooze (with a duration choice of 15, 30,
    60, 120 min; Unlock styles only). [Q9] [Q18]
  - Snoozed: Done, Skip, End snooze. [ASSUMED]
  - Done: Undo (returns to the status its plan dictates now, or Missed if its
    cutoff has passed). [Q9]
  - Skipped: Undo (same rule). [ASSUMED]
  - Missed: Mark done (recorded as "Done late"). [ASSUMED]
- Skip removes the reminder's notification and cancels its later stages. [ASSUMED]
- Empty day: "Nothing scheduled" with a button to add a task. [ASSUMED]
- A banner on Today appears when notifications are off or precise alarms are
  not allowed, linking to setup; when precise alarms and the battery exemption
  are both off it says that unlock pop-ups may not work while the app is closed
  (Android then refuses to start the unlock watcher in the background). [ASSUMED]

### 3.2 Tasks [Q9]

- Lists active tasks with a one-line summary of schedule and plan, then paused
  tasks, and an "Archived" entry leading to archived tasks. [Q9 "Tasks tab"]
  [ASSUMED for layout]
- Add/edit task: name, notes, schedule (type, times, start date, N, end date),
  plan editor (add or remove stages, style, start time or offset, interval
  minutes), Show Later, Can't be swiped away. Pause/resume and archive are on
  the edit screen. [H] [Q8] [ASSUMED for layout]
- Validation (shown inline at the field when Save is tapped; nothing is saved until fixed): name
  required; at least one stage; stage order (P4); N within range; end date not
  before start date; several-times list 2 to 8 distinct times; one-off date not
  in the past. [ASSUMED]
- Leaving with unsaved changes asks to discard or keep editing. [ASSUMED]
- Empty list: a short explanation of what a task is and an "Add task" button.
  [ASSUMED]

### 3.3 Settings and setup

- Settings: day start [Q7], snooze duration [Q18], archive finished tasks
  (T7), notification defaults (Later button, can't be swiped away), setup
  checklist [Q11], app version [ASSUMED].
- Setup checklist, shown on first launch and reopenable from Settings [Q11]:
  1. Allow notifications (required; detected).
  2. Allow precise alarms (strongly recommended; detected; without it, see B3).
  3. Don't optimise battery for Bindii (strongly recommended; detected; opens
     Bindii's own battery usage page, where Unrestricted is chosen).
  4. Urgent reminders during Do Not Disturb (optional; opens the urgent
     notification category's settings where "Override Do Not Disturb" is
     switched on; detected). The Sony power-saving step was removed: the
     Xperia 1 IV has no such page.
  Each shows its current state. [Q11] [ASSUMED for detection and labels]

### 3.4 Debug build only

- A "Load sample tasks" action seeds the nine example tasks from `HANDOVER.md`
  §3.5. Not present in the build the owner uses daily. [H] [ASSUMED, read-back]

## 4. Data

- Tasks, plans, reminders and their event histories are stored only on the
  device. [Q12] [R8]
- History is kept indefinitely in v1. [ASSUMED]

## 5. States

- Empty states as in 3.1 and 3.2. Permission problems as in 3.1 banner and 3.3.
  The app is fully offline, so there is no network error state. Screens show
  content on first frame from local data; no loading spinners. [ASSUMED]

## 6. Look and accessibility

- Standard modern Android (Material 3) components and navigation; light and
  dark follow the system; no wallpaper-derived colours. [Q14]
- Accent `#56c4e8` in light mode; dark mode uses a lighter/darker variant of the
  same hue chosen for contrast. Text meets WCAG AA contrast (4.5:1 body) in
  both modes. [Q14] [ASSUMED for AA]
- Done reminders are visually de-emphasised (muted text); Missed reminders carry
  a visible "Missed" label in a warm (not red) tone. [Q14 "calm"] [ASSUMED for
  specific treatment]
- Touch targets at least 48dp. [Q14 "large tap targets"]
- TalkBack labels on all controls; layouts usable at 200% font scale; status is
  always conveyed by text, never colour alone. [ASSUMED]
- Visual direction chosen by the owner from previews. [Q15]

## 7. Non-goals (v1)

Google Play submission [H §7, ASSUMED, read-back]; data export [Q12]; sync and
accounts [ASSUMED, read-back]; widgets [ASSUMED, read-back]; iPhone [H]; natural
language task entry [H §3.6]; per-task day start [Q7].

## 8. Success criteria

- On the owner's phone, a reminder that fired while the phone was locked pops up
  on the next unlock after at least 3 hours locked. [H §6] [Q1] [ASSUMED for 3 h]
- On the emulator: all nine example tasks can be created and behave as
  described. [H §3.5] [Q1]
- Done, Later, Snooze and swipe are each recorded and visible in the reminder's
  history. [H §3.3] [Q18] [R8]

## 9. Process notes (not product requirements)

Recorded so the spec covers every intake decision: emulator-first testing with
one end-of-build phone test checklist [Q1]; no questions to the owner after the
read-back except the design pick and the phone test [Q15][Q16]; budget US$150,
stop and ask at 80% [Q17].
