#!/usr/bin/env python3
"""One concept, one word, in every language.

The coverage check asks whether a language has a string. The interface check asks whether the string was
translated at all. Neither asks whether the same idea is called the same thing from one line to the next, and
that is the fault a reader notices first: German said Design in one paragraph and Theme in the heading four
lines above it, and both checks were green.

So this holds a short list of concepts, the word each language uses for it, and the words that mean the concept
was translated a second way. A row whose English source names a concept must not contain a rival word for it.
The list is deliberately small and each entry is a decision, not a thesaurus.

Run: python3 tools/check-concept-terms.py
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I18N = os.path.join(ROOT, "app/resources/i18n")

CONCEPTS = {
    "theme": ("theme", {
        "ar":    ("ثيم",   ["تصميم"]),
        "de":    ("Theme", ["Design", "Thema"]),
        "es":    ("Tema",  ["Diseño"]),
        "fr":    ("Thème", ["Design"]),
        "pt-BR": ("Tema",  ["Design"]),
        "zh-CN": ("主题",   ["设计"]),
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


def rows(path):
    out = []
    for line in open(path, encoding="utf-8"):
        if "\t" in line and not line.startswith("#"):
            key, value = line.rstrip("\n").split("\t", 1)
            out.append((key, value))
    return out


def main():
    faults = 0
    for path in sorted(glob.glob(os.path.join(I18N, "*.tsv"))):
        code = os.path.basename(path)[:-4]
        checked = 0
        for key, value in rows(path):
            for concept, (marker, per_language) in CONCEPTS.items():
                if not re.search(r"\b%s\b" % marker, key, re.IGNORECASE):
                    continue
                if code not in per_language:
                    continue
                canonical, rivals = per_language[code]
                checked += 1
                for rival in rivals:
                    if rival in value:
                        faults += 1
                        print("%-6s %-6s %s: %r" % (code, concept, rival, key[:80]))
        print("%-6s %d rows about a concept checked" % (code, checked))
    if faults:
        print("\nFAIL: %d rows call a concept something other than the word this language uses for it" % faults)
        return 1
    print("\nOK: every row about a concept uses that language's word for it")
    return 0


if __name__ == "__main__":
    sys.exit(main())
