#!/bin/sh
# Small helpers for the emulator (never a real phone): a.sh tap X Y | shot NAME | geo LAT LON | key CODE
ADB="${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}/platform-tools/adb.exe -s emulator-5554"
case "$1" in
  tap) $ADB shell input tap "$2" "$3" ;;
  shot) $ADB exec-out screencap -p > "$(dirname "$0")/$2.png" ;;
  geo) $ADB emu geo fix "$3" "$2" > /dev/null ;;
  key) $ADB shell input keyevent "$2" ;;
  swipe) $ADB shell input swipe "$2" "$3" "$4" "$5" "${6:-300}" ;;
esac
