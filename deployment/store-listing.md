# Play Store listing

Copy for the Google Play main store listing. Paste the text inside each block as
is (plain text; Play keeps the line breaks).

Voice: neutral, understated and matter-of-fact. Plain statements, light touch,
no exclamation marks or grand promises. British spelling.

## App name (30 max)

```
Bindii - Reminders That Stick
```

## Short description (80 max)

```
Reminders that come back each time you unlock your phone, until they're done.
```

## Full description (4000 max)

```
Most reminders go off once. If your phone is in another room at the time, the notification waits quietly in the shade and you find it hours later.

Bindii brings an unfinished reminder back each time you unlock your phone, until you mark it done. That is the main idea, and the rest of the app is built around it.

You choose how persistent each task is
Every task has a plan of up to five stages. Each stage starts at a time you set and uses one of three styles:
• Quiet: a silent notification in the shade. No sound, no pop-up.
• Unlock: pops up with sound each time you unlock your phone.
• Unlock + interval: pops up on each unlock, and again every few minutes while you're using your phone.

A morning tablet might start quietly at 8:00, pop up on every unlock from 9:00, and repeat every five minutes from 10:00. Something less pressing can stay a quiet note.

Handle it from the notification
• Done: marks it finished and stops further reminders for it.
• Snooze: no pop-ups for 15 minutes to 2 hours.
• Later: clears it for now; it returns at the next pop-up. Optional, per task.
• Swipe away: it returns at the next pop-up. You can also make a task's notification impossible to swipe away.

Schedules
• Daily
• Every few days (every 2 to 30, fixed to the calendar)
• Several times a day, at up to 8 set times
• One-off, on a date you choose
Add an end date for a course of medication, pause a task while you're away, and archive it when you no longer need it.

A clear record
Today shows what needs doing now, what's coming up and what's finished. Each reminder keeps its own history: when it popped up, when it was snoozed or swiped away, when it was marked done, or that it was missed. You can go back through earlier days to check whether something was done.

Private
Bindii has no internet access. There's no account, no ads, no analytics and no tracking. Your tasks stay on your phone and are included in Android's own backup.

Worth knowing
• While a reminder is waiting to pop up, Bindii shows a small "Watching for unlock" notification. Android requires it, and it disappears when nothing is due.
• A short setup screen covers notifications, precise alarms and battery settings so that reminders arrive on time. If you allow it, urgent reminders can also come through Do Not Disturb.
• Reminders keep working after a restart, an app update or a change of time zone.

The name comes from the bindii, a small burr that sticks until it's dealt with.
```

## Graphics

All PNGs are 24-bit with no alpha. Each has an SVG master beside it; export with
`scripts/store-graphics.sh`. Upload the phone screenshots in this order, so the
first two sit side by side as one picture.

| Slot | File | Size | Alt text (140 max) |
|---|---|---|---|
| App icon | `ic_launcher-playstore.png` | 512 x 512 | (none asked for) |
| Feature graphic | `feature_graphic.png` | 1024 x 500 | The Bindii burr mark beside the name Bindii and the tagline Reminders That Stick. |
| Phone 1 | `two-part_phone_graphics.page_1.png` | 2160 x 3840 | A quiet notification for Morning tablet at 08:00, and the start of a louder one at 09:00. |
| Phone 2 | `two-part_phone_graphics.page_2.png` | 2160 x 3840 | The 10:00 notification for Morning tablet, which pops up on unlock and every 5 minutes. |
| Phone 3 | `phone_graphics.unlock.png` | 2160 x 3840 | The Today screen just after unlocking, with Morning tablet popping up over today's reminders. |
| Phone 4 | `phone_graphics.history.png` | 2160 x 3840 | A reminder's plan and history: each stage, each pop-up, one swipe away, and Done at 10:07. |
| Tablet (7 and 10 inch) | `tablet_graphics.today.png` | 2160 x 3840 | The Today screen on a tablet: Morning tablet due now, then later reminders and those already done. |

`two-part_phone_graphics_full.png` is the two pages joined, for checking the
join; it is not uploaded.
