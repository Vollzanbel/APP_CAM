#!/usr/bin/env bash
set -u
adb="$ANDROID_HOME/platform-tools/adb"
phone() { timeout -k 5 "$1" "$adb" "${@:2}"; }
note() { sed -e 's/%/%25/g' | tr -d '\r' | awk 'BEGIN { ORS = "%0A" } { print }'; }
"$ANDROID_HOME/emulator/emulator" -version | head -1
nohup "$ANDROID_HOME/emulator/emulator" -avd check -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data \
  -camera-back emulated -gpu "$GPU" $EXTRA -memory 3072 > emulator.log 2>&1 &
emulator=$!
phone 300 wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'
phone 150 shell 'until pm path android && dumpsys window displays; do sleep 2; done > /dev/null 2>&1; sleep 30'
for apk in $(find apk -name '*.apk' | sort); do phone 200 install --no-streaming -r "$apk"; done
phone 30 shell wm size 540x1200
phone 30 shell wm density 210
sleep 5
timeout 900 "$adb" logcat -v time > logcat.txt 2> /dev/null &
from=$SECONDS
phone 330 shell am instrument -w -e part screen -e quiet "$QUIET" -e off "$LEAVE" com.retrocam.app.test/com.retrocam.app.DeviceCheck | tee screen.txt
took=$((SECONDS - from))
if kill -0 "$emulator" 2> /dev/null; then state='still running'; else wait "$emulator"; state="ended with code $?"; fi
result=$(grep -ao 'RESULT [A-Z]*' screen.txt | head -1)
echo "::notice title=Result::${result:-none} after $took s, emulator $state, $(grep -a -m 1 version emulator.log)%0A$(tail -c 2500 screen.txt | note)"
echo "::notice title=Emulator::$({ grep -aE 'FATAL|PANIC|ERROR|rash|egmentation|bort' emulator.log | sed -E 's/[0-9]+/N/g' | sort | uniq -c | sort -rn | head -8; tail -12 emulator.log; } | cut -c 1-300 | note)"
sleep 5
echo "::notice title=Crash::$(python3 .github/scripts/dump.py 2>&1 | head -c 3500 | note)"
# The last lines of the device log in pieces, because one note holds 4 KB.
grep -avE 'PreviewPerf|Transport backend|chatty|ProfileInstaller' logcat.txt | cut -c 7-175 | tail -44 > last.txt
split -l 22 last.txt piece.
number=0
for piece in piece.*; do number=$((number + 1)); echo "::notice title=Log $number::$(note < "$piece")"; done
[ "${result:-none}" = 'RESULT OK' ]
