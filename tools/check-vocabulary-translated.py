#!/usr/bin/env python3
"""Every value in the skin vocabulary must be translated in every language.

The vocabulary in app/resources/skins/vocabulary.json is a closed set of phrases the skins page
composes its sentences from at run time. They never appear in the Java as literals, so the coverage
check cannot see them, and a missing value does not fail anything - it simply renders in English
inside a translated sentence, which is how "Umfang comprehensive" reached a German screen.

Shape names are looked up lowercased by SkinText, so they are checked in that form; every other
group is looked up as written.

A value that is genuinely the same word in a language is listed in ALLOWED with the reason, so it
is a decision rather than a miss. Anything else that comes out identical to the English is a fault.
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I18N = os.path.join(ROOT, "app/resources/i18n")
VOCAB = os.path.join(ROOT, "app/resources/skins/vocabulary.json")

LANGUAGES = ["ar", "de", "es", "fr", "pt-BR", "zh-CN"]

# Values that are correct untranslated in a given language, with the reason. Empty today.
ALLOWED = {
    # ("de", "Taskbar"): "German uses Taskbar as a loanword for the Windows taskbar",
}

LOWERCASED_GROUPS = {"shape_names"}


def vocabulary():
    """(group, lookup key, english value) for every string the page composes with."""
    data = json.load(open(VOCAB, encoding="utf-8"))
    out = []
    for group, value in data.items():
        if isinstance(value, dict):
            for _, text in value.items():
                if isinstance(text, str):
                    out.append((group, text.lower() if group in LOWERCASED_GROUPS else text, text))
        elif isinstance(value, list):
            for text in value:
                if isinstance(text, str):
                    out.append((group, text.lower() if group in LOWERCASED_GROUPS else text, text))
    return out


def table(code):
    rows = {}
    path = os.path.join(I18N, code + ".tsv")
    for line in open(path, encoding="utf-8"):
        if "\t" not in line:
            continue
        key, value = line.rstrip("\n").split("\t", 1)
        rows[key] = value
    return rows


def main():
    values = vocabulary()
    print("skin vocabulary: %d values in %d groups" % (len(values), len({g for g, _, _ in values})))
    failures = 0
    for code in LANGUAGES:
        rows = table(code)
        missing, same = [], []
        for group, key, english in values:
            if key not in rows or not rows[key].strip():
                missing.append((group, english))
            elif rows[key].strip() == english.strip() and (code, english) not in ALLOWED:
                same.append((group, english))
        print("%-6s missing %3d | identical to English %3d | translated %3d/%d"
              % (code, len(missing), len(same), len(values) - len(missing) - len(same), len(values)))
        for group, english in missing[:6]:
            print("    missing  [%s] %s" % (group, english))
        for group, english in same[:6]:
            print("    identical[%s] %s" % (group, english))
        failures += len(missing) + len(same)
    if failures:
        print("\nFAIL: %d untranslated vocabulary values" % failures)
        return 1
    print("\nOK: every vocabulary value is translated in every language")
    return 0


if __name__ == "__main__":
    sys.exit(main())
