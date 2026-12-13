# Usage: py -3 -I tools/design/red_night_pixels.py <folder of red-night-*.png screenshots, 2560 x 1440 landscape>
import sys, os
from PIL import Image
# Every pixel of the app's own area (under the status bar, left of the navigation bar, both drawn by Android):
# how many have any green or blue, and the most of each.
d = sys.argv[1]
for n in sorted(os.listdir(d)):
    if not n.startswith('red-night'): continue
    im = Image.open(os.path.join(d, n)).convert('RGB')
    w, h = im.size
    box = (0, 96, 2392, 1440) if "search" not in n else (0, 96, 2392, 620)  # the search: the keyboard is Android's
    px = list(im.crop(box).get_flattened_data())
    bad = sum(1 for p in px if p[1] or p[2])
    print(f'{n:26s} {box}: {len(px)} pixels, {bad} with green or blue, most green {max(p[1] for p in px)}, most blue {max(p[2] for p in px)}')
