#!/usr/bin/env python3
"""Draws the cursor packs the Theme Studio ships.

Every cursor here is drawn by this script, so the packs are ours: no system cursor scheme is read, copied or changed,
and no third-party cursor artwork is redistributed. Each pack is a folder of PNGs plus a manifest that gives the hotspot
of each role, which is the point the mouse actually clicks on.

Run: python3 assets/gen-cursors.py
"""
import json
import os

from PIL import Image, ImageDraw

SIZE = 32
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "cursors")

PACKS = {
    # name: (fill, outline, accent)
    "obsidian": ((245, 247, 252, 255), (12, 14, 20, 255), (47, 129, 247, 255)),
    "paper": ((18, 20, 26, 255), (250, 250, 252, 255), (60, 90, 200, 255)),
    "neon": ((0, 229, 255, 255), (255, 0, 170, 255), (255, 255, 255, 255)),
    "gold": ((232, 190, 96, 255), (40, 28, 10, 255), (255, 245, 210, 255)),
}


def new():
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def arrow(fill, outline):
    img, d = new()
    pts = [(2, 2), (2, 22), (7, 17), (11, 27), (15, 25), (11, 15), (18, 15)]
    d.polygon(pts, fill=fill, outline=outline, width=2)
    return img, (2, 2)


def hand(fill, outline):
    img, d = new()
    # a simplified pointing hand: palm plus index finger
    d.rounded_rectangle((11, 12, 23, 26), radius=5, fill=fill, outline=outline, width=2)
    d.rounded_rectangle((11, 4, 15, 16), radius=2, fill=fill, outline=outline, width=2)
    d.line((15, 14, 15, 20), fill=outline, width=2)
    return img, (13, 4)


def busy(fill, outline):
    img, d = new()
    d.arc((5, 5, 27, 27), start=30, end=330, fill=outline, width=4)
    d.arc((9, 9, 23, 23), start=210, end=330, fill=fill, width=3)
    return img, (16, 16)


def text(fill, outline):
    img, d = new()
    d.line((16, 5, 16, 27), fill=outline, width=3)
    d.line((11, 5, 21, 5), fill=outline, width=3)
    d.line((11, 27, 21, 27), fill=outline, width=3)
    d.line((16, 8, 16, 24), fill=fill, width=1)
    return img, (16, 16)


def precision(fill, outline):
    img, d = new()
    d.ellipse((9, 9, 23, 23), outline=outline, width=2)
    d.line((16, 2, 16, 10), fill=outline, width=2)
    d.line((16, 22, 16, 30), fill=outline, width=2)
    d.line((2, 16, 10, 16), fill=outline, width=2)
    d.line((22, 16, 30, 16), fill=outline, width=2)
    d.ellipse((14, 14, 18, 18), fill=fill)
    return img, (16, 16)


def move(fill, outline):
    img, d = new()
    d.line((16, 4, 16, 28), fill=outline, width=2)
    d.line((4, 16, 28, 16), fill=outline, width=2)
    for pts in ([(16, 3), (12, 9), (20, 9)], [(16, 29), (12, 23), (20, 23)],
                [(3, 16), (9, 12), (9, 20)], [(29, 16), (23, 12), (23, 20)]):
        d.polygon(pts, fill=fill, outline=outline)
    return img, (16, 16)


def resize_h(fill, outline):
    img, d = new()
    d.line((8, 16, 24, 16), fill=outline, width=2)
    d.polygon([(4, 16), (11, 11), (11, 21)], fill=fill, outline=outline)
    d.polygon([(28, 16), (21, 11), (21, 21)], fill=fill, outline=outline)
    return img, (16, 16)


def resize_v(fill, outline):
    img, d = new()
    d.line((16, 8, 16, 24), fill=outline, width=2)
    d.polygon([(16, 4), (11, 11), (21, 11)], fill=fill, outline=outline)
    d.polygon([(16, 28), (11, 21), (21, 21)], fill=fill, outline=outline)
    return img, (16, 16)


ROLES = {
    "normal": arrow,
    "link": hand,
    "busy": busy,
    "text": text,
    "precision": precision,
    "move": move,
    "resize-h": resize_h,
    "resize-v": resize_v,
}


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, (fill, outline, accent) in PACKS.items():
        folder = os.path.join(OUT, name)
        os.makedirs(folder, exist_ok=True)
        roles = {}
        for role, draw in ROLES.items():
            img, hotspot = draw(fill, outline)
            path = os.path.join(folder, role + ".png")
            img.save(path)
            roles[role] = {"file": role + ".png", "hotspot": list(hotspot)}
        manifest = {"pack": name, "size": SIZE, "fill": "#%02x%02x%02x" % fill[:3],
                    "outline": "#%02x%02x%02x" % outline[:3], "roles": roles}
        with open(os.path.join(folder, "manifest.json"), "w", encoding="utf-8") as f:
            json.dump(manifest, f, indent=2)
        print(name, len(roles), "roles")


if __name__ == "__main__":
    main()
