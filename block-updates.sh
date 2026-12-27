#!/bin/bash
# Turns off the Fire OS updater packages that the TV allows. Undo: ./undo.sh
# Fire OS probably protects the main updater, so block the servers in
# update-servers.txt at your router too. That is the part that stops updates.
# Usage: ./block-updates.sh [tv-ip]
cd "$(dirname "$0")" || exit 1
TV="${1:-192.168.1.11}:5555"
adb connect "$TV" >/dev/null
[ "$(adb -s "$TV" get-state 2>/dev/null)" = device ] || { echo "Can't reach the TV at $TV. Is it on?"; exit 1; }
tv() { adb -s "$TV" shell "$@" </dev/null 2>&1 | tr -d '\r'; }

while read -r p; do
  [ -n "$p" ] && tv pm disable-user --user 0 "$p" >/dev/null
done < update-packages.txt
off="$(tv pm list packages -d)"; left=0
while read -r p; do
  [ -n "$p" ] || continue
  if grep -qx "package:$p" <<<"$off"; then echo "off       $p"; else echo "still on  $p"; left=1; fi
done < update-packages.txt

echo
echo "Can the TV reach the update servers?"
address() { tv ping -c 1 -W 2 "$1" | sed -nE 's/^PING [^(]*\(([0-9.]+)\).*/\1/p'; }
if [ -z "$(address www.amazon.com)" ]; then
  echo "Can't tell: the TV has no internet connection. Run this again when it does."; exit 1
fi
while read -r h; do
  [ -n "$h" ] || continue
  ip="$(address "$h")"
  case "$ip" in
    ""|0.0.0.0|127.*|192.168.*|10.*) echo "blocked   $h" ;;
    *) echo "OPEN      $h ($ip)"; left=2 ;;
  esac
done < update-servers.txt
echo
case $left in
  0) echo "Updates are blocked on the TV and at the router." ;;
  1) echo "The router block is working. Some updater packages are protected, so keep it in place." ;;
  2) echo "Updates are NOT fully blocked. Block the OPEN servers at your router, then run this again." ;;
esac
