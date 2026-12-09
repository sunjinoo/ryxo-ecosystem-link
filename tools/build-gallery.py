#!/usr/bin/env python3
"""Builds the single review gallery page: every built theme and every skin, phone first.

Sources, all from the build itself:
  /downloads/themes-001-240-a6d608c1.txt   his catalogue (names, categories)
  tools/theme-design.py                     each theme's attributes
  /downloads/theme-captures/*.png           one real render per theme
  app/src/main/java/com/dsx/appskin/AppSkins.java   the twenty skins, names and taglines
  docs/catalog/skin-catalogue/captures/*.png        skin renders, whole and by component
"""
import importlib.util
import os
import re
import shutil
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = "/downloads/gallery-site"
CAPTURES = "/downloads/theme-captures"
CATALOGUE = "/downloads/themes-001-240-a6d608c1.txt"
SKIN_CAPS = os.path.join(ROOT, "docs", "catalog", "skin-catalogue", "captures")

VIEW_LABEL = {
    "dashboard": ("Full desktop", "سطح المكتب الكامل"),
    "navigation": ("Navigation rail", "شريط التنقل"),
    "themes": ("Themes page", "صفحة الثيمات"),
    "settings": ("Settings page", "صفحة الإعدادات"),
    "system": ("System page", "صفحة النظام"),
    "dialogwindow": ("Dialog window", "نافذة الحوار"),
    "lisa": ("Lisa page", "صفحة ليزا"),
}


def catalogue():
    names, categories, current = {}, {}, None
    for line in open(CATALOGUE, encoding="utf-8"):
        m = re.match(r"CATEGORY (\d+) — (.+)$", line.strip())
        if m:
            current = (int(m.group(1)), m.group(2).strip())
            continue
        m = re.match(r"(\d+)\. (.+?) — (.+)$", line.strip())
        if m and current:
            n = int(m.group(1))
            names[n] = (m.group(2).strip(), m.group(3).strip())
            categories[n] = current
    return names, categories


def design():
    spec = importlib.util.spec_from_file_location("td", os.path.join(ROOT, "tools", "theme-design.py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod.DESIGN


def skins():
    src = open(os.path.join(ROOT, "app", "src", "main", "java", "com", "dsx", "appskin", "AppSkins.java"),
               encoding="utf-8").read()
    out = []
    for m in re.finditer(r'new AppSkin\.Builder\("([^"]+)", (\d+), "([^"]+)", "((?:[^"\\]|\\.)*)"\)\s*'
                         r'\.tagline\("((?:[^"\\]|\\.)*)"\)', src):
        name_ar = m.group(4).encode().decode("unicode_escape")
        tag = m.group(5).replace('\\"', '"')
        out.append({"id": m.group(1), "number": int(m.group(2)), "name": m.group(3),
                    "name_ar": name_ar, "tagline": tag})
    return sorted(out, key=lambda s: s["number"])


def shot(src, dst, width, quality=82):
    img = Image.open(src).convert("RGB")
    if img.width > width:
        img = img.resize((width, round(img.height * width / img.width)), Image.LANCZOS)
    img.save(dst, "JPEG", quality=quality, optimize=True, progressive=True)


def main():
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    os.makedirs(os.path.join(OUT, "themes"), exist_ok=True)
    os.makedirs(os.path.join(OUT, "skins"), exist_ok=True)

    names, cats = catalogue()
    d = design()
    numbers = sorted(d)

    theme_items = []
    for n in numbers:
        key = "%02d" % n
        src = os.path.join(CAPTURES, key + ".png")
        if not os.path.isfile(src):
            continue
        shot(src, os.path.join(OUT, "themes", key + ".jpg"), 1100)
        spec = d[n]
        en, ar = names.get(n, ("Theme %d" % n, ""))
        theme_items.append({
            "n": n, "key": key, "en": en, "ar": ar, "cat": cats.get(n, (0, "Other")),
            "palette": spec["palette"], "clock": spec["clock"], "dock": spec["dock"],
            "scene": spec["scene"], "layout": spec["layout"], "widgets": spec["widgets"],
        })

    skin_items = []
    for s in skins():
        files = sorted(f for f in os.listdir(SKIN_CAPS) if f.startswith("%02d-" % s["number"]))
        views = []
        for f in files:
            view = f.rsplit("-", 1)[-1][:-4]
            shot(os.path.join(SKIN_CAPS, f), os.path.join(OUT, "skins", f[:-4] + ".jpg"), 1000)
            label, label_ar = VIEW_LABEL.get(view, (view, ""))
            views.append({"file": f[:-4] + ".jpg", "label": label, "label_ar": label_ar, "view": view})
        s["views"] = views
        skin_items.append(s)

    def theme_card(t):
        return f"""
      <article class="item" id="t{t['key']}">
        <a class="shot" href="themes/{t['key']}.jpg" target="_blank" rel="noopener">
          <img src="themes/{t['key']}.jpg" alt="{t['en']}" loading="lazy" width="1100" height="619">
        </a>
        <h3>{t['en']}<span class="num">{t['n']:03d}</span></h3>
        <p class="ar" dir="rtl">{t['ar']}</p>
        <p class="why">{t['scene'].replace('_', ' ').title()} scene · {t['clock'].replace('_', ' ').title()} clock · {t['layout'].replace('_', ' ').title()} layout · {len(t['widgets'])} widgets</p>
      </article>"""

    sections = []
    by_cat = {}
    for t in theme_items:
        by_cat.setdefault(t["cat"], []).append(t)
    nav = []
    for (num, name), items in sorted(by_cat.items()):
        sid = "cat%02d" % num
        nav.append(f'<a href="#{sid}">{num:02d} · {name.title()}</a>')
        cards = "".join(theme_card(t) for t in items)
        sections.append(f"""
    <section id="{sid}">
      <h2>{num:02d} · {name.title()} <span class="count">{len(items)}</span></h2>
      <div class="grid">{cards}
      </div>
    </section>""")

    skin_sections = []
    for s in skin_items:
        tiles = "".join(
            f"""
        <figure>
          <a class="shot" href="skins/{v['file']}" target="_blank" rel="noopener">
            <img src="skins/{v['file']}" alt="{s['name']} {v['label']}" loading="lazy">
          </a>
          <figcaption>{v['label']}<span dir="rtl">{v['label_ar']}</span></figcaption>
        </figure>""" for v in s["views"])
        skin_sections.append(f"""
      <article class="skin" id="s{s['number']:02d}">
        <h3>{s['name']}<span class="num">{s['number']:02d}</span></h3>
        <p class="ar" dir="rtl">{s['name_ar']}</p>
        <p class="why">{s['tagline']}</p>
        <div class="tiles">{tiles}
        </div>
      </article>""")
    nav.append('<a href="#skins">Skins</a>')

    html = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>RYXO — themes and skins</title>
<style>
  :root {{ color-scheme: dark; --bg:#0b0d12; --panel:#11151d; --line:#1e2430; --ink:#e8ecf4; --dim:#93a0b5; }}
  * {{ box-sizing: border-box; }}
  body {{ margin:0; background:var(--bg); color:var(--ink);
    font:16px/1.5 -apple-system, "Segoe UI", Roboto, "Noto Sans Arabic", sans-serif; }}
  header {{ position:sticky; top:0; z-index:9; background:rgba(11,13,18,.96); border-bottom:1px solid var(--line);
    padding:12px 16px 10px; backdrop-filter:blur(8px); }}
  header h1 {{ margin:0 0 2px; font-size:19px; letter-spacing:.2px; }}
  header p {{ margin:0; color:var(--dim); font-size:13px; }}
  nav {{ display:flex; gap:8px; overflow-x:auto; padding:10px 0 2px; -webkit-overflow-scrolling:touch; }}
  nav a {{ flex:0 0 auto; font-size:13px; color:#c7d2e2; text-decoration:none; border:1px solid var(--line);
    background:#131824; border-radius:999px; padding:7px 12px; white-space:nowrap; }}
  main {{ padding:14px 16px 60px; }}
  section {{ margin:0 0 26px; }}
  h2 {{ font-size:17px; margin:18px 0 12px; padding-top:6px; }}
  h2 .count {{ color:var(--dim); font-size:13px; font-weight:400; margin-left:6px; }}
  .grid {{ display:grid; gap:18px; }}
  .item, .skin {{ border:1px solid var(--line); border-radius:14px; background:var(--panel); padding:12px; }}
  .shot {{ display:block; border-radius:10px; overflow:hidden; background:#0a0d13; }}
  .shot img {{ display:block; width:100%; height:auto; }}
  h3 {{ margin:10px 0 2px; font-size:16px; display:flex; align-items:baseline; gap:8px; }}
  h3 .num {{ font:600 12px/1 ui-monospace, monospace; color:var(--dim); border:1px solid var(--line);
    border-radius:6px; padding:4px 6px; }}
  .ar {{ margin:0; color:#9fb0c8; font-size:14px; }}
  .why {{ margin:6px 0 0; color:var(--dim); font-size:13px; }}
  .tiles {{ display:grid; grid-template-columns:1fr; gap:10px; margin-top:10px; }}
  figure {{ margin:0; }}
  figcaption {{ font-size:12.5px; color:var(--dim); margin-top:5px; display:flex; gap:8px; }}
  @media (min-width:760px) {{
    main {{ max-width:1180px; margin:0 auto; }}
    .grid {{ grid-template-columns:repeat(2, 1fr); }}
    .tiles {{ grid-template-columns:repeat(2, 1fr); }}
  }}
</style>
</head>
<body>
<header>
  <h1>RYXO — themes and skins</h1>
  <p>{len(theme_items)} themes · {len(skin_items)} skins</p>
  <nav>{''.join(nav)}</nav>
</header>
<main>
  <section id="themes">
    <h2>Themes <span class="count">{len(theme_items)}</span></h2>
  </section>
{''.join(sections)}
  <section id="skins">
    <h2>Skins <span class="count">{len(skin_items)}</span></h2>
    {''.join(skin_sections)}
  </section>
</main>
</body>
</html>
"""
    open(os.path.join(OUT, "index.html"), "w", encoding="utf-8").write(html)
    size = sum(os.path.getsize(os.path.join(dp, f)) for dp, _, fs in os.walk(OUT) for f in fs)
    print("themes=%d skins=%d files_size=%.1f MB" % (len(theme_items), len(skin_items), size / 1e6))


if __name__ == "__main__":
    main()
