#!/usr/bin/env bash
# Installs the app on an emulator and runs the device check there.
#
# Emulators on GitHub's shared machines freeze now and then. So every command has a time limit, and a check
# that ended without a result starts over once on a fresh emulator. A check that reports a problem is never
# repeated: that is a finding, not bad luck.
set -u

apk=app/build/outputs/apk
emulator=

phone() { timeout -k 5 "$1" "$ANDROID_HOME/platform-tools/adb" "${@:2}"; }

# Makes one line of a text, as the notes on the page of a run need it.
note() { sed -e 's/%/%25/g' | tr -d '\r' | awk 'BEGIN { ORS = "%0A" } { print }'; }

start() {
  nohup "$ANDROID_HOME/emulator/emulator" -avd check -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data \
    -camera-back emulated -gpu swiftshader_indirect -memory 3072 > emulator.log 2>&1 &
  emulator=$!
  # The proportions of a usual phone with few pixels, because the graphics are drawn by the processor.
  phone 240 wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' \
    && phone 30 shell wm size 540x1200 \
    && phone 30 shell wm density 210 \
    && phone 120 install -r "$apk/release/app-release.apk" \
    && phone 120 install -r "$apk/androidTest/release/app-release-androidTest.apk"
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
  phone "$2" shell am instrument -w -e part "$1" com.retrocam.app.test/com.retrocam.app.DeviceCheck | tee "$1.txt"
  grep -q RESULT "$1.txt"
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
  echo "::warning title=Emulator::Attempt $attempt ended without a result.%0A$(tail -15 emulator.log | note)"
  stop
done

# Shown on the page of the run, readable without downloading anything. One note holds 4 KB, so every part gets its own.
echo "::notice title=Screen::$(note < screen.txt)"
echo "::notice title=Pictures::$(grep -v 'labels:' pictures.txt | note)"
grep -E 'AndroidRuntime|PhotoRecognizer|TransportRuntime|TRuntime|BackendRegistry|AssistantSession|PhoneTouch|LiveReader|CameraController|EffectEngine' logcat.txt \
  | grep -vE 'Transport backend|PreviewPerf' | tail -45 > notes.txt
echo "::notice title=Device log::$(note < notes.txt)"
grep -q 'RESULT OK' screen.txt && grep -q 'RESULT OK' pictures.txt
