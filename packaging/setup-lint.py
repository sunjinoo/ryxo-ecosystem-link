"""Cut-time guards for a stamped Setup.cmd.

Five checks, each one the durable form of a defect that actually shipped:

1. A variable used but never set. The .7 Setup printed its destination correctly
   and handed an empty one to the copy, because one line read %STAGE_DIR% and the
   copy read %STAGE%, which nothing sets.
2. A count taken from a directory listing (find /c, dir /s /b). Three versions of
   step 3 judged a good copy by a number and were wrong: 609 counted folders as
   files, then a count printed empty after a copy that worked. The copy is judged
   by xcopy's exit code and by the jar's checksum instead.
3. A value read in the same block that set it. %VAR% inside a parenthesised block
   or a FOR body is expanded when the block is parsed, before it runs, so a value
   the block sets is empty at the read. Those reads must use !VAR!.
4. A goto or call to a label that does not exist. The .12 Setup was cut with a `goto :fail_no_copy` and no such label,
   and both the install and the uninstall died on the machine that ran it.
5. A value read on the line that tests whether it exists, before anything has given
   it one. cmd expands %VAR% in a line before it runs any of that line, so
   `if defined X if %X% GEQ 1` becomes `if defined X if  GEQ 1` when X is unset, and
   cmd aborts the whole batch file there with "1 was unexpected at this time." The
   .18 package shipped exactly that in its uninstall, on a counter that is only set
   later in the file, so no entry point into the uninstall could run at all.
   The shape is refused unless an earlier line gives the variable a value, which is
   what makes the same shape safe elsewhere in the script.

Usage: python3 setup-lint.py <stamped Setup.cmd>
Exit 0 clean, 1 with the reasons on stderr.
"""
import re
import sys

path = sys.argv[1]
text = open(path, encoding="utf-8").read()
lines = text.split("\n")

BUILTIN = {
    "SystemRoot", "TEMP", "TMP", "LOCALAPPDATA", "APPDATA", "USERPROFILE", "USERNAME",
    "DATE", "TIME", "PATH", "PATHEXT", "COMSPEC", "ERRORLEVEL", "CD", "RANDOM",
    "PROCESSOR_ARCHITECTURE", "ProgramFiles", "ProgramData", "ALLUSERSPROFILE",
}

assigned = set(re.findall(r'set\s+"?([A-Za-z_][A-Za-z0-9_]*)', text))

problems = []

# --- 1. used but never set ---------------------------------------------------
for number, line in enumerate(lines, 1):
    if line.strip().startswith("rem"):
        continue
    for pattern, label in ((r"%([A-Za-z_][A-Za-z0-9_]*)%", "%NAME%"),
                           (r"!([A-Za-z_][A-Za-z0-9_]*)!", "!NAME!")):
        for match in re.finditer(pattern, line):
            name = match.group(1)
            if name not in assigned and name not in BUILTIN:
                problems.append("line %d: %s reads %s, which is never set" % (number, label, name))

# --- 2. counting from a directory listing -----------------------------------
COUNTING = re.compile(r"find\s+/c|find\s+/v|dir\s+/s\b.*?/b|dir\s+/b\b.*?/s", re.I)
for number, line in enumerate(lines, 1):
    if line.strip().startswith("rem"):
        continue
    if COUNTING.search(line):
        problems.append(
            "line %d: counts entries from a directory listing (%s); judge the copy by xcopy's exit code "
            "and the jar's checksum instead" % (number, line.strip()[:60]))

# --- 3. a value read in the block that sets it ------------------------------
OPEN = re.compile(r"^\s*(?:if|else|for)\b.*\(\s*$", re.I)
OPEN_INLINE = re.compile(r"^\s*(?:if|else|for)\b.*\(.*\)\s*$", re.I)
CLOSE = re.compile(r"^\s*\)")
FOR_DO = re.compile(r"^\s*for\b.*?\bdo\b(?!\s*\()", re.I)

depth = 0
scope = [set()]
for number, line in enumerate(lines, 1):
    stripped = line.strip()
    if stripped.startswith("rem") or not stripped:
        continue
    if OPEN.match(stripped):
        depth += 1
        scope.append(set())
    names_here = set(re.findall(r'set\s+"?([A-Za-z_][A-Za-z0-9_]*)', stripped))
    if depth:
        scope[-1] |= names_here
    inner = set()
    for group in scope:
        inner |= group
    body = depth or FOR_DO.match(stripped)
    if body:
        for match in re.finditer(r"%([A-Za-z_][A-Za-z0-9_]*)%", stripped):
            name = match.group(1)
            if name in inner:
                problems.append(
                    "line %d: %%%s%% is read inside a block that sets it; use !%s! there"
                    % (number, name, name))
    if FOR_DO.match(stripped):
        for match in re.finditer(r"%([A-Za-z_][A-Za-z0-9_]*)%", stripped):
            name = match.group(1)
            if name in names_here:
                problems.append(
                    "line %d: %%%s%% is read in the FOR body that sets it; use !%s!"
                    % (number, name, name))
    if CLOSE.match(stripped) and depth:
        depth -= 1
        scope.pop()
    if OPEN_INLINE.match(stripped):
        # a one-line if/for with both branches: no scope is kept for it
        pass

# --- 4. every goto and call target exists ------------------------------------
# A `goto :name` with no `:name` does not fail at cut time: it fails on the buyer's machine, with "The system cannot
# find the batch label specified", after whatever ran before it. That is how the .12 install and uninstall both died.
labels = {m.group(1).lower() for m in re.finditer(r"^\s*:([A-Za-z0-9_]+)", text, re.M)}
for number, line in enumerate(lines, 1):
    if line.strip().startswith("rem"):
        continue
    for match in re.finditer(r"\b(?:goto|call)\s+:([A-Za-z0-9_]+)", line, re.I):
        if match.group(1).lower() not in labels:
            problems.append("line %d: %s :%s, and there is no such label"
                            % (number, "goto" if "goto" in line.lower() else "call", match.group(1)))

# --- 5. a value read on the line that tests whether it exists -----------------
# `if defined NAME if %NAME% GEQ 1 ...` cannot work when NAME is unset, and it cannot be made to work by the guard
# either: the %NAME% is replaced before the line runs, so the guard never gets to skip anything. cmd sees
# `if defined NAME if  GEQ 1` and stops the batch file there. The shape is fine once an earlier line has given the
# variable a value, which is why the test below is about whether a value is there, not about the shape alone.
DEFINED = re.compile(r"\bif\s+(?:not\s+)?defined\s+([A-Za-z_][A-Za-z0-9_]*)", re.I)
set_at = {}
for number, line in enumerate(lines, 1):
    for match in re.finditer(r'set\s+"?([A-Za-z_][A-Za-z0-9_]*)', line):
        set_at.setdefault(match.group(1), []).append(number)


def set_before(name, number):
    return any(where < number for where in set_at.get(name, ()))


guarded = []
for number, line in enumerate(lines, 1):
    stripped = line.strip()
    if stripped.startswith("rem") or not stripped:
        continue
    if stripped.startswith(")") and guarded:
        guarded.pop()
    for name in guarded:
        if re.search(r"%%%s%%" % re.escape(name), stripped) and not set_before(name, number):
            problems.append(
                "line %d: reads %%%s%% inside a block guarded by `if defined %s`, and nothing sets %s before "
                "that line; the value is empty there" % (number, name, name, name))
    match = DEFINED.search(stripped)
    if match:
        name = match.group(1)
        if re.search(r"%%%s%%" % re.escape(name), stripped) and not set_before(name, number):
            problems.append(
                "line %d: reads %%%s%% on the line that tests `if defined %s`, and nothing sets %s before that "
                "line; cmd expands it to nothing before the test runs, and the batch file stops there with "
                "'1 was unexpected at this time.' Give %s a value on an earlier line"
                % (number, name, name, name, name))
        if stripped.endswith("("):
            guarded.append(name)

# --- 6. an argument read after the switch loop has shifted it ----------------
# `shift` moves %0 along with %1..%9, so a %~f0 or %* read after the loop that parses the switches is not the batch
# file and not its command line: it is the last switch, and whatever is left of the list. The .19 uninstall printed
# `copy /y "C:\quiet" ...` and removed nothing on every entry point for exactly that reason. The path and the command
# line have to be saved before the loop and read from those saved copies. Reads inside a label that is reached with
# `call :name` are that label's own arguments and are left alone.
SHIFT = re.compile(r"^\s*shift\s*$", re.I)
last_shift = max([number for number, line in enumerate(lines, 1) if SHIFT.match(line)] or [0])
if last_shift:
    called = {m.group(1).lower() for m in re.finditer(r"\bcall\s+:([A-Za-z0-9_]+)", text, re.I)}
    label_at = [(number, m.group(1).lower())
                for number, line in enumerate(lines, 1)
                for m in [re.match(r"^\s*:([A-Za-z0-9_]+)", line)] if m]

    def enclosing(number):
        name = None
        for at, label in label_at:
            if at >= number:
                break
            name = label
        return name

    ZERO = re.compile(r"%~?[a-zA-Z]*0\b|%0\b")
    STAR = re.compile(r"%\*")
    NUM = re.compile(r"%~?[a-zA-Z]*[1-9]\b")
    for number, line in enumerate(lines, 1):
        if number <= last_shift:
            continue
        stripped = line.strip()
        if stripped.startswith("rem") or not stripped:
            continue
        owner = enclosing(number)
        own_arguments = owner in called
        # A variable reference is removed before the search, so `%SRC%*` is a literal star after a variable and
        # `%C_DIM%0` is a coloured digit, not the batch file's own name.
        residual = re.sub(r"%[A-Za-z_][A-Za-z0-9_]*%", "", stripped)
        found = ZERO.search(residual)
        if found:
            problems.append(
                "line %d: reads %s after the switch loop has shifted the argument list; by then it is the last switch, "
                "not this file. Save %%~f0 before the loop and read that" % (number, found.group(0)))
        elif not own_arguments and STAR.search(residual):
            problems.append(
                "line %d: reads %%* after the switch loop has shifted the argument list; by then it is what is left "
                "of the list. Save it before the loop and read that" % number)
        elif not own_arguments:
            found = NUM.search(residual)
            if found:
                problems.append(
                    "line %d: reads %s after the switch loop has shifted the argument list; that argument is gone by "
                    "then. Save what is needed before the loop and read that" % (number, found.group(0)))

# --- 7. nothing may follow the re-execution handoff ---------------------------
# The handoff starts the removal and exits. cmd reads a batch file a line at a time and reads ahead, so a line after the
# handoff has to be read from a file the removal may already have deleted: on the .20 run that produced two
# "The system cannot find the path specified." lines and exit code 1 on the Add or remove entry point, while every other
# entry point returned 0. The handoff is therefore the last line of the file, and this refuses a cut where it is not.
handoff = None
for number, line in enumerate(lines, 1):
    if line.strip().startswith("rem"):
        continue
    if re.search(r"start\s+/b\s+/wait", line, re.I) and "%REEXEC_COPY%" in line:
        handoff = number
if handoff is None:
    problems.append("no re-execution handoff found: the uninstall path has no `start /b /wait ... %REEXEC_COPY%` line")
else:
    if "exit /b" not in lines[handoff - 1]:
        problems.append("line %d: the re-execution handoff does not exit on the same line, so cmd will read on" % handoff)
    for number, line in enumerate(lines, 1):
        if number <= handoff:
            continue
        if not line.strip() or line.strip().startswith("rem"):
            continue
        problems.append(
            "line %d: comes after the re-execution handoff on line %d; cmd reads ahead and the removal may have deleted "
            "this file by then, which is exit code 1 and two stderr lines on the Add or remove entry point. Nothing may "
            "follow the handoff" % (number, handoff))

if problems:
    for problem in problems:
        print("refusing to package: " + problem, file=sys.stderr)
    sys.exit(1)
sys.exit(0)
