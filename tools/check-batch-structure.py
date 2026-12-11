#!/usr/bin/env python3
"""Refuse a batch file where control can walk from the main path into a subroutine it only meant to call.

Five defects in Setup.cmd tonight were the same shape, and each was found by a different person at a different hour:
a guard that did not leave (`if defined X call :Y` with `:Y` on the next line), a call whose label followed it
(`call :prune_groups` with `:prune_groups` below), and a record print that fell into the engine block. The individual
gotos are the symptom; this is the sweep, and it is the thing that should have existed before any of them.

The rule it enforces: for every label that some line calls, the statement immediately above that label must end
control - a goto, an exit, or a `goto :eof`. If it does not, a caller returning from the call, or a guard that does
not fire, walks straight into the body.

Exit 0 when the whole file obeys it, 1 with every offending line named.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SETUP = os.path.join(ROOT, "packaging", "windows", "Setup.cmd")

# Statements that end control before the next label.
# A line ends control when its LAST command is an unconditional goto or an exit. A conditional goto does not: that is
# exactly the defect this sweep exists for, and "if ... goto" was the shape of four of the five holes found tonight.
def ends_control(line):
    last = line.split("&")[-1].strip()
    return bool(re.match(r'(goto\s+:|goto\s+[A-Za-z0-9_]+\s*$|exit\s*/b|exit\s*$)', last, re.I))


def significant(lines):
    """(index, text) for every line that is code: no blanks, no rem lines."""
    out = []
    for i, l in enumerate(lines):
        t = l.strip()
        if not t or t.lower().startswith("rem"):
            continue
        out.append((i, l))
    return out


def main():
    if not os.path.isfile(SETUP):
        print("no Setup.cmd at %s" % SETUP, file=sys.stderr)
        return 1
    lines = open(SETUP, encoding="utf-8", errors="replace").read().splitlines()

    called = set()
    for _, l in significant(lines):
        for m in re.finditer(r'\bcall\s+:([A-Za-z0-9_]+)', l):
            called.add(m.group(1).lower())

    problems = []
    code = significant(lines)
    for pos, (i, line) in enumerate(code):
        m = re.match(r'\s*:([A-Za-z0-9_]+)\s*$', line)
        if not m:
            continue
        label = m.group(1).lower()
        if label not in called:
            continue          # a label nobody calls is a jump target, and falling into it is how a menu works
        if pos == 0:
            continue
        prev_i, prev = code[pos - 1]
        if not ends_control(prev):
            problems.append("line %d: :%s is called, and the line above it (line %d: %s) does not end control, so"
                            " the caller falls into the subroutine when it returns"
                            % (i + 1, label, prev_i + 1, prev.strip()[:70]))

    # The guard form: `if defined X call :Y` whose next reachable line is a label, which is the same hole with the
    # guard removed. It is a separate arm because the guard is not a goto and never was.
    for pos, (i, line) in enumerate(code):
        if re.match(r'\s*if\s+(not\s+)?defined\s+[A-Za-z0-9_]+\s+call\s+:', line, re.I):
            if pos + 1 < len(code):
                nxt = code[pos + 1][1].strip()
                if nxt.startswith(":"):
                    problems.append("line %d: a guard falls into the label on the next line, so the guard does"
                                    " nothing" % (i + 1))

    if problems:
        for p in problems:
            print("FAIL  " + p)
        print("batch structure: %d problem(s) over %d called label(s)" % (len(problems), len(called)))
        return 1
    print("ok  every called label ends control before it: %d called labels in Setup.cmd, none reachable by"
          " falling out of the line above" % len(called))
    return 0


if __name__ == "__main__":
    sys.exit(main())
