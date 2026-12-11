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


def walk(hash_rc, rec_rc, start="install_2", engine_rc=0, engine_file=True):
    """Follow the file from a label and say where the run ends: ('install',) or ('exit', code) or ('label', name).

    Three answers decide where the run goes - the jar check, the record check and the engine check - and all three are
    resolved here. ENGINE_RC used to be missing from this walk, so the engine branches at Setup.cmd:60-61 were walked
    through as if the engine check had passed: the answers were right by luck, because no line under those branches
    decided where step 2 ends.

    A line carrying goto or if that this walk cannot parse is now an 'unparsed' answer rather than a no-op. Skipping
    what it does not understand is how a batch file passes a bad package: a goto added under an `if exist` later would
    have been invisible to every case here while it silently moved the run past the checks.
    """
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
        understood = False   # the line is a branch this walk knows, whether or not its condition holds
        m = re.match(r'if\s+not\s+"%(\w+)%"=="([^"]*)"\s+goto\s+:(\w+)', line, re.I)
        if m:
            understood = True
            if str({"HASH_RC": hash_rc, "REC_RC": rec_rc, "ENGINE_RC": engine_rc}.get(m.group(1), "")) != m.group(2):
                target = m.group(3)
        else:
            m = re.match(r'if\s+"%(\w+)%"=="([^"]*)"\s+goto\s+:(\w+)', line, re.I)
            if m:
                understood = True
                if str({"HASH_RC": hash_rc, "REC_RC": rec_rc, "ENGINE_RC": engine_rc}.get(m.group(1), "")) == m.group(2):
                    target = m.group(3)
            else:
                m = re.match(r"if\s+not\s+defined\s+(\w+)\s+goto\s+:(\w+)", line, re.I)
                if m:
                    understood = True
                # `if not defined ENGINE_FILE goto ...` is the Lite path: an edition that carries no engine skips
                # the engine check entirely. Treating it as always taken walked every Max and Infinity case down the
                # Lite path, which is why the engine branches looked unreachable.
                if m and m.group(1) == "ENGINE_FILE" and not engine_file:
                    target = m.group(2)
        if not understood and (re.search(r"\bgoto\b", low) or low.startswith("if ")):
            # a branch this walk does not understand is a hole in the walk, not a line to step over
            return ("unparsed", raw.strip())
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
    ("a jar that matches continues into the install", (0, 0, 0), ("install",)),
    ("a matching jar with no usable record stops at the record failure", (0, 1, 0), ("exit", 9)),
    ("a jar that does not match stops as a mismatch", (1, 0, 0), ("exit", 3)),
    ("a checksum that could not be made stops as a missing tool", (3, 0, 0), ("exit", 4)),
    ("a result that is none of the three does not continue", (9, 0, 0), ("exit", 7)),
    # The engine check is a third answer, and it decides where the run goes at :465 and :466. Without ENGINE_RC in the
    # walk these two cases were walked through as if the engine had matched.
    ("an engine that does not match stops as an engine failure", (0, 0, 1), ("exit", 3)),
    ("an engine whose checksum could not be made stops as a missing tool", (0, 0, 3), ("exit", 4)),
    # An edition with no engine carries ENGINE_FILE empty and skips the check, which must reach the install.
    # engine 1, not engine 0: with engine 0 the case installs whether or not the Lite skip at :460 exists, so deleting
    # that line left every case green. This one follows the skip: no engine file means the engine result is never read.
    ("an edition with no engine skips the engine check and installs", (0, 0, 1, False), ("install",)),
]
for what, case, want in cases:
    hrc, rrc, erc = case[0], case[1], case[2]
    engine_file = case[3] if len(case) > 3 else True
    got = walk(hrc, rrc, engine_rc=erc, engine_file=engine_file)
    ok = got[0] == want[0] and (want[0] == "install" or got[1:] == want[1:])
    check(what + " (jar %d, record %d, engine %d%s)" % (hrc, rrc, erc, "" if engine_file else ", no engine"),
          ok, "ended at %s, wanted %s" % (got, want))

# And the Lite skip the no-engine case follows has to be the thing that case is sensitive to: delete that line in a
# copy of the file and the same case must stop instead of installing. Without this the case can be green for a reason
# that has nothing to do with the skip - with engine 0 it installs either way.
_lite_start = labels["install_2"][0]
_lite_end = labels.get("install_3", [len(lines)])[0]
_skip_at = next((i for i in range(_lite_start, _lite_end)
                 if re.match(r"^if not defined ENGINE_FILE goto", lines[i].strip(), re.I)), None)
check("the no-engine skip is present in step 2", _skip_at is not None)
if _skip_at is not None:
    _skip_line = lines[_skip_at]
    try:
        del lines[_skip_at]
        got = walk(0, 0, engine_rc=1, engine_file=False)
    finally:
        lines.insert(_skip_at, _skip_line)
    check("with the no-engine skip deleted, the no-engine case stops instead of installing",
          got[0] == "exit", "ended at %s, so that case does not follow the skip" % (got,))

# And the walk must refuse a branch it does not understand rather than step over it. One line is planted in a copy of
# the file at the first line after :install_2 - an `if exist ... goto` in the shape a later edit would plausibly add -
# and the walk has to answer 'unparsed' with that line. The file itself is not modified: the planted line replaces one
# line in memory, then the original is put back.
_original = lines[labels["install_2"][0] + 1]
try:
    lines[labels["install_2"][0] + 1] = 'if exist "%SRC%stale.txt" goto :install_3'
    got = walk(0, 0, engine_rc=0)
finally:
    lines[labels["install_2"][0] + 1] = _original
check("a branch the walk cannot parse fails the walk instead of being skipped",
      got[0] == "unparsed" and "stale.txt" in got[1], "ended at %s" % (got,))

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
