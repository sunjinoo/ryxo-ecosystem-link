#!/usr/bin/env python3
"""The wallpapers the 19 deep desktop themes were missing.

276-283 and 290-300 draw their own scene live in the desktop layer, so no /backgrounds/<key>.jpg was ever generated for
them and a capture of one of them sat on whatever wallpaper the theme before had left. These are those themes' own
backgrounds, in the same slot as the other 281, made from each theme's own name, palette and mood.

Two rules they are built to:
- they are the theme's wallpaper, not a picture of a working desktop: no windows, no dock, no widgets, no fake icons;
- the layer paints its scene over the top, so each one is atmospheric and calm where the scene and the widget cards sit,
  with its detail towards the edges.

Usage: tools/gen-deep-wallpapers.py [out-dir]
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1920, 1080
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "app", "resources", "backgrounds")


def rgb(hexcode):
    h = hexcode.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32) / 255.0


def canvas(bg, panel, tilt=0.0):
    """A base field: bg at the edges, panel towards the middle, with an optional diagonal tilt."""
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    u = xx / (W - 1)
    v = yy / (H - 1)
    if tilt:
        u = np.clip(u + (v - 0.5) * tilt, 0, 1)
    d = np.sqrt(((u - 0.5) * 1.15) ** 2 + ((v - 0.45) * 1.0) ** 2) / 0.75
    d = np.clip(d, 0, 1)[..., None]
    return rgb(bg) * (0.55 + 0.45 * d) + rgb(panel) * (1 - d) * 0.85


def glow(img, cx, cy, rx, ry, color, strength=1.0, power=2.0):
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt((((xx / W) - cx) / max(rx, 1e-4)) ** 2 + (((yy / H) - cy) / max(ry, 1e-4)) ** 2)
    m = np.clip(1.0 - d, 0, 1) ** power * strength
    return img + rgb(color)[None, None, :] * m[..., None]


def value_noise(scale, seed, octaves=4, persistence=0.55):
    rng = np.random.default_rng(seed)
    total = np.zeros((H, W), dtype=np.float32)
    amp = 1.0
    norm = 0.0
    s = scale
    for _ in range(octaves):
        gh, gw = max(2, int(H / s)), max(2, int(W / s))
        g = rng.random((gh, gw)).astype(np.float32)
        layer = np.asarray(Image.fromarray((g * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC),
                           dtype=np.float32) / 255.0
        total += layer * amp
        norm += amp
        amp *= persistence
        s = max(2, s / 2)
    return total / norm


def soft(img, radius):
    arr = np.clip(img, 0, 1)
    im = Image.fromarray((arr * 255).astype(np.uint8))
    im = im.filter(ImageFilter.GaussianBlur(radius))
    return np.asarray(im, dtype=np.float32) / 255.0


def overlay(img, layer, strength=1.0):
    return np.clip(img * (1 - strength) + layer * strength, 0, 1)


def add(img, color, mask, strength=1.0):
    return img + rgb(color)[None, None, :] * (mask[..., None] * strength)


def draw_layer(fn):
    """Runs fn(draw) on a transparent RGBA layer and returns it as a float RGB mask-lightened array plus alpha."""
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    fn(ImageDraw.Draw(im))
    a = np.asarray(im, dtype=np.float32) / 255.0
    return a[..., :3], a[..., 3]


def compose_alpha(img, layer_rgb, alpha, strength=1.0):
    return img * (1 - (alpha[..., None] * strength)) + layer_rgb * (alpha[..., None] * strength)


def vignette(img, amount=0.45):
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt(((xx / W - 0.5) * 2) ** 2 + ((yy / H - 0.5) * 2) ** 2) / 1.41
    return img * (1 - amount * np.clip(d, 0, 1) ** 2)[..., None]


def grain(img, seed, amount=0.012):
    rng = np.random.default_rng(seed)
    n = rng.normal(0, amount, (H, W, 1)).astype(np.float32)
    return np.clip(img + n, 0, 1)


def save(img, key):
    arr = np.clip(img, 0, 1)
    arr = (arr ** (1 / 1.04) * 255).astype(np.uint8)
    path = os.path.join(OUT, f"{key}.jpg")
    Image.fromarray(arr).save(path, quality=88, optimize=True, progressive=True)
    return path


# ------------------------------------------------------------------ the nineteen

def t276():  # Aurora Drift - curtains over a dark ridge
    img = canvas("#060B18", "#0C1730", 0.10)
    n = value_noise(220, 276, 5)
    yy = np.mgrid[0:H, 0:W][0] / H
    for cx, col, k in ((0.30, "#4ADE80", 0.55), (0.55, "#22D3EE", 0.5), (0.78, "#7C6CFF", 0.35)):
        wave = 0.34 + 0.10 * np.sin(yy * 9 + cx * 11) + 0.06 * n
        curtain = np.clip(1 - np.abs(np.mgrid[0:H, 0:W][1] / W - (cx + 0.05 * np.sin(yy * 6))) / 0.16, 0, 1) ** 2
        img = add(img, col, curtain * np.clip((0.85 - yy) * 1.6, 0, 1) * (0.55 + 0.45 * wave), k)
    ridge, a = draw_layer(lambda d: d.polygon([(0, H), (0, 700), (260, 640), (520, 700), (760, 655), (1010, 720),
                                               (1280, 660), (1560, 715), (1780, 665), (W, 700), (W, H)], fill=(8, 12, 22, 255)))
    img = compose_alpha(img, ridge, a, 0.92)
    img = add(img, "#9BE7C4", np.clip(value_noise(90, 7, 3) - 0.62, 0, 1) * 0.5, 0.35)
    return vignette(img, 0.5)


def t277():  # Starfield Warp - streaks falling into a vanishing point
    img = canvas("#03040C", "#0A0F26")
    img = glow(img, 0.5, 0.46, 0.5, 0.6, "#26306B", 0.55)
    rng = np.random.default_rng(277)
    def streaks(d):
        for _ in range(420):
            ang = rng.uniform(0, 2 * math.pi)
            r0 = rng.uniform(0.02, 0.30) ** 0.6
            r1 = r0 + rng.uniform(0.05, 0.55) * (0.35 + r0)
            x0, y0 = 0.5 + math.cos(ang) * r0 * 0.85, 0.46 + math.sin(ang) * r0
            x1, y1 = 0.5 + math.cos(ang) * r1 * 0.85, 0.46 + math.sin(ang) * r1
            w = max(1, int(rng.integers(1, 3)))
            a = int(30 + 170 * min(1.0, r1))
            d.line([(x0 * W, y0 * H), (x1 * W, y1 * H)], fill=(210, 220, 255, a), width=w)
    layer, a = draw_layer(streaks)
    img = compose_alpha(img, layer, a, 0.9)
    img = glow(img, 0.5, 0.46, 0.10, 0.14, "#A5B4FC", 0.7)
    img = glow(img, 0.5, 0.46, 0.035, 0.05, "#FFFFFF", 0.9)
    img = add(img, "#F472B6", np.clip(value_noise(140, 11, 3) - 0.66, 0, 1) * 0.35, 0.5)
    return vignette(img, 0.55)


def t278():  # Rainlit Alley - a wet street between lit buildings
    img = canvas("#07030F", "#150A24")
    img = glow(img, 0.5, 0.18, 0.55, 0.22, "#2A1147", 0.5)
    def city(d):
        rng = np.random.default_rng(2781)
        # two ranks of buildings, the far one darker and shorter
        for rank, (col, top, width) in enumerate((((18, 12, 30, 255), 0.30, 150), ((11, 7, 20, 255), 0.20, 190))):
            x = -60
            while x < W + 60:
                w = int(rng.integers(width, width + 120))
                h = int(H * (top + rng.uniform(-0.10, 0.16)))
                d.rectangle([x, h, x + w, H * 0.78], fill=col)
                for wy in range(h + 26, int(H * 0.76), 42):
                    for wx in range(x + 18, x + w - 20, 34):
                        if rng.random() < 0.42:
                            warm = rng.random() < 0.5
                            c = (240, 171, 252, int(rng.uniform(60, 150))) if warm else (56, 189, 248, int(rng.uniform(50, 130)))
                            d.rectangle([wx, wy, wx + 12, wy + 18], fill=c)
                x += w + int(rng.integers(8, 26))
        # the street itself
        d.rectangle([0, int(H * 0.78), W, H], fill=(9, 5, 16, 255))
        d.line([(0, int(H * 0.78)), (W, int(H * 0.78))], fill=(240, 171, 252, 60), width=2)
    layer, a = draw_layer(city)
    img = compose_alpha(img, layer, a, 1.0)
    rng = np.random.default_rng(2782)
    def rain(d):
        for _ in range(1400):
            x, y = rng.uniform(0, W), rng.uniform(0, H)
            ln = rng.uniform(16, 64)
            d.line([(x, y), (x - ln * 0.20, y + ln)], fill=(205, 215, 255, int(rng.uniform(16, 60))), width=1)
    layer, a = draw_layer(rain)
    img = compose_alpha(img, layer, a, 0.6)
    # wet road: the street's own light pulled down and smeared
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    road = np.clip((yy / H - 0.78) / 0.22, 0, 1)
    smear = soft(img, 30)
    img = img * (1 - 0.7 * road[..., None]) + smear * (0.7 * road[..., None])
    for cx, col in ((0.16, "#F0ABFC"), (0.33, "#FDE68A"), (0.70, "#38BDF8"), (0.86, "#A78BFA")):
        streak = np.clip(1 - np.abs(xx / W - cx) / 0.014, 0, 1) ** 2 * road
        img = add(img, col, streak, 0.45)
    return vignette(img, 0.5)


def t279():  # Ember Rise - embers climbing out of a fire bed
    img = canvas("#120704", "#221008")
    img = glow(img, 0.5, 0.98, 0.75, 0.40, "#FB923C", 0.55, power=1.6)
    img = glow(img, 0.5, 1.02, 0.35, 0.22, "#FDE68A", 0.5)
    rng = np.random.default_rng(279)
    def embers(d):
        for _ in range(520):
            x = rng.normal(0.5, 0.22) * W
            y = (1.0 - rng.uniform(0, 1) ** 1.7) * H
            r = rng.uniform(1.0, 3.6)
            a = int(np.clip(200 * (1 - abs(x / W - 0.5)) * (y / H), 20, 220))
            col = (255, int(rng.uniform(150, 220)), int(rng.uniform(90, 160)), a)
            d.ellipse([x - r, y - r, x + r, y + r], fill=col)
    layer, a = draw_layer(embers)
    img = compose_alpha(img, layer, a, 0.95)
    smoke = value_noise(180, 3, 4)
    img = add(img, "#FF9A3C", np.clip(smoke - 0.55, 0, 1) * 0.5, 0.28)
    return vignette(img, 0.55)


def t280():  # Plasma Tide - ribbons of plasma in a cold sea
    img = canvas("#050B14", "#0B1B2A", 0.08)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    for i, (col, amp, freq, y0, k) in enumerate((("#2DD4BF", 0.055, 2.1, 0.56, 0.55),
                                                 ("#60A5FA", 0.045, 1.5, 0.66, 0.5),
                                                 ("#A5F3FC", 0.030, 3.2, 0.48, 0.3))):
        band = y0 + amp * np.sin(xx / W * freq * 2 * math.pi + i) + 0.02 * np.sin(xx / W * 9 + i * 2)
        m = np.clip(1 - np.abs(yy / H - band) / 0.05, 0, 1) ** 1.8
        img = add(img, col, m, k)
    img = soft(img, 3)
    img = glow(img, 0.5, 0.42, 0.45, 0.30, "#0E7490", 0.35)
    return vignette(img, 0.45)


def t281():  # Orbit Rings - arcs around a small sun
    img = canvas("#080513", "#120C24")
    img = glow(img, 0.5, 0.47, 0.16, 0.22, "#C084FC", 0.55)
    def orbits(d):
        rng = np.random.default_rng(281)
        for i in range(9):
            rx = 130 + i * 95
            ry = int(rx * (0.34 + 0.02 * i))
            a = int(70 - i * 5)
            d.arc([W / 2 - rx, H / 2 - ry, W / 2 + rx, H / 2 + ry], start=int(rng.integers(0, 360)),
                  end=int(rng.integers(200, 350)), fill=(192, 132, 252, a), width=2 if i % 2 else 1)
        for i in range(4):
            ang = rng.uniform(0, 2 * math.pi)
            rx = 225 + i * 190
            ry = rx * 0.36
            x, y = W / 2 + math.cos(ang) * rx, H / 2 + math.sin(ang) * ry
            r = 4 + i
            d.ellipse([x - r, y - r, x + r, y + r], fill=(52, 211, 153, 220))
    layer, a = draw_layer(orbits)
    img = compose_alpha(img, layer, a, 0.9)
    img = glow(img, 0.5, 0.47, 0.05, 0.07, "#FFFFFF", 0.85)
    img = add(img, "#34D399", np.clip(value_noise(160, 5, 3) - 0.7, 0, 1) * 0.4, 0.4)
    return vignette(img, 0.55)


def t282():  # Grid Pulse - a floor grid running to a horizon
    img = canvas("#04070D", "#0A1220")
    img = glow(img, 0.5, 0.52, 0.6, 0.16, "#22D3EE", 0.30)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    horizon = 0.52
    below = yy / H > horizon
    depth = np.clip((yy / H - horizon) / (1 - horizon), 0, 1)
    def grid(d):
        for i in range(-24, 25):
            x_bottom = W / 2 + i * 150
            d.line([(W / 2 + i * 12, horizon * H), (x_bottom, H)], fill=(34, 211, 238, 60), width=1)
        for j in range(1, 22):
            y = horizon * H + (H - horizon * H) * (j / 21) ** 2.1
            a = int(20 + 90 * (j / 21))
            d.line([(0, y), (W, y)], fill=(34, 211, 238, a), width=1)
    layer, a = draw_layer(grid)
    img = compose_alpha(img, layer, a * below.astype(np.float32), 0.9)
    pulse = np.clip(1 - np.abs(yy / H - horizon) / 0.02, 0, 1) ** 2
    img = add(img, "#F43F5E", pulse, 0.5)
    img = add(img, "#22D3EE", np.clip(value_noise(120, 13, 3) - 0.72, 0, 1) * below, 0.5)
    return vignette(img, 0.5)


def t283():  # Cloud Morph - slow volumetric clouds
    img = canvas("#0B0F14", "#161C24")
    n1 = value_noise(260, 283, 5)
    n2 = value_noise(120, 284, 4)
    clouds = np.clip((n1 * 0.65 + n2 * 0.35 - 0.42) * 2.2, 0, 1)
    img = add(img, "#93C5FD", soft(clouds, 8), 0.55)
    img = add(img, "#E5E7EB", soft(np.clip(clouds - 0.55, 0, 1) * 1.6, 16), 0.5)
    img = glow(img, 0.72, 0.22, 0.30, 0.26, "#DBEAFE", 0.35)
    return vignette(img, 0.42)


def t290():  # Dwarf Hall - a carved hall, lit from a fire below
    img = canvas("#0B0F12", "#131A1E")
    def hall(d):
        # the vault: nested arches, each one lighter than the one outside it
        for i in range(7):
            inset = 60 + i * 110
            shade = 26 + i * 7
            d.arc([W / 2 - 820 + inset, H - 180 - inset * 0.85, W / 2 + 820 - inset, H + 620 - inset * 0.85],
                  start=182, end=358, fill=(shade, shade + 6, shade + 8, 235), width=26)
        # pillars with carved bands
        for x in (170, 420, 1450, 1700):
            d.rectangle([x, 250, x + 58, H], fill=(20, 26, 30, 245))
            for y in range(300, H, 90):
                d.rectangle([x - 8, y, x + 66, y + 14], fill=(34, 43, 48, 220))
            d.rectangle([x - 16, 236, x + 74, 262], fill=(40, 50, 56, 235))
        # the floor
        d.rectangle([0, int(H * 0.86), W, H], fill=(14, 18, 21, 255))
    layer, a = draw_layer(hall)
    img = compose_alpha(img, layer, a, 0.95)
    veins = np.clip(value_noise(200, 290, 4) - 0.66, 0, 1)
    low = np.clip((np.mgrid[0:H, 0:W][0] / H - 0.45) / 0.55, 0, 1)
    img = add(img, "#C08A3E", soft(veins, 2) * 1.2 * low, 0.45)
    img = glow(img, 0.5, 0.92, 0.30, 0.16, "#F2C46B", 0.55)
    img = glow(img, 0.5, 0.66, 0.24, 0.18, "#6FD3C7", 0.30)
    return vignette(img, 0.58)


def t291():  # Chamfered Steel - one brushed plate, seams and chamfered edges, no floating panels
    img = canvas("#0D0F12", "#171B21")
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    # brushed steel: long horizontal streaks, plus a slow diagonal sheen
    brush = value_noise(2.2, 291, 3)
    img = img * (0.84 + 0.30 * brush[..., None])
    sheen = np.clip(1 - np.abs((xx / W) * 0.9 + (yy / H) * 0.45 - 0.55) / 0.55, 0, 1) ** 2
    img = add(img, "#9FB2C8", sheen, 0.16)
    def steel(d):
        # seams: thin engraved lines, the way plates are cut and butted
        for y in (250, 610, 900):
            d.line([(0, y), (W, y)], fill=(8, 10, 12, 200), width=3)
            d.line([(0, y + 3), (W, y + 3)], fill=(150, 166, 184, 70), width=1)
        for x in (520, 1180):
            d.line([(x, 0), (x, H)], fill=(8, 10, 12, 170), width=2)
            d.line([(x + 2, 0), (x + 2, H)], fill=(150, 166, 184, 50), width=1)
        # a chamfered opening: four cut corners around a lit inset
        x0, y0, x1, y1, cut = 620, 300, 1300, 560, 46
        pts = [(x0 + cut, y0), (x1 - cut, y0), (x1, y0 + cut), (x1, y1 - cut), (x1 - cut, y1), (x0 + cut, y1),
               (x0, y1 - cut), (x0, y0 + cut)]
        d.polygon(pts, fill=(20, 24, 29, 235))
        d.line(pts + [pts[0]], fill=(176, 192, 210, 120), width=2)
        for bx, by in ((x0 + 26, y0 + 26), (x1 - 26, y0 + 26), (x0 + 26, y1 - 26), (x1 - 26, y1 - 26)):
            d.ellipse([bx - 8, by - 8, bx + 8, by + 8], fill=(126, 142, 162, 160))
            d.ellipse([bx - 3, by - 3, bx + 3, by + 3], fill=(16, 18, 22, 220))
        # machined slots
        for i in range(9):
            x = 140 + i * 44
            d.rounded_rectangle([x, 720, x + 18, 830], radius=8, fill=(14, 17, 21, 230))
    layer, a = draw_layer(steel)
    img = compose_alpha(img, layer, a, 0.95)
    img = glow(img, 0.5, 0.40, 0.28, 0.16, "#5B7A9E", 0.30)
    return vignette(img, 0.5)


def t292():  # Paper Cut - layered paper landscape, light theme
    img = np.ones((H, W, 3), dtype=np.float32) * rgb("#F6F2EA")
    layers = [("#E7DFD1", 0.72), ("#D8CDBA", 0.80), ("#C4623A", 0.88), ("#2F4858", 0.95)]
    for i, (col, base) in enumerate(layers):
        def shape(d, col=col, base=base, i=i):
            pts = [(0, H)]
            for k in range(0, W + 60, 60):
                y = base * H - 60 * math.sin(k / 190 + i * 1.4) - 30 * math.sin(k / 70 + i)
                pts.append((k, y))
            pts.append((W, H))
            d.polygon(pts, fill=tuple(int(c * 255) for c in rgb(col)) + (255,))
        layer, a = draw_layer(shape)
        shadow = np.asarray(Image.fromarray((a * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(6)),
                            dtype=np.float32) / 255.0
        img = img * (1 - 0.18 * shadow[..., None])
        img = compose_alpha(img, layer, a, 1.0)
    img = glow(img, 0.78, 0.18, 0.22, 0.22, "#FFF6E2", 0.35)
    return vignette(img, 0.16)


def t293():  # Inner Workshop - a warm bench under a hanging lamp
    img = canvas("#14100C", "#1F1813")
    grain = value_noise(4.0, 293, 3)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    planks = 0.5 + 0.5 * np.sin(yy / 9 + grain * 7)
    img = img * (0.88 + 0.16 * planks[..., None])
    img = glow(img, 0.5, 0.16, 0.34, 0.30, "#D08A3C", 0.55)
    def workshop(d):
        # the lamp
        d.line([(W / 2, 0), (W / 2, 120)], fill=(30, 24, 18, 255), width=4)
        d.polygon([(W / 2 - 90, 190), (W / 2 + 90, 190), (W / 2 + 52, 120), (W / 2 - 52, 120)], fill=(58, 44, 30, 245))
        d.ellipse([W / 2 - 34, 168, W / 2 + 34, 214], fill=(255, 214, 150, 235))
        # shelf with jars
        d.rectangle([80, 300, 700, 316], fill=(70, 54, 38, 235))
        rng = np.random.default_rng(2931)
        x = 110
        while x < 660:
            w = int(rng.integers(26, 56)); h = int(rng.integers(40, 86))
            d.rounded_rectangle([x, 300 - h, x + w, 300], radius=8, fill=(46 + int(rng.integers(0, 40)), 38, 26, 235))
            d.rectangle([x + 6, 300 - h + 10, x + w - 6, 300 - h + 18], fill=(208, 138, 60, 90))
            x += w + int(rng.integers(14, 34))
        # the bench, and tools lying on it
        d.rectangle([0, 760, W, H], fill=(30, 23, 16, 255))
        d.line([(0, 760), (W, 760)], fill=(150, 104, 56, 210), width=4)
        for x, w, h in ((300, 22, 230), (360, 12, 160), (1180, 30, 250), (1270, 14, 130), (700, 16, 190)):
            d.rounded_rectangle([x, 760 - h, x + w, 762], radius=6, fill=(62, 49, 36, 240))
        d.ellipse([1430, 690, 1580, 762], fill=(127, 183, 166, 130))
        d.rectangle([900, 726, 1080, 762], fill=(84, 62, 40, 220))
    layer, a = draw_layer(workshop)
    img = compose_alpha(img, layer, a, 0.95)
    # the lamp's cone on the bench
    cone = np.clip(1 - np.abs(xx / W - 0.5) / (0.06 + 0.34 * np.clip(yy / H, 0, 1)), 0, 1) ** 1.6 * np.clip(yy / H - 0.15, 0, 1)
    img = add(img, "#F4D9A8", cone * 0.9, 0.35)
    return vignette(img, 0.55)


def t294():  # Terminal Skin - phosphor screen
    img = canvas("#04110A", "#08200F")
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    lines = np.clip(np.sin(yy / 3.0) * 0.5 + 0.5, 0, 1) ** 6
    img = img * (0.82 + 0.18 * lines[..., None])
    def text(d):
        rng = np.random.default_rng(294)
        rows = int(H / 34)
        for r in range(rows):
            y = 24 + r * 34
            x = 90
            n = int(rng.integers(6, 26))
            for _ in range(n):
                w = int(rng.integers(8, 26))
                a = int(rng.uniform(28, 105))
                d.rectangle([x, y, x + w, y + 9], fill=(65, 214, 122, a))
                x += w + int(rng.integers(6, 16))
                if x > W - 120:
                    break
    layer, a = draw_layer(text)
    img = compose_alpha(img, layer, a, 0.55)
    img = glow(img, 0.5, 0.5, 0.6, 0.5, "#41D67A", 0.18)
    return vignette(img, 0.55)


def t295():  # Ledger Green - shelves and ruled paper
    img = canvas("#0E1A14", "#16261D")
    def shelves(d):
        for i in range(7):
            y = 90 + i * 140
            d.line([(0, y), (W, y)], fill=(224, 183, 92, 120), width=2)
            x = 60
            rng = np.random.default_rng(295 + i)
            while x < W - 90:
                w = int(rng.integers(14, 34))
                h = int(rng.integers(60, 120))
                shade = int(rng.uniform(40, 90))
                d.rectangle([x, y - h, x + w, y - 4], fill=(shade, shade + 18, shade + 6, 225))
                x += w + int(rng.integers(3, 9))
    layer, a = draw_layer(shelves)
    img = compose_alpha(img, layer, a, 0.75)
    img = add(img, "#7FD1A6", np.clip(value_noise(200, 295, 3) - 0.66, 0, 1) * 0.5, 0.35)
    img = glow(img, 0.5, 0.55, 0.5, 0.45, "#0B3B2A", 0.30)
    return vignette(img, 0.55)


def t296():  # Blueprint Room - a drawing board
    img = canvas("#081426", "#0E2138")
    def bp(d):
        for x in range(0, W, 40):
            d.line([(x, 0), (x, H)], fill=(111, 180, 232, 22), width=1)
        for y in range(0, H, 40):
            d.line([(0, y), (W, y)], fill=(111, 180, 232, 22), width=1)
        for x in range(0, W, 200):
            d.line([(x, 0), (x, H)], fill=(111, 180, 232, 44), width=1)
        for y in range(0, H, 200):
            d.line([(0, y), (W, y)], fill=(111, 180, 232, 44), width=1)
        rng = np.random.default_rng(296)
        for _ in range(22):
            x, y = rng.integers(160, W - 380), rng.integers(140, H - 260)
            w, h = rng.integers(120, 360), rng.integers(70, 220)
            d.rectangle([x, y, x + w, y + h], outline=(111, 180, 232, 130), width=2)
            d.line([(x, y + h / 2), (x + w, y + h / 2)], fill=(242, 193, 78, 90), width=1)
            d.ellipse([x + w / 2 - 4, y - 4, x + w / 2 + 4, y + 4], outline=(111, 180, 232, 150))
    layer, a = draw_layer(bp)
    img = compose_alpha(img, layer, a, 0.8)
    return vignette(img, 0.5)


def arabic_stroke(d, pts, width, col, alpha):
    d.line(pts, fill=col + (alpha,), width=width, joint="curve")
    for p in (pts[0], pts[-1]):
        d.ellipse([p[0] - width / 2, p[1] - width / 2, p[0] + width / 2, p[1] + width / 2], fill=col + (alpha,))


def t297():  # Diwani Flow - one composed line: a long sweep, a curl, an ascender and a bowl
    img = canvas("#120E22", "#1D1733", 0.06)
    img = glow(img, 0.58, 0.40, 0.46, 0.44, "#2A2150", 0.5)

    def stroke(d, pts, w0, w1, col, alpha):
        """Circles along the path with an interpolated radius: a reed pen swells in the middle of a stroke."""
        n = len(pts)
        for i, (x, y) in enumerate(pts):
            t = i / max(1, n - 1)
            r = w0 + (w1 - w0) * (math.sin(t * math.pi) ** 0.55)
            d.ellipse([x - r, y - r, x + r, y + r], fill=col + (alpha,))

    def curves(d):
        violet, gold = (183, 156, 255), (240, 195, 107)
        # the main sweep: rises left to right, dips once, and ends in a hook
        main = []
        for k in range(220):
            t = k / 219
            x = 180 + t * 1400
            y = 520 - 210 * math.sin(t * 1.55) ** 1.4 - 40 * math.sin(t * 7.5) * (1 - t)
            main.append((x, y))
        stroke(d, main, 2.5, 9.5, violet, 200)
        ex, ey = main[-1]
        hook = [(ex + 10 * math.cos(a * 0.42) + a * 0.9, ey + 16 * math.sin(a * 0.42)) for a in range(0, 30)]
        stroke(d, hook, 7.5, 2.0, violet, 210)
        # a second, shorter line beneath it with its own rhythm
        second = []
        for k in range(140):
            t = k / 139
            x = 260 + t * 1150
            y = 700 + 70 * math.sin(t * 2.6 + 1.2) - 30 * math.cos(t * 5)
            second.append((x, y))
        stroke(d, second, 2.0, 6.5, violet, 150)
        # the ascender: a straight reed stroke rising out of the line
        stroke(d, [(520, 660), (528, 470), (534, 400)], 5.0, 2.0, violet, 190)
        # the gold tail and its bowl
        tail = [(300 + t * 1200, 860 + 120 * math.sin(t * 1.7) - 40 * t) for t in (k / 119 for k in range(120))]
        stroke(d, tail, 8.5, 2.5, gold, 200)
        bowl = [(900 + 120 * math.cos(a * 0.10), 1000 + 60 * math.sin(a * 0.10)) for a in range(0, 33)]
        stroke(d, bowl, 2.5, 7.0, gold, 180)
        # the dot a diwani line carries
        d.ellipse([1330, 880, 1362, 912], fill=gold + (190,))
    layer, a = draw_layer(curves)
    img = compose_alpha(img, layer, a, 0.95)
    img = add(img, "#B79CFF", np.clip(value_noise(180, 297, 3) - 0.7, 0, 1) * 0.5, 0.3)
    return vignette(img, 0.5)


def t298():  # Andalus Garden - horseshoe arches over a still pool, zellige above
    img = canvas("#0C1A14", "#14261C")
    img = glow(img, 0.5, 0.55, 0.50, 0.34, "#1F4A38", 0.5)
    def garden(d):
        # the zellige band: eight-point stars in a grid, the Andalusian way
        for gy in range(40, 150, 46):
            for gx in range(0, W, 46):
                cx, cy = gx + 23, gy + 23
                for rot in (0, math.pi / 4):
                    pts = [(cx + 15 * math.cos(rot + a * math.pi / 2), cy + 15 * math.sin(rot + a * math.pi / 2))
                           for a in range(4)]
                    d.polygon(pts, outline=(232, 180, 92, 70))
        # three horseshoe arches, the middle one wider
        for i, (x, w) in enumerate(((180, 420), (700, 520), (1300, 420))):
            top = 300 if i == 1 else 340
            d.arc([x, top, x + w, top + w * 0.95], start=180, end=360, fill=(143, 209, 168, 130), width=7)
            d.line([(x, top + w * 0.47), (x, 720)], fill=(143, 209, 168, 120), width=7)
            d.line([(x + w, top + w * 0.47), (x + w, 720)], fill=(143, 209, 168, 120), width=7)
            # the slender column in the middle of the opening
            d.rectangle([x + w / 2 - 6, top + w * 0.42, x + w / 2 + 6, 720], fill=(232, 180, 92, 80))
            d.rectangle([x + w / 2 - 16, 700, x + w / 2 + 16, 724], fill=(232, 180, 92, 110))
        # the pool
        d.rectangle([0, 720, W, H], fill=(10, 26, 20, 255))
        d.line([(0, 720), (W, 720)], fill=(143, 209, 168, 90), width=3)
        for y in range(740, H, 30):
            d.line([(0, y), (W, y)], fill=(143, 209, 168, 34), width=1)
    layer, a = draw_layer(garden)
    img = compose_alpha(img, layer, a, 0.95)
    # the arches reflected in the water, softened
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    pool = np.clip((yy / H - 0.665) / 0.335, 0, 1)
    refl = soft(img[::-1], 14)[::-1]
    img = img * (1 - 0.55 * pool[..., None]) + refl * (0.55 * pool[..., None])
    img = add(img, "#E8B45C", np.clip(value_noise(150, 298, 3) - 0.72, 0, 1) * 0.6, 0.35)
    return vignette(img, 0.5)


def t299():  # Kufic Ledger - angular kufic blocks on ruled ground
    img = canvas("#0A0E1A", "#141A2C")
    def kufic(d):
        rng = np.random.default_rng(299)
        unit = 26
        for row in range(9):
            y0 = 120 + row * 100
            x = 150
            while x < W - 200:
                n = int(rng.integers(2, 7))
                pts = [(x, y0)]
                cx, cy = x, y0
                for _ in range(n):
                    step = int(rng.integers(1, 4)) * unit
                    if rng.random() < 0.5:
                        cx += step
                    else:
                        cy += step if rng.random() < 0.6 else -step
                    pts.append((cx, cy))
                col = (127, 168, 255) if rng.random() < 0.75 else (240, 168, 92)
                d.line(pts, fill=col + (int(rng.uniform(120, 210)),), width=int(rng.integers(5, 11)), joint="curve")
                x = cx + int(rng.integers(24, 70))
        for y in range(0, H, 30):
            d.line([(0, y), (W, y)], fill=(127, 168, 255, 14), width=1)
    layer, a = draw_layer(kufic)
    img = compose_alpha(img, layer, a, 0.85)
    return vignette(img, 0.5)


def t300():  # Solar Tide - a flare across a dark sea
    img = canvas("#1A0A04", "#2A1206")
    img = glow(img, 0.5, 0.52, 0.30, 0.34, "#FF9A3C", 0.75)
    img = glow(img, 0.5, 0.52, 0.10, 0.12, "#FFD27A", 0.9)
    def rays(d):
        rng = np.random.default_rng(300)
        for _ in range(120):
            ang = rng.uniform(0, 2 * math.pi)
            ln = rng.uniform(0.12, 0.85)
            a = int(rng.uniform(20, 90))
            d.line([(W / 2, H * 0.52), (W / 2 + math.cos(ang) * ln * W * 0.6, H * 0.52 + math.sin(ang) * ln * H * 0.6)],
                   fill=(255, 180, 90, a), width=int(rng.integers(1, 3)))
    layer, a = draw_layer(rays)
    img = compose_alpha(img, layer, a, 0.55)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    sea = np.clip((yy / H - 0.58) / 0.42, 0, 1)
    img = add(img, "#FFB86B", np.clip(1 - np.abs(xx / W - 0.5) / 0.22, 0, 1) ** 2 * sea * 0.9, 0.5)
    return vignette(img, 0.5)


RECIPES = {
    "276": t276, "277": t277, "278": t278, "279": t279, "280": t280, "281": t281, "282": t282, "283": t283,
    "290": t290, "291": t291, "292": t292, "293": t293, "294": t294, "295": t295, "296": t296,
    "297": t297, "298": t298, "299": t299, "300": t300,
}


def main():
    os.makedirs(OUT, exist_ok=True)
    only = sys.argv[2:] if len(sys.argv) > 2 else []
    for key, fn in sorted(RECIPES.items()):
        if only and key not in only:
            continue
        img = grain(fn(), int(key))
        path = save(img, key)
        print(f"{key} {os.path.basename(path)} {os.path.getsize(path)} bytes")


if __name__ == "__main__":
    main()
