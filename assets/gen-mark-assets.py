#!/usr/bin/env python3
"""Official mark asset set: the chosen geometry, the approved deeper base, as separate files.

Outputs, all with a transparent background so they sit on any surface:
  dsx-mark-1024.png                 the large mark
  dsx-icons/dsx-<n>.png             16, 24, 32, 48, 64, 128, 256, 512, 1024
  dsx.ico                           Windows icon, 16 through 256
  favicon-16.png, favicon-32.png, favicon-48.png, apple-touch-icon-180.png
The mark itself carries no glow in these files: glow is a placement decision, so it is added where the
mark sits on a dark surface rather than baked into the artwork.
"""
import math, os
from PIL import Image, ImageDraw, ImageFilter

BLUE_HI = (86, 158, 255)
VIOLET = (139, 43, 226)
PURPLE_DEEP = (36, 12, 58)
OUT = "/downloads/dsx-assets"
os.makedirs(OUT + "/dsx-icons", exist_ok=True)


def gradient(size, top, mid, bottom, split=0.45):
    w, h = size
    img = Image.new("RGB", (1, h))
    px = img.load()
    for y in range(h):
        t = y / max(1, h - 1)
        if t < split:
            f = t / split
            c = tuple(int(top[i] + (mid[i] - top[i]) * f) for i in range(3))
        else:
            f = (t - split) / (1 - split)
            c = tuple(int(mid[i] + (bottom[i] - mid[i]) * f) for i in range(3))
        px[0, y] = c
    return img.resize((w, h), Image.BILINEAR)


def bar(cx, cy, length, width, angle_deg):
    a = math.radians(angle_deg)
    dx, dy = math.cos(a) * length / 2, math.sin(a) * length / 2
    nx, ny = -math.sin(a) * width / 2, math.cos(a) * width / 2
    return [(cx - dx - nx, cy - dy - ny), (cx + dx - nx, cy + dy - ny),
            (cx + dx + nx, cy + dy + nx), (cx - dx + nx, cy - dy + ny)]


MASTER = 1024
mask = Image.new("L", (MASTER, MASTER), 0)
d = ImageDraw.Draw(mask)
c = MASTER / 2
for ang in (45, -45):
    d.polygon(bar(c, c, MASTER * 0.94, MASTER * 0.20, ang), fill=255)


def render(box):
    m = mask.resize((box, box), Image.LANCZOS)
    grad = gradient((box, box), BLUE_HI, VIOLET, PURPLE_DEEP)
    out = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    out.paste(grad, (0, 0), m)
    return out


mark = render(MASTER)
mark.save(f"{OUT}/dsx-mark-1024.png")

LADDER = (16, 24, 32, 48, 64, 128, 256, 512, 1024)
for n in LADDER:
    render(n).save(f"{OUT}/dsx-icons/dsx-{n}.png")

ICO_SIZES = [(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)]
render(256).save(f"{OUT}/dsx.ico", format="ICO", sizes=ICO_SIZES)

for n in (16, 32, 48):
    render(n).save(f"{OUT}/favicon-{n}.png")
render(180).save(f"{OUT}/apple-touch-icon-180.png")

for root, _, files in os.walk(OUT):
    for f in sorted(files):
        p = os.path.join(root, f)
        print(f"{os.path.getsize(p):>8}  {p}")
