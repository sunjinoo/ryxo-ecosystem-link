#!/usr/bin/env python3
"""Chosen mark, revised: candidate 1 geometry (geometric cross, equal arms) with a deeper base.

Top electric blue unchanged (#569EFF), violet through the middle unchanged (#8B2BE2), bottom falling
away to a much darker purple (#240C3A) so the lower arms settle toward the navy while the silhouette
still holds. Shown large, at 32 px, and on a mid-grey taskbar strip at 32 and 48 px.
"""
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import math

W, H = 1600, 1000
BG = (7, 10, 20)
BLUE_HI = (86, 158, 255)
VIOLET = (139, 43, 226)
PURPLE_DEEP = (36, 12, 58)
TASKBAR = (110, 116, 128)
CAPTION = (138, 147, 168)
BIG, SMALL = 620, 32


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


def mask_cross(size):
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    c = size / 2
    for ang in (45, -45):
        d.polygon(bar(c, c, size * 0.94, size * 0.20, ang), fill=255)
    return m


def render(mask, box, glow=True):
    m = mask.resize((box, box), Image.LANCZOS)
    grad = gradient((box, box), BLUE_HI, VIOLET, PURPLE_DEEP)
    mark = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    mark.paste(grad, (0, 0), m)
    if not glow:
        return mark
    wide = m.filter(ImageFilter.GaussianBlur(box * 0.055))
    tight = m.filter(ImageFilter.GaussianBlur(box * 0.012))
    out = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    halo = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    halo.paste(grad, (0, 0), wide)
    halo.putalpha(wide.point(lambda v: int(v * 0.55)))
    core = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    core.paste(grad, (0, 0), tight)
    core.putalpha(tight.point(lambda v: int(v * 0.75)))
    out = Image.alpha_composite(out, halo)
    out = Image.alpha_composite(out, core)
    return Image.alpha_composite(out, mark)


MASK = mask_cross(BIG)
canvas = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(canvas)
for i in range(60):
    a = int(10 * (1 - i / 60))
    d.ellipse([W / 2 - 700 + i * 4, H / 2 - 520 + i * 3, W / 2 + 700 - i * 4, H / 2 + 520 - i * 3],
              outline=(10 + a, 14 + a, 28 + a))

big = render(MASK, BIG)
canvas.paste(big, (int(W * 0.10), (H - BIG) // 2 - 40), big)

# right column: 32 px on the navy, then a mid-grey taskbar strip with 32 and 48 px
x = int(W * 0.76)
canvas.paste(render(MASK, SMALL), (x, 210), render(MASK, SMALL))
canvas.paste(render(MASK, 48), (x + 70, 202), render(MASK, 48))

strip = Image.new("RGB", (330, 96), TASKBAR)
sx, sy = int(W * 0.71), 420
canvas.paste(strip, (sx, sy))
for i, size in enumerate((32, 48)):
    m = render(MASK, size, glow=False)
    canvas.paste(m, (sx + 26 + i * 90, sy + (96 - size) // 2), m)

try:
    f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 24)
    fs = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 20)
    fb = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 34)
except Exception:
    f = fs = fb = ImageFont.load_default()
d.text((int(W * 0.10), 56), "Chosen mark, deeper base", font=fb, fill=(226, 232, 244))
d.text((int(W * 0.10), 100), "DESKTOP STUDIO X  -  geometric cross, equal arms", font=f, fill=CAPTION)
d.text((x - 4, 268), "32 px and 48 px on the navy", font=fs, fill=CAPTION)
d.text((sx, sy - 34), "on a mid-grey taskbar, no glow", font=fs, fill=CAPTION)
d.text((int(W * 0.10), H - 96), "620 px", font=f, fill=CAPTION)
canvas.save("/downloads/logo-final-deep-base.png")
print("written", canvas.size)
