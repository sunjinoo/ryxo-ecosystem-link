#!/usr/bin/env python3
"""One product name, one form per language.

The rule the product follows: edition names stay Latin (Infinity reads Infinity everywhere), and the
product name follows the script of the language it is in - ريكسو in Arabic, 瑞克索 in Chinese, RYXO in
the Latin-script languages, where the running text may also use Ryxo.

This check counts the canonical form in every source that carries text, and fails on any other form
of the same name it can recognise. It found ريكزو on a skin card this morning; the point is that the
next one is found by a check rather than by a person reading a page.

It cannot judge whether a transliteration is good - only that there is one of it.

WHAT THE COUNTS SAID (16 Dec, values column only - the English key column carries the brand too and is
not counted). Both non-Latin tables carry the Latin form far more often than the script form: Arabic
ريكسو 18 against 61 RYXO and 13 Ryxo; Chinese 瑞克索 1 against 72 RYXO and 14 Ryxo.

The split is not random. "RYXO AI" is Latin in all 42 places in both languages with no exception, so
the feature name is settled and is not in question here. The product name standing on its own is:
Arabic uses ريكسو 18 times and a Latin form 32 times, Chinese uses 瑞克索 once (the About heading) and
a Latin form 44 times. So the answer to "which is it" is: Latin is the house form in running prose in
both languages, and the script form appears where the name is presented as the product's name rather
than mentioned inside a sentence. In Chinese that is one place, the About heading, and it is the only
one - if a second 瑞克索 appears in a sentence it will read as an outlier, which is why the counts are
printed here rather than hidden.

This check therefore fails on a wrong script form (ريكزو, or that same mistake behind a proclitic such
as وريكزو) and never on the Latin form, because the Latin form is what most strings use today. Making
the product name read ريكسو / 瑞克索 in every sentence would move 32 Arabic and 44 Chinese strings, all
of them on screen at once; that is a decision for the owner of the product, not for this script.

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
# تحريك (moving) from counting as variants, which a plain substring match did. A proclitic (و ف ب ل)
# is allowed in front of it - وريكزو is the same name with "and" on it - but only when the proclitic
# starts the word, so الفريك is not read as the name with a prefix.
ARABIC_VARIANT = re.compile(r"(?:(?<![\u0621-\u064A])[وفبل]|(?<![\u0621-\u064A]))(ريك[\u0600-\u06FF]*)")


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
    sample = "ريكسو نيكسوس وريكزو نيكسوس وتحريك الشريط وريكسو"
    good, bad = scan(sample, BRAND["ar"][0], BRAND["ar"][1])
    variants = {m.group(1) for m in ARABIC_VARIANT.finditer(sample) if m.group(1) != BRAND["ar"][0]}
    # the و-prefixed wrong form has to be caught too: it is the same mistake with "and" in front
    prefixed = "وريكزو" in sample and "ريكزو" in variants
    ok = good == 2 and variants == {"ريكزو"} and prefixed
    print("self test: canonical counted twice, ريكزو caught (also behind و), تحريك ignored -> %s (%d good, %s)"
          % ("pass" if ok else "FAIL", good, sorted(variants)))
    return 0 if ok else 1


def main():
    failures = 0
    print("%-6s %-10s %6s %6s %6s  %s" % ("lang", "form", "script", "RYXO", "Ryxo", "other forms found"))
    for code, (canonical, wrong) in BRAND.items():
        path = os.path.join(I18N, code + ".tsv")
        raw = open(path, encoding="utf-8").read()
        # the key column is English and carries the brand legitimately, so only values are counted
        text = "\n".join(l.split("\t", 1)[1] for l in raw.splitlines()
                         if "\t" in l and not l.startswith("#"))
        good, bad = scan(text, canonical, wrong)
        variants = set()
        if code == "ar":
            for m in ARABIC_VARIANT.finditer(text):
                if m.group(1) != canonical:
                    variants.add(m.group(1))
        extra = ", ".join(sorted(variants)) if variants else ""
        latin = len(re.findall(r"RYXO", text))
        latin_title = len(re.findall(r"Ryxo", text))
        print("%-6s %-10s %6d %6d %6d  %s%s" % (code, canonical, good, latin, latin_title, extra,
                                                (" " + str(bad)) if bad else ""))
        failures += len(bad) + len(variants)

    # the skin data carries the product name too, in Arabic, and that is where the wrong form lived
    if os.path.exists(SKIN_DATA):
        text = open(SKIN_DATA, encoding="utf-8").read()
        # the file holds the names as \\uXXXX escapes, so the Arabic is decoded before it is searched
        decoded = text.encode("utf-8").decode("unicode_escape", errors="ignore")
        good, bad = scan(decoded, BRAND["ar"][0], BRAND["ar"][1])
        variants = {m.group(1) for m in ARABIC_VARIANT.finditer(decoded) if m.group(1) != BRAND["ar"][0]}
        print("%-6s %-10s %6d %6d %6d  %s" % ("skins", BRAND["ar"][0], good, 0, 0, ", ".join(sorted(variants))))
        failures += len(bad) + len(variants)

    if failures:
        print("\nFAIL: %d occurrences of the product name in a form other than the canonical one" % failures)
        return 1
    print("\nOK: one script form per language, and the skin data agrees. The Latin counts above are")
    print("    printed, not failed: see WHAT THE COUNTS SAID at the top of this file for why.")
    return 0


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        sys.exit(self_test())
    sys.exit(main())
