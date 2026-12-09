#!/usr/bin/env python3
"""Generates a desktop wallpaper for a theme, from that theme's own palette, at build time.

Deterministic: the same theme id and palette always produce the same image, so a rebuild never changes a shipped
wallpaper. Nothing here downloads, copies or samples a photograph - every pixel is computed from the theme's
colours and a seed derived from its id.

    gen-theme-background.py <themes.json> <out-dir> [--width N] [--height N] [--quality N]

Writes <id>.jpg for every theme plus backgrounds.json, which records the seed, the size, the byte count and the
SHA-256 of each file so a package manifest can carry them.
"""
import hashlib
import json
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter


def rgb(value, fallback=(20, 24, 32)):
    v = (value or "").strip()
    if v.startswith("#") and len(v) >= 7:
        try:
            return tuple(int(v[i:i + 2], 16) for i in (1, 3, 5))
        except ValueError:
            return fallback
    return fallback


def seed_of(text):
    return int(hashlib.sha256(text.encode("utf-8")).hexdigest()[:12], 16)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def gradient(size, c0, c1, angle):
    """A smooth two-colour wash. Built small and scaled up, so there is no banding and no hard edge."""
    small = 64
    img = Image.new("RGB", (small, small))
    px = img.load()
    for y in range(small):
        for x in range(small):
            if angle == "diagonal":
                t = (x + y) / (2.0 * (small - 1))
            elif angle == "diagonal-reverse":
                t = (small - 1 - x + y) / (2.0 * (small - 1))
            else:
                t = y / (small - 1.0)
            px[x, y] = mix(c0, c1, t)
    return img.resize(size, Image.BICUBIC)


def radial_mask(size):
    """A falloff that is full in the middle and exactly zero at the edge, so a paste leaves no square seam."""
    m = Image.new("L", (size, size), 0)
    px = m.load()
    c = (size - 1) / 2.0
    for y in range(size):
        for x in range(size):
            d = math.hypot(x - c, y - c) / c
            v = max(0.0, 1.0 - d)
            px[x, y] = int(255 * v * v)
    return m


def glow(base, colour, centre, radius, strength):
    mask = radial_mask(160).resize((radius * 2, radius * 2), Image.BICUBIC)
    mask = mask.point(lambda v: int(v * strength / 255))
    layer = Image.new("RGB", (radius * 2, radius * 2), colour)
    base.paste(layer, (int(centre[0] - radius), int(centre[1] - radius)), mask)


def motif(base, kind, colour, seed, alpha):
    w, h = base.size
    overlay = Image.new("RGB", (w, h), colour)
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    if kind == "grid":
        step = 48 + seed % 40
        for x in range(0, w, step):
            d.line([(x, 0), (x, h)], fill=alpha)
        for y in range(0, h, step):
            d.line([(0, y), (w, y)], fill=alpha)
    elif kind == "diagonal":
        step = 70 + seed % 60
        for x in range(-h, w + h, step):
            d.line([(x, 0), (x + h, h)], fill=alpha)
    elif kind == "rings":
        cx, cy = w * (0.25 + (seed % 50) / 100.0), h * (0.3 + (seed % 40) / 100.0)
        for r in range(120, max(w, h), 90):
            d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=alpha, width=2)
    else:  # dots
        step = 60 + seed % 30
        for y in range(0, h, step):
            for x in range(0, w, step):
                d.ellipse([x, y, x + 3, y + 3], fill=alpha)
    base.paste(overlay, (0, 0), mask)


def vignette(base, strength=110):
    w, h = base.size
    small = radial_mask(200).resize((w, h), Image.BICUBIC)
    dark = Image.new("RGB", (w, h), (0, 0, 0))
    # darkest at the corners: invert the falloff before using it as a mask
    base.paste(dark, (0, 0), small.point(lambda v: int((255 - v) * strength / 255)))


def build(theme, width, height):
    tid = theme["id"]
    seed = seed_of(tid)
    bg = rgb(theme.get("bg"))
    bg_alt = rgb(theme.get("bgAlt"), mix(bg, (255, 255, 255), 0.15))
    accent = rgb(theme.get("accent"), (90, 140, 255))
    accent2 = rgb(theme.get("accent2"), accent)
    angle = ["vertical", "diagonal", "diagonal-reverse"][seed % 3]
    img = gradient((width, height), bg, bg_alt, angle)
    glow(img, accent, (width * (0.2 + (seed % 30) / 100.0), height * 0.28), int(min(width, height) * 0.55), 150)
    glow(img, accent2, (width * 0.78, height * (0.6 + (seed % 25) / 100.0)), int(min(width, height) * 0.45), 120)
    motif(img, ["grid", "diagonal", "rings", "dots"][(seed >> 4) % 4], accent, seed, 20)
    img = img.filter(ImageFilter.GaussianBlur(0.6))
    vignette(img)
    return img, seed


def main():
    if len(sys.argv) < 3:
        print("usage: gen-theme-background.py <themes.json> <out-dir> [--width N] [--height N] [--quality N]")
        sys.exit(2)
    themes = json.load(open(sys.argv[1], encoding="utf-8"))
    out = sys.argv[2]
    width = int(sys.argv[sys.argv.index("--width") + 1]) if "--width" in sys.argv else 1920
    height = int(sys.argv[sys.argv.index("--height") + 1]) if "--height" in sys.argv else 1080
    quality = int(sys.argv[sys.argv.index("--quality") + 1]) if "--quality" in sys.argv else 88
    os.makedirs(out, exist_ok=True)

    manifest = []
    total = 0
    for theme in themes:
        img, seed = build(theme, width, height)
        path = os.path.join(out, "%s.jpg" % theme["id"])
        img.save(path, "JPEG", quality=quality, optimize=True, progressive=True)
        data = open(path, "rb").read()
        total += len(data)
        manifest.append({
            "themeId": theme["id"],
            "name": theme.get("name", theme["id"]),
            "file": os.path.basename(path),
            "width": width,
            "height": height,
            "seed": seed,
            "bytes": len(data),
            "sha256": hashlib.sha256(data).hexdigest(),
            "palette": {"bg": theme.get("bg"), "bgAlt": theme.get("bgAlt"),
                        "accent": theme.get("accent"), "accent2": theme.get("accent2")},
            "generated": True,
        })
    with open(os.path.join(out, "backgrounds.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, ensure_ascii=False, indent=1)
    print("wrote %d backgrounds at %dx%d, %d bytes total, %d bytes average"
          % (len(manifest), width, height, total, total // max(1, len(manifest))))


if __name__ == "__main__":
    main()
