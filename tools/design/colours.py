#!/usr/bin/env python3
"""The numbers of docs/DESIGN-AUDIT-2026-12.md, so that they can be made again or tried on a new colour.

A reference tool, like tools/mgrs: not in the app, not in the build. Standard library only.

    python3 tools/design/colours.py            # every table of the audit
    python3 tools/design/colours.py '#1E6FD9'  # one colour against the map and the other colours drawn on it

The colour values below were copied by hand from the code at commit 167f55e (13/12/2026); the comment
on each table says from which file. Once the colours live in one file of the core (audit, fix 1), a
core test should take over the contrast checks and this script only keeps the distances.

Methods: contrast is the WCAG 2 ratio of relative luminances. The distance between two colours is
CIEDE2000 (checked below against two pairs of Sharma, Wu and Dalal, 2005). Colour blindness is
simulated with the matrices of Machado, Oliveira and Fernandes (2009), severity 1. The daylight
figures are a model, not a measurement: the light the glass reflects (taken as spread evenly, which
is rough for a glossy screen) is added to both colours. What the rods see of a colour is an estimate
too: the screen's three lights are taken as bell-shaped spectra and weighed with the CIE tables of
day vision (1924) and night vision (1951); no screen was measured.
"""
import math
import os
import sys


def rgb(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def hexs(c):
    return '#%02X%02X%02X' % tuple(max(0, min(255, round(x))) for x in c)


def lin(u):
    u /= 255
    return u / 12.92 if u <= 0.04045 else ((u + 0.055) / 1.055) ** 2.4


def unlin(v):
    v = max(0.0, min(1.0, v))
    return 255 * (12.92 * v if v <= 0.0031308 else 1.055 * v ** (1 / 2.4) - 0.055)


def lum(c):
    r, g, b = (lin(x) for x in c)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast(a, b):
    la, lb = lum(a), lum(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)


def over(fg, alpha, bg):
    """A colour at some opacity over another, blended as Compose and SwiftUI do."""
    return tuple(alpha * f + (1 - alpha) * b for f, b in zip(fg, bg))


def lab(c):
    r, g, b = (lin(x) for x in c)
    x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047
    y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b
    z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883

    def f(t):
        return t ** (1 / 3) if t > 216 / 24389 else (24389 / 27 * t + 16) / 116

    fx, fy, fz = f(x), f(y), f(z)
    return 116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)


def de2000_lab(p, q):
    L1, a1, b1 = p
    L2, a2, b2 = q
    C1, C2 = math.hypot(a1, b1), math.hypot(a2, b2)
    Cb = (C1 + C2) / 2
    G = 0.5 * (1 - math.sqrt(Cb ** 7 / (Cb ** 7 + 25 ** 7)))
    a1p, a2p = (1 + G) * a1, (1 + G) * a2
    C1p, C2p = math.hypot(a1p, b1), math.hypot(a2p, b2)

    def hue(a, b):
        return math.degrees(math.atan2(b, a)) % 360 if (a or b) else 0.0

    h1, h2 = hue(a1p, b1), hue(a2p, b2)
    dL, dC = L2 - L1, C2p - C1p
    if C1p * C2p == 0:
        dh = 0
    else:
        dh = h2 - h1
        if dh > 180:
            dh -= 360
        elif dh < -180:
            dh += 360
    dH = 2 * math.sqrt(C1p * C2p) * math.sin(math.radians(dh / 2))
    Lb, Cbp = (L1 + L2) / 2, (C1p + C2p) / 2
    if C1p * C2p == 0:
        hb = h1 + h2
    elif abs(h1 - h2) <= 180:
        hb = (h1 + h2) / 2
    else:
        hb = (h1 + h2 + 360) / 2 if h1 + h2 < 360 else (h1 + h2 - 360) / 2
    T = (1 - 0.17 * math.cos(math.radians(hb - 30)) + 0.24 * math.cos(math.radians(2 * hb))
         + 0.32 * math.cos(math.radians(3 * hb + 6)) - 0.20 * math.cos(math.radians(4 * hb - 63)))
    dth = 30 * math.exp(-((hb - 275) / 25) ** 2)
    Rc = 2 * math.sqrt(Cbp ** 7 / (Cbp ** 7 + 25 ** 7))
    Sl = 1 + 0.015 * (Lb - 50) ** 2 / math.sqrt(20 + (Lb - 50) ** 2)
    Sc, Sh = 1 + 0.045 * Cbp, 1 + 0.015 * Cbp * T
    Rt = -math.sin(math.radians(2 * dth)) * Rc
    return math.sqrt((dL / Sl) ** 2 + (dC / Sc) ** 2 + (dH / Sh) ** 2 + Rt * (dC / Sc) * (dH / Sh))


def de2000(c1, c2):
    return de2000_lab(lab(c1), lab(c2))


CVD = {
    'protan': ((0.152286, 1.052583, -0.204868), (0.114503, 0.786281, 0.099216), (-0.003882, -0.048116, 1.051998)),
    'deutan': ((0.367322, 0.860646, -0.227968), (0.280085, 0.672501, 0.047413), (-0.011820, 0.042940, 0.968881)),
    'tritan': ((1.255528, -0.076749, -0.178779), (-0.078411, 0.930809, 0.147602), (0.004733, 0.691367, 0.303900)),
}
SIGHTS = ('normal',) + tuple(CVD)


def seen(c, sight):
    if sight == 'normal':
        return c
    v = [lin(x) for x in c]
    return tuple(unlin(sum(m * x for m, x in zip(row, v))) for row in CVD[sight])


def distances(a, b):
    return {s: de2000(seen(a, s), seen(b, s)) for s in SIGHTS}


def lightness(c):  # core/src/commonMain/kotlin/ostie/core/map/MapNight.kt
    return int(255 * ((0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]) / 255) ** 0.75)


def overlay(c, theme):
    """MapNight.overlay: what a colour drawn on the map becomes at night and in red night."""
    if theme == 'DAY':
        return c
    if theme == 'RED_NIGHT':
        return (int(40 + lightness(c) * 0.82), 0, 0)
    return tuple(min(x, 0xD8) for x in c)


def in_daylight(a, b, lux, nits=855.0, reflectance=0.046):
    """Ratio of the two luminances once the glass reflects the daylight onto both (a model)."""
    glare = lux * reflectance / math.pi
    la, lb = lum(a) * nits + glare, lum(b) * nits + glare
    return max(la, lb) / min(la, lb)


# core/src/commonMain/kotlin/ostie/core/design/Design.kt (Design.day, night, redNight)
PALETTES = {
    'day': dict(panel='#14181B', raised='#232A2F', ink='#F4F1E8', muted='#DAD6CC', line='#374047', accent='#FF7A1A',
                accentInk='#14181B', error='#FF5A4A'),
    'night': dict(panel='#0A0C0D', raised='#15191C', ink='#C9C4B6', muted='#959184', line='#272D32', accent='#C8600E',
                  accentInk='#0A0C0D', error='#E5503F'),
    'red night': dict(panel='#000000', raised='#140000', ink='#FF0000', muted='#F00000', line='#500000',
                      accent='#FF0000', accentInk='#000000', error='#FF0000'),
}

# core/src/commonMain/kotlin/ostie/core/design/Design.kt (MapColours)
ON_THE_MAP = {
    'grid': '#C2006B', 'measure': '#141414', 'track, my position': '#1E6FD9', 'target': '#FF7A1A',
    'keep frame': '#FF7A1A', 'plain point': '#E5484D', 'rings of a point': '#222222', 'sector': '#B3261E',
    'drawn red': '#E53935', 'drawn orange': '#FB8C00', 'drawn yellow': '#FDD835', 'drawn green': '#43A047',
    'drawn blue': '#1E88E5', 'drawn purple': '#8E24AA', 'drawn black': '#212121', 'drawn white': '#FAFAFA',
    'NATO hostile': '#FF8080', 'NATO friend': '#80E0FF', 'NATO neutral': '#AAFFAA', 'NATO unknown': '#FFFF80',
}

# app/src/main/assets/map/style.json and contours-layers.json: the day map itself
THE_MAP = {
    'map: ground': '#FBFAF6', 'map: woods': '#C6EEA6', 'map: water': '#7CBCEB', 'map: stream': '#7CBCEB',
    'map: yellow road': '#F2DC7A', 'map: orange road': '#F0B070', 'map: motorway': '#E27F76',
    'map: path': '#4A4A4A', 'map: rail': '#222222', 'map: building': '#8A8A8A', 'map: boundary': '#8F7FA3', 'map: contour': '#A8693A',
    'map: index contour': '#8A4F22',
}


# CIE 1924 V (day vision) and CIE 1951 V' (night vision, the rods), 400 to 700 nm every 10 nm
V_DAY = [0.0004, 0.0012, 0.0040, 0.0116, 0.023, 0.038, 0.060, 0.091, 0.139, 0.208, 0.323, 0.503, 0.710, 0.862, 0.954,
         0.995, 0.995, 0.952, 0.870, 0.757, 0.631, 0.503, 0.381, 0.265, 0.175, 0.107, 0.061, 0.032, 0.017, 0.0082,
         0.0041]
V_NIGHT = [0.00929, 0.03484, 0.0966, 0.1998, 0.3281, 0.455, 0.567, 0.676, 0.793, 0.904, 0.982, 0.997, 0.935, 0.811,
           0.650, 0.481, 0.3288, 0.2076, 0.1212, 0.0655, 0.03315, 0.01593, 0.00737, 0.003335, 0.001497, 0.000677,
           0.0003129, 0.000148, 0.0000715, 0.00003533, 0.0000178]


def _at(table, nm):
    i = min(int((nm - 400) // 10), 29)
    f = (nm - 400 - 10 * i) / 10
    return table[i] * (1 - f) + table[i + 1] * f


def night_per_day(peak, width):
    """For one light of the screen (a bell around `peak`, `width` nm at half height): what the rods
    get from it for one unit of what day vision gets."""
    sigma = width / 2.3548
    bell = [(nm, math.exp(-0.5 * ((nm - peak) / sigma) ** 2)) for nm in range(400, 701)]
    return sum(b * _at(V_NIGHT, nm) for nm, b in bell) / sum(b * _at(V_DAY, nm) for nm, b in bell)


def rods(c, red=(625, 40), green=(528, 35), blue=(458, 22)):
    """What the rods get from a colour, split between the screen's red, green and blue lights."""
    r, g, b = (lin(x) for x in c)
    return (0.2126 * r * night_per_day(*red), 0.7152 * g * night_per_day(*green),
            0.0722 * b * night_per_day(*blue))


def table_contrast():
    print('1. Contrast in the panels (WCAG: 4.5 for text, 3 for a shape that carries a meaning)\n')

    def row(name, fg, bg, need):
        c = contrast(fg, bg)
        print(f'   {name:52s} {hexs(fg)} on {hexs(bg)} {c:6.2f}  {"" if c >= need else "under " + str(need)}')

    for theme, p in PALETTES.items():
        panel, ink, muted = rgb(p['panel']), rgb(p['ink']), rgb(p['muted'])
        print(f'   {theme}')
        row('text on the panel', ink, panel, 4.5)
        row('secondary text on the panel', muted, panel, 4.5)
        raised = rgb(p['raised'])
        row('text on raised', ink, raised, 4.5)
        row('secondary text on raised', muted, raised, 4.5)
        row('text on the selected line (inverted: panel on ink)', panel, ink, 4.5)
        row('text on the selected Delete line (panel on error)', panel, rgb(p['error']), 4.5)
        row('Delete on the panel', rgb(p['error']), panel, 4.5)
        row('Delete on raised', rgb(p['error']), raised, 4.5)
        row('main button: accentInk on accent', rgb(p['accentInk']), rgb(p['accent']), 4.5)
        row('chosen tab: accent outline against raised', rgb(p['accent']), raised, 3)
        iphone_delete = overlay(rgb('#E5484D'), theme.upper().replace(' ', '_'))
        row('Delete on the panel (iPhone, #E5484D)', iphone_delete, panel, 4.5)
        row('icon on the Actions button', rgb(p['accentInk']), rgb(p['accent']), 3)
        row('selected line against the panel', ink, panel, 3)
        row('picked line against the panel (iPhone, 12 %)', over(ink, 0.12, panel), panel, 3)
        row('button surface against the panel', rgb(p['raised']), panel, 3)
        row('line between two lines of a list', rgb(p['line']), panel, 3)
        for alpha in (0.75, 0.7, 0.6):
            row(f'iPhone secondary text, ink at {alpha:.2f}', over(ink, alpha, panel), panel, 4.5)
        row('label that cannot act (35 %) against one that can', over(ink, 0.35, raised), ink, 3)
        row('label that cannot act against one that can (iPhone)', over(ink, 0.45, panel), ink, 3)
        print()


def table_daylight():
    p = PALETTES['day']
    panel, ink, muted = rgb(p['panel']), rgb(p['ink']), rgb(p['muted'])
    rows = [
        ('text on the panel', ink, panel),
        ('white text on black, for comparison', rgb('#FFFFFF'), rgb('#000000')),
        ('secondary text, Android (muted)', muted, panel),
        ('secondary text, iPhone (ink at 60 %)', over(ink, 0.6, panel), panel),
        ('picked line, iPhone (ink at 12 %)', over(ink, 0.12, panel), panel),
        ('selected line inverted (the mock-up, Android since U2)', ink, panel),
        ('selected line filled with the accent', rgb(p['accent']), panel),
        ('button surface against the panel', rgb(p['raised']), panel),
        ('line between two lines of a list', rgb(p['line']), panel),
        ('a dark map button on the map ground', panel, rgb('#FBFAF6')),
        ('the Actions button on the map ground', rgb(p['accent']), rgb('#FBFAF6')),
    ]
    light = (('indoors', 500), ('overcast', 10_000), ('daylight', 20_000), ('direct sun', 100_000))
    print('2. The day theme outdoors: ratio left once the glass reflects the daylight. A model: screen white')
    print('   at 855 nits and glass reflecting 4.6 %, the figures DisplayMate gave for the Galaxy S7 at its')
    print('   brightest. The closer to 1, the less is left of the difference.\n')
    print(f'   {"":40s}' + ''.join(f'{name:>14s}' for name, _ in light))
    print(f'   {"":40s}' + ''.join(f'{format(lux, ",") + " lx":>14s}' for _, lux in light))
    for name, a, b in rows:
        print(f'   {name:40s}' + ''.join(f'{in_daylight(a, b, lux):>14.2f}' for _, lux in light))
    print()


def table_map(limit=12.0):
    print('3. Colours drawn on the map that come close to each other or to the map (CIEDE2000; about 2 is')
    print('   the smallest difference seen side by side; under about 10, two thin lines apart on a busy map')
    print('   are easily taken for each other)\n')
    names = list(ON_THE_MAP)
    pairs = []
    for i, x in enumerate(names):
        for y in names[i + 1:]:
            pairs.append((x, y, distances(rgb(ON_THE_MAP[x]), rgb(ON_THE_MAP[y]))))
        for y, c in THE_MAP.items():
            pairs.append((x, y, distances(rgb(ON_THE_MAP[x]), rgb(c))))
    print(f'   {"":42s} normal protan deutan tritan')
    for x, y, d in sorted(pairs, key=lambda p: p[2]['normal']):
        if d['normal'] < limit:
            print(f'   {x + " / " + y:42s}' + ''.join(f'{d[s]:7.1f}' for s in SIGHTS))
    print('\n   Far apart for most eyes, close for the red-green colour blind (about one man in twelve):\n')
    for x, y, d in sorted(pairs, key=lambda p: min(p[2]['protan'], p[2]['deutan'])):
        if d['normal'] >= 20 and min(d['protan'], d['deutan']) < 8 and not y.startswith('map'):
            print(f'   {x + " / " + y:42s}' + ''.join(f'{d[s]:7.1f}' for s in SIGHTS))
    print()


# Finding 4 of DESIGN-AUDIT-2026-12.md, and what tells each pair apart since U4 besides colour (rule 3)
AUDIT_PAIRS = [
    ('track, my position', 'map: stream', 'a white casing; a saved track dotted'),
    ('measure', 'grid', 'black on a white casing, the grid magenta'),
    ('measure', 'map: path', 'a white casing and solid; the paths dashed'),
    ('target', 'map: orange road', 'a ring on a white casing, not a disc'),
    ('keep frame', 'drawn orange', 'dashed'),
    ('target', 'keep frame', 'a ring, the frame a dashed rectangle'),
    ('measure', 'rings of a point', 'the measure\'s rings: dashes three times as long, no numbers'),
    ('sector', 'drawn red', 'F4: hatched inside, a drawn area filled evenly; a wedge from a point'),
    ('sector', 'measure', 'F4: a closed hatched wedge, the measure one open line'),
    ('sector', 'rings of a point', 'F4: a solid outline, the rings dashed with numbers'),
    ('sector', 'plain point', 'F4: a wedge, the point a small disc at its tip'),
    ('drawn blue', 'map: stream', 'a casing'),
    ('drawn black', 'map: path', 'a casing, and solid'),
]


def table_audit_pairs():
    print('5. The pairs of finding 4 of the audit, and what tells them apart besides colour (U4)\n')
    both = {**ON_THE_MAP, **THE_MAP}
    for x, y, told in AUDIT_PAIRS:
        d = distances(rgb(both[x]), rgb(both[y]))['normal']
        print(f'   {x + " / " + y:42s}{d:7.1f}   {told}')
    print()


def table_red_night():
    print('4. Red night: the one red each colour drawn on the map becomes (MapNight.overlay; the symbols of')
    print('   points go through a matrix of their own in SymbolIcons, a few levels away)\n')
    for name, h in sorted(ON_THE_MAP.items(), key=lambda kv: overlay(rgb(kv[1]), 'RED_NIGHT')):
        print(f'   {name:22s} {h} -> {hexs(overlay(rgb(h), "RED_NIGHT"))}')
    print()


def table_rods():
    print('6. Red night: what the rods get from the reds of the panels (an estimate; three guesses for the')
    print('   screen\'s red light, as peak and width in nm)\n')
    for red in ((615, 40), (625, 40), (630, 35)):
        r, g, b = night_per_day(*red), night_per_day(528, 35), night_per_day(458, 22)
        print(f'   red light {red}: for the same day brightness the rods get {g / r:.0f} times more from the')
        print(f'   green light than from the red one, {b / r:.0f} times more from the blue one')
        for name, h in (('old ink', '#E3251B'), ('old second', '#A11C14'), ('old line', '#4D0D09'),
                        ('ink', '#FF0000'), ('secondary', '#F00000'), ('line', '#500000')):
            parts = rods(rgb(h), red=red)
            alone = sum(rods((rgb(h)[0], 0, 0), red=red))
            print(f'      {name:10s} {h}: {1 - parts[0] / sum(parts):4.0%} of it from its green and blue;'
                  f' {sum(parts) / alone:.1f} times the same red alone')
        ink, pure = sum(rods(rgb('#E3251B'), red=red)), sum(rods(rgb('#FF0000'), red=red))
        print(f'      the ink against pure #FF0000: {ink / pure:.1f} times\n')
    for h in ('#E3251B', '#FF0000', '#F00000', '#B00000'):
        print(f'   {h} on black: {contrast(rgb(h), (0, 0, 0)):.2f}')
    print()


def one_colour(h):
    c = rgb(h)
    print(f'{hexs(c)} against what is on the map (CIEDE2000: normal, protan, deutan, tritan)\n')
    for name, other in sorted({**ON_THE_MAP, **THE_MAP}.items(), key=lambda kv: de2000(c, rgb(kv[1]))):
        d = distances(c, rgb(other))
        print(f'   {name:22s} {other}' + ''.join(f'{d[s]:7.1f}' for s in SIGHTS))
    print(f'\nnight {hexs(overlay(c, "NIGHT"))}, red night {hexs(overlay(c, "RED_NIGHT"))}')
    for theme, p in PALETTES.items():
        print(f'as text on the {theme} panel: {contrast(c, rgb(p["panel"])):.2f}')


def main():
    assert abs(de2000_lab((50.0, 2.6772, -79.7751), (50.0, 0.0, -82.7485)) - 2.0425) < 1e-3
    assert abs(de2000_lab((50.0, 2.5, 0.0), (73.0, 25.0, -18.0)) - 27.1492) < 1e-3
    assert abs(contrast(rgb('#FFFFFF'), rgb('#000000')) - 21) < 1e-9
    if len(sys.argv) > 1:
        one_colour(sys.argv[1])
    else:
        table_contrast()
        table_daylight()
        table_map()
        table_red_night()
        table_audit_pairs()
        table_rods()


if __name__ == '__main__':
    try:
        main()
    except BrokenPipeError:  # the output was cut short, as by `| head`
        os.dup2(os.open(os.devnull, os.O_WRONLY), sys.stdout.fileno())
