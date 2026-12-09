#!/usr/bin/env python3
"""Generate the Java theme table from the owner's catalogue and the design table.

His names, Arabic names and descriptions are copied out of his file character for character. The design table in
tools/theme-design.py is mine: one palette, one clock, one dock, one layout, one visualizer and one wallpaper
recipe per theme, chosen from what he asked for in that theme's description.

    python3 tools/gen-desktop-themes.py /downloads/themes-001-240-a6d608c1.txt
"""
import importlib.util
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "src", "main", "java", "com", "dsx", "desktop", "DesktopThemes.java")
HEAD = re.compile(r"^(\d{1,3})\.\s+(.+?)\s+—\s+(.+?)\s*$")


def design_table():
    path = os.path.join(ROOT, "tools", "theme-design.py")
    spec = importlib.util.spec_from_file_location("theme_design", path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod.DESIGN


def order(first, second):
    """Which of the two names is the English one. His messages are not consistent: some entries lead with the
    Arabic title, some with the English one, and one message mixes both. The script decides, not the file."""
    if has_arabic(first) and not has_arabic(second):
        return second, first
    return first, second


def has_arabic(text):
    return any("\u0600" <= ch <= "\u06ff" for ch in text)


def parse(path, arabic_first=False):
    """His catalogue, as he wrote it. One message puts the Arabic name first and the English second;
    reading that with the other order would print his Arabic names as the English titles."""
    themes = {}
    current = None
    body = []
    for line in open(path, encoding="utf-8").read().splitlines():
        m = HEAD.match(line)
        if m:
            if current:
                en, ar = order(current[1], current[2])
                themes[current[0]] = (en, ar, "\n".join(body).strip())
            current = (int(m.group(1)), m.group(2).strip(), m.group(3).strip())
            body = []
            continue
        if current is None:
            continue
        if line.strip() == "---":
            en, ar = order(current[1], current[2])
            themes[current[0]] = (en, ar, "\n".join(body).strip())
            current = None
            body = []
            continue
        body.append(line.rstrip())
    if current:
        en, ar = order(current[1], current[2])
        themes[current[0]] = (en, ar, "\n".join(body).strip())
    return themes


def esc(s):
    return s.replace("\\", "\\\\").replace('"', '\\"')


def main():
    # his whole catalogue, not the 1-100 extract: the default used to stop at a hundred and silently
    # dropped every theme designed after it
    src = sys.argv[1] if len(sys.argv) > 1 else "/downloads/themes-001-240-a6d608c1.txt"
    themes = {}
    for path in src.split(","):
        path = path.strip()
        if not path:
            continue
        # the 241-270 message names the Arabic title first; the master and 271-300 name the English one first
        arabic_first = "241-270" in os.path.basename(path)
        themes.update(parse(path, arabic_first))
    design = design_table()
    numbers = sorted(n for n in design if n in themes)
    blocks = []
    for n in numbers:
        name_en, name_ar, desc = themes[n]
        d = design[n]
        widgets = ", ".join("DesktopThemeSpec.Widget." + w for w in d["widgets"])
        b = []
        b.append('            DesktopThemeSpec.builder(%d, "%s", "%s")' % (n, esc(name_en), esc(name_ar)))
        b.append('                    .category(DesktopThemeSpec.Category.%s)' % d["category"])
        b.append('                    .palette("%s", "%s", "%s", "%s", "%s")' % tuple(d["palette"]))
        b.append('                    .clock(DesktopThemeSpec.ClockStyle.%s, "%s")' % (d["clock"], d["format"]))
        b.append('                    .dock(DesktopThemeSpec.DockStyle.%s)' % d["dock"])
        b.append('                    .layout(DesktopThemeSpec.WidgetLayout.%s)' % d["layout"])
        b.append('                    .widgets(%s)' % widgets)
        b.append('                    .visualizer(DesktopThemeSpec.VisualizerStyle.%s)' % d["viz"])
        b.append('                    .motion(DesktopThemeSpec.Motion.%s)' % d["motion"])
        b.append('                    .scene(DesktopThemeSpec.Scene.%s, %d)' % (d["scene"], d["seed"]))
        b.append('                    .fonts("%s", "%s")' % (d["fonts"][0], d["fonts"][1]))
        b.append('                    .description("""')
        for line in desc.splitlines():
            b.append("                    " + line.replace('"""', '\\"\\"\\"'))
        b.append('                    """)')
        b.append('                    .build()')
        blocks.append("\n".join(b))

    head = []
    head.append("package com.dsx.desktop;")
    head.append("")
    head.append("import java.util.List;")
    head.append("")
    head.append("/**")
    head.append(" * The desktop themes that are implemented, generated from the owner's catalogue by")
    head.append(" * tools/gen-desktop-themes.py. Names, Arabic names and descriptions are his text verbatim; the palette")
    head.append(" * and the named style of each surface are the design work for that theme.")
    head.append(" */")
    head.append("public final class DesktopThemes {")
    head.append("")
    head.append("    private DesktopThemes() { }")
    head.append("")
    head.append("    public static final List<DesktopThemeSpec> ALL = List.of(")
    text = "\n".join(head) + "\n" + ",\n".join(blocks) + "\n    );\n}\n"
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(text)
    print("wrote %s with %d themes: %s" % (OUT, len(numbers), ", ".join("%02d" % n for n in numbers)))
    missing = sorted(n for n in themes if 1 <= n <= 100 and n not in design)
    if missing:
        print("in his catalogue but not designed yet: " + ", ".join("%02d" % n for n in missing))


if __name__ == "__main__":
    main()
