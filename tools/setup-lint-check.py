#!/usr/bin/env python3
"""The two control-flow refusals in setup-lint.py fire on the shape that shipped, and stay quiet on the fixed file.

A lint is only worth what it refuses. The 2.0.0 package passed every cut-time check because none of them looked at
control flow: at 2a5ae0c a :fail_record block was inserted above the continuation and a second :fail_mismatch was
added, and cmd resolves a label to its first definition. So a jar that matched fell into the record failure and exited
9 on every Windows machine, and a jar that did not match jumped to a label that logged a match and installed it.

This builds the defect back into the current file three ways - the shipped shape at once, a duplicated label on its own,
a failure label after a conditional goto on its own - and requires the lint to refuse each for its own reason and to
pass the real file untouched.

Usage: tools/setup-lint-check.py [path-to-Setup.cmd]
Exit 0 when the lint refuses every injected shape and passes the real one, 1 with a line per case that is wrong.
"""
import re
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SETUP = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "packaging/windows/Setup.cmd"
LINT = ROOT / "packaging/setup-lint.py"

failed = 0


def check(what, ok, detail=""):
    global failed
    print(("PASS  " if ok else "FAIL  ") + what + ((": " + detail) if detail and not ok else ""))
    if not ok:
        failed += 1


lines = SETUP.read_text(encoding="utf-8").split("\n")


def block(name):
    """The lines of a label's block: its label up to the next label or the end of the file."""
    start = next(i for i, line in enumerate(lines) if line.strip().lower() == ":" + name)
    end = start + 1
    while end < len(lines) and not re.match(r"^:[A-Za-z0-9_]+", lines[end].strip()):
        end += 1
    return lines[start:end]


def run_lint(text):
    # The real file loads a file it sits beside (the installation modes), and the lint follows that include. A temp
    # copy with no sibling would look like a package missing its table, so the include travels with every fixture: the
    # lint is being checked, not the staging.
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "Setup.cmd"
        path.write_text(text, encoding="utf-8")
        beside = Path(tmp) / "install-modes.cmd"
        source = SETUP.parent / "install-modes.cmd"
        if source.is_file():
            beside.write_text(source.read_text(encoding="utf-8"), encoding="utf-8")
        result = subprocess.run([sys.executable, str(LINT), str(path)], capture_output=True, text=True)
    return result.returncode, result.stderr


def insert_after(predicate, block_lines):
    at = next(i for i, line in enumerate(lines) if predicate(line))
    return "\n".join(lines[:at + 1] + block_lines + lines[at + 1:])


mismatch = block("fail_mismatch")
mismatch_dup = [line.replace(":fail_mismatch", ":fail_mismatch_dup", 1) for line in mismatch]
# The branch line the block has to sit under for the fall-through case: the one that sends a non-matching jar to it.
branch = lambda line: re.match(r'^\s*if\s+"%HASH_RC%"=="1"\s+goto\s+:fail_mismatch', line, re.I)
# Anywhere well away from the step-2 branches, so a duplicated label is the only thing wrong with the file.
top = lambda line: line.strip().startswith("@echo off")

cases = [
    ("the real file passes the lint", None, (0, False, False)),
    ("the shipped shape is refused for both reasons at once",
     insert_after(branch, mismatch), (1, True, True)),
    ("a duplicated label on its own is refused",
     insert_after(top, mismatch), (1, True, False)),
    ("a failure label after a conditional goto on its own is refused",
     insert_after(branch, mismatch_dup), (1, False, True)),
]

for what, text, (want_rc, want_dup, want_fall) in cases:
    if text is None:
        rc, err = run_lint(SETUP.read_text(encoding="utf-8"))
    else:
        rc, err = run_lint(text)
    dup = "is defined 2 times" in err
    fall = "sits immediately after a conditional goto" in err
    check(what, rc == want_rc and dup == want_dup and fall == want_fall,
          "exit %d, duplicated label %s, fall-through %s, stderr: %s"
          % (rc, dup, fall, err.strip().replace("\n", " | ") or "(empty)"))

# The sixth check refuses a %0 or %~f0 read after the switch loop. It exempts reads inside a label reached with
# `call :name`, and a label such read reaches by its own gotos, so this is here to prove that exemption did not turn
# the check off for the main flow: the .19 Setup's uninstall read `%~f0` after the loop and copied the last switch.
rc, err = run_lint(insert_after(lambda line: line.strip() == ":install_1", ["echo   %~f0"]))
check("a %~f0 read after the switch loop is still refused",
      rc == 1 and "after the switch loop" in err,
      "exit %d, stderr: %s" % (rc, err.strip().replace("\n", " | ") or "(empty)"))

print()
if failed:
    print("SETUP LINT: %d case(s) failed" % failed)
    sys.exit(1)
print("SETUP LINT: both control-flow refusals fire on the shape that shipped and are silent on the fixed file")
