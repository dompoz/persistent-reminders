#!/usr/bin/env bash
# Seed the debug build on a rooted emulator with neutral demo tasks for Play
# Store screenshots, by writing directly into the app's SQLite database.
# WARNING: wipes all tasks, reminders and history in com.pinktakhyper.bindi_reminders.debug.
# Usage: scripts/store-seed.sh [YYYY-MM-DD]
set -euo pipefail

PKG=com.pinktakhyper.bindi_reminders.debug
DB=/data/user/0/$PKG/databases/persist.db

adb_() {
  if [ -n "${ADB_SERIAL:-}" ]; then
    adb -s "$ADB_SERIAL" "$@"
  else
    adb "$@"
  fi
}

uid=$(adb_ shell id -u | tr -d '\r\n')
if [ "$uid" != "0" ]; then
  echo "adbd is not running as root (id -u gave '$uid'). Run 'adb root' first." >&2
  exit 1
fi

if [ "$#" -gt 1 ]; then
  echo "usage: $0 [YYYY-MM-DD]" >&2
  exit 1
fi

if [ "$#" -eq 1 ]; then
  D=$1
else
  D=$(adb_ shell date +%F | tr -d '\r\n')
fi

if ! [[ "$D" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]] || [ "$(date -u -d "$D" +%F 2>/dev/null)" != "$D" ]; then
  echo "invalid date: '$D' (expected YYYY-MM-DD)" >&2
  exit 1
fi

DEVICE_TZ=$(adb_ shell getprop persist.sys.timezone | tr -d '\r\n')
if [ -z "$DEVICE_TZ" ]; then
  echo "could not read device time zone (persist.sys.timezone is empty)" >&2
  exit 1
fi

D_EPOCH_DAY=$(( $(date -u -d "$D" +%s) / 86400 ))
ACTIVE_SINCE_MS=$(( $(TZ="$DEVICE_TZ" date -d "$D 04:00:00" +%s) * 1000 ))
CREATED_MS=$(( ACTIVE_SINCE_MS - 30 * 86400 * 1000 ))
WEEKDAY_MASK=$(( 1 << ($(date -u -d "$D" +%u) - 1) ))

adb_ shell am force-stop "$PKG"

sqlfile=$(mktemp)
trap 'rm -f "$sqlfile"' EXIT

sql="BEGIN;
DELETE FROM events;
DELETE FROM reminders;
DELETE FROM tasks;
DELETE FROM sqlite_sequence WHERE name IN ('tasks','reminders','events');
"

count=0
task() {
  local name=${1//\'/\'\'} kind=$2 start=$3 everyNDays=$4 everyNWeeks=$5 weekdays=$6
  local doseTimes=${7//\'/\'\'} end=$8 stages=${9//\'/\'\'} showLater=${10} nonSwipeable=${11}
  local end_sql=NULL
  if [ "$end" != NULL ]; then
    end_sql=$end
  fi
  sql+="INSERT INTO tasks (name, notes, scheduleKind, startEpochDay, everyNDays, everyNWeeks, weekdays, doseTimes, endEpochDay, stages, showLater, nonSwipeable, state, createdAt, activeSince) VALUES ('$name', '', '$kind', $start, $everyNDays, $everyNWeeks, $weekdays, '$doseTimes', $end_sql, '$stages', $showLater, $nonSwipeable, 'ACTIVE', $CREATED_MS, $ACTIVE_SINCE_MS);
"
  count=$((count + 1))
}

task    'Morning tablet'        DAILY           $((D_EPOCH_DAY-30)) 1       1        0             ''              NULL 'QUIET:480:5;UNLOCK:540:5;UNLOCK_INTERVAL:600:5'                 0         0
task    'Antibiotics'           TIMES_PER_DAY   $((D_EPOCH_DAY-2))  1       1        0             '450,810,1170'  $((D_EPOCH_DAY+4)) 'UNLOCK_INTERVAL:0:5'                          0         1
task    'Water the plants'      EVERY_N_DAYS    $((D_EPOCH_DAY-3))  3       1        0             ''              NULL 'QUIET:510:5;UNLOCK:1080:5'                                      0         0
task    'Stretch'               DAILY           $((D_EPOCH_DAY-30)) 1       1        0             ''              NULL 'UNLOCK:1050:5'                                                  1         0
task    'Call the dentist'      ONE_OFF         $D_EPOCH_DAY        1       1        0             ''              NULL 'UNLOCK:720:5'                                                   0         0
task    'Put the bins out'      DAYS_OF_WEEK    $((D_EPOCH_DAY-28)) 1       1        "$WEEKDAY_MASK" ''           NULL 'QUIET:1140:5;UNLOCK:1260:5'                                      0         0
task    'Weigh in'              DAILY           $((D_EPOCH_DAY-30)) 1       1        0             ''              NULL 'UNLOCK:420:5'                                                   0         0
task    'Renew library books'   EVERY_N_WEEKS   $((D_EPOCH_DAY+5))  1       3        0             ''              NULL 'QUIET:600:5'                                                    0         0

printf '%sCOMMIT;\n' "$sql" > "$sqlfile"

adb_ shell sqlite3 "$DB" < "$sqlfile"

echo "SELECT id, name, scheduleKind, stages FROM tasks ORDER BY id;" | adb_ shell sqlite3 "$DB" | tr -d '\r'
echo "Seeded $count tasks for $D ($DEVICE_TZ)."
