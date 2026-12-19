#!/bin/sh
# Feeds the emulator a walk north-east from 42.3 9.15 (Corte, Corsica), one fix every 2 s, about 22 m apart. Usage: route.sh <first step> <last step>
# Usage: route.sh <first step> <last step>
ADB="${ADB:-${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}/platform-tools/adb.exe} -s emulator-5554"
i=$1
while [ "$i" -le "$2" ]; do
  lat=$(awk "BEGIN { printf \"%.6f\", 42.300000 + $i * 0.000150 }")
  lon=$(awk "BEGIN { printf \"%.6f\", 9.150000 + $i * 0.000150 }")
  $ADB emu geo fix "$lon" "$lat" > /dev/null
  i=$((i + 1))
  sleep "${SLEEP:-2}"
done
