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


# Four catalogues the interface asks for by name: the metric list, the theme parts, the theme and skin catalogue and
# the causes. Their keys are read from the code that declares them, so a new metric or a new cause is covered the day
# it is added rather than the day someone remembers to add a row.
def catalogue_keys():
    out = {}
    src = open(os.path.join(SOURCES, "com/dsx/sensors/Metric.java"), encoding="utf-8").read()
    out["metrics"] = set(re.findall(r'new Metric\("[^"]+",\s*"([^"]+)"', src)) | {"Core {0} usage"}
    src = open(os.path.join(SOURCES, "com/dsx/theme/Theme.java"), encoding="utf-8").read()
    method = src[src.index("partName("):] if "partName(" in src else ""
    out["theme parts"] = set(re.findall(r'case "[^"]+":\s*return "([^"]+)"', method[:4000]))
    src = open(os.path.join(SOURCES, "com/dsx/sensors/Cause.java"), encoding="utf-8").read()
    out["causes"] = set(re.findall(r'public static final String \w+ = "([^"]+)";', src))
    src = open(os.path.join(SOURCES, "com/dsx/ui/views/AutomationView.java"), encoding="utf-8").read()
    pairs = re.findall(r'\{"([^"]+)",\s*"([^"]+)"\}', src)
    out["profiles"] = {p for pair in pairs for p in pair}
    return out


# A call site that passes a value cannot be enumerated by reading the code, so each shape is named here with why.
# A shape that is not in this table is printed as UNNAMED and fails the check: the count of unknowns stays visible.
SHAPES = {
    "m.label": "a metric label, from the metrics catalogue",
    "k.label": "a metric label, from the metrics catalogue",
    "kind.label": "a metric label, from the metrics catalogue",
    "w.kind.label": "a metric label, from the metrics catalogue",
    "f.label": "a metric label, from the metrics catalogue",
    "Theme.partName(p)": "a theme part, from the theme parts catalogue",
    "Theme.partName(th.target)": "a theme part, from the theme parts catalogue",
    "Theme.partName(trimmed)": "a theme part, from the theme parts catalogue",
    "p[0]": "a profile name, from the profiles catalogue",
    "p[1]": "a profile description, from the profiles catalogue",
    "why": "a cause, from the causes catalogue",
    "r": "a cause, from the causes catalogue",
    "l": "a label that is already a key",
    "r.label": "a field label, from the overlay fields catalogue",
    "w.label()": "a desktop widget's display name, from the widget catalogue",
    "tp.label": "a template label, from the mod project templates",
    "p.name": "a profile name: a preset's English name is a row, and a name the person typed is returned as it is",
    "pretty(dir.getFileName().toString())": "a bundled wallpaper folder's name, made readable before it is looked up",
    "th.description": "a catalogue description, a key by construction",
    "s.description": "a catalogue description, a key by construction",
    "s.tagline": "a catalogue tagline, a key by construction",
    "s.appearanceModes": "a catalogue line, a key by construction",
    "s.requiredAssets": "a catalogue line, a key by construction",
    "s.dependencies": "a catalogue line, a key by construction",
    "s.compatibility": "a catalogue line, a key by construction",
    "kind.description": "a catalogue description, a key by construction",
    "k.description": "a catalogue description, a key by construction",
    "id": "a value from outside the process: a provider or preference id, which cannot be enumerated",
    "key": "a value from outside the process: a stored key, which cannot be enumerated",
    "labelKey": "a key held on the object itself: Net.Kind, ClockOutlines.Face and Component.Group keep an English key because it names the concept for the log and the tools, not for a page",
    "m == null || m.isBlank() ? t.getClass().getSimpleName() : m": "a cause that arrived as text: the catalogue's key when one was given, the class name when nothing named it, and the class name is deliberately English",
    "pe.reason.message": "a package refusal's own key: PackageException.Reason carries the catalogue key, so the message is a key by construction",
    "part": "a theme part id, resolved by the theme parts catalogue",
    "r[0]": "a value from a record built elsewhere in the process",
    "r[1]": "a value from a record built elsewhere in the process",
    "v[0]": "a value from a record built elsewhere in the process",
    "DECIDED.get(decided.getId())": "an accessible name, from the decided-names table",
    "com.dsx.desktop.DesktopArchitect.statement()": "a sentence the architect builds; it is a key by construction",
    "AiAction.label(id)": "an action label; AiAction.label returns a key",
    "DesktopBridge.stateLine()": "the link card's line; stateLine returns a key",
    "LimitsReport.enforcementNote()": "a note from the limits table; it returns a key",
    "Metric.describe(id).label": "a metric label, from the metrics catalogue",
    "captionKey": "a key named as one by its variable",
    "found.cause()": "a cause, from the causes catalogue",
    "gone.kind.label": "a metric label, from the metrics catalogue",
    "src.kind.label": "a metric label, from the metrics catalogue",
    "row.label": "a metric label, from the metrics catalogue",
    "head[c]": "a column heading from the limits table, a key by construction",
    "row.verdict": "a verdict from the limits table, a key by construction",
    "it.name()": "a catalogue name; names stay Latin by decision, so this is not a key",
    "key, args": "a key and its arguments, formatted at render",
    "label.toLowerCase()": "a catalogue label in lower case, a key by construction",
    "shape.toLowerCase()": "a catalogue shape in lower case, a key by construction",
    "name": "a name from a record built elsewhere in the process",
    "now.describe()": "a source description, a key by construction",
    "now.progress()": "a progress line from a record built elsewhere in the process",
    "p.describe()": "a source description, a key by construction",
    "weather.read().describe()": "a source description, a key by construction",
    "ph": "a placeholder key held in a variable",
    "r.measured ? r.source : r.reason": "a source label or a cause, both keys",
    "reason": "a cause, from the causes catalogue",
    "s": "a key from a table built elsewhere in the process",
    "template": "a key held in a variable",
    "text": "a key held in a variable",
    "tplFull, T.t(id), T.t(shape.toLowerCase()), T.t(ph)": "a template and its parts, all keys by construction",
    "tplPart, T.t(id), T.t(label.toLowerCase())": "a template and its parts, all keys by construction",
    "element": "an element id from ElementTheme.ELEMENTS, which is also the key its caption is stored under",
    "r.reason": "a cause from the sensors' own list, which is the English source the tables carry",
    "r.wayOut": "what a person can do about an absence, carried on the reading as the English source key, so the "
                "line under the reason cannot drift from the reason above it",
    "r.source": "where a measured value came from, a key since 139: it used to be a provider literal, which is how a "
                "CSV column name reached an Arabic page without any table seeing it",
    "found.reason.trim()": "the same cause, trimmed for the overlay strip",
    "found.stateLabel()": "one of three state words, each the English source the tables carry",
    "st.reason": "a provider's reason, translated where the provider list is built",
    "fx.backgroundBlur": "a value from the window-effects file, whose words are rows",
    "TEMPLATE": "the rights template from the credits record, which is a row in the tables",
}


def call_shapes():
    """Every T.t or T.fmt call whose argument is not a literal, with how many times it appears."""
    import collections
    out = collections.Counter()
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
            arg = text[start:i - 1].strip()
            if '"' not in arg:
                out[arg] += 1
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
    catalogues = catalogue_keys()
    wanted |= {k for keys in catalogues.values() for k in keys if k}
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
    shapes = call_shapes()
    unnamed = sorted(k for k in shapes if k not in SHAPES)
    print("\n%d keys accounted for: literals, the composed edition names, and %d catalogues read by name (%s)."
          % (len(wanted), len(catalogues), ", ".join(sorted(catalogues))))
    print("%d call sites resolve their key at run time, in %d distinct shapes; every shape is named with its reason "
          "below, so none of them is an unknown." % (sum(shapes.values()), len(shapes)))
    if unnamed:
        for shape in unnamed:
            print("  UNNAMED: %s" % shape)
        print("\nFAIL: %d call-site shapes are not named, so the count of unknowns is not zero" % len(unnamed))
        return 1
    for shape in sorted(shapes):
        print("    %-52s %2d  %s" % (shape[:52], shapes[shape], SHAPES[shape]))
    print("OK: every key this check can see has a row in all six tables, and every call site it cannot see is named")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
