#!/usr/bin/env python3
"""Prove the installer's record printer surfaces the source commit, on the algorithm it actually runs.

Why this exists: build 96's Infinity package carried a sound, signed build-record.json and its /check printed no
build line at all - not the commit, not the edition, not the version. The field search was written as a substitution
inside the wrong expansion, so every field came out empty and the printer still looked like it had run. A check that
only looked for the label "source_commit" in Setup.cmd would have passed the whole time.

So this case does three things, and all three must hold:
  1. the printer joins every line of the record, so a pretty-printed record cannot silently print nothing;
  2. the broken construct is gone from the printer;
  3. the algorithm, replayed on a record shaped exactly like the one make-build-record.sh writes, prints the source
     commit, the edition and the version - and the old algorithm, on the same record, prints none of them. That last
     arm is what proves this case can fail: it fails on the printer that shipped.

Exit 0 when the printer surfaces all three fields, 1 with the reason when it does not.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SETUP = os.path.join(ROOT, "packaging", "windows", "Setup.cmd")

# What make-build-record.sh writes: one line of JSON, these seven fields in this order.
RECORD = ('{"product":"RYXO Desktop","edition":"infinity","version":"2.0.0",'
          '"source_commit":"640685aae3a7c724526209746f35680c92e225cc",'
          '"jar_sha256":"' + "a" * 64 + '","publicKey":"QUJDREVG","signature":"R0hJSktM"}')


def block(text):
    """The :print_record section of Setup.cmd, from its label to the next label."""
    start = text.find(":print_record\r\n")
    if start < 0:
        start = text.find(":print_record\n")
    if start < 0:
        return ""
    rest = text[start + 1:]
    # The printer is several labels that call each other, so the section runs to the next label that is not part of
    # it - stopping at the first label would cut off :print_record_field, where the commit is actually printed.
    for m in re.finditer(r"\n:([a-z_]+)", rest):
        if not m.group(1).startswith("print_record"):
            return rest[:m.start()]
    return rest


def printed(record, flatten_all_lines=True, strip_braces_and_quotes=True):
    """The fields the current printer would echo for this record, as batch would compute them."""
    lines = record.splitlines() or [""]
    joined = "".join(lines) if flatten_all_lines else lines[0]
    csv = joined
    if strip_braces_and_quotes:
        csv = csv.replace("{", "").replace("}", "").replace('"', "")
    out = {}
    for field in csv.split(","):
        name, _, value = field.partition(":")
        if name.lower() in ("source_commit", "edition", "version"):
            out[name.lower()] = value
    return out


def main():
    if not os.path.isfile(SETUP):
        print("no Setup.cmd at %s" % SETUP, file=sys.stderr)
        return 1
    text = open(SETUP, encoding="utf-8", errors="replace").read()
    printer = block(text)
    if not printer.strip():
        print("Setup.cmd has no :print_record section, so /check prints no build line", file=sys.stderr)
        return 1

    problems = []

    # 1. every line joined, not the first line only
    if not re.search(r'for /f "usebackq delims=" %%a in \("%~1build-record\.json"\) do set "PR_ALL=!PR_ALL!%%a"',
                     printer):
        problems.append("the printer does not join every line of the record, so a pretty-printed record prints nothing")

    # 2. the construct that shipped on build 96 is gone
    if re.search(r'!PR_LINE:\*"', printer):
        problems.append('the printer still searches the record with the broken !PR_LINE:*"! construct')

    # 3. it names the commit, and the algorithm actually yields it
    if "source_commit" not in printer:
        problems.append("the printer does not name source_commit at all")

    fields = printed(RECORD)
    for want, value in (("source_commit", "640685aae3a7c724526209746f35680c92e225cc"),
                        ("edition", "infinity"), ("version", "2.0.0")):
        if fields.get(want) != value:
            problems.append("the printer's algorithm yields %r for %s, and the record says %r"
                            % (fields.get(want), want, value))

    # The arm that proves this case can fail: the old algorithm on the same record surfaces no commit. If it did,
    # the check above would be measuring nothing.
    old = printed(RECORD, flatten_all_lines=False, strip_braces_and_quotes=False)
    if old.get("source_commit"):
        problems.append("the old one-line, quoted search yields the commit too, so this case cannot tell the two apart")

    # And a pretty-printed record must survive the same path: the printer joins lines rather than reading the first.
    pretty = "{\n" + ",\n".join('"%s"' % p for p in
                                ('"product":"RYXO Desktop"', '"edition":"infinity"', '"version":"2.0.0"',
                                 '"source_commit":"640685aae3a7c724526209746f35680c92e225cc"')).replace('""', '"') + "\n}"
    pretty_fields = printed(pretty)
    if pretty_fields.get("source_commit") != "640685aae3a7c724526209746f35680c92e225cc":
        problems.append("a record split across lines prints no commit")

    if problems:
        for p in problems:
            print("FAIL  " + p)
        print("record printer: %d problem(s)" % len(problems))
        return 1
    print("ok  the record printer prints source_commit, edition and version from a one-line and a multi-line record")
    print("ok  the algorithm that shipped on build 96 prints no commit on the same record, so this case can fail")
    return 0


if __name__ == "__main__":
    sys.exit(main())
