#!/usr/bin/env python3
"""Writes the list of languages the language picker offers, and the ones it does not, with the reason.

Match I18n.shippable(): every English interface-map key must have a nonblank translation,
and the content table must meet T.REQUIRED_CONTENT_KEYS. Report missing source strings separately;
they fall back to English but do not disqualify a language.
"""
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app/src/main/java")
OUT = os.path.join(ROOT, "app/resources/i18n")


def source_strings():
    # A sentence split over several lines with + is one string at run time, so the sources are joined before the
    # calls are read. Reading them line by line (the grep this used to run) counted the first half of every split
    # sentence as a key of its own, so the file reported languages as short of strings nobody had ever written.
    keys = set()
    for base, _, files in os.walk(SRC):
        for name in files:
            if not name.endswith(".java"):
                continue
            raw = open(os.path.join(base, name), encoding="utf-8").read()
            joined = re.sub(r'"\s*\n\s*\+\s*"', "", raw)
            for m in re.finditer(r'T\.(?:t|fmt)\(\s*"((?:[^"\\]|\\.)*)"', joined):
                s = m.group(1).replace('\\"', '"').replace("\\n", "\n").replace("\\t", "\t")
                if len(s.strip()) < 2 or re.match(r"^[\W_]*$", s):
                    continue
                if re.match(r"^[a-z]+\.[a-z]+$", s) or " = " in s:
                    continue
                keys.add(s)
    return keys


def interface_maps():
    """The keys of every language map in I18n.java, which is where the nav and page titles really live."""
    src = open(os.path.join(SRC, "com/dsx/i18n/I18n.java"), encoding="utf-8").read()
    maps = {}
    for fn, code in (("en", "en"), ("ar", "ar"), ("fr", "fr"), ("de", "de"),
                     ("es", "es"), ("pt", "pt-BR"), ("zh", "zh-CN")):
        m = re.search(r"private static Map<String, String> " + fn + r"\(\) \{(.*?)\n    \}", src, re.S)
        if m:
            maps[code] = {k for k, v in re.findall(r'm\.put\("([^"]+)",\s*"((?:[^"\\]|\\.)*)"\)', m.group(1)) if v.strip()}
    return maps


def registered_views():
    """Every page the shell registers, with the id it answers to.

    The window title is built as "page." + the view id + ".title" in Shell, so a page whose key is absent shows the key
    itself in the title bar - in every language, English included. That is what the Hardware page did: a literal
    "page.hardware.title" at the top of the window. Reading the ids from the views rather than listing them here means a
    new page cannot be added without its title, which is the failure this check exists for.
    """
    src = open(os.path.join(SRC, "com/dsx/ui/Shell.java"), encoding="utf-8").read()
    ids = set()
    classes = re.findall(r'register(?:Optional)?\("([\w.]+)"\)', src)
    # Some pages are registered by instance rather than by name, HardwareView among them, so the class is read from
    # the constructor call as well. Reading only the named registrations is what let this check miss the one page
    # whose title key was absent.
    classes += ['com.dsx.ui.views.' + c
                for c in re.findall(r'register\(new\s+(?:com\.dsx\.ui\.views\.)?([\w]+)\s*\(', src)]
    for cls in classes:
        path = os.path.join(SRC, cls.replace(".", "/") + ".java")
        if not os.path.exists(path):
            continue
        text = open(path, encoding="utf-8").read()
        m = re.search(r'public String id\(\)\s*\{\s*return\s*"([^"]+)"', text)
        if m:
            ids.add(m.group(1))
    return sorted(ids)


def interface_values():
    """The same language maps with their text, so a title that is filled in with its own key is caught as well.

    A key that renders as itself is the quiet version of a missing key: it looks like an entry in the file and reads as
    machinery on the page, which is how "page.hardware.title" reached a window title bar in the first place.
    """
    src = open(os.path.join(SRC, "com/dsx/i18n/I18n.java"), encoding="utf-8").read()
    values = {}
    for fn, code in (("en", "en"), ("ar", "ar"), ("fr", "fr"), ("de", "de"),
                     ("es", "es"), ("pt", "pt-BR"), ("zh", "zh-CN")):
        m = re.search(r"private static Map<String, String> " + fn + r"\(\) \{(.*?)\n    \}", src, re.S)
        if m:
            values[code] = dict(re.findall(r'm\.put\("([^"]+)",\s*"((?:[^"\\]|\\.)*)"\)', m.group(1)))
    return values


def page_title_gaps(maps, tables):
    """Page ids whose title key is missing from a language map or from a table, and keys that render as themselves."""
    gaps = []
    values = interface_values()
    for vid in registered_views():
        key = "page.%s.title" % vid
        for code, have in sorted(maps.items()):
            if key not in have:
                gaps.append("%s: no %s in the %s map" % (vid, key, code))
            elif values.get(code, {}).get(key) == key:
                gaps.append("%s: %s in the %s map is filled in with its own key" % (vid, key, code))
        # Only the language maps: the tables carry content strings, and the nav and page titles live in I18n.java.
    return gaps


def required_content_keys():
    """The content-string count the picker also requires, read from the constant that decides it."""
    src = open(os.path.join(SRC, "com/dsx/i18n/T.java"), encoding="utf-8").read()
    m = re.search(r"REQUIRED_CONTENT_KEYS\s*=\s*(\d+)", src)
    return int(m.group(1)) if m else 0


def main():
    need = source_strings()
    required = required_content_keys()
    maps = interface_maps()
    en_map = maps.get("en", set())
    tables = {}
    for name in sorted(os.listdir(OUT)):
        if not name.endswith(".tsv"):
            continue
        have = set()
        for line in open(os.path.join(OUT, name), encoding="utf-8"):
            if line.startswith("#") or line.find("\t") <= 0:
                continue
            key, translation = line.split("\t", 1)
            if translation.strip():
                have.add(key)
        tables[name[:-4]] = have
    title_gaps = page_title_gaps(maps, tables)
    offered = ["en"]
    report = []
    for name in sorted(os.listdir(OUT)):
        if not name.endswith(".tsv"):
            continue
        code = name[:-4]
        have = set()
        content = 0
        for line in open(os.path.join(OUT, name), encoding="utf-8"):
            if line.startswith("#") or line.find("\t") <= 0:
                continue
            key, translation = line.split("\t", 1)
            content += 1
            if translation.strip():
                have.add(key)
        miss = len(need - have)
        short = max(0, required - content)
        map_miss = len(en_map - maps.get(code, set()))
        report.append((code, content, miss, short, map_miss))
        if short == 0 and map_miss == 0:
            offered.append(code)
    with open(os.path.join(OUT, "coverage.txt"), "w", encoding="utf-8") as f:
        f.write("# generated by tools/i18n-coverage.py. A language is offered by the picker only when the interface\n")
        f.write("# map in I18n.java has every English key translated and the table has at least %d\n" % required)
        f.write("# content rows. Source strings with no table translation fall back to English.\n")
        f.write("offered: " + ", ".join(offered) + "\n")
        for code, content, miss, short, map_miss in report:
            status = "offered" if code in offered else "not offered"
            f.write("%s: %s (%d/%d content rows, %d source strings fall back, %d map keys missing)\n"
                    % (status, code, content, required, miss, map_miss))
    print("interface strings: %d, content strings required: %d, interface map keys: %d"
          % (len(need), required, len(en_map)))
    for code, content, miss, short, map_miss in report:
        print("%-6s %4d entries, %3d interface missing, %3d content short, %2d map keys missing%s"
              % (code, content, miss, short, map_miss, "  OFFERED" if code in offered else ""))
    print("offered:", ", ".join(offered))
    print("page titles: %d pages registered, %d missing title keys" % (len(registered_views()), len(title_gaps)))
    for gap in title_gaps:
        print("  MISSING " + gap)
    # --strict is the suite's gate: a language the picker offers may not leave a source string in English, and a
    # language may not lose the content rows it is offered on. A missing entry falls back to English silently in the
    # interface, which is the kind of quiet downgrade this release refuses everywhere else.
    if "--strict" in sys.argv:
        if title_gaps:
            print("FAIL %d page title keys are missing, so those windows show a key instead of a name" % len(title_gaps))
            return 1
        bad = [r for r in report if r[2] > 0 or r[3] > 0 or r[4] > 0]
        if bad:
            for code, content, miss, short, map_miss in bad:
                print("FAIL %s: %d source strings fall back, %d content rows short, %d map keys missing"
                      % (code, miss, short, map_miss))
            return 1
    return 0


sys.exit(main())
