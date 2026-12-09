#!/usr/bin/env python3
"""Builds the listing page the download host serves, from the manifests alone.

Every row is an archive the manifests name, with the byte size and sha256 the manifest carries, so the page cannot
describe a file the build did not produce and cannot print a size the file does not have. A file that is not in a
manifest is not listed, even when it is still on the host.

    python3 tools/build-download-listing.py dist/packages site/index.html
"""
import glob, html, json, os, sys

EDITION_ORDER = {"Lite": 1, "Max": 2, "Infinity": 3}
PLATFORM_LABEL = {"windows-x64": "Windows", "linux-x64": "Linux"}


def main():
    packages = sys.argv[1] if len(sys.argv) > 1 else "dist/packages"
    out = sys.argv[2] if len(sys.argv) > 2 else "site/index.html"
    rows = []
    version = ""
    for path in sorted(glob.glob(os.path.join(packages, "desktop-*.json"))):
        manifest = json.load(open(path, encoding="utf-8"))
        if not str(manifest.get("product_id", "")).startswith("ryxo-desktop"):
            continue
        version = manifest.get("version", version)
        for platform, total in sorted(manifest.get("totals", {}).items()):
            archive = total.get("archive")
            if not archive:
                continue
            rows.append({
                "edition": manifest.get("edition", ""),
                "platform": platform,
                "file": archive["file"],
                "bytes": archive["size_bytes"],
                "sha256": archive["sha256"],
                "installed": total.get("installer_bytes", archive["size_bytes"]),
            })
    if not rows:
        raise SystemExit("no manifest named an archive: nothing to list")
    rows.sort(key=lambda r: (PLATFORM_LABEL.get(r["platform"], r["platform"]),
                             EDITION_ORDER.get(r["edition"], 9)))
    # The package names carry the build number as a fourth component; the page says it too, so a visitor comparing
    # "2.0.0" in the heading with "2.0.0.1" in the file names does not read the page as out of date.
    builds = set()
    for row in rows:
        prefix = "ryxo-" + version + "."
        if row["file"].startswith(prefix):
            builds.add(row["file"][len(prefix):].split("-")[0])
    heading_version = version + (" (build %s)" % builds.pop() if len(builds) == 1 else "")
    cells = []
    for row in rows:
        cells.append(
            "<tr><td><a href=\"{file}\">{file}</a>"
            "<div class=\"d\">{edition} edition, {platform}. Unpack and run.</div>"
            "<div class=\"h\">{sha}</div></td>"
            "<td>{platform}</td><td class=\"n\">{size:,}</td></tr>".format(
                file=html.escape(row["file"]), edition=html.escape(row["edition"]),
                platform=html.escape(PLATFORM_LABEL.get(row["platform"], row["platform"])),
                sha=html.escape(row["sha256"]), size=row["bytes"]))
    page = """<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>RYXO - downloads</title>
<style>body{{background:#070A14;color:#E2E8F4;font:15px/1.6 system-ui,sans-serif;margin:0;padding:40px 22px}}
h1{{font-size:26px;margin:0 0 6px}}p{{color:#8A93A8;margin:0 0 18px;max-width:820px}}
table{{border-collapse:collapse;width:100%}}td,th{{text-align:left;padding:12px;border-bottom:1px solid #1B2233;vertical-align:top}}
th{{color:#8A93A8;font-weight:600}}a{{color:#569EFF;text-decoration:none}}
.d{{color:#8A93A8;font-size:13px;margin-top:3px;max-width:640px}}
.h{{color:#5C6780;font-size:11px;font-family:ui-monospace,monospace;margin-top:4px;word-break:break-all}}
.n{{white-space:nowrap;color:#B9C4DA}}
.note{{border:1px solid #1B2233;border-radius:10px;padding:14px 16px;margin:22px 0;max-width:820px;color:#B9C4DA;font-size:13.5px}}</style>
<h1>RYXO</h1>
<p>{heading_version} &middot; Copyright (c) 2026 Mohamed.A.F. All Rights Reserved.</p>
<p>Every file on this page is one the build produced, at the byte size and sha256 written beside it.</p>
<div class="note">Windows ships three editions: Lite, Max and Infinity. Linux ships one package, the Infinity edition.
Each edition is a real cut: a page an edition does not carry is not in its build. The Windows packages were assembled
on Linux from the Windows runtime image; none of them has been run on Windows.</div>
<table><tr><th>File</th><th>Platform</th><th>Bytes</th></tr>
{rows}
</table>
<p style="margin-top:22px">Ryxo changes the desktop: theme, wallpaper, widgets and window frames. Settings live in your
own user folder and are never uploaded.</p>
</html>
""".format(heading_version=html.escape(heading_version), rows="\n".join(cells))
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with open(out, "w", encoding="utf-8") as handle:
        handle.write(page)
    print("wrote %s with %d archive rows" % (out, len(rows)))
    for row in rows:
        print("  %-44s %12s  %s" % (row["file"], format(row["bytes"], ","), row["sha256"]))


if __name__ == "__main__":
    main()
