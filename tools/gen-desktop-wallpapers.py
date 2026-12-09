#!/usr/bin/env python3
"""Build-time wallpaper generator for the RYXO desktop themes.

Every background is drawn here from the theme's own palette and its own scene recipe. No photographs, no AI
images, no reused asset: each theme's scene function composes the picture from primitives, and the seed varies
the structure (building heights, node placement, ring counts, star density) so two themes that share a recipe are
still different pictures rather than one picture in two tints.

    python3 tools/gen-desktop-wallpapers.py [--only 01,02] [--size 2560x1440]
"""
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.environ.get("RYXO_WALL_OUT") or os.path.join(ROOT, "app", "resources", "backgrounds")
# The size is a parameter so the same generator can produce the masters an edition ships.
WALL_SIZE = os.environ.get("RYXO_WALL_SIZE", "")


def hex2rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def shade(c, f):
    return tuple(max(0, min(255, int(c[i] * f))) for i in range(3))


def vertical_gradient(size, top, bottom):
    w, h = size
    img = Image.new("RGB", (1, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        d.point((0, y), mix(top, bottom, y / max(1, h - 1)))
    return img.resize((w, h), Image.BILINEAR)


def radial_glow(size, center, radius, color, strength=1.0):
    w, h = size
    layer = Image.new("RGB", (w, h), (0, 0, 0))
    d = ImageDraw.Draw(layer)
    steps = 28
    for i in range(steps, 0, -1):
        r = radius * i / steps
        f = strength * (1 - i / steps) ** 2
        c = tuple(int(color[k] * f) for k in range(3))
        d.ellipse([center[0] - r, center[1] - r, center[0] + r, center[1] + r], fill=c)
    return layer.filter(ImageFilter.GaussianBlur(radius * 0.16))


def add(base, layer):
    return Image.blend(base, Image.blend(base, layer, 0.0), 0.0) if False else Image.eval(
        Image.merge("RGB", [
            Image.blend(base.split()[i], layer.split()[i], 0.0) for i in range(3)]), lambda v: v)


def screen(base, layer):
    """Additive-ish combination that keeps highlights from clipping to white."""
    b = base.split()
    l = layer.split()
    out = []
    for i in range(3):
        out.append(Image.eval(Image.merge("L", [b[i]]), lambda v: v))
    import PIL.ImageChops as chops
    inv = Image.eval(layer, lambda v: 255 - v)
    return chops.multiply(base, inv).point(lambda v: v) if False else chops.add(
        chops.multiply(base, Image.eval(layer, lambda v: 255 - v).point(lambda v: v)), layer)


def blend_lighter(base, layer):
    import PIL.ImageChops as chops
    return chops.add(base, layer)



def feathered_polygon(img, pts, color, blur=9):
    """Fill a polygon with a soft edge, so a terrain layer meets the one behind it instead of cutting it."""
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    if blur:
        mask = mask.filter(ImageFilter.GaussianBlur(blur))
    return Image.composite(Image.new("RGB", img.size, color), img, mask)


def vignette(img, strength=0.55):
    w, h = img.size
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    d.ellipse([-w * 0.25, -h * 0.35, w * 1.25, h * 1.35], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(min(w, h) * 0.08))
    dark = Image.new("RGB", (w, h), (0, 0, 0))
    return Image.composite(img, Image.blend(img, dark, strength), mask)


# ---------------------------------------------------------------------------- scenes

def scene_city_skyline(size, p, rnd):
    """Layered skyline with sparse lit windows, atmospheric haze and a glow at the horizon."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.45), mix(bg, accent, 0.22))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.62), int(h * 0.60)), int(w * 0.55), accent, 0.30))
    d = ImageDraw.Draw(img)
    for i in range(int(500 * (0.5 + rnd.random()))):
        x, y = rnd.randint(0, w), rnd.randint(0, int(h * 0.62))
        r = rnd.choice([1, 1, 2])
        d.ellipse([x, y, x + r, y + r], fill=mix(text, accent, rnd.random() * 0.4))

    layers = 4
    for layer in range(layers):
        depth = layer / (layers - 1.0)          # 0 far, 1 near
        body = mix(mix(bg, panel, 0.35 + 0.45 * depth), bg, 0.55 * (1 - depth))
        haze = mix(bg, accent, 0.20 * (1 - depth))
        base_y = int(h * (0.58 + 0.10 * depth))
        x = -60
        while x < w + 60:
            bw = int(w * rnd.uniform(0.045, 0.10) * (0.75 + 0.45 * depth))
            bh = int(h * rnd.uniform(0.14, 0.40) * (0.45 + 0.75 * depth))
            top = base_y - bh
            d.rectangle([x, top, x + bw, h], fill=mix(body, haze, 0.35))
            if rnd.random() < 0.4:
                sw = int(bw * rnd.uniform(0.25, 0.5))
                d.rectangle([x + (bw - sw) // 2, top - int(bh * 0.14), x + (bw + sw) // 2, top],
                            fill=mix(body, haze, 0.45))
            win = mix(accent, alt, rnd.random() * 0.5)
            density = 0.10 + 0.06 * depth
            for wy in range(top + 14, min(h, top + int(bh * 0.92)), 16):
                for wx in range(x + 7, x + bw - 6, 12):
                    if rnd.random() < density:
                        d.rectangle([wx, wy, wx + 3, wy + 6],
                                    fill=shade(mix(win, haze, 0.45), rnd.uniform(0.55, 1.05)))
            x += bw + int(w * rnd.uniform(0.003, 0.012))

    haze_band = Image.new("RGB", size, (0, 0, 0))
    hd = ImageDraw.Draw(haze_band)
    for i in range(40):
        y = int(h * (0.52 + i * 0.004))
        hd.line([0, y, w, y], fill=shade(mix(bg, accent, 0.35), 0.06 + 0.004 * i))
    img = blend_lighter(img, haze_band.filter(ImageFilter.GaussianBlur(h * 0.01)))
    return vignette(img, 0.55)


def scene_city_neon_dense(size, p, rnd):
    """Dense signage wall: stacked lit panels with vertical and horizontal signs."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), shade(panel, 0.9))
    d = ImageDraw.Draw(img)
    for i in range(70):
        x = rnd.randint(0, w)
        y = rnd.randint(0, h)
        bw = rnd.randint(int(w * 0.02), int(w * 0.09))
        bh = rnd.randint(int(h * 0.02), int(h * 0.16))
        col = mix(accent, alt, rnd.random())
        d.rectangle([x, y, x + bw, y + bh], outline=shade(col, 0.7), width=2)
        for k in range(rnd.randint(2, 6)):
            yy = y + 8 + k * (bh // 7)
            d.line([x + 6, yy, x + bw - 6, yy], fill=shade(col, rnd.uniform(0.4, 1.0)), width=2)
    for i in range(18):
        x = rnd.randint(0, w)
        y = rnd.randint(0, int(h * 0.6))
        bw = rnd.randint(int(w * 0.012), int(w * 0.03))
        bh = rnd.randint(int(h * 0.12), int(h * 0.4))
        col = mix(accent, alt, rnd.random())
        d.rectangle([x, y, x + bw, y + bh], fill=shade(col, 0.35), outline=col, width=3)
        for k in range(6):
            yy = y + 14 + k * (bh // 7)
            d.line([x + 5, yy, x + bw - 5, yy], fill=col, width=3)
    glow = radial_glow(size, (int(w * 0.3), int(h * 0.45)), int(w * 0.4), accent, 0.35)
    img = blend_lighter(img, glow)
    glow2 = radial_glow(size, (int(w * 0.78), int(h * 0.35)), int(w * 0.35), alt, 0.3)
    img = blend_lighter(img, glow2)
    return vignette(img, 0.6)


def scene_city_rain_reflect(size, p, rnd):
    """Wet street: buildings above, their light smeared into reflections below."""
    w, h = size
    bg, panel, accent, alt, text = p
    horizon = int(h * 0.52)
    img = vertical_gradient(size, shade(bg, 0.7), shade(panel, 0.8))
    d = ImageDraw.Draw(img)
    x = -30
    while x < w + 30:
        bw = int(w * rnd.uniform(0.04, 0.10))
        bh = int(h * rnd.uniform(0.12, 0.42))
        col = mix(panel, bg, rnd.random() * 0.5)
        d.rectangle([x, horizon - bh, x + bw, horizon], fill=col)
        for wy in range(horizon - bh + 10, horizon - 6, 14):
            for wx in range(x + 6, x + bw - 6, 12):
                if rnd.random() < 0.4:
                    d.rectangle([wx, wy, wx + 5, wy + 7],
                                fill=mix(accent, alt, rnd.random()))
        x += bw + rnd.randint(3, 14)
    top = img.crop((0, 0, w, horizon))
    mirror = top.transpose(Image.FLIP_TOP_BOTTOM)
    mirror = mirror.filter(ImageFilter.GaussianBlur(w * 0.006))
    street = Image.new("RGB", (w, h - horizon), shade(panel, 0.6))
    street.paste(Image.blend(street, mirror.resize((w, h - horizon)), 0.55), (0, 0))
    img.paste(street, (0, horizon))
    d = ImageDraw.Draw(img)
    for i in range(int(w * 0.5)):
        x = rnd.randint(0, w)
        y = rnd.randint(0, h)
        ln = rnd.randint(10, 40)
        d.line([x, y, x + 2, y + ln], fill=mix(text, accent, 0.4), width=1)
    glow = radial_glow(size, (int(w * 0.5), horizon), int(w * 0.6), accent, 0.25)
    img = blend_lighter(img, glow)
    return vignette(img, 0.5)


def scene_city_alley(size, p, rnd):
    """One-point perspective alley with neon signs receding."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.85), shade(panel, 0.5))
    d = ImageDraw.Draw(img)
    vx, vy = w * 0.52, h * 0.5
    for i in range(14):
        t = i / 14
        lw = int(w * 0.42 * (1 - t) + w * 0.02)
        lh = int(h * 0.5 * (1 - t) + h * 0.02)
        col = mix(panel, bg, t)
        d.polygon([(vx - lw, vy - lh), (vx - lw * 0.92, vy + lh * 1.2), (vx - lw * 0.5, vy + lh * 0.7),
                   (vx - lw * 0.5, vy - lh * 0.6)], fill=col)
        d.polygon([(vx + lw, vy - lh), (vx + lw * 0.92, vy + lh * 1.2), (vx + lw * 0.5, vy + lh * 0.7),
                   (vx + lw * 0.5, vy - lh * 0.6)], fill=shade(col, 0.9))
    for i in range(9):
        side = rnd.choice([-1, 1])
        t = rnd.uniform(0.1, 0.8)
        x = vx + side * (w * 0.40 * (1 - t))
        y = vy - h * 0.35 * (1 - t)
        bw, bh = int(w * 0.05 * (1 - t) + 6), int(h * 0.14 * (1 - t) + 8)
        col = mix(accent, alt, rnd.random())
        d.rectangle([x, y, x + bw, y + bh], fill=shade(col, 0.3), outline=col, width=2)
    glow = radial_glow(size, (int(vx), int(vy)), int(w * 0.3), accent, 0.5)
    img = blend_lighter(img, glow)
    return vignette(img, 0.6)


def scene_city_boulevard(size, p, rnd):
    """Wide road: converging lane lines, storefronts either side."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.75), mix(panel, accent, 0.12))
    d = ImageDraw.Draw(img)
    horizon = int(h * 0.46)
    d.rectangle([0, horizon, w, h], fill=shade(panel, 0.55))
    for i in range(20):
        t = i / 20
        y = horizon + (h - horizon) * (t ** 1.7)
        half = w * 0.06 + w * 0.7 * (t ** 1.8)
        d.line([w / 2 - half, y, w / 2 + half, y], fill=shade(panel, 0.35), width=2)
    for i in range(-6, 7):
        x0 = w / 2 + i * w * 0.06
        x1 = w / 2 + i * w * 0.55
        d.line([x0, horizon, x1, h], fill=mix(accent, alt, 0.3 if i % 2 else 0.7), width=3)
    for side in (-1, 1):
        for k in range(8):
            t = k / 8
            bw = int(w * 0.07 * (1 - t * 0.6))
            bh = int(h * 0.26 * (1 - t * 0.5))
            x = w / 2 + side * (w * 0.10 + w * 0.42 * t)
            d.rectangle([x - bw / 2, horizon - bh, x + bw / 2, horizon], fill=mix(panel, bg, t))
            for wy in range(int(horizon - bh + 8), horizon - 6, 16):
                if rnd.random() < 0.6:
                    d.rectangle([x - bw / 2 + 6, wy, x + bw / 2 - 6, wy + 6],
                                fill=mix(accent, text, rnd.random() * 0.5))
    glow = radial_glow(size, (int(w / 2), horizon), int(w * 0.45), accent, 0.35)
    img = blend_lighter(img, glow)
    return vignette(img, 0.45)


def scene_city_underground(size, p, rnd):
    """Transit tunnel: ribbed arches and route indicator strips."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(panel, 0.6), shade(bg, 0.7))
    d = ImageDraw.Draw(img)
    for i in range(9):
        t = i / 9
        inset = w * 0.06 + w * 0.42 * t
        top = h * 0.08 + h * 0.30 * t
        d.arc([inset, top, w - inset, h * 1.6 - inset * 0.4], 180, 360,
              fill=mix(panel, accent, 0.15 + 0.1 * t), width=max(2, int(8 * (1 - t))))
    for i in range(6):
        y = int(h * (0.18 + i * 0.11))
        d.line([w * 0.08, y, w * 0.34, y], fill=mix(accent, text, 0.2), width=4)
        for k in range(4):
            d.rectangle([w * 0.09 + k * w * 0.06, y - 12, w * 0.11 + k * w * 0.06, y - 2], fill=accent)
    glow = radial_glow(size, (int(w * 0.5), int(h * 0.55)), int(w * 0.4), accent, 0.3)
    img = blend_lighter(img, glow)
    return vignette(img, 0.55)


def scene_space_starfield(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.45), mix(bg, panel, 0.5))
    d = ImageDraw.Draw(img)
    band = radial_glow(size, (int(w * 0.62), int(h * 0.38)), int(w * 0.55), accent, 0.18)
    img = blend_lighter(img, band)
    d = ImageDraw.Draw(img)
    for i in range(int(2600 * (0.6 + rnd.random() * 0.8))):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        r = rnd.choice([0, 0, 1, 1, 2])
        c = mix(text, accent, rnd.random() * 0.6)
        d.ellipse([x, y, x + r, y + r], fill=c)
    for i in range(7):
        x0, y0 = rnd.randint(0, w), rnd.randint(0, h)
        pts = [(x0, y0)]
        for k in range(rnd.randint(4, 9)):
            x0 += rnd.randint(-int(w * 0.03), int(w * 0.03))
            y0 += rnd.randint(-int(h * 0.03), int(h * 0.03))
            pts.append((x0, y0))
        d.line(pts, fill=shade(alt, 0.5), width=1)
    return vignette(img, 0.45)


def scene_space_orbit(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.5), shade(panel, 0.7))
    cx, cy = int(w * 0.34), int(h * 0.55)
    r = int(min(w, h) * 0.22)
    glow = radial_glow(size, (cx, cy), int(r * 2.4), accent, 0.35)
    img = blend_lighter(img, glow)
    d = ImageDraw.Draw(img)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=mix(panel, bg, 0.35), outline=shade(accent, 0.8), width=3)
    for i in range(14):
        yy = cy - r + i * (2 * r / 14)
        d.arc([cx - r, yy - 10, cx + r, yy + 10], 200, 340, fill=shade(accent, 0.35), width=2)
    for i in range(4):
        rr = r * (1.35 + i * 0.28)
        d.ellipse([cx - rr, cy - rr * 0.42, cx + rr, cy + rr * 0.42],
                  outline=mix(accent, alt, i / 4), width=max(1, 3 - i // 2))
    for i in range(900):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        d.point((x, y), fill=mix(text, accent, rnd.random()))
    return vignette(img, 0.5)


def scene_space_blackhole(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.35), shade(panel, 0.6))
    cx, cy = w // 2, int(h * 0.52)
    for i in range(900):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        d0 = math.hypot(x - cx, y - cy)
        if d0 < min(w, h) * 0.16:
            continue
        ImageDraw.Draw(img).point((x, y), fill=mix(text, accent, rnd.random() * 0.7))
    disk = radial_glow(size, (cx, cy), int(min(w, h) * 0.42), mix(accent, alt, 0.4), 0.55)
    img = blend_lighter(img, disk)
    d = ImageDraw.Draw(img)
    for i in range(46):
        rr = min(w, h) * (0.17 + i * 0.004)
        col = mix(accent, alt, (i % 7) / 7.0)
        d.ellipse([cx - rr * 1.9, cy - rr * 0.5, cx + rr * 1.9, cy + rr * 0.5],
                  outline=shade(col, 0.35 + 0.02 * i), width=2)
    d.ellipse([cx - min(w, h) * 0.115, cy - min(w, h) * 0.115,
               cx + min(w, h) * 0.115, cy + min(w, h) * 0.115], fill=(2, 2, 4))
    ring = radial_glow(size, (cx, cy), int(min(w, h) * 0.17), text, 0.35)
    img = blend_lighter(img, ring)
    return vignette(img, 0.55)


def scene_space_nebula(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.4), shade(panel, 0.55))
    for i in range(9):
        cx = rnd.randint(int(w * 0.1), int(w * 0.9))
        cy = rnd.randint(int(h * 0.1), int(h * 0.9))
        col = mix(accent, alt, rnd.random())
        img = blend_lighter(img, radial_glow(size, (cx, cy), int(min(w, h) * rnd.uniform(0.15, 0.45)),
                                             col, rnd.uniform(0.10, 0.26)))
    img = img.filter(ImageFilter.GaussianBlur(w * 0.004))
    d = ImageDraw.Draw(img)
    for i in range(1400):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        d.point((x, y), fill=mix(text, accent, rnd.random()))
    return vignette(img, 0.5)


def scene_space_tunnel(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.5), shade(panel, 0.8))
    d = ImageDraw.Draw(img)
    cx, cy = w // 2, h // 2
    for i in range(60):
        t = (i / 60) ** 2.2
        rr = min(w, h) * (0.04 + t * 0.9)
        col = mix(accent, alt, (i % 5) / 5.0)
        d.ellipse([cx - rr * 1.5, cy - rr, cx + rr * 1.5, cy + rr],
                  outline=shade(col, 0.25 + 0.5 * (1 - t)), width=max(1, int(6 * (1 - t))))
    glow = radial_glow(size, (cx, cy), int(min(w, h) * 0.35), mix(accent, text, 0.3), 0.5)
    img = blend_lighter(img, glow)
    return vignette(img, 0.6)


def scene_space_eclipse(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.3), shade(panel, 0.7))
    cx, cy, r = w // 2, int(h * 0.45), int(min(w, h) * 0.20)
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(r * 3.2), accent, 0.42))
    d = ImageDraw.Draw(img)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=mix(accent, text, 0.5))
    d.ellipse([cx - r * 1.02, cy - r * 1.02, cx + r * 1.02, cy + r * 1.02], outline=text, width=6)
    skyline = int(h * 0.72)
    x = -20
    while x < w + 20:
        bw = int(w * rnd.uniform(0.03, 0.08))
        bh = int(h * rnd.uniform(0.06, 0.22))
        d.rectangle([x, skyline - bh, x + bw, h], fill=shade(bg, 0.4))
        for wy in range(skyline - bh + 8, h, 14):
            if rnd.random() < 0.5:
                d.point((x + rnd.randint(4, max(5, bw - 4)), wy), fill=shade(alt, 0.8))
        x += bw + rnd.randint(2, 10)
    return vignette(img, 0.5)


def scene_lab_reactor(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), shade(panel, 0.9))
    d = ImageDraw.Draw(img)
    step = int(w / 34)
    for x in range(0, w, step):
        d.line([x, 0, x, h], fill=shade(panel, 1.4), width=1)
    for y in range(0, h, step):
        d.line([0, y, w, y], fill=shade(panel, 1.4), width=1)
    cx, cy = w // 2, h // 2
    for i in range(11):
        rr = min(w, h) * (0.08 + i * 0.028)
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr],
                  outline=mix(accent, alt, i / 11), width=3 if i % 3 == 0 else 1)
    spokes = 24
    for i in range(spokes):
        a = 2 * math.pi * i / spokes
        r0, r1 = min(w, h) * 0.30, min(w, h) * 0.34
        d.line([cx + math.cos(a) * r0, cy + math.sin(a) * r0,
                cx + math.cos(a) * r1, cy + math.sin(a) * r1], fill=accent, width=3)
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(min(w, h) * 0.45), accent, 0.45))
    return vignette(img, 0.55)


def scene_network_nodes(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.75), shade(panel, 0.85))
    d = ImageDraw.Draw(img)
    nodes = [(rnd.randint(int(w * 0.06), int(w * 0.94)), rnd.randint(int(h * 0.08), int(h * 0.92)))
             for _ in range(int(34 * (0.7 + rnd.random())))]
    for i, (x, y) in enumerate(nodes):
        for j in range(i + 1, len(nodes)):
            x2, y2 = nodes[j]
            if math.hypot(x2 - x, y2 - y) < min(w, h) * 0.22:
                d.line([x, y, x2, y2], fill=shade(mix(accent, alt, rnd.random()), 0.45), width=1)
    for x, y in nodes:
        r = rnd.randint(3, 8)
        d.ellipse([x - r, y - r, x + r, y + r], fill=mix(accent, text, rnd.random() * 0.5))
        img = blend_lighter(img, radial_glow(size, (x, y), r * 12, accent, 0.10))
    d = ImageDraw.Draw(img)
    return vignette(img, 0.55)


def scene_geometric_panels(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.85), shade(panel, 0.9))
    for i in range(9):
        layer = Image.new("RGB", size, (0, 0, 0))
        d = ImageDraw.Draw(layer)
        x = rnd.randint(-int(w * 0.1), int(w * 0.8))
        y = rnd.randint(-int(h * 0.1), int(h * 0.8))
        bw = rnd.randint(int(w * 0.15), int(w * 0.5))
        bh = rnd.randint(int(h * 0.10), int(h * 0.4))
        col = mix(accent, alt, rnd.random())
        d.polygon([(x, y), (x + bw, y + int(bh * 0.12)), (x + bw - int(bw * 0.1), y + bh), (x, y + bh)],
                  fill=shade(col, 0.10), outline=shade(col, 0.55))
        img = blend_lighter(img, layer)
    return vignette(img, 0.5)


def scene_geometric_rings(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), shade(panel, 0.9))
    d = ImageDraw.Draw(img)
    for i in range(16):
        cx = rnd.choice([w // 2, int(w * 0.28), int(w * 0.72)])
        cy = rnd.choice([h // 2, int(h * 0.35), int(h * 0.68)])
        rr = min(w, h) * rnd.uniform(0.08, 0.42)
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr],
                  outline=mix(accent, alt, rnd.random()), width=rnd.randint(1, 3))
    img = blend_lighter(img, radial_glow(size, (w // 2, h // 2), int(min(w, h) * 0.5), accent, 0.18))
    return vignette(img, 0.5)


def scene_geometric_lines(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), shade(panel, 0.85))
    d = ImageDraw.Draw(img)
    angle = rnd.uniform(-0.5, 0.5)
    for i in range(int(90)):
        x = rnd.randint(-int(w * 0.2), int(w * 1.1))
        y = rnd.randint(-int(h * 0.2), int(h * 1.1))
        ln = rnd.randint(int(w * 0.08), int(w * 0.6))
        d.line([x, y, x + ln * math.cos(angle), y + ln * math.sin(angle)],
               fill=shade(mix(accent, alt, rnd.random()), rnd.uniform(0.2, 0.7)), width=rnd.choice([1, 1, 2]))
    return vignette(img, 0.5)


def scene_geometric_soft(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.9), shade(panel, 0.95))
    for i in range(6):
        cx = rnd.randint(int(w * 0.1), int(w * 0.9))
        cy = rnd.randint(int(h * 0.1), int(h * 0.9))
        img = blend_lighter(img, radial_glow(size, (cx, cy), int(min(w, h) * rnd.uniform(0.2, 0.5)),
                                             mix(accent, alt, rnd.random()), rnd.uniform(0.05, 0.14)))
    return vignette(img, 0.35)


def scene_architecture_concrete(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(panel, 0.75), shade(bg, 0.8))
    d = ImageDraw.Draw(img)
    for i in range(7):
        x0 = int(w * (i / 7.0))
        x1 = int(w * ((i + 1) / 7.0)) + 20
        top = int(h * rnd.uniform(0.05, 0.35))
        col = shade(panel, rnd.uniform(0.7, 1.25))
        d.polygon([(x0, h), (x0 + 40, top), (x1, top - 30), (x1 - 20, h)], fill=col)
        d.line([(x0 + 40, top), (x0, h)], fill=shade(accent, 0.5), width=3)
    for i in range(5):
        y = int(h * rnd.uniform(0.2, 0.9))
        d.line([0, y, w, y], fill=shade(accent, 0.25), width=2)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.75), int(h * 0.2)), int(w * 0.4), accent, 0.14))
    return vignette(img, 0.6)


def scene_architecture_glass(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(panel, 0.8), shade(bg, 0.85))
    d = ImageDraw.Draw(img)
    for i in range(6):
        x = int(w * rnd.uniform(0.05, 0.8))
        bw = int(w * rnd.uniform(0.08, 0.22))
        top = int(h * rnd.uniform(0.02, 0.3))
        d.polygon([(x, h), (x + bw * 0.15, top), (x + bw, top + 30), (x + bw * 0.9, h)],
                  fill=shade(panel, 1.1), outline=shade(accent, 0.6))
        for k in range(12):
            yy = top + 40 + k * int(h * 0.06)
            d.line([x + bw * 0.15, yy, x + bw * 0.9, yy + 6], fill=shade(accent, 0.3), width=1)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.3), int(h * 0.25)), int(w * 0.5), accent, 0.18))
    return vignette(img, 0.5)


def scene_metal_brushed(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(panel, 0.9), shade(bg, 0.9))
    d = ImageDraw.Draw(img)
    for i in range(int(h * 0.7)):
        y = rnd.randint(0, h)
        x0 = rnd.randint(-100, w)
        ln = rnd.randint(int(w * 0.1), int(w * 0.8))
        d.line([x0, y, x0 + ln, y], fill=shade(mix(panel, text, rnd.random() * 0.4), rnd.uniform(0.4, 1.0)), width=1)
    for i in range(4):
        y = int(h * (0.2 + i * 0.2))
        d.line([0, y, w, y], fill=shade(accent, 0.5), width=2)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.7), int(h * 0.3)), int(w * 0.45), accent, 0.12))
    return vignette(img, 0.5)


def scene_speed_lines(size, p, rnd):
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.6), shade(panel, 0.85))
    d = ImageDraw.Draw(img)
    cx, cy = w // 2, h // 2
    for i in range(180):
        a = rnd.uniform(0, 2 * math.pi)
        r0 = min(w, h) * rnd.uniform(0.05, 0.2)
        r1 = min(w, h) * rnd.uniform(0.35, 0.95)
        col = mix(accent, alt, rnd.random())
        d.line([cx + math.cos(a) * r0, cy + math.sin(a) * r0,
                cx + math.cos(a) * r1, cy + math.sin(a) * r1],
               fill=shade(col, rnd.uniform(0.15, 0.75)), width=rnd.choice([1, 1, 2, 3]))
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(min(w, h) * 0.5), accent, 0.4))
    return vignette(img, 0.55)


def scene_circuit_traces(size, p, rnd):
    """Traces that run like a board: right-angled paths with vias, fading into the dark."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.75), mix(bg, panel, 0.85))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.30), int(h * 0.35)), int(w * 0.45), accent, 0.14))
    g = ImageDraw.Draw(img)
    for i in range(110):
        x = rnd.randint(-80, w)
        y = rnd.randint(-80, h)
        pts = [(x, y)]
        for _ in range(rnd.randint(4, 9)):
            if rnd.random() < 0.5:
                x += rnd.choice([-1, 1]) * rnd.randint(40, 230)
            else:
                y += rnd.choice([-1, 1]) * rnd.randint(30, 170)
            pts.append((x, y))
        col = accent if rnd.random() < 0.62 else alt
        col = mix(col, bg, rnd.random() * 0.45)
        width = rnd.choice([1, 1, 2])
        g.line(pts, fill=col, width=width, joint="curve")
        for (vx, vy) in pts[1::3]:
            r = rnd.choice([3, 4, 5])
            g.ellipse([vx - r, vy - r, vx + r, vy + r], outline=mix(col, text, 0.35), width=1)
    img = Image.blend(img, img.filter(ImageFilter.GaussianBlur(6)), 0.26)
    return img


def scene_glitch_bands(size, p, rnd):
    """Controlled signal corruption: offset slices of a quiet grid, kept away from the centre."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.25))
    g = ImageDraw.Draw(img)
    step = max(28, w // 46)
    grid = mix(bg, panel, 0.75)
    for x in range(0, w, step):
        g.line([(x, 0), (x, h)], fill=grid, width=1)
    for y in range(0, h, step):
        g.line([(0, y), (w, y)], fill=grid, width=1)
    for _ in range(46):
        y = rnd.randint(0, h)
        bh = rnd.randint(3, 26)
        x0 = rnd.randint(0, w // 2)
        x1 = x0 + rnd.randint(w // 8, w)
        col = accent if rnd.random() < 0.55 else alt
        g.rectangle([x0, y, x1, y + bh], fill=mix(bg, col, rnd.randint(12, 45) / 100.0))
        if rnd.random() < 0.5:
            g.rectangle([x0 + rnd.randint(0, 40), y, x0 + rnd.randint(60, 200), y + 2], fill=mix(bg, col, 0.85))
    for _ in range(14):
        y = rnd.randint(0, h)
        for k in range(rnd.randint(2, 5)):
            col = accent if k % 2 else alt
            g.rectangle([rnd.randint(0, w // 3), y + k * 3, rnd.randint(w // 2, w), y + k * 3 + 1],
                        fill=mix(bg, col, 0.6))
    band = img.crop((0, h // 2, w, h // 2 + 40))
    img.paste(band, (rnd.randint(-40, 40), h // 2))
    return img

def scene_grid_floor(size, p, rnd):
    """A tactical floor in perspective: a horizon line, receding grid, and a lit strip along it."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.55), mix(bg, panel, 0.9))
    horizon = int(h * 0.42)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), horizon), int(w * 0.6), accent, 0.18))
    g = ImageDraw.Draw(img)
    g.line([(0, horizon), (w, horizon)], fill=mix(bg, accent, 0.55), width=2)
    for i in range(-14, 15):
        x_far = int(w / 2 + i * (w / 30))
        x_near = int(w / 2 + i * (w / 6))
        g.line([(x_far, horizon), (x_near, h)], fill=mix(bg, accent, 0.22), width=1)
    y = horizon
    step = 6
    while y < h:
        g.line([(0, y), (w, y)], fill=mix(bg, accent, 0.18), width=1)
        step = int(step * 1.35)
        y += step
    for i in range(60):
        x = rnd.randint(0, w)
        y = rnd.randint(horizon, h)
        r = rnd.choice([1, 2])
        g.ellipse([x, y, x + r, y + r], fill=mix(bg, text, rnd.random() * 0.5))
    return img


def scene_arena_stage(size, p, rnd):
    """A dark arena: banked stands, a lit ring of light in the middle, haze above it."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.5), mix(bg, panel, 0.95))
    g = ImageDraw.Draw(img)
    cx, cy = int(w * 0.5), int(h * 0.62)
    for i in range(9):
        rx = int(w * (0.16 + i * 0.055))
        ry = int(rx * 0.42)
        col = mix(bg, panel, 0.35 + i * 0.06)
        g.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=col)
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(w * 0.30), accent, 0.42))
    g = ImageDraw.Draw(img)
    g.ellipse([cx - int(w * 0.13), cy - int(w * 0.055), cx + int(w * 0.13), cy + int(w * 0.055)],
              outline=mix(accent, text, 0.3), width=3)
    for i in range(140):
        x = rnd.randint(0, w)
        y = rnd.randint(0, int(h * 0.72))
        r = rnd.choice([1, 1, 2])
        g.ellipse([x, y, x + r, y + r], fill=mix(bg, alt, rnd.random() * 0.6))
    return img


def scene_pixel_art(size, p, rnd):
    """A pixel-art night scene: banded sky, a moon, blocky towers with lit windows, tiled street."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, bg)
    g = ImageDraw.Draw(img)
    cell = max(6, w // 240)
    horizon = int(h * 0.70)
    bands = 14
    for i in range(bands):
        y0 = int(horizon * i / bands)
        y1 = int(horizon * (i + 1) / bands) + 1
        g.rectangle([0, y0, w, y1], fill=mix(shade(bg, 1.6), panel, i / bands * 0.85))
    mx, my = int(w * 0.78), int(h * 0.18)
    mr = int(w * 0.055)
    g.ellipse([mx - mr, my - mr, mx + mr, my + mr], fill=mix(panel, text, 0.55))
    g.ellipse([mx - mr + cell * 3, my - mr + cell, mx + mr + cell * 3, my + mr + cell], fill=mix(shade(bg, 1.6), panel, 0.75))
    for i in range(26):
        x = rnd.randint(0, w) // cell * cell
        y = rnd.randint(0, horizon - cell * 6) // cell * cell
        sz = cell * rnd.choice([1, 1, 2])
        g.rectangle([x, y, x + sz, y + sz], fill=mix(panel, text, 0.35 + rnd.random() * 0.5))
    x = 0
    while x < w:
        bw = rnd.randint(8, 22) * cell
        bh = rnd.randint(10, 34) * cell
        top = horizon - bh
        body = mix(shade(bg, 3.2), panel, 0.30 + rnd.random() * 0.45)
        g.rectangle([x, top, x + bw, horizon], fill=body)
        g.rectangle([x, top, x + bw, top + cell * 2], fill=mix(body, accent, 0.25))
        for wy in range(top + cell * 3, horizon - cell * 2, cell * 3):
            for wx in range(x + cell * 2, x + bw - cell * 2, cell * 3):
                if rnd.random() < 0.42:
                    g.rectangle([wx, wy, wx + cell * 2, wy + cell * 2],
                                fill=mix(body, accent if rnd.random() < 0.6 else alt, 0.85))
        x += bw + rnd.randint(0, 3) * cell
    for row in range(4):
        y = horizon + row * cell * 3
        g.rectangle([0, y, w, h], fill=mix(shade(bg, 1.4), panel, 0.45 + row * 0.08))
    for i in range(0, w, cell * 6):
        g.rectangle([i, horizon, i + cell * 3, horizon + cell * 2], fill=mix(panel, accent, 0.45))
    road = mix(shade(bg, 1.9), panel, 0.55)
    g.rectangle([0, horizon + cell * 8, w, horizon + cell * 12], fill=road)
    for i in range(0, w, cell * 14):
        g.rectangle([i, horizon + cell * 10, i + cell * 7, horizon + cell * 11], fill=mix(road, text, 0.45))
    g.rectangle([0, horizon - cell, w, horizon], fill=mix(panel, accent, 0.30))
    return img


def scene_crystal(size, p, rnd):
    """Ice: clusters of long prisms, each lit from above with a bright edge and a cold glow behind."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.45), shade(bg, 0.55))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.55), int(h * 0.28)), int(w * 0.55), accent, 0.22))
    shards = Image.new("RGB", size, (0, 0, 0))
    sg = ImageDraw.Draw(shards)
    for i in range(20):
        cx = int(w * rnd.uniform(0.05, 0.95))
        cy = int(h * rnd.uniform(0.0, 0.9))
        wdt = rnd.randint(int(w * 0.03), int(w * 0.10))
        hgt = rnd.randint(int(h * 0.25), int(h * 0.85))
        lean = rnd.randint(-int(w * 0.05), int(w * 0.05))
        top = [(cx - wdt // 2, cy), (cx + wdt // 2, cy)]
        bottom = [(cx + wdt // 2 + lean, cy + hgt), (cx - wdt // 2 + lean, cy + hgt)]
        body = mix(mix(bg, panel, 0.45), accent if rnd.random() < 0.65 else alt, rnd.uniform(0.15, 0.45))
        sg.polygon([top[0], top[1], bottom[0], bottom[1]], fill=body)
        # the lower half sits in shadow, the upper edge catches the light
        sg.polygon([(cx - wdt // 4, cy + hgt // 2), (cx + wdt // 4, cy + hgt // 2),
                    bottom[0], bottom[1]], fill=mix(body, bg, 0.55))
        sg.line([top[0], bottom[1]], fill=mix(body, text, 0.75), width=2)
        sg.line([top[1], bottom[0]], fill=mix(body, text, 0.35), width=1)
        sg.line([top[0], top[1]], fill=mix(body, text, 0.85), width=2)
    soft = shards.filter(ImageFilter.GaussianBlur(int(w * 0.01)))
    img = blend_lighter(img, soft)
    img = blend_lighter(img, shards)
    g = ImageDraw.Draw(img)
    for i in range(120):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        r = rnd.choice([1, 1, 2])
        g.ellipse([x, y, x + r, y + r], fill=mix(bg, text, rnd.random() * 0.7))
    return img


def scene_minimal_horizon(size, p, rnd):
    """Almost nothing: one soft horizon, one line, a faint wash. For the quietest themes."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.55))
    horizon = int(h * (0.52 + rnd.random() * 0.10))
    g = ImageDraw.Draw(img)
    g.rectangle([0, horizon, w, h], fill=mix(bg, panel, 0.75))
    g.line([(0, horizon), (w, horizon)], fill=mix(bg, accent, 0.35), width=1)
    img = blend_lighter(img, radial_glow(size, (int(w * (0.3 + rnd.random() * 0.4)), horizon),
                                        int(w * 0.45), accent, 0.12))
    return img


def scene_minimal_plain(size, p, rnd):
    """A flat wash with one soft light source and a vignette. Nothing else."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, text, 0.06), mix(bg, panel, 0.35))
    img = blend_lighter(img, radial_glow(size, (int(w * rnd.uniform(0.25, 0.75)), int(h * 0.35)),
                                        int(w * 0.7), accent, 0.08))
    vig = Image.new("L", size, 0)
    vg = ImageDraw.Draw(vig)
    vg.ellipse([-int(w * 0.25), -int(h * 0.35), int(w * 1.25), int(h * 1.35)], fill=255)
    vig = vig.filter(ImageFilter.GaussianBlur(int(w * 0.06)))
    dark = Image.new("RGB", size, shade(bg, 0.88))
    img = Image.composite(img, dark, vig)
    return img


def scene_wood_interior(size, p, rnd):
    """Light wood planks under daylight: vertical boards, grain, a bright band from a window."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.5))
    g = ImageDraw.Draw(img)
    plank = max(90, w // 12)
    x = 0
    while x < w:
        tone = mix(mix(bg, panel, 0.35), mix(panel, text, 0.25), rnd.random() * 0.55)
        g.rectangle([x, 0, x + plank, h], fill=tone)
        g.line([(x, 0), (x, h)], fill=shade(tone, 0.80), width=2)
        for i in range(9):
            gx = x + rnd.randint(4, plank - 6)
            g.line([(gx, 0), (gx + rnd.randint(-8, 8), h)], fill=shade(tone, 0.90), width=1)
        for i in range(2):
            gy = rnd.randint(0, h)
            kx = x + rnd.randint(6, max(7, plank - 40))
            kw = rnd.randint(10, 26)
            kh = rnd.randint(8, 22)
            g.ellipse([kx, gy, kx + kw, gy + kh], outline=shade(tone, 0.82), width=1)
        x += plank
    img = blend_lighter(img, radial_glow(size, (int(w * 0.15), int(h * 0.25)), int(w * 0.75), text, 0.20))
    return img


def scene_cloud_sky(size, p, rnd):
    """Soft daylight clouds: stacked blurred lobes over a pale gradient."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, accent, 0.30), mix(bg, text, 0.55))
    for i in range(26):
        cx = rnd.randint(-int(w * 0.1), int(w * 1.1))
        cy = rnd.randint(0, int(h * 0.85))
        cw = rnd.randint(int(w * 0.12), int(w * 0.42))
        ch = int(cw * rnd.uniform(0.18, 0.34))
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        for k in range(rnd.randint(3, 6)):
            ox = cx + rnd.randint(-cw // 2, cw // 2)
            oy = cy + rnd.randint(-ch // 3, ch // 3)
            rw = rnd.randint(cw // 3, cw)
            rh = rnd.randint(max(8, ch // 2), ch)
            lg.ellipse([ox - rw // 2, oy - rh // 2, ox + rw // 2, oy + rh // 2],
                       fill=mix(panel, text, rnd.uniform(0.25, 0.75)))
        layer = layer.filter(ImageFilter.GaussianBlur(int(w * 0.012)))
        img = blend_lighter(img, layer)
    return img


def scene_soft_shapes(size, p, rnd):
    """A few large rounded forms, low contrast, for the softer minimal themes."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.25))
    layer = Image.new("RGB", size, (0, 0, 0))
    lg = ImageDraw.Draw(layer)
    for i in range(6):
        cw = rnd.randint(int(w * 0.18), int(w * 0.5))
        ch = rnd.randint(int(h * 0.18), int(h * 0.55))
        x = rnd.randint(-cw // 3, w - cw // 2)
        y = rnd.randint(-ch // 3, h - ch // 2)
        col = mix(mix(bg, panel, 0.55), accent if rnd.random() < 0.5 else alt, rnd.uniform(0.10, 0.30))
        lg.rounded_rectangle([x, y, x + cw, y + ch], radius=min(cw, ch) // 3, fill=col)
    layer = layer.filter(ImageFilter.GaussianBlur(int(w * 0.01)))
    img = blend_lighter(img, layer)
    return img


def scene_glass_layers(size, p, rnd):
    """Stacked panes of glass: soft slabs at different depths, each with a bright edge."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.7))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.35), int(h * 0.25)), int(w * 0.6), accent, 0.16))
    for i in range(9):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        cw = rnd.randint(int(w * 0.25), int(w * 0.7))
        ch = rnd.randint(int(h * 0.18), int(h * 0.55))
        x = rnd.randint(-int(w * 0.1), w - int(cw * 0.6))
        y = rnd.randint(-int(h * 0.1), h - int(ch * 0.6))
        col = mix(mix(bg, panel, 0.6), accent if rnd.random() < 0.5 else alt, rnd.uniform(0.05, 0.18))
        lg.rounded_rectangle([x, y, x + cw, y + ch], radius=rnd.randint(18, 60), fill=col)
        lg.rounded_rectangle([x, y, x + cw, y + ch], radius=rnd.randint(18, 60),
                             outline=mix(col, text, 0.35), width=2)
        layer = layer.filter(ImageFilter.GaussianBlur(1.2))
        img = blend_lighter(img, layer)
    return img


def scene_glass_prism(size, p, rnd):
    """Refracted light: angled bands of spectrum across a dark field."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, shade(bg, 0.7))
    bands = [(accent, 0.9), (alt, 0.75), (mix(accent, alt, 0.5), 0.6), (mix(accent, text, 0.5), 0.5)]
    for i in range(14):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        col, strength = bands[i % len(bands)]
        x0 = rnd.randint(-int(w * 0.3), w)
        wd = rnd.randint(int(w * 0.04), int(w * 0.16))
        skew = rnd.randint(-int(w * 0.35), int(w * 0.35))
        lg.polygon([(x0, 0), (x0 + wd, 0), (x0 + wd + skew, h), (x0 + skew, h)],
                   fill=mix(bg, col, strength * rnd.uniform(0.25, 0.6)))
        layer = layer.filter(ImageFilter.GaussianBlur(int(w * 0.008)))
        img = blend_lighter(img, layer)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.7), int(h * 0.3)), int(w * 0.5), accent, 0.12))
    return img


def scene_glass_aurora(size, p, rnd):
    """A slow aurora: wide soft ribbons of light over a deep field."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.75), mix(bg, panel, 0.8))
    for i in range(7):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        col = accent if i % 2 == 0 else alt
        base = rnd.randint(int(h * 0.1), int(h * 0.7))
        amp = rnd.randint(int(h * 0.04), int(h * 0.14))
        thick = rnd.randint(int(h * 0.04), int(h * 0.12))
        pts_top, pts_bottom = [], []
        for x in range(0, w + 1, max(4, w // 90)):
            y = base + int(amp * math.sin(x / w * math.pi * rnd.uniform(1.4, 2.8) + rnd.random()))
            pts_top.append((x, y))
            pts_bottom.append((x, y + thick))
        lg.polygon(pts_top + pts_bottom[::-1], fill=mix(bg, col, rnd.uniform(0.18, 0.42)))
        layer = layer.filter(ImageFilter.GaussianBlur(int(w * 0.02)))
        img = blend_lighter(img, layer)
    return img


def scene_paper_desk(size, p, rnd):
    """Warm paper under a lamp: a faint rule grid, soft edge shadow, one bright pool."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.45))
    g = ImageDraw.Draw(img)
    rule = mix(bg, panel, 0.85)
    step = max(40, h // 26)
    for y in range(step, h, step):
        g.line([(0, y), (w, y)], fill=rule, width=1)
    g.line([(int(w * 0.12), 0), (int(w * 0.12), h)], fill=mix(rule, accent, 0.25), width=2)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.72), int(h * 0.22)), int(w * 0.6), text, 0.16))
    edge = Image.new("RGB", size, shade(bg, 0.82))
    mask = Image.new("L", size, 0)
    md = ImageDraw.Draw(mask)
    md.rectangle([int(w * 0.02), int(h * 0.02), int(w * 0.98), int(h * 0.98)], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(int(w * 0.02)))
    img = Image.composite(img, edge, mask)
    return img


def scene_studio_dark(size, p, rnd):
    """A dark studio wall: soft pools of light, one diagonal band, quiet texture."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.85))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.25), int(h * 0.30)), int(w * 0.45), accent, 0.20))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.80), int(h * 0.70)), int(w * 0.40), alt, 0.16))
    g = ImageDraw.Draw(img)
    for i in range(3):
        x0 = rnd.randint(-int(w * 0.2), w)
        wd = rnd.randint(int(w * 0.05), int(w * 0.12))
        g.polygon([(x0, 0), (x0 + wd, 0), (x0 + wd - int(w * 0.18), h), (x0 - int(w * 0.18), h)],
                  fill=mix(bg, panel, 0.55))
    for i in range(1400):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        g.point((x, y), fill=mix(bg, text, rnd.random() * 0.12))
    return img


def scene_schematic(size, p, rnd):
    """A technical schematic: ruled frame, buses, component blocks and pin ticks."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.30))
    g = ImageDraw.Draw(img)
    ink = mix(bg, accent, 0.45)
    faint = mix(bg, panel, 0.75)
    for x in range(0, w, max(20, w // 64)):
        g.line([(x, 0), (x, h)], fill=faint, width=1)
    for y in range(0, h, max(20, h // 36)):
        g.line([(0, y), (w, y)], fill=faint, width=1)
    for i in range(9):
        bw = rnd.randint(int(w * 0.08), int(w * 0.22))
        bh = rnd.randint(int(h * 0.08), int(h * 0.20))
        x = rnd.randint(int(w * 0.05), w - bw - int(w * 0.05))
        y = rnd.randint(int(h * 0.06), h - bh - int(h * 0.06))
        g.rectangle([x, y, x + bw, y + bh], outline=ink, width=2)
        for k in range(0, bw, 14):
            g.line([(x + k, y), (x + k, y - 6)], fill=ink, width=1)
            g.line([(x + k, y + bh), (x + k, y + bh + 6)], fill=ink, width=1)
        g.line([(x + bw // 3, y + bh // 2), (x + bw, y + bh // 2)], fill=ink, width=2)
    for i in range(24):
        x = rnd.randint(0, w)
        y = rnd.randint(0, h)
        g.line([(x, y), (x + rnd.randint(30, 160), y)], fill=mix(bg, alt, 0.5), width=1)
    return img


def scene_telemetry_wall(size, p, rnd):
    """A wall of instrument rows: stacked bands with tick marks and small gauges."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.85), mix(bg, panel, 0.9))
    g = ImageDraw.Draw(img)
    rows = 9
    for r in range(rows):
        y0 = int(h * r / rows) + 8
        y1 = int(h * (r + 1) / rows) - 8
        g.rectangle([int(w * 0.04), y0, int(w * 0.96), y1], outline=mix(bg, panel, 0.9), width=1)
        col = accent if r % 2 == 0 else alt
        x = int(w * 0.05)
        while x < int(w * 0.94):
            bh = rnd.randint(4, max(5, (y1 - y0) - 10))
            g.rectangle([x, y1 - bh, x + rnd.randint(4, 12), y1], fill=mix(bg, col, rnd.uniform(0.25, 0.8)))
            x += rnd.randint(12, 26)
        g.line([(int(w * 0.04), (y0 + y1) // 2), (int(w * 0.96), (y0 + y1) // 2)],
               fill=mix(bg, col, 0.18), width=1)
    return img



def _ridge(w, h, base_y, amp, rnd):
    """A closed polygon of rolling ground: flat baseline with rounded peaks, filled to the bottom edge."""
    pts = [(0, base_y)]
    x = 0
    while x < w:
        step = rnd.randint(int(w * 0.09), int(w * 0.20))
        pts.append((x + step // 2, base_y - rnd.randint(0, amp)))
        pts.append((x + step, base_y))
        x += step
    pts += [(w, h), (0, h)]
    return pts


def scene_sakura_dusk(size, p, rnd):
    """Cherry blossom evening: a warm horizon under a violet sky, layered hills, one branch of blossom, drifting petals."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.30), mix(alt, accent, 0.40))
    horizon = int(h * 0.64)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.55), horizon), int(w * 0.60), alt, 0.40))
    sun = Image.new("RGB", size, (0, 0, 0))
    sg = ImageDraw.Draw(sun)
    r = int(w * 0.048)
    cx, cy = int(w * 0.60), int(h * 0.60)
    sg.ellipse([cx - r, cy - r, cx + r, cy + r], fill=mix(alt, text, 0.60))
    img = blend_lighter(img, sun.filter(ImageFilter.GaussianBlur(int(w * 0.005))))
    for i, frac in enumerate((0.66, 0.75, 0.85)):
        layer = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(layer).polygon(_ridge(w, h, int(h * frac), int(h * 0.045), rnd),
                                      fill=shade(mix(bg, panel, 0.28 + i * 0.14), 0.88))
        img = Image.composite(layer, img, layer.convert("L").point(lambda v: 255 if v > 0 else 0))
    branch = Image.new("RGB", size, (0, 0, 0))
    bgd = ImageDraw.Draw(branch)
    ax, ay = int(w * 1.02), int(h * 0.02)
    bx, by = int(w * 0.62), int(h * 0.16)
    bgd.line([(ax, ay), (int(w * 0.86), int(h * 0.07)), (bx, by)], fill=shade(bg, 0.50),
             width=max(3, w // 420))
    bgd.line([(int(w * 0.86), int(h * 0.07)), (int(w * 0.90), int(h * 0.19))], fill=shade(bg, 0.50),
             width=max(2, w // 620))
    for i in range(9):
        t = i / 8.0
        px = int(ax + (bx - ax) * t) + rnd.randint(-int(w * 0.02), int(w * 0.02))
        py = int(ay + (by - ay) * t) + rnd.randint(-int(h * 0.02), int(h * 0.02))
        for k in range(rnd.randint(5, 9)):
            ox = px + rnd.randint(-int(w * 0.018), int(w * 0.018))
            oy = py + rnd.randint(-int(h * 0.022), int(h * 0.022))
            pr = rnd.randint(int(w * 0.004), int(w * 0.010))
            bgd.ellipse([ox - pr, oy - pr, ox + pr, oy + pr],
                        fill=mix(accent, text, rnd.uniform(0.15, 0.75)))
    img = blend_lighter(img, branch.filter(ImageFilter.GaussianBlur(1)))
    petals = Image.new("RGB", size, (0, 0, 0))
    pg = ImageDraw.Draw(petals)
    for i in range(44):
        px = rnd.randint(0, w)
        py = rnd.randint(int(h * 0.08), int(h * 0.98))
        pw = rnd.randint(max(3, int(w * 0.002)), max(4, int(w * 0.005)))
        ph = max(2, pw // 2)
        tone = mix(mix(accent, text, 0.55), shade(bg, 0.95), rnd.uniform(0.15, 0.55))
        pg.ellipse([px, py, px + pw, py + ph], fill=tone)
    img = blend_lighter(img, petals.filter(ImageFilter.GaussianBlur(2)))
    return vignette(img, 0.30)


def scene_moonlit_land(size, p, rnd):
    """Moonlit landscape: a full moon and its halo over ridges, with a still lake carrying the reflection."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.70), mix(bg, panel, 0.60))
    stars = Image.new("RGB", size, (0, 0, 0))
    sg = ImageDraw.Draw(stars)
    for i in range(360):
        x = rnd.randint(0, w)
        y = rnd.randint(0, int(h * 0.60))
        r = 1 if rnd.random() < 0.82 else 2
        sg.ellipse([x, y, x + r, y + r], fill=mix(text, accent, rnd.uniform(0.15, 0.85)))
    img = blend_lighter(img, stars)
    mx, my = int(w * 0.72), int(h * 0.22)
    mr = int(w * 0.050)
    img = blend_lighter(img, radial_glow(size, (mx, my), int(w * 0.26), mix(text, accent, 0.35), 0.34))
    moon = Image.new("RGB", size, (0, 0, 0))
    mg = ImageDraw.Draw(moon)
    mg.ellipse([mx - mr, my - mr, mx + mr, my + mr], fill=mix(text, accent, 0.12))
    for i in range(7):
        ox = mx + rnd.randint(-int(mr * 0.6), int(mr * 0.6))
        oy = my + rnd.randint(-int(mr * 0.6), int(mr * 0.6))
        rr = rnd.randint(max(3, mr // 8), max(4, mr // 3))
        mg.ellipse([ox - rr, oy - rr, ox + rr, oy + rr], fill=mix(text, accent, 0.30))
    img = blend_lighter(img, moon.filter(ImageFilter.GaussianBlur(1)))
    water = int(h * 0.82)
    lake = img.copy()
    lg = ImageDraw.Draw(lake)
    lg.rectangle([0, water, w, h], fill=mix(bg, panel, 0.55))
    for i in range(70):
        y = rnd.randint(water, h)
        x = rnd.randint(0, w)
        ln = rnd.randint(int(w * 0.01), int(w * 0.05))
        lg.line([(x, y), (x + ln, y)], fill=mix(mix(bg, panel, 0.6), accent, rnd.uniform(0.05, 0.25)), width=1)
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rectangle([0, water, w, h], fill=255)
    img = Image.composite(lake, img, mask)
    for i, frac in enumerate((0.62, 0.74, 0.82)):
        layer = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(layer).polygon(_ridge(w, h, int(h * frac), int(h * 0.07), rnd),
                                      fill=shade(mix(bg, panel, 0.25 + i * 0.10), 0.80))
        img = Image.composite(layer, img, layer.convert("L").point(lambda v: 255 if v > 0 else 0))
    refl = Image.new("RGB", size, (0, 0, 0))
    rg = ImageDraw.Draw(refl)
    for i in range(46):
        y = rnd.randint(water, h)
        ln = int(w * rnd.uniform(0.02, 0.07) * (1.0 - (y - water) / max(1, h - water) * 0.5))
        x = mx - ln // 2 + rnd.randint(-int(w * 0.02), int(w * 0.02))
        rg.line([(x, y), (x + ln, y)], fill=mix(text, accent, rnd.uniform(0.10, 0.40)), width=1)
    img = blend_lighter(img, refl)
    return vignette(img, 0.34)


def scene_anime_castle(size, p, rnd):
    """Fantasy castle: a walled keep with towers and lit windows on a ridge, layered mountains, mist and lights."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.30), mix(bg, accent, 0.22))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.30), int(h * 0.34)), int(w * 0.44), accent, 0.24))
    stars = Image.new("RGB", size, (0, 0, 0))
    sg = ImageDraw.Draw(stars)
    for i in range(180):
        x = rnd.randint(0, w)
        y = rnd.randint(0, int(h * 0.45))
        sg.ellipse([x, y, x + 1, y + 1], fill=mix(text, accent, rnd.uniform(0.1, 0.6)))
    img = blend_lighter(img, stars)
    for i, frac in enumerate((0.60, 0.70)):
        layer = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(layer).polygon(_ridge(w, h, int(h * frac), int(h * 0.11), rnd),
                                      fill=shade(mix(bg, panel, 0.45 + i * 0.10), 0.85))
        img = Image.composite(layer, img, layer.convert("L").point(lambda v: 255 if v > 0 else 0))
    mist = Image.new("RGB", size, (0, 0, 0))
    mg = ImageDraw.Draw(mist)
    for i in range(12):
        y = rnd.randint(int(h * 0.50), int(h * 0.86))
        hh = rnd.randint(int(h * 0.01), int(h * 0.035))
        mg.ellipse([-int(w * 0.1), y, int(w * 1.1), y + hh], fill=mix(panel, accent, rnd.uniform(0.06, 0.16)))
    img = blend_lighter(img, mist.filter(ImageFilter.GaussianBlur(int(w * 0.018))))
    castle = Image.new("RGB", size, (0, 0, 0))
    cg = ImageDraw.Draw(castle)
    stone = shade(bg, 0.42)
    rim = mix(stone, alt, 0.35)
    base = int(h * 0.88)
    cx = int(w * 0.32)
    keep_w = int(w * 0.095)
    keep_top = int(h * 0.46)
    cg.rectangle([cx - keep_w // 2, keep_top, cx + keep_w // 2, base], fill=stone)
    tooth = max(7, keep_w // 9)
    x = cx - keep_w // 2
    while x < cx + keep_w // 2 - tooth * 0.6:
        cg.rectangle([x, keep_top - tooth, x + tooth * 0.62, keep_top], fill=stone)
        x += tooth * 1.7
    for dx, tw, ttop_f, roof_f in ((-0.118, 0.050, 0.60, 2.5), (0.118, 0.048, 0.62, 2.4)):
        tx = cx + int(w * dx)
        twid = int(w * tw)
        ttop = int(h * ttop_f)
        cg.rectangle([tx - twid // 2, ttop, tx + twid // 2, base], fill=stone)
        cg.polygon([(tx - twid * 0.62, ttop), (tx + twid * 0.62, ttop),
                    (tx, ttop - int(twid * roof_f))], fill=shade(bg, 0.32))
        cg.line([(tx - twid // 2, ttop), (tx - twid // 2, base)], fill=rim, width=max(1, w // 1100))
        for k in range(3):
            wy = ttop + int((base - ttop) * (0.25 + k * 0.22))
            ww = max(2, int(w * 0.004))
            wh = max(3, int(h * 0.007))
            cg.rectangle([tx - ww // 2, wy, tx + ww // 2, wy + wh],
                         fill=mix(alt, text, rnd.uniform(0.35, 0.8)))
    spire_w = int(w * 0.022)
    spire_top = int(h * 0.36)
    cg.rectangle([cx - spire_w // 2, spire_top, cx + spire_w // 2, keep_top - tooth], fill=shade(stone, 0.92))
    cg.polygon([(cx - spire_w * 0.95, spire_top), (cx + spire_w * 0.95, spire_top),
                (cx, spire_top - int(w * 0.030))], fill=shade(bg, 0.30))
    wall_h = int(h * 0.070)
    wall_x0, wall_x1 = cx - int(w * 0.185), cx + int(w * 0.185)
    cg.rectangle([wall_x0, base - wall_h, wall_x1, base], fill=shade(bg, 0.38))
    x = wall_x0
    while x < wall_x1 - tooth * 0.6:
        cg.rectangle([x, base - wall_h - tooth * 0.8, x + tooth * 0.62, base - wall_h], fill=shade(bg, 0.38))
        x += tooth * 1.7
    gate_w = int(w * 0.030)
    gate_h = int(h * 0.045)
    cg.rectangle([cx - gate_w // 2, base - gate_h, cx + gate_w // 2, base], fill=shade(bg, 0.25))
    cg.pieslice([cx - gate_w // 2, base - gate_h - gate_w // 2, cx + gate_w // 2, base - gate_h + gate_w // 2],
                180, 360, fill=shade(bg, 0.25))
    cg.line([(cx - keep_w // 2, keep_top), (cx - keep_w // 2, base)], fill=rim, width=max(1, w // 1100))
    for row in range(4):
        for col in range(3):
            ww = max(2, int(w * 0.005))
            wh = max(4, int(h * 0.009))
            wx = cx - int(keep_w * 0.28) + col * int(keep_w * 0.28) - ww // 2
            wy = keep_top + int(h * 0.03) + row * int(h * 0.055)
            if wy + wh < base - wall_h:
                cg.rectangle([wx, wy, wx + ww, wy + wh], fill=mix(alt, text, rnd.uniform(0.30, 0.85)))
    img = Image.composite(castle, img, castle.convert("L").point(lambda v: 255 if v > 0 else 0))
    lights = Image.new("RGB", size, (0, 0, 0))
    lg = ImageDraw.Draw(lights)
    for i in range(70):
        x = rnd.randint(int(w * 0.02), int(w * 0.98))
        y = rnd.randint(int(h * 0.45), int(h * 0.95))
        r = rnd.randint(1, max(2, int(w * 0.0035)))
        lg.ellipse([x - r, y - r, x + r, y + r], fill=mix(accent, text, rnd.uniform(0.25, 0.85)))
    img = blend_lighter(img, lights.filter(ImageFilter.GaussianBlur(1)))
    return vignette(img, 0.38)


def scene_manga_panels(size, p, rnd):
    """Manga page: a comic grid of panels, ink borders, halftone dots, speed lines and open panel space."""
    w, h = size
    bg, panel, accent, alt, text = p
    paper = mix(text, bg, 0.05)
    ink = shade(bg, 0.32)
    img = Image.new("RGB", size, paper)
    g = ImageDraw.Draw(img)
    cols = 4
    rows = 3
    gutter = max(8, w // 150)
    cw = (w - gutter * (cols + 1)) // cols
    ch = (h - gutter * (rows + 1)) // rows
    for r in range(rows):
        for c in range(cols):
            x0 = gutter + c * (cw + gutter)
            y0 = gutter + r * (ch + gutter)
            x1 = x0 + cw
            y1 = y0 + ch
            tone = rnd.choice([paper, mix(paper, ink, 0.05), mix(paper, ink, 0.10)])
            g.rectangle([x0, y0, x1, y1], fill=tone)
            kind = rnd.random()
            if kind < 0.40:
                for i in range(30):
                    sx = rnd.randint(x0, x1)
                    sy = rnd.randint(y0, y1)
                    ang = rnd.uniform(-0.6, 0.6)
                    ln = rnd.randint(cw // 8, cw // 2)
                    g.line([(sx, sy), (sx + int(ln * (1 - abs(ang))), sy + int(ln * ang))],
                           fill=mix(ink, paper, rnd.uniform(0.25, 0.65)), width=1)
            elif kind < 0.75:
                step = max(5, cw // 32)
                for yy in range(y0 + step, y1, step):
                    for xx in range(x0 + step, x1, step):
                        rad = max(1, step // 3)
                        if (xx - x0) / max(1, (x1 - x0)) * 0.6 + (yy - y0) / max(1, (y1 - y0)) * 0.8 > 0.85:
                            g.ellipse([xx, yy, xx + rad, yy + rad], fill=mix(ink, paper, 0.50))
            else:
                g.ellipse([x0 + cw // 5, y0 + ch // 5, x1 - cw // 5, y1 - ch // 5],
                          outline=mix(ink, paper, 0.10), width=max(2, w // 480))
                g.arc([x0 + cw // 3, y0 + ch // 3, x1 - cw // 3, y1 - ch // 3], 200, 340,
                      fill=mix(ink, paper, 0.35), width=max(1, w // 900))
            g.rectangle([x0, y0, x1, y1], outline=ink, width=max(3, w // 320))
    return vignette(img, 0.16)


def scene_seaside_day(size, p, rnd):
    """Bright summer coast: clear sky, a high sun, small clouds, a glittering sea and a warm sand curve."""
    w, h = size
    bg, panel, accent, alt, text = p
    horizon = int(h * 0.58)
    img = vertical_gradient(size, mix(accent, text, 0.30), mix(accent, text, 0.85))
    sunx, suny, sunr = int(w * 0.76), int(h * 0.18), int(w * 0.030)
    img = blend_lighter(img, radial_glow(size, (sunx, suny), int(w * 0.34), text, 0.40))
    sun = Image.new("RGB", size, (0, 0, 0))
    ImageDraw.Draw(sun).ellipse([sunx - sunr, suny - sunr, sunx + sunr, suny + sunr], fill=mix(text, alt, 0.25))
    img = blend_lighter(img, sun.filter(ImageFilter.GaussianBlur(int(w * 0.003))))
    clouds = Image.new("RGB", size, (0, 0, 0))
    cg = ImageDraw.Draw(clouds)
    for i in range(7):
        cx = rnd.randint(0, w)
        cy = rnd.randint(int(h * 0.06), int(h * 0.40))
        cw = rnd.randint(int(w * 0.05), int(w * 0.12))
        chh = int(cw * rnd.uniform(0.22, 0.34))
        for k in range(rnd.randint(3, 5)):
            ox = cx + rnd.randint(-cw // 2, cw // 2)
            oy = cy + rnd.randint(-chh // 3, chh // 3)
            cg.ellipse([ox - cw // 3, oy - chh // 2, ox + cw // 3, oy + chh // 2], fill=mix(text, panel, 0.06))
    img = blend_lighter(img, clouds.filter(ImageFilter.GaussianBlur(int(w * 0.008))))
    sea = vertical_gradient(size, mix(accent, text, 0.35), mix(accent, panel, 0.35))
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rectangle([0, horizon, w, h], fill=255)
    img = Image.composite(sea, img, mask)
    g = ImageDraw.Draw(img)
    g.line([(0, horizon), (w, horizon)], fill=mix(text, accent, 0.30), width=max(1, w // 900))
    for i in range(220):
        t = rnd.random()
        y = horizon + int((h - horizon) * t * t)
        spread = int(w * (0.05 + 0.18 * t))
        x = sunx + rnd.randint(-spread, spread)
        ln = rnd.randint(int(w * 0.004), int(w * 0.022))
        g.line([(x, y), (x + ln, y)], fill=mix(mix(accent, panel, 0.4), text, rnd.uniform(0.20, 0.65)), width=1)
    sand = Image.new("RGB", size, (0, 0, 0))
    sg = ImageDraw.Draw(sand)
    sg.polygon([(0, int(h * 0.88)), (int(w * 0.30), int(h * 0.83)), (int(w * 0.62), int(h * 0.92)),
                (w, int(h * 0.86)), (w, h), (0, h)], fill=mix(alt, text, 0.55))
    img = Image.composite(sand, img, sand.convert("L").point(lambda v: 255 if v > 0 else 0))
    foam = Image.new("RGB", size, (0, 0, 0))
    fg = ImageDraw.Draw(foam)
    for i in range(3):
        fg.line([(0, int(h * (0.88 - i * 0.004))), (int(w * 0.30), int(h * (0.83 - i * 0.004))),
                 (int(w * 0.62), int(h * (0.92 - i * 0.004))), (w, int(h * (0.86 - i * 0.004)))],
                fill=mix(text, panel, 0.15), width=max(2, w // 700))
    img = blend_lighter(img, foam.filter(ImageFilter.GaussianBlur(int(w * 0.002))))
    return vignette(img, 0.18)



def scene_inferno_heat(size, p, rnd):
    """Heat from below: a molten glow along the floor, rising ember specks, wavering bands."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.55), shade(bg, 0.75))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.50), int(h * 1.02)), int(w * 0.75), accent, 0.55))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.22), int(h * 1.0)), int(w * 0.40), alt, 0.30))
    g = ImageDraw.Draw(img)
    for i in range(26):
        y = int(h * (0.42 + 0.58 * (i / 26.0) ** 1.7)) + rnd.randint(-6, 6)
        amp = rnd.randint(2, 9)
        col = mix(bg, alt if i % 2 else accent, 0.20 + 0.30 * (i / 26.0))
        pts = [(x, y + int(amp * ((x // 40) % 2))) for x in range(0, w, 40)]
        g.line(pts, fill=col, width=rnd.choice([1, 1, 2]))
    for i in range(260):
        x = rnd.randint(0, w)
        y = int(h * (1.0 - rnd.random() ** 1.6))
        r = rnd.choice([1, 1, 2, 3])
        col = mix(bg, alt if rnd.random() < 0.4 else accent, 0.35 + 0.5 * rnd.random())
        g.ellipse([x, y, x + r, y + r], fill=col)
    return img


def scene_idol_stage(size, p, rnd):
    """A concert stage from the floor: spotlights rising, haze, a dark crowd along the bottom."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.5))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.16)), int(w * 0.55), accent, 0.30))
    g = ImageDraw.Draw(img)
    for i in range(7):
        x = int(w * (0.08 + 0.14 * i)) + rnd.randint(-30, 30)
        top = (x, int(h * 0.02))
        spread = rnd.randint(int(w * 0.05), int(w * 0.13))
        col = alt if i % 2 else accent
        g.polygon([top, (x - spread, h), (x + spread, h)], fill=mix(bg, col, 0.10 + 0.05 * rnd.random()))
        g.line([top, (x - int(spread * 0.35), h)], fill=mix(bg, col, 0.45), width=2)
    floor = int(h * 0.78)
    g.rectangle([0, floor, w, h], fill=shade(bg, 0.55))
    g.line([(0, floor), (w, floor)], fill=mix(bg, accent, 0.55), width=2)
    x = 0
    while x < w:
        hw = rnd.randint(10, 26)
        top = floor - rnd.randint(0, 26)
        g.ellipse([x, top, x + hw, top + hw], fill=shade(bg, 0.35))
        g.rectangle([x + 4, top + hw // 2, x + hw - 4, h], fill=shade(bg, 0.35))
        x += hw - rnd.randint(2, 8)
    for i in range(9):
        cx, cy = rnd.randint(0, w), rnd.randint(int(h * 0.1), int(h * 0.6))
        img = blend_lighter(img, radial_glow(size, (cx, cy), rnd.randint(60, 200), text, 0.05))
    return img


def scene_diagnostic_wall(size, p, rnd):
    """A wall of readouts: stacked strips, each with its own waveform, ticks and a status lamp."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.18))
    g = ImageDraw.Draw(img)
    rows = 7
    rh = h // rows
    for r in range(rows):
        y0 = r * rh + int(rh * 0.16)
        y1 = y0 + int(rh * 0.68)
        g.rectangle([int(w * 0.06), y0, int(w * 0.94), y1], fill=mix(bg, panel, 0.42),
                    outline=mix(bg, panel, 0.9))
        mid = (y0 + y1) // 2
        col = accent if r % 3 else alt
        pts = []
        for x in range(int(w * 0.07), int(w * 0.93), 6):
            amp = (rh * 0.30) * (0.35 + 0.65 * abs(((x // 37) % 9) - 4) / 4.0)
            pts.append((x, mid + int(amp * (1 if ((x // 53) % 2) else -1))))
        g.line(pts, fill=mix(bg, col, 0.75), width=2)
        for t in range(int(w * 0.07), int(w * 0.94), max(12, w // 90)):
            g.line([(t, y1 - 6), (t, y1)], fill=mix(bg, text, 0.25), width=1)
        lamp = int(w * 0.955)
        g.ellipse([lamp, mid - 6, lamp + 12, mid + 6], fill=mix(bg, col, 0.9))
    for y in range(0, h, max(24, h // 40)):
        g.line([(0, y), (w, y)], fill=mix(bg, panel, 0.55), width=1)
    return img



def scene_reactor_vault(size, p, rnd):
    """A containment vault head-on: concentric rings with segment ticks, coolant lines, a lit core slit."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.20))
    cx, cy = int(w * 0.5), int(h * 0.52)
    for i in range(5):
        r = int(min(w, h) * (0.16 + 0.11 * i))
        col = mix(bg, panel, 0.85 - 0.1 * i)
        ImageDraw.Draw(img).ellipse([cx - r, cy - r, cx + r, cy + r], outline=col, width=max(2, w // 700))
    g = ImageDraw.Draw(img)
    for i, rr in enumerate((0.20, 0.31, 0.42)):
        r = int(min(w, h) * rr)
        seg = 36 + i * 12
        col = mix(bg, accent if i % 2 == 0 else alt, 0.45)
        for k in range(seg):
            a0 = 360.0 * k / seg
            if k % 3 == 0:
                continue
            g.arc([cx - r, cy - r, cx + r, cy + r], a0, a0 + 360.0 / seg * 0.55, fill=col,
                  width=max(2, w // 900))
    for k in range(14):
        a = 6.28318 * k / 14.0
        r0, r1 = int(min(w, h) * 0.46), int(min(w, h) * 0.52)
        g.line([(cx + r0 * __import__("math").cos(a), cy + r0 * __import__("math").sin(a)),
                (cx + r1 * __import__("math").cos(a), cy + r1 * __import__("math").sin(a))],
               fill=mix(bg, panel, 0.95), width=max(2, w // 800))
    core = int(min(w, h) * 0.055)
    g.ellipse([cx - core, cy - core, cx + core, cy + core], fill=mix(bg, accent, 0.30))
    g.rectangle([cx - core * 2, cy - 3, cx + core * 2, cy + 3], fill=mix(bg, text, 0.85))
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(min(w, h) * 0.34), accent, 0.30))
    for i in range(700):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        g.point((x, y), fill=mix(bg, text, rnd.random() * 0.10))
    return img



def scene_forest_whisper(size, p, rnd):
    """A forest in depth: faint far trunks, sun shafts, a darker mid stand and three near trunks."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.60), mix(bg, accent, 0.26))
    g = ImageDraw.Draw(img)

    def trunk(x, tw, tint, lean):
        top_x = x + rnd.randint(-lean, lean)
        g.polygon([(top_x, -10), (top_x + tw, -10),
                   (x + tw + rnd.randint(-4, 4), h + 10), (x + rnd.randint(-4, 4), h + 10)], fill=tint)
        for k in range(4):
            yy = rnd.randint(0, h)
            g.line([(x - tw, yy), (x + tw * 2, yy + rnd.randint(-16, 16)),
                    (x + tw * 3, yy + rnd.randint(-26, 26))], fill=tint, width=max(2, tw // 4))

    for i in range(18):
        trunk(rnd.randint(-40, w), rnd.randint(max(4, w // 320), max(6, w // 150)),
              mix(bg, panel, 0.48), 5)
    for i in range(4):
        x = int(w * (0.10 + 0.26 * i)) + rnd.randint(-40, 40)
        spread = rnd.randint(int(w * 0.03), int(w * 0.06))
        shaft = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(shaft).polygon([(x, 0), (x + spread, 0), (x + spread * 3, h), (x + spread * 1.4, h)],
                                      fill=mix(bg, text, 0.20))
        img = blend_lighter(img, shaft.filter(ImageFilter.GaussianBlur(22)))
        g = ImageDraw.Draw(img)
    for i in range(7):
        trunk(rnd.randint(-60, w), rnd.randint(max(8, w // 160), max(12, w // 80)),
              mix(bg, shade(bg, 0.5), 0.62), 12)
    for i in range(3):
        trunk(rnd.randint(0, w), rnd.randint(max(14, w // 90), max(20, w // 52)), shade(bg, 0.40), 18)
    haze = vertical_gradient(size, (0, 0, 0), mix(bg, accent, 0.20))
    img = blend_lighter(img, haze.point(lambda v: v // 4))
    img = img.filter(ImageFilter.GaussianBlur(0.7))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.62), int(h * 0.16)), int(w * 0.42), alt, 0.18))
    g = ImageDraw.Draw(img)
    for i in range(600):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        g.point((x, y), fill=mix(bg, text, rnd.random() * 0.20))
    return img


def scene_ocean_depth(size, p, rnd):
    """Deep water: a cold gradient, light rays from the surface, a distant ridge and drifting motes."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, accent, 0.22), shade(bg, 0.55))
    g = ImageDraw.Draw(img)
    for i in range(9):
        x = int(w * (0.1 + 0.1 * i)) + rnd.randint(-60, 60)
        spread = rnd.randint(int(w * 0.02), int(w * 0.05))
        g.polygon([(x, 0), (x + spread, 0), (x + spread * 4, h), (x + spread * 2, h)],
                  fill=mix(bg, text, 0.04 + 0.03 * rnd.random()))
    base = int(h * 0.86)
    pts = [(0, h)]
    x = 0
    while x < w:
        x += rnd.randint(int(w * 0.05), int(w * 0.12))
        pts.append((x, base - rnd.randint(0, int(h * 0.12))))
    pts += [(w, h)]
    img = feathered_polygon(img, pts, shade(bg, 0.45), blur=max(6, h // 110))
    g = ImageDraw.Draw(img)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.35), int(h * 0.05)), int(w * 0.55), alt, 0.22))
    for i in range(700):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        r = rnd.choice([1, 1, 2])
        g.ellipse([x, y, x + r, y + r], fill=mix(bg, text, 0.10 + 0.35 * rnd.random()))
    return img


def scene_mountain_dawn(size, p, rnd):
    """Layered ridges in morning light: four silhouettes fading back into a warm sky."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(accent, text, 0.35), mix(bg, alt, 0.30))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.68), int(h * 0.42)), int(w * 0.45), accent, 0.45))
    g = ImageDraw.Draw(img)
    for layer in range(4):
        base = int(h * (0.60 + 0.10 * layer))
        pts = [(0, h)]
        x = 0
        while x < w:
            x += rnd.randint(int(w * 0.06), int(w * 0.16))
            pts.append((x, base - rnd.randint(0, int(h * (0.20 - 0.04 * layer)))))
        pts += [(w, h)]
        col = mix(mix(bg, panel, 0.7), bg, 0.15 * (3 - layer))
        img = feathered_polygon(img, pts, col, blur=max(4, h // 160))
        g = ImageDraw.Draw(img)
    for i in range(300):
        x, y = rnd.randint(0, w), rnd.randint(0, int(h * 0.55))
        g.point((x, y), fill=mix(bg, text, rnd.random() * 0.10))
    return img


def scene_desert_mirage(size, p, rnd):
    """Dunes under a pale sky: soft curved ridges, a low sun, shimmer where the sand meets the light."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, accent, 0.30), mix(accent, text, 0.55))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.30), int(h * 0.52)), int(w * 0.40), text, 0.35))
    g = ImageDraw.Draw(img)
    for i in range(5):
        y = int(h * (0.52 + 0.11 * i))
        amp = rnd.randint(int(h * 0.03), int(h * 0.08))
        pts = [(x, y + int(amp * __import__("math").sin(x / float(w) * 3.1 + i))) for x in range(0, w, 12)]
        pts += [(w, h), (0, h)]
        img = feathered_polygon(img, pts, mix(bg, alt, 0.10 + 0.10 * i), blur=max(6, h // 90))
        g = ImageDraw.Draw(img)
    img = img.filter(ImageFilter.GaussianBlur(1.4))
    # shimmer sits near the horizon and fades out, so it never reads as a band across the dunes
    shimmer = Image.new("RGB", size, (0, 0, 0))
    sg = ImageDraw.Draw(shimmer)
    for i in range(9):
        y = int(h * (0.505 + 0.006 * i))
        x0 = rnd.randint(0, int(w * 0.35))
        x1 = x0 + rnd.randint(int(w * 0.2), int(w * 0.6))
        sg.line([(x0, y), (x1, y)], fill=mix(bg, text, 0.10 + 0.05 * rnd.random()), width=1)
    img = blend_lighter(img, shimmer.filter(ImageFilter.GaussianBlur(3)))
    g = ImageDraw.Draw(img)
    return img


def scene_arctic_silence(size, p, rnd):
    """Almost white: a frozen field, hairline cracks, one cold shadow band along the horizon."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(text, alt, 0.35), mix(bg, text, 0.75))
    g = ImageDraw.Draw(img)
    horizon = int(h * 0.46)
    g.rectangle([0, horizon, w, h], fill=mix(text, alt, 0.25))
    g.line([(0, horizon), (w, horizon)], fill=mix(alt, bg, 0.45), width=2)
    for i in range(26):
        x, y = rnd.randint(0, w), rnd.randint(horizon, h)
        pts = [(x, y)]
        for k in range(rnd.randint(2, 6)):
            x += rnd.randint(-int(w * 0.08), int(w * 0.08))
            y += rnd.randint(-int(h * 0.04), int(h * 0.04))
            pts.append((x, y))
        g.line(pts, fill=mix(alt, bg, 0.30 + 0.2 * rnd.random()), width=1)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.30)), int(w * 0.5), text, 0.25))
    return img


def scene_tropical_escape(size, p, rnd):
    """Palms against a bright sky over a band of sea: fronds in silhouette, sun on the water."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(accent, text, 0.45), mix(panel, accent, 0.35))
    g = ImageDraw.Draw(img)
    sea = int(h * 0.62)
    img = feathered_polygon(img, [(0, sea), (w, sea), (w, h), (0, h)], mix(bg, panel, 0.45), blur=max(6, h // 90))
    g = ImageDraw.Draw(img)
    for i in range(18):
        y = sea + int((h - sea) * (i / 18.0) ** 1.4)
        x0 = rnd.randint(0, int(w * 0.4))
        x1 = x0 + rnd.randint(int(w * 0.25), int(w * 0.7))
        g.line([(x0, y), (x1, y)], fill=mix(panel, text, 0.10 + 0.02 * i), width=1)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.72), int(h * 0.28)), int(w * 0.28), text, 0.35))
    for i in range(3):
        bx = int(w * (0.12 + 0.30 * i)) + rnd.randint(-40, 40)
        g.line([(bx, sea + 20), (bx + rnd.randint(-40, 40), int(h * 0.18))], fill=shade(bg, 0.45),
               width=max(6, w // 150))
        top = (bx + rnd.randint(-40, 40), int(h * 0.18))
        for k in range(7):
            a = -0.9 + 0.3 * k
            ex = int(top[0] + w * 0.13 * __import__("math").cos(a) * (1 if k % 2 else -1))
            ey = int(top[1] + h * 0.10 * __import__("math").sin(a))
            g.line([top, (ex, ey)], fill=shade(bg, 0.45), width=max(4, w // 260))
    return img


def scene_rainforest_life(size, p, rnd):
    """Layered wet foliage: overlapping leaf masses at three depths, dappled light, mist between."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.35), mix(bg, accent, 0.25))
    g = ImageDraw.Draw(img)
    for depth, count in ((0, 40), (1, 30), (2, 22)):
        for i in range(count):
            cx = rnd.randint(-int(w * 0.1), int(w * 1.1))
            cy = rnd.randint(int(h * (0.05 + 0.28 * depth)), int(h * (0.55 + 0.28 * depth)))
            rx = rnd.randint(int(w * 0.03), int(w * 0.10))
            ry = rnd.randint(int(h * 0.03), int(h * 0.09))
            col = mix(bg, accent if i % 3 else alt, 0.10 + 0.12 * (2 - depth))
            g.ellipse([cx - rx, cy - ry, cx + rx, cy + ry], fill=col)
    for i in range(90):
        cx, cy = rnd.randint(0, w), rnd.randint(0, int(h * 0.7))
        r = rnd.randint(8, 40)
        img = blend_lighter(img, radial_glow(size, (cx, cy), r, text, 0.05))
    for i in range(4):
        y = int(h * (0.35 + 0.12 * i))
        g.rectangle([0, y, w, y + rnd.randint(6, 20)], fill=mix(bg, text, 0.05))
    return img


def scene_autumn_leaves(size, p, rnd):
    """A warm canopy and falling leaves: soft amber masses above, single leaves drifting down."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, accent, 0.20), mix(bg, panel, 0.55))
    g = ImageDraw.Draw(img)
    for i in range(46):
        cx = rnd.randint(-int(w * 0.1), int(w * 1.1))
        cy = rnd.randint(-int(h * 0.1), int(h * 0.45))
        rx = rnd.randint(int(w * 0.04), int(w * 0.12))
        ry = rnd.randint(int(h * 0.03), int(h * 0.10))
        g.ellipse([cx - rx, cy - ry, cx + rx, cy + ry],
                  fill=mix(bg, alt if i % 2 else accent, 0.12 + 0.14 * rnd.random()))
    for i in range(70):
        cx, cy = rnd.randint(0, w), rnd.randint(0, h)
        s = rnd.randint(6, 16)
        g.polygon([(cx, cy - s), (cx + s, cy), (cx, cy + s), (cx - s, cy)],
                  fill=mix(bg, accent if i % 3 else alt, 0.30 + 0.4 * rnd.random()))
    for i in range(26):
        cx, cy = rnd.randint(0, w), rnd.randint(0, h)
        r = rnd.randint(10, 34)
        img = blend_lighter(img, radial_glow(size, (cx, cy), r, text, 0.05))
    return img


def scene_winter_cabin(size, p, rnd):
    """Snow at night: drifts, a cabin silhouette with lit windows, slow snowflakes."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.45), mix(bg, alt, 0.30))
    g = ImageDraw.Draw(img)
    ground = int(h * 0.66)
    pts = [(0, h)] + [(x, ground - int(h * 0.05 * __import__("math").sin(x / float(w) * 4.2)))
                      for x in range(0, w, 16)] + [(w, h)]
    img = feathered_polygon(img, pts, mix(bg, text, 0.30), blur=max(5, h // 140))
    g = ImageDraw.Draw(img)
    cx = int(w * 0.66)
    cw, ch = int(w * 0.16), int(h * 0.20)
    base = ground - int(h * 0.02)
    g.rectangle([cx - cw // 2, base - ch, cx + cw // 2, base], fill=shade(bg, 0.35))
    g.polygon([(cx - cw // 2 - 18, base - ch), (cx, base - ch - int(h * 0.10)), (cx + cw // 2 + 18, base - ch)],
              fill=shade(bg, 0.30))
    for i in range(2):
        wx = cx - cw // 4 + i * (cw // 2)
        g.rectangle([wx, base - int(ch * 0.66), wx + int(cw * 0.18), base - int(ch * 0.34)],
                    fill=mix(bg, accent, 0.85))
    img = blend_lighter(img, radial_glow(size, (cx, base - ch // 2), int(w * 0.10), accent, 0.35))
    for i in range(420):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        r = rnd.choice([1, 1, 2, 3])
        g.ellipse([x, y, x + r, y + r], fill=mix(bg, text, 0.35 + 0.45 * rnd.random()))
    return img


def scene_sakura_garden(size, p, rnd):
    """Blossom branches over a pale garden: clustered petals on dark boughs, petals drifting down."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(text, accent, 0.30), mix(bg, panel, 0.55))
    g = ImageDraw.Draw(img)
    for i in range(4):
        x0 = rnd.randint(-int(w * 0.1), int(w * 0.4))
        y0 = rnd.randint(-20, int(h * 0.10))
        pts = [(x0, y0)]
        x, y = x0, y0
        for k in range(6):
            x += rnd.randint(int(w * 0.06), int(w * 0.14))
            y += rnd.randint(int(h * 0.03), int(h * 0.09))
            pts.append((x, y))
        g.line(pts, fill=mix(bg, shade(bg, 0.5), 0.45), width=max(4, w // 320))
        for px, py in pts[1:]:
            for j in range(9):
                cx = px + rnd.randint(-int(w * 0.05), int(w * 0.05))
                cy = py + rnd.randint(-int(h * 0.04), int(h * 0.04))
                r = rnd.randint(int(w * 0.004), int(w * 0.011))
                g.ellipse([cx - r, cy - r, cx + r, cy + r],
                          fill=mix(text, accent, 0.15 + 0.5 * rnd.random()))
    for i in range(120):
        cx, cy = rnd.randint(0, w), rnd.randint(int(h * 0.1), h)
        r = rnd.randint(2, 6)
        g.ellipse([cx, cy, cx + r, cy + r], fill=mix(text, accent, 0.3 + 0.5 * rnd.random()))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.75), int(h * 0.20)), int(w * 0.45), text, 0.20))
    return img


def scene_gradient_zones(size, p, rnd):
    """Warm and cool gradients kept in separate zones, meeting at a soft diagonal seam."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.85), mix(bg, panel, 0.8))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.18), int(h * 0.30)), int(w * 0.72), accent, 0.42))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.84), int(h * 0.72)), int(w * 0.78), alt, 0.42))
    seam = mix(bg, mix(accent, alt, 0.5), 0.22)
    pts = [(-int(w * 0.1), 0), (int(w * 0.52), 0), (int(w * 0.86), h), (int(w * 0.20), h)]
    img = feathered_polygon(img, pts, seam, blur=int(w * 0.035))
    return vignette(img, 0.35)


def scene_marble_veins(size, p, rnd):
    """Polished stone: a dark field, pale veins that wander as they run, and a few gold seams."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.75), mix(bg, panel, 0.65))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.30), int(h * 0.20)), int(w * 0.7), text, 0.10))
    for i in range(16):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        gold = rnd.random() < 0.22
        col = mix(text, accent, 0.75) if gold else mix(panel, text, rnd.uniform(0.35, 0.75))
        y = rnd.uniform(0, h)
        x = -int(w * 0.05)
        pts = [(x, y)]
        slope = rnd.uniform(-0.35, 0.35)
        step = int(w * 0.06)
        while x < w * 1.05:
            x += step
            y += slope * step + rnd.uniform(-h * 0.05, h * 0.05)
            pts.append((x, y))
        lg.line(pts, fill=col, width=rnd.randint(2, 5) if gold else rnd.randint(1, 3), joint="curve")
        layer = layer.filter(ImageFilter.GaussianBlur(1.4))
        img = blend_lighter(img, layer)
    return vignette(img, 0.45)


def scene_spectrum_wave(size, p, rnd):
    """Ribbons of light stacked like a sound wave, cyan through purple to pink."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.9))
    tones = [accent, mix(accent, alt, 0.33), mix(accent, alt, 0.66), alt, mix(alt, text, 0.35)]
    for i in range(9):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        col = mix(bg, tones[i % len(tones)], rnd.uniform(0.35, 0.8))
        amp = h * rnd.uniform(0.05, 0.16)
        freq = rnd.uniform(0.6, 1.8)
        phase = rnd.uniform(0, 6.28)
        base = h * rnd.uniform(0.25, 0.8)
        thick = h * rnd.uniform(0.02, 0.07)
        upper, lower = [], []
        for k in range(0, w + 1, max(4, w // 90)):
            yy = base + amp * math.sin(freq * 6.283 * k / w + phase)
            upper.append((k, yy - thick / 2))
            lower.append((k, yy + thick / 2))
        lg.polygon(upper + lower[::-1], fill=col)
        layer = layer.filter(ImageFilter.GaussianBlur(int(h * 0.008)))
        img = blend_lighter(img, layer)
    return img


def scene_low_poly(size, p, rnd):
    """A faceted landscape: flat triangles stepping back to a horizon, then foreground shards."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, accent, 0.25), mix(bg, panel, 0.7))
    lg = ImageDraw.Draw(img)
    horizon = int(h * 0.62)
    step = int(w / 14)
    ridge = [(x, horizon + rnd.randint(-int(h * 0.08), int(h * 0.06)))
             for x in range(-step, w + step, step)]
    for i in range(len(ridge) - 1):
        x1, y1 = ridge[i]
        x2, y2 = ridge[i + 1]
        peak = ((x1 + x2) // 2, min(y1, y2) - rnd.randint(int(h * 0.05), int(h * 0.22)))
        col = mix(mix(bg, panel, 0.5), accent if rnd.random() < 0.5 else alt, rnd.uniform(0.25, 0.6))
        lg.polygon([(x1, y1), peak, (x2, y2)], fill=col)
        lg.polygon([(x1, h), (x2, h), (x2, y2), (x1, y1)], fill=shade(col, 0.65))
    for i in range(8):
        x1 = rnd.randint(0, w)
        x2 = min(w, x1 + rnd.randint(int(w * 0.1), int(w * 0.3)))
        col = mix(mix(bg, panel, 0.4), accent if rnd.random() < 0.4 else alt, rnd.uniform(0.2, 0.5))
        lg.polygon([(x1, h), (x2, h),
                    (x2 + rnd.randint(-int(w * 0.1), int(w * 0.1)), horizon + rnd.randint(0, int(h * 0.25)))],
                   fill=shade(col, 0.8))
    return vignette(img, 0.3)


def scene_optical_art(size, p, rnd):
    """Optical art: regular stripes bent into one controlled wave, with a few restrained accent bands."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, bg)
    lg = ImageDraw.Draw(img)
    lines = 26
    for i in range(lines):
        t = i / (lines - 1)
        y0 = int(h * t)
        col = mix(bg, text, 0.14 if i % 2 == 0 else 0.05)
        pts = [(k, y0 + int(h * 0.06 * math.sin(6.283 * k / w * 2 + t * 6.283)))
               for k in range(0, w + 1, max(4, w // 120))]
        lg.line(pts, fill=col, width=max(2, int(h / lines * (0.42 if i % 2 == 0 else 0.22))), joint="curve")
    for i in range(3):
        y0 = int(h * rnd.uniform(0.15, 0.85))
        pts = [(k, y0 + int(h * 0.06 * math.sin(6.283 * k / w * 2)))
               for k in range(0, w + 1, max(4, w // 120))]
        lg.line(pts, fill=mix(bg, accent, 0.85), width=3, joint="curve")
    img = img.filter(ImageFilter.GaussianBlur(0.6))
    return vignette(img, 0.25)


def scene_morph_clouds(size, p, rnd):
    """Soft forms that melt into one another: cream light with lavender and blue in the folds."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.6), mix(bg, alt, 0.18))
    for i in range(9):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        cw = rnd.randint(int(w * 0.25), int(w * 0.6))
        ch = rnd.randint(int(h * 0.2), int(h * 0.5))
        x = rnd.randint(-cw // 2, w - cw // 2)
        y = rnd.randint(-ch // 2, h - ch // 2)
        col = mix(mix(bg, panel, 0.5), accent if rnd.random() < 0.6 else alt, rnd.uniform(0.10, 0.28))
        lg.ellipse([x, y, x + cw, y + ch], fill=col)
        layer = layer.filter(ImageFilter.GaussianBlur(int(w * 0.03)))
        img = blend_lighter(img, layer)
    return img


def scene_monolith_blocks(size, p, rnd):
    """Heavy slabs lit hard from one edge, with dark gaps between them."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, shade(bg, 0.85))
    lg = ImageDraw.Draw(img)
    x = -int(w * 0.05)
    while x < w:
        bw = rnd.randint(int(w * 0.08), int(w * 0.22))
        top = rnd.randint(-int(h * 0.15), int(h * 0.35))
        col = mix(mix(bg, panel, 0.5), alt, rnd.uniform(0.15, 0.45))
        lg.rectangle([x, top, x + bw, h], fill=col)
        lg.rectangle([x, top, x + max(3, bw // 14), h], fill=mix(col, text, 0.45))
        if rnd.random() < 0.35:
            lg.rectangle([x + bw // 3, top, x + bw // 3 + max(3, bw // 20), h], fill=mix(col, accent, 0.55))
        x += bw + rnd.randint(int(w * 0.01), int(w * 0.05))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.12), int(h * 0.15)), int(w * 0.5), accent, 0.14))
    return vignette(img, 0.5)


def scene_floating_geometry(size, p, rnd):
    """Surreal geometry: solid shapes hovering over a pastel haze, each ringed by its own glow."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.5), mix(bg, alt, 0.25))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.7), int(h * 0.3)), int(w * 0.6), accent, 0.18))
    for i in range(11):
        cx = rnd.randint(0, w)
        cy = rnd.randint(int(h * 0.1), int(h * 0.85))
        r = rnd.randint(int(w * 0.03), int(w * 0.11))
        sides = rnd.choice([3, 4, 5, 6])
        rot = rnd.uniform(0, 6.28)
        pts = [(cx + r * math.cos(rot + k * 6.283 / sides), cy + r * math.sin(rot + k * 6.283 / sides))
               for k in range(sides)]
        col = mix(mix(bg, panel, 0.55), accent if rnd.random() < 0.5 else alt, rnd.uniform(0.35, 0.7))
        halo = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(halo).polygon(pts, fill=mix(col, bg, 0.5))
        img = blend_lighter(img, halo.filter(ImageFilter.GaussianBlur(int(r * 0.5))))
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        lg.polygon(pts, fill=col, outline=mix(col, text, 0.4))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(0.8)))
    return img


def scene_pixel_fusion(size, p, rnd):
    """Pixel blocks on one side, a smooth abstract wash on the other, meeting at a stepped seam."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.9), mix(bg, panel, 0.85))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.78), int(h * 0.25)), int(w * 0.6), alt, 0.18))
    lg = ImageDraw.Draw(img)
    cell = max(12, int(w / 34))
    for gy in range(0, h, cell):
        for gx in range(0, int(w * 0.55), cell):
            if rnd.random() < 0.42:
                col = mix(mix(bg, panel, 0.6), accent if rnd.random() < 0.6 else alt, rnd.uniform(0.25, 0.85))
                lg.rectangle([gx, gy, gx + cell - 2, gy + cell - 2], fill=col)
    for i in range(9):
        x = int(w * (0.55 + i * 0.012))
        lg.rectangle([x, 0, x + int(w * 0.006), h], fill=mix(bg, accent, max(0.05, 0.5 - i * 0.05)))
    return img


def scene_spectrum_panels(size, p, rnd):
    """A wall of modular panels, each a hue from one balanced spectrum, even gaps between them."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.5))
    lg = ImageDraw.Draw(img)
    cols, rows = 6, 4
    gap = int(w * 0.012)
    pw = (w - gap * (cols + 1)) // cols
    ph = (h - gap * (rows + 1)) // rows
    hues = [accent, mix(accent, alt, 0.25), mix(accent, alt, 0.5), mix(accent, alt, 0.75), alt, mix(alt, text, 0.4)]
    for r in range(rows):
        for c in range(cols):
            x = gap + c * (pw + gap)
            y = gap + r * (ph + gap)
            base = hues[(c + r * 2) % len(hues)]
            lg.rectangle([x, y, x + pw, y + ph], fill=mix(mix(bg, panel, 0.45), base, rnd.uniform(0.30, 0.75)))
    img = img.filter(ImageFilter.GaussianBlur(int(w * 0.004)))
    return vignette(img, 0.3)


def scene_signature_x(size, p, rnd):
    """A geometric X of crossing beams over a fine technical grid: the flagship mark, not a wallpaper pattern."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.9), mix(bg, panel, 0.75))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.5)), int(w * 0.55), accent, 0.20))
    lg = ImageDraw.Draw(img)
    step = int(w * 0.035)
    for x in range(0, w, step):
        lg.line([(x, 0), (x, h)], fill=mix(bg, panel, 0.9), width=1)
    for y in range(0, h, step):
        lg.line([(0, y), (w, y)], fill=mix(bg, panel, 0.9), width=1)
    cx, cy = w * 0.5, h * 0.5
    L = min(w, h) * 0.46
    th = max(18, int(min(w, h) * 0.075))
    for ang in (45, 135):
        a = math.radians(ang)
        dx, dy = math.cos(a) * L, math.sin(a) * L
        glow = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(glow).line([(cx - dx, cy - dy), (cx + dx, cy + dy)],
                                  fill=mix(bg, alt, 0.5), width=th * 2)
        img = blend_lighter(img, glow.filter(ImageFilter.GaussianBlur(int(w * 0.02))))
        beam = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(beam).line([(cx - dx, cy - dy), (cx + dx, cy + dy)],
                                  fill=mix(panel, accent, 0.85), width=th)
        img = blend_lighter(img, beam.filter(ImageFilter.GaussianBlur(int(w * 0.004))))
    return vignette(img, 0.45)


def scene_dark_matter(size, p, rnd):
    """Dark matter: soft clouds of something dense, and particles scattered through it."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.8))
    for i in range(7):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        cw = rnd.randint(int(w * 0.3), int(w * 0.8))
        ch = rnd.randint(int(h * 0.2), int(h * 0.7))
        x = rnd.randint(-cw // 2, w - cw // 2)
        y = rnd.randint(-ch // 2, h - ch // 2)
        lg.ellipse([x, y, x + cw, y + ch],
                   fill=mix(bg, accent if rnd.random() < 0.5 else alt, rnd.uniform(0.05, 0.16)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.05))))
    lg = ImageDraw.Draw(img)
    for i in range(420):
        x = rnd.randint(0, w)
        y = rnd.randint(0, h)
        r = rnd.choice([1, 1, 1, 2])
        lg.ellipse([x, y, x + r, y + r], fill=mix(bg, text, rnd.uniform(0.15, 0.7)))
    return vignette(img, 0.55)


def scene_elemental_quadrants(size, p, rnd):
    """Four zones for the four elements, each with its own texture, feathered into the next."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.9), mix(bg, panel, 0.7))
    quads = [(0, 0, w // 2, h // 2, accent), (w // 2, 0, w, h // 2, alt),
             (0, h // 2, w // 2, h, mix(accent, text, 0.4)), (w // 2, h // 2, w, h, mix(alt, bg, 0.4))]
    for (x0, y0, x1, y1, col) in quads:
        mask = Image.new("L", size, 0)
        ImageDraw.Draw(mask).rectangle([x0, y0, x1, y1], fill=255)
        mask = mask.filter(ImageFilter.GaussianBlur(int(w * 0.08)))
        img = Image.composite(Image.new("RGB", size, mix(bg, col, 0.22)), img, mask)
    lg = ImageDraw.Draw(img)
    for i in range(18):
        y = h // 2 + i * int(h * 0.025)
        lg.arc([w * 0.05 - i * 8, y, w * 0.45 + i * 8, y + int(h * 0.08)], 0, 180,
               fill=mix(bg, text, 0.10), width=2)
    for i in range(500):
        lg.point((rnd.randint(0, w // 2), rnd.randint(0, h // 2)),
                 fill=mix(bg, text, rnd.uniform(0.05, 0.18)))
    for i in range(12):
        y = rnd.randint(0, h // 2)
        x0 = rnd.randint(w // 2, w)
        lg.line([(x0, y), (x0 + rnd.randint(int(w * 0.05), int(w * 0.2)), y + rnd.randint(-20, 20))],
                fill=mix(bg, text, 0.12), width=2)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.82), int(h * 0.85)), int(w * 0.3),
                                         mix(alt, text, 0.5), 0.30))
    return vignette(img, 0.3)


def scene_floating_garden(size, p, rnd):
    """Floating plants with glowing stems over paths of light, in an open dark sky."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, alt, 0.22))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.75)), int(w * 0.6), accent, 0.18))
    for i in range(9):
        x = rnd.randint(int(w * 0.05), int(w * 0.95))
        y = rnd.randint(int(h * 0.2), int(h * 0.85))
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        for k in range(rnd.randint(3, 6)):
            ang = rnd.uniform(0, 6.28)
            L = rnd.randint(int(h * 0.04), int(h * 0.12))
            ex, ey = x + math.cos(ang) * L, y + math.sin(ang) * L
            lg.line([(x, y), (ex, ey)], fill=mix(accent, text, 0.3), width=2)
            r = rnd.randint(int(w * 0.008), int(w * 0.02))
            lg.ellipse([ex - r, ey - r, ex + r, ey + r], fill=mix(bg, accent, rnd.uniform(0.4, 0.8)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(0.8)))
    for i in range(3):
        pts = []
        y = h * 0.9
        x = -20
        while x < w + 20:
            x += int(w * 0.05)
            y += rnd.uniform(-h * 0.03, h * 0.03)
            pts.append((x, y))
        layer = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(layer).line(pts, fill=mix(accent, text, 0.5), width=3, joint="curve")
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.006))))
    return vignette(img, 0.45)


def scene_library_shelves(size, p, rnd):
    """A wall of shelves: boards and spines of many colours under one warm lamp."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = Image.new("RGB", size, mix(bg, panel, 0.5))
    lg = ImageDraw.Draw(img)
    rows = 5
    shelf_h = h // rows
    for r in range(rows):
        y0 = r * shelf_h
        lg.rectangle([0, y0 + shelf_h - int(h * 0.02), w, y0 + shelf_h], fill=shade(panel, 0.7))
        x = 0
        while x < w:
            bw = rnd.randint(int(w * 0.008), int(w * 0.022))
            bh = rnd.randint(int(shelf_h * 0.55), int(shelf_h * 0.85))
            col = mix(mix(bg, panel, 0.4), rnd.choice([accent, alt, text]), rnd.uniform(0.2, 0.6))
            lg.rectangle([x, y0 + shelf_h - bh - int(h * 0.02), x + bw, y0 + shelf_h - int(h * 0.02)], fill=col)
            x += bw + rnd.randint(1, 4)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.7), int(h * 0.25)), int(w * 0.45),
                                         mix(accent, text, 0.6), 0.22))
    return vignette(img, 0.5)


def scene_portal_gate(size, p, rnd):
    """A luminous gateway of nested rings standing on a dark horizon."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.8))
    cx, cy = w * 0.5, h * 0.52
    for i in range(9):
        rx = int(w * (0.06 + i * 0.028))
        ry = int(rx * 1.35)
        layer = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(layer).ellipse([cx - rx, cy - ry, cx + rx, cy + ry],
                                      outline=mix(bg, accent if i % 2 == 0 else alt, 0.25 + 0.05 * i),
                                      width=max(2, int(w * 0.004)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.004))))
    img = blend_lighter(img, radial_glow(size, (int(cx), int(cy)), int(w * 0.18), mix(accent, text, 0.7), 0.55))
    ground = Image.new("RGB", size, (0, 0, 0))
    ImageDraw.Draw(ground).rectangle([0, int(h * 0.78), w, h], fill=mix(bg, panel, 0.9))
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rectangle([0, int(h * 0.78), w, h], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(int(h * 0.01)))
    img = Image.composite(ground, img, mask)
    return vignette(img, 0.5)


def scene_blue_haze(size, p, rnd):
    """One colour, one light, almost nothing else: the calm end of the catalogue."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.85), mix(bg, panel, 0.55))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.35)), int(w * 0.8),
                                         mix(panel, text, 0.25), 0.30))
    for i in range(6):
        layer = Image.new("RGB", size, (0, 0, 0))
        y = rnd.randint(0, h)
        hh = rnd.randint(int(h * 0.05), int(h * 0.18))
        ImageDraw.Draw(layer).rectangle([0, y, w, y + hh], fill=mix(bg, accent, rnd.uniform(0.05, 0.14)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(h * 0.03))))
    return vignette(img, 0.3)


def scene_iron_structure(size, p, rnd):
    """Steel members, rivets and cross braces against a hard horizon."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.9), mix(bg, panel, 0.8))
    lg = ImageDraw.Draw(img)
    horizon = int(h * 0.7)
    lg.rectangle([0, horizon, w, h], fill=shade(panel, 0.65))
    for i in range(9):
        x = rnd.randint(-int(w * 0.05), int(w * 0.95))
        bw = rnd.randint(int(w * 0.02), int(w * 0.07))
        top = rnd.randint(-int(h * 0.1), int(h * 0.4))
        lg.rectangle([x, top, x + bw, horizon], fill=mix(panel, alt, rnd.uniform(0.2, 0.5)))
        lg.rectangle([x, top, x + max(2, bw // 6), horizon], fill=mix(panel, text, 0.30))
        for k in range(max(1, int((horizon - top) / (h * 0.05)))):
            yy = top + int(h * 0.03) + k * int(h * 0.05)
            lg.ellipse([x + bw * 0.4, yy, x + bw * 0.4 + 3, yy + 3], fill=mix(panel, text, 0.45))
    for i in range(4):
        x0 = rnd.randint(0, w - int(w * 0.2))
        lg.line([(x0, horizon), (x0 + int(w * 0.2), int(h * 0.2))], fill=mix(panel, alt, 0.4),
                width=max(3, int(w * 0.004)))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.15), int(h * 0.2)), int(w * 0.35), accent, 0.18))
    return vignette(img, 0.45)


def scene_solar_system(size, p, rnd):
    """A luminous sun with orbital bands and planets riding them, each at its own phase."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.6))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.52)), int(w * 0.55),
                                         mix(accent, text, 0.35), 0.35))
    r = int(min(w, h) * 0.10)
    sun = Image.new("RGB", size, (0, 0, 0))
    ImageDraw.Draw(sun).ellipse([w * 0.5 - r, h * 0.52 - r, w * 0.5 + r, h * 0.52 + r],
                                fill=mix(accent, text, 0.55))
    img = blend_lighter(img, sun.filter(ImageFilter.GaussianBlur(int(r * 0.6))))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.52)), int(r * 3.2), accent, 0.5))
    lg = ImageDraw.Draw(img)
    for i in range(5):
        rx = int(w * (0.16 + i * 0.075))
        ry = int(rx * 0.42)
        lg.ellipse([w * 0.5 - rx, h * 0.52 - ry, w * 0.5 + rx, h * 0.52 + ry],
                   outline=mix(bg, alt, 0.35), width=2)
        ang = rnd.uniform(0, 6.28)
        px = w * 0.5 + math.cos(ang) * rx
        py = h * 0.52 + math.sin(ang) * ry
        pr = int(min(w, h) * (0.008 + rnd.uniform(0.004, 0.014)))
        lg.ellipse([px - pr, py - pr, px + pr, py + pr], fill=mix(alt, text, rnd.uniform(0.2, 0.6)))
    return vignette(img, 0.45)


def scene_blackout_void(size, p, rnd):
    """Almost nothing: a black field, one low horizon light, and a few indicator dots."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.6), shade(panel, 0.55))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.92)), int(w * 0.9), panel, 0.22))
    lg = ImageDraw.Draw(img)
    for i in range(26):
        x = rnd.randint(0, w)
        y = rnd.randint(int(h * 0.15), int(h * 0.9))
        r = rnd.choice([1, 2])
        lg.ellipse([x, y, x + r, y + r], fill=mix(bg, accent if rnd.random() < 0.4 else alt, 0.5))
    return vignette(img, 0.6)


def scene_underwater_glass(size, p, rnd):
    """Underwater light: shafts from above, soft caustics, and the sheen of a pane in front."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, accent, 0.22), shade(bg, 0.75))
    for i in range(7):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        x0 = rnd.randint(-int(w * 0.1), w)
        lg.polygon([(x0, 0), (x0 + int(w * 0.09), 0), (x0 + int(w * 0.22), h), (x0 + int(w * 0.02), h)],
                   fill=mix(bg, mix(accent, text, 0.4), rnd.uniform(0.10, 0.24)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.02))))
    lg = ImageDraw.Draw(img)
    for i in range(26):
        cx = rnd.randint(0, w)
        cy = rnd.randint(int(h * 0.2), h)
        rx = rnd.randint(int(w * 0.03), int(w * 0.09))
        lg.arc([cx - rx, cy - rx // 3, cx + rx, cy + rx // 3], 0, 180,
               fill=mix(bg, mix(accent, text, 0.5), rnd.uniform(0.05, 0.14)), width=2)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.7), int(h * 0.15)), int(w * 0.5),
                                         mix(accent, text, 0.5), 0.16))
    return vignette(img, 0.4)


def scene_emberfall(size, p, rnd):
    """Embers rising through a dark scene over a warm glow at the bottom."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.6))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 1.02)), int(w * 0.8), accent, 0.34))
    for i in range(150):
        x = rnd.randint(0, w)
        y = rnd.randint(int(h * 0.1), h)
        r = rnd.randint(1, 4)
        col = mix(accent, text, rnd.uniform(0.0, 0.7))
        layer = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(layer).ellipse([x, y, x + r, y + r], fill=col)
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(2)))
    return vignette(img, 0.5)


def scene_aurora_mountain(size, p, rnd):
    """Aurora curtains over a dark ridge line."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.5))
    for i in range(7):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        col = mix(bg, accent if i % 2 == 0 else alt, rnd.uniform(0.18, 0.4))
        base = h * rnd.uniform(0.1, 0.45)
        pts = [(k, base + math.sin(k / w * 6.283 * rnd.uniform(0.7, 1.8) + i) * h * 0.06)
               for k in range(0, w + 1, max(6, w // 80))]
        band = pts + [(x, y + h * rnd.uniform(0.10, 0.22)) for x, y in reversed(pts)]
        lg.polygon(band, fill=col)
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.012))))
    ridge = [(x, h * 0.74 + rnd.randint(-int(h * 0.05), int(h * 0.03)))
             for x in range(-40, w + 80, int(w / 12))]
    for i in range(len(ridge) - 1):
        x1, y1 = ridge[i]
        x2, y2 = ridge[i + 1]
        ImageDraw.Draw(img).polygon([(x1, y1), ((x1 + x2) // 2, min(y1, y2) - rnd.randint(0, int(h * 0.08))),
                                     (x2, y2), (x2, h), (x1, h)], fill=shade(bg, 0.55))
    return vignette(img, 0.45)


def scene_gothic_cathedral(size, p, rnd):
    """Pointed arches in rows, crimson light falling from above between the columns."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.55))
    lg = ImageDraw.Draw(img)
    n = 5
    for i in range(n):
        x = int(w * (0.06 + i * 0.19))
        aw = int(w * 0.12)
        top = int(h * 0.16)
        lg.polygon([(x, h), (x, top + aw), (x + aw // 2, top), (x + aw, top + aw), (x + aw, h)],
                   fill=mix(bg, panel, 0.85), outline=mix(panel, alt, 0.5))
        lg.line([(x + aw // 2, top), (x + aw // 2, h)], fill=mix(bg, accent, 0.25), width=2)
    for i in range(4):
        x = int(w * (0.15 + i * 0.19))
        lg.rectangle([x, int(h * 0.16), x + max(4, int(w * 0.012)), h], fill=mix(panel, alt, 0.35))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.02)), int(w * 0.55), accent, 0.30))
    return vignette(img, 0.55)


def scene_floating_islands(size, p, rnd):
    """Islands hanging in a pastel sky, each with a waterfall that fades into the clouds."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.4), mix(bg, alt, 0.35))
    for i in range(6):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        cw = rnd.randint(int(w * 0.25), int(w * 0.55))
        ch = rnd.randint(int(h * 0.1), int(h * 0.2))
        x = rnd.randint(-cw // 3, w - cw // 2)
        y = rnd.randint(int(h * 0.1), int(h * 0.6))
        lg.ellipse([x, y, x + cw, y + ch], fill=mix(bg, text, rnd.uniform(0.25, 0.5)))
        layer = layer.filter(ImageFilter.GaussianBlur(int(w * 0.02)))
        img = blend_lighter(img, layer)
    for i in range(5):
        cx = rnd.randint(int(w * 0.1), int(w * 0.9))
        cy = rnd.randint(int(h * 0.2), int(h * 0.7))
        rw = rnd.randint(int(w * 0.05), int(w * 0.12))
        rock = mix(bg, accent, 0.35)
        ImageDraw.Draw(img).polygon([(cx - rw, cy), (cx + rw, cy),
                                     (cx + rw // 3, cy + int(rw * 1.1)), (cx - rw // 2, cy + int(rw * 0.8))],
                                    fill=shade(rock, 0.7))
        ImageDraw.Draw(img).ellipse([cx - rw, cy - rw // 3, cx + rw, cy + rw // 3], fill=mix(rock, text, 0.25))
        # a waterfall, not a leg: a tapered translucent sheet that fades as it falls
        wf = Image.new("RGB", size, (0, 0, 0))
        wg = ImageDraw.Draw(wf)
        wx = cx + rnd.randint(-rw // 2, rw // 2)
        top_w = max(4, rw // 5)
        fall = rw * rnd.uniform(1.2, 2.2)
        wg.polygon([(wx - top_w, cy + rw // 6), (wx + top_w, cy + rw // 6),
                    (wx + top_w // 2, cy + fall), (wx - top_w // 2, cy + fall)],
                   fill=mix(bg, text, 0.28))
        img = blend_lighter(img, wf.filter(ImageFilter.GaussianBlur(int(rw * 0.09))))
    return vignette(img, 0.3)


def scene_solar_flare(size, p, rnd):
    """Solar flares: hot arcs and streaks thrown off a bright edge."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.5))
    cx, cy = int(w * 0.25), int(h * 0.75)
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(w * 0.5), mix(accent, text, 0.4), 0.5))
    for i in range(9):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        r = int(w * rnd.uniform(0.12, 0.45))
        a0 = rnd.uniform(200, 300)
        lg.arc([cx - r, cy - r, cx + r, cy + r], a0, a0 + rnd.uniform(20, 70),
               fill=mix(accent, text, rnd.uniform(0.2, 0.7)), width=max(3, int(w * 0.004)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.006))))
    lg = ImageDraw.Draw(img)
    for i in range(14):
        y = rnd.randint(0, h)
        lg.line([(0, y), (rnd.randint(int(w * 0.3), w), y + rnd.randint(-30, 30))],
                fill=mix(bg, alt, rnd.uniform(0.08, 0.25)), width=rnd.choice([1, 2, 3]))
    return vignette(img, 0.45)


def scene_ancient_future(size, p, rnd):
    """A stepped stone structure with circuit lines cut into it in electric blue."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.5), shade(bg, 0.8))
    lg = ImageDraw.Draw(img)
    steps = 7
    base_y = int(h * 0.86)
    for i in range(steps):
        sw = int(w * (0.34 - i * 0.035))
        sh = int(h * 0.055)
        y = base_y - i * sh
        lg.rectangle([w // 2 - sw, y - sh, w // 2 + sw, y], fill=mix(panel, accent, 0.18 + i * 0.02))
    for i in range(22):
        y = rnd.randint(int(h * 0.35), int(h * 0.9))
        x0 = rnd.randint(0, int(w * 0.8))
        pts = [(x0, y), (x0 + int(w * 0.06), y)]
        if rnd.random() < 0.5:
            pts.append((pts[-1][0], y + rnd.randint(-40, 40)))
        ImageDraw.Draw(img).line(pts, fill=mix(bg, alt, 0.55), width=2)
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.45)), int(w * 0.4), accent, 0.18))
    return vignette(img, 0.45)


def scene_dimension_portals(size, p, rnd):
    """Nested rectangular portals in perspective, each edge lit."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.75), mix(bg, panel, 0.5))
    cx, cy = w * 0.5, h * 0.5
    for i in range(10):
        f = 1 - i * 0.075
        pw = int(w * 0.42 * f)
        ph = int(h * 0.62 * f)
        off = int(i * w * 0.012)
        layer = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(layer).rectangle([cx - pw + off, cy - ph + off, cx + pw + off, cy + ph + off],
                                        outline=mix(bg, accent if i % 2 == 0 else alt, 0.35 + i * 0.04),
                                        width=max(2, int(w * 0.003)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.003))))
    img = blend_lighter(img, radial_glow(size, (int(cx), int(cy)), int(w * 0.22), mix(accent, alt, 0.5), 0.30))
    return vignette(img, 0.5)


def scene_eternal_nexus(size, p, rnd):
    """A nebula field seen through a grid of glass panes."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.6))
    for i in range(8):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        cw = rnd.randint(int(w * 0.2), int(w * 0.6))
        ch = rnd.randint(int(h * 0.15), int(h * 0.5))
        x = rnd.randint(-cw // 2, w - cw // 2)
        y = rnd.randint(-ch // 2, h - ch // 2)
        lg.ellipse([x, y, x + cw, y + ch], fill=mix(bg, accent if rnd.random() < 0.5 else alt,
                                                    rnd.uniform(0.06, 0.18)))
        img = blend_lighter(img, layer.filter(ImageFilter.GaussianBlur(int(w * 0.04))))
    lg = ImageDraw.Draw(img)
    cols, rows = 4, 3
    for c in range(1, cols):
        x = int(w * c / cols)
        lg.line([(x, 0), (x, h)], fill=mix(bg, text, 0.10), width=2)
    for r in range(1, rows):
        y = int(h * r / rows)
        lg.line([(0, y), (w, y)], fill=mix(bg, text, 0.10), width=2)
    for i in range(160):
        x, y = rnd.randint(0, w), rnd.randint(0, h)
        lg.point((x, y), fill=mix(bg, text, rnd.uniform(0.2, 0.7)))
    return vignette(img, 0.45)


def scene_vertical_city(size, p, rnd):
    """Towers in layers with elevated transit lines between them, fading with distance."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.45), shade(bg, 0.75))
    for depth in range(3):
        layer = Image.new("RGB", size, (0, 0, 0))
        lg = ImageDraw.Draw(layer)
        far = 0.35 + depth * 0.25
        x = -int(w * 0.05)
        while x < w:
            bw = rnd.randint(int(w * 0.03), int(w * 0.09))
            bh = rnd.randint(int(h * (0.25 + depth * 0.18)), int(h * (0.55 + depth * 0.2)))
            top = h - bh
            col = mix(mix(bg, panel, 0.5), accent if rnd.random() < 0.3 else alt, far * 0.45)
            lg.rectangle([x, top, x + bw, h], fill=col)
            for k in range(int(bh / (h * 0.045))):
                if rnd.random() < 0.5:
                    wy = top + int(h * 0.02) + k * int(h * 0.045)
                    lg.rectangle([x + bw * 0.2, wy, x + bw * 0.8, wy + max(2, int(h * 0.008))],
                                 fill=mix(col, text, 0.35))
            x += bw + rnd.randint(int(w * 0.005), int(w * 0.02))
        img = blend_lighter(img, layer)
        # elevated transit line
        y = int(h * (0.72 - depth * 0.14))
        tl = Image.new("RGB", size, (0, 0, 0))
        ImageDraw.Draw(tl).line([(0, y), (w, y - int(h * 0.02))], fill=mix(bg, accent, 0.45),
                                width=max(2, int(h * 0.004)))
        img = blend_lighter(img, tl.filter(ImageFilter.GaussianBlur(1.5)))
    return vignette(img, 0.45)


def scene_brutalist_forms(size, p, rnd):
    """Concrete masses and long shadows: big rectangles, one slanted plane, no decoration."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.35), shade(bg, 0.85))
    lg = ImageDraw.Draw(img)
    lg.polygon([(0, int(h * 0.55)), (w, int(h * 0.42)), (w, h), (0, h)], fill=shade(panel, 0.8))
    for i in range(5):
        bw = rnd.randint(int(w * 0.12), int(w * 0.34))
        bh = rnd.randint(int(h * 0.3), int(h * 0.7))
        x = rnd.randint(-int(w * 0.05), w - int(bw * 0.6))
        y = h - bh
        face = mix(panel, alt, rnd.uniform(0.15, 0.35))
        lg.rectangle([x, y, x + bw, h], fill=face)
        lg.polygon([(x + bw, y), (x + bw + int(bw * 0.25), y - int(bh * 0.12)),
                    (x + bw + int(bw * 0.25), h), (x + bw, h)], fill=shade(face, 0.62))
        lg.polygon([(x, y), (x + bw, y), (x + bw + int(bw * 0.25), y - int(bh * 0.12)),
                    (x + int(bw * 0.25), y - int(bh * 0.12))], fill=mix(face, text, 0.18))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.2), int(h * 0.1)), int(w * 0.5), text, 0.10))
    return vignette(img, 0.35)


def scene_coastal_city(size, p, rnd):
    """A waterfront: buildings along a harbour, light on the water, a low horizon."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, accent, 0.35), mix(bg, panel, 0.6))
    water = int(h * 0.62)
    lg = ImageDraw.Draw(img)
    lg.rectangle([0, water, w, h], fill=mix(panel, accent, 0.28))
    x = 0
    while x < w:
        bw = rnd.randint(int(w * 0.04), int(w * 0.1))
        bh = rnd.randint(int(h * 0.12), int(h * 0.3))
        col = mix(mix(bg, panel, 0.5), alt, rnd.uniform(0.2, 0.5))
        lg.rectangle([x, water - bh, x + bw, water], fill=col)
        for k in range(rnd.randint(2, 6)):
            wx = x + rnd.randint(2, max(3, bw - 6))
            wy = water - bh + rnd.randint(4, max(5, bh - 6))
            lg.rectangle([wx, wy, wx + max(2, bw // 8), wy + max(2, bh // 14)],
                         fill=mix(col, text, rnd.uniform(0.2, 0.6)))
        x += bw + rnd.randint(1, int(w * 0.01))
    for i in range(40):
        y = water + rnd.randint(0, h - water)
        x0 = rnd.randint(0, w)
        lg.line([(x0, y), (x0 + rnd.randint(int(w * 0.02), int(w * 0.08)), y)],
                fill=mix(panel, text, rnd.uniform(0.1, 0.3)), width=rnd.choice([1, 2]))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.75), int(h * 0.15)), int(w * 0.4), text, 0.18))
    return vignette(img, 0.3)


def scene_quantum_lab(size, p, rnd):
    """A dark instrument bay: fine grids, concentric detector rings, particle tracks."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.8), mix(bg, panel, 0.5))
    lg = ImageDraw.Draw(img)
    step = int(w * 0.03)
    for x in range(0, w, step):
        lg.line([(x, 0), (x, h)], fill=mix(bg, panel, 0.75), width=1)
    for y in range(0, h, step):
        lg.line([(0, y), (w, y)], fill=mix(bg, panel, 0.75), width=1)
    cx, cy = int(w * 0.34), int(h * 0.44)
    for i in range(4):
        r = int(min(w, h) * (0.08 + i * 0.05))
        lg.ellipse([cx - r, cy - r, cx + r, cy + r], outline=mix(bg, accent if i % 2 else alt, 0.35),
                   width=max(1, int(w * 0.0015)))
    for i in range(60):
        x, y = cx, cy
        pts = [(x, y)]
        for k in range(rnd.randint(4, 10)):
            x += rnd.randint(-int(w * 0.04), int(w * 0.04))
            y += rnd.randint(-int(h * 0.05), int(h * 0.05))
            pts.append((x, y))
        lg.line(pts, fill=mix(bg, text, rnd.uniform(0.08, 0.3)), width=1)
    for i in range(5):
        bx = rnd.randint(0, w)
        by = rnd.randint(0, h)
        img = blend_lighter(img, radial_glow(size, (bx, by), int(w * 0.05), alt, 0.30))
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(w * 0.16), accent, 0.25))
    return vignette(img, 0.5)


def scene_observatory_dome(size, p, rnd):
    """Deep sky through an open dome: stars, one bright object, the dome's rim in silhouette."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.6))
    lg = ImageDraw.Draw(img)
    for i in range(320):
        x, y = rnd.randint(0, w), rnd.randint(0, int(h * 0.85))
        r = rnd.choice([1, 1, 2])
        lg.ellipse([x, y, x + r, y + r], fill=mix(bg, text, rnd.uniform(0.2, 0.9)))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.68), int(h * 0.3)), int(w * 0.22), accent, 0.35))
    rim = Image.new("RGB", size, (0, 0, 0))
    rg = ImageDraw.Draw(rim)
    rg.arc([-int(w * 0.2), int(h * 0.55), int(w * 1.2), int(h * 1.8)], 180, 360,
           fill=mix(bg, alt, 0.5), width=max(3, int(w * 0.006)))
    rg.rectangle([0, int(h * 0.9), w, h], fill=shade(bg, 0.6))
    img = blend_lighter(img, rim)
    return vignette(img, 0.55)


def scene_molecular_lattice(size, p, rnd):
    """A molecular model at depth: nodes joined by bonds, nearer ones larger and brighter."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.85), mix(bg, panel, 0.6))
    nodes = []
    for i in range(46):
        depth = rnd.random()
        x = rnd.randint(int(w * 0.05), int(w * 0.95))
        y = rnd.randint(int(h * 0.08), int(h * 0.92))
        r = int(min(w, h) * (0.006 + depth * 0.022))
        nodes.append((x, y, r, depth))
    lg = ImageDraw.Draw(img)
    for i, (x1, y1, r1, d1) in enumerate(nodes):
        for x2, y2, r2, d2 in nodes[i + 1:]:
            if (x1 - x2) ** 2 + (y1 - y2) ** 2 < (w * 0.16) ** 2:
                lg.line([(x1, y1), (x2, y2)], fill=mix(bg, alt, 0.18 + 0.2 * min(d1, d2)), width=2)
    for x, y, r, depth in nodes:
        lg.ellipse([x - r, y - r, x + r, y + r],
                   fill=mix(panel, accent if depth > 0.5 else text, 0.25 + depth * 0.5))
    img = blend_lighter(img, radial_glow(size, (int(w * 0.5), int(h * 0.5)), int(w * 0.4), accent, 0.12))
    return vignette(img, 0.4)


def scene_cockpit_instruments(size, p, rnd):
    """An instrument panel: a horizon band above, gauges and strips along the bottom."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.5), shade(bg, 0.8))
    lg = ImageDraw.Draw(img)
    horizon = int(h * 0.42)
    lg.rectangle([0, horizon, w, horizon + int(h * 0.02)], fill=mix(panel, alt, 0.35))
    lg.rectangle([0, horizon + int(h * 0.02), w, int(h * 0.62)], fill=shade(panel, 0.75))
    lg.rectangle([0, int(h * 0.62), w, h], fill=shade(panel, 0.5))
    for i in range(7):
        cx = int(w * (0.08 + i * 0.14))
        cy = int(h * 0.8)
        r = int(min(w, h) * 0.045)
        lg.ellipse([cx - r, cy - r, cx + r, cy + r], outline=mix(panel, alt, 0.5), width=2)
        lg.arc([cx - r, cy - r, cx + r, cy + r], 140, 400, fill=mix(panel, accent, 0.7), width=3)
        lg.line([(cx, cy), (cx + r * 0.6, cy - r * 0.5)], fill=mix(panel, text, 0.6), width=2)
    for i in range(14):
        x = int(w * (0.03 + i * 0.07))
        lg.rectangle([x, int(h * 0.66), x + int(w * 0.03), int(h * 0.69)],
                     fill=mix(panel, accent if i % 3 == 0 else alt, 0.4))
    return vignette(img, 0.45)


def scene_railway_platform(size, p, rnd):
    """Platform perspective: tracks converging to a vanishing point, canopy lights, a board."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, mix(bg, panel, 0.5), shade(bg, 0.8))
    lg = ImageDraw.Draw(img)
    vx, vy = int(w * 0.58), int(h * 0.42)
    for i in range(9):
        x0 = int(w * (-0.2 + i * 0.18))
        lg.line([(x0, h), (vx, vy)], fill=mix(bg, alt, 0.28), width=max(2, int(w * 0.003)))
    for i in range(16):
        t = i / 16.0
        y = int(h - (h - vy) * (t ** 1.6))
        lg.line([(0, y), (w, y)], fill=mix(bg, panel, 0.85), width=1)
    lg.rectangle([int(w * 0.6), int(h * 0.12), int(w * 0.94), int(h * 0.26)], fill=shade(panel, 0.6))
    for r in range(3):
        for c in range(6):
            lg.rectangle([int(w * 0.62) + c * int(w * 0.05), int(h * 0.145) + r * int(h * 0.035),
                          int(w * 0.62) + c * int(w * 0.05) + int(w * 0.03), int(h * 0.145) + r * int(h * 0.035) + 6],
                         fill=mix(panel, accent if (r + c) % 3 == 0 else text, 0.45))
    img = blend_lighter(img, radial_glow(size, (vx, vy), int(w * 0.3), accent, 0.22))
    return vignette(img, 0.5)


def scene_engine_mechanism(size, p, rnd):
    """Machined metal: a big rotor, bolt circle, rods and a brushed surface."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(panel, 0.8), shade(bg, 0.75))
    lg = ImageDraw.Draw(img)
    cx, cy = int(w * 0.42), int(h * 0.55)
    for i, r in enumerate((0.20, 0.15, 0.09)):
        rr = int(min(w, h) * r)
        lg.ellipse([cx - rr, cy - rr, cx + rr, cy + rr],
                   fill=mix(panel, alt, 0.10 + i * 0.08), outline=mix(panel, text, 0.25), width=2)
    bolts = 12
    rr = int(min(w, h) * 0.24)
    for i in range(bolts):
        a = 6.283 * i / bolts
        bx, by = cx + math.cos(a) * rr, cy + math.sin(a) * rr
        lg.ellipse([bx - 5, by - 5, bx + 5, by + 5], fill=mix(panel, text, 0.35))
    for i in range(5):
        x = int(w * (0.68 + i * 0.06))
        lg.rectangle([x, int(h * 0.2), x + int(w * 0.03), h], fill=mix(panel, alt, 0.2 + i * 0.05))
    img = blend_lighter(img, radial_glow(size, (cx, cy), int(w * 0.35), accent, 0.12))
    return vignette(img, 0.5)


def scene_boreal_sky(size, p, rnd):
    """Aurora over still water: the curtains doubled by their own reflection."""
    w, h = size
    bg, panel, accent, alt, text = p
    img = vertical_gradient(size, shade(bg, 0.7), mix(bg, panel, 0.45))
    sky = Image.new("RGB", size, (0, 0, 0))
    lg = ImageDraw.Draw(sky)
    for i in range(6):
        base = h * rnd.uniform(0.08, 0.32)
        col = mix(bg, accent if i % 2 == 0 else alt, rnd.uniform(0.2, 0.42))
        pts = [(k, base + math.sin(k / w * 6.283 * rnd.uniform(0.6, 1.5) + i) * h * 0.05)
               for k in range(0, w + 1, max(6, w // 80))]
        band = pts + [(x, y + h * rnd.uniform(0.08, 0.18)) for x, y in reversed(pts)]
        lg.polygon(band, fill=col)
    sky = sky.filter(ImageFilter.GaussianBlur(int(w * 0.010)))
    img = blend_lighter(img, sky)
    water = int(h * 0.62)
    ImageDraw.Draw(img).rectangle([0, water, w, h], fill=mix(bg, panel, 0.5))
    refl = sky.transpose(Image.FLIP_TOP_BOTTOM).crop((0, h - (h - water), w, h))
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rectangle([0, water, w, h], fill=90)
    img = Image.composite(Image.blend(img, refl.resize(size), 0.35), img, mask.filter(ImageFilter.GaussianBlur(8)))
    return vignette(img, 0.4)


SCENES = {
    "MOLECULAR_LATTICE": scene_molecular_lattice,
    "COCKPIT_INSTRUMENTS": scene_cockpit_instruments,
    "RAILWAY_PLATFORM": scene_railway_platform,
    "ENGINE_MECHANISM": scene_engine_mechanism,
    "BOREAL_SKY": scene_boreal_sky,
    "VERTICAL_CITY": scene_vertical_city,
    "BRUTALIST_FORMS": scene_brutalist_forms,
    "COASTAL_CITY": scene_coastal_city,
    "QUANTUM_LAB": scene_quantum_lab,
    "OBSERVATORY_DOME": scene_observatory_dome,
    "BLACKOUT_VOID": scene_blackout_void,
    "UNDERWATER_GLASS": scene_underwater_glass,
    "EMBERFALL": scene_emberfall,
    "AURORA_MOUNTAIN": scene_aurora_mountain,
    "GOTHIC_CATHEDRAL": scene_gothic_cathedral,
    "FLOATING_ISLANDS": scene_floating_islands,
    "SOLAR_FLARE": scene_solar_flare,
    "ANCIENT_FUTURE": scene_ancient_future,
    "DIMENSION_PORTALS": scene_dimension_portals,
    "ETERNAL_NEXUS": scene_eternal_nexus,
    "SOLAR_SYSTEM": scene_solar_system,
    "SIGNATURE_X": scene_signature_x,
    "DARK_MATTER": scene_dark_matter,
    "ELEMENTAL_QUADRANTS": scene_elemental_quadrants,
    "FLOATING_GARDEN": scene_floating_garden,
    "LIBRARY_SHELVES": scene_library_shelves,
    "PORTAL_GATE": scene_portal_gate,
    "BLUE_HAZE": scene_blue_haze,
    "IRON_STRUCTURE": scene_iron_structure,
    "GRADIENT_ZONES": scene_gradient_zones,
    "MARBLE_VEINS": scene_marble_veins,
    "SPECTRUM_WAVE": scene_spectrum_wave,
    "LOW_POLY": scene_low_poly,
    "OPTICAL_ART": scene_optical_art,
    "MORPH_CLOUDS": scene_morph_clouds,
    "MONOLITH_BLOCKS": scene_monolith_blocks,
    "FLOATING_GEOMETRY": scene_floating_geometry,
    "PIXEL_FUSION": scene_pixel_fusion,
    "SPECTRUM_PANELS": scene_spectrum_panels,
    "CITY_SKYLINE": scene_city_skyline,
    "CITY_NEON_DENSE": scene_city_neon_dense,
    "CITY_RAIN_REFLECT": scene_city_rain_reflect,
    "CITY_ALLEY": scene_city_alley,
    "CITY_BOULEVARD": scene_city_boulevard,
    "CITY_UNDERGROUND": scene_city_underground,
    "SPACE_STARFIELD": scene_space_starfield,
    "SPACE_ORBIT": scene_space_orbit,
    "SPACE_BLACKHOLE": scene_space_blackhole,
    "SPACE_NEBULA": scene_space_nebula,
    "SPACE_TUNNEL": scene_space_tunnel,
    "SPACE_ECLIPSE": scene_space_eclipse,
    "LAB_REACTOR": scene_lab_reactor,
    "NETWORK_NODES": scene_network_nodes,
    "GEOMETRIC_PANELS": scene_geometric_panels,
    "GEOMETRIC_RINGS": scene_geometric_rings,
    "GEOMETRIC_LINES": scene_geometric_lines,
    "GEOMETRIC_SOFT": scene_geometric_soft,
    "ARCHITECTURE_CONCRETE": scene_architecture_concrete,
    "ARCHITECTURE_GLASS": scene_architecture_glass,
    "METAL_BRUSHED": scene_metal_brushed,
    "SPEED_LINES": scene_speed_lines,
    "CIRCUIT_TRACES": scene_circuit_traces,
    "GLITCH_BANDS": scene_glitch_bands,
    "GRID_FLOOR": scene_grid_floor,
    "ARENA_STAGE": scene_arena_stage,
    "PIXEL_ART": scene_pixel_art,
    "CRYSTAL": scene_crystal,
    "MINIMAL_HORIZON": scene_minimal_horizon,
    "MINIMAL_PLAIN": scene_minimal_plain,
    "WOOD_INTERIOR": scene_wood_interior,
    "CLOUD_SKY": scene_cloud_sky,
    "SOFT_SHAPES": scene_soft_shapes,
    "GLASS_LAYERS": scene_glass_layers,
    "GLASS_PRISM": scene_glass_prism,
    "GLASS_AURORA": scene_glass_aurora,
    "PAPER_DESK": scene_paper_desk,
    "STUDIO_DARK": scene_studio_dark,
    "SCHEMATIC": scene_schematic,
    "TELEMETRY_WALL": scene_telemetry_wall,
    "SAKURA_DUSK": scene_sakura_dusk,
    "MOONLIT_LAND": scene_moonlit_land,
    "ANIME_CASTLE": scene_anime_castle,
    "MANGA_PANELS": scene_manga_panels,
    "SEASIDE_DAY": scene_seaside_day,
    "INFERNO_HEAT": scene_inferno_heat,
    "IDOL_STAGE": scene_idol_stage,
    "DIAGNOSTIC_WALL": scene_diagnostic_wall,
    "REACTOR_VAULT": scene_reactor_vault,
    "FOREST_WHISPER": scene_forest_whisper,
    "OCEAN_DEPTH": scene_ocean_depth,
    "MOUNTAIN_DAWN": scene_mountain_dawn,
    "DESERT_MIRAGE": scene_desert_mirage,
    "ARCTIC_SILENCE": scene_arctic_silence,
    "TROPICAL_ESCAPE": scene_tropical_escape,
    "RAINFOREST_LIFE": scene_rainforest_life,
    "AUTUMN_LEAVES": scene_autumn_leaves,
    "WINTER_CABIN": scene_winter_cabin,
    "SAKURA_GARDEN": scene_sakura_garden,
}


def main():
    import importlib.util
    size = (2560, 1440)
    only = None
    args = sys.argv[1:]
    for i, a in enumerate(args):
        if a == "--size":
            w, h = args[i + 1].split("x")
            size = (int(w), int(h))
        if a == "--only":
            only = {int(x) for x in args[i + 1].split(",")}
    spec = importlib.util.spec_from_file_location(
        "theme_design", os.path.join(ROOT, "tools", "theme-design.py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    os.makedirs(OUT, exist_ok=True)
    made = []
    for n, d in sorted(mod.DESIGN.items()):
        if only and n not in only:
            continue
        scene = d["scene"]
        fn = SCENES.get(scene)
        if fn is None:
            print("no scene generator for %s (theme %02d)" % (scene, n))
            continue
        palette = [hex2rgb(c) for c in d["palette"]]
        rnd = random.Random(d["seed"] * 7919 + n)
        img = fn(size, palette, rnd)
        path = os.path.join(OUT, "%02d.jpg" % n)
        img.save(path, "JPEG", quality=88, optimize=True)
        made.append((n, scene, os.path.getsize(path)))
    for n, scene, b in made:
        print("%02d  %-22s %8d bytes" % (n, scene, b))


if __name__ == "__main__":
    main()
