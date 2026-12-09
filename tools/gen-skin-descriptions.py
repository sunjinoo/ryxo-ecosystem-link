#!/usr/bin/env python3
"""Rewrites the skin library descriptions from each entry's own tokens.

Every sentence is built from values that are in the entry itself: its palette phrase, its background treatment,
its corner radius, its border weight, its shadow depth, its type family and its chip shape. Nothing is invented
and nothing claims an origin, a designer or a history the entry does not have. A partial skin says which part it
changes and that the rest of the interface keeps the current skin.
"""
import json
import pathlib
import re

LIB = pathlib.Path("assets/library/library.json")

TARGET = {
    "everything": "the whole interface",
    "taskbar": "the taskbar",
    "icon-shapes": "chip and badge shapes",
    "taskbar-bottom": "the taskbar, moved to the bottom edge",
    "folders": "the folder tiles",
    "desktop-area": "the page area behind the panels",
    "files": "file rows",
    "clock": "the clock",
    "window-frame": "window frames",
    "open-apps": "open app entries",
}

BACKGROUND = {
    "solid": "on a flat background",
    "gradient": "over a diagonal gradient",
    "radial": "over a radial glow",
    "mesh": "over a two-point mesh gradient",
}

FAMILY = {
    "Monospace": "monospaced type",
    "Serif": "serif type",
    "Segoe UI": "system sans type",
    "SansSerif": "plain sans type",
}


def corners(radius):
    r = round(radius)
    if r <= 4:
        return "square corners at %d px" % r
    if r <= 12:
        return "lightly rounded corners at %d px" % r
    return "rounded corners at %d px" % r


def border(width):
    w = round(width, 1)
    if w <= 0:
        return "no border"
    if w <= 1:
        return "a hairline border"
    return "a %g px border" % w


def depth(blur):
    b = round(blur)
    if b <= 0:
        return "no shadow"
    if b < 12:
        return "a light %d px shadow" % b
    return "a deep %d px shadow" % b


def chips(radius):
    return "pill chips" if radius >= 100 else "square chips at %d px" % round(radius)


def palette_of(description):
    """The palette phrase the entry already carries: everything before the first shape clause."""
    text = description.strip()
    text = re.sub(r",?\s*(cut as [^:]+:.*|applied to .*)$", "", text)
    text = text.rstrip(" .,")
    return text[:1].upper() + text[1:] if text else ""


def main():
    data = json.loads(LIB.read_text(encoding="utf-8"))
    skins = data["skins"]
    changed = 0
    for s in skins:
        palette = palette_of(s.get("description", ""))
        if not palette:
            palette = s["name"].split(" / ")[0]
        bg = BACKGROUND.get(s.get("bgStyle", ""), "on its own background")
        shape = "%s, %s and %s, %s and %s, %s" % (
            corners(s.get("radius", 0)),
            border(s.get("borderWidth", 0)),
            depth(s.get("shadowBlur", 0)),
            FAMILY.get(s.get("fontFamily", ""), "its own type"),
            chips(s.get("chipRadius", 0)),
            bg,
        )
        if s.get("scope") == "component":
            target = TARGET.get(s.get("target", ""), "one part of the interface")
            s["description"] = "%s. %s. Changes only %s; the rest of the interface keeps the current skin." % (
                palette, shape[:1].upper() + shape[1:], target)
        else:
            s["description"] = "%s. %s." % (palette, shape[:1].upper() + shape[1:])
        changed += 1
    LIB.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print("rewrote", changed, "descriptions")
    for s in skins[:3] + [x for x in skins if x["scope"] == "component"][:2]:
        print("-", s["name"], "|", s["description"])


if __name__ == "__main__":
    main()
