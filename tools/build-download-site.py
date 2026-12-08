#!/usr/bin/env python3
"""Builds the download page from the catalogue JSON the app and the installer read.

Every number on the page comes from that file. A size that is not measured is printed as not measured; a component
that is not packaged says so; no download button points at a file that does not exist yet.

    python3 tools/build-download-site.py /downloads/ryxo-catalogue.json /downloads/download-site
"""
import html
import json
import os
import sys


def human(n):
    if n >= 1024 ** 3:
        return "%.2f GB" % (n / 1024 ** 3)
    return "%.1f MB" % (n / 1024 ** 2)


def main():
    src = sys.argv[1] if len(sys.argv) > 1 else "/downloads/ryxo-catalogue.json"
    out = sys.argv[2] if len(sys.argv) > 2 else "/downloads/download-site"
    data = json.load(open(src, encoding="utf-8"))
    comps = data["components"]
    eds = data["editions"]
    os.makedirs(out, exist_ok=True)

    cards = []
    for e in eds:
        label = "Nothing left out:" if e["limit"].startswith("Nothing") else "Not there yet:"
        reqs = "".join("<li>%s</li>" % html.escape(r) for r in e["requirements"])
        feats = "".join("<li>%s</li>" % html.escape(f) for f in e["features"])
        cards.append(f"""
      <article class="edition" id="{e['id']}">
        <header><h2>{html.escape(e['name'])}</h2><span class="size">{html.escape(e['humanSize'])}</span></header>
        <p class="tagline">{html.escape(e['tagline'])}</p>
        <p>{html.escape(e['description'])}</p>
        <h3>What it includes</h3><ul>{feats}</ul>
        <h3>System requirements</h3><ul class="req">{reqs}</ul>
        <p class="limit"><strong>{label}</strong> {html.escape(e['limit'])}</p>
        <button class="get" disabled>Not published yet</button>
        <p class="note">The run file for this edition has not been packaged, so there is nothing to download from
        this page today. The numbers above are the real component sizes, not estimates.</p>
      </article>""")

    rows = []
    for c in comps:
        state = "not packaged yet" if c["readiness"] != "READY" else ("measured" if c["sizeMeasured"] else "size not measured")
        rows.append(f"""
        <label class="comp">
          <input type="checkbox" data-bytes="{c['bytes'] if c['sizeMeasured'] else 0}"
                 data-unmeasured="{0 if c['sizeMeasured'] else 1}"
                 {'checked disabled' if c['required'] else ''}>
          <span class="cname">{html.escape(c['name'])}{'<em class="reqtag">required</em>' if c['required'] else ''}</span>
          <span class="csize">{html.escape(c['humanSize'])}</span>
          <span class="clic">{html.escape(c['license'])}</span>
          <span class="cstate">{html.escape(state)}</span>
          <span class="cpurpose">{html.escape(c['purpose'])}</span>
        </label>""")

    page = f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>RYXO downloads</title>
<style>
 :root {{ --bg:#0b1020; --card:#121a2e; --line:#243050; --text:#e8ecf8; --dim:#9aa6c4; --accent:#6c8cff; --ok:#39d98a; --warn:#f0b429; }}
 * {{ box-sizing:border-box; }}
 body {{ margin:0; background:var(--bg); color:var(--text); font:15px/1.55 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif; }}
 header.top {{ padding:22px 18px 10px; }}
 h1 {{ margin:0; font-size:24px; letter-spacing:.2px; }}
 .sub {{ color:var(--dim); margin:6px 0 0; }}
 main {{ padding:0 14px 40px; max-width:1080px; margin:0 auto; }}
 .editions {{ display:grid; gap:14px; grid-template-columns:1fr; }}
 @media (min-width:820px) {{ .editions {{ grid-template-columns:repeat(3,1fr); }} }}
 .edition, .custom {{ background:var(--card); border:1px solid var(--line); border-radius:14px; padding:16px; }}
 .edition header {{ display:flex; justify-content:space-between; align-items:baseline; gap:10px; }}
 .edition h2 {{ margin:0; font-size:19px; }}
 .size {{ color:var(--accent); font-weight:600; font-size:13px; text-align:right; }}
 @media (max-width:600px) {{ .edition header {{ display:block; }} .size {{ display:block; text-align:left; margin-top:4px; }} }}
 .tagline {{ color:var(--dim); margin:6px 0 10px; }}
 h3 {{ font-size:12px; text-transform:uppercase; letter-spacing:.08em; color:var(--dim); margin:14px 0 6px; }}
 ul {{ margin:0; padding-left:18px; }} li {{ margin:3px 0; }}
 .req li {{ color:var(--dim); }}
 .limit {{ border-left:3px solid var(--warn); padding-left:10px; color:#f3e3bd; }}
 button {{ font:inherit; border-radius:10px; border:1px solid var(--line); padding:10px 14px; background:#1a2440; color:var(--text); }}
 button[disabled] {{ opacity:.55; }}
 .get {{ width:100%; margin-top:12px; }}
 .note {{ color:var(--dim); font-size:13px; margin:8px 0 0; }}
 .custom {{ margin-top:16px; }}
 .comp {{ display:grid; grid-template-columns:24px 1fr; gap:4px 10px; align-items:start; padding:10px 0; border-bottom:1px solid var(--line); }}
 .comp > span {{ grid-column:2; }}
 .reqtag {{ color:var(--warn); font-style:normal; font-size:11px; border:1px solid var(--line); padding:1px 5px; border-radius:6px; margin-left:6px; white-space:nowrap; }}
 .comp input {{ grid-row:span 4; margin-top:3px; }}
 .cname {{ font-weight:600; }}
 .csize, .clic, .cstate {{ color:var(--dim); font-size:13px; }}
 .cpurpose {{ color:var(--dim); font-size:13px; }}
 .total {{ position:sticky; bottom:0; background:#0e1526; border-top:1px solid var(--line); padding:12px 14px; margin:16px -14px 0; }}
 .total strong {{ color:var(--accent); }}
</style></head>
<body>
<header class="top">
  <h1>RYXO downloads</h1>
  <p class="sub">Take an edition, or take only the parts you want. Every size below is measured from the real
  component, and anything not measured says so.</p>
</header>
<main>
  <section class="editions">{''.join(cards)}</section>
  <section class="custom">
    <h2>Custom download</h2>
    <p class="sub">Pick the parts you want. Required parts are already chosen and cannot be removed.</p>
    {''.join(rows)}
    <div class="total" id="total">Selected: <strong>0 MB</strong> measured</div>
  </section>
</main>
<script>
function recalc() {{
  var bytes = 0, unmeasured = 0, n = 0;
  document.querySelectorAll('.comp input:checked').forEach(function (i) {{
    bytes += parseInt(i.dataset.bytes || '0', 10);
    unmeasured += parseInt(i.dataset.unmeasured || '0', 10);
    n++;
  }});
  var mb = bytes / (1024 * 1024);
  var text = mb >= 1024 ? (mb / 1024).toFixed(2) + ' GB' : mb.toFixed(1) + ' MB';
  var tail = unmeasured === 0 ? '' : (unmeasured === 1 ? ' · 1 selected part not measured yet'
                                                        : ' · ' + unmeasured + ' selected parts not measured yet');
  document.getElementById('total').innerHTML = 'Selected ' + n + ' parts: <strong>' + text + '</strong> measured' + tail;
}}
document.querySelectorAll('.comp input').forEach(function (i) {{ i.addEventListener('change', recalc); }});
recalc();
</script>
</body></html>"""
    path = os.path.join(out, "index.html")
    open(path, "w", encoding="utf-8").write(page)
    print("wrote", path, len(page), "bytes")


if __name__ == "__main__":
    main()
