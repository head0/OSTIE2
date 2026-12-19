#!/bin/sh
# Feeds the emulator a walk north-east, one fix every 2 s, about 22 m apart (the recorder keeps a point every 10 m).
# Usage: route.sh <first step> <last step>
ADB="${ADB:-adb} -s emulator-5554"
i=$1
while [ "$i" -le "$2" ]; do
  lat=$(awk "BEGIN { printf \"%.6f\", 49.800000 + $i * 0.000150 }")
  lon=$(awk "BEGIN { printf \"%.6f\", 6.300000 + $i * 0.000150 }")
  $ADB emu geo fix "$lon" "$lat" > /dev/null
  i=$((i + 1))
  sleep 2
done
