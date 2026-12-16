#!/usr/bin/env python3
"""Every key the interface asks for exists in every language table.

The other checks ask whether a translation is right. This one asks whether there is a translation at all, which is a
different fault with a different shape: a key with no row does not fail, it falls back to the English key, so the
screen shows English in the middle of a translated page and every check stays green. Portuguese said "LITE EDITION"
under the product name while its window title, two lines above, said "edição Lite" - because INFINITY EDITION had a
row in all six tables and LITE and MAX had no row in any of them. The row was absent, not untranslated, and nothing
counted rows that were never there.

Two sources of keys, because the interface asks in two ways:

1. Literal calls - T.t("Choose a wallpaper") - read out of the Java sources.
2. Composed calls - T.t(Editions.activeName().toUpperCase() + " EDITION") - which no search for a string literal
   can ever contain. The composition is enumerated here instead: every edition this build knows, upper-cased, with
   the suffix the code appends. A composed key added to the code and not to COMPOSED below would be invisible
   again, so the list carries a reason and a self-test proves the check can fail.

Run: python3 tools/check-key-coverage.py
     python3 tools/check-key-coverage.py --self-test   (a key that is not in the tables must be reported)
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I18N = os.path.join(ROOT, "app/resources/i18n")
SOURCES = os.path.join(ROOT, "app/src/main/java")
LANGUAGES = ["ar", "de", "es", "fr", "pt-BR", "zh-CN"]

# Keys the code builds at run time. Each entry is the code that builds it, so the next reader can check the list
# still matches: Shell.java asks T.t(Editions.activeName().toUpperCase(Locale.ROOT) + " EDITION").
# Keys that must not have a row, each with its reason.
ALLOWED = {
    "my.accent": "an example identifier a person types into a field, not a sentence to translate",
}

COMPOSED = {
    " EDITION": "Shell.java: the rail lockup, edition name upper-cased plus this suffix",
}


JAVA_MAP = {"ar": "ar", "de": "de", "es": "es", "fr": "fr", "pt-BR": "pt", "zh-CN": "zh"}


def java_rows():
    """The per-language maps inside I18n.java, which hold rows the tsv tables do not.

    The translations live in two places and this check read only one of them at first, which made 104 correct rows look
    absent. A row is a row wherever it is written: the maps carry the hardware metrics, the rail labels and the page
    titles, and the tsv tables carry the rest.
    """
    out = {}
    current = None
    for line in open(os.path.join(SOURCES, "com/dsx/i18n/I18n.java"), encoding="utf-8"):
        header = re.match(r"\s*private static Map<String, String> (\w+)\(\)", line)
        if header:
            current = header.group(1)
            out.setdefault(current, {})
            continue
        if current and line.strip() == "}":
            current = None
            continue
        pair = re.search(r'm\.put\("([^"]+)",\s*"([^"]*)"\)', line)
        if current and pair:
            out[current][pair.group(1)] = pair.group(2)
    return out


def table(code):
    out = dict(java_rows().get(JAVA_MAP.get(code, code), {}))
    path = os.path.join(I18N, code + ".tsv")
    for line in open(path, encoding="utf-8"):
        if "\t" in line and not line.startswith("#"):
            key, value = line.rstrip("\n").split("\t", 1)
            out[key] = value
    return out


def edition_names():
    """Every edition id this build carries, as the shell upper-cases it."""
    raw = json.load(open(os.path.join(ROOT, "app/resources/editions.json"), encoding="utf-8"))
    names = set()
    for ed in raw.get("editions", []):
        if ed.get("id"):
            names.add(ed["id"].upper())
        if ed.get("name"):
            names.add(ed["name"].upper())
    return names


LITERAL = re.compile(r'"((?:[^"\\]|\\.)*)"')


def literal_keys():
    """T.t("...") in the interface sources, with a string split over several lines joined back together.

    The maps are rows, not requests, so they are not counted here. A sentence the source wraps as
    "The wallpaper, icons, ... surface. " + "Desktop themes restyle it" is one key, and reading only the first
    literal made 22 correct rows look absent in all six languages.
    """
    keys = set()
    for path in glob.glob(os.path.join(SOURCES, "**", "*.java"), recursive=True):
        if os.sep + "tools" + os.sep in path:
            continue                      # the checks themselves, not the interface
        if path.endswith(os.path.join("i18n", "I18n.java")):
            continue                      # the table itself
        text = open(path, encoding="utf-8").read()
        for m in re.finditer(r'T\.t\(', text):
            start = m.end()
            depth, i = 1, start
            while i < len(text) and depth:
                if text[i] == "(":
                    depth += 1
                elif text[i] == ")":
                    depth -= 1
                i += 1
            argument = text[start:i - 1]
            # Only a run of literals joined by + is a key this can know. Anything with a name in it is composed
            # and is enumerated in COMPOSED instead.
            stripped = argument
            for lit in LITERAL.finditer(argument):
                stripped = stripped.replace(lit.group(0), "")
            if stripped.replace("+", "").strip():
                continue
            keys.add("".join(lit.group(1) for lit in LITERAL.finditer(argument)))
    return keys


def dynamic_call_sites():
    """How many T.t calls pass a key as a value rather than as a literal.

    Those keys reach the table at run time and this check cannot see them, so the number is printed beside the
    green rather than left for the reader to discover. A green line that does not say what it did not look at is
    how "0 missing" got read as "fully translated" once already.
    """
    n = 0
    for path in glob.glob(os.path.join(SOURCES, "**", "*.java"), recursive=True):
        if os.sep + "tools" + os.sep in path or path.endswith(os.path.join("i18n", "I18n.java")):
            continue
        text = open(path, encoding="utf-8").read()
        for m in re.finditer(r"T\.(?:t|fmt)\(", text):
            start = m.end()
            depth, i = 1, start
            while i < len(text) and depth:
                if text[i] == "(":
                    depth += 1
                elif text[i] == ")":
                    depth -= 1
                i += 1
            if '"' not in text[start:i - 1]:
                n += 1
    return n


def composed_keys():
    out = set()
    for suffix, _why in COMPOSED.items():
        for name in edition_names():
            out.add(name + suffix)
    return out


def asked_for():
    # A blank key is not a request for text: T.t("") returns an empty label on purpose in a few places.
    return {k for k in (literal_keys() | composed_keys()) if k.strip() and k not in ALLOWED}


def main(argv):
    self_test = "--self-test" in argv
    wanted = asked_for()
    if self_test:
        wanted.add("A KEY THAT IS NOT IN ANY TABLE")
    tables = {code: table(code) for code in LANGUAGES}
    faults = 0

    # 1. every key the interface asks for is in every table
    for code in LANGUAGES:
        missing = sorted(k for k in wanted if k not in tables[code])
        print("%-6s keys asked for %4d | rows %4d | missing %3d" % (code, len(wanted), len(tables[code]), len(missing)))
        for key in missing[:12]:
            print("    no row for: %s" % key[:110])
        if len(missing) > 12:
            print("    ... and %d more" % (len(missing) - 12))
        faults += len(missing)


    if self_test:
        if faults:
            print("\nSELF-TEST OK: a key with no row was reported as missing (%d faults)" % faults)
            return 0
        print("\nSELF-TEST FAILED: a key with no row was not reported")
        return 1
    if faults:
        print("\nFAIL: %d keys are asked for and have no row, so they fall back to English" % faults)
        return 1
    print("\n%d keys resolvable from literals and from the composed edition names: 0 missing in all six tables."
          % len(wanted))
    print("%d call sites resolve their key at run time and are NOT covered by this check, so this green says "
          "nothing about them." % dynamic_call_sites())
    print("OK: every key this check can see has a row in all six tables")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
