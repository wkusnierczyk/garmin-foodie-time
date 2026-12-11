#!/bin/sh
# Find the phone to install the app on, for "make phone-install": print its adb serial.
#
#   tools/phone.sh pick <seconds> [serial]
#
# A phone is any device adb lists as ready that is not an emulator. It is either on USB or on Wi-Fi
# debugging: adb-<serial>-<id>._adb-tls-connect._tcp once it has been paired, or <address>:<port> after
# "adb connect". A serial (make's PHONE) picks one of several; an <address>:<port> that adb does not
# list is connected first.
#
# When there is no phone at the start, the adb server is restarted once: a phone paired for Wi-Fi
# debugging often reconnects only after that. The restart drops whatever else adb was connected to,
# emulators included. Then it waits, looking every 2 seconds, at most <seconds>. More than one phone and
# no serial is an error that lists them. Messages go to stderr, the serial alone to stdout.
#
# tools/test-phone.py plays adb to test this, with no phone.

set -eu

[ "${1:-}" = pick ] && [ -n "${2:-}" ] || { echo "usage: tools/phone.sh pick <seconds> [serial]" >&2; exit 2; }
WAIT=$2
WANT=${3:-}
STEP=${PHONE_STEP:-2}

# The serials adb lists in the given state, emulators left out. Only the lines "<serial>\t<state>":
# adb may print notes of its own around them.
listed() {
  adb devices 2>/dev/null | awk -F '\t' -v state="$1" 'NF >= 2 && $2 == state && $1 !~ /^emulator-/ { print $1 }'
}

# The phones to choose from: the one asked for, when it is ready, or every phone.
ready() {
  if [ -n "$WANT" ]; then
    if [ "$(adb -s "$WANT" get-state 2>/dev/null)" = device ]; then echo "$WANT"; fi
  else
    listed device
  fi
}

connect() {
  case $WANT in
    *:*) adb connect "$WANT" >/dev/null 2>&1 || true ;;
  esac
}

connect
restarted=
waited=0
while :; do
  phones=$(ready)
  count=$(printf '%s' "$phones" | grep -c . || true)
  if [ "$count" -eq 1 ]; then
    echo "$phones"
    exit 0
  fi
  if [ "$count" -gt 1 ]; then
    echo "More than one phone is connected; pick one with PHONE=<serial>:" >&2
    echo "$phones" | sed 's/^/  /' >&2
    exit 1
  fi
  if [ -z "$restarted" ]; then
    restarted=1
    echo "No phone yet; restarting adb, after which a phone on Wi-Fi debugging reconnects." >&2
    adb kill-server >/dev/null 2>&1 || true
    adb start-server >/dev/null 2>&1 || true
    connect
    echo "Waiting up to ${WAIT}s for a phone; allow debugging on its screen if asked..." >&2
    continue
  fi
  waited=$((waited + STEP))
  if [ "$waited" -gt "$WAIT" ]; then
    break
  fi
  sleep "$STEP"
done

asking=$(listed unauthorized)
if [ -n "$asking" ]; then
  echo "A phone waits for you to allow debugging on its screen: $asking" >&2
else
  echo "No phone answered. On the phone, in Developer options: USB debugging with the cable in, or" >&2
  echo "Wireless debugging on this computer's network. A phone never paired for Wi-Fi needs" >&2
  echo "'adb pair <address>:<port> <code>' once (Wireless debugging > Pair device with pairing code)." >&2
fi
exit 1
