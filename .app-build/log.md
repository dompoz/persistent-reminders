# Dispatch log

## Phase 0 pilot (2026-12-15)
- Grant: gemini/gemini-4-neon (evaluator), zai/glm-5.4 (reviewer) approved 12h.
- pilot.sh: git/node/npm/java/adb/kvm OK. pilot.sh reports emulator/sdkmanager missing from PATH, but ~/Android/Sdk has emulator, cmdline-tools, AVDs Play_Store_Screenshot_Phone (android-37.1) and _Tablet (android-35). No device attached.
- Neon pilot: OK (read PNG correctly, node v22.23.5, adb 1.0.41).
- GLM-5.4 pilot: OK (bash ls + git status).
- Cross-family evaluation available.

| time | role | model | task | outcome |
|---|---|---|---|---|
| 11:45 | evaluator pilot | gemini-4-neon | view PNG, node/adb | ok |
| 11:45 | reviewer pilot | glm-5.4 | ls, git status | ok |
| 12:05 | spec check | gemini-4-neon | SPEC vs intake | 39 findings, all fixed |
| 12:20-12:50 | controller | opus-5.5 | feasibility spike on emulator (API 37) | premise holds; findings in HANDOVER.md §10 |
- Deviation: AGENTS.md forbids commits without owner request; checkpoints use git staging (git add) instead of commits; worker diffs = git diff (unstaged vs index).
| 13:05 | worker W1 | deepseek-v4-flash | domain planner + 21 tests | done, verified, accepted first try |
| 13:12 | controller | opus-5.5 | data layer, engine, service, receivers, all screens (C tasks) | compiles; manual smoke: create task -> pop, unlock -> pop, Done -> service stops |
| 13:16 | worker W2 | deepseek-v4-flash | engine tests (19, Robolectric + fake platform) | done, verified, accepted |
| 13:30 | worker W4 | deepseek-v4-flash | debug sample tasks + 5 tests | done, verified, accepted |
| 13:40 | worker W5 | deepseek-v4-flash | build.sh + AGENTS.md | done; controller moved keystore check before build |
| 13:50 | evaluator M1 r1 | gemini-4-neon | M1 eval | 4 pass 2 fail; 8 findings (2 P1, 5 P2, 1 P3) all fixed by controller (pop spacing queue, due time on bands, contrast split primary/band, insets, double-save guard, NumberField, P3 resolved by spec wording) |
| 14:25 | evaluator M1 r2 | gemini-4-neon | M1 re-eval | 4 pass 2 fail: unlock/resume race (silent repost cut heads-up), Quiet lead lacked style text; ordering & row squeeze. Fixed: skip identical silent reposts, Quiet label, ordering by time, 2-line rows, action icons |
| 14:50 | evaluator M1 r3 | gemini-4-neon | M1 re-eval | 6/6 pass, rubric 3s; F1-F6 flipped |
| 15:00 | controller | opus-5.5 | M2 prep: urgency-first lead band (spec 3.1 updated), TodayModel test; self-checked swipe/non-swipeable/skip | ok |
- Cost checkpoint 15:05: US$36.44 total (controller 27.98; Neon evals ~8.4; Flash workers ~0.03; GLM pilot 0.01).
| 15:35 | evaluator M2 r1 | gemini-4-neon | M2 eval | 7 pass 1 fail (F14 stale validation P1); 6 findings fixed (live validation, stage-named errors, FlowRow band actions, sheet columns, 48dp Details, status wording + date) |
| 15:55 | evaluator M2 r2 | gemini-4-neon | M2 re-eval | 8/8 pass, F7-F14 flipped; 3 minor findings fixed (segment overflow at 2.0, past one-off on edit, sheet spacing) |
| 16:12 | controller | opus-5.5 | M3 self-check: banner, snooze label 30 min, reboot -> BOOT_COMPLETED ~65s -> FGS allowed -> pop | ok; M2 flipped after evaluator reformatted evidence (one path per assertion) |
| 16:11 | reviewer | glm-5.4 | final code/security review (30 min cap) | dispatched |
| 16:13 | reviewer | glm-5.4 | final review | FAILED: zai account has insufficient balance. Fallback: fresh gemini-4-neon code-review instance (cross-family vs controller, same family as evaluator) |
| 16:50 | controller | opus-5.5 | triage+fix all 20 code-review findings; +8 regression tests (55 pass); lint 0 errors | done |
| 17:05 | evaluator M3 r1 | gemini-4-neon | M3 eval | 5 pass 1 fail (F17 boot pop on PIN device: BOOT_COMPLETED arrives after first unlock); fixed: BOOT trigger pops when unlocked; day-start stale notifs already fixed by review fixes (+2 tests, 57 pass); setup checkbox a11y; wording |
| 17:45 | evaluator final r1 | gemini-4-neon | whole-app walkthrough | 20/20 pass; F15-F20 flipped; 1 P2 (started clock-time reminder kept stale start on day-start/plan edit) fixed: only multi-dose keeps started dose time; +2 tests (58) |
| 18:15 | evaluator final r2 | gemini-4-neon | confirmation | P2 fixed, smoke 7/7; P3 (edit created past dose) fixed + test (59) |
