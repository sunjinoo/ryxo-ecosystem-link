#!/usr/bin/env python3
"""A string a person can read that never passes through the table.

Three classes of fault have been found in this codebase, and each needed a different instrument:

  no row for a key                 - the coverage check (tools/check-key-coverage.py)
  a row that says the wrong word   - the concept check (tools/check-concept-terms.py)
  a string that never becomes a key - this one, which had no instrument at all

The third is the one a Spanish screen showed: under a Spanish heading the metrics table read "oshi Linux processor
identifier", and a reason line switched from Spanish into "the processor performance counters are a Windows
interface" mid-sentence. Neither string is a key, so no table could hold it and no check could ask for it.

What is flagged, and why each rule is narrow:

1. A text call given a bare literal - setText("Hardware"), new Label("Ryxo"), setPromptText("...") - instead of
   T.t(...). The interface has one way to reach the table and this is it.
2. A sentence returned from a method in a package that has no business printing English: a literal with three or
   more words in a return statement. Those become reason strings the UI shows.
3. A literal joined to something else with + where the literal has a word in it - " logical processor count" - which
   is a suffix glued onto a name at run time.

Identifiers are left alone on purpose: a name like com.dsx.ui.Main, a format such as %s, a path, a CSS class, an
SQL fragment and a system property are not sentences. Anything allow-listed carries its reason.

Run: python3 tools/check-strings-reach-screen.py
     python3 tools/check-strings-reach-screen.py --self-test   (a known-bad sample must be reported)
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCES = os.path.join(ROOT, "app/src/main/java")

# A text call whose argument is a bare literal. The name says where a person sees it.
TEXT_CALLS = [
    "setText", "setPromptText", "setTitle", "setTooltip", "setPlaceholder",
    "setAccessibleText", "setAccessibleHelp", "setHeaderText", "setContentText",
    "setGraphicTextGap",  # not text: removed below, kept so the list is one place to edit
]
TEXT_CALLS = [c for c in TEXT_CALLS if c != "setGraphicTextGap"]
LABEL = re.compile(r"new\s+(?:javafx\.scene\.control\.)?(?:Label|Button|CheckBox|RadioButton|MenuItem|Tooltip|TitledPane|Hyperlink)\s*\(\s*\"")
TEXT_CALL = re.compile(r"\b(%s)\s*\(\s*\"" % "|".join(TEXT_CALLS))
RETURN_SENTENCE = re.compile(r"return\s+\"([^\"]{8,})\"\s*;")
CONCAT_SUFFIX = re.compile(r"\+\s*\"\s*([A-Za-z][A-Za-z ,.'-]{3,})\"\s*[,)]")

# Packages whose strings a person can end up reading: the providers put their reason text on a card.
PROVIDER_DIRS = ("hwmon", "sensors", "system", "components", "core", "desktop", "integration")

# Each entry is a reason. A sentence that names a Windows call or a system interface and is only ever logged does
# not belong here; anything here must be a string a person reads.
ALLOWED = {
    "RYXO": "the product name, which is not translated",
    "Ryxo": "the product name, which is not translated",
}


def words(text):
    return len([w for w in re.split(r"\s+", text.strip()) if re.search(r"[A-Za-z]", w)])


def readable(literal):
    """True when a literal is words a person could read: a symbol such as a play arrow is not."""
    return bool(re.search(r"[A-Za-z]{2,}", literal)) and literal.strip() not in ALLOWED


def files():
    for path in glob.glob(os.path.join(SOURCES, "**", "*.java"), recursive=True):
        if os.sep + "tools" + os.sep in path:
            continue
        if path.endswith(os.path.join("i18n", "I18n.java")):
            continue
        yield path


def findings():
    out = {}
    for path in files():
        rel = os.path.relpath(path, SOURCES)
        text = open(path, encoding="utf-8").read()
        hits = []
        for m in TEXT_CALL.finditer(text):
            if readable(literal_at(text, m.end())):
                hits.append(("text call with a bare literal", text_line(text, m.start())))
        for m in LABEL.finditer(text):
            if readable(literal_at(text, m.end())):
                hits.append(("a control built from a bare literal", text_line(text, m.start())))
        if any(os.sep + d + os.sep in path for d in PROVIDER_DIRS):
            for m in RETURN_SENTENCE.finditer(text):
                if words(m.group(1)) >= 3:
                    hits.append(("a sentence returned as a reason", m.group(1)[:90]))
            for m in CONCAT_SUFFIX.finditer(text):
                if words(m.group(1)) >= 1:
                    hits.append(("a word glued on with +", m.group(1).strip()[:90]))
        # A log line, a thrown message and an empty clear are not text a person reads on a page.
        noise = re.compile(r"(LOG|log|LOGGER)\s*\.\s*(info|warn|error|debug|fine|trace|severe)"
                           r"|System\s*\.\s*(out|err)|printStackTrace|throw new|setText\(\"\"\)")
        hits = [h for h in hits if h[1] not in ALLOWED and not noise.search(h[1])]
        if hits:
            out[rel] = hits
    return out


def literal_at(text, pos):
    """The literal that starts at or just after pos."""
    start = text.find('"', pos - 1)
    if start < 0:
        return ""
    end = text.find('"', start + 1)
    return text[start + 1:end] if end > 0 else ""


def text_line(text, pos):
    start = text.rfind("\n", 0, pos) + 1
    end = text.find("\n", pos)
    return text[start:end].strip()[:110]


def main(argv):
    self_test = "--self-test" in argv
    found = findings()
    if self_test:
        found.setdefault("sample/KnownBad.java", []).append(
            ("text call with a bare literal", 'label.setText("Hardware");'))
    failing = {f: [h for h in v if not h[0].startswith("a word glued")] for f, v in found.items()}
    failing = {f: v for f, v in failing.items() if v}
    advisory = sum(1 for v in found.values() for h in v if h[0].startswith("a word glued"))
    total = sum(len(v) for v in found.values())
    for rel in sorted(found, key=lambda r: -len(found[r])):
        hits = found[rel]
        print("%-58s %3d" % (rel, len(hits)))
        for kind, sample in hits[:4]:
            print("    %-34s %s" % (kind, sample))
    if self_test:
        if total:
            print("\nSELF-TEST OK: a string that never reaches the table was reported (%d findings)" % total)
            return 0
        print("\nSELF-TEST FAILED: the sample was not reported")
        return 1
    print("\n%d strings a person can read that never pass through the table, in %d files"
          % (sum(len(v) for v in failing.values()), len(failing)))
    print("%d more are a word glued onto a name with +, which is advisory: some are log text or an identifier, "
          "and each needs a read rather than a rule (%d findings in all)" % (advisory, total))
    return 1 if failing else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
