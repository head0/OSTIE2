# Block 2 on Android: checked on the emulator (19/12/2026)

Emulator `emulator-5554`, API 37, landscape, airplane mode, no map installed (the map is blank, the grid and the tracks are drawn).
`route.sh <first> <last>` feeds a straight walk north-east, one `adb emu geo fix` every 2 s, about 20 m apart.
`track-points.sh` prints, from the session file on the emulator, each track's chunks, number of points, first and last point, and which track is being recorded (`files/recording`).
Both use `ADB=<path to adb.exe>`.

| Screenshot | What |
|---|---|
| 01 | Track pressed without the position: the line that says why, over Android's question |
| 02 | Position refused: no track, no service (`dumpsys activity services ostie.app` → nothing) |
| 03, 04 | Notifications asked with the line that says why; refused: the track still records with the screen off |
| 05 | Track 1 after 2.5 min screen off with notifications refused: 71 of 71 fixes |
| 06, 09 | The notification (silent group), *Recording your track · Tap to open OSTIE.* |
| 07, 08 | Track 2 after 4 min screen off: up to my position; zoomed out, track 1 (saved, dotted), the gap between them, track 2 (being recorded) in the right proportions |
| 10 | Back from 3 min on the home screen through the notification |
| 11 | Back after `kill -9` of the process (screen off): the whole route, still two tracks |
| 12 | Stopped: no service, no notification |
| 13 | Position taken away while recording (`pm revoke`), app opened again: one line, no service, no crash |
| 14 | Then Stop without the position: no service, `files/recording` gone |

Commands, in order (`A="adb -s emulator-5554"`):

```sh
$A shell pm clear ostie.app                      # fresh start, nothing allowed
# Track → position refused → no track, no service
# Track → position allowed → notifications refused
sh route.sh 0 4; $A shell input keyevent KEYCODE_SLEEP; sh route.sh 5 70; $A shell input keyevent KEYCODE_WAKEUP
sh track-points.sh                               # Track 1: 65 saved + 6 in memory = 71 fixes
# Stop track; $A shell dumpsys activity services ostie.app → (nothing)
$A shell pm grant ostie.app android.permission.POST_NOTIFICATIONS
# Track (Track 2)
$A shell input keyevent KEYCODE_SLEEP; sh route.sh 105 220; $A shell input keyevent KEYCODE_WAKEUP   # 12:55:44 to 12:59:47
$A shell input keyevent KEYCODE_HOME; sh route.sh 221 310                                         # background, screen on
$A shell am kill ostie.app                       # pid unchanged: a foreground service is not killed this way
$A shell run-as ostie.app kill -9 $($A shell pidof ostie.app); sh route.sh 331 400   # screen off
#   logcat: "Scheduling restart of crashed service ostie.app/.TrackService in 1000ms", then "Start proc ... for started-service"
$A shell am force-stop ostie.app; sh route.sh 401 405; $A shell am start -n ostie.app/.MainActivity   # service back, same track
# Stop track; $A shell dumpsys activity services ostie.app → (nothing); cmd notification list → no OSTIE notification
```

Position taken away while a track records (after the orchestrator's review):

```sh
# Track running, service up
$A shell pm revoke ostie.app android.permission.ACCESS_FINE_LOCATION
$A shell pm revoke ostie.app android.permission.ACCESS_COARSE_LOCATION   # Android ends the app ("permissions revoked")
$A shell dumpsys activity services ostie.app      # (nothing): the restarted service finds no position and stops before startForeground
$A shell am start -n ostie.app/.MainActivity       # "Position not allowed: the track is paused. Stop track still ends it." No service, no crash
# My position button → While using the app: the service is back, the same track goes on (route.sh 504 530)
# Revoke again, open, Stop track: (nothing), files/recording gone, no FATAL in logcat
```

Before the fix, on this emulator: no crash either, but the service was started at each opening and refused (*The track will stop with the screen off*), and nothing said the position was missing.

`track-points.sh` at the end: Track 1, 71 points; Track 2, 306 points, 17 chunks, from step 104 to step 420. The points not yet in a chunk when the process was killed (`kill -9`, `force-stop`) are the only ones missing.

Not shown by an emulator: real Doze after an hour in a pocket, a maker's battery killer (Samsung's *Sleeping apps*, Xiaomi), a real GPS.
