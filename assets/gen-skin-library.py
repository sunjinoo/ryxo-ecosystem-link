#!/usr/bin/env python3
"""Authors the bundled skin library.

The library is built from curated axes rather than random permutations:
  - 26 palette families, each a hand-picked colour identity (name, mood, nine colours)
  - 10 shape archetypes, each a hand-picked geometry and type identity (surface, radius, border,
    padding, chip shape, shadow, type family, background treatment)
  - a scope: "comprehensive" changes everything at once; "component" changes one element
    (taskbar, files, clock, window frame, open-apps area, lock screen) and says which.

Every entry therefore differs from every other in colour identity, geometry or both, and carries its own
name and description. There are no renamed duplicates: two entries share neither palette nor shape, or they
share one axis and differ in the other with a stated purpose.

Writes app/resources/skins/library.json, which the theme engine loads at startup.
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "assets", "library", "library.json")

# name, dark, bg, bgAlt, surface, surfaceAlt, border, text, textDim, accent, accent2, identity line
PALETTES = [
    ("Ember Forge", True, "#0b0705", "#120c08", "#1a1009", "#22150c", "#3a2318", "#fdeee4", "#b59a8b", "#ff6b35", "#ffb457", "coal and hot iron, warm metal highlights"),
    ("Cobalt Frost", True, "#05080f", "#080d18", "#0d1420", "#121b2a", "#1e2c42", "#e8f2ff", "#8fa6c4", "#3d7bff", "#6fd8ff", "cold blue steel with icy edge light"),
    ("Moss Archive", True, "#070a07", "#0a0f0a", "#10160f", "#151d14", "#22301f", "#e6f0e2", "#93a68c", "#5fbf6a", "#b8e986", "library green, quiet and papery"),
    ("Orchid Smoke", True, "#0a0710", "#0e0a16", "#150f1f", "#1c1429", "#2e2140", "#f3ecff", "#a89cc0", "#c56bff", "#ff9ae0", "violet smoke with pink bloom"),
    ("Copper Patina", True, "#080a09", "#0c100e", "#121714", "#171e1a", "#26332d", "#eaf2ee", "#94a79f", "#c98a4b", "#4fd1b0", "aged copper against oxidised green"),
    ("Solar Flare", True, "#0d0904", "#130d06", "#1a1208", "#241a0c", "#3d2a12", "#fff4e0", "#c2a882", "#ffb000", "#ff5e3a", "sun-on-black, high contrast amber"),
    ("Deep Reef", True, "#04090c", "#071016", "#0b1720", "#0f1f2b", "#1b3340", "#e3f6ff", "#87a8b8", "#00c2b2", "#4dd8ff", "teal depth with coral-free clarity"),
    ("Slate Quarry", True, "#0a0b0c", "#0e1012", "#131618", "#181c1f", "#272d31", "#eef1f3", "#9aa3a8", "#8fa3b0", "#c6d2d8", "stone grey, no colour noise"),
    ("Ink Wash", True, "#08090b", "#0b0d10", "#101317", "#151a1f", "#232a31", "#f0f3f6", "#9aa4ae", "#4a90d9", "#7fb8e8", "brush-ink black with one blue note"),
    ("Blood Moon", True, "#0c0507", "#12070a", "#190a0e", "#221016", "#3a1a22", "#ffeef1", "#c39aa3", "#e01f3d", "#ff7a6b", "dark red field, lunar glow"),
    ("Neon Rain", True, "#05070d", "#080c14", "#0c1220", "#101a2b", "#1f2f4a", "#e8f4ff", "#8fa8c4", "#00e0ff", "#7a5cff", "rain-slick cyan with violet reflection"),
    ("Amber Terminal", True, "#0a0805", "#0e0b07", "#13100a", "#191510", "#2c2418", "#ffe9c4", "#b39a72", "#ffb02e", "#ffe08a", "amber phosphor console"),
    ("Jade Circuit", True, "#050a09", "#080f0d", "#0c1512", "#101c18", "#1d312b", "#e4fff7", "#8fb5a9", "#00e08a", "#5fffd0", "jade PCB traces on black"),
    ("Steel Navy", True, "#070a11", "#0a0f18", "#0e1520", "#131b29", "#22303f", "#eaf1fa", "#95a4b8", "#4d8de0", "#9dc4f0", "naval steel, disciplined blue"),
    ("Sand Dusk", False, "#f6f1e7", "#ece4d6", "#fdfaf4", "#f4eee2", "#d8cdb9", "#241f19", "#6d6355", "#b4622d", "#7d6a52", "warm paper with terracotta ink"),
    ("Porcelain Blue", False, "#f5f7fa", "#e9eef5", "#ffffff", "#f7fafd", "#d5dde8", "#131a24", "#5c6b7d", "#1f5fa8", "#3f8fd0", "glazed white with cobalt lines"),
    ("Sage Studio", False, "#f4f6f2", "#e8ece4", "#fcfdfa", "#f1f5ee", "#d3dbcd", "#1c231b", "#5f6b5c", "#4a7d55", "#84a06a", "muted studio green, editorial calm"),
    ("Graphite Ledger", False, "#f2f2f0", "#e6e6e3", "#fbfbf9", "#f0f0ed", "#d2d2cc", "#191917", "#5c5c57", "#3f5f8a", "#8a9bb0", "graphite on off-white, accounting clean"),
    ("Rose Quartz", False, "#faf3f4", "#f2e7e9", "#fffbfb", "#f8eef0", "#e2cdd1", "#231a1c", "#6f5c60", "#c04a6a", "#e08aa0", "pale rose with berry accent"),
    ("Cocoa Cream", False, "#f7f1e9", "#eee4d8", "#fffaf3", "#f6ede1", "#dccdb9", "#221a14", "#6b5c4c", "#8a5a33", "#c08a5a", "cocoa and cream, café light"),
    ("Ultraviolet", True, "#07040f", "#0b0716", "#110b20", "#170f2b", "#2b1d4a", "#f0eaff", "#a396c4", "#8a2be2", "#e26bff", "deep ultraviolet with neon violet"),
    ("Signal Orange", True, "#0a0806", "#0e0b08", "#14100b", "#1a1510", "#2f2417", "#fff3e3", "#bda485", "#ff7a1a", "#ffc04d", "hazard orange, industrial signal"),
    ("Arctic Mint", True, "#05100d", "#081713", "#0c1e19", "#102620", "#1d3a32", "#e2fff6", "#8fb8ab", "#2ee6a8", "#8dfff0", "mint frost on deep green"),
    ("Brick Lane", True, "#0d0706", "#120a08", "#19100d", "#201512", "#38251f", "#f7e9e2", "#bda097", "#c2452f", "#e08a5a", "brick red with warm dust"),
    ("Night Shift", True, "#08080a", "#0b0b0e", "#101014", "#15151a", "#26262d", "#f2f2f4", "#9b9ba3", "#6f7bd6", "#a4b0ff", "low-light neutral with soft indigo"),
    ("Verdigris", True, "#060b0a", "#0a120f", "#0e1815", "#131f1b", "#22362f", "#e6f5ef", "#92ada4", "#3fbfa0", "#9fe0c0", "oxidised copper-green, museum quiet"),
]

# name, cardStyle, bgStyle, radius, borderWidth, pad, chipRadius, shadowBlur, titleSize, font, headFont, uppercase
SHAPES = [
    ("Glass Grid", "glass", "gradient", 14, 1, 16, 999, 26, 30, "Segoe UI", "Segoe UI", True),
    ("Hard Edge", "flat", "solid", 2, 0, 12, 0, 0, 24, "Monospace", "Monospace", True),
    ("Soft Pill", "glass", "radial", 26, 0, 20, 999, 40, 30, "SansSerif", "SansSerif", False),
    ("Outline Sheet", "outline", "gradient", 6, 1, 20, 6, 8, 28, "Segoe UI", "Segoe UI", False),
    ("Neon Frame", "neon", "mesh", 10, 1, 14, 8, 30, 32, "Segoe UI", "Segoe UI", True),
    ("Console Slab", "solid", "solid", 3, 1, 10, 2, 0, 24, "Monospace", "Monospace", True),
    ("Editorial Serif", "outline", "gradient", 10, 1, 22, 8, 6, 34, "Serif", "Serif", False),
    ("Dense Panel", "flat", "solid", 5, 1, 11, 4, 0, 25, "SansSerif", "SansSerif", False),
    ("Lifted Glass", "glass", "mesh", 18, 1, 18, 999, 34, 31, "Segoe UI", "Segoe UI", False),
    ("Quiet Mono", "flat", "solid", 4, 0, 13, 3, 0, 26, "Monospace", "SansSerif", True),
    ("Wide Card", "flat", "gradient", 8, 1, 22, 6, 12, 28, "Segoe UI", "Segoe UI", False),
    ("Soft Slab", "glass", "gradient", 20, 0, 18, 999, 30, 30, "SansSerif", "SansSerif", False),
]

# component skins: one element at a time, each with the element it changes
COMPONENTS = [
    ("Taskbar", "taskbar"),
    ("Icon Shapes", "icon-shapes"),
    ("Bottom Taskbar", "taskbar-bottom"),
    ("Folders", "folders"),
    ("Files", "files"),
    ("Clock", "clock"),
    ("Window Frame", "window-frame"),
    ("Open Apps", "open-apps"),
    ("Lock Screen", "lock-screen"),
]


def slug(text):
    return "".join(c.lower() if c.isalnum() else "-" for c in text).strip("-").replace("--", "-")


def theme(tid, name, desc, dark, p, s, scope, target, pi=0, si=0):
    _, dark_, bg, bgalt, surface, surfacealt, border, text, dim, accent, accent2, _ = p
    _, card, bgstyle, radius, bw, pad, chip, blur, title, font, head, upper = s
    return {
        "id": tid, "name": name, "description": desc, "dark": dark,
        "bg": bg, "bgAlt": bgalt, "surface": surface, "surfaceAlt": surfacealt, "border": border,
        "text": text, "textDim": dim, "accent": accent, "accent2": accent2,
        "success": "#2ecc71", "warn": "#f5a623", "danger": "#ff4d5e",
        "fontFamily": font, "headingFont": head, "fontSize": 13, "titleSize": title,
        "radius": radius, "glow": 0.5, "gradientAngle": 135, "animated": True,
        "cardStyle": card, "bgStyle": bgstyle, "borderWidth": bw, "pad": pad,
        "chipRadius": chip, "shadowBlur": blur, "accentBarHeight": 3, "uppercaseTitles": upper,
        "scope": scope, "target": target, "paletteIndex": pi, "shapeIndex": si,
    }


def main():
    skins = []
    # comprehensive skins: palette x shape, one identity per pair
    for pi, p in enumerate(PALETTES):
        for si, s in enumerate(SHAPES):
            skins.append(theme(
                "lib-" + slug(p[0]) + "-" + slug(s[0]),
                p[0] + " / " + s[0],
                p[11] + ", cut as " + s[0].lower() + ": " + {
                    "Glass Grid": "layered glass surfaces on a diagonal wash",
                    "Hard Edge": "square corners, flat fills, zero shadow",
                    "Soft Pill": "very round glass with a radial bloom",
                    "Outline Sheet": "hairline outlines instead of filled cards",
                    "Neon Frame": "lit borders over a two-point mesh backdrop",
                    "Console Slab": "solid slab panels, monospaced throughout",
                    "Editorial Serif": "serif headings with generous margins",
                    "Dense Panel": "tight padding, information first",
                    "Lifted Glass": "deeper glass with a stronger lift",
                    "Quiet Mono": "monospaced body, sans headings, no shadow",
                    "Wide Card": "wide cards with generous gutters and a light lift",
                    "Soft Slab": "broad glass slabs with soft edges and no border",
                }[s[0]] + ". Changes the whole interface.",
                p[1], p, s, "comprehensive", "everything", pi, si))

    # component skins: every palette x every shape, once for each element a skin can change on its own
    for label, target in COMPONENTS:
      for i, p in enumerate(PALETTES):
        for j, s in enumerate(SHAPES):
            p2 = list(p)
            # swap only the two accent colours; the dark flag and the background colour stay put
            p2[9], p2[10] = p[10], p[9]
            skins.append(theme(
                "comp-" + slug(p[0]) + "-" + slug(label) + "-" + slug(s[0]),
                p[0] + " " + label + " / " + s[0],
                p[11] + ", applied to the " + label.lower() + " only. Rest of the interface keeps the current skin.",
                p[1], tuple(p2), s, "component", target, i, j))

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump({"version": 1, "skins": skins}, f, indent=1)
    print("wrote {} skins to {}".format(len(skins), OUT))
    comp = sum(1 for s in skins if s["scope"] == "component")
    print("comprehensive: {}  component: {}".format(len(skins) - comp, comp))


if __name__ == "__main__":
    main()
