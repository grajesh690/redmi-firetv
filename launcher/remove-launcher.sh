#!/bin/bash
# Gives the Home button back to Amazon and uninstalls Clean Home.
# Usage: ./remove-launcher.sh [tv-ip]
TV="${1:-192.168.1.11}:5555"
adb connect "$TV" >/dev/null
[ "$(adb -s "$TV" get-state 2>/dev/null)" = device ] || { echo "Can't reach the TV at $TV. Is it on?"; exit 1; }
# No other accessibility service was on when Clean Home was installed.
adb -s "$TV" shell 'settings delete secure enabled_accessibility_services; settings put secure accessibility_enabled 0' </dev/null
adb -s "$TV" uninstall local.cleanhome </dev/null
