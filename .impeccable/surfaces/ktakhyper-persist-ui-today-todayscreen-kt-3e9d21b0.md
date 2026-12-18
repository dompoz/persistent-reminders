---
version: 1
slug: "ktakhyper-persist-ui-today-todayscreen-kt-3e9d21b0"
primary_target: "app/src/main/java/com/pinktakhyper/persist/ui/today/TodayScreen.kt"
related_targets: []
---

# Surface: Bindii Android app (Today, Tasks, Settings, Setup, Task editor, Reminder sheet)

Mode: Operate. Audience: one owner, glancing one-handed, often half-awake. Job: see what needs doing now, clear it, check what happened. Content: real tasks from HANDOVER.md §3.5.

## Direction contract

THESIS: Bindii is a wayfinding sign for your day: one band always says the single next thing to do. Refuses the category default of a flat list of equal cards with status chips.

OWN-WORLD: Sky-blue sign band (#56c4e8 light; deep steel-blue band in dark) carrying near-black type; white pictograms in near-black inset squares; monumental tabular time numerals; everything else is a pale cool ground ruled by 1dp hairlines; no shadows on content, no cards for rows.

STORY: The owner opens Bindii and instantly reads the lead band: what to do, why it is nagging, Done. Other active reminders hang beneath as compact bands, tap to expand. Below, later today and done in quiet rows. History is a day stepper away.

FIRST VIEWPORT: Top: date line with prev/next day. Then the lead band full width: pictogram square, stage line, task name at display size, reason line, Done (filled near-black pill) + Snooze (outlined). Directly beneath: compact bands (56dp tall, same blue at lower tint) for each other active reminder, tap expands in place. Then "Later today" and "Done" sections of hairline rows with big times left. Bottom navigation: Today, Tasks, Settings. FAB for add task only on Tasks.

FORM: Challenger "Next Sign" (airport overhead wayfinding), position 4 on the dealt hand, chosen by owner over assigned "Tide Table". seed:c1871bc2302e8252. Signature move: the band stack; when a reminder is done the band slides away and the next one rises into the lead slot (one authored motion).

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
