#!/bin/sh
# Prints, for each track of the session file on the emulator, its chunks, how many points and the first and last point.
ADB="${ADB:-adb} -s emulator-5554"
for f in $($ADB shell run-as ostie.app ls files/sessions | tr -d '\r'); do
  $ADB shell run-as ostie.app cat "files/sessions/$f"
done | python -c '
import json, sys
names, paths = {}, {}
for line in sys.stdin:
    e = json.loads(line)
    o, f = e.get("object"), e.get("fields") or {}
    if "name" in f and f.get("kind") == "track": names[o] = f["name"]
    for k, v in f.items():
        if k.startswith("path."): paths.setdefault(o, {})[int(k[5:])] = v.split()
for o, n in names.items():
    chunks = paths.get(o, {})
    pts = [p for i in sorted(chunks) for p in chunks[i]]
    print(n, o, "chunks", sorted(chunks), "points", len(pts), "first", pts[0] if pts else None, "last", pts[-1] if pts else None)
'
echo "being recorded: $($ADB shell run-as ostie.app cat files/recording 2>/dev/null)"
