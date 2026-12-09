#!/usr/bin/env python3
"""SUPERSEDED 2026-12-08: site/index.html is now the download page the publisher asked for, authored
by hand, and this script no longer owns it. Running it would replace that page with the old marketing
template, so do not run it. Kept for the record of how the earlier page was generated.

Generates site/index.html from site/site.template.html.

Nothing on this page is invented. The version and commit come from the repository, and the
download table lists only files that actually exist in dist/, with their edition and their exact size,
from the bytes on disk. When dist/ is empty the page says so instead of offering a link.
"""
import hashlib
import html
import os
import re
import subprocess
from datetime import datetime, timezone

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SITE = os.path.join(ROOT, "site")
DIST = os.path.join(ROOT, "dist")


def git(*args):
    try:
        return subprocess.check_output(["git", "-C", ROOT, *args], text=True).strip()
    except Exception:
        return "unknown"


def version():
    for path in (os.path.join(ROOT, "app", "version.txt"), os.path.join(ROOT, "VERSION")):
        if os.path.exists(path):
            return open(path, encoding="utf-8").read().strip()
    return "unreleased"


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def edition(name):
    """The profile a file name carries: Lite, Full, Debian or AppImage."""
    low = name.lower()
    if "lite" in low:
        return "Lite"
    if "full" in low:
        return "Full"
    if low.endswith(".deb"):
        return "Debian"
    if low.endswith(".appimage"):
        return "AppImage"
    return "Standard"


def artifacts():
    if not os.path.isdir(DIST):
        return ('<tr><td colspan="3" data-label="Build" class="empty">No installer has been produced yet. This build has not been '
                'packaged or signed, so there is nothing to download yet.</td></tr>')
    rows = []
    for name in sorted(os.listdir(DIST)):
        path = os.path.join(DIST, name)
        if not os.path.isfile(path) or name in ("SHA256SUMS.txt", "manifest.json"):
            continue
        size = os.path.getsize(path)
        rows.append(
            "<tr><td data-label=\"File\"><code>{}</code></td><td data-label=\"Edition\">{}</td><td data-label=\"Size\">{:,} bytes</td></tr>".format(
                html.escape(name), html.escape(edition(name)), size))
    if not rows:
        return ('<tr><td colspan="3" data-label="Build" class="empty">No installer has been produced yet. This build has not been '
                'packaged or signed, so there is nothing to download yet.</td></tr>')
    return "\n".join(rows)


def main():
    template = open(os.path.join(SITE, "site.template.html"), encoding="utf-8").read()
    commit = git("rev-parse", "--short", "HEAD")
    date = git("log", "-1", "--format=%cd", "--date=format:%Y-%m-%d")
    out = (template
           .replace("{{VERSION}}", html.escape(version()))
           .replace("{{COMMIT}}", html.escape(commit))
           .replace("{{COMMIT_DATE}}", html.escape(date))
           .replace("{{BUILT}}", datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC"))
           .replace("{{ARTIFACTS}}", artifacts()))
    open(os.path.join(SITE, "index.html"), "w", encoding="utf-8").write(out)
    print("wrote site/index.html for version {} at commit {}".format(version(), commit))


if __name__ == "__main__":
    main()
