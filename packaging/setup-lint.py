"""Cut-time guards for a stamped Setup.cmd.

Nine checks, each one the durable form of a defect that actually shipped:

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
6. An argument read after the switch loop has shifted it. `shift` moves %0 with the
   rest, so a %~f0 read after the loop is the last switch, not the batch file.
7. A line after the re-execution handoff. cmd reads ahead, and the removal may have
   deleted the file by the time that line is read.
8. A label defined twice. cmd jumps to the first one, so the second is dead: at
   2a5ae0c a second :fail_mismatch was added above the real one, and a jar that did
   not match landed on a label that logged a match and installed it.
9. A failure label that sits immediately after a conditional goto. That is the
   fall-through shape: when the condition is false the run arrives at the failure
   label, which is how a jar that matched printed a build-record failure and exited
   9 on every machine. A failure label has to be reached by its own goto or call,
   never by a conditional that did not fire.

The last two are about control flow rather than text, and a lint that only checks that
goto targets exist is what let the 2.0.0 package through. They refuse the shape, not a
particular line, so the same mistake cannot be reintroduced by a different edit.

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

# --- the files this one calls beside itself ----------------------------------
# Setup.cmd calls the generated mode table as a separate file, and that table is what gives QUIET_MODE, the MODE_*
# labels and the GROUP_*_PATH names their values. A lint that read only this file would call every one of them unset
# and refuse a correct package, so a `call "%~dp0NAME.cmd"` is read as well, and a call to a file that is not beside
# the package is itself a refusal: that package exits 2 on the buyer's machine before it installs anything.
import os
HERE = os.path.dirname(os.path.abspath(path))
for number, line in enumerate(lines, 1):
    if line.strip().startswith("rem"):
        continue
    for match in re.finditer(r'call\s+"%~dp0([^"%]+\.cmd)"', line, re.I):
        include = os.path.join(HERE, match.group(1))
        if not os.path.isfile(include):
            problems.append("line %d: calls %s beside it, and that file is not in the package"
                            % (number, match.group(1)))
            continue
        with open(include, encoding="utf-8", errors="replace") as handle:
            assigned |= set(re.findall(r'set\s+"?([A-Za-z_][A-Za-z0-9_]*)', handle.read()))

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

# --- 1b. a file the installer hands to a program, read before anything writes it ------
# Step 3 hands xcopy an /EXCLUDE file. On 11 December that file was not there when xcopy ran: "Can't read file:
# C:\Users\RUNNER~1\AppData\Local\Temp\ryxo-exclude.txt", and the install stopped at 3/8 with exit 5. The writer
# existed, in a subroutine, and the reader came first in the file. A call makes that correct, so the rule is about
# reachability rather than line order: a path the installer passes to a program that will read it must be written
# earlier in the run, either by a redirect or by a call to a label whose body writes it.
# Two narrowings keep this from firing on correct code. A read guarded on the same line by `if exist` is the right
# shape and is skipped: the pid file the uninstall reads is written by the application, not by this installer. And the
# `<` form is only judged for temp-backed paths, which are the ones this file is responsible for creating.
label_span = {}
order = [(number, re.match(r"^\s*:([A-Za-z0-9_]+)", line).group(1).lower())
         for number, line in enumerate(lines, 1) if re.match(r"^\s*:([A-Za-z0-9_]+)", line)]
for index, (start_at, name) in enumerate(order):
    end_at = order[index + 1][0] - 1 if index + 1 < len(order) else len(lines)
    label_span.setdefault(name, (start_at, end_at))

TEMP_BASES = ("%TEMP%", "%TMP%", "%USERPROFILE%", "%LOCALAPPDATA%")
TEMP_SET = re.compile(r'set\s+"?([A-Za-z_][A-Za-z0-9_]*)=(.*?)"?\s*$')
temp_vars = {}
for number, line in enumerate(lines, 1):
    match = TEMP_SET.search(line)
    if match and any(base.lower() in match.group(2).lower() for base in TEMP_BASES):
        temp_vars[match.group(1)] = match.group(2).strip()


def writes_var(var, first, last):
    pattern = re.compile(r'>\s*"?%' + re.escape(var) + r'%', re.I)
    return any(pattern.search(lines[i - 1]) for i in range(first, last + 1))


FILE_SWITCH = re.compile(r'/EXCLUDE:\s*"?%([A-Za-z_][A-Za-z0-9_]*)%|<\s*"?%([A-Za-z_][A-Za-z0-9_]*)%', re.I)
for number, line in enumerate(lines, 1):
    stripped = line.strip()
    if stripped.startswith("rem") or not stripped:
        continue
    if re.search(r"\bif\s+(?:not\s+)?exist\b", stripped, re.I):
        continue
    for match in FILE_SWITCH.finditer(line):
        var = match.group(1) or match.group(2)
        if match.group(2) and var not in temp_vars:
            continue
        ok = writes_var(var, 1, number - 1)
        if not ok:
            for call_number, call_line in enumerate(lines[:number - 1], 1):
                if call_line.strip().startswith("rem"):
                    continue
                called = re.search(r"\bcall\s+:([A-Za-z0-9_]+)", call_line, re.I)
                if called and called.group(1).lower() in label_span:
                    span_start, span_end = label_span[called.group(1).lower()]
                    if writes_var(var, span_start, span_end):
                        ok = True
                        break
        if not ok:
            problems.append(
                "line %d: hands %%%s%% to a program that reads it, and nothing before this line writes that file: "
                "no redirect into it and no call to a label that writes it" % (number, var))

# --- 1c. one temporary path, one form ---------------------------------------
# The same file built two ways is a defect that works on one machine and fails on another, because %TEMP% and
# %USERPROFILE%\AppData\Local\Temp are the same folder only sometimes. A temp file the installer names must have
# exactly one base in this file. Only names with an extension count: the staging and install folders are built under
# %TEMP% on purpose, and a folder is not a file.
bases_by_name = {}
for number, line in enumerate(lines, 1):
    match = TEMP_SET.search(line)
    if not match:
        continue
    value = match.group(2).strip()
    base = next((b for b in TEMP_BASES if b.lower() in value.lower()), None)
    if not base:
        continue
    leaf = re.split(r"[\\/]", value.rstrip("\\"))[-1].lower()
    if "." not in leaf:
        continue
    bases_by_name.setdefault(leaf, {}).setdefault(base.upper(), []).append(number)
for leaf, bases in sorted(bases_by_name.items()):
    if len(bases) > 1:
        problems.append("the temp file %s is built with %d different bases (%s); one file, one form"
                        % (leaf, len(bases), ", ".join(sorted(bases))))

# --- 1g. a removal depends on nothing in the package ------------------------
# A removal used to refuse because the mode table was loaded for every invocation and a removal has no use for it: the
# uninstall stopped for a file it never reads. A person who wants the program gone should be blocked by nothing except
# the files that are there. So the uninstall section may not test for a file the package carries, and the removal must
# be dispatched before the mode table is loaded.
UNINSTALL_START = None
for number, line in enumerate(lines, 1):
    if re.match(r"^\s*:uninstall\s*$", line):
        UNINSTALL_START = number
        break
if UNINSTALL_START is not None:
    PACKAGE_FILES = re.compile(
        r"install-modes\.cmd|build-record\.(?:json|txt)|lib\\ryxo\.jar|runtime\\(?:bin|lib)\\", re.I)
    for number in range(UNINSTALL_START, len(lines) + 1):
        stripped = lines[number - 1].strip()
        if stripped.startswith("rem") or not stripped:
            continue
        if PACKAGE_FILES.search(stripped) and re.search(r"\bif\s+(?:not\s+)?exist\b", stripped, re.I):
            problems.append(
                "line %d: the uninstall tests for a file the package carries (%s); a removal may not depend on "
                "anything but the files that are there" % (number, stripped[:60]))
else:
    print("   no :uninstall label in this file, so the removal checks do not apply")

DISPATCH = None
for number, line in enumerate(lines, 1):
    if re.match(r"^\s*:dispatch\s*$", line):
        DISPATCH = number
        break
if DISPATCH is not None:
    load_at = next((n for n in range(DISPATCH, len(lines) + 1)
                    if re.search(r"^\s*call\s+:load_modes\b", lines[n - 1], re.I)), None)
    removal_at = next((n for n in range(DISPATCH, len(lines) + 1)
                       if re.search(r"goto\s+:uninstall\b", lines[n - 1], re.I)), None)
    if removal_at is None:
        print("   could not follow the removal: no goto :uninstall after :dispatch, so I do not know when a removal is "
              "dispatched - this is a statement about my check, not about the file")
    elif load_at is None:
        print("   removal dispatched at line %d; the mode table is not loaded on the dispatch path at all" % removal_at)
    elif removal_at < load_at:
        print("   removal dispatched at line %d, before the mode table is loaded at line %d" % (removal_at, load_at))
    else:
        problems.append(
            "line %d: the mode table is loaded at line %d before the removal is dispatched at line %d, so a removal "
            "still depends on a file it has no use for" % (load_at, load_at, removal_at))

# --- 1f. the prune keeps what the mode carries ------------------------------
# The prune compares the mode's group list with and without this group: a chosen group leaves the list different, an
# unchosen one leaves it identical. The cut that shipped on 11 December had the comparison the other way round, so a
# Complete install announced that it was leaving out renders, wallpapers, cursors, sounds and skins - the groups
# Complete carries - and would have installed 203 files of 897 while reporting success. The subroutine was reachable
# and correct-looking; only the polarity was wrong. So the polarity is checked here, both arms of it: a chosen group
# must fall through to the removal and an unchosen one must leave, and the fall-through must actually remove.
PRUNE_COND = re.compile(
    r'^\s*if\s+(not\s+)?"!CHOSEN:,%PGID%,=!"\s*==\s*"!CHOSEN!"\s+goto\s+:([A-Za-z0-9_]+)', re.I)
for number, line in enumerate(lines, 1):
    stripped = line.strip()
    if stripped.startswith("rem") or not stripped:
        continue
    match = PRUNE_COND.match(line)
    if not match:
        continue
    negated = bool(match.group(1))
    target = match.group(2).lower()
    body_end = len(lines)
    for ahead in range(number, len(lines)):
        if re.match(r"^\s*:([A-Za-z0-9_]+)", lines[ahead]):
            body_end = ahead
            break
    body = "\n".join(lines[number:body_end])
    removes = re.search(r"rd\s+/s\s+/q\s+\"%STAGE_DIR%\\%PPATH%\"", body, re.I)
    if not negated:
        problems.append(
            "line %d: the prune is inverted - the jump is taken when the group list is unchanged, so an unchosen group "
            "is kept and a chosen group is removed. A Complete install would remove exactly what Complete carries. "
            "The jump belongs on `if not`" % number)
    elif not removes:
        problems.append(
            "line %d: the prune's jump is on the right side, but the path it falls through to does not remove "
            "%STAGE_DIR%\\%PPATH%, so the group is neither kept deliberately nor removed" % number)
    else:
        print("   prune polarity ok at line %d: chosen group falls through to removal, unchosen leaves for :%s"
              % (number, target))

# --- 1e. a call that falls into the label it calls ---------------------------
# `call :prune_groups` with `:prune_groups` on the next line is not a call followed by a label: it is the call, then
# the subroutine running a second time as ordinary flow, and its `exit /b 0` ending the batch file where it stands. On
# the 11 December build that shape ended the installer after step 3, with a successful copy and nothing installed,
# printing success. It is the same family as a failure label after a conditional goto, and it is refused the same way:
# by the shape, not by one line. A label that is only ever called needs a `goto` between it and the call above it.
for number, line in enumerate(lines, 1):
    stripped = line.strip()
    if stripped.startswith("rem") or not stripped:
        continue
    for match in re.finditer(r"\bcall\s+:([A-Za-z0-9_]+)", stripped, re.I):
        label = match.group(1).lower()
        for ahead in range(number, len(lines)):
            candidate = lines[ahead].strip()
            if not candidate or candidate.startswith("rem"):
                continue
            found = re.match(r"^:([A-Za-z0-9_]+)", candidate)
            if found and found.group(1).lower() == label:
                problems.append(
                    "line %d: calls :%s and :%s is the very next code line, so the subroutine runs a second time as "
                    "ordinary flow and its exit /b ends the batch file there; put a goto between the call and the label"
                    % (number, label, label))
            break

# --- 1d. no exclude file comes back -----------------------------------------
# Three Windows runs failed on one exclude file: xcopy could not read it, twice at 3/8 and once with 0 files copied.
# The copy now carries everything and the mode removes what it does not carry, so the exclude path has no reason to
# exist. A package that reintroduces it should not leave the cut, and the check reads code, not comments: the two
# remaining mentions in this file are the note explaining why the path is gone.
for number, line in enumerate(lines, 1):
    stripped = line.strip()
    if stripped.startswith("rem") or not stripped:
        continue
    if re.search(r"/EXCLUDE|ryxo-exclude|EXCLUDE_FILE", stripped, re.I):
        problems.append("line %d: an exclude file is back in the copy step (%s); the copy carries everything and the "
                        "mode prunes, so nothing may hand xcopy a file to read"
                        % (number, stripped[:60]))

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
    # A called label's arguments belong to it and to the labels it jumps to: a subroutine split into sections with
    # internal gotos still reads its own %1..%9 in the later sections, which is not a read of this file's command
    # line. The set grows to a fixed point because those sections can jump to further sections.
    owner_of = {}
    for index, (at, name) in enumerate(label_at):
        owner_of[name] = name
    grown = True
    while grown:
        grown = False
        for number, line in enumerate(lines, 1):
            match = re.search(r"\bgoto\s+:([A-Za-z0-9_]+)", line, re.I)
            if not match:
                continue
            owner = None
            for at, name in label_at:
                if at >= number:
                    break
                owner = name
            target = match.group(1).lower()
            if owner in called and target not in called and target in owner_of:
                called.add(target)
                grown = True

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

# --- 8. a label defined twice -------------------------------------------------
# cmd resolves `goto :name` to the first definition and nothing warns about the second, so the second block is dead
# code that looks live. At 2a5ae0c a second :fail_mismatch was inserted above the real one, and the real one - the
# block that refuses a substituted jar with exit 3 - could never run.
label_at = {}
for number, line in enumerate(lines, 1):
    match = re.match(r"^\s*:([A-Za-z0-9_]+)", line)
    if match:
        label_at.setdefault(match.group(1).lower(), []).append(number)
for name, where in sorted(label_at.items()):
    if len(where) > 1:
        problems.append(
            "lines %s: the label :%s is defined %d times; cmd jumps to the first one, so the rest can never run"
            % (", ".join(str(one) for one in where), name, len(where)))

# --- 9. a failure label reached by falling through a conditional ----------------
# The failure labels are not named for nothing: each one prints a failure, writes it to the log and exits with its own
# code. When one sits directly after a conditional goto, the condition being false arrives at the failure label. That is
# the 2.0.0 install: rc 0 had no branch of its own, fell into :fail_record, printed "the build record in this folder
# does not name the jar it ships" about a folder whose record was fine, and exited 9 on every Windows machine.
FAILURE_NAME = re.compile(r"fail|error|abort|refus|deny", re.I)
CONDITIONAL_JUMP = re.compile(r"^\s*if\b.*\bgoto\b", re.I)
for number, line in enumerate(lines, 1):
    match = re.match(r"^\s*:([A-Za-z0-9_]+)", line)
    if not match or not FAILURE_NAME.search(match.group(1)):
        continue
    before = number - 1
    while before >= 1:
        probe = lines[before - 1].strip()
        if probe and not probe.lower().startswith("rem"):
            break
        before -= 1
    if before >= 1 and CONDITIONAL_JUMP.match(lines[before - 1]):
        problems.append(
            "line %d: the failure label :%s sits immediately after a conditional goto on line %d, so a condition that "
            "does not fire falls into it. Send every outcome to its own label and let the failure be reached only by "
            "its own goto or call" % (number, match.group(1), before))

if problems:
    for problem in problems:
        print("refusing to package: " + problem, file=sys.stderr)
    sys.exit(1)
sys.exit(0)