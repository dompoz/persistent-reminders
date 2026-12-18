# Foreground service declaration (Play Console)

Play Console, Policy and programs, App content, Foreground service permissions.
Declare one type: **Special use** (`FOREGROUND_SERVICE_SPECIAL_USE`, service
`WatchService`). Paste the text inside each block as is.

## Foreground service type

Special use. No other type fits: the service does not play media, track
location, sync data or run a long task. It exists only to receive the screen
unlock broadcast.

## Describe the special use (the "subtype", 1000 max)

```
Bindii is a reminder app. Its core feature re-shows an unfinished reminder each time the user unlocks the phone, until the user marks it done. Android delivers the unlock broadcast (ACTION_USER_PRESENT) only to receivers registered at runtime by a running process, and it cannot be declared in the manifest. The foreground service keeps that runtime receiver alive so unlock events are not missed.

The service runs only while a reminder the user has scheduled with an unlock-based stage is outstanding. It stops itself as soon as nothing is due. It does no network, location, media or background data work.
```

## Why the app needs it, and why alternatives do not work (1000 max)

```
Unlock-triggered reminders are the app's main purpose, so this is user-visible, user-initiated functionality. The user creates a task, picks an "Unlock" or "Unlock + interval" stage and a start time, and expects a pop-up each time they unlock the phone after that time.

Alternatives were considered. AlarmManager and WorkManager fire at set times and cannot respond to an unlock. A manifest-declared receiver cannot receive ACTION_USER_PRESENT. A notification listener or accessibility service would need far broader access than a reminder app should have. Without a running foreground service, the process is frozen or killed and the unlock is missed, so the reminder is silently lost.

While active, the service shows a low-priority, silent, ongoing notification titled "Watching for unlock" that tells the user how many reminders will pop up. It disappears when no reminder is outstanding.
```

## Impact if the service is delayed or interrupted (500 max)

```
The user misses the unlock pop-up for an unfinished reminder. For time-sensitive tasks such as taking medication, that defeats the purpose of the app. Quiet-stage and time-based notifications still fire through exact alarms, but the unlock-based re-notification does not.
```

## Demo video

Play asks for a link to a video (YouTube, unlisted is fine) that shows the
feature and why it needs a foreground service. Aim for 60 to 90 seconds, screen
recorded on the Xperia, with voice-over or on-screen captions. Do not show
personal data; use the sample task.

Shot list:

1. **Setup, about 10 s.** Open Bindii. Show the task "Morning tablet" with its
   plan: a quiet stage and an Unlock stage starting a minute from now. Caption:
   "Each task has stages; this one pops up on every unlock."
2. **Foreground service notification, about 10 s.** Pull down the shade and show
   the "Watching for unlock" notification (1 reminder will pop up when you
   unlock). Caption: "While a reminder is outstanding, Android shows this
   notification. The app is waiting for the unlock event."
3. **Core behaviour, about 20 s.** Lock the phone, wait for the start time,
   unlock. The Morning tablet pop-up appears with sound. Caption: "Unlocking
   brings the reminder back."
4. **Repeat, about 10 s.** Lock and unlock again without marking it done; it
   pops up again. Caption: "It returns each unlock until marked done."
5. **Completion, about 15 s.** Tap Done on the pop-up. Pull down the shade and
   show that "Watching for unlock" is gone. Caption: "Once nothing is due, the
   service stops and the notification disappears."
6. **Closing, about 5 s.** Caption: "No internet access, no account, no data
   leaves the device."

Recording tip: `adb shell screenrecord /sdcard/demo.mp4` (180 s limit), then
`adb pull /sdcard/demo.mp4`. Release build matches the Play version; use
`./build.sh deploy-release`.
