# Phone test checklist (Sony Xperia 1 IV)

About 15 minutes of hands-on, plus a few hours of the phone sitting locked.
Ask Crush to run the "install" step for you if you like; everything else is on the phone.

## 1. Install (on the computer)
1. On the phone: Settings > About phone > tap Build number 7 times; then Settings >
   System > Developer options > turn on USB debugging. Plug in the USB cable and
   accept the "Allow USB debugging" prompt.
2. In the project folder run `./build.sh deploy`. It installs **Persist (debug)**
   and opens it. (This debug build has a "Load sample tasks" button in Settings.)
3. Note the Android version: `adb shell getprop ro.build.version.release`.

## 2. Setup checklist (on the phone)
Work through every item on the first screen until each shows Done:
- Allow notifications.
- Allow precise alarms.
- Don't optimise battery: the button opens Persist's own battery page; tap the arrow next to
  "Allow background usage" and choose Unrestricted.
- Also check Stamina mode's "Prefer battery time" is off (the Sony power-saving step was removed).
- Optional: Pop up during Do Not Disturb > turn on Override Do Not Disturb.

## 3. Quick checks (5 minutes)
- Create a task "Test" > Daily > Stage 1 = Unlock, start a few minutes from now. Save.
  When it starts while you're looking at the phone, a pop-up appears.
- Lock the phone, wait 10 s, unlock: it pops again. Repeat twice.
- Swipe the notification away; lock and unlock: it pops again.
- Tap Done on the notification: it disappears and Today shows "Done at HH:MM".

## 4. The real test (leave it for 3+ hours)
1. Create a task "Overnight test" > Daily > Stage 1 = Unlock, start 10 minutes from now.
2. Lock the phone and leave it untouched (charging or not, as you normally would) for at
   least 3 hours.
3. Unlock. **Expected: a pop-up for "Overnight test" within a few seconds of unlocking.**
4. Open Persist, tap the reminder, and look at its History (it lists when each stage
   started and every pop-up).

## 5. Report back
Tell Crush:
- Android version (from step 1.3).
- Did step 4.3 pop up? If not, roughly how long was it locked, and was Stamina/battery
  saver on?
- Anything odd in step 3.

If 4.3 fails, connect the phone and ask Crush to collect `adb logcat` output for
"Persist" and "WatchService"; that tells us whether Sony stopped the watcher.

Optional extras: the same with Stamina mode on; a Repeat stage at 5 minutes with the
screen kept on (check the sound still plays on later repeats; Android 15+ may soften
repeated sounds).
