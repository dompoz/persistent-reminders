# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack

delegated: Kotlin + Jetpack Compose (Material 3), Room, AlarmManager, a
`specialUse` foreground service. Chosen by the builder to match the owner's
sibling project (`uv-australia-app`) and because unlock detection needs a native
runtime receiver; recorded in `.app-build/plan.md`.

## Users

One person, the owner, on a Sony Xperia 1 IV. Uses it several times a day for
pills (Lexapro, Finasteride, antibiotics, antipyretics) and small personal tasks
(meditate, weigh myself, bring laptop, ask about payment). The phone is often
locked and out of reach when a reminder first fires.

## Product Purpose

Bindii reminds the owner of recurring and one-off tasks with a per-task
escalation plan, and makes an unfinished reminder pop up again every time the
phone is unlocked. Success: a dose that fired while the phone was in another
room is impossible to miss on the next unlock, and the owner can later see
exactly what happened to each reminder (done at a time, swiped away, snoozed,
missed).

## Positioning

Other reminder apps re-notify on a fixed timer, so a reminder that fires while
the phone is locked sits silently in the shade. Bindii keys re-notification off
screen unlock, with optional interval nagging while the screen stays on.

## Operating Context

- Most interaction happens in the notification itself: Done, Later, Snooze,
  swipe. The app is opened briefly to check today, review history, or edit tasks.
- Glanced at one-handed, often first thing in the morning or late at night.
- Notification styles: Quiet, Unlock, Unlock + interval; day start default 04:00.

## Capabilities and Constraints

See `SPEC.md`. No internet, no tracking, single device, sideloaded; avoid
choices that would block a later Google Play release.

## Brand Commitments

- Name: Bindii (after the bindii burr, *Soliva sessilis*: small, and it sticks
  until you deal with it). Replaces the placeholder "Persist".
- Tagline: "Reminders That Stick". Play Store title: "Bindii - Reminders That
  Stick" (29 of the 30 characters allowed).
- Icon: a white stylised bindii achene on the accent colour. It is a heart whose
  tip is drawn out into the barb, with a narrow notch on each side that sets the
  small upper lobes apart from the wings. Master: `deployment/bindii-app-icon.svg`.
- Standard modern Android (Material 3) look, light and dark following the
  system. No wallpaper-derived (dynamic) colour.
- Accent `#56c4e8` in light mode, adapted for dark mode.
- Calm, clear, uncluttered; large tap targets. Done looks quietly finished;
  Missed is clearly marked but not alarming.

## Evidence on Hand

The nine real example tasks in `HANDOVER.md` §3.5 (usable as demo content).
The icon master is `deployment/bindii-app-icon.svg`; there is no wordmark yet.

## Product Principles

1. The notification is the product; the app is the logbook.
2. Every reminder's fate is recorded and legible after the fact.
3. Urgency is chosen per task, never imposed.
4. Calm by default: loud only when the owner's plan says so.

## Accessibility & Inclusion

No specific needs stated. Default: TalkBack labels, 200% text scaling, status
never conveyed by colour alone, 48dp targets.
