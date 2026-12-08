#!/usr/bin/env python3
"""Builds the download page from the catalogue JSON the app and the installer read.

The page follows the publisher's packaging spec: seven separate encrypted files, each independent, none depending
on another, and the installer as the only thing the owner runs. Every number on the page comes from the catalogue;
a size that is not measured says so, and a file that is not packaged says so and offers no download.

    python3 tools/build-download-site.py /downloads/ryxo-catalogue.json /downloads/download-site
"""
import html
import json
import os
import sys


def human(n):
    if n is None:
        return "size not measured yet"
    if n >= 1024 ** 3:
        return "%.2f GB" % (n / 1024 ** 3)
    return "%.1f MB" % (n / 1024 ** 2)


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else "/downloads/ryxo-catalogue.json"
    out = sys.argv[2] if len(sys.argv) > 2 else "/downloads/download-site"
    data = json.load(open(src, encoding="utf-8"))
    files = data.get("downloadFiles", [])
    if not files:
        raise SystemExit("the catalogue has no downloadFiles: run the packaging spec into it first")
    os.makedirs(out, exist_ok=True)

    cards = []
    for f in files:
        contents = "".join("<li>%s</li>" % html.escape(c) for c in f.get("contents", []))
        size = human(f.get("bytes") if f.get("sizeMeasured") else None)
        cards.append("""
      <article class="file" id="%(id)s">
        <header>
          <span class="num">%(order)s</span>
          <h2>%(name)s</h2>
          <span class="size">%(size)s</span>
        </header>
        <p class="tagline">%(tagline)s</p>
        <h3>Inside this file</h3><ul>%(contents)s</ul>
        <button class="get" disabled>Not published yet</button>
        <p class="note">%(note)s</p>
      </article>""" % {
            "id": html.escape(f["id"]),
            "order": f.get("order", ""),
            "name": html.escape(f["name"]),
            "size": html.escape(size),
            "tagline": html.escape(f.get("tagline", "")),
            "contents": contents,
            "note": html.escape(f.get("note", "")),
        })

    page = """<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>RYXO downloads</title>
<style>
 :root { --bg:#0b1020; --card:#121a2e; --line:#243050; --text:#e8ecf8; --dim:#9aa6c4; --accent:#6c8cff; --warn:#f0b429; }
 * { box-sizing:border-box; }
 body { margin:0; background:var(--bg); color:var(--text); font:15px/1.55 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif; }
 header.top { padding:22px 18px 10px; }
 h1 { margin:0; font-size:24px; letter-spacing:.2px; }
 .sub { color:var(--dim); margin:6px 0 0; max-width:60ch; }
 main { padding:0 14px 40px; max-width:1080px; margin:0 auto; }
 .files { display:grid; gap:14px; grid-template-columns:1fr; margin-top:16px; }
 @media (min-width:820px) { .files { grid-template-columns:repeat(2,1fr); } }
 .file { background:var(--card); border:1px solid var(--line); border-radius:14px; padding:16px; }
 .file header { display:flex; align-items:baseline; gap:10px; }
 .num { color:var(--accent); font-weight:700; font-size:13px; border:1px solid var(--line); border-radius:8px; padding:1px 7px; }
 .file h2 { margin:0; font-size:18px; flex:1; }
 .size { color:var(--accent); font-weight:600; font-size:13px; text-align:right; }
 @media (max-width:600px) { .file header { display:block; } .size { display:block; text-align:left; margin-top:4px; } }
 .tagline { color:var(--dim); margin:8px 0 0; }
 h3 { font-size:12px; text-transform:uppercase; letter-spacing:.08em; color:var(--dim); margin:14px 0 6px; }
 ul { margin:0; padding-left:18px; } li { margin:3px 0; }
 button { font:inherit; border-radius:10px; border:1px solid var(--line); padding:10px 14px; background:#1a2440; color:var(--text); }
 button[disabled] { opacity:.55; }
 .get { width:100%; margin-top:12px; }
 .note { color:var(--dim); font-size:13px; margin:8px 0 0; }
 .rule { background:var(--card); border:1px solid var(--line); border-left:3px solid var(--accent); border-radius:12px; padding:14px 16px; margin-top:18px; }
 .rule p { margin:6px 0; }
</style></head>
<body>
<header class="top">
  <h1>RYXO downloads</h1>
  <p class="sub">Seven separate files. Each one is independent and encrypted, and none of them needs another to be
  downloaded first. You take the ones you want, and the only thing you run is the installer.</p>
</header>
<main>
  <section class="files">__FILES__</section>
  <section class="rule">
    <p><strong>The installer is the only thing you run.</strong> It looks at the files sitting beside it, installs the
    ones that are there, and lets you add the rest later without reinstalling anything.</p>
    <p><strong>Lisa chat and Lisa voice are separate choices.</strong> Take one or both; each is sized on its own.</p>
    <p><strong>Arabic and English are inside the application.</strong> Every other language is its own file.</p>
    <p class="sub">No file on this page can be opened by an ordinary user: each is encrypted, and stays encrypted on
    disk after installation.</p>
  </section>
</main>
</body></html>""".replace("__FILES__", "".join(cards))
    # the rights notice comes from the same record the installer and the application read, so the three
    # surfaces can never disagree about the name or the year
    credits_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "resources", "credits.json")
    try:
        record = json.load(open(credits_path, encoding="utf-8"))
        rights = (record.get("rightsTemplate", "")
                  .replace("{year}", str(record.get("year", "")))
                  .replace("{name}", record.get("name", "")))
    except Exception:
        rights = ""
    if rights:
        page = page.replace("</style>", ".rights { margin:26px 0 40px; color:var(--dim,#8b93a7); font-size:12.5px; text-align:center; }\n</style>", 1)
        page = page.replace("</main>", '<footer class="rights">%s</footer>\n</main>' % html.escape(rights), 1)

    open(os.path.join(out, "index.html"), "w", encoding="utf-8").write(page)
    print("wrote %s with %d files" % (os.path.join(out, "index.html"), len(files)))


if __name__ == "__main__":
    main()
