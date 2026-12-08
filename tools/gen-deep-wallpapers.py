#!/usr/bin/env python3
"""Build-time wallpaper generator for the deep Arabic themes, 284 to 289.

These are not the catalogue scenes with an Arabic name on them. Each one is composed from Arabic and Islamic
design: a carved mashrabiya screen with light behind it, a girih tessellation built from real eight-fold geometry,
a manuscript page with its illumination and a Naskh text block, a square Kufic band laid out on a tile grid, a
horseshoe arcade with zellige, and a muqarnas vault.

Arabic letterforms are drawn with HarfBuzz shaping through Pillow's Raqm support, so the glyphs join and sit
right-to-left as Arabic does. Where the machine has no shaper the script refuses rather than drawing broken
letters.

    python3 tools/gen-deep-wallpapers.py [--only 284,285] [--size 2560x1440]
"""
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont, features

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "resources", "backgrounds")
NOTO = "/usr/share/fonts/truetype/noto"

# Each scene records the strip of the image its own artwork claims, in image fractions of the height. The layout and
# the legibility gate both read this, so a widget that strays into a theme's artwork strip fails the check instead of
# being noticed in a screenshot.
RESERVED = {}

THEMES = {
    284: dict(scene="MASHRABIYA_LIGHT", palette=dict(bg="#0E0B07", panel="#1C1509", accent="#D9A441", alt="#8C5A2B", text="#FBF3E2")),
    285: dict(scene="GIRIH_CONSTELLATION", palette=dict(bg="#070A14", panel="#101A2E", accent="#7DD3FC", alt="#C4B5FD", text="#F2F7FF")),
    286: dict(scene="NASKH_MANUSCRIPT", palette=dict(bg="#12100A", panel="#1F1A10", accent="#E8C87A", alt="#9B2D2D", text="#FBF6E7")),
    287: dict(scene="KUFIC_HORIZON", palette=dict(bg="#0A0F0C", panel="#14201A", accent="#34D399", alt="#E2E8E4", text="#F3FBF7")),
    288: dict(scene="ANDALUSIAN_ARCH", palette=dict(bg="#0B0A12", panel="#1A1526", accent="#F0A868", alt="#7C6BD6", text="#FFF6EC")),
    289: dict(scene="MUQARNAS_DUSK", palette=dict(bg="#0A0710", panel="#181022", accent="#F5C77E", alt="#8E7CF0", text="#FFF7EE")),
}

ARABIC_WORDS = {
    284: "\u0646\u0648\u0631",                      # light
    285: "\u0627\u0644\u062b\u0631\u064a\u0627",      # the Pleiades
    286: "\u0628\u0633\u0645 \u0627\u0644\u0644\u0647",  # the opening of a manuscript
    287: "\u0627\u0644\u0623\u0641\u0642",            # the horizon
    288: "\u0627\u0644\u062d\u0645\u0631\u0627\u0621",  # the Alhambra's red one
    289: "\u0645\u0642\u0631\u0646\u0635\u0627\u062a",  # muqarnas
}


def hex2rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def shade(c, f):
    return tuple(max(0, min(255, int(c[i] * f))) for i in range(3))


def gradient(size, top, bottom):
    w, h = size
    img = Image.new("RGB", (1, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        d.point((0, y), mix(top, bottom, y / max(1, h - 1)))
    return img.resize((w, h))


def glow(img, centre, radius, colour, strength=0.55):
    w, h = img.size
    layer = Image.new("RGB", (w, h), (0, 0, 0))
    d = ImageDraw.Draw(layer)
    steps = 26
    for i in range(steps, 0, -1):
        r = radius * i / steps
        a = strength * (1 - i / steps) ** 1.7
        d.ellipse([centre[0] - r, centre[1] - r * 0.72, centre[0] + r, centre[1] + r * 0.72],
                  fill=tuple(int(c * a) for c in colour))
    return Image.fromarray(_add(img, layer))


def _add(a, b):
    import numpy as np
    x = np.asarray(a).astype("int16") + np.asarray(b).astype("int16")
    return np.clip(x, 0, 255).astype("uint8")


def vignette(img, strength=0.45):
    w, h = img.size
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    d.ellipse([-w * 0.25, -h * 0.35, w * 1.25, h * 1.35], fill=255)
    mask = mask.filter(ImageFilter.GaussianBlur(w // 14))
    dark = Image.new("RGB", (w, h), (0, 0, 0))
    return Image.composite(img, dark, mask.point(lambda v: int(255 - (255 - v) * strength)))


def grain(img, amount=6):
    import numpy as np
    arr = np.asarray(img).astype("int16")
    rnd = np.random.default_rng(7)
    noise = rnd.integers(-amount, amount + 1, arr.shape[:2])[:, :, None]
    return Image.fromarray(np.clip(arr + noise, 0, 255).astype("uint8"))


def arabic(font_path, size, text):
    """Draws Arabic with shaping: the letters join and run right to left, as the script requires."""
    if not features.check("raqm"):
        raise SystemExit("this machine has no text shaper, so Arabic would be drawn as disconnected letters")
    return ImageFont.truetype(font_path, size)


def draw_arabic(img, xy, text, font, fill, anchor="mm"):
    d = ImageDraw.Draw(img)
    d.text(xy, text, font=font, fill=fill, anchor=anchor, direction="rtl", language="ar")
    return img


# ------------------------------------------------------------------ scenes

def scene_mashrabiya_light(size, p, rnd):
    w, h = size
    img = gradient(size, shade(hex2rgb(p["bg"]), 2.1), shade(hex2rgb(p["bg"]), 0.7))
    img = glow(img, (w * 0.74, h * 0.38), min(w, h) * 0.62, hex2rgb(p["accent"]), 0.9)
    # the screen is a carved panel: dark wood bars with light coming through the openings
    cell = max(120, w // 15)
    panel = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(panel)
    wood = hex2rgb(p["alt"])
    for gy in range(-1, h // cell + 2):
        for gx in range(-1, w // cell + 2):
            cx, cy = gx * cell + cell / 2, gy * cell + cell / 2
            # an eight-point star opening with a square frame around it, cut through the wood
            star = [(cx + math.cos(k * math.pi / 4) * cell * 0.40, cy + math.sin(k * math.pi / 4) * cell * 0.40)
                    for k in range(8)]
            inner = [(cx + math.cos(k * math.pi / 4 + math.pi / 4) * cell * 0.24,
                      cy + math.sin(k * math.pi / 4 + math.pi / 4) * cell * 0.24) for k in range(8)]
            d.polygon(star, fill=(0, 0, 0, 0))
            d.line(star + [star[0]], fill=shade(wood, 1.6) + (235,), width=max(4, cell // 14))
            d.polygon(inner, fill=shade(wood, 0.55) + (235,))
            d.line(inner + [inner[0]], fill=shade(wood, 1.35) + (255,), width=max(2, cell // 26))
            d.rectangle([cx - cell / 2, cy - cell / 2, cx + cell / 2, cy + cell / 2],
                        outline=shade(wood, 1.15) + (215,), width=max(3, cell // 22))
    panel = panel.filter(ImageFilter.GaussianBlur(0.8))
    img = Image.alpha_composite(img.convert("RGBA"), panel).convert("RGB")
    # a carved frame, so the screen reads as a screen rather than a texture
    d = ImageDraw.Draw(img)
    m = int(min(w, h) * 0.06)
    d.rectangle([m, m, w - m, h - m], outline=shade(wood, 1.5), width=10)
    d.rectangle([m + 18, m + 18, w - m - 18, h - m - 18], outline=shade(wood, 0.9), width=4)
    font = arabic(os.path.join(NOTO, "NotoNaskhArabic-Bold.ttf"), int(min(w, h) * 0.15), ARABIC_WORDS[284])
    draw_arabic(img, (w * 0.5, h * 0.46), ARABIC_WORDS[284], font, hex2rgb(p["text"]))
    return img


def scene_girih_constellation(size, p, rnd):
    w, h = size
    img = gradient(size, hex2rgb(p["panel"]), hex2rgb(p["bg"]))
    img = glow(img, (w * 0.5, h * 0.42), min(w, h) * 0.5, hex2rgb(p["alt"]), 0.5)
    d = ImageDraw.Draw(img)
    ink = hex2rgb(p["accent"])
    alt = hex2rgb(p["alt"])
    step = max(120, w // 12)
    for gy in range(-1, h // step + 2):
        for gx in range(-1, w // step + 2):
            cx = gx * step + (step // 2 if gy % 2 else 0)
            cy = gy * step
            # eight-fold girih: two squares, one turned, plus the connecting star
            for rot in (0, math.pi / 4):
                pts = [(cx + math.cos(rot + k * math.pi / 4) * step * 0.44,
                        cy + math.sin(rot + k * math.pi / 4) * step * 0.44) for k in range(8)]
                d.polygon(pts, outline=ink, width=2)
            for k in range(8):
                a = k * math.pi / 4
                d.line([(cx, cy), (cx + math.cos(a) * step * 0.62, cy + math.sin(a) * step * 0.62)],
                       fill=alt, width=1)
            d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=alt)
    font = arabic(os.path.join(NOTO, "NotoKufiArabic-Black.ttf"), int(min(w, h) * 0.10), ARABIC_WORDS[285])
    draw_arabic(img, (w * 0.5, h * 0.5), ARABIC_WORDS[285], font, hex2rgb(p["text"]))
    return img


def scene_naskh_manuscript(size, p, rnd):
    w, h = size
    page = gradient(size, shade(hex2rgb(p["panel"]), 1.9), shade(hex2rgb(p["panel"]), 1.25))
    d = ImageDraw.Draw(page)
    gold = hex2rgb(p["accent"])
    red = hex2rgb(p["alt"])
    m = int(w * 0.26)
    # illumination frame: double rule with corner bosses
    for off, width in ((0, 5), (int(min(w, h) * 0.018), 2)):
        d.rectangle([m - off, m - off, w - m + off, h - m + off], outline=gold, width=width)
    for cx, cy in ((m, m), (w - m, m), (m, h - m), (w - m, h - m)):
        r = int(min(w, h) * 0.035)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=gold, width=4)
        d.ellipse([cx - r * 0.5, cy - r * 0.5, cx + r * 0.5, cy + r * 0.5], fill=shade(gold, 0.65))
    # ruled lines of a manuscript page, and a red rubric
    body_top = m + int(h * 0.16)
    lines = 7
    for i in range(lines):
        y = body_top + i * int(h * 0.075)
        d.line([(m * 1.4, y), (w - m * 1.4, y)], fill=shade(hex2rgb(p["text"]), 0.35), width=1)
    font_big = arabic(os.path.join(NOTO, "NotoNaskhArabic-Bold.ttf"), int(min(w, h) * 0.13), ARABIC_WORDS[286])
    draw_arabic(page, (w * 0.5, body_top - int(h * 0.09)), ARABIC_WORDS[286], font_big, red)
    font_body = arabic(os.path.join(NOTO, "NotoNaskhArabic-Regular.ttf"), int(min(w, h) * 0.040),
                       "\u0633\u0644\u0627\u0645")
    for i, line_text in enumerate(("\u0633\u0644\u0627\u0645", "\u0642\u0645\u0631", "\u0646\u0648\u0631",
                                   "\u0635\u0628\u0627\u062d")):
        draw_arabic(page, (w * 0.5, body_top + int(h * 0.02) + i * int(h * 0.075)), line_text, font_body,
                    shade(hex2rgb(p["text"]), 0.9))
    return page


def scene_kufic_horizon(size, p, rnd):
    RESERVED[287] = (0.53, 0.69)  # the band's own strip, in image fractions
    w, h = size
    img = gradient(size, shade(hex2rgb(p["bg"]), 2.4), hex2rgb(p["bg"]))
    ink = hex2rgb(p["accent"])
    alt = hex2rgb(p["alt"])
    # a low sun with a lit ground plane, so the band sits on a horizon rather than in a void
    img = glow(img, (w * 0.5, h * 0.62), min(w, h) * 0.70, ink, 0.45)
    d = ImageDraw.Draw(img)
    ground = Image.new("RGB", (w, int(h * 0.34)), shade(hex2rgb(p["bg"]), 0.6))
    img.paste(ground, (0, int(h * 0.72)))
    for i in range(18):
        y = int(h * 0.72) + int((h * 0.34) * (i / 18.0) ** 1.6)
        d.line([(0, y), (w, y)], fill=mix(ink, hex2rgb(p["bg"]), 0.75 - i * 0.03), width=1)
    # The square-Kufic band: square Kufic is built on a module grid, one module thick, so the word is laid on a
    # grid and only the modules its letters actually cover become tiles. Each tile is inset, which leaves the joints
    # showing and makes the band read as a mosaic of modules instead of the solid slab an uninset fill produced.
    # The pane shows only the middle of the image vertically: measured on a render, image y 0.34 lands at render
    # y 546 and the pane bottom sits near image y 0.65, so a band below the widget row belongs around 0.45.
    # Mapping measured from the render: the pane shows image y 0.14 to 0.65, the widget row sits at pane 0.44 to
    # 0.52 and the dock starts near pane 0.85, so the band belongs at image 0.53 to 0.69 to clear both.
    band_h = int(h * 0.16)
    band_y = int(h * 0.53)
    tile = max(9, band_h // 12)   # about one stroke wide, so the letter structure survives the grid
    font = arabic(os.path.join(NOTO, "NotoKufiArabic-Black.ttf"), int(band_h * 0.72), ARABIC_WORDS[287])
    mask = Image.new("L", (w, band_h), 0)
    ImageDraw.Draw(mask).text((w // 2, band_h // 2), ARABIC_WORDS[287], font=font, fill=255,
                              anchor="mm", direction="rtl", language="ar")
    lit = Image.new("RGB", (w, band_h))
    ld = ImageDraw.Draw(lit)
    for y in range(band_h):
        ld.line([(0, y), (w, y)], fill=mix(shade(ink, 1.30), ink, y / max(1, band_h - 1)))
    # The tiles are pasted straight onto the theme's own ground: a rectangular backing panel read as a hole
    # punched through the wallpaper, so the ground behind the band stays the wallpaper and only the modules are ink.
    img = glow(img, (w * 0.5, band_y + band_h * 0.5), band_h * 1.9, ink, 0.30)
    overlay = Image.new("RGBA", (w, band_h), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    for x in range(0, w, tile):
        for y in range(0, band_h, tile):
            cell = mask.crop((x, y, min(w, x + tile), min(band_h, y + tile)))
            if not cell.getbbox():
                continue
            if sum(cell.getdata()) / (255.0 * tile * tile) < 0.45:
                continue
            od.rectangle([x + 1, y + 1, x + tile - 2, y + tile - 2],
                         fill=lit.getpixel((min(w - 1, x + tile // 2), min(band_h - 1, y + tile // 2))) + (255,))
    img.paste(overlay, (0, band_y), overlay)
    d.rectangle([0, band_y - 3, w, band_y - 1], fill=shade(alt, 0.45))
    d.rectangle([0, band_y + band_h + 1, w, band_y + band_h + 3], fill=shade(alt, 0.45))
    return img


def scene_andalusian_arch(size, p, rnd):
    w, h = size
    img = gradient(size, hex2rgb(p["panel"]), shade(hex2rgb(p["bg"]), 0.8))
    img = glow(img, (w * 0.5, h * 0.78), min(w, h) * 0.8, hex2rgb(p["accent"]), 0.7)
    d = ImageDraw.Draw(img)
    stone = hex2rgb(p["alt"])
    gold = hex2rgb(p["accent"])
    # a deeper arcade behind, smaller and dimmer, so the wall has depth
    for row, (scale, dim, top) in enumerate(((0.62, 0.42, 0.16), (1.0, 1.0, 0.26))):
        arches = 5 if row else 7
        span = w / arches
        for i in range(arches):
            cx = span * (i + 0.5)
            radius = span * 0.40 * scale
            ytop = h * top
            body = Image.new("RGBA", size, (0, 0, 0, 0))
            bd = ImageDraw.Draw(body)
            bd.pieslice([cx - radius, ytop - radius * 0.30, cx + radius, ytop + radius * 1.70], 180, 360,
                        fill=shade(stone, dim) + (70,))
            bd.rectangle([cx - radius, ytop + radius * 0.70, cx + radius, h * 0.92], fill=shade(stone, dim) + (46,))
            bd.arc([cx - radius, ytop - radius * 0.30, cx + radius, ytop + radius * 1.70], 180, 360,
                   fill=mix(gold, stone, 1 - dim) + (235,), width=max(3, int(6 * scale)))
            bd.line([(cx - radius, ytop + radius * 0.70), (cx - radius, h * 0.92)],
                    fill=mix(gold, stone, 1 - dim) + (235,), width=max(3, int(6 * scale)))
            bd.line([(cx + radius, ytop + radius * 0.70), (cx + radius, h * 0.92)],
                    fill=mix(gold, stone, 1 - dim) + (235,), width=max(3, int(6 * scale)))
            img.paste(Image.alpha_composite(img.crop((0, 0, w, h)).convert("RGBA"), body).convert("RGB"), (0, 0))
    d = ImageDraw.Draw(img)
    # zellige band: filled diamonds in two colours, with a lit top edge
    tile = max(26, w // 64)
    y0 = int(h * 0.90)
    for gx in range(0, w, tile):
        for gy in range(y0, h, tile):
            lit = (gx // tile + gy // tile) % 2 == 0
            c = gold if lit else stone
            d.polygon([(gx + tile / 2, gy), (gx + tile, gy + tile / 2), (gx + tile / 2, gy + tile), (gx, gy + tile / 2)],
                      fill=shade(c, 0.55), outline=shade(c, 1.2))
    d.line([(0, y0), (w, y0)], fill=shade(gold, 1.3), width=3)
    font = arabic(os.path.join(NOTO, "NotoNaskhArabic-Bold.ttf"), int(min(w, h) * 0.085), ARABIC_WORDS[288])
    draw_arabic(img, (w * 0.5, h * 0.13), ARABIC_WORDS[288], font, hex2rgb(p["text"]))
    return img


def scene_muqarnas_dusk(size, p, rnd):
    w, h = size
    img = gradient(size, hex2rgb(p["bg"]), shade(hex2rgb(p["panel"]), 1.6))
    img = glow(img, (w * 0.5, h * 0.18), min(w, h) * 0.6, hex2rgb(p["alt"]), 0.6)
    d = ImageDraw.Draw(img)
    gold = hex2rgb(p["accent"])
    stone = hex2rgb(p["alt"])
    rows = 10
    for row in range(rows):
        y = h * (0.20 + row * 0.070)
        cellw = w / (5.5 + row * 1.5)
        n = int(w / cellw) + 3
        depth = row / (rows - 1)
        for i in range(n):
            x = i * cellw - (cellw * 0.3 if row % 2 else 0)
            # a niche: pointed arch filled with a vertical gradient, darker as the vault goes down
            body = Image.new("RGBA", size, (0, 0, 0, 0))
            bd = ImageDraw.Draw(body)
            top = shade(stone, 1.15 - depth * 0.55)
            bottom = shade(stone, 0.65 - depth * 0.35)
            for step in range(12):
                t = step / 11.0
                yy = y + (cellw * 1.25) * t
                bd.rectangle([x + cellw * 0.06, yy, x + cellw * 0.94, yy + cellw * 0.12],
                             fill=mix(top, bottom, t) + (210,))
            bd.pieslice([x + cellw * 0.06, y - cellw * 0.34, x + cellw * 0.94, y + cellw * 0.66], 180, 360,
                        fill=top + (220,))
            bd.arc([x + cellw * 0.06, y - cellw * 0.34, x + cellw * 0.94, y + cellw * 0.66], 180, 360,
                   fill=mix(gold, stone, 0.25 + depth * 0.5) + (240,), width=max(2, int(cellw * 0.045)))
            bd.line([(x + cellw * 0.5, y - cellw * 0.30), (x + cellw * 0.5, y + cellw * 1.2)],
                    fill=mix(gold, stone, 0.45) + (170,), width=1)
            img = Image.alpha_composite(img.convert("RGBA"), body).convert("RGB")
    font = arabic(os.path.join(NOTO, "NotoNaskhArabic-Regular.ttf"), int(min(w, h) * 0.085), ARABIC_WORDS[289])
    draw_arabic(img, (w * 0.5, h * 0.93), ARABIC_WORDS[289], font, hex2rgb(p["text"]))
    return img


SCENES = {
    "MASHRABIYA_LIGHT": scene_mashrabiya_light,
    "GIRIH_CONSTELLATION": scene_girih_constellation,
    "NASKH_MANUSCRIPT": scene_naskh_manuscript,
    "KUFIC_HORIZON": scene_kufic_horizon,
    "ANDALUSIAN_ARCH": scene_andalusian_arch,
    "MUQARNAS_DUSK": scene_muqarnas_dusk,
}


def main():
    only = None
    size = (2560, 1440)
    args = sys.argv[1:]
    i = 0
    while i < len(args):
        if args[i] == "--only":
            only = {int(x) for x in args[i + 1].split(",")}
            i += 2
            continue
        if args[i] == "--size":
            w, h = args[i + 1].split("x")
            size = (int(w), int(h))
            i += 2
            continue
        i += 1
    os.makedirs(OUT, exist_ok=True)
    reserved = {}
    for number, theme in sorted(THEMES.items()):
        if only and number not in only:
            continue
        rnd = random.Random(number * 7919)
        scene = SCENES[theme["scene"]]
        img = scene(size, theme["palette"], rnd)
        img = vignette(img, 0.35)
        img = grain(img, 4)
        path = os.path.join(OUT, "%d.jpg" % number)
        if number in RESERVED:
            reserved[number] = RESERVED[number]
        img.convert("RGB").save(path, quality=92, optimize=True)
        print("wrote", path, img.size)
    if reserved:
        sidecar = os.path.join(ROOT, "tools", "theme-artwork.json")
        with open(sidecar, "w", encoding="utf-8") as fh:
            import json
            json.dump({"note": "strips of the wallpaper each theme's artwork claims, as fractions of image height",
                       "reserved": {str(k): v for k, v in sorted(reserved.items())}}, fh, indent=1)
        print("wrote", sidecar)


if __name__ == "__main__":
    main()
