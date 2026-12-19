#!/bin/sh
# Puts the fixture session on the emulator (never a real phone), clears following and the recording, starts the app.
ADB="${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}/platform-tools/adb.exe -s emulator-5554"
D=$(dirname "$0")
me=$($ADB shell "run-as ostie.app cat shared_prefs/ostie.xml" | grep -o 'author">[^<]*' | cut -d'>' -f2)
sh "$D/fixture.sh" "$D/fx.ostie" "$me"
$ADB shell am force-stop ostie.app
$ADB push "$D/fx.ostie" /data/local/tmp/fx.ostie > /dev/null
$ADB shell "run-as ostie.app sh -c 'rm -f files/sessions/*.ostie files/recording files/following; cp /data/local/tmp/fx.ostie files/sessions/fx.ostie'"
$ADB shell am start -n ostie.app/.MainActivity > /dev/null
