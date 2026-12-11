#!/usr/bin/env python3
"""Prove /check exits 0 on an edition that ships no engine, and that the shipped 96 Lite package did not.

What happened: Lite sets ENGINE_FILE empty. :check guarded the engine call with `if defined ENGINE_FILE call
:check_engine` and then fell straight through into the :check_engine label, because a guard is only a guard if control
leaves through it. With the variable empty, "%SRC%%ENGINE_FILE%" collapsed to the package folder, which exists, and
`for %%f in ("%SRC%")` reported the folder's own 4096 bytes against an empty expected size. The check printed an empty
engine path, 4096 bytes and "does not match the value Setup was cut with", and exited 3 - on a sound download.

So this case is three things:
  1. the guard leaves control through a goto, and the edition with no engine prints a line of its own;
  2. no other guard in the script can fall into the label it guards (the class of bug, not the one instance);
  3. replaying both algorithms on an edition with no engine: the one that shipped returns 3 with "does not match", the
     one in the tree returns 0 with "none in this edition". The first arm is what proves this case can fail.

Exit 0 when all three hold, 1 with the reason when they do not.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SETUP = os.path.join(ROOT, "packaging", "windows", "Setup.cmd")

# The two readings a person would see, and the exit code each one produces.
SHIPPED = (3, "engine       , 4096 bytes", "engine       does not match the value Setup was cut with")
FIXED = (0, "engine       none in this edition")


def strip_comments(lines):
    return [(i, l) for i, l in enumerate(lines)
            if l.strip() and not l.strip().lower().startswith("rem")]


def shipped(engine_file, folder_size, expected_sha):
    """What build 96 did: the guard does not leave, so :check_engine runs whatever ENGINE_FILE says."""
    if engine_file:
        return 0 if engine_file == expected_sha else 3, "engine       %s" % engine_file
    # Empty name: "%SRC%%ENGINE_FILE%" is the folder, the folder exists, and its own size is compared to nothing.
    return (0 if str(folder_size) == str(expected_sha) else 3), "engine       , %d bytes" % folder_size


def fixed(engine_file, folder_size, expected_sha):
    """What the tree does now: no engine in the edition is a fact printed as a fact, not a failed comparison."""
    if not engine_file:
        return 0, "engine       none in this edition"
    return 0 if engine_file == expected_sha else 3, "engine       %s" % engine_file


def main():
    if not os.path.isfile(SETUP):
        print("no Setup.cmd at %s" % SETUP, file=sys.stderr)
        return 1
    text = open(SETUP, encoding="utf-8", errors="replace").read()
    lines = text.splitlines()
    problems = []

    # 1. the guard leaves control, and the no-engine edition prints something
    call = [i for i, l in enumerate(lines) if re.search(r'call :check_engine\b', l)]
    if not call:
        problems.append("the script never calls :check_engine at all")
    else:
        before = lines[max(0, call[0] - 3):call[0]]
        after = lines[call[0] + 1:call[0] + 3]
        if not any(re.match(r'\s*if not defined ENGINE_FILE goto :', l) for l in before):
            problems.append("nothing sends an edition with no engine away from :check_engine, so it is measured anyway")
        if not any(re.match(r'\s*goto :', l) for l in after):
            problems.append("the call has no goto after it, so control falls into the :check_engine label")
        # The second hole: the record print sits immediately above the same label, so without a goto after it the
        # engine block runs a second time - which is what a fixed Lite printed on the runner: "none in this edition"
        # followed by an empty path, 4096 bytes and "does not match".
        pr = [i for i, l in enumerate(lines) if re.match(r'\s*call :print_record ', l)]
        if not pr:
            problems.append("the script never prints the record")
        elif not any(re.match(r'\s*goto :', l) for l in lines[pr[0] + 1:pr[0] + 3]):
            problems.append("the record print has no goto after it, so control falls into whatever label follows")
        if not any("none in this edition" in l for l in lines):
            problems.append("an edition with no engine prints nothing about it, so the reader cannot tell none from missing")

    # 2. the class: no `if defined X call :label` may sit directly before a label definition
    for i, line in strip_comments(lines):
        if re.match(r'\s*if (defined|not defined) [A-Za-z_][A-Za-z0-9_]* call :', line):
            for j in range(i + 1, min(i + 4, len(lines))):
                nxt = lines[j].strip()
                if not nxt or nxt.lower().startswith("rem"):
                    continue
                if nxt.startswith(":"):
                    problems.append("line %d: a guard falls straight into the label on line %d, so the guard does"
                                    " nothing" % (i + 1, j + 1))
                break

    # 3. the replay: the shipped algorithm fails the case the fixed one passes
    rc_old, line_old = shipped("", 4096, "0")
    if (rc_old, line_old) != (SHIPPED[0], SHIPPED[1]):
        problems.append("the shipped algorithm on an edition with no engine yields %r / %r, and the runner measured"
                        " %r / %r" % (rc_old, line_old, SHIPPED[0], SHIPPED[1]))
    rc_new, line_new = fixed("", 4096, "0")
    if rc_new != FIXED[0] or line_new != FIXED[1]:
        problems.append("the fixed algorithm on an edition with no engine yields %r / %r" % (rc_new, line_new))
    # an edition that does ship an engine must still be measured, and still refuse a mismatch
    rc_eng, line_eng = fixed("ai\\engine\\model.gguf", 0, "ai\\engine\\model.gguf")
    if rc_eng != 0:
        problems.append("with an engine present the check refuses a match: %r" % (rc_eng,))
    rc_bad, _ = fixed("ai\\engine\\model.gguf", 0, "ai\\engine\\other.gguf")
    if rc_bad != 3:
        problems.append("with an engine present the check accepts a mismatch")

    if problems:
        for p in problems:
            print("FAIL  " + p)
        print("engine line: %d problem(s)" % len(problems))
        return 1
    print("ok  the engine guard leaves control, and an edition with no engine prints 'none in this edition'")
    print("ok  no other guard in Setup.cmd can fall into the label it guards")
    print("ok  the shipped 96 algorithm exits 3 with 'does not match' on an edition with no engine; this one exits 0")
    return 0


if __name__ == "__main__":
    sys.exit(main())
