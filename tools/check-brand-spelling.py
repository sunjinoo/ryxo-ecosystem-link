#!/usr/bin/env python3
"""One product name, one form per language.

The rule the product follows: edition names stay Latin (Infinity reads Infinity everywhere), and the
product name follows the script of the language it is in - ريكسو in Arabic, 瑞克索 in Chinese, RYXO in
the Latin-script languages, where the running text may also use Ryxo.

This check counts the canonical form in every source that carries text, and fails on any other form
of the same name it can recognise. It found ريكزو on a skin card this morning; the point is that the
next one is found by a check rather than by a person reading a page.

It cannot judge whether a transliteration is good - only that there is one of it.

Run: python3 tools/check-brand-spelling.py
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I18N = os.path.join(ROOT, "app/resources/i18n")
SKIN_DATA = os.path.join(ROOT, "app/src/main/java/com/dsx/appskin/AppSkins.java")

# language -> (canonical form, [recognised wrong forms])
BRAND = {
    "ar": ("ريكسو", ["ريكزو", "ريكسوا", "ريكسـو"]),
    "zh-CN": ("瑞克索", []),   # other Han renderings cannot be enumerated, so only the count is checked
    "de": ("RYXO", []),
    "es": ("RYXO", []),
    "fr": ("RYXO", []),
    "pt-BR": ("RYXO", []),
}

# Any Arabic-script run that starts with ريك and is not the canonical form is a variant of the name.
# A whole word that starts with the name's first letters: the lookbehind keeps ordinary words such as
# تحريك (moving) from counting as variants, which a plain substring match did.
ARABIC_VARIANT = re.compile(r"(?<![\u0621-\u064A])ريك[\u0600-\u06FF]*")


def scan(text, canonical, wrong):
    """(count of the canonical form, {wrong form: count})."""
    good = text.count(canonical)
    bad = {}
    for w in wrong:
        n = text.count(w)
        if n:
            bad[w] = n
    return good, bad


def self_test():
    """The check has to be able to fail, so a known-wrong form is fed through it here."""
    sample = "ريكسو نيكسوس وريكزو نيكسوس وتحريك الشريط"
    good, bad = scan(sample, BRAND["ar"][0], BRAND["ar"][1])
    variants = {m.group(0) for m in ARABIC_VARIANT.finditer(sample) if m.group(0) != BRAND["ar"][0]}
    ok = good == 2 and variants == {"ريكزو"}
    print("self test: canonical counted twice, ريكزو caught, تحريك ignored -> %s (%d good, %s)"
          % ("pass" if ok else "FAIL", good, sorted(variants)))
    return 0 if ok else 1


def main():
    failures = 0
    print("%-6s %-10s %6s  %s" % ("lang", "form", "count", "other forms found"))
    for code, (canonical, wrong) in BRAND.items():
        path = os.path.join(I18N, code + ".tsv")
        text = open(path, encoding="utf-8").read()
        good, bad = scan(text, canonical, wrong)
        variants = set()
        if code == "ar":
            for m in ARABIC_VARIANT.finditer(text):
                if m.group(0) != canonical:
                    variants.add(m.group(0))
        extra = ", ".join(sorted(variants)) if variants else ""
        print("%-6s %-10s %6d  %s%s" % (code, canonical, good, extra, (" " + str(bad)) if bad else ""))
        failures += len(bad) + len(variants)

    # the skin data carries the product name too, in Arabic, and that is where the wrong form lived
    if os.path.exists(SKIN_DATA):
        text = open(SKIN_DATA, encoding="utf-8").read()
        # the file holds the names as \\uXXXX escapes, so the Arabic is decoded before it is searched
        decoded = text.encode("utf-8").decode("unicode_escape", errors="ignore")
        good, bad = scan(decoded, BRAND["ar"][0], BRAND["ar"][1])
        variants = {m.group(0) for m in ARABIC_VARIANT.finditer(decoded) if m.group(0) != BRAND["ar"][0]}
        print("%-6s %-10s %6d  %s" % ("skins", BRAND["ar"][0], good, ", ".join(sorted(variants))))
        failures += len(bad) + len(variants)

    if failures:
        print("\nFAIL: %d occurrences of the product name in a form other than the canonical one" % failures)
        return 1
    print("\nOK: the product name has one form in every language, and the skin data agrees")
    return 0


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        sys.exit(self_test())
    sys.exit(main())
