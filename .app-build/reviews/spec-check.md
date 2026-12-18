# Spec Review

## 1. Contradictions

- **S1.** `SPEC.md` §2.4 N5 claims Snooze clears a non-swipeable notification, conflicting with `intake.md` Q18 (and `HANDOVER.md` §3.3):
  - `SPEC.md` §2.4 N5: `"Can't be swiped away" option: the notification can only be cleared with Done, Later, or Snooze.`
  - `intake.md` Q18: `During snooze: no unlock or interval pop-ups for that instance; the notification stays in the shade as a quiet entry showing "Snoozed until HH:MM".`
  - `HANDOVER.md` §3.3: `Non-swipeable option, per task: the notification cannot be swiped away; the only ways out are Done (completed, no more re-notification) or Later (not completed, continues on the schedule).`

- **S2.** `SPEC.md` §2.1 T2 requires "Every N days" tasks to have a time of day without allowing "no time: uses day start", conflicting with `HANDOVER.md` §3.5 and §3.7:
  - `SPEC.md` §2.1 T2: `Daily at one time of day (or no time: uses day start).` / `Every N days (N >= 2) at one time of day, anchored to a chosen start date; the pattern is fixed to the calendar and a missed day does not shift it.`
  - `HANDOVER.md` §3.5: `| Meditate | daily or every other day | quiet from day start, then Unlock starting at 3 PM |`
  - `HANDOVER.md` §3.7: `It is the start time for any stage the user does not give an explicit time, which is the case for several of the examples above (Lexapro and Finasteride quiet stage, Meditate quiet stage, Weigh myself, Buy t-shirt).`

## 2. Untraced requirements

- **S3.** `SPEC.md` §2.1 T4 (`A task can be paused (no new reminders, any active reminder for it stops nagging) and resumed. [Q8]`): `intake.md` Q8 states only `pause/resume` and does not support the rule that pausing stops an already-active reminder from nagging.
- **S4.** `SPEC.md` §2.1 T5 (`An archived task can be restored. [Q8]`): `intake.md` Q8 states only `archive keeps history` and does not support restoring an archived task.
- **S5.** `SPEC.md` §2.1 T6 (`"Show Later button" (default off) ... [H]`): `HANDOVER.md` §3.3 describes the Later button only as `(optional per task)` and does not specify default off.
- **S6.** `SPEC.md` §2.2 P2 (`N is set per stage, default 5 minutes, range 1 to 120.` under `Styles [H]`): `HANDOVER.md` §3.2 leaves scope undecided (`per stage or per task; default 5 minutes`) and specifies no `1 to 120` range.
- **S7.** `SPEC.md` §2.2 P3 (`A stage with no time uses day start.` and `The first stage defaults to +0.` under `Stage starts [Q2]`): `intake.md` Q2 specifies only clock times for once-daily tasks and offsets for multi-dose tasks. It does not support the `+0` default (nor does `HANDOVER.md`, which uses `+0` only in an example), and `no time uses day start` traces to `[H]` (§3.7), not `[Q2]`.
- **S8.** `SPEC.md` §2.3 R2 (`Statuses: Upcoming (before its first stage), Active (a stage has started, not done), ... [H][Q9][Q18][ASSUMED for Skipped, read-back]`): neither `HANDOVER.md` §3.3 (which uses a single `pending` status), `Q9`, nor `Q18` defines separate `Upcoming` and `Active` statuses, and `[ASSUMED]` is explicitly scoped only to `Skipped`.
- **S9.** `SPEC.md` §2.3 R6 (`Editing a task's plan or options applies to today's reminders that are not yet done, skipped or missed. Editing the schedule affects only reminders not yet started. [Q10]`): `intake.md` Q10 states only `Plan edits apply to today's not-done instance` and does not support per-task options edits or the rule for schedule edits.
- **S10.** `SPEC.md` §2.4 N5 (`the notification can only be cleared with Done, Later, or Snooze. [H]`): `HANDOVER.md` §3.3 does not mention Snooze (introduced in Q18).
- **S11.** `SPEC.md` §3.1 Today (under heading `[Q9]`): the bullet `Empty state: "Nothing today" with a button to add a task.` has no tag and is not supported by Q9; `next day` controls, `date picker`, `plan with the current stage highlighted`, and `Snooze` are not supported by `[Q9]` or the narrowly scoped `[ASSUMED for future days]` / `[ASSUMED for the event history]` tags (`Snooze` traces to `[Q18]`).
- **S12.** `SPEC.md` §3.2 Tasks (under heading `[Q9]`): the task-list layout bullet (`Lists active tasks with a short summary of schedule and plan; a section for paused tasks; archived tasks behind an "Archived" entry.`) and empty-state bullet (`Empty state explains what a task is and offers "Add task".`) have no tags and are not supported by Q9 (`Tasks tab`); `reorder stages` and `Validation messages inline` are not supported by `[Q9]` or `[ASSUMED for unsaved prompt]`.
- **S13.** `SPEC.md` §3.3 Settings and setup (under heading `[Q11]`): the bullet `Settings: day start, snooze duration, setup checklist, about.` has no tag; `Q11` covers only the setup checklist (`day start` traces to `[Q7]`, `snooze duration` to `[Q18]`, and `about` has no source in `intake.md` or `HANDOVER.md`).
- **S14.** `SPEC.md` §4 Data (`Tasks, plans, reminders and reminder events are stored on the device. [Q12]`): `intake.md` Q12 does not mention storing `reminder events` (introduced as `[ASSUMED]` in §3.1).
- **S15.** `SPEC.md` §6 Look and accessibility (`Done reminders look quietly finished; Missed is clearly marked but not alarming. [Q14]`): `intake.md` Q14 does not specify visual styling for Done or Missed reminders.
- **S16.** `SPEC.md` §7 Non-goals (`Google Play submission; data export, sync, accounts; widgets; iPhone; natural language entry; per-task day start. [Q7][Q12][read-back]`): `[read-back]` is not one of `[Qn]`, `[H]`, or `[ASSUMED]`; `Google Play submission`, `iPhone`, `natural language entry`, and `widgets` are not supported by `[Q7]` or `[Q12]`, and `widgets` does not appear in `intake.md` or `HANDOVER.md`.
- **S17.** `SPEC.md` §8 Success criteria (`Done/Later/Snooze/swipe are each recorded and visible in Today's history. [H]`): `HANDOVER.md` §3.3 does not include `Snooze` (from Q18) and does not require `Later` to be recorded in history.

## 3. Missing decisions

- **S18.** `intake.md` Q18 (`Snooze is also available from the instance sheet in the app, with a duration choice.`): `SPEC.md` §3.1 lists `Snooze` in the detail sheet actions but omits the duration choice.
- **S19.** `intake.md` Q6 (`Every-other-day: anchored to chosen start date, calendar-fixed, skips do not shift.`): `SPEC.md` §2.1 T2 states only `a missed day does not shift it`, omitting user-initiated skips.
- **S20.** `HANDOVER.md` §4.4 (`If the user revokes it [SCHEDULE_EXACT_ALARM], the system deletes the app's exact alarms without sending a broadcast, so check on every app open and when rescheduling. The system does send ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED on grant; handle it by rescheduling.`): `SPEC.md` does not cover rescheduling alarms on app open after exact-alarm revocation or automatically rescheduling when exact-alarm permission is granted.
- **S21.** `intake.md` Q1 (`Real-device test: build/test on emulator, one phone test at end with checklist.`): `SPEC.md` §8 covers one locked-phone unlock check on the owner's phone but omits emulator build/testing and the end-of-build phone test checklist.
- **S22.** `intake.md` Q16 (`Hands-off after read-back except phone test (and the design pick from Q15).`): no coverage in `SPEC.md`.
- **S23.** `intake.md` Q17 (`Budget US$150, stop and ask at 80%.`): no coverage in `SPEC.md`.

## 4. Vagueness

- **S24.** `SPEC.md` §2.1 T2, §2.2 P3, §3.1: T2 gives single-time schedules a "time of day" while P3 gives each stage its own clock time, and Today shows each reminder's "scheduled time" in time order. A tester cannot determine whether single-time tasks have a separate schedule time field from stage times, how conflicts are resolved, which time appears in Today, or how ties (e.g., multiple tasks at 04:00 day start) are ordered.
- **S25.** `SPEC.md` §2.2 P3, P4, §2.3 R7: does not define how stage clock times between 00:00 and day start (e.g., 01:00 with a 04:00 day start) are ordered by P4's "strictly increasing" rule, or how a multi-time stage offset extending past the next day start behaves.
- **S26.** `SPEC.md` §2.1 T4, T5: does not specify what status an active reminder takes when its task is paused or archived, whether its notification is removed, what happens to active reminders on archive, or whether resuming mid-day creates/restarts today's reminder.
- **S27.** `SPEC.md` §2.3 R2, §3.1: `Skip` and `Skipped` have no specified behaviour—a tester cannot check which statuses allow skipping, whether skipping cancels active notifications and later stages, or whether a skipped reminder can be undone.
- **S28.** `SPEC.md` §2.4 N3, §3.1: does not specify which statuses allow Snooze in the detail sheet (e.g., Quiet stage, Upcoming, already Snoozed), whether an active snooze can be cancelled or replaced early, or whether a snooze expiring while the screen is already unlocked triggers a pop-up immediately or waits a full interval N (or next lock/unlock).
- **S29.** `SPEC.md` §2.3 R6, §3.3: does not specify whether editing an active or snoozed reminder's plan immediately pops up or cancels an active snooze, what "not yet started" means for schedule edits (before first stage vs before day start), or how changing the global `day start` setting affects today's reminders and historical day grouping.
- **S30.** `SPEC.md` §3.1, §2.3 R2, §8: `Past days are read-only except Undo/marking Done on a missed reminder, which is recorded as "Done late at HH:MM"` does not define what `Undo` does on a past day, omits `Done late at HH:MM` from R2's status list, omits date display when completed on a later day, and leaves unspecified whether repeated unlock/interval pop-ups are logged individually in the reminder event history.
- **S31.** `SPEC.md` §3.2, §2.2 P4: `reorder stages` in the plan editor has no defined behaviour given P4's strictly increasing stage start times (e.g., whether reordering swaps times, swaps styles, or is blocked), and `Validation messages inline` does not enumerate all validation rules and bounds (e.g., upper bound for N, end date before start date, empty multi-time list).
- **S32.** `SPEC.md` §3.3: `If a required permission is later revoked, Today shows a banner linking to setup.` does not define which checklist items are "required" (exact alarms degrade per B3, battery optimisation is unmarked, Sony power-saving cannot be detected, and only DND is marked optional).
- **S33.** `SPEC.md` §5: `Loading is effectively instant; show nothing jumpy.` has no measurable latency threshold or testable UI criteria.
- **S34.** `SPEC.md` §6: `calm, uncluttered`, `adapted for dark mode` (no dark accent colour or contrast ratio), `Done reminders look quietly finished`, and `Missed is clearly marked but not alarming` are subjective and cannot be verified by a tester.
- **S35.** `SPEC.md` §8 and §1: `also after several hours locked` specifies no minimum lock duration for acceptance testing, and `where that is cheap to avoid` provides no objective pass/fail threshold.

## 5. Over-specification

- **S36.** `SPEC.md` §1 (`no USE_EXACT_ALARM; foreground service type specialUse`): prescribes Android manifest permission and Foreground Service type API identifiers rather than the product-level Play Store compatibility constraint.
- **S37.** `SPEC.md` §2.5 B3 (`on every unlock it works out which stage should be active from the clock`): prescribes an internal clock-recomputation algorithm rather than the user-facing requirement that unlock pop-ups reflect the stage due at the current time.
- **S38.** `SPEC.md` §2.5 B4 (`If the background watcher is killed, a periodic check (about every 15 minutes) restarts it.`): prescribes an internal watchdog architecture and polling cadence rather than a user-facing reliability requirement.
- **S39.** `SPEC.md` §2.5 B6 (`No internet permission`): prescribes an Android manifest permission instead of the product requirement that the app operates offline without network access.

## Controller resolution (2026-12-15)

All 39 findings addressed in a rewrite of SPEC.md:
- S1/S10: N5 now: only Done and Later remove a non-swipeable notification; Snooze keeps it as a quiet entry.
- S2/S24/P7: schedule no longer carries its own time; the first stage's start is the scheduled time; only the first stage may omit a time (uses day start).
- S3-S17: tags corrected; unsupported specifics re-tagged [ASSUMED] with scope.
- S18-S23: Snooze duration choice in sheet; skips do not shift; B3 rescheduling on permission change; process notes section 9.
- S24-S35: behaviours defined (pause/archive effect, Skip, Snooze in sheet, expiry while unlocked, edit effects, day-start change, event history, validation list, required vs recommended checklist items, measurable criteria).
- S36-S39: implementation terms removed from product requirements (moved to plan.md).
