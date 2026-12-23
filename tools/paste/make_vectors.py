#!/usr/bin/env python3
"""Sizes and test vectors of the text to paste (ADR 0006, F-30, D-75, D-78).

    python tools/paste/make_vectors.py           writes tools/paste/vectors.json, prints the size table
    python tools/paste/make_vectors.py --check   writes nothing; exits 1 if vectors.json would change

Standard library only. Encodes with the picked layout (Protocol Buffers wire format, Crockford
base32, pieces of at most 160 characters), decodes back, and asserts that the decoder gets the
same elements from the pieces in any order and names a missing or damaged piece.
"""
import hashlib
import json
import math
import re
import sys
from decimal import ROUND_HALF_UP, Decimal
from pathlib import Path

VECTORS = Path(__file__).with_name("vectors.json")

# Index = number in the text. Fixed for ever: new symbols and colours are added at the end.
SYMBOLS = ["point", "danger", "rally", "resource", "vehicle", "person", "water", "medical", "observation", "custom"] + [
    f"nato.{a}.{f}" for a in ("friend", "hostile", "neutral", "unknown") for f in ("unit", "infantry", "armour", "medical")
] + ["high-seat", "hide", "game-seen", "shot", "blood", "found"]  # F3, December 2026
SYMBOLS += ["base", "camp"]  # D-111, December 2026: a house and a tent (32, 33)
COLOURS = ["red", "orange", "yellow", "green", "blue", "purple", "black", "white"]
KINDS = ["poi", "line", "area", "track", "mission"]  # 0 is the default of proto3, so a point carries no kind; mission: F6c
PACES = ["slow", "normal", "fast"]  # a mission's pace, F6c
ITINERARIES = ["main", "alt", "return"]  # the kind of an itinerary, F6c

ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"  # Crockford base32: no I, L, O, U
PIECE_MAX = 160  # one SMS in GSM 7-bit; under Rattlegram's 170 bytes and the 172 of D-78
PIECE_BYTES = 86  # 138 symbols: 160 - len("OST1 99/99 XXXX ") - len(" XXXX.")


# ---------------------------------------------------------------- positions

def units(deg: str, scale: int) -> int:
    """Degrees as text (format v1) to whole units of 1/scale degree, half away from zero."""
    return int((Decimal(deg) * scale).quantize(Decimal(1), rounding=ROUND_HALF_UP))


# ---------------------------------------------------------------- protobuf wire format

def varint(n: int) -> bytes:
    out = bytearray()
    while True:
        b = n & 0x7F
        n >>= 7
        out.append(b | (0x80 if n else 0))
        if not n:
            return bytes(out)


def zigzag(n: int) -> int:
    return (n << 1) ^ (n >> 63)


def field_varint(no: int, v: int) -> bytes:
    return varint(no << 3) + varint(v) if v else b""


def field_bytes(no: int, b: bytes) -> bytes:
    return varint(no << 3 | 2) + varint(len(b)) + b if b else b""


def field_packed(no: int, values: list, force: bool = False) -> bytes:
    return field_bytes(no, b"".join(varint(v) for v in values)) if force or any(values) else b""


def encode(elements: list, scale: int = 100_000) -> bytes:
    """The pick of ADR 0006, one message in columns (the schema is in the ADR):
    kind = 1 and style = 3 packed, one per element, left out when all are 0; name = 2, one per
    element; count = 4 packed, one per line, area or track; coord = 5 packed sint32, lat then lon
    of every point, each minus the previous one of the same axis in the whole text (the first
    minus 0); glyph = 6, one per point whose symbol is custom; rings = 7 packed (F3, December
    2026), only when a point has rings: for every point in order, its number of rings, then their
    radii in whole metres. A reader that does not know field 7 drops it and loses only the rings.
    sectors = 8 packed (F4, D-98), likewise only when a point has a sector: for every point in
    order, its number of sectors (0 or 1), then for each its two edges in tenths of a degree from
    true north (0 to 3599) and its range in whole metres.
    A mission (F6c, kind 4) has no points: a style 0 and a count 0 so that an older reader stays in
    step, then in field 9 (packed) its pace (0 slow, 1 normal, 2 fast), its number of itineraries and
    for each its kind (0 main, 1 alt, 2 return) and the place of its line among the elements, and in
    field 10 (packed) its leaving time in minutes since 1970 (0: not set), one per mission. Field 4
    is written when a mission is there, even if every count is 0."""
    last = [0, 0]
    kinds, styles, counts, coords, names, glyphs, rings, sectors = [], [], [], [], b"", b"", [], []
    routes, leaves = [], []
    for e in elements:
        kinds.append(KINDS.index(e["kind"]))
        names += varint(2 << 3 | 2) + varint(len(e.get("name", "").encode())) + e.get("name", "").encode()
        if e["kind"] == "poi":
            styles.append(SYMBOLS.index(e.get("symbol", "point")))
            if e.get("symbol") == "custom":  # written even when empty, so the glyphs stay in step
                glyphs += varint(6 << 3 | 2) + varint(len(e["glyph"].encode())) + e["glyph"].encode()
            rings += [len(e.get("rings", []))] + e.get("rings", [])
            s = e.get("sector")
            sectors += [1, round(s["from"] * 10) % 3600, round(s["to"] * 10) % 3600, s["range"]] if s else [0]
        elif e["kind"] == "mission":
            styles.append(0)
            counts.append(0)
            routes += [PACES.index(e.get("pace", "normal")), len(e["itineraries"])]
            for k, at in e["itineraries"]:
                routes += [ITINERARIES.index(k), at]
            leaves.append(e.get("leave", 0))
        else:
            styles.append(COLOURS.index(e.get("colour", "red")))
            counts.append(len(e["points"]))
        for lat, lon in e["points"]:
            for axis, v in enumerate((units(lat, scale), units(lon, scale))):
                coords.append(zigzag(v - last[axis]))
                last[axis] = v
    if not any(e.get("rings") for e in elements):
        rings = []  # no point has rings: the text is what it was before F3
    if not any(e.get("sector") for e in elements):
        sectors = []  # likewise before F4
    return (field_packed(1, kinds) + names + field_packed(3, styles)
            + field_packed(4, counts, force=any(e["kind"] == "mission" for e in elements))
            + field_packed(5, coords) + glyphs + field_packed(7, rings) + field_packed(8, sectors)
            + field_packed(9, routes, force=bool(routes)) + field_packed(10, leaves))


def per_element(elements: list, scale: int = 100_000) -> bytes:
    """Option B1, for its size only: message Paste { repeated Element element = 1; } with
    message Element { uint32 kind = 1; string name = 2; uint32 symbol = 3; string glyph = 4;
    uint32 colour = 5; repeated sint32 coord = 6 [packed]; }, coordinates chained the same way."""
    last = [0, 0]
    out = bytearray()
    for e in elements:
        coords = bytearray()
        for lat, lon in e["points"]:
            for axis, v in enumerate((units(lat, scale), units(lon, scale))):
                coords += varint(zigzag(v - last[axis]))
                last[axis] = v
        body = (
            field_varint(1, KINDS.index(e["kind"]))
            + field_bytes(2, e.get("name", "").encode())
            + field_varint(3, SYMBOLS.index(e.get("symbol", "point")))
            + field_bytes(4, e.get("glyph", "").encode())
            + field_varint(5, COLOURS.index(e.get("colour", "red")))
            + field_bytes(6, bytes(coords))
        )
        out += field_bytes(1, body)
    return bytes(out)


def read_varint(b: bytes, i: int):
    n = shift = 0
    while True:
        n |= (b[i] & 0x7F) << shift
        shift += 7
        i += 1
        if not b[i - 1] & 0x80:
            return n, i


def read_fields(b: bytes):
    i = 0
    while i < len(b):
        key, i = read_varint(b, i)
        if key & 7 == 0:
            v, i = read_varint(b, i)
        elif key & 7 == 2:
            ln, i = read_varint(b, i)
            v, i = b[i:i + ln], i + ln
        else:
            raise ValueError("wire type not used by this format")
        yield key >> 3, v


def unpack(b: bytes) -> list:
    values, i = [], 0
    while i < len(b):
        v, i = read_varint(b, i)
        values.append(v)
    return values


def decode(payload: bytes, scale: int = 100_000, rings: bool = True, sectors: bool = True, missions: bool = True) -> list:
    """`rings=False` reads as a version before F3 did: field 7 is a field it does not know;
    `sectors=False` as a version before F4, field 8; `missions=False` as a version before F6c: kind 4
    and fields 9 and 10 are unknown, so a mission is skipped and its lines and points are read."""
    col = {1: [], 2: [], 3: [], 4: [], 5: [], 6: [], 7: [], 8: [], 9: [], 10: []}
    known = (1, 3, 4, 5) + ((7,) if rings else ()) + ((8,) if sectors else ()) + ((9, 10) if missions else ())
    for no, v in read_fields(payload):
        if no in known:
            col[no] += unpack(v)  # a packed field may come in several parts
        elif no in (2, 6):
            col[no].append(v.decode())
        # any other number: a field of a newer version, skipped
    n = len(col[2])
    kinds = (col[1] + [0] * n)[:n]
    styles = (col[3] + [0] * n)[:n]
    coords = [(z >> 1) ^ -(z & 1) for z in col[5]]
    counts, glyphs, radii, arcs, last, elements = iter(col[4]), iter(col[6]), iter(col[7]), iter(col[8]), [0, 0], []
    routes, leaves, kind_table = iter(col[9]), iter(col[10]), KINDS if missions else KINDS[:4]
    for kind, name, style in zip(kinds, col[2], styles):
        kind = kind_table[kind] if kind < len(kind_table) else None
        size = 1 if kind == "poi" else next(counts)
        points = []
        for _ in range(size):
            last = [last[0] + coords.pop(0), last[1] + coords.pop(0)]
            points.append([str(Decimal(last[0]) / scale), str(Decimal(last[1]) / scale)])
        out = {"kind": kind, "name": name, "points": points}
        if kind == "poi":
            out["symbol"] = SYMBOLS[style] if style < len(SYMBOLS) else "point"
            if out["symbol"] == "custom":
                out["glyph"] = next(glyphs)
            if col[7]:
                found = [next(radii) for _ in range(next(radii))]
                if found:
                    out["rings"] = found
            if col[8]:
                found = [[next(arcs) for _ in range(3)] for _ in range(next(arcs))]
                if found:
                    out["sector"] = {"from": found[0][0] / 10, "to": found[0][1] / 10, "range": found[0][2]}
        elif kind == "mission":
            out["pace"] = PACES[next(routes)]
            out["itineraries"] = [[ITINERARIES[next(routes)], next(routes)] for _ in range(next(routes))]
            out["leave"] = next(leaves, 0)
        else:
            out["colour"] = COLOURS[style] if style < len(COLOURS) else "red"
        if kind:  # a kind of a newer version is skipped; any kind but a point has a count, so the rest still reads
            elements.append(out)
    return elements


# ---------------------------------------------------------------- base32 and pieces

def b32(data: bytes) -> str:
    bits = int.from_bytes(data, "big") << (-len(data) * 8 % 5)
    n = math.ceil(len(data) * 8 / 5)
    return "".join(ALPHABET[(bits >> 5 * (n - 1 - k)) & 31] for k in range(n))


def unb32(text: str, nbytes: int) -> bytes:
    bits = 0
    for c in text:
        bits = bits << 5 | ALPHABET.index(c)
    return (bits >> (len(text) * 5 - nbytes * 8)).to_bytes(nbytes, "big")


def hash20(data: bytes) -> str:
    return b32(hashlib.sha256(data).digest()[:3])[:4]  # the first 20 bits, 4 symbols


def cut(payload: bytes, piece_bytes: int = PIECE_BYTES) -> list:
    parts = [payload[k:k + piece_bytes] for k in range(0, len(payload), piece_bytes)]
    n = len(parts)
    if n > 99:
        raise ValueError("too long: choose fewer elements")
    tid = hash20(payload)
    pieces = []
    for k, part in enumerate(parts, 1):
        data = b32(part)
        check = hash20(f"OST1{k}/{n}{tid}{data}".encode())
        pieces.append(f"OST1 {k}/{n} {tid} {data} {check}.")
    assert all(len(p) <= PIECE_MAX for p in pieces)
    return pieces


PIECE = re.compile(r"\bOST(\d+)\s+(\d{1,2})\s*/\s*(\d{1,2})\s+([0-9A-Z]{4})\s+([0-9A-Z \t\r\n-]+?)\s*\.", re.I)
HAND = str.maketrans("OIL", "011")  # what a hand copy may write for 0 and 1


def read_text(text: str) -> dict:
    """Every piece found in a pasted text. Returns {id: {"n": n, "pieces": {k: data}, "damaged": [k]}}."""
    found = {}
    for m in PIECE.finditer(text):
        version, k, n, tid, rest = m.groups()
        if version != "1":
            raise ValueError("made by a newer OSTIE")
        symbols = re.sub(r"[\s-]", "", rest).upper().translate(HAND)
        tid = tid.upper().translate(HAND)
        data, check = symbols[:-4], symbols[-4:]
        t = found.setdefault(tid, {"n": int(n), "pieces": {}, "damaged": []})
        ok = "U" not in symbols and hash20(f"OST1{k}/{n}{tid}{data}".encode()) == check
        (t["pieces"].__setitem__(int(k), data) if ok else t["damaged"].append(int(k)))
    return found


def assemble(t: dict) -> bytes:
    missing = [k for k in range(1, t["n"] + 1) if k not in t["pieces"]]
    if missing:
        raise LookupError(f"missing or damaged: {missing} of {t['n']}")
    payload = b"".join(unb32(d, len(d) * 5 // 8) for _, d in sorted(t["pieces"].items()))
    return payload


# ---------------------------------------------------------------- the other options, for the size table

def own_layout(elements: list, scale: int = 100_000) -> bytes:
    """Option C: one flag byte (kind, has symbol, has colour), name length, name, symbol, colour,
    number of points, the same delta-chained coordinates. Only its size is used."""
    last = [0, 0]
    out = bytearray()
    for e in elements:
        out.append(0)
        name = e.get("name", "").encode()
        out += varint(len(name)) + name
        if e.get("symbol", "point") != "point":
            out.append(SYMBOLS.index(e["symbol"]))
        if e.get("colour", "red") != "red":
            out.append(COLOURS.index(e["colour"]))
        if e["kind"] != "poi":
            out += varint(len(e["points"]))
        for lat, lon in e["points"]:
            for axis, v in enumerate((units(lat, scale), units(lon, scale))):
                out += varint(zigzag(v - last[axis]))
                last[axis] = v
    return bytes(out)


def readable(elements: list) -> str:
    """Option A: plain words and 10-digit MGRS (15 characters, written here as a placeholder of
    that length: only the size matters)."""
    mgrs = "32ULV9123456789"
    words = []
    for e in elements:
        if e["kind"] == "poi":
            words.append(f"P {mgrs} {e.get('symbol', 'point')} {e['name']};")
        else:
            words.append(f"{e['kind'][0].upper()} {e.get('colour', 'red')} {e['name']}: " + " ".join(mgrs for _ in e["points"]) + ";")
    return "OSTIE1 " + " ".join(words)


def sms_count(chars: int) -> int:
    return 1 if chars <= 160 else math.ceil(chars / 153)


# ---------------------------------------------------------------- sample data

def walk(lat0: float, lon0: float, n: int, step_m: float, seed: int) -> list:
    """A deterministic wandering path: n points about step_m apart, as text with 6 decimals (format v1)."""
    pts, lat, lon, heading, s = [], lat0, lon0, 0.7, seed
    for _ in range(n):
        pts.append([f"{lat:.6f}", f"{lon:.6f}"])
        s = (s * 1103515245 + 12345) % 2**31
        heading += (s / 2**31 - 0.5) * 0.9
        lat += step_m * math.cos(heading) / 111_320
        lon += step_m * math.sin(heading) / (111_320 * math.cos(math.radians(lat)))
    return pts


def simplify(pts: list, tol_m: float) -> list:
    """Douglas-Peucker on a local flat projection: what "a lightened track" means."""
    xy = [(float(lo) * 111_320 * math.cos(math.radians(49.6)), float(la) * 111_320) for la, lo in pts]

    def dp(a: int, b: int) -> list:
        (x1, y1), (x2, y2) = xy[a], xy[b]
        length = math.hypot(x2 - x1, y2 - y1) or 1e-9
        far, far_d = a, 0.0
        for k in range(a + 1, b):
            d = abs((x2 - x1) * (y1 - xy[k][1]) - (x1 - xy[k][0]) * (y2 - y1)) / length
            if d > far_d:
                far, far_d = k, d
        return dp(a, far)[:-1] + dp(far, b) if far_d > tol_m else [a, b]

    return [pts[k] for k in dp(0, len(pts) - 1)]


def cases() -> dict:
    ten = walk(49.6116, 6.1319, 10, 400, 7)
    names = ["Source Ouest", "Parking", "Cabane Nord", "Gué", "Pont cassé", "Ferme", "Antenne", "RV 3", "Chapelle", "Croix"]
    syms = ["water", "vehicle", "rally", "danger", "danger", "resource", "custom", "rally", "point", "person"]
    raw_track = walk(49.6116, 6.1319, 720, 5.5, 3)  # one hour: a fix every 5 s at 4 km/h
    track = simplify(raw_track, 10)
    return {
        "one point, 12-character name": [{"kind": "poi", "name": "Source Ouest", "symbol": "water", "points": [ten[0]]}],
        "ten points": [dict({"kind": "poi", "name": nm, "symbol": sy, "points": [p]}, **({"glyph": "📡"} if sy == "custom" else {}))
                       for nm, sy, p in zip(names, syms, ten)],
        "a line of 20 points": [{"kind": "line", "name": "Montée nord", "colour": "blue", "points": walk(49.6116, 6.1319, 20, 100, 11)}],
        "an area of 6 points": [{"kind": "area", "name": "Zone A", "colour": "orange", "points": walk(49.6116, 6.1319, 6, 300, 5)}],
        f"one hour of track, {len(raw_track)} fixes lightened to {len(track)} points": [{"kind": "track", "name": "Trace 11/12", "points": track}],
    }


EXAMPLE = [
    {"kind": "poi", "name": "Parking", "symbol": "vehicle", "points": [["49.611600", "6.131900"]]},
    {"kind": "poi", "name": "Source", "symbol": "water", "points": [["49.614210", "6.135530"]]},
    {"kind": "poi", "name": "Falaise", "symbol": "danger", "points": [["49.618050", "6.129870"]]},
    {"kind": "line", "name": "Montée", "colour": "blue", "points": [
        ["49.611600", "6.131900"], ["49.612480", "6.133010"], ["49.613350", "6.134720"],
        ["49.614210", "6.135530"], ["49.616020", "6.133100"], ["49.618050", "6.129870"]]},
]


def normalised(elements: list) -> list:
    """What decode() gives back: points rounded to 1e-5 degree, defaults written out."""
    out = []
    for e in elements:
        n = {"kind": e["kind"], "name": e.get("name", ""),
             "points": [[str(Decimal(units(a, 100_000)) / 100_000), str(Decimal(units(o, 100_000)) / 100_000)] for a, o in e["points"]]}
        if e["kind"] == "poi":
            n["symbol"] = e.get("symbol", "point")
            if n["symbol"] == "custom":
                n["glyph"] = e["glyph"]
            if e.get("rings"):
                n["rings"] = e["rings"]
            if e.get("sector"):
                s = e["sector"]
                n["sector"] = {"from": round(s["from"] * 10) % 3600 / 10, "to": round(s["to"] * 10) % 3600 / 10, "range": s["range"]}
        elif e["kind"] == "mission":
            n.update(pace=e.get("pace", "normal"), itineraries=e["itineraries"], leave=e.get("leave", 0))
        else:
            n["colour"] = e.get("colour", "red")
        out.append(n)
    return out


def self_check(elements: list, pieces: list) -> None:
    payload = encode(elements)
    # in reverse order, in one paste with words around, with hand-copy noise in the last piece
    noisy = "Salut, voilà les points : " + "\n".join(reversed(pieces)) + " Merci !"
    last = pieces[-1]
    head, body = last.split(" ", 3)[:3], last.split(" ", 3)[3]
    body = body.lower().replace("0", "o").replace("1", "l")
    body = " ".join(body[k:k + 5] for k in range(0, len(body), 5)).replace(" .", ".")
    noisy = noisy.replace(last, " ".join(head) + " " + body)
    found = read_text(noisy)
    assert list(found) == [pieces[0].split()[2]], found
    assert assemble(found[pieces[0].split()[2]]) == payload
    assert decode(payload) == normalised(elements), (decode(payload), normalised(elements))
    if len(pieces) > 1:
        t = read_text(pieces[0])[pieces[0].split()[2]]
        try:
            assemble(t)
            raise AssertionError("a missing piece went unnoticed")
        except LookupError as e:
            assert "[2]" in str(e) or "2," in str(e)
    words = pieces[0].split(" ")
    words[3] = ("Z" if words[3][0] != "Z" else "Y") + words[3][1:]  # one symbol of the data changed
    t = read_text(" ".join(words))[words[2]]
    assert t["damaged"] == [1] and not t["pieces"]


# F3: a stand with its rings next to a point without; field 7 is written, an older reader drops it.
RINGS = [
    {"kind": "poi", "name": "Big oak", "symbol": "high-seat", "rings": [100, 200], "points": [["49.611600", "6.131900"]]},
    {"kind": "poi", "name": "Parking", "symbol": "vehicle", "points": [["49.614210", "6.135530"]]},
]


# F4: a stand with its sector (300 to 20 degrees, 250 m) next to a point without; field 8 is written, an
# older reader drops it.
SECTOR = [
    {"kind": "poi", "name": "Big oak", "symbol": "high-seat", "sector": {"from": 299.8, "to": 20.0, "range": 250},
     "points": [["49.611600", "6.131900"]]},
    {"kind": "poi", "name": "Parking", "symbol": "vehicle", "points": [["49.614210", "6.135530"]]},
]


# F6c: a mission with its three itineraries and a point (position 1, 2, 3 and 0 among the elements). Fields 9 and 10
# are written, field 4 stays; an older reader skips the mission and reads the point and the lines.
MISSION = [
    {"kind": "poi", "name": "Source", "symbol": "water", "points": [["49.614210", "6.135530"]]},
    {"kind": "line", "name": "Main way", "colour": "red", "points": [["49.611600", "6.131900"], ["49.612480", "6.133010"], ["49.613350", "6.134720"]]},
    {"kind": "line", "name": "By the ridge", "colour": "orange", "points": [["49.611600", "6.131900"], ["49.614210", "6.135530"]]},
    {"kind": "line", "name": "Back by the road", "colour": "red", "points": [["49.613350", "6.134720"], ["49.611600", "6.131900"]]},
    {"kind": "mission", "name": "Mission 1", "pace": "slow", "leave": 29_436_930, "points": [],
     "itineraries": [["main", 1], ["alt", 2], ["return", 3]]},
]


def build() -> dict:
    sizes = []
    for name, els in cases().items():
        pb = encode(els)
        pb10 = encode(els, 10_000)
        own = own_layout(els)
        text = readable(els)
        pieces = cut(pb)
        self_check(els, pieces)
        sizes.append({
            "case": name,
            "A readable, characters": len(text), "A readable, SMS": sms_count(len(text)),
            "B1 protobuf per element, bytes": len(per_element(els)),
            "B protobuf in columns, bytes": len(pb), "B base32 symbols": len(b32(pb)), "B base64 symbols": math.ceil(len(pb) * 4 / 3),
            "B pieces (one SMS and one 172-byte packet each)": len(pieces), "B text, characters": sum(len(p) for p in pieces),
            "B at 10 m, bytes": len(pb10),
            "C own layout, bytes": len(own), "C base32 symbols": len(b32(own)),
        })
    payload = encode(EXAMPLE)
    pieces = cut(payload)
    self_check(EXAMPLE, pieces)
    small = cut(payload, 40)  # the same text cut small, to show and test several pieces
    self_check(EXAMPLE, small)
    return {
        "about": "ADR 0006. Made by tools/paste/make_vectors.py; a future implementation must reproduce every field.",
        "symbols": SYMBOLS, "colours": COLOURS, "kinds": KINDS, "alphabet": ALPHABET,
        "example": {
            "elements": EXAMPLE,
            "decoded": decode(payload),
            "payload_hex": payload.hex(),
            "text_id": hash20(payload),
            "pieces": pieces,
            "pieces_of_40_bytes": small,
        },
        "rings": {
            "elements": RINGS,
            "decoded": decode(cut_and_join(RINGS)),
            "decoded_by_a_version_before_rings": decode(cut_and_join(RINGS), rings=False),
            "payload_hex": encode(RINGS).hex(),
            "pieces": cut(encode(RINGS)),
        },
        "sector": {
            "elements": SECTOR,
            "decoded": decode(cut_and_join(SECTOR)),
            "decoded_by_a_version_before_sectors": decode(cut_and_join(SECTOR), sectors=False),
            "payload_hex": encode(SECTOR).hex(),
            "pieces": cut(encode(SECTOR)),
        },
        "mission": {
            "elements": MISSION,
            "decoded": decode(cut_and_join(MISSION)),
            "decoded_by_a_version_before_missions": decode(cut_and_join(MISSION), missions=False),
            "payload_hex": encode(MISSION).hex(),
            "pieces": cut(encode(MISSION)),
        },
        "sizes": sizes,
    }


def cut_and_join(elements: list) -> bytes:
    pieces = cut(encode(elements))
    self_check(elements, pieces)
    return assemble(read_text(" ".join(pieces))[pieces[0].split()[2]])


def main() -> int:
    out = json.dumps(build(), ensure_ascii=False, indent=2) + "\n"
    if "--check" in sys.argv:
        if not VECTORS.exists() or VECTORS.read_text(encoding="utf-8") != out:
            print("tools/paste/vectors.json is not what make_vectors.py makes", file=sys.stderr)
            return 1
        return 0
    VECTORS.write_text(out, encoding="utf-8", newline="\n")
    for s in json.loads(out)["sizes"]:
        print(json.dumps(s, ensure_ascii=False))
    print("\n".join(json.loads(out)["example"]["pieces"]))
    print("\n".join(json.loads(out)["example"]["pieces_of_40_bytes"]))
    return 0


if __name__ == "__main__":
    sys.exit(main())
