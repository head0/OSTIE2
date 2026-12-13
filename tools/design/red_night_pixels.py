# Usage: py -3 -I tools/design/red_night_pixels.py <folder of red-night-*.png screenshots>
# 2560 x 1440 (the emulator as the Galaxy S7) is cropped to the app's area; any other size (the iPhone simulator)
# is measured whole.
import sys, os, struct, zlib
# Every pixel of the app's own area (under the status bar, left of the navigation bar, both drawn by Android):
# how many have any green or blue, and the most of each.
def read(path):
    """An 8 or 16 bit RGB or RGBA PNG as rows of (r, g, b), with the standard library alone."""
    data = open(path, 'rb').read()
    i, idat = 8, b''
    while i < len(data):
        n, kind = struct.unpack('>I4s', data[i:i + 8])
        chunk = data[i + 8:i + 8 + n]
        i += 12 + n
        if kind == b'IHDR':
            w, h, depth, colour = struct.unpack('>IIBB', chunk[:10])
        if kind == b'IDAT':
            idat += chunk
    size = depth // 8
    step = {2: 3, 6: 4}[colour] * size
    raw, stride, before, rows = zlib.decompress(idat), w * step, bytearray(w * step), []
    for y in range(h):
        start = y * (stride + 1)
        kind, line = raw[start], bytearray(raw[start + 1:start + 1 + stride])
        for x in range(stride):
            a = line[x - step] if x >= step else 0
            b = before[x]
            c = before[x - step] if x >= step else 0
            if kind == 1:
                line[x] = (line[x] + a) & 255
            elif kind == 2:
                line[x] = (line[x] + b) & 255
            elif kind == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif kind == 4:
                q = a + b - c
                pa, pb, pc = abs(q - a), abs(q - b), abs(q - c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append([(line[x], line[x + size], line[x + 2 * size]) for x in range(0, stride, step)])
        before = line
    return w, h, rows

d = sys.argv[1]
for n in sorted(os.listdir(d)):
    if not n.startswith('red-night'): continue
    w, h, rows = read(os.path.join(d, n))
    box = (0, 0, w, h)
    if (w, h) == (2560, 1440):
        box = (0, 96, 2392, 1440) if "search" not in n else (0, 96, 2392, 620)  # the search: the keyboard is Android's
    px = [rows[y][x] for y in range(box[1], box[3]) for x in range(box[0], box[2])]
    bad = sum(1 for p in px if p[1] or p[2])
    print(f'{n:26s} {box}: {len(px)} pixels, {bad} with green or blue, most green {max(p[1] for p in px)}, most blue {max(p[2] for p in px)}')
