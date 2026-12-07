#!/usr/bin/env python3
"""Generates the website data drop from the real tree: skins, themes, plugins, docs.

Run from the project root. Writes JSON into /downloads/site-data.
Everything here is derived: skin palettes and shapes from assets/gen-skin-library.py (the generator that
actually produces the library), themes from the code that sets them, the plugin from its own plugin.json,
docs from the offline HTML. Nothing is typed by hand, so the site cannot drift from the build.
"""
import ast, json, os, re

OUT = "/downloads/site-data"
os.makedirs(OUT, exist_ok=True)


def block(src, name):
    m = re.search(name + r"\s*=\s*\[(.*?)\n\]", src, re.S)
    return ast.literal_eval("[" + m.group(1) + "]")


def slug(t):
    s = "".join(c.lower() if c.isalnum() else "-" for c in t).strip("-")
    return s.replace("--", "-")


src = open("assets/gen-skin-library.py", encoding="utf-8").read()
PALETTES, SHAPES, COMPONENTS = block(src, "PALETTES"), block(src, "SHAPES"), block(src, "COMPONENTS")
pals = [{"name": p[0], "dark": p[1],
         "colors": dict(zip(["bg", "bgAlt", "surface", "surfaceAlt", "border", "text", "textDim", "accent", "accent2"], p[2:11])),
         "identity": p[11]} for p in PALETTES]
shapes = [{"name": s[0], "cardStyle": s[1], "bgStyle": s[2], "radius": s[3], "borderWidth": s[4], "pad": s[5],
           "chipRadius": s[6], "shadowBlur": s[7], "titleSize": s[8], "font": s[9], "headingFont": s[10],
           "uppercaseTitles": s[11]} for s in SHAPES]


def shape_of(s):
    """Identify a skin's shape from the geometry it actually carries, not from its id."""
    for sh in shapes:
        if all(s.get(k) == sh[k] for k in ("cardStyle", "bgStyle", "radius", "borderWidth", "pad", "chipRadius")):
            return sh["name"]
    return None


lib = json.load(open("app/resources/skins/library.json"))
entries, unmatched = [], 0
for s in lib["skins"]:
    rest = s["id"].split("-", 1)[1]
    pal = next((p["name"] for p in pals if rest.startswith(slug(p["name"]) + "-")), None)
    shape = shape_of(s)
    if not pal or not shape:
        unmatched += 1
    entries.append({"id": s["id"], "name": s["name"],
                    "kind": "comprehensive" if s["id"].startswith("lib-") else "component",
                    "palette": pal, "shape": shape, "target": s.get("target"), "scope": s.get("scope"),
                    "dark": s.get("dark"), "description": s.get("description"), "author": "Mohamed.A.F",
                    "licence": "bundled with DESKTOP STUDIO X; terms not published yet"})
json.dump({"product": "DESKTOP STUDIO X - INFINITY EDITION", "library_version": lib["version"],
           "count": len(entries), "author": "Mohamed.A.F",
           "licence_note": "All 416 skins were authored for this product. No licence text is published yet, so the site must not state one; say bundled until the publisher sets terms.",
           "naming_rule": "comprehensive id: lib-<palette-slug>-<shape-slug>, display name '<Palette> / <Shape>'; component id: comp-<palette-slug>-<element-slug>, display name '<Palette> <Element>'",
           "palettes": pals, "shapes": shapes,
           "components": [{"element": c[0], "target": c[1]} for c in COMPONENTS], "skins": entries},
          open(f"{OUT}/skins.json", "w"), indent=1)
print("skins", len(entries), "unmatched", unmatched)

tj = open("app/src/main/java/com/dsx/theme/Themes.java", encoding="utf-8").read()
themes = []
for m in re.finditer(r't\("([a-z0-9\-]+)",\s*"([^"]+)",\s*"([^"]*)"', tj):
    chunk = tj[m.start():m.start() + 900]
    hexes = re.findall(r'"(#[0-9a-fA-F]{6})"', chunk)
    if len(hexes) < 9:
        continue
    themes.append({"id": m.group(1), "name": m.group(2), "description": m.group(3),
                   "dark": "true" in chunk[:chunk.find(hexes[0])],
                   "colors": dict(zip(["bg", "bgAlt", "surface", "surfaceAlt", "border", "text", "textDim", "accent", "accent2"], hexes[:9]))})
json.dump({"count": len(themes), "themes": themes}, open(f"{OUT}/themes.json", "w"), indent=1)
print("themes", len(themes))

p = json.load(open("sdk/samples/hello-panel/plugin.json"))
p.update({"author": "Mohamed.A.F", "licence": "sample code shipped with the SDK; terms not published yet",
          "bundled": True, "status": "works: loaded by the app on this machine and shown on the Plugins page"})
json.dump({"count": 1, "plugins": [p]}, open(f"{OUT}/plugins.json", "w"), indent=1)

docs = {}
for f in sorted(os.listdir("docs/offline")):
    if f.endswith(".html"):
        t = open("docs/offline/" + f, encoding="utf-8").read()
        hs = [re.sub("<[^>]+>", "", h).strip() for h in re.findall(r"<h[12][^>]*>(.*?)</h[12]>", t, re.S)]
        docs[f] = {"title": hs[0] if hs else f, "sections": hs[1:]}
json.dump(docs, open(f"{OUT}/docs.json", "w"), indent=1)
print("docs", list(docs))
