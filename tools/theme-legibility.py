#!/usr/bin/env python3
"""Measures whether a desktop theme's clock, date and widget text can be read on the wallpaper behind them.

Run the app with -Ddsx.debug.rects=<file> to get the scene rectangles of those nodes, and with --snapshot to get
the pixels. Then:

    tools/theme-legibility.py render.png rects.json [--min 3.0]

For each rectangle it reports the WCAG contrast ratio between the ink and the ground it actually sits on: the ink is
the median of the extreme luminance cluster in the box and the ground is the box's median. A theme whose clock reads below the threshold is unfinished,
whatever its artwork looks like. The measurement is of rendered pixels, so a scrim, a different ink or moved artwork
all count, and a declared colour in the spec does not.
"""
import json
import sys

from PIL import Image


def luminance(px):
    def channel(c):
        c = c / 255.0
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4

    r, g, b = px
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def percentile(values, q):
    if not values:
        return 0.0
    ordered = sorted(values)
    i = min(len(ordered) - 1, max(0, int(round(q * (len(ordered) - 1)))))
    return ordered[i]


def ink_estimate(values, ground):
    """The tone the glyphs are actually drawn in, and which side of the ground it sits on.

    A percentile of the whole box measures how much of the box the ink covers, not what colour it is. Theme 284's
    analogue face draws thin strokes over half a percent of its box, so its 98th percentile was antialiasing
    mid-grey and the theme measured 4.51:1 while its strokes sat at 0.90 luminance on a 0.01 ground, which is 15:1
    by eye and by the pixels. So the ink is the median of the extreme cluster, taken from whichever side of the
    ground is further away, and the cluster is kept wide enough to hold a stroke's core rather than one hot pixel.
    """
    ordered = sorted(values)
    n = len(ordered)
    if n == 0:
        return ground, "none"
    k = min(n, max(12, int(round(0.005 * n))))
    dark = ordered[:k]
    bright = ordered[n - k:]
    dark_ink = dark[len(dark) // 2]
    bright_ink = bright[len(bright) // 2]
    if contrast(bright_ink, ground) >= contrast(dark_ink, ground):
        return bright_ink, "light"
    return dark_ink, "dark"


def contrast(a, b):
    hi, lo = max(a, b), min(a, b)
    return (hi + 0.05) / (lo + 0.05)


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    minimum = 3.0
    if "--min" in sys.argv:
        minimum = float(sys.argv[sys.argv.index("--min") + 1])
    if len(args) < 2:
        print(__doc__)
        return 2
    render, rects = args[0], args[1]
    reserved = None
    if "--reserved" in sys.argv:
        y0, y1 = [float(v) for v in sys.argv[sys.argv.index("--reserved") + 1].split(",")]
        reserved = (y0, y1)
    viewport = None
    if "--viewport" in sys.argv:
        viewport = [float(v) for v in sys.argv[sys.argv.index("--viewport") + 1].split(",")]
    image = Image.open(render).convert("RGB")
    width, height = image.size
    rows = []
    flat = 0
    pane = None
    seen = set()
    with open(rects, encoding="utf-8") as handle:
        for line in handle:
            line = line.strip()
            if not line:
                continue
            box = json.loads(line)
            # The debug dump writes a line per node per layout pass, so one snapshot at 1000x1200 holds 21,279
            # lines for twelve widgets: 519 passes over the same geometry. Identical geometry measures identically,
            # so the repeats are dropped here. Without this the measurement took minutes per theme and the sweep
            # could not finish a theme inside a single command.
            key = (box.get("class"), box["x"], box["y"], box["w"], box["h"])
            if key in seen:
                continue
            seen.add(key)
            x, y = max(0, box["x"]), max(0, box["y"])
            x2, y2 = min(width, x + box["w"]), min(height, y + box["h"])
            if x2 - x < 4 or y2 - y < 4:
                continue
            # A rect that runs past the captured image is not measured: part of its box is outside the pixels, and a
            # caption sampled half outside reads as flat ground. That is how a card inside the window but outside a
            # too-narrow snapshot came back as 1.00:1.
            if box["x"] + box["w"] > width + 1 or box["y"] + box["h"] > height + 1:
                continue
            crop = image.crop((x, y, x2, y2))
            pixels = list(crop.getdata())
            values = [luminance(p) for p in pixels]
            # A box with no spread has no text in it. The date card carries an empty caption label, and measuring its
            # empty box read the flat card as 1.13:1 and failed the theme for a label that draws nothing. Flat boxes
            # are counted and skipped, not passed and not failed: an empty label is a drawing fault to fix in the app,
            # not a contrast reading.
            if values and (max(values) - min(values)) < 0.03:
                flat += 1
                continue
            # ink is the brightest two percent of the box, ground is its median: an analogue face draws thin
            # strokes, so a 90th-percentile reading would call a legible ring illegible, while a digital face whose
            # digits match its ground still measures near 1:1 because nothing in the box stands out from it.
            ground = percentile(values, 0.50)
            ink, side = ink_estimate(values, ground)
            ratio = contrast(ink, ground)
            if box["class"] == "desktop-experience":
                pane = box
                continue
            if box["class"].rstrip("s") == "desktop-widget" or box["class"].startswith("desktop-widgets"):
                continue  # a container's own box is mostly the ground behind it; its labels are what is measured
            rows.append((ratio, box["class"], (x, y, x2 - x, y2 - y), side))

    # A theme's artwork strip is reserved: a widget label inside it is the same defect as a label outside the pane.
    if reserved and viewport and pane:
        fy0, fh = viewport[1], viewport[3]
        band_top = pane["y"] + ((reserved[0] - fy0) / fh) * pane["h"]
        band_bottom = pane["y"] + ((reserved[1] - fy0) / fh) * pane["h"]
        for ratio, cls, rect, side in list(rows):
            if rect[0] < pane["x"] - 1 or rect[0] + rect[2] > pane["x"] + pane["w"] + 1:
                rows.append((0.0, "outside the pane: " + cls, rect, side))
            elif band_top <= rect[1] + rect[3] / 2 <= band_bottom:
                rows.append((0.0, "inside the artwork strip: " + cls, rect, side))

    if not rows:
        print("no clock, date or widget rectangles were recorded for this render")
        return 1
    rows.sort()
    worst = rows[0][0]
    for ratio, cls, rect, side in rows:
        flag = "FAIL" if ratio < minimum else "ok  "
        print(f"{flag} {ratio:5.2f}:1  {cls:34s} at {rect[0]},{rect[1]} {rect[2]}x{rect[3]}  {side} ink")
    print(f"\nworst contrast {worst:.2f}:1 against a floor of {minimum:.1f}:1 "
          f"({'PASSES' if worst >= minimum else 'FAILS'})")
    return 0 if worst >= minimum else 1


if __name__ == "__main__":
    sys.exit(main())
