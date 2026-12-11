#!/usr/bin/env python3
"""The window a pass-through call names has to be a window the app actually creates.

ClickThrough finds a window by its exact title (FindWindow) and returns false when nothing matches, so a call site
that spells the title itself can name a window that does not exist. That is what happened on the desktop: the themed
widget menu called ClickThrough.apply("RYXO Desktop Widgets", ...) while the dock and the widgets are drawn in one
window titled "RYXO Desktop Dock". FindWindow found nothing, the menu reported "not applied", and the setting was
never recorded - a control that looked present and could not work on any machine.

The rules this checks, over the app's own sources:
  1. no ClickThrough.apply call passes a string literal as the window title;
  2. every string literal that reads like one of the app's own window titles is declared once, as a constant in
     DesktopLayerWindow, and nowhere else;
  3. DesktopLayerWindow publishes surfaceTitle(), which is how a call site asks for the title instead of spelling it.

Exit 0 when all three hold, 1 otherwise. Usage: python3 tools/widget-window-name-check.py [repo-root]
"""
import os
import re
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main", "java")
LAYER = os.path.join(SRC, "com", "dsx", "desktop", "windows", "DesktopLayerWindow.java")

failures = 0


def check(what, ok, detail=""):
    global failures
    print(("PASS  " if ok else "FAIL  ") + what + ("" if ok or not detail else "  [" + detail + "]"))
    if not ok:
        failures += 1


def java_files():
    for base, _, files in os.walk(SRC):
        for name in files:
            if name.endswith(".java"):
                yield os.path.join(base, name)


def read(path):
    with open(path, encoding="utf-8") as fh:
        return fh.read()


def code_only(text):
    """The file with its comments removed and its string literals kept.

    A comment may name a window - this check's own explanation does - and prose is not a call site. Only code counts,
    so the scan reads the same file the compiler reads.
    """
    out = []
    i, n = 0, len(text)
    while i < n:
        c = text[i]
        if c == '"':
            out.append(c)
            i += 1
            while i < n:
                if text[i] == '\\':
                    out.append(text[i:i + 2])
                    i += 2
                    continue
                out.append(text[i])
                if text[i] == '"':
                    i += 1
                    break
                i += 1
            continue
        if text.startswith("//", i):
            while i < n and text[i] != "\n":
                i += 1
            continue
        if text.startswith("/*", i):
            end = text.find("*/", i + 2)
            i = n if end < 0 else end + 2
            continue
        out.append(c)
        i += 1
    return "".join(out)


def main():
    call_sites = []
    literal_titles = []
    for path in java_files():
        text = code_only(read(path))
        flat = re.sub(r"\s*\n\s*", " ", text)
        for m in re.finditer(r"ClickThrough\.apply\(([^;]*?)\)", flat):
            call_sites.append((path, m.group(1).strip()))
        for m in re.finditer(r'"((?:RYXO|Ryxo) Desktop [A-Za-z ]+)"', text):
            literal_titles.append((path, m.group(1)))

    check("the app calls ClickThrough.apply at least once, so this check has something to read",
          len(call_sites) > 0, "no call sites found - the scan is looking at the wrong tree")

    literal_args = [(p, a) for p, a in call_sites if a.startswith('"')]
    check("no pass-through call names the window with a string literal",
          not literal_args, "; ".join("%s: %s" % (os.path.basename(p), a) for p, a in literal_args))
    for p, a in call_sites:
        print("      %s: apply(%s)" % (os.path.relpath(p, ROOT), a))

    # Every literal of the app's own window-title shape has to live in DesktopLayerWindow, where the surfaces are made.
    strays = [(p, t) for p, t in literal_titles
              if os.path.abspath(p) != os.path.abspath(LAYER)]
    check("the app's own window titles are spelled only where the windows are made",
          not strays, "; ".join("%s: %s" % (os.path.relpath(p, ROOT), t) for p, t in strays))

    layer = code_only(read(LAYER)) if os.path.exists(LAYER) else ""
    dock = re.search(r'DOCK_TITLE\s*=\s*"([^"]+)"', layer)
    check("DesktopLayerWindow declares the dock surface's title", dock is not None, LAYER)
    surface = re.search(r"public static String surfaceTitle\(\)\s*\{\s*return\s+([A-Za-z_]+)\s*;", layer)
    check("DesktopLayerWindow publishes surfaceTitle() so a call site asks instead of spelling",
          surface is not None, "no public static String surfaceTitle() returning a constant")
    if dock and surface:
        check("surfaceTitle() answers with the dock surface's own title",
              surface.group(1) == "DOCK_TITLE", surface.group(1))

    # The literal that used to name nothing must be gone from the tree, in every spelling.
    ghosts = []
    for path in java_files():
        if '"RYXO Desktop Widgets"' in code_only(read(path)):
            ghosts.append(os.path.relpath(path, ROOT))
    check("no source names a widget surface that is not created", not ghosts, ", ".join(ghosts))

    print()
    if failures:
        print("WIDGET WINDOW NAME: %d check(s) failed" % failures)
        return 1
    print("WIDGET WINDOW NAME: every pass-through call names a window the app makes, by its own title")
    return 0


if __name__ == "__main__":
    sys.exit(main())
