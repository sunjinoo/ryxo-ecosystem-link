#!/usr/bin/env python3
"""Writes a release body from the release's own assets, and refuses if the two do not account for each other.

The release page is the first thing a person reads, and it was wrong for two days: it described build 1 with three
files that were not on the release, at a tenth of their real size, and never mentioned the Linux package. So this
script does not take a body from anywhere. It reads the assets back from the API and builds the text from them: the
four packages of the named build with their exact byte counts and sha256, the checksum file for that build, and every
other asset on the release listed by exact name so nothing is unaccounted for.

Two rules it enforces, both directions, before it writes anything:
  - every asset on the release appears in the body by exact name;
  - every file name in the body is an asset on the release.

It writes the body to a file and stops. Publishing it is a separate, deliberate step (see FREEZE-RUNBOOK.md), because
a body that is generated automatically and published automatically has no one looking at it.

Usage:
  GITHUB_TOKEN=... python3 packaging/make-release-body.py --repo sunjinoo/ryxo-downloads --tag v<version> \
      --build 96 --out /tmp/release-body-96.md
"""
import argparse
import json
import os
import pathlib
import re
import sys
import urllib.request

WHAT = {
    "lite": "The desktop and its surface: themes and skins, wallpapers, the launcher and Start menu, automation, "
            "clipboard history, profiles and recovery.",
    "max": "Everything in Lite, plus gaming mode and its pages.",
    "infinity": "Everything in Max, plus the studio pages: Theme Studio, Visual Studio, Icon Studio, Widget Studio and "
                "Mod Forge, and the link between the desktop and RYXO AI.",
}
LINUX_WHAT = ("The Infinity edition for Linux x64. Everything in Max, plus the studio pages: Theme Studio, Visual "
              "Studio, Icon Studio, Widget Studio and Mod Forge, and the link between the desktop and RYXO AI. "
              "Unpack the folder, keep it together, and run `bin/ryxo` from inside it. Java is included, so there "
              "is nothing to install.")


def api(path, token):
    req = urllib.request.Request("https://api.github.com" + path,
                                 headers={"Authorization": "Bearer " + token,
                                          "Accept": "application/vnd.github+json",
                                          "User-Agent": "ryxo-release-body"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.load(r)


def build_body(repo, tag, release, build, stale_sums_build=None):
    # The version is read, never typed: the asset names carry whatever app/version.txt says, and a literal here
    # would describe a build that is not the one on the release.
    version = (pathlib.Path(__file__).resolve().parent.parent / "app" / "version.txt").read_text(encoding="utf-8").strip()
    base = "https://github.com/%s/releases/download/%s/" % (repo, tag)
    assets = {a["name"]: a for a in release["assets"]}
    sums = "SHA256SUMS-%s-%d.txt" % (version, build)
    packages = [("ryxo-%s-%s.%d-windows-x64.zip" % (version, ed, build), WHAT[ed])
                for ed in ("lite", "max", "infinity")]
    # The Linux package carries no edition segment in its name: it is the full set, and the receipt names the edition
    # the jar carries.
    packages.append(("ryxo-%s.%d-linux-x64.zip" % (version, build), LINUX_WHAT))
    missing = [n for n, _ in packages if n not in assets]
    if missing:
        raise SystemExit("the release does not carry %s; refusing to describe a file that is not there"
                         % ", ".join(missing))
    if sums not in assets:
        raise SystemExit("the release does not carry %s" % sums)

    out = []
    out.append("# RYXO %s for Windows x64 and Linux x64\n" % version)
    out.append("Build %d. Four packages: Lite, Max and Infinity for Windows x64, and one package for Linux x64. "
               "Every byte count and every sha256 below was read from the file on this release, and the source commit "
               "of each package is in its receipt, the `.txt` beside it.\n" % build)

    def block(name, what, heading):
        a = assets[name]
        receipt = name[:-4] + ".txt"
        lines = ["### %s" % heading,
                 "[`%s`](%s%s) - %s bytes" % (name, base, name, "{:,}".format(a["size"])),
                 "sha256 `%s`" % a["digest"].split(":", 1)[1],
                 what]
        if receipt in assets:
            lines.append("Receipt: [`%s`](%s%s)" % (receipt, base, receipt))
        else:
            lines.append("Receipt: not on this release.")
        return "\n".join(lines)

    out.append("## Windows x64")
    for name, what in packages[:3]:
        ed = re.search(r"ryxo-2\.0\.0-([a-z]+)\.", name).group(1).capitalize()
        out.append(block(name, what, "%s, Windows x64" % ed))
    out.append("## Linux x64")
    out.append(block(packages[3][0], packages[3][1], "Infinity, Linux x64"))

    out.append("## Checksums")
    out.append("[`%s`](%s%s) - the four packages above, one line each: %s bytes.\n"
               % (sums, base, sums, "{:,}".format(assets[sums]["size"])))
    if "SHA256SUMS.txt" in assets:
        origin = ("build %d" % stale_sums_build) if stale_sums_build else "an earlier build"
        out.append("The file named `SHA256SUMS.txt` on this release is from %s and does not describe these "
                   "packages." % origin)

    described = {n for n, _ in packages} | {n[:-4] + ".txt" for n, _ in packages} | {sums, "SHA256SUMS.txt"}
    rest = sorted(n for n in assets if n not in described)
    out.append("## Earlier files kept on this release")
    out.append("<details><summary>%d earlier files, kept as history</summary>\n" % len(rest))
    out.append("\n".join("- `%s`" % n for n in rest))
    out.append("\n</details>\n")
    return "\n\n".join(chunk.rstrip("\n") for chunk in out) + "\n", sorted(assets), packages


def check(body, asset_names):
    missing = [n for n in asset_names if n not in body]
    tokens = set(re.findall(r"[A-Za-z0-9][A-Za-z0-9._-]*\.(?:zip|txt)", body))
    extra = sorted(t for t in tokens if t not in asset_names)
    return missing, extra


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--repo", required=True)
    ap.add_argument("--tag", required=True)
    ap.add_argument("--build", required=True, type=int)
    ap.add_argument("--out", required=True)
    ap.add_argument("--token-file", default=os.environ.get("GITHUB_TOKEN_FILE"))
    ap.add_argument("--stale-sums-build", type=int, default=None,
                    help="the build the plain SHA256SUMS.txt asset belongs to, if it is stale")
    args = ap.parse_args()
    token = os.environ.get("GITHUB_TOKEN")
    if not token:
        if not args.token_file:
            raise SystemExit("no token: set GITHUB_TOKEN or pass --token-file")
        token = open(args.token_file, encoding="utf-8").read().strip()

    release = api("/repos/%s/releases/tags/%s" % (args.repo, args.tag), token)
    body, names, packages = build_body(args.repo, args.tag, release, args.build, args.stale_sums_build)
    missing, extra = check(body, names)
    print("release %s %s: %d assets" % (args.repo, args.tag, len(names)))
    for name, _ in packages:
        print("  %-46s %14s  %s" % (name, "{:,}".format(next(a for a in release["assets"] if a["name"] == name)["size"]),
                                    next(a for a in release["assets"] if a["name"] == name)["digest"].split(":")[1][:16] + "..."))
    print("asset names missing from the body:", len(missing), missing)
    print("file names in the body that are not assets:", len(extra), extra)
    if missing or extra:
        raise SystemExit("refusing to write: the body and the release do not account for each other")
    open(args.out, "w", encoding="utf-8").write(body)
    print("wrote %s (%d lines) - nothing published; read it, then PATCH the release deliberately" % (args.out, body.count("\n")))
    return 0


if __name__ == "__main__":
    sys.exit(main())
