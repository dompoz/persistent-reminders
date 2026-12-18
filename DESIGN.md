# Bindii design system

Status: working system for the build, derived from the owner-chosen direction
"Next Sign" (airport wayfinding band). Impeccable's documenter will revise this
from the built app at finish. Direction contract:
`.impeccable/surfaces/*todayscreen*.md`.

## Principles

- One band always says the single next thing to do. Everything else is quiet.
- Material 3 governs structure, navigation and controls; the world contributes
  only palette, type scale and density, plus one signature move (the band stack).
- Status is always written in words; colour only reinforces.

## Colour (Material roles, static scheme, no dynamic colour)

| Role | Light | Dark |
|---|---|---|
| primary (band ground) | `#56C4E8` | `#2E7FA0` |
| onPrimary (band ink) | `#0B1A20` | `#F2FAFD` |
| primaryContainer (compact band) | `#C8EBF7` | `#173E4E` |
| onPrimaryContainer | `#0B1A20` | `#D4F0FA` |
| secondary (filled action on band, pictogram square) | `#0B1A20` | `#0B1A20` |
| onSecondary | `#FFFFFF` | `#FFFFFF` |
| background / surface | `#F2F5F6` | `#0F1416` |
| surfaceContainer (nav bar, sheet) | `#FFFFFF` | `#182023` |
| onSurface | `#0B1A20` | `#E3EBEE` |
| onSurfaceVariant (secondary text) | `#4B5D65` | `#A5B6BD` |
| outlineVariant (hairlines) | `#DDE5E8` | `#2A363B` |
| tertiary (missed, warm) | `#8A5A00` | `#F0C06A` |
| error | `#B3261E` | `#F2B8B5` |

Done rows: onSurfaceVariant text at full opacity plus a check pictogram; never
greyed below 4.5:1.

## Type (Roboto, Material type scale, sp)

- Band task name: displaySmall 36sp, weight 800, tracking -0.02em.
- Times in rows: titleLarge 22sp, weight 700, tabular figures.
- Row task name: bodyLarge 16sp weight 500. Secondary: bodyMedium 14sp.
- Section labels: labelLarge 14sp weight 700, sentence case ("Later today").
- Stage line on band: titleSmall 14sp weight 500.

## Shape and spacing

- Bands: square-cornered, full bleed. Compact bands: 0 radius, 1dp
  separator in band ink at 12% between stacked bands.
- Buttons: Material pills (fully rounded) 52dp tall on the band, 48dp elsewhere.
- Pictogram square: 32dp, 4dp radius, white glyph 20dp.
- Rows: min 56dp, 20dp horizontal padding, 1dp hairline separators. No cards.
- Grid: 4dp base; 8/12/16/20/24 steps.

## Components

- Lead band (Today, top): pictogram square + stage line, task name, reason
  line, actions row: Done (filled secondary pill, flex) and Snooze (outlined).
  Later appears as a text button when enabled for the task.
- Compact band: 56dp, primaryContainer, pictogram + name + status text +
  chevron; tap expands it in place into a full band (only one expanded at a
  time besides the lead).
- Row: big time left (min 64dp column), then name with the status line beneath it (stacked so long names and large text never collide).
- Bottom navigation: Today, Tasks, Settings. FAB only on Tasks.
- Task selection (Tasks, entered by long-press): the "Tasks" heading becomes a
  close button, "N selected" and Select all / Deselect all. Selected rows sit
  on primaryContainer and their pictogram turns into a check on the band
  ground, so selection never rests on colour alone; the chevron hides. Section
  labels gain a Select all text button. The bottom navigation is replaced by
  an action bar of icon-over-label buttons (Delete in error colour, More for
  Edit and Duplicate on a single task) and the FAB hides. Reversible actions
  confirm with an Undo snackbar.
- Sheets: Material modal bottom sheet for reminder detail.
- Onboarding (first run, replayable from Settings): a full-bleed band-ground
  welcome with the white mark, a dark filled "Set up my first reminder" pill and
  a "Skip for now" text button. Then four steps (Name, When, Make it stick,
  Review) under a top bar with Skip and a four-segment step meter in the band
  colour. One full-width band-coloured primary action at the bottom; on Make it
  stick it reads "Add a stage" until a second stage exists, so escalation can't
  be missed. Review previews the task as a lead band over plan rows. After the
  first run it hands off to the setup checklist.

## App icon

- Mark: a bindii achene (*Soliva sessilis*) built from a heart. The tip is drawn
  out into the barb, and a narrow round-ended notch on each side sets the small
  upper lobes apart from the wings. White on the accent colour.
- Dimension comes from two tonal echoes of the mark that pivot on the tip of the
  barb, a deeper blue turned 4.5 degrees one way and a pale blue turned 4 degrees
  the other, over a soft radial ground. No shadows or blurs, so it stays a plain
  vector at every size; below about 48px the echoes read as a soft edge.
- Master: `deployment/bindii-app-icon.svg` (512 square, full bleed, layers
  Background, Foreground Effects, Foreground). The adaptive icon layers in
  `res/drawable/ic_launcher_*.xml` carry the same path scaled by 72/512 and
  offset 18, which keeps the mark inside the 66dp safe zone.
- Monochrome (themed icons) is the bare mark. The notification icon
  `ic_stat_persist.xml` is a sturdier cut of the same mark for 24dp: deeper
  notches and a thicker, blunt barb.

## Store graphics

- Masters are the SVGs in `deployment/`, with the icon's layers (Background,
  Foreground Effects, Foreground, Text). They place real captures from
  `deployment/captures/` and are exported by `scripts/store-graphics.sh`.
- Ground: the icon's radial blue. Captions: Roboto ExtraBold in band ink, set
  left, with one Medium line beneath where it helps. One caption per image.
- Captures sit square-on as plates with rounded corners. No device frames (Play
  advises against device imagery), no shadows.
- Depth is the icon's device: flat tonal echoes of the plate turned about a
  corner, pale one way and deeper blue the other. In the opening pair the number
  of echoes grows with the stage (none, one, three), so urgency reads at a glance.
- Opening pair: one reminder's three real notifications step up from bottom left
  to top right across both pages, each under its stage pictogram and start time.
  The middle plate straddles the join.
- Feature graphic: the mark with three deeper echoes fanned from the barb, the
  name and the tagline, all inside Play's cutoff zones (15% each side).

## Motion

One authored moment: when the lead reminder is done, its band collapses
upward (fast out, 250ms) and the next compact band grows into the lead slot.
Everything else uses Material defaults; respect "Remove animations".

## Anti-patterns

No shadows on rows, no card lists, no status chips as the only status signal,
no wallpaper colour, no red for missed (warm tertiary instead), no emoji.
