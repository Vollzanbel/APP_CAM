#!/usr/bin/env bash
# Installs the app on an emulator and runs the device check there.
#
# Emulators on GitHub's shared machines freeze now and then. So every command has a time limit, and a check
# that ended without a result starts over once on a fresh emulator. A check that reports a problem is never
# repeated: that is a finding, not bad luck.
set -u

apk=app/build/outputs/apk
emulator=
broken=

phone() { timeout -k 5 "$1" "$ANDROID_HOME/platform-tools/adb" "${@:2}"; }

# Makes one line of a text, as the notes on the page of a run need it.
note() { sed -e 's/%/%25/g' | tr -d '\r' | awk 'BEGIN { ORS = "%0A" } { print }'; }

# One command with a name, so a run that stops says where: step <name> <seconds> <adb arguments>
step() {
  local name=$1 limit=$2 from=$SECONDS
  shift 2
  if phone "$limit" "$@" > step.log 2>&1; then
    echo "$name: $((SECONDS - from)) s"
    return 0
  fi
  broken="$name stopped after $((SECONDS - from)) s. $(tail -3 step.log | tr '\n' ' ')"
  echo "$broken"
  return 1
}

# A phone that has only just started may leave the first try hanging.
put() {
  step "Installing $(basename "$1")" 150 install --no-streaming -r "$1" && return 0
  phone 10 kill-server
  sleep 10
  step "Installing $(basename "$1") again" 200 install --no-streaming -r "$1"
}

start() {
  nohup "$ANDROID_HOME/emulator/emulator" -avd check -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data \
    -camera-back emulated -gpu swiftshader_indirect -memory 3072 > emulator.log 2>&1 &
  emulator=$!
  # A new phone is busy with itself for a while after it reports that it has started. It gets the proportions
  # of a usual one with few pixels, because the graphics are drawn by the processor.
  step 'Starting' 240 wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' \
    && step 'Settling' 150 shell 'until pm path android && dumpsys window displays; do sleep 2; done > /dev/null 2>&1; sleep 45' \
    && put "$apk/release/app-release.apk" \
    && put "$apk/androidTest/release/app-release-androidTest.apk" \
    && step 'Screen size' 30 shell wm size 540x1200 \
    && step 'Screen density' 30 shell wm density 210 \
    && sleep 5
}

stop() {
  phone 10 emu kill
  sleep 5
  kill -9 "$emulator" 2> /dev/null
  pkill -9 -f qemu-system
  phone 10 kill-server
}

# Succeeds when the part came to a result, good or bad.
part() {
  local from=$SECONDS
  phone "$2" shell am instrument -w -e part "$1" com.retrocam.app.test/com.retrocam.app.DeviceCheck | tee "$1.txt"
  echo "Part $1: $((SECONDS - from)) s"
  grep -q RESULT "$1.txt" && return 0
  broken="The part $1 gave no result within $((SECONDS - from)) s. $(tail -3 "$1.txt" | tr '\n' ' ')"
  return 1
}

for attempt in 1 2; do
  : > screen.txt
  : > pictures.txt
  : > logcat.txt
  finished=no
  if start; then
    part screen 330 && part pictures 480 && finished=yes
    phone 60 logcat -d > logcat.txt
    rm -rf screens
    phone 60 pull /sdcard/Android/data/com.retrocam.app/files/check screens
  fi
  [ "$finished" = yes ] && break
  echo "::warning title=Emulator::Attempt $attempt ended without a result. $(echo "$broken" | note)$(tail -6 emulator.log | note)"
  stop
  # Another try must still fit into the time the whole job has.
  [ "$SECONDS" -gt 1320 ] && break
done

# Shown on the page of the run, readable without downloading anything. One note holds 4 KB, so every part gets its own.
echo "::notice title=Screen::$(note < screen.txt)"
echo "::notice title=Pictures::$(grep -v 'labels:' pictures.txt | note)"
grep -E 'AndroidRuntime|PhotoRecognizer|TransportRuntime|TRuntime|BackendRegistry|AssistantSession|PhoneTouch|LiveReader|CameraController|EffectEngine' logcat.txt \
  | grep -vE 'Transport backend|PreviewPerf' | tail -45 > notes.txt
echo "::notice title=Device log::$(note < notes.txt)"
grep -q 'RESULT OK' screen.txt && grep -q 'RESULT OK' pictures.txt
