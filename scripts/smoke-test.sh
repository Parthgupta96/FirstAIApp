#!/bin/bash
# Smoke test for the app on a running emulator: builds, installs, then walks each AI screen through
# the offline error, Retry and a real reply. It taps by on-screen text and waits for text to appear
# (never fixed sleeps), so it is fast and runs the same way every time. AI replies vary, so it only
# checks things that don't: the offline message, Retry, and that a reply arrived.
#
# Usage:
#   scripts/smoke-test.sh                 build, install and run every test
#   scripts/smoke-test.sh chat quiz       run only these tests (chat, roast, interview, quiz)
#   SKIP_BUILD=1 scripts/smoke-test.sh    reuse the APK that is already installed
#
# Exits 0 if everything passed, 1 otherwise. On a failure it saves a screenshot and the screen's
# text to build/smoke/. It never clears app data: that would reset the App Check debug token.

set -u

APP=com.parth.firstaiapp
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb}"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
OUT="$ROOT/build/smoke"
OFFLINE="No internet. Connect and tap Retry."
PASSED=0
FAILED=0
mkdir -p "$OUT"

# ---- Screen helpers --------------------------------------------------------------------------

# The screen as one node per line. Compose texts show up as text="…" or content-desc="…".
screen() { "$ADB" exec-out uiautomator dump /dev/tty 2>/dev/null | tr '>' '\n'; }

# Nodes whose text or content-desc is exactly $1.
node() { screen | grep -F -e "text=\"$1\"" -e "content-desc=\"$1\""; }

# Waits up to $2 seconds (default 10) for text $1. Returns 1 if it never shows up.
wait_for() {
  local end=$((SECONDS + ${2:-10}))
  while [ $SECONDS -lt $end ]; do
    node "$1" >/dev/null && return 0
    sleep 0.5
  done
  return 1
}

# Waits up to $2 seconds for text $1 to disappear.
wait_gone() {
  local end=$((SECONDS + ${2:-10}))
  while [ $SECONDS -lt $end ]; do
    node "$1" >/dev/null || return 0
    sleep 0.5
  done
  return 1
}

# Taps the centre of the first node with text $1, waiting up to 10 seconds for it.
tap() {
  wait_for "$1" || { echo "    can't find \"$1\" to tap"; return 1; }
  local b
  b=$(node "$1" | head -1 | grep -o 'bounds="[^"]*"' | grep -o '[0-9]\+' | tr '\n' ' ')
  set -- $b
  "$ADB" shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# Taps the field showing $1, types $2, then hides the keyboard.
type_into() {
  tap "$1" || return 1
  "$ADB" shell input text "$(echo "$2" | sed 's/ /%s/g')"
  "$ADB" shell input keyevent 111
}

net() { # net on | net off
  local state; [ "$1" = on ] && state=enable || state=disable
  "$ADB" shell svc wifi $state
  "$ADB" shell svc data $state
  # Wait until Android agrees. "Active default network: none" is what the app's isOnline() sees;
  # when turning on, also wait for a ping so the first request doesn't race the connection.
  local end=$((SECONDS + 20)) none
  while [ $SECONDS -lt $end ]; do
    "$ADB" shell dumpsys connectivity | grep -q "Active default network: none" && none=1 || none=0
    if [ "$1" = off ]; then [ $none = 1 ] && return
    else [ $none = 0 ] && "$ADB" shell ping -c 1 -W 1 8.8.8.8 >/dev/null 2>&1 && return; fi
    sleep 0.5
  done
  echo "    network didn't turn $1 within 20s"
}

# Fresh process for every test, so each starts from a clean ViewModel.
launch() {
  "$ADB" shell am force-stop $APP
  "$ADB" shell am start -W -n $APP/.MainActivity >/dev/null
  wait_for "First AI App" 15
}

check() { # check "what" command...
  local what="$1"; shift
  if "$@"; then
    echo "  ✓ $what"; PASSED=$((PASSED + 1))
  else
    echo "  ✗ $what"; FAILED=$((FAILED + 1))
    local name; name=$(echo "$what" | tr -c 'a-zA-Z0-9' '_')
    "$ADB" exec-out screencap -p > "$OUT/$name.png"
    screen | grep -o '\(text\|content-desc\)="[^"]\+"' > "$OUT/$name.txt"
    echo "    saved build/smoke/$name.png"
  fi
}

# ---- Tests -----------------------------------------------------------------------------------
# Each test: offline request shows the message at once, then Retry with the network on gets a reply.

test_chat() {
  echo "chat"
  launch
  net off
  type_into "Ask Gemini…" "Say hello in three words"
  tap "Send"
  check "offline message shows at once" wait_for "$OFFLINE" 3
  net on
  tap "Retry"
  check "Retry gets a streamed reply" wait_for_prefix "TTFT:" 45
}

test_roast() {
  echo "roast"
  launch
  tap "Roast"
  net off
  type_into "Paste your Kotlin code…" "val name = user!!.profile!!.name"
  tap "Roast me"
  check "offline message shows at once" wait_for "$OFFLINE" 3
  net on
  tap "Retry"
  check "Retry gets a reply" wait_gone "$OFFLINE" 5
  check "reply finishes" wait_for "Share" 60
}

test_interview() {
  echo "interview"
  launch
  tap "Interview"
  net off
  tap "Start interview"
  check "offline message shows at once" wait_for "$OFFLINE" 3
  net on
  tap "Retry"
  check "Retry gets the first question" wait_for_prefix "Interviewer: " 45
}

test_quiz() {
  echo "quiz"
  launch
  tap "Quiz"
  tap "Space"
  net off
  tap "Start the game"
  check "offline message shows at once" wait_for "$OFFLINE" 3
  net on
  tap "Retry"
  check "Retry loads checked questions" wait_for "Question 1 for ₹1,000" 90
}

# Like wait_for, but matches text that starts with $1 (for texts with numbers or AI words in them).
wait_for_prefix() {
  local end=$((SECONDS + ${2:-10}))
  while [ $SECONDS -lt $end ]; do
    screen | grep -qF -e "text=\"$1" -e "content-desc=\"$1" && return 0
    sleep 0.5
  done
  return 1
}

# ---- Run ---------------------------------------------------------------------------------------

"$ADB" get-state >/dev/null 2>&1 || { echo "No emulator or device connected."; exit 1; }

# Always leave the network on and the animations as they were, even after Ctrl+C or a failure.
ANIMS="window_animation_scale transition_animation_scale animator_duration_scale"
for s in $ANIMS; do eval "OLD_$s=\$(\"\$ADB\" shell settings get global $s)"; done
cleanup() {
  net on
  for s in $ANIMS; do
    eval "old=\$OLD_$s"
    # "null" means it was never set (so Android used 1x): delete it rather than store "null".
    if [ "$old" = null ]; then "$ADB" shell settings delete global $s >/dev/null
    else "$ADB" shell settings put global $s "$old"; fi
  done
}
trap cleanup EXIT
# No animations: the screen settles straight away, so waits are short and timing can't vary.
for s in $ANIMS; do "$ADB" shell settings put global $s 0; done

if [ -z "${SKIP_BUILD:-}" ]; then
  echo "build"
  (cd "$ROOT" && ./gradlew --offline -q :app:assembleDebug) || { echo "  ✗ build failed"; exit 1; }
  "$ADB" install -r -t "$ROOT/app/build/outputs/apk/debug/app-debug.apk" >/dev/null || exit 1
  echo "  ✓ built and installed"
fi

TESTS="${*:-chat roast interview quiz}"
START=$SECONDS
for t in $TESTS; do "test_$t"; done

echo
echo "$PASSED passed, $FAILED failed in $((SECONDS - START))s"
[ $FAILED -eq 0 ]
