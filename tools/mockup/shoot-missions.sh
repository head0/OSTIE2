#!/usr/bin/env bash
# Renders every screen of docs/mockup/missions.html to a PNG in docs/mockup/shots-missions/, with a headless
# Chromium (Edge or Chromium), at twice the size in dp. Usage: tools/mockup/shoot-missions.sh [browser]
set -euo pipefail
cd "$(dirname "$0")/../.."
B="${1:-}"
for c in "$B" "/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" chromium; do
  [ -n "$c" ] && { [ -x "$c" ] || command -v "$c" >/dev/null 2>&1; } && { B="$c"; break; }
done
page="$(cd docs/mockup && pwd -W 2>/dev/null || pwd)/missions.html"
out=docs/mockup/shots-missions
mkdir -p "$out"
# number|screen|orientation|theme|file name, in the order of the README
while IFS='|' read -r n s o t name; do
  [ -z "$n" ] && continue
  case $o in l) size=640,360;; p) size=360,640;; t) size=1280,800;; esac
  "$B" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=2 --window-size=$size \
    --screenshot="$(pwd -W 2>/dev/null || pwd)/$out/$n-$name.png" "file:///${page#/}#s=$s&o=$o&t=$t&l=fr" >/dev/null 2>&1
  echo "$out/$n-$name.png"
done < tools/mockup/missions-shots.txt
