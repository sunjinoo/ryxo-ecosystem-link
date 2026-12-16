#!/usr/bin/env python3
"""One concept, one word, in every language.

The coverage check asks whether a language has a string. The interface check asks whether the string was
translated at all. Neither asks whether the same idea is called the same thing from one line to the next, and
that is the fault a reader notices first: German said Design in one paragraph and Theme in the heading four
lines above it, and both checks were green.

So this holds a short list of concepts, the word each language uses for it, and the words that mean the concept
was translated a second way. A row whose English source names a concept must not contain a rival word for it.

The rival list tests absence, and a row can pass it by saying nothing at all - paraphrasing around the word
entirely. So every row whose English source names a concept must also contain that language's word for it.
Presence is a containment test rather than a count, which is why it is the instrument that works in Chinese:
no word boundaries are needed to find 主题 inside 桌面主题.
The list is deliberately small and each entry is a decision, not a thesaurus.

Run: python3 tools/check-concept-terms.py
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I18N = os.path.join(ROOT, "app/resources/i18n")

# Rows where the rival word is right: a verb that happens to share the noun's characters, or a word that means
# something else in this sentence. Each entry is a reason, so the next reader can judge it rather than trust it.
# Rival and canonical matching is case-insensitive on purpose: German said THEMA in seven all-caps rows and
# Spanish said diseño in four lowercase ones, and both slipped past a check that compared the words as written.
ALLOWED = {
    ("es", "A backup holds this app's own data: settings, profiles, theme choices and widget layouts. "):
        "diseños here is the widget layouts the English names in the same breath, not a second word for a theme",
    ("es", "A backup holds this app's own data: settings, profiles, theme choices and widget layouts. Your model key is left out on purpose, so a backup can be moved or shared without handing over a credential. A restore copies the current state to a new backup first, so it can be undone."):
        "diseños here is the widget layouts, as in the row above",
    ("es", "Each screen keeps its own wallpaper, layout and theme."):
        "diseño here is the layout the English names, so the row says fondo, diseño y tema - three things, not two",
    ("es", "Ryxo draws its own desktop on every screen, so each screen can carry a different wallpaper, layout and theme. The operating system's own wallpaper on {0} is a separate setting and Ryxo does not change it."):
        "diseño is the layout again, in the same list as fondo and tema",
    ("zh-CN", "The wallpaper, icons, widgets, taskbar and lock screen above are the desktop surface. Desktop themes restyle it; every number on it is read from this machine."):
        "the 设计 here is the verb restyle, not the noun for a theme",
}

# The form that must be PRESENT in the row. A language may inflect it (الثيمات, themes, thèmes), so these are
# stems: anything containing the stem counts.
PRESENT = {
    "theme": {
        "ar": ["ثيم"], "de": ["theme"], "es": ["tema"], "fr": ["thème"], "pt-BR": ["tema"], "zh-CN": ["主题"],
    },
    "skin": {
        "ar": ["سكين"], "de": ["skin"], "es": ["skin"], "fr": ["skin"], "pt-BR": ["skin"], "zh-CN": ["皮肤"],
    },
    "support": {
        # Arabic says دعم for the noun and مدعوم for the adjective; German builds Unterstützung and unterstützt from
        # one stem. A needle that only matches the inflected form would call a correct row absent.
        "ar": ["مدعوم", "دعم"], "de": ["unterstütz"], "es": ["compatib"], "fr": ["pris en charge", "prise en charge"],
        "pt-BR": ["compatíve", "compatibil"], "zh-CN": ["支持"],
    },
}

CONCEPTS = {
    "theme": ("theme", {
        "ar":    ("ثيم",   ["تصميم"]),
        "de":    ("Theme", ["Design", "Thema"]),
        "es":    ("Tema",  ["Diseño"]),
        "fr":    ("Thème", ["Design"]),
        "pt-BR": ("Tema",  ["Design"]),
        "zh-CN": ("主题",   ["设计"]),
    }),
    "support": (r"R:\b(?:un)?support(s|ed|ing)?\b", {
        "ar":    ("مدعوم",  ["متوافق"]),
        "de":    ("Unterstützt", ["gefördert"]),
        "es":    ("Compatible", ["soportad", "soport"]),
        "fr":    ("Pris en charge", ["supporté", "supportée"]),
        "pt-BR": ("Compatível", ["suportad", "suporte"]),
        "zh-CN": ("支持",   ["兼容"]),
    }),
    "skin": ("skin", {
        "ar":    ("السكين", ["جلد", "الجلد"]),
        "de":    ("Skin",   ["Haut"]),
        "es":    ("Skin",   ["Piel"]),
        "fr":    ("Skin",   ["Peau"]),
        "pt-BR": ("Skin",   ["Pele"]),
        "zh-CN": ("皮肤",   ["外壳"]),
    }),
}


def java_maps():
    """The dotted-key tables inside I18n.java: the rail labels and page titles live here, not in the tsv files.

    This is the gap the first version of this check had: it read the tsv tables and found 80 rows, and missed
    "Themen-Engine" in the rail on every screen, because the rail is a dotted key in the Java map.
    """
    out = {}
    current = None
    for line in open(os.path.join(ROOT, "app/src/main/java/com/dsx/i18n/I18n.java"), encoding="utf-8"):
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
    return {k: v for k, v in out.items() if v}


def rows(path):
    out = []
    for line in open(path, encoding="utf-8"):
        if "\t" in line and not line.startswith("#"):
            key, value = line.rstrip("\n").split("\t", 1)
            out.append((key, value))
    return out


def report():
    """What each language actually calls a concept, counted over its own rows.

    The rival lists above can only find the alternatives somebody thought of. This prints the words a language
    really uses in the rows about a concept, most frequent first, so a split nobody listed shows up as two words
    near the top instead of hiding behind a green run.
    """
    import collections
    print("%-6s %-8s %6s  %s" % ("lang", "concept", "rows", "words used (most frequent first)"))
    for path in sorted(glob.glob(os.path.join(I18N, "*.tsv"))):
        code = os.path.basename(path)[:-4]
        for concept, (marker, _per_language) in CONCEPTS.items():
            words = collections.Counter()
            n = 0
            for key, value in rows(path):
                if not re.search(r"\b%s(e?s)?\b" % marker, key, re.IGNORECASE):
                    continue
                n += 1
                for w in re.findall(r"[^\W\d_]{4,}", value, re.UNICODE):
                    words[w.lower()] += 1
            top = ", ".join("%s(%d)" % (w, c) for w, c in words.most_common(6))
            print("%-6s %-8s %6d  %s" % (code, concept, n, top))
    return 0


def main():
    faults = 0
    for path in sorted(glob.glob(os.path.join(I18N, "*.tsv"))):
        code = os.path.basename(path)[:-4]
        checked = 0
        for key, value in rows(path):
            for concept, (marker, per_language) in CONCEPTS.items():
                pattern = marker[2:] if marker.startswith("R:") else r"\b%s(e?s)?\b" % marker
                if not re.search(pattern, key, re.IGNORECASE):
                    continue
                if code not in per_language:
                    continue
                canonical, rivals = per_language[code]
                checked += 1
                if (code, key) in ALLOWED:
                    continue
                for rival in rivals:
                    if rival.lower() in value.lower():
                        faults += 1
                        print("%-6s %-6s %s: %r" % (code, concept, rival, key[:80]))
                needles = PRESENT.get(concept, {}).get(code, [])
                if needles and not any(n.lower() in value.lower() for n in needles):
                    faults += 1
                    print("%-6s %-6s missing %s: %r" % (code, concept, "/".join(needles), key[:80]))
        print("%-6s %d rows about a concept checked" % (code, checked))
    for code, entries in java_maps().items():
        if code not in ("ar", "de", "es", "fr", "pt", "zh"):
            continue
        checked = 0
        for key, value in entries.items():
            for concept, (marker, per_language) in CONCEPTS.items():
                pattern = marker[2:] if marker.startswith("R:") else r"\b%s(e?s)?\b" % marker
                if not re.search(pattern, key, re.IGNORECASE):
                    continue
                if code not in per_language:
                    continue
                checked += 1
                for rival in per_language[code][1]:
                    if rival.lower() in value.lower():
                        faults += 1
                        print("%-6s %-6s %s: %r (Java map)" % (code, concept, rival, key))
                needles = PRESENT.get(concept, {}).get(code, [])
                if needles and not any(n.lower() in value.lower() for n in needles):
                    faults += 1
                    print("%-6s %-6s missing %s: %r (Java map)" % (code, concept, "/".join(needles), key))
        print("%-6s %d dotted keys about a concept checked (Java map)" % (code, checked))
    if faults:
        print("\nFAIL: %d rows either call a concept something else or never name it at all" % faults)
        return 1
    print("\nOK: every row about a concept uses that language's word for it")
    return 0


if __name__ == "__main__":
    if "--report" in sys.argv:
        sys.exit(report())
    sys.exit(main())
