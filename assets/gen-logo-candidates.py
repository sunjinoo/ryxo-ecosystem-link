#!/usr/bin/env python3
"""Official mark candidates for DESKTOP STUDIO X.

Colour specification is the publisher's, used exactly: almost-black dark navy background,
upper part of the X electric blue, lower part vivid violet and purple, smooth vertical neon
gradient across the X, elegant glow, clean silhouette.

Three executions, differing only in the geometry of the X:
  1. geometric cross, equal arms
  2. two separate slabs that meet but do not merge, with a visible seam
  3. tapered arms, thicker at the outer ends, narrowing to the centre
Each image shows the mark large and at 32 px side by side.
"""
from PIL import Image, ImageDraw, ImageFilter, ImageFont
import math

W, H = 1600, 1000
BG = (7, 10, 20)                     # almost-black dark navy
BLUE = (47, 123, 255)                # electric blue, upper
BLUE_HI = (86, 158, 255)
VIOLET = (139, 43, 226)              # vivid violet, lower
PURPLE = (92, 31, 158)               # purple, deepest
CAPTION = (138, 147, 168)

BIG = 620          # large mark box
SMALL = 32         # the size that decides whether it is a mark at all


def gradient(size, top, mid, bottom):
    """Vertical neon gradient: blue at the top, violet through the middle, purple at the base."""
    w, h = size
    img = Image.new("RGB", (1, h))
    px = img.load()
    for y in range(h):
        t = y / max(1, h - 1)
        if t < 0.5:
            f = t / 0.5
            c = tuple(int(top[i] + (mid[i] - top[i]) * f) for i in range(3))
        else:
            f = (t - 0.5) / 0.5
            c = tuple(int(mid[i] + (bottom[i] - mid[i]) * f) for i in range(3))
        px[0, y] = c
    return img.resize((w, h), Image.BILINEAR)


def bar(cx, cy, length, width, angle_deg):
    """Corners of a rectangle of the given length and width, rotated about its centre."""
    a = math.radians(angle_deg)
    dx, dy = math.cos(a) * length / 2, math.sin(a) * length / 2
    nx, ny = -math.sin(a) * width / 2, math.cos(a) * width / 2
    return [(cx - dx - nx, cy - dy - ny), (cx + dx - nx, cy + dy - ny),
            (cx + dx + nx, cy + dy + nx), (cx - dx + nx, cy - dy + ny)]


def tapered_arm(cx, cy, length, w_outer, w_inner, angle_deg):
    """One arm: wide at the outer end, narrow at the centre."""
    a = math.radians(angle_deg)
    ux, uy = math.cos(a), math.sin(a)          # along the arm
    px, py = -math.sin(a), math.cos(a)         # across the arm
    ox, oy = cx + ux * length, cy + uy * length
    return [(ox + px * w_outer / 2, oy + py * w_outer / 2),
            (ox - px * w_outer / 2, oy - py * w_outer / 2),
            (cx - px * w_inner / 2, cy - py * w_inner / 2),
            (cx + px * w_inner / 2, cy + py * w_inner / 2)]


def mask_cross(size):
    """Execution 1: a true geometric cross with equal arms."""
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    c = size / 2
    for ang in (45, -45):
        d.polygon(bar(c, c, size * 0.94, size * 0.20, ang), fill=255)
    return m


def mask_slabs(size):
    """Execution 2: two slabs that meet but do not merge, with a seam left visible where they cross."""
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    c = size / 2
    d.polygon(bar(c, c, size * 0.94, size * 0.21, 45), fill=255)
    # the second slab is drawn with a gap around it so the seam reads as a join, not a merge
    slab = Image.new("L", (size, size), 0)
    ImageDraw.Draw(slab).polygon(bar(c, c, size * 0.94, size * 0.21, -45), fill=255)
    seam = slab.filter(ImageFilter.MaxFilter(9))
    m.paste(0, (0, 0), seam)            # carve a dark seam where the two slabs cross
    m.paste(255, (0, 0), slab)
    return m


def mask_tapered(size):
    """Execution 3: tapered arms, thicker at the outer ends, narrowing to the centre."""
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    c = size / 2
    arm = size * 0.50
    for ang in (45, 135, 225, 315):
        d.polygon(tapered_arm(c, c, arm, size * 0.235, size * 0.085, ang), fill=255)
    return m


def render(mask, box):
    """Compose the gradient through the mask, add the glow, return an RGBA mark of the given box size."""
    m = mask.resize((box, box), Image.LANCZOS)
    grad = gradient((box, box), BLUE_HI, VIOLET, PURPLE)

    mark = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    mark.paste(grad, (0, 0), m)

    # glow: a wide soft pass plus a tight one, both in the mark's own colours
    wide = m.filter(ImageFilter.GaussianBlur(box * 0.055))
    tight = m.filter(ImageFilter.GaussianBlur(box * 0.012))
    halo = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    halo.paste(grad, (0, 0), wide)
    halo.putalpha(wide.point(lambda v: int(v * 0.55)))
    core = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    core.paste(grad, (0, 0), tight)
    core.putalpha(tight.point(lambda v: int(v * 0.75)))

    out = Image.new("RGBA", (box, box), (0, 0, 0, 0))
    out = Image.alpha_composite(out, halo)
    out = Image.alpha_composite(out, core)
    out = Image.alpha_composite(out, mark)
    return out


def sheet(mask, path, label):
    canvas = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(canvas)
    # faint vignette so the near-black navy reads as a surface, not a flat fill
    for i in range(60):
        a = int(10 * (1 - i / 60))
        d.ellipse([W / 2 - 700 + i * 4, H / 2 - 520 + i * 3, W / 2 + 700 - i * 4, H / 2 + 520 - i * 3],
                  outline=(10 + a, 14 + a, 28 + a))

    big = render(mask, BIG)
    canvas.paste(big, (int(W * 0.10), (H - BIG) // 2), big)

    small = render(mask, SMALL)
    sx, sy = int(W * 0.78), H // 2 - SMALL // 2
    canvas.paste(small, (sx, sy), small)

    try:
        f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 26)
        fb = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 34)
    except Exception:
        f = fb = ImageFont.load_default()
    d.text((int(W * 0.10), H - 96), "620 px", font=f, fill=CAPTION)
    d.text((sx - 8, H // 2 + 44), "32 px", font=f, fill=CAPTION)
    d.text((int(W * 0.10), 64), label, font=fb, fill=(226, 232, 244))
    d.text((int(W * 0.10), 108), "DESKTOP STUDIO X  -  official mark candidate", font=f, fill=CAPTION)
    canvas.save(path)
    print(path, canvas.size)


sheet(mask_cross(BIG), "/downloads/logo-candidate-1-geometric-cross.png", "1. Geometric cross, equal arms")
sheet(mask_slabs(BIG), "/downloads/logo-candidate-2-separate-slabs.png", "2. Separate slabs, visible seam")
sheet(mask_tapered(BIG), "/downloads/logo-candidate-3-tapered-arms.png", "3. Tapered arms, narrowing to centre")
