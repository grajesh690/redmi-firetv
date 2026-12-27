#!/bin/bash
# Re-enables everything in packages.txt and restores the original animation speeds.
# Usage: ./undo.sh [tv-ip]      One app only: adb shell pm enable <package>
cd "$(dirname "$0")" || exit 1
TV="${1:-192.168.1.11}:5555"
adb connect "$TV" >/dev/null
[ "$(adb -s "$TV" get-state 2>/dev/null)" = device ] || { echo "Can't reach the TV at $TV. Is it on?"; exit 1; }
while read -r p; do
  [ -n "$p" ] && adb -s "$TV" shell pm enable "$p" </dev/null
done < packages.txt
adb -s "$TV" shell 'settings put global window_animation_scale 1.0; settings put global transition_animation_scale 1.0; settings delete global animator_duration_scale' </dev/null
adb -s "$TV" shell settings put secure screensaver_enabled 1 </dev/null   # Amazon's screensaver
echo "Done. Restart the TV to finish."
