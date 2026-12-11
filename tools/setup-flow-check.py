#!/usr/bin/env python3
"""Setup.cmd step 2 continues on a match and stops on everything else, and no failure is reachable by falling through.

A batch file's control flow is not a text pattern, so this reads the file and walks it: from :install_2, with a given
result from the jar check and from the record check, it follows the gotos and reports where the run ends - the install,
or a failure with its exit code. That is the thing the Windows runner measures for real; this is the same question asked
of the text before a package is cut.

Why it exists: at 2a5ae0c a :fail_record block was inserted between the branches and the continuation, so a jar that
matched fell into the record failure and exited 9, and a jar that did not match jumped to a :fail_mismatch label that
was the continuation - the check that is supposed to stop a substituted jar let it through. Both are cases here.

Usage: tools/setup-flow-check.py [path-to-Setup.cmd]
Exit 0 when every case ends where it must, 1 with a line per case that does not.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SETUP = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "packaging/windows/Setup.cmd"

failed = 0


def check(what, ok, detail=""):
    global failed
    print(("PASS  " if ok else "FAIL  ") + what + ((": " + detail) if detail and not ok else ""))
    if not ok:
        failed += 1


lines = SETUP.read_text(encoding="utf-8", errors="replace").splitlines()
labels = {}
for i, line in enumerate(lines):
    m = re.match(r"^:([A-Za-z0-9_]+)\s*$", line.strip())
    if m:
        labels.setdefault(m.group(1), []).append(i)


def block(name):
    """The lines of a label's block: its label up to the next label or the end of the file."""
    start = labels[name][0]
    end = start + 1
    while end < len(lines) and not re.match(r"^:[A-Za-z0-9_]+\s*$", lines[end].strip()):
        end += 1
    return lines[start:end]


def jump(line):
    m = re.search(r"goto\s+:([A-Za-z0-9_]+)", line, re.I)
    return m.group(1) if m else None


def walk(hash_rc, rec_rc, start="install_2"):
    """Follow the file from a label and say where the run ends: ('install',) or ('exit', code) or ('label', name)."""
    if start not in labels:
        return ("missing", start)
    i = labels[start][0] + 1
    seen = 0
    while i < len(lines):
        seen += 1
        if seen > 2000:
            return ("loop", "")
        raw = lines[i]
        line = raw.strip()
        i += 1
        if not line or line.lower().startswith("rem"):
            continue
        if line.startswith(":"):
            name = line[1:].split()[0]
            if name == "install_3" or name.startswith("install_2_runtime_done"):
                return ("install", name)
            continue
        low = line.lower()
        if low.startswith("call :check_record"):
            # the record check's answer is the case's input
            if i < len(lines) and "REC_RC=%ERRORLEVEL%" in lines[i]:
                i += 1
            if rec_rc == 1:
                return walk(hash_rc, rec_rc, "fail_record") if "fail_record" in labels else ("missing", "fail_record")
            continue
        if low.startswith("call :"):
            continue
        if re.match(r"^goto\s+:(\w+)$", low):
            target = re.match(r"^goto\s+:(\w+)$", low).group(1)
            if target not in labels:
                return ("missing", target)
            if target.startswith("install"):
                return ("install", target)
            i = labels[target][0] + 1
            continue
        if low.startswith("exit /b") or low.startswith("exit /b "):
            m = re.search(r"exit /b\s+(\d+)", low)
            return ("exit", int(m.group(1)) if m else 0)
        target = None
        m = re.match(r'if\s+not\s+"%(\w+)%"=="([^"]*)"\s+goto\s+:(\w+)', line, re.I)
        if m:
            if str({"HASH_RC": hash_rc, "REC_RC": rec_rc}.get(m.group(1), "")) != m.group(2):
                target = m.group(3)
        else:
            m = re.match(r'if\s+"%(\w+)%"=="([^"]*)"\s+goto\s+:(\w+)', line, re.I)
            if m:
                if str({"HASH_RC": hash_rc, "REC_RC": rec_rc}.get(m.group(1), "")) == m.group(2):
                    target = m.group(3)
            else:
                m = re.match(r"if\s+not\s+defined\s+(\w+)\s+goto\s+:(\w+)", line, re.I)
                if m and m.group(1) == "ENGINE_FILE":
                    target = m.group(2)
        if target:
            if target not in labels:
                return ("missing", target)
            if target.startswith("install"):
                return ("install", target)
            i = labels[target][0] + 1
            if target.startswith("fail"):
                continue
    return ("fell-off-the-end", "")


# The cases. A match installs; a mismatch, a missing tool and an unknown result each stop, with their own code.
cases = [
    ("a jar that matches continues into the install", (0, 0), ("install",)),
    ("a matching jar with no usable record stops at the record failure", (0, 1), ("exit", 9)),
    ("a jar that does not match stops as a mismatch", (1, 0), ("exit", 3)),
    ("a checksum that could not be made stops as a missing tool", (3, 0), ("exit", 4)),
    ("a result that is none of the three does not continue", (9, 0), ("exit", 7)),
]
for what, (hrc, rrc), want in cases:
    got = walk(hrc, rrc)
    ok = got[0] == want[0] and (want[0] == "install" or got[1:] == want[1:])
    check(what + " (jar check result %d, record result %d)" % (hrc, rrc), ok,
          "ended at %s, wanted %s" % (got, want))

# No failure label may sit inside the block that runs between the branches and the continuation: that is the shape
# that made a matching jar exit 9.
start = labels.get("install_2", [None])[0]
end = labels.get("install_3", [len(lines)])[0]
inside = [lines[i].strip() for i in range(start, end) if lines[i].strip().startswith(":fail")]
check("no failure label sits between the jar check and the install", not inside, "found " + ", ".join(inside))

# The success continuation is its own label and cannot be entered by falling through: the line above it is a goto,
# so a conditional that does not fire never arrives at it.
cont = labels.get("hash_matched", [None])[0]
if cont is None:
    check("the success continuation is a label of its own", False, "there is no :hash_matched")
else:
    before = cont - 1
    while before > 0 and (not lines[before].strip() or lines[before].strip().lower().startswith("rem")):
        before -= 1
    check("the success continuation can only be entered by its goto",
          re.match(r"^goto\s+:hash_matched$", lines[before].strip(), re.I) is not None,
          "the line above :hash_matched is %r" % lines[before].strip())
    check("nothing falls into the success continuation from the branches",
          walk(9, 0)[0] == "exit", "an unknown result reached %s" % (walk(9, 0),))

# A duplicated label shadows the real one, which is how the mismatch failure became unreachable.
for name in ("fail_record", "fail_mismatch", "fail_no_tool"):
    check("the label :%s is defined once" % name, len(labels.get(name, [])) == 1,
          "defined %d time(s)" % len(labels.get(name, [])))

# And the record failure has to be reachable at all, from the record check that names it.
record_line = next((i for i, l in enumerate(lines)
                    if re.search(r'if\s+"%REC_RC%"=="1"\s+goto\s+:fail_record', l, re.I)), None)
check("the record check names the record failure", record_line is not None)

# The record check has to be about the jar that is in the folder, and the mismatch check about whether that jar is the
# one this Setup was cut with. Two different questions: the record was compared with JAR_SHA, which answered neither.
record = block("check_record")
check("the record is compared with the hash of the jar on the disk",
      any(re.search(r'!REC_SHA!"=="%FILE_SHA%"', line, re.I) for line in record)
      and not any("JAR_SHA" in line and "REC_SHA" in line for line in record),
      "the record is compared with something else")

# The checksum routine is split into sections by its own gotos, so its region runs to the next subroutine.
hashfn = lines[labels["hash_matches"][0]:labels.get("log_start", [len(lines)])[0]]
check("the hash of the file on the disk is read out and kept",
      any(re.search(r'set "FILE_SHA=%GOT%"', line) for line in hashfn),
      "nothing keeps the value certutil printed")
check("the checksum is read rather than searched for",
      not any(re.search(r"findstr", line, re.I) for line in hashfn),
      "the expected string is still searched for in certutil's output, so the value on the disk is never read")

# Every refusal from step 3 on has to clean the partial copy and say what it did with it: the runner found
# Ryxo-staging created by a refused install and could not tell from the outside whether it was still there.
start = labels.get("install_4", [None])[0]
end = labels.get("install_6", [len(lines)])[0]
targets = {m.group(1) for i in range(start, end) for m in [re.search(r"(?:goto|call)\s+:(fail\w+)", lines[i], re.I)] if m}
check("step 3 and step 4 have failure labels to send a refusal to", bool(targets), "none found")
for name in sorted(targets):
    body = block(name)
    check(":%s removes the partial copy and says so" % name,
          any(re.search(r"call\s+:clean_stage", line, re.I) for line in body)
          and any("STAGE_NOTE" in line for line in body),
          "it does not call :clean_stage, or never prints STAGE_NOTE")

print()
if failed:
    print("SETUP FLOW: %d case(s) failed" % failed)
    sys.exit(1)
print("SETUP FLOW: every outcome of the jar check ends where it must")
