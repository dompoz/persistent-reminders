#!/usr/bin/env bash
# Small adb UI driver for manual and evaluator testing on the emulator.
# Usage: scripts/ui.sh tap "Text" | tapdesc "Content description" | has "Text" | dump | shot file.png | unlock | lock
set -euo pipefail
cmd=${1:-}; arg=${2:-}
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml; }
center() {
  python3 -c '
import re,sys
xml=sys.stdin.read(); attr=sys.argv[1]; want=sys.argv[2]
nodes=[m.group(0) for m in re.finditer(r"<node [^>]*>", xml)]
def val(n, a):
    v=re.search(a+r"=\"([^\"]*)\"", n); return v.group(1) if v else ""
hits=[n for n in nodes if val(n, attr)==want] or [n for n in nodes if want in val(n, "text").split("\n") or want in val(n, "content-desc").split(", ")]
for n in hits[:1]:
    if True:
        b=re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n)
        x1,y1,x2,y2=map(int,b.groups()); print((x1+x2)//2,(y1+y2)//2); break
' "$1" "$2"
}
case "$cmd" in
  dump) dump | python3 -c 'import re,sys; [print(t) for t in re.findall(r"(?:text|content-desc)=\"([^\"]+)\"", sys.stdin.read())]' ;;
  tap|tapdesc)
    attr=text; [ "$cmd" = tapdesc ] && attr=content-desc
    xy=$(dump | center "$attr" "$arg")
    if [ -z "$xy" ]; then echo "not found: $arg" >&2; exit 1; fi
    adb shell input tap $xy ;;
  has) dump | grep -q "\"$arg\"" && echo yes || echo no ;;
  shot) adb exec-out screencap -p > "$arg" ;;
  unlock) adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell input keyevent 82; sleep 1; adb shell input text 1234; adb shell input keyevent 66; sleep 1 ;;
  lock) adb shell input keyevent KEYCODE_SLEEP ;;
  *) echo "usage: $0 tap|tapdesc|has|dump|shot|unlock|lock [arg]"; exit 1 ;;
esac
