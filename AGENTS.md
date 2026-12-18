# Bindii (Persistent Reminders): Agent Memory

Android reminder app (Kotlin + Jetpack Compose) with per-task
multi-stage notification escalation, including re-notification on screen unlock.
Personal use first, Google Play release planned.

## Branding
- Product name: **Bindii**. Tagline: "Reminders That Stick". Play Store title: "Bindii - Reminders That Stick".
- "Persist" was the placeholder name. It survives only in internal identifiers (package `com.pinktakhyper.persist`; applicationId `com.pinktakhyper.bindi_reminders`, since Android IDs cannot contain a hyphen; `PersistApp`, `PersistDatabase`, `PersistRoot`, `PersistTheme`, `Theme.Persist`, `persist.db`, `ic_stat_persist`, log tag `Persist`). Never show it to the user. Do not rename these without the owner asking: the applicationId and database name identify the installed app and its data.
- Icon master: `deployment/bindii-app-icon.svg`; `deployment/ic_launcher-playstore.png` is its 512px export (`rsvg-convert -w 512 -h 512`). The launcher vectors in `app/src/main/res/drawable/ic_launcher_*.xml` reuse the master's path; change them together. See DESIGN.md, "App icon".
- Play listing: copy, upload order and alt text are in `deployment/store-listing.md`. The graphics are SVG masters in `deployment/` that place real captures from `deployment/captures/`; see DESIGN.md, "Store graphics".

## Start here
`SPEC.md` is the product spec (it supersedes HANDOVER.md section 3). `HANDOVER.md`
holds the platform research and findings (sections 4, 5, 10, 11). `DESIGN.md` is the
design system. `.app-build/` holds the build process record (intake, plan, ledger,
evaluator verdicts, phone test checklist).

## Status
The app is built (Kotlin + Compose, Room, foreground service). `spike/` is the
throwaway feasibility module; see `.app-build/` for the build process artifacts,
and `SPEC.md`, `DESIGN.md`, `PRODUCT.md`.

## Build & run
- `./build.sh` (default `build`): debug APK and release AAB. Outputs: `app/build/outputs/apk/debug/app-debug.apk`, `app/build/outputs/bundle/release/app-release.aab`.
- `./build.sh test`: `./gradlew :app:testDebugUnitTest`.
- `./build.sh deploy [device]`: build and `adb install -r` the debug APK (never uninstalls; keeps reminders), then launches the app.
- `./build.sh deploy-release [device]`: release build; needs `keystore.properties` (unsigned otherwise).
- `scripts/ui.sh tap|tapdesc|has|dump|shot|unlock|lock [arg]`: adb UI helper; emulator PIN is 1234.
- `scripts/store-graphics.sh [svg-name ...]`: exports the Play listing PNGs from the SVG masters in `deployment/` (needs `rsvg-convert` and `magick`).
- `scripts/store-seed.sh [YYYY-MM-DD]`: replaces all tasks in the debug build on a rooted emulator with the neutral demo tasks used in the store captures. It wipes that install's tasks and history.
- Store captures: on the `Play_Store_Screenshot_Phone` AVD, `adb shell wm size 2160x3840` with `wm density 960` gives 2x captures of the same layout; set the clock with `adb shell date` to walk a plan through its stages, and use SystemUI demo mode for a clean status bar. Reset `wm size` and `wm density` afterwards.

## Code map
Under `app/src/main/java/com/pinktakhyper/persist/`:
- `domain/`: pure planning (TaskDay, Planner, Validation).
- `data/`: Room entities/DAOs, Repository, SettingsStore.
- `engine/`: `ReminderEngine.reconcile` is the single entry point; WatchService foreground service with runtime USER_PRESENT receiver; receivers for alarms, notification actions, boot/time changes; AndroidPlatform.
- `ui/`: Compose screens: today, tasks, editor, settings, setup.
- `src/debug` (`app/src/debug`): sample tasks.

## Environment
- Android SDK: `~/Android/Sdk` (android-35, android-36, emulator, cmdline-tools). `adb` and `java` on PATH; no system `gradle`, so use a Gradle wrapper.
- Target device: Sony Xperia 1 IV (Android version to be confirmed with `adb shell getprop ro.build.version.release`).
- Sibling project with reusable conventions (build.sh, signing, Compose setup): `~/Documents/My Projects/uv-australia-app`.

## Conventions
- Never commit unless the owner explicitly asks.
- Never put `keystore.properties`, `*.jks` or `local.properties` under version control.
- USER_PRESENT is delivered twice per unlock on API 37; WatchService debounces 2 s.
- setOngoing does not prevent swiping on Android 14+; non-swipeable notifications are re-posted silently from their delete intent.

## Google Play
- Package: `com.pinktakhyper.bindi_reminders` (app exists in Play Console).
- API credentials: `~/.config/google-play/service-account.json`, shared across
  apps; see `~/.config/crush/CRUSH.md`. Use `~/.local/share/play-tools/bin/python`.
  Never copy the key into this repo.
- Listing copy and graphics: `deployment/store-listing.md`. Publishing checklist:
  `~/Documents/My Projects/playstore-publishing-checklist.html`.
