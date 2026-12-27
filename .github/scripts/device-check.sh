#!/usr/bin/env bash
# Installs the app on an emulator and runs the device check there.
#
# Emulators on GitHub's shared machines freeze now and then. So every command has a time limit, and a check
# that ended without a result starts over once on a fresh emulator. A check that reports a problem is never
# repeated: that is a finding, not bad luck.
set -u

apk=app/build/outputs/apk
# Who draws the picture inside the emulator. Its usual drawer, swiftshader_indirect, crashes and takes the whole
# emulator with it as soon as a gradient has more than two or three colours; see docs/CATATAN_BUILD.md.
GPU=swangle_indirect
emulator=
listener=
broken=
condition=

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
    -camera-back emulated -gpu "$GPU" -memory 3072 > emulator.log 2>&1 &
  emulator=$!
  # A new phone is busy with itself for a while after it reports that it has started. It gets the proportions
  # of a usual one with few pixels, because the graphics are drawn by the processor.
  step 'Starting' 240 wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done' \
    && step 'Settling' 150 shell 'until pm path android && dumpsys window displays; do sleep 2; done > /dev/null 2>&1; sleep 45' \
    && put "$apk/release/app-release.apk" \
    && put "$apk/androidTest/release/app-release-androidTest.apk" \
    && step 'Screen size' 30 shell wm size 540x1200 \
    && step 'Screen density' 30 shell wm density 210 \
    && sleep 5 || return 1
  # Written down while it happens, because nobody can ask an emulator that is gone.
  timeout 2400 "$ANDROID_HOME/platform-tools/adb" logcat -v time > logcat.txt 2> /dev/null &
  listener=$!
}

# What became of the emulator itself; it can end without a word to the commands that wait for it. The answer
# goes into $condition, because only the shell that started a program may ask how it ended, not a $(...) of it.
health() {
  case $(ps -o stat= -p "$emulator" 2> /dev/null) in
    '' | Z*)
      wait "$emulator"
      condition="The emulator has ended with code $?."
      ;;
    *) condition="The emulator is still running. $(phone 10 get-state 2>&1 | tr '\n' ' ')" ;;
  esac
}

stop() {
  [ -n "$listener" ] && kill "$listener" 2> /dev/null
  phone 10 emu kill
  sleep 5
  kill -9 "$emulator" 2> /dev/null
  pkill -9 -f qemu-system
  phone 10 kill-server
}

# Succeeds when the part came to a result, good or bad.
part() {
  local from=$SECONDS before
  before=$(wc -l < logcat.txt)
  phone "$2" shell am instrument -w -e part "$1" com.retrocam.app.test/com.retrocam.app.DeviceCheck | tee "$1.txt"
  echo "Part $1: $((SECONDS - from)) s"
  app_log 24 "$before" > "$1.log"
  grep -q RESULT "$1.txt" && return 0
  broken="The part $1 gave no result within $((SECONDS - from)) s. $(tail -3 "$1.txt" | tr '\n' ' ')"
  return 1
}

# The last $1 lines of the device log that tell something about the app, without the first $2 lines.
app_log() {
  tail -n "+$((${2:-0} + 1))" logcat.txt \
    | grep -aE 'DeviceCheck|AndroidRuntime|DEBUG   |libc    |lowmemorykiller|SharedRecognizer|OwnThingStore|tflite|AssistantSession|PhoneTouch|LiveReader|CameraController|EffectEngine|LongShutter|ManualCamera|CameraDevice|SurfaceFlinger|VideoRecorder|PictureEncoder|SoundTrack|SoundCopy|Darkroom|VideoStore|ClipPlayer|MediaPlayer|CCodec  |MPEG4Writer' \
    | grep -av 'PreviewPerf' | cut -c 7-180 | tail -"$1"
}

# What the emulator says about itself: its end, and before that every complaint once.
emulator_log() {
  grep -aE 'FATAL|PANIC|ERROR|rash|egmentation|bort' emulator.log | sed -E 's/[0-9]+/N/g' | sort | uniq -c | sort -rn | head -8
  tail -5 emulator.log
}

version=$("$ANDROID_HOME/emulator/emulator" -version 2> /dev/null | grep -m 1 version)
echo "$version"
for attempt in 1 2; do
  for part in screen pictures video; do
    : > "$part.txt"
    : > "$part.log"
  done
  : > logcat.txt
  finished=no
  if start; then
    part screen 1200 && part pictures 480 && part video 720 && finished=yes
    rm -rf screens
    phone 60 pull /sdcard/Android/data/com.retrocam.app/files/check screens
  fi
  [ "$finished" = yes ] && break
  health
  echo "::warning title=Emulator::Attempt $attempt ended without a result. $({ echo "$broken"; echo "$condition"; echo "$version"; emulator_log; } | note)"
  echo "::warning title=Last words of attempt $attempt::$(app_log 32 | note)"
  stop
  # Another try must still fit into the time the whole job has.
  [ "$SECONDS" -gt 1500 ] && break
done

# Shown on the page of the run, readable without downloading anything. One note holds 4 KB, so every part gets its own.
echo "::notice title=Screen::$(note < screen.txt)"
echo "::notice title=Pictures::$(head -32 pictures.txt | note)"
echo "::notice title=Pictures, continued::$(tail -n +33 pictures.txt | note)"
echo "::notice title=Video::$(note < video.txt)"
echo "::notice title=Device log of the screen part::$(note < screen.log)"
echo "::notice title=Device log of the pictures part::$(note < pictures.log)"
echo "::notice title=Device log of the video part::$(note < video.log)"
grep -q 'RESULT OK' screen.txt && grep -q 'RESULT OK' pictures.txt && grep -q 'RESULT OK' video.txt
