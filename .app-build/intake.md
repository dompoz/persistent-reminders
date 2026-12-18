# Intake log

Source brief: HANDOVER.md (product spec, research, open questions in 3.6).
Platform settled by brief: native Android app, sideloaded on Sony Xperia 1 IV, Play-compatible where cheap.

## Round 1 (asked 2026-12-15)
Q1 Real-device test: build/test on emulator, one phone test at end with checklist. -> YES
Q2 Stage timing: clock times for once-daily tasks, offsets after each dose for multi-dose. -> YES
Q3 Instance end: missed at next day start; multi-dose instance missed when next dose of same task is due. -> YES
Q4 Overlap: separate pop-up per task, each with Done. -> YES
Q5 Late night: unfinished keeps popping on unlock until day start. -> YES
Q6 Every-other-day: anchored to chosen start date, calendar-fixed, skips do not shift. -> YES
Q7 Day start: single global setting (default 4 AM). -> YES
Q8 Optional end date; pause/resume; archive keeps history. -> YES
Q9 Main screen: Today list (time order, statuses), tap to done/undo/skip, step back through history, Tasks tab. -> YES
Q10 Plan edits apply to today's not-done instance. -> YES
Q11 First-launch setup checklist (notifications, exact alarms, battery opt, Sony power saving exception, optional DND bypass), reopenable in Settings. -> YES
Q12 No internet, no tracking, standard Android backup, no export in v1. -> YES
Q13 Name "Persist". -> YES
Q14 Look: standard modern Android (Material 3), light/dark following system, calm, large targets. -> YES WITH CHANGE: no wallpaper colours; accent #56c4e8 in light mode (adapt for dark).
Q15 Design choice -> `preview` (user picks from direction options before building).
Q16 Hands-off after read-back except phone test (and the design pick from Q15). -> YES
Q17 Budget US$150, stop and ask at 80%. -> YES. User note: Crush cost estimate trusted for all providers; Gemini cost estimate not yet verified by user.

## Round 2 / read-back (asked 2026-12-15)
Read-back presented (full summary of decisions, assumptions, non-goals, US$150 budget, roster Opus 5.5 / DeepSeek Flash / Gemini 4 Neon / GLM-5.4, preview design round).

User reply: "Everything looks good." Approved everything. Added one feature:

Q18 (user-initiated) Snooze: a button that temporarily pauses unlock and interval pop-ups for a task for a short time. User unsure of naming, duration, or whether it crowds the notification; controller may decide or push back.
Controller decision (recorded, user delegated): include it.
- Named "Snooze" (not "pause", which already means pausing a whole task per Q8).
- Notification button label "Snooze 1 h"; duration is one global setting (default 60 min; choices 15/30/60/120 min).
- Android allows 3 notification action buttons: Done, Later (if enabled for the task), Snooze. Fits without crowding.
- Snooze is also available from the instance sheet in the app, with a duration choice.
- During snooze: no unlock or interval pop-ups for that instance; the notification stays in the shade as a quiet entry showing "Snoozed until HH:MM". At snooze end, the next unlock (or the interval, if the screen is on) pops it again. A later stage starting during snooze does not override the snooze.
- Snooze never extends past the instance's missed cutoff.

CONFIRMED 2026-12-15.

## Design direction (Q15 preview round, 2026-12-15)
User chose "Next Sign" (airport-wayfinding band) on the decision page. Note from user: "I like the simplicity and cleanness of Next Sign. If you could find a way to effectively present multiple active reminders (maybe one as the large band, the rest as small bands underneath that can be expanded by tapping on them?) I'd be happy with that. If you feel you can't ... then Tide Table is my second choice."
Controller decision: Next Sign with a band stack: the lead active reminder as the large band; other active reminders as compact bands beneath, each tappable to expand (swaps into/expands in place with its own Done/Snooze). Feasible; Tide Table not needed.
