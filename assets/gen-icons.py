#!/usr/bin/env python3
"""Generates the icon concept set: eight distinct ideas, each rendered at 512, 64 and 32 px.

Each concept is a different mark, not a recolour: monogram, desk, layered panels, gauge dial, prism, infinity,
grid tile, chart stack. Palettes come from the skins the application already ships.
"""
import math
import os

from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "assets", "icons")
S = 1024          # working size, downsampled to the delivered sizes
SS = (512, 64, 32)


def rgb(hexstr):
    if not isinstance(hexstr, str):
        return hexstr
    h = hexstr.lstrip("#")
    return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))


def lerp(a, b, t):
    a, b = rgb(a) if isinstance(a, str) else a, rgb(b) if isinstance(b, str) else b
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def bg(pal, rounded=True):
    """Rounded-square plate with a diagonal two-colour wash and a soft corner light."""
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    plate = Image.new("RGB", (S, S), rgb(rgb(pal["bg"])))
    pd = ImageDraw.Draw(plate)
    for y in range(S):
        pd.line([(0, y), (S, y)], fill=lerp(rgb(pal["bg"]), rgb(pal["bg_alt"]), y / S))
    glow = Image.new("L", (S, S), 0)
    gd = ImageDraw.Draw(glow)
    gd.ellipse([-S * 0.3, -S * 0.5, S * 0.9, S * 0.6], fill=70)
    glow = glow.filter(__import__("PIL.ImageFilter", fromlist=["GaussianBlur"]).GaussianBlur(120))
    accent_layer = Image.new("RGB", (S, S), rgb(rgb(pal["accent"])))
    plate = Image.composite(accent_layer, plate, glow.point(lambda v: int(v * 0.5)))
    mask = Image.new("L", (S, S), 0)
    md = ImageDraw.Draw(mask)
    if rounded:
        md.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.22), fill=255)
    else:
        md.rectangle([0, 0, S - 1, S - 1], fill=255)
    img.paste(plate, (0, 0), mask)
    return img


def stroke(d, pts, color, w):
    d.line(pts, fill=color, width=int(w), joint="curve")


def concept_monogram(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    w = S * 0.12
    m = S * 0.26
    stroke(d, [(m, m), (S - m, S - m)], rgb(pal["accent"]), w)
    stroke(d, [(S - m, m), (m, S - m)], rgb(pal["accent2"]), w)
    return img


def concept_desk(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([S * 0.18, S * 0.24, S * 0.82, S * 0.62], radius=S * 0.06, outline=rgb(pal["accent"]), width=int(S * 0.045))
    d.rounded_rectangle([S * 0.26, S * 0.32, S * 0.62, S * 0.54], radius=S * 0.03, fill=rgb(pal["accent2"]))
    d.rounded_rectangle([S * 0.46, S * 0.62, S * 0.54, S * 0.74], radius=S * 0.02, fill=rgb(pal["accent"]))
    d.rounded_rectangle([S * 0.32, S * 0.74, S * 0.68, S * 0.80], radius=S * 0.03, fill=rgb(pal["accent"]))
    return img


def concept_layers(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    for i, col in enumerate([rgb(pal["accent2"]), rgb(pal["accent"]), rgb(pal["text"])]):
        off = i * S * 0.09
        d.rounded_rectangle([S * 0.20 + off, S * 0.30 - off, S * 0.66 + off, S * 0.62 - off],
                            radius=S * 0.05, outline=col, width=int(S * 0.035))
    return img


def concept_gauge(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    box = [S * 0.20, S * 0.22, S * 0.80, S * 0.82]
    d.arc(box, start=150, end=390, fill=rgb(pal["text"]), width=int(S * 0.05))
    d.arc(box, start=200, end=330, fill=rgb(pal["accent"]), width=int(S * 0.05))
    cx, cy = S * 0.5, S * 0.52
    ang = math.radians(215)
    d.line([cx, cy, cx + math.cos(ang) * S * 0.22, cy + math.sin(ang) * S * 0.22], fill=rgb(pal["accent2"]), width=int(S * 0.05))
    d.ellipse([cx - S * 0.045, cy - S * 0.045, cx + S * 0.045, cy + S * 0.045], fill=rgb(pal["accent2"]))
    return img


def concept_prism(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    top = (S * 0.5, S * 0.20)
    left = (S * 0.20, S * 0.78)
    right = (S * 0.80, S * 0.78)
    d.polygon([top, left, (S * 0.5, S * 0.78)], fill=rgb(pal["accent"]))
    d.polygon([top, (S * 0.5, S * 0.78), right], fill=rgb(pal["accent2"]))
    d.polygon([(S * 0.5, S * 0.20), (S * 0.44, S * 0.78), (S * 0.56, S * 0.78)], fill=rgb(pal["text"]))
    return img


def concept_infinity(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    w = int(S * 0.075)
    cx, cy, r = S * 0.5, S * 0.5, S * 0.16
    for col, dx in ((rgb(pal["accent"]), -r * 0.95), (rgb(pal["accent2"]), r * 0.95)):
        d.ellipse([cx + dx - r, cy - r, cx + dx + r, cy + r], outline=col, width=w)
    d.rectangle([cx - r * 0.95, cy - w * 0.6, cx + r * 0.95, cy + w * 0.6], fill=rgb(pal["bg"]))
    return img


def concept_grid(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    cell = S * 0.19
    gap = S * 0.045
    start = (S - (cell * 3 + gap * 2)) / 2
    for row in range(3):
        for col in range(3):
            x = start + col * (cell + gap)
            y = start + row * (cell + gap)
            lit = (row, col) == (1, 1)
            d.rounded_rectangle([x, y, x + cell, y + cell], radius=S * 0.03,
                                fill=rgb(pal["accent"]) if lit else None,
                                outline=rgb(pal["text"]) if not lit else None, width=int(S * 0.02))
    return img


def concept_chart(pal):
    img = bg(pal)
    d = ImageDraw.Draw(img)
    pts = [(0.18, 0.70), (0.32, 0.52), (0.44, 0.62), (0.58, 0.34), (0.72, 0.46), (0.82, 0.26)]
    stroke(d, [(S * x, S * y) for x, y in pts], rgb(pal["accent"]), S * 0.07)
    for x, y in pts[-2:]:
        d.ellipse([S * x - S * 0.035, S * y - S * 0.035, S * x + S * 0.035, S * y + S * 0.035], fill=rgb(pal["accent2"]))
    return img


CONCEPTS = [
    ("monogram-x", concept_monogram,
     {"bg": "#06060f", "bg_alt": "#0a0a18", "accent": "#00f0ff", "accent2": "#ff2bd6", "text": "#eef0ff"}),
    ("studio-desk", concept_desk,
     {"bg": "#08070a", "bg_alt": "#0d0b10", "accent": "#ff2d3f", "accent2": "#ff7a3d", "text": "#f4eef0"}),
    ("layered-panels", concept_layers,
     {"bg": "#0b0c10", "bg_alt": "#111319", "accent": "#d8dde8", "accent2": "#8f98a8", "text": "#ffffff"}),
    ("gauge-dial", concept_gauge,
     {"bg": "#050a14", "bg_alt": "#081020", "accent": "#2f81f7", "accent2": "#48d6ff", "text": "#8fa6c4"}),
    ("prism-split", concept_prism,
     {"bg": "#0a0714", "bg_alt": "#0f0b1d", "accent": "#9d4edd", "accent2": "#c77dff", "text": "#efeaff"}),
    ("infinity-mark", concept_infinity,
     {"bg": "#040805", "bg_alt": "#071009", "accent": "#00ff6a", "accent2": "#37ffa8", "text": "#d8ffe4"}),
    ("grid-tile", concept_grid,
     {"bg": "#07040f", "bg_alt": "#0b0716", "accent": "#8a2be2", "accent2": "#e26bff", "text": "#f0eaff"}),
    ("chart-stack", concept_chart,
     {"bg": "#f4efe6", "bg_alt": "#e9e2d5", "accent": "#a4552b", "accent2": "#7c6a4f", "text": "#241f18"}),
]


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn, pal in CONCEPTS:
        img = fn(pal)
        for size in SS:
            out = os.path.join(OUT, "{}-{}.png".format(name, size))
            img.resize((size, size), Image.LANCZOS).save(out)
            print(out, os.path.getsize(out))


if __name__ == "__main__":
    main()
