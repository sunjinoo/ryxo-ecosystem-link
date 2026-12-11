#!/usr/bin/env python3
"""Rewrites the live download pages for a new build, from the artifacts themselves.

The pages that describe a release are written by hand and carry three kinds of fact typed into them: the file names,
the byte counts beside them, and the build number. Every one of those drifts the moment a new build is cut, and a
page that prints a byte count nobody measured is the defect this script exists to remove from the publish step.

It does not design a page. It takes a copy of each page as it is served, and replaces exactly the strings that
changed - the old file names, the old byte counts (both the plain form and the one-decimal MB form) and the old build
number - then refuses to write anything if a single old value survives or if a new value does not appear. What is not
named on the page stays untouched.

The byte counts come from the archives on disk, and each is checked against the sums file, so a page can never print
a number that disagrees with the file it links. The sums file is the one the release publishes
(`dist/publish/SHA256SUMS.txt`, written by `make-publish-sums.sh`).

Usage:
  python3 packaging/make-download-pages.py \
    --sums dist/publish/SHA256SUMS.txt --dist dist \
    --from-build 69 --to-build 96 \
    --replace-size 169508247=169820712 --replace-size 340452766=340780290 \
    --replace-size 861145676=861492119 --replace-size 868416022=886388378 \
    --outdir /tmp/pages-96 \
    --page /tmp/live/download.html --page /tmp/live/windows.html \
    --page /tmp/live/linux.html --page /tmp/live/host.html

Nothing here uploads or deploys. It writes files into --outdir and prints what it changed, so the pages can be read
and diffed before anybody sees them.
"""
import argparse
import hashlib
import os
import re
import sys

WINDOWS = ("lite", "max", "infinity")


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def commas(n):
    return "{:,}".format(n)


def megabytes(n):
    return "{:.1f}".format(n / 1048576.0)


# A megabyte figure on these pages is a rounded copy of the byte count beside it, and it has gone stale twice with the
# same number: Infinity printed 821.2, which is build 68's size, next to 861,527,910 bytes, which is 821.6. The old
# script only replaced the figure it expected to find, so a figure that had already drifted was left alone and shipped.
# From here the figure is derived from the byte count in the same paragraph, and a page whose two numbers disagree is
# refused rather than written.
MB_RE = re.compile(r"(\d+\.\d+)(?=(?:\s|<[^>]*>)*MB\b)")
PARA_END = re.compile(r"(?<=</p>)")


def rewrite_megabytes(text, size):
    """Sets every MB figure in a paragraph that carries this byte count to that byte count's own value."""
    want = megabytes(size)
    changed = 0
    paras = PARA_END.split(text)
    for index, para in enumerate(paras):
        if commas(size) not in para:
            continue
        for match in MB_RE.finditer(para):
            if match.group(1) != want:
                changed += 1
        paras[index] = MB_RE.sub(want, para)
    return "".join(paras), changed


def megabytes_disagree(text, sizes):
    """Every place a byte count and an MB figure sit together and say different things."""
    bad = []
    paras = PARA_END.split(text)
    for size in sizes:
        want = megabytes(size)
        for para in paras:
            if commas(size) in para:
                for match in MB_RE.finditer(para):
                    if match.group(1) != want:
                        bad.append((commas(size), match.group(1), want))
    return bad


def read_sums(path):
    out = []
    for line in open(path, encoding="utf-8"):
        line = line.strip()
        if not line:
            continue
        parts = line.split()
        if len(parts) != 2 or len(parts[0]) != 64:
            raise SystemExit("sums line is not '<sha256>  <name>': %r" % line)
        out.append((parts[1], parts[0]))
    if not out:
        raise SystemExit("the sums file is empty: %s" % path)
    return out


def artifacts(sums, dist):
    """Every named archive, measured on disk and checked against its sums line."""
    found = []
    for name, want in sums:
        path = os.path.join(dist, name)
        if not os.path.isfile(path):
            raise SystemExit("the sums file names %s and it is not in %s" % (name, dist))
        size = os.path.getsize(path)
        got = sha256(path)
        if got != want:
            raise SystemExit("%s: sums file says %s, the file on disk is %s" % (name, want, got))
        found.append({"name": name, "size": size, "sha256": got})
    win = [a for a in found if re.search(r"-windows-x64\.zip$", a["name"])]
    lin = [a for a in found if re.search(r"-linux-x64\.zip$", a["name"])]
    editions = set()
    for a in win:
        m = re.search(r"-([a-z]+)\.\d+-windows-x64\.zip$", a["name"])
        editions.add(m.group(1) if m else "?")
    if editions != set(WINDOWS) or len(win) != 3:
        raise SystemExit("expected exactly the three Windows editions in the sums file, found %s"
                         % sorted(editions))
    if len(lin) != 1:
        raise SystemExit("expected exactly one Linux archive in the sums file, found %d" % len(lin))
    if re.search(r"-(lite|max|infinity)\.\d+-linux-x64\.zip$", lin[0]["name"]):
        raise SystemExit("%s still carries its edition in the name; this release publishes the Linux package "
                         "without one, and a page that links it under the old name is a 404 with a correct "
                         "byte count beside it" % lin[0]["name"])
    return found


BYTE_RE = re.compile(r"\b\d{1,3}(?:,\d{3}){2,}\b")
CELL_RE = re.compile(r"<td\b[^>]*>(.*?)</td>", re.S | re.I)


COLOUR_RE = re.compile(r"rgba?\([^)]*\)", re.I)


def byte_numbers(text):
    """Byte counts as these pages write them: thousands-separated, at least a million.

    CSS colours are stripped first, because `rgba(47,110,240,.35)` reads exactly like a byte count and once did -
    a false positive in this check is worse than a missed one, since it teaches the reader to ignore it.
    """
    return BYTE_RE.findall(COLOUR_RE.sub("", text))


def structure_problems(path, text, arts, old_sizes):
    """Why this page cannot carry this build's numbers, before anything is rewritten.

    Two ways a page lies about a byte count even when every digit is real: a number that belongs to no archive of
    this run, and a cell that holds several numbers with nothing saying which edition each belongs to. The second is
    the worse one - a page can be rewritten to hold the right numbers and still not say which file they describe -
    so it is refused rather than repaired.
    """
    problems = []
    allowed = {commas(a["size"]) for a in arts} | {commas(n) for n in old_sizes}
    for number in sorted(set(byte_numbers(text))):
        if number not in allowed:
            problems.append("%s prints %s bytes, which is none of this run's archives and none of the values being "
                            "replaced" % (path, number))
    for cell in CELL_RE.finditer(text):
        numbers = byte_numbers(cell.group(1))
        if len(numbers) > 1:
            problems.append("%s has one cell holding %d byte counts with no edition attached to any of them (%s); "
                            "that page needs rebuilding, not rewriting"
                            % (path, len(numbers), ", ".join(numbers)))
    return problems


LINUX_MARKERS = ("bin/ryxo", "chmod +x bin/ryxo")


def content_problems(path, text):
    """What must still be on a page after the rewrite, beyond names, sizes and the build number.

    A rewrite that quietly drops the only instruction a Linux visitor has is a silent regression, and it is the kind
    that survives review because the numbers all look right. So the pages that carry instructions are held to their
    content, not to their wording: the Linux page must still say how to start the package, and the root download page
    must still reach the Linux page. Any wording may change; these may not go missing.
    """
    problems = []
    base = os.path.basename(path).lower()
    if base.startswith("linux"):
        for marker in LINUX_MARKERS:
            if marker not in text:
                problems.append("%s no longer carries the launcher instruction: %r is missing. A rewrite must not "
                                "drop the only instruction Linux users have" % (path, marker))
    if base == "download.html" and "desktop/download/linux.html" not in text:
        problems.append("%s no longer links the Linux download page (desktop/download/linux.html), so the "
                        "instruction it carries cannot be reached from here" % path)
    return problems


def old_names(name, from_build, from_build_linux):
    """Every shape the previous build could have named this artifact by.

    Two of them are real: the Linux package used to carry its edition (`-infinity.69-linux-x64.zip`) and now does
    not, and the Windows packages have always carried theirs. A page may still name either, so both are looked for
    and both are replaced.
    """
    if name.endswith("-windows-x64.zip"):
        out = [re.sub(r"\.\d+-windows-x64\.zip$", ".%s-windows-x64.zip" % from_build, name)]
        out.append(re.sub(r"\.\d+-windows-x64\.zip$", ".%s-windows-x64.zip" % from_build_linux, name))
        return out
    out = [re.sub(r"\.\d+-linux-x64\.zip$", ".%s-linux-x64.zip" % from_build_linux, name)]
    stem = re.sub(r"\.\d+-linux-x64\.zip$", "", name)
    for ed in WINDOWS:
        out.append("%s-%s.%s-linux-x64.zip" % (stem, ed, from_build_linux))
    return out


def patch(path, arts, args):
    text = open(path, encoding="utf-8").read()
    original = text
    counts = []
    touched = 0

    named = 0
    for a in arts:
        olds = old_names(a["name"], args.from_build, args.from_build_linux)
        seen = 0
        for old in olds:
            if old == a["name"]:
                continue
            n = text.count(old)
            if n:
                text = text.replace(old, a["name"])
                counts.append((old, a["name"], n))
                touched += n
                seen += n
        if not seen and a["name"] in text:
            counts.append((olds[0], a["name"], 0))
            named += 1
    if touched + named == 0:
        raise SystemExit("%s names none of the archives this run publishes: wrong page, or a page "
                         "that already moved on" % path)

    n = len(re.findall(r"(?i)\bbuild %s\b" % re.escape(args.from_build), text))
    if n:
        text = re.sub(r"(?i)\bbuild %s\b" % re.escape(args.from_build),
                      lambda m: m.group(0).replace(args.from_build, args.to_build), text)
        counts.append(("build %s" % args.from_build, "build %s" % args.to_build, n))

    for old_size, new_size in args.replace_size:
        n = text.count(commas(old_size))
        if n:
            text = text.replace(commas(old_size), commas(new_size))
            counts.append((commas(old_size), commas(new_size), n))
    for _, new_size in args.replace_size:
        text, mb_changed = rewrite_megabytes(text, new_size)
        if mb_changed:
            counts.append(("MB figure beside %s" % commas(new_size), megabytes(new_size), mb_changed))

    # nothing old may survive, and every archive the page named must now be named as the new one
    for a in arts:
        for old in old_names(a["name"], args.from_build, args.from_build_linux):
            if old == a["name"]:
                continue
            if old in text:
                raise SystemExit("%s: %s survived the rewrite" % (path, old))
    # Its own stop condition, not a side effect of the size check: the Linux package used to be named with its
    # edition and is not any more, so an edition-bearing name left on the page is a dead link even when the byte
    # count beside it is right.
    linux = [a for a in arts if a["name"].endswith("-linux-x64.zip")]
    if linux:
        stem = re.sub(r"\.\d+-linux-x64\.zip$", "", linux[0]["name"])
        for ed in WINDOWS:
            dead = "%s-%s.%s-linux-x64.zip" % (stem, ed, args.from_build_linux)
            if dead in text:
                raise SystemExit("%s: the retired edition-bearing Linux name %s survived the rewrite; the "
                                 "package is published as %s" % (path, dead, linux[0]["name"]))
    if args.from_build != args.to_build and re.search(r"(?i)\bbuild %s\b" % re.escape(args.from_build), text):
        raise SystemExit("%s: 'build %s' survived the rewrite" % (path, args.from_build))
    # A page that disagrees with itself is refused: the MB figure beside a byte count is that byte count, rounded.
    bad = megabytes_disagree(text, [a["size"] for a in arts])
    if bad:
        raise SystemExit("%s: an MB figure disagrees with the byte count beside it: %s"
                         % (path, "; ".join("%s bytes prints %s MB, not %s MB" % b for b in bad)))
    for old_size, _ in args.replace_size:
        if commas(old_size) in text:
            raise SystemExit("%s: the old byte count %s survived the rewrite" % (path, commas(old_size)))

    if text == original:
        raise SystemExit("%s: nothing changed, so the page is already this build - stop and look" % path)
    return text, counts


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--sums", default="dist/publish/SHA256SUMS.txt")
    ap.add_argument("--dist", default="dist")
    ap.add_argument("--from-build", required=True, help="the build number the pages carry now")
    ap.add_argument("--from-build-linux", default=None, help="defaults to --from-build")
    ap.add_argument("--to-build", required=True)
    ap.add_argument("--replace-size", action="append", default=[], metavar="OLD=NEW",
                    help="an old byte count and the new one, digits only, repeatable")
    ap.add_argument("--outdir", required=True)
    ap.add_argument("--page", action="append", required=True)
    args = ap.parse_args()
    if args.from_build_linux is None:
        args.from_build_linux = args.from_build

    sizes = []
    for pair in args.replace_size:
        if "=" not in pair:
            raise SystemExit("--replace-size takes OLD=NEW, got %r" % pair)
        old, new = pair.split("=", 1)
        sizes.append((int(old.replace(",", "")), int(new.replace(",", ""))))
    args.replace_size = sizes

    arts = artifacts(read_sums(args.sums), args.dist)
    known = {a["size"] for a in arts}
    for old, new in sizes:
        if new not in known:
            raise SystemExit("--replace-size %d=%d names a new size that is not one of this run's archives"
                             % (old, new))
    if len(sizes) != len(arts):
        raise SystemExit("this run publishes %d archives and %d size replacements were given; every archive "
                         "needs one" % (len(arts), len(sizes)))

    os.makedirs(args.outdir, exist_ok=True)
    print("build %s -> %s, %d archives" % (args.from_build, args.to_build, len(arts)))
    for a in arts:
        print("  %-46s %14s  %s" % (a["name"], commas(a["size"]), a["sha256"]))
    problems = []
    for page in args.page:
        text = open(page, encoding="utf-8").read()
        problems += structure_problems(page, text, arts, [o for o, _ in sizes])
        problems += content_problems(page, text)
    if problems:
        raise SystemExit("refusing before any page is written:\n  " + "\n  ".join(problems))

    for page in args.page:
        text, counts = patch(page, arts, args)
        out = os.path.join(args.outdir, os.path.basename(page))
        open(out, "w", encoding="utf-8").write(text)
        print("\n%s -> %s" % (page, out))
        for old, new, n in counts:
            print("  %-52s -> %-52s %d" % (old, new, n))
        if not counts:
            print("  (no names, sizes or build number on this page: it was not changed)")
    print("\nnothing was deployed. Read the pages in %s before anything is uploaded." % args.outdir)
    return 0


if __name__ == "__main__":
    sys.exit(main())
