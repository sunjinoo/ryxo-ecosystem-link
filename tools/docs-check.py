#!/usr/bin/env python3
"""The command-line document promises only what the shipped build does.

Three arms, each one a contradiction a person can hit:

1. Every flag the app's own --help prints is in docs/COMMAND-LINE.md. A flag a support call is told to type and a
   document that does not list it is a dead end.
2. Every flag a refusal or a page names is in the document, for the same reason: the product's own message tells a
   person to use it.
3. No -Ddsx.<name> property the document presents as a working switch is read through BuildFlags.testProperty, which
   returns the fallback in a shipped build. A document that promises a switch a shipped build ignores is the same
   defect class as a silent downgrade: it reads as the strong state and is not.

Exit 0 when every arm holds, 1 when any arm fails, and each failure is printed with what to do about it.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DOC = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "docs" / "COMMAND-LINE.md"
SRC = ROOT / "app" / "src" / "main" / "java" / "com" / "dsx"

failures = []


def check(ok, text):
    print(("PASS  " if ok else "FAIL  ") + text)
    if not ok:
        failures.append(text)


doc = DOC.read_text(encoding="utf-8")
sections = re.split(r"(?m)^## ", doc)
by_heading = {}
for s in sections[1:]:
    heading, _, body = s.partition("\n")
    by_heading[heading.strip()] = body


def documented(flag):
    return re.search(r"(?<![\w-])" + re.escape(flag) + r"(?![\w-])", doc) is not None


# Arm 1: the flags --help prints.
dsxapp = (SRC / "ui" / "DsxApp.java").read_text(encoding="utf-8")
usage = dsxapp.split("private static final String USAGE", 1)[1].split("public static void main", 1)[0]
help_flags = sorted(set(re.findall(r'"\s+(--[a-z][a-z0-9-]*)', usage)))
check(bool(help_flags), "--help's flags were found to check: " + ", ".join(help_flags))
for f in help_flags:
    check(documented(f), "the document lists " + f + ", which --help prints")

# Arm 2: flags the product names to a person in a refusal or a page.
message_files = [SRC / "integration" / "ActionListener.java"] + sorted((SRC / "ui" / "views").glob("*.java"))
named = {}
for path in message_files:
    for n, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        code = line.split("//", 1)[0]
        if "Log." in code or "ProcessBuilder" in code or "Autostart" in code:
            continue
        for lit in re.findall(r'"([^"\\]*(?:\\.[^"\\]*)*)"', code):
            # Only a sentence is a message to a person. A bare flag literal is an argument this app hands itself,
            # such as the autostart entry's --desktop-layer, and it is not something anybody is told to type.
            if len(lit.split()) < 3:
                continue
            for f in re.findall(r"--[a-z][a-z0-9-]*", lit):
                named.setdefault(f, []).append(path.name + ":" + str(n))
check(bool(named), "the flags a message names were found to check: " + ", ".join(sorted(named)))
for f in sorted(named):
    check(documented(f), "the document lists " + f + ", which " + ", ".join(named[f]) + " names to a person")

# Arm 3: every -D switch the document names is read somewhere, and the ones a shipped build ignores say so.
product = "".join(p.read_text(encoding="utf-8") for p in SRC.rglob("*.java") if "tools" not in p.parts)
gated = set(re.findall(r'testProperty\("dsx\.([A-Za-z0-9]+)"', product))
read_anywhere = set(gated) | set(re.findall(r'getProperty\("dsx\.([A-Za-z0-9]+)"', product))
doc_props = {}
for heading, body in by_heading.items():
    for prop in re.findall(r"-Ddsx\.([A-Za-z0-9]+)", heading + "\n" + body):
        place = (heading, body)
        if place not in doc_props.setdefault(prop, []):
            doc_props[prop].append(place)
for prop, places in sorted(doc_props.items()):
    # A switch the document promises and the code never reads is worse than an undocumented one: a person sets it,
    # nothing happens, and the silence reads as "it worked". A deleted switch has to take its line out of the document.
    check(prop in read_anywhere, "the document's -Ddsx." + prop + " is read by the product, not only documented")
    if prop not in gated:
        check(True, "the document's -Ddsx." + prop + " is read in a shipped build")
        continue
    for heading, body in places:
        ok = "test build" in heading.lower() or "test build" in body.lower()
        check(ok, "the section " + heading + " says -Ddsx." + prop + " needs a test build, because a shipped build"
                  " returns the fallback for it")

print()
if failures:
    print("docs-check: " + str(len(failures)) + " contradiction(s) between the document and the build")
    sys.exit(1)
print("docs-check: the document promises only what the build does")
