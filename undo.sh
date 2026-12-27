#!/bin/bash
# Turns back on everything in packages.txt and update-packages.txt, and restores the original settings.
# Usage: ./undo.sh [tv-ip]      One app only: adb shell pm enable <package>
# Not undone here: the router block (remove it on the router) and Clean Home (launcher/remove-launcher.sh).
cd "$(dirname "$0")" || exit 1
TV="${1:-192.168.1.11}:5555"
adb connect "$TV" >/dev/null
[ "$(adb -s "$TV" get-state 2>/dev/null)" = device ] || { echo "Can't reach the TV at $TV. Is it on?"; exit 1; }
tv() { adb -s "$TV" shell "$@" </dev/null 2>&1 | tr -d '\r'; }

# Alexa is no longer in packages.txt, but earlier versions of it turned Alexa off.
while read -r p; do
  [ -n "$p" ] && tv pm enable "$p"
done < <(cat packages.txt update-packages.txt; echo com.amazon.vizzini)

tv 'settings put global window_animation_scale 1.0; settings put global transition_animation_scale 1.0; settings delete global animator_duration_scale'
tv settings put secure screensaver_enabled 1   # Amazon's screensaver
limit="$(tv settings get global activity_manager_constants)"
if [[ "$limit" =~ ^max_cached_processes=[0-9]+$ ]]; then tv settings delete global activity_manager_constants
elif [ -n "$limit" ] && [ "$limit" != null ]; then echo "Left alone, not set by limit-apps.sh: activity_manager_constants=$limit"; fi

# The NextDNS setting that blocks updates.
if [[ "$(tv settings get global private_dns_specifier)" == *.dns.nextdns.io ]]; then
  tv 'settings delete global private_dns_mode; settings delete global private_dns_specifier'
fi

off="$(tv pm list packages -d)"
while read -r p; do
  [ -n "$p" ] && grep -qx "package:$p" <<<"$off" && echo "STILL OFF: $p"
done < <(cat packages.txt update-packages.txt; echo com.amazon.vizzini)
echo "Finished. Restart the TV."
