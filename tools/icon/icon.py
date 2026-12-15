"""Draws OSTIE's app icon (D-106): contour lines round a summit, a trail, the grid. One drawing, two palettes.

Run from the repository root (needs Pillow):  python tools/icon/icon.py
Writes the iPhone icon, light and dark, 1024 x 1024 with no alpha (App Store Connect refuses one), and the
Android adaptive icon's two layers, 432 x 432 (108 dp at 4x), the drawing shrunk so that the dark contour, the
summit and the triangle stay inside the 66 dp safe circle.
"""

import math

from PIL import Image, ImageDraw

LIGHT = dict(cream=(244, 239, 227), grid=(214, 208, 192), dark=(30, 62, 44), mid=(92, 130, 104), soft=(158, 182, 160),
             gold=(190, 138, 54))
DARK = dict(cream=(17, 27, 22), grid=(38, 52, 44), dark=(226, 236, 222), mid=(112, 156, 126), soft=(62, 92, 74),
            gold=(236, 178, 84))
S = 2048  # drawn at twice the size, then reduced: smooth edges


def draw(p, size, zoom=1.0):
    """The icon in palette p, size pixels wide; zoom < 1 shrinks the drawing round the centre and fills around it."""
    im = Image.new("RGB", (S, S), p["cream"])
    d = ImageDraw.Draw(im)

    def at(x, y):
        # zoom 1 leaves the numbers untouched, so that the iPhone icon stays the approved one bit for bit
        return (x, y) if zoom == 1 else (S / 2 + (x - S / 2) * zoom, S / 2 + (y - S / 2) * zoom)

    def stroke(pts, c, w, closed=True, dash=None):
        r = w * zoom / 2
        run = 0
        for (x0, y0), (x1, y1) in zip(pts, pts[1:] + (pts[:1] if closed else [])):
            L = math.hypot(x1 - x0, y1 - y0)
            n = max(1, int(L / 2))
            for i in range(n):
                s = run + L * i / n
                if dash and s % (dash[0] + dash[1]) > dash[0]:
                    continue
                x, y = at(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n)
                d.ellipse((x - r, y - r, x + r, y + r), fill=c)
            run += L

    def ring(k):
        pts = []
        for i in range(1440):
            a = 2 * math.pi * i / 1440
            r = (1 + 0.17 * math.cos(4 * (a + math.pi / 4 + 0.12)) + 0.15 * math.cos(2 * (a + math.pi / 4))
                 + 0.03 * math.cos(3 * a + 1))
            pts.append((S * (.5 + k * r * math.cos(a)), S * (.5 + k * r * math.sin(a))))
        return pts

    for g in (.2, .5, .8):
        x, _ = at(S * g, 0)
        d.line((x, 0, x, S), fill=p["grid"], width=round(8 * zoom))
        d.line((0, x, S, x), fill=p["grid"], width=round(8 * zoom))
    for k, c, w in [(.66, "soft", 20), (.555, "mid", 24), (.46, "soft", 20), (.37, "dark", 46), (.295, "mid", 24),
                    (.225, "mid", 24)]:
        stroke(ring(k), p[c], w)
    # the trail: from the foot of the summit to the bottom edge (Catmull-Rom through a few points)
    P = [(.5, .5), (.575, .585), (.655, .665), (.745, .70), (.80, .775), (.775, .88), (.79, 1.02), (.80, 1.1)]
    t = []
    for a, b, c, e in zip(P, P[1:], P[2:], P[3:]):
        for i in range(60):
            u = i / 60
            t.append(tuple(S * .5 * (2 * b[j] + (c[j] - a[j]) * u + (2 * a[j] - 5 * b[j] + 4 * c[j] - e[j]) * u * u
                                     + (3 * b[j] - a[j] - 3 * c[j] + e[j]) * u ** 3) for j in (0, 1)))
    if zoom != 1:
        t.append((t[-1][0], S / zoom))  # the shrunk trail still runs off the bottom edge
    stroke(t, p["cream"], 70, False)
    stroke(t, p["gold"], 32, False, (62, 58))
    d.polygon([at(*q) for q in ring(.135)], fill=p["cream"])
    stroke(ring(.135), p["gold"], 32)
    x, y, h = S * .5, S * .497, S * .062
    d.polygon([at(*q) for q in [(x, y - h), (x + h * 1.0, y + h * .8), (x - h * 1.0, y + h * .8)]], fill=p["gold"])
    d.polygon([at(*q) for q in [(x - h * .06, y - h * .45), (x - h * .06, y + h * .6), (x - h * .66, y + h * .6)]],
              fill=p["cream"])
    return im.resize((size, size), Image.LANCZOS)


if __name__ == "__main__":
    ios = "ios/OSTIE/Assets.xcassets/AppIcon.appiconset/"
    draw(LIGHT, 1024).save(ios + "icon-1024.png")
    draw(DARK, 1024).save(ios + "icon-1024-dark.png")
    # 0.6: the dark contour reaches 0.50 of the side from the centre, the safe circle 33/108 = 0.306
    draw(LIGHT, 432, 0.6).save("app/src/main/res/drawable-nodpi/ic_launcher_foreground.png")
    # the cream as a picture too: no colour is typed in the app's sources (D-93)
    Image.new("RGB", (432, 432), LIGHT["cream"]).save("app/src/main/res/drawable-nodpi/ic_launcher_background.png")
