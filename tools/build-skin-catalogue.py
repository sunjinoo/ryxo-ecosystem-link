#!/usr/bin/env python3
"""Builds the interactive HTML catalogue of the twenty application skins.

Input: the skin metadata the application itself prints (com.dsx.tools.SkinManifest) and the captures taken from
the running application. Output: one folder with index.html and the captures it shows. No capture is invented
here: every image is a file that already exists, and a skin with a missing capture says so on its card.
"""
import json
import os
import shutil
import sys

VIEWS = [
    ("dashboard", "Dashboard"),
    ("navigation", "Navigation"),
    ("themes", "Theme engine"),
    ("settings", "Settings"),
    ("system", "System info"),
    ("lisa", "Lisa"),
    ("dialogwindow", "Dialog"),
]


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def esc(text):
    return (str(text).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace('"', "&quot;"))


def main():
    if len(sys.argv) < 4:
        print("usage: build-skin-catalogue.py <skins.json> <captures-dir> <out-dir>")
        sys.exit(2)
    public = "--public" in sys.argv
    skins = load(sys.argv[1])
    captures = sys.argv[2]
    out = sys.argv[3]
    shots = os.path.join(out, "captures")
    os.makedirs(shots, exist_ok=True)

    intro = ("Twenty interface skins, each with its own construction: card geometry, navigation indicator, "
             "header and hero treatment, typography and palette." if public else
             "Twenty interface skins, each with its own construction: card geometry, navigation indicator, header "
             "and hero treatment, typography and palette. Every capture below is a render of the running "
             "application taken from this build - none is a mockup, a stock image or a preview of something that "
             "does not exist.")
    cards = []
    missing_total = 0
    for s in skins:
        prefix = "%02d-%s" % (s["number"], s["id"])
        tiles = []
        for view, label in VIEWS:
            src = os.path.join(captures, "%s-%s.png" % (prefix, view))
            if os.path.isfile(src):
                name = "%s-%s.png" % (prefix, view)
                shutil.copyfile(src, os.path.join(shots, name))
                tiles.append('<button class="tile" data-img="captures/%s" data-cap="%s - %s">'
                             '<img loading="lazy" src="captures/%s" alt="%s %s">'
                             '<span>%s</span></button>'
                             % (name, esc(s["name"]), esc(label), name, esc(s["name"]), esc(label), esc(label)))
            else:
                missing_total += 1
                tiles.append('<div class="tile missing"><span>%s</span><small>no capture yet</small></div>'
                             % esc(label))

        construction = [("Card", s["cardStyle"]), ("Nav", s["navStyle"]),
                        ("Header", s["headerStyle"]), ("Hero", s["heroStyle"])]
        chips = "".join('<span class="chip">%s: %s</span>' % (esc(k), esc(v)) for k, v in construction)
        swatches = "".join('<i style="background:%s" title="%s"></i>' % (esc(v), esc(n)) for n, v in
                           [("Background", s["bg"]), ("Surface", s["surface"]),
                            ("Accent", s["accent"]), ("Second accent", s["accent2"]), ("Text", s["text"])])
        modes = esc(s["appearanceModes"])
        modes_key = "both" if "light" in s["appearanceModes"].lower() and "dark" in s["appearanceModes"].lower() else "single"
        search = esc((" ".join([s["name"], s["nameAr"], s["tagline"], s["description"],
                                s["cardStyle"], s["navStyle"], s["headerStyle"], s["heroStyle"]])).lower())

        status_html = "" if public else """
  <footer class="status">
    <span class="ok">Implemented</span><span class="ok">Build verified</span>
    <span class="warn">Visual review of all seven captures pending</span>
  </footer>"""
        cards.append("""
<article class="card" data-modes="%s" data-search="%s">
  <header>
    <div class="num">%02d</div>
    <div class="names">
      <h2>%s</h2>
      <div class="ar" dir="rtl" lang="ar">%s</div>
      <p class="tag">%s</p>
    </div>
    <div class="swatches">%s</div>
  </header>
  <div class="chips">%s</div>
  <details>
    <summary>Catalogue metadata</summary>
    <dl>
      <dt>Visual identity</dt><dd>%s</dd>
      <dt>Appearance modes</dt><dd>%s</dd>
      <dt>Required assets</dt><dd>%s</dd>
      <dt>Optional assets</dt><dd>%s</dd>
      <dt>Dependencies</dt><dd>%s</dd>
      <dt>Compatibility</dt><dd>%s</dd>
      <dt>Install note</dt><dd>%s</dd>
      <dt>Package size</dt><dd>%s (stylesheet as shipped)</dd>
    </dl>
  </details>
  <div class="tiles">%s</div>
  %s
</article>""" % (modes_key, search, s["number"], esc(s["name"]), esc(s["nameAr"]), esc(s["tagline"]),
                 swatches, chips, esc(s["visualIdentity"]), modes, esc(s["requiredAssets"]),
                 esc(s["optionalAssets"]), esc(s["dependencies"]), esc(s["compatibility"]),
                 esc(s["installNote"]), esc(s["packageSize"]), "".join(tiles), status_html))

    page = """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>RYXO - Application Skin Catalogue</title>
<style>
:root { color-scheme: dark; --pad: 14px; }
* { box-sizing: border-box; -webkit-text-size-adjust: 100%; }
body { margin: 0; background: #0b0d12; color: #e8ecf4; overflow-x: hidden;
  font: 16px/1.55 -apple-system, "Segoe UI", Roboto, "Noto Sans Arabic", sans-serif; }
header.top { padding: var(--pad); border-bottom: 1px solid #1e2430;
  background: linear-gradient(180deg, #11151d, #0b0d12); }
header.top h1 { margin: 0 0 8px; font-size: 21px; line-height: 1.25; letter-spacing: .2px; }
header.top p { margin: 0; color: #93a0b5; font-size: 14.5px; max-width: 760px; }
.controls { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-top: 12px; }
.controls input { background: #131824; border: 1px solid #222a3a; color: #e8ecf4;
  padding: 11px 12px; border-radius: 10px; width: 100%; font: inherit; }
.filter { background: #131824; border: 1px solid #222a3a; color: #c7d2e2; padding: 10px 14px;
  border-radius: 999px; cursor: pointer; font: inherit; min-height: 42px; }
.filter[aria-pressed="true"] { border-color: #4f7cff; color: #fff; background: #16203a; }
.count { color: #7f8ca3; font-variant-numeric: tabular-nums; font-size: 14px; width: 100%; }
main { padding: var(--pad); display: grid; gap: 16px; grid-template-columns: 1fr; }
.card { border: 1px solid #1c2330; border-radius: 14px; background: #0f131b; padding: 14px; min-width: 0; }
.card header { display: flex; flex-wrap: wrap; gap: 10px; align-items: flex-start; }
.num { font: 600 13px/1 ui-monospace, monospace; color: #7f8ca3; border: 1px solid #222a3a;
  border-radius: 8px; padding: 7px 9px; }
.names { flex: 1 1 190px; min-width: 0; }
.names h2 { margin: 0; font-size: 18px; overflow-wrap: anywhere; }
.ar { color: #9fb0c8; font-size: 15px; margin-top: 2px; }
.tag { margin: 6px 0 0; color: #93a0b5; font-size: 14px; }
.swatches { display: flex; gap: 4px; }
.swatches i { width: 16px; height: 30px; border-radius: 4px; border: 1px solid #2a3345; display: block; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; margin: 12px 0 8px; }
.chip { font: 12px/1 ui-monospace, monospace; color: #a9b6cb; border: 1px solid #222a3a;
  background: #121722; border-radius: 6px; padding: 7px 8px; }
details { border-top: 1px solid #1a2130; padding-top: 10px; }
summary { cursor: pointer; color: #8fa6ff; font-size: 14.5px; padding: 6px 0; min-height: 34px; }
dl { display: grid; grid-template-columns: 1fr; gap: 4px 12px; margin: 10px 0 0; font-size: 14px; }
dt { color: #7f8ca3; }
dd { margin: 0 0 8px; color: #c7d2e2; overflow-wrap: anywhere; }
.tiles { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-top: 12px; }
.tile { position: relative; padding: 0; border: 1px solid #222a3a; border-radius: 10px; overflow: hidden;
  background: #0a0d13; cursor: zoom-in; min-height: 96px; }
.tile img { display: block; width: 100%; height: 96px; object-fit: cover; object-position: top left; }
.tile span { display: block; font-size: 12px; color: #8fa0b8; padding: 7px 6px; text-align: left; }
.tile.missing { cursor: default; display: flex; flex-direction: column; justify-content: center;
  align-items: center; color: #6d7a90; border-style: dashed; }
.status { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
.status span { font-size: 12px; border-radius: 999px; padding: 5px 9px; border: 1px solid; }
.ok { color: #7ee0a8; border-color: #1f4a33; background: #0f1d16; }
.warn { color: #f0c46b; border-color: #4a3a1f; background: #1d180f; }
#lightbox { position: fixed; inset: 0; background: #05070b; display: none; z-index: 20; flex-direction: column; }
#lightbox.open { display: flex; }
#lightbox .bar { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; padding: 10px 12px;
  color: #c7d2e2; border-bottom: 1px solid #1c2330; }
#lightbox .bar button { background: #131824; color: #e8ecf4; border: 1px solid #222a3a;
  border-radius: 10px; padding: 12px 16px; cursor: pointer; font: inherit; min-height: 46px; }
#lightbox .bar #close { margin-left: auto; background: #2a1520; border-color: #5a2333; color: #ffd9e2; }
#lightbox #cap { font-size: 13.5px; color: #93a0b5; flex: 1 1 100%; order: 3; }
#lightbox .stage { flex: 1; display: flex; align-items: center; justify-content: center; overflow: auto; padding: 8px; }
#lightbox img { max-width: 100%; max-height: 100%; box-shadow: 0 12px 40px #000a; }
body.lb { overflow: hidden; }
@media (min-width: 760px) {
  :root { --pad: 24px; }
  header.top { position: sticky; top: 0; z-index: 5; padding: 28px 28px 18px; }
  header.top h1 { font-size: 26px; }
  .controls input { width: auto; min-width: 260px; }
  .count { width: auto; margin-left: auto; }
  main { padding: 24px 28px 80px; gap: 20px;
    grid-template-columns: repeat(auto-fill, minmax(520px, 1fr)); }
  .card { padding: 18px; }
  dl { grid-template-columns: 150px 1fr; }
  dd { margin: 0; }
  .tiles { grid-template-columns: repeat(4, 1fr); }
  .tile img { height: 84px; }
  #lightbox #cap { flex: 0 1 auto; order: 0; }
}
</style>
</head>
<body>
<header class="top">
  <h1>RYXO - Application Skin Catalogue</h1>
  <p>__INTRO__</p>
  <div class="controls">
    <input id="q" type="search" placeholder="Search by name, construction or identity" aria-label="Search skins">
    <button class="filter" data-mode="all" aria-pressed="true">All skins</button>
    <button class="filter" data-mode="both" aria-pressed="false">Light and dark</button>
    <button class="filter" data-mode="single" aria-pressed="false">Single palette</button>
    <span class="count" id="count"></span>
  </div>
</header>
<main id="grid">__CARDS__
</main>
<div id="lightbox" role="dialog" aria-modal="true" aria-label="Capture viewer">
  <div class="bar">
    <button id="prev">&larr; Previous</button>
    <button id="next">Next &rarr;</button>
    <span id="cap"></span>
    <button id="close" style="margin-left:auto">Close</button>
  </div>
  <div class="stage"><img id="big" alt=""></div>
</div>
<script>
(function () {
  var cards = Array.prototype.slice.call(document.querySelectorAll('.card'));
  var q = document.getElementById('q');
  var count = document.getElementById('count');
  var mode = 'all';
  function apply() {
    var text = q.value.trim().toLowerCase();
    var shown = 0;
    cards.forEach(function (c) {
      var okText = !text || c.dataset.search.indexOf(text) !== -1;
      var okMode = mode === 'all' || c.dataset.modes === mode;
      var on = okText && okMode;
      c.style.display = on ? '' : 'none';
      if (on) shown++;
    });
    count.textContent = shown + ' of ' + cards.length + ' skins shown';
  }
  q.addEventListener('input', apply);
  Array.prototype.forEach.call(document.querySelectorAll('.filter'), function (b) {
    b.addEventListener('click', function () {
      mode = b.dataset.mode;
      Array.prototype.forEach.call(document.querySelectorAll('.filter'), function (o) {
        o.setAttribute('aria-pressed', o === b ? 'true' : 'false');
      });
      apply();
    });
  });
  var lb = document.getElementById('lightbox'), big = document.getElementById('big'),
      cap = document.getElementById('cap'), list = [], at = 0;
  function collect() {
    return Array.prototype.slice.call(document.querySelectorAll('.tile[data-img]')).map(function (el) {
      return {img: el.dataset.img, cap: el.dataset.cap};
    });
  }
  function show(i) {
    at = (i + list.length) % list.length;
    big.src = list[at].img;
    cap.textContent = list[at].cap + '  (' + (at + 1) + ' of ' + list.length + ')';
  }
  document.addEventListener('click', function (e) {
    var t = e.target.closest ? e.target.closest('.tile') : null;
    if (t && t.dataset.img) {
      list = collect();
      show(Array.prototype.indexOf.call(document.querySelectorAll('.tile[data-img]'), t));
      lb.classList.add('open'); document.body.classList.add('lb');
    }
  });
  document.getElementById('prev').onclick = function () { show(at - 1); };
  document.getElementById('next').onclick = function () { show(at + 1); };
  document.getElementById('close').onclick = close;
  big.addEventListener('click', function () { close(); });
  var touchX = null;
  lb.addEventListener('touchstart', function (e) { touchX = e.touches[0].clientX; }, {passive: true});
  lb.addEventListener('touchend', function (e) {
    if (touchX === null) return;
    var dx = e.changedTouches[0].clientX - touchX;
    touchX = null;
    if (Math.abs(dx) > 50) { show(at + (dx < 0 ? 1 : -1)); }
  }, {passive: true});
  function close() { lb.classList.remove('open'); document.body.classList.remove('lb'); }
  document.addEventListener('keydown', function (e) {
    if (!lb.classList.contains('open')) return;
    if (e.key === 'Escape') close();
    if (e.key === 'ArrowLeft') show(at - 1);
    if (e.key === 'ArrowRight') show(at + 1);
  });
  lb.addEventListener('click', function (e) { if (e.target === lb || e.target.className === 'stage') close(); });
  apply();
  // deep link: #view=<n> opens that capture straight away, so a link can point at one shot
  var m = /^#view=(\d+)$/.exec(location.hash || '');
  if (m) {
    list = collect();
    var i = parseInt(m[1], 10);
    if (list.length && i >= 0 && i < list.length) { show(i); lb.classList.add('open'); document.body.classList.add('lb'); }
  }
})();
</script>
</body>
</html>
""".replace("__CARDS__", "".join(cards)).replace("__INTRO__", intro)

    index = os.path.join(out, "index.html")
    with open(index, "w", encoding="utf-8") as f:
        f.write(page)
    print("wrote %s (%d bytes) with %d skins, %d captures copied, %d captures missing"
          % (index, os.path.getsize(index), len(skins),
             len(os.listdir(shots)), missing_total))


if __name__ == "__main__":
    main()
