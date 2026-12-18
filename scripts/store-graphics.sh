#!/usr/bin/env bash
# Export Google Play listing PNGs (24-bit, no alpha) from the SVG masters in deployment/ (or $DEPLOY_DIR).
# Usage: scripts/store-graphics.sh [svg-name ...]

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEPLOY_DIR="${DEPLOY_DIR:-$REPO_ROOT/deployment}"

EXPORTS=(
  "feature_graphic.svg|feature_graphic.png|1024|500"
  "two-part_phone_graphics.svg|two-part_phone_graphics_full.png|4320|3840"
  "phone_graphics.unlock.svg|phone_graphics.unlock.png|2160|3840"
  "phone_graphics.history.svg|phone_graphics.history.png|2160|3840"
  "tablet_graphics.today.svg|tablet_graphics.today.png|2160|3840"
)

if [[ ! -d "$DEPLOY_DIR" ]]; then
  echo "error: deploy directory not found: $DEPLOY_DIR" >&2
  exit 1
fi
DEPLOY_DIR="$(cd "$DEPLOY_DIR" && pwd)"

selected=()
if [[ $# -eq 0 ]]; then
  selected=("${EXPORTS[@]}")
else
  for arg in "$@"; do
    found=0
    for entry in "${EXPORTS[@]}"; do
      IFS='|' read -r svg png w h <<< "$entry"
      if [[ "$arg" == "$svg" ]]; then
        selected+=("$entry")
        found=1
        break
      fi
    done
    if [[ $found -eq 0 ]]; then
      echo "error: unknown SVG name: $arg" >&2
      echo "known names:" >&2
      for e in "${EXPORTS[@]}"; do
        echo "  ${e%%|*}" >&2
      done
      exit 1
    fi
  done
fi

for entry in "${selected[@]}"; do
  IFS='|' read -r svg png w h <<< "$entry"
  if [[ ! -f "$DEPLOY_DIR/$svg" ]]; then
    echo "error: SVG file not found: $DEPLOY_DIR/$svg" >&2
    exit 1
  fi
done

TMP_FILES=()
cleanup() {
  if [[ ${#TMP_FILES[@]} -gt 0 ]]; then
    rm -f "${TMP_FILES[@]}"
  fi
}
trap cleanup EXIT

written=()

for entry in "${selected[@]}"; do
  IFS='|' read -r svg png w h <<< "$entry"

  render_tmp="$(mktemp)"
  TMP_FILES+=("$render_tmp")
  flat_tmp="$(mktemp)"
  TMP_FILES+=("$flat_tmp")

  ( cd "$DEPLOY_DIR" && rsvg-convert -f png -w "$w" -h "$h" -o "$render_tmp" "$svg" )
  origin="Origin: not generated. Rendered from deployment/$svg by scripts/store-graphics.sh."
  magick "$render_tmp" -background '#56C4E8' -alpha remove -alpha off -set impeccable:prompt "$origin" "PNG24:$flat_tmp"
  mv -f "$flat_tmp" "$DEPLOY_DIR/$png"
  written+=("$png|$w|$h")

  if [[ "$png" == "two-part_phone_graphics_full.png" ]]; then
    for half in "page_1|2160x3840+0+0" "page_2|2160x3840+2160+0"; do
      half_name="${half%%|*}"
      half_geom="${half#*|}"
      crop_tmp="$(mktemp)"
      TMP_FILES+=("$crop_tmp")
      out_png="two-part_phone_graphics.${half_name}.png"
      magick "$DEPLOY_DIR/$png" -crop "$half_geom" +repage -set impeccable:prompt "$origin" "PNG24:$crop_tmp"
      mv -f "$crop_tmp" "$DEPLOY_DIR/$out_png"
      written+=("$out_png|2160|3840")
    done
  fi
done

for item in "${written[@]}"; do
  IFS='|' read -r png ew eh <<< "$item"
  info="$(magick identify -format '%w %h %[channels]' "$DEPLOY_DIR/$png")"
  read -r aw ah chan _ <<< "$info"
  if [[ "$aw" != "$ew" || "$ah" != "$eh" ]]; then
    echo "error: $png is ${aw}x${ah}, expected ${ew}x${eh}" >&2
    exit 1
  fi
  if [[ "$chan" == *a ]]; then
    echo "error: $png has an alpha channel ($chan)" >&2
    exit 1
  fi
done

for item in "${written[@]}"; do
  IFS='|' read -r png ew eh <<< "$item"
  bytes="$(stat -c %s "$DEPLOY_DIR/$png")"
  kb=$(( (bytes + 1023) / 1024 ))
  printf '%s  %sx%s  %s KB\n' "$png" "$ew" "$eh" "$kb"
done
