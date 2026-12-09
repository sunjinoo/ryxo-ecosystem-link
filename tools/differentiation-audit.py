#!/usr/bin/env python3
"""Differentiation audit for RYXO desktop themes and their wallpapers.

Two independent checks:

1. Themes. Every theme is a combination of palette, clock style, dock style, layout,
   widget set, visualiser, motion and wallpaper scene. Two themes that share most of
   that read as relatives even when their names differ, so the audit scores every pair
   and names the attributes that make them look alike.

2. Wallpapers. Each theme's generated image is reduced to a 16x16 difference hash, which
   captures composition rather than colour, and every pair is compared. A pair that hashes
   close together is the same picture with a different tint, which is exactly what the
   owner said must not happen.

Output: a markdown report plus machine-readable JSON.
"""
import argparse
import importlib.util
import itertools
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# weight of each attribute in the theme score; the weights sum to 1.0
WEIGHTS = {
    "palette": 0.26,
    "clock": 0.16,
    "dock": 0.10,
    "layout": 0.12,
    "viz": 0.10,
    "motion": 0.06,
    "scene": 0.10,
    "widgets": 0.10,
}


def load_design():
    spec = importlib.util.spec_from_file_location("theme_design", os.path.join(ROOT, "tools", "theme-design.py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod.DESIGN


def srgb_to_lab(hex_colour):
    h = hex_colour.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4))

    def lin(c):
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4

    r, g, b = lin(r), lin(g), lin(b)
    x = (r * 0.4124 + g * 0.3576 + b * 0.1805) / 0.95047
    y = (r * 0.2126 + g * 0.7152 + b * 0.0722) / 1.00000
    z = (r * 0.0193 + g * 0.1192 + b * 0.9505) / 1.08883

    def f(t):
        return t ** (1 / 3) if t > 0.008856 else 7.787 * t + 16 / 116

    fx, fy, fz = f(x), f(y), f(z)
    return (116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))


def palette_distance(p1, p2):
    """Mean CIE76 distance between the five palette colours, normalised so 0 is identical."""
    total = 0.0
    for a, b in zip(p1, p2):
        la, lb = srgb_to_lab(a), srgb_to_lab(b)
        total += sum((x - y) ** 2 for x, y in zip(la, lb)) ** 0.5
    return (total / len(p1)) / 100.0


def theme_similarity(a, b):
    """0 identical, 1 unrelated. Also returns the attributes that make the pair read alike."""
    parts = {}
    parts["palette"] = 1.0 - min(1.0, palette_distance(a["palette"], b["palette"]))
    for key in ("clock", "dock", "layout", "viz", "motion", "scene"):
        parts[key] = 1.0 if a[key] == b[key] else 0.0
    wa, wb = set(a["widgets"]), set(b["widgets"])
    parts["widgets"] = len(wa & wb) / max(1, len(wa | wb))
    score = sum(WEIGHTS[k] * parts[k] for k in WEIGHTS)
    shared = [k for k in ("clock", "dock", "layout", "viz", "motion", "scene") if parts[k] == 1.0]
    if parts["widgets"] >= 0.8:
        shared.append("widgets")
    if parts["palette"] >= 0.72:
        shared.append("palette")
    return score, shared


def dhash(path, size=16):
    from PIL import Image
    img = Image.open(path).convert("L").resize((size + 1, size), Image.LANCZOS)
    px = list(img.getdata())
    bits = 0
    n = 0
    for row in range(size):
        for col in range(size):
            left = px[row * (size + 1) + col]
            right = px[row * (size + 1) + col + 1]
            bits = (bits << 1) | (1 if left > right else 0)
            n += 1
    return bits, n


def hamming(a, b):
    return bin(a ^ b).count("1")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--theme-threshold", type=float, default=0.72,
                    help="theme pairs at or above this score are reported")
    ap.add_argument("--wallpaper-threshold", type=int, default=14,
                    help="wallpaper pairs at or below this many differing hash bits are reported")
    ap.add_argument("--json-out", default=os.path.join(ROOT, "build", "differentiation-audit.json"))
    ap.add_argument("--md-out", default=os.path.join(ROOT, "build", "differentiation-audit.md"))
    args = ap.parse_args()

    design = load_design()
    numbers = sorted(design)
    # the design registry is a mirror of the app's theme list, so a theme added to the app and not here would
    # be silently left out of the audit and the report would vouch for a subset. Refuse that instead.
    import re
    src = open(os.path.join(ROOT, "app", "src", "main", "java", "com", "dsx", "desktop", "DesktopThemes.java"),
               encoding="utf-8").read()
    in_app = {int(m) for m in re.findall(r"DesktopThemeSpec\.builder\((\d+),", src)}
    if in_app != set(numbers):
        print("audit refused: the app has themes %s that the design registry does not, or the reverse"
              % sorted(in_app.symmetric_difference(set(numbers))))
        sys.exit(2)
    theme_pairs = []
    for i, j in itertools.combinations(numbers, 2):
        score, shared = theme_similarity(design[i], design[j])
        if score >= args.theme_threshold:
            theme_pairs.append({"a": i, "b": j, "score": round(score, 3), "shared": shared,
                                "name_a": design[i].get("name"), "name_b": design[j].get("name")})
    theme_pairs.sort(key=lambda r: -r["score"])

    # wallpapers
    bg = os.path.join(ROOT, "app", "resources", "backgrounds")
    hashes = {}
    for n in numbers:
        path = os.path.join(bg, "%02d.jpg" % n)
        if os.path.isfile(path):
            hashes[n] = dhash(path)[0]
    wall_pairs = []
    for i, j in itertools.combinations(sorted(hashes), 2):
        d = hamming(hashes[i], hashes[j])
        if d <= args.wallpaper_threshold:
            wall_pairs.append({"a": i, "b": j, "bits": d,
                               "scene_a": design[i]["scene"], "scene_b": design[j]["scene"]})
    wall_pairs.sort(key=lambda r: r["bits"])

    # attribute spread, so the report can show how much variety actually exists
    spread = {}
    for key in ("clock", "dock", "layout", "viz", "motion", "scene", "category"):
        vals = [design[n][key] for n in numbers]
        spread[key] = {"distinct": len(set(vals)), "of": len(vals)}
    scenes = {}
    for n in numbers:
        scenes.setdefault(design[n]["scene"], []).append(n)

    out = {
        "themes": len(numbers),
        "theme_threshold": args.theme_threshold,
        "theme_pairs": theme_pairs,
        "wallpaper_threshold": args.wallpaper_threshold,
        "wallpaper_pairs": wall_pairs,
        "wallpapers_compared": len(hashes),
        "attribute_spread": spread,
        "scene_use": {k: v for k, v in sorted(scenes.items(), key=lambda kv: -len(kv[1]))},
    }
    os.makedirs(os.path.dirname(args.json_out), exist_ok=True)
    with open(args.json_out, "w", encoding="utf-8") as fh:
        json.dump(out, fh, indent=2)

    lines = ["# Differentiation audit", "",
             "Themes compared: %d. Wallpapers compared: %d." % (len(numbers), len(hashes)), "",
             "## How much variety exists", "",
             "| attribute | distinct values | themes |", "| --- | --- | --- |"]
    for key, s in spread.items():
        lines.append("| %s | %d | %d |" % (key, s["distinct"], s["of"]))
    lines += ["", "## Scene reuse", "", "| scene | themes |", "| --- | --- |"]
    for scene, ns in sorted(scenes.items(), key=lambda kv: -len(kv[1])):
        lines.append("| %s | %s |" % (scene, ", ".join("%02d" % n for n in ns)))
    lines += ["", "## Theme pairs that still read as relatives (score >= %.2f)" % args.theme_threshold, ""]
    if theme_pairs:
        lines += ["| theme A | theme B | score | what makes them look alike |", "| --- | --- | --- | --- |"]
        for r in theme_pairs:
            lines.append("| %02d | %02d | %.3f | %s |" % (r["a"], r["b"], r["score"], ", ".join(r["shared"])))
    else:
        lines.append("None.")
    lines += ["", "## Wallpaper pairs that are the same picture (hash distance <= %d bits)" % args.wallpaper_threshold, ""]
    if wall_pairs:
        lines += ["| theme A | theme B | bits | scenes |", "| --- | --- | --- | --- |"]
        for r in wall_pairs:
            lines.append("| %02d | %02d | %d | %s / %s |" % (r["a"], r["b"], r["bits"], r["scene_a"], r["scene_b"]))
    else:
        lines.append("None.")
    with open(args.md_out, "w", encoding="utf-8") as fh:
        fh.write("\n".join(lines) + "\n")

    print("themes=%d  theme_pairs=%d  wallpaper_pairs=%d" % (len(numbers), len(theme_pairs), len(wall_pairs)))
    print("distinct: " + ", ".join("%s=%d" % (k, v["distinct"]) for k, v in spread.items()))
    print("top theme pairs:")
    for r in theme_pairs[:10]:
        print("  %02d ~ %02d  %.3f  %s" % (r["a"], r["b"], r["score"], ",".join(r["shared"])))
    print("closest wallpaper pairs:")
    for r in wall_pairs[:10]:
        print("  %02d ~ %02d  %d bits  %s / %s" % (r["a"], r["b"], r["bits"], r["scene_a"], r["scene_b"]))


if __name__ == "__main__":
    main()
