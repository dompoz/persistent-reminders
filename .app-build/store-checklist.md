# Google Play readiness (not submitted; for a human to complete)

| Item | Status | Notes |
|---|---|---|
| Release signing (`keystore.properties`, upload key) | not done | Copy the pattern from uv-australia-app; never commit the keystore. |
| Foreground service declaration (specialUse) in Play Console, with demo video | not done | Justification text is in `strings.xml` (`fgs_special_use`); review can take weeks and may be rejected (HANDOVER §7). |
| `USE_EXACT_ALARM` not declared | done | Only `SCHEDULE_EXACT_ALARM`, which needs no declaration. |
| Battery optimisation | done | The app opens the settings list; it does not request `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (restricted on Play). |
| Data safety form | done | Submitted via API (`dataSafety`): no data collected or shared. |
| Privacy policy URL | drafted | `docs/index.html`; needs hosting (GitHub Pages) and the URL entered in Play Console. |
| Store listing text (title, short and full description) | done, uploaded | `deployment/store-listing.md`. |
| Store screenshots and feature graphic from the real build | drafted | Feature graphic, four phone graphics (the first two form one picture) and one tablet graphic in `deployment/`; order and alt text in `deployment/store-listing.md`. Uploaded to Play via `scripts/play-listing.py`. The tablet graphic is a 640dp-wide capture on the phone emulator, not the tablet AVD, and Play's guidance for large screens mentions a minimum of four screenshots. The feature graphic repeats the icon's mark, which Play's guidance advises against. |
| Target API level | done | targetSdk 36. |
| Content rating questionnaire | not done | |
| Application id | done | `com.pinktakhyper.bindi_reminders` (debug adds `.debug`). |
| Requirements re-checked against current Play policy | unknown | Policies change; re-check before submitting. |
