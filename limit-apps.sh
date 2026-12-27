#!/bin/bash
# Keeps fewer idle apps in memory. Android's default is 32. Undo: ./undo.sh
# Usage: ./limit-apps.sh [tv-ip] [limit, 4 to 32, default 8]
TV="${1:-192.168.1.11}:5555"; N="${2:-8}"
[[ "$N" =~ ^[0-9]+$ ]] && [ "$N" -ge 4 ] && [ "$N" -le 32 ] || { echo "The limit must be a number from 4 to 32."; exit 1; }
adb connect "$TV" >/dev/null
[ "$(adb -s "$TV" get-state 2>/dev/null)" = device ] || { echo "Can't reach the TV at $TV. Is it on?"; exit 1; }
tv() { adb -s "$TV" shell "$@" </dev/null | tr -d '\r'; }

now="$(tv settings get global activity_manager_constants)"
# This setting can hold other values too. Don't overwrite any we didn't write.
[[ "$now" =~ ^(null|max_cached_processes=[0-9]+)?$ ]] || { echo "Stopped: the TV already has other values here: $now"; exit 1; }

tv settings put global activity_manager_constants "max_cached_processes=$N"
if tv dumpsys activity settings | grep -q "^ *max_cached_processes=$N\$"; then
  echo "Done. The TV now keeps up to $N idle apps in memory."
else
  echo "The TV did not take the new limit. Run ./undo.sh to clear it."; exit 1
fi
