#!/bin/sh
# Writes a session with one mission (main, alternative, return) and two points to the file given as $1.
# The main goes north-east from 42.3000 9.1500 (the hills above Corte, Corsica) to 42.3060 9.1560, about 890 m,
# as route.sh walks it. The return goes west then south, the alternative east then north.
out="$1"; me="${2:-fx}" # the author of the phone (shared_prefs/ostie.xml): private objects of another author stay hidden
ev() { # number object fields-json
  printf '{"id":"e%s","session":"fx","stamp":"1797724800000.%s.%s","type":"object.create","object":"%s","fields":%s}\n' "$1" "$1" "$me" "$2" "$3"
}
A=42.3000; B=42.3060; X=9.1500; Y=9.1560
{
  printf '{"format":"ostie-session","version":"1","session":"fx"}\n'
  main=$(awk 'BEGIN{for(i=0;i<=40;i+=10) printf "%s%.6f,%.6f", (i?" ":""), 42.3+i*0.00015, 9.15+i*0.00015}')
  ev 1 lmain "{\"kind\":\"line\",\"visibility\":\"private\",\"name\":\"Mission 1 – Main\",\"colour\":\"red\",\"path.0\":\"$main\"}"
  ev 2 lret "{\"kind\":\"line\",\"visibility\":\"private\",\"name\":\"Mission 1 – Return\",\"colour\":\"blue\",\"path.0\":\"$B,$Y $B,$X $A,$X\"}"
  ev 3 lalt "{\"kind\":\"line\",\"visibility\":\"private\",\"name\":\"Mission 1 – Alternative\",\"colour\":\"green\",\"path.0\":\"$A,$X $A,$Y $B,$Y\"}"
  ev 4 p1 '{"kind":"poi","visibility":"private","name":"Source","lat":"42.303000","lon":"9.153000"}'
  ev 5 p2 '{"kind":"poi","visibility":"private","name":"Pass","lat":"42.305000","lon":"9.155020"}'
  ev 6 m1 '{"kind":"mission","visibility":"private","name":"Mission 1","main":"lmain","alt":"lalt","return":"lret"}'
} > "$out"
