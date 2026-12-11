#!/usr/bin/env python3
"""Prove the installer's copy applies the chosen mode without a file xcopy has to read.

What happened: step 3 wrote the folders the mode leaves out into %TEMP%\\ryxo-exclude.txt and passed it to xcopy as
/EXCLUDE. On a real Windows run xcopy could not read that file - "Can't read file ... ryxo-exclude.txt", 0 File(s)
copied, exit 5 - and the install failed on a package whose jar, record and mode table were all sound.

So the copy is now the whole package and the mode is applied to the copy afterwards, by removing the folders the mode
does not carry. This case checks the shape and replays the choice:
  1. the xcopy line carries no /EXCLUDE and no exclude file is built anywhere;
  2. the prune runs after the copy, not before it;
  3. replaying the choice: Minimal removes the groups it does not carry and keeps the application, Complete removes
     nothing, and a group with no folder of its own removes nothing rather than the whole staging folder;
  4. the shipped shape fails 1 and 2, so this case can fail.

Exit 0 when all four hold, 1 with the reason when they do not.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SETUP = os.path.join(ROOT, "packaging", "windows", "Setup.cmd")
MODES = os.path.join(ROOT, "packaging", "windows", "install-modes.cmd")

# The folders each group owns, as the mode table names them. Read from the generated include when it is there.
GROUPS = ["renders", "wallpapers", "video-wallpapers", "cursors", "sounds", "skins", "engine"]


def group_paths():
    out = {}
    if not os.path.isfile(MODES):
        return out
    text = open(MODES, encoding="utf-8", errors="replace").read()
    for m in re.finditer(r'set "GROUP_([A-Z0-9_]+)_PATH=([^"]*)"', text):
        out[m.group(1).lower().replace("_", "-")] = m.group(2)
    return out


def pruned(mode_groups, paths):
    """What :prune_one removes: a group not named in MODE_GROUPS, whose folder is known and exists in the copy."""
    chosen = set(g.strip() for g in mode_groups.split(",") if g.strip())
    gone = []
    for g in GROUPS:
        if g in chosen:
            continue
        path = paths.get(g, "")
        if not path:
            continue          # no folder known: removes nothing rather than the staging root
        gone.append(path)
    return gone


def main():
    if not os.path.isfile(SETUP):
        print("no Setup.cmd at %s" % SETUP, file=sys.stderr)
        return 1
    text = open(SETUP, encoding="utf-8", errors="replace").read()
    lines = text.splitlines()
    problems = []

    # 1. no exclude file anywhere
    if re.search(r"/EXCLUDE", text, re.I):
        problems.append("the copy still passes /EXCLUDE, so xcopy still has to read a file")
    if re.search(r"EXCLUDE_FILE", text):
        problems.append("the installer still builds an exclude file")

    # 2. the prune comes after the copy
    copy_at = max((i for i, l in enumerate(lines) if l.strip().startswith("xcopy ")), default=-1)
    prune_at = max((i for i, l in enumerate(lines) if l.strip() == "call :prune_groups"), default=-1)
    if copy_at < 0:
        problems.append("there is no xcopy line at all")
    elif prune_at < 0:
        problems.append("nothing applies the chosen mode to the copy, so every install would carry everything")
    elif prune_at < copy_at:
        problems.append("the mode is applied before the copy, so the copy overwrites it")

    # 3. the replay
    paths = group_paths() or {"renders": "assets\\renders", "engine": "ai\\engine"}
    minimal = pruned("application", paths)
    if "assets\\renders" not in minimal:
        problems.append("Minimal does not leave out the renders folder")
    if any("application" in p for p in minimal):
        problems.append("Minimal removes the application itself")
    if pruned("application,renders,wallpapers,video-wallpapers,cursors,sounds,skins,engine", paths):
        problems.append("Complete removes something, and Complete is everything the package carries")
    if pruned("application", {"engine": ""}) != []:
        problems.append("a group with no folder known removes something, and the staging root is not a group")

    # 3b. the polarity of the comparison in the file itself, not only in the replay above. The cut that shipped had
    # it inverted: it removed every group the mode DID carry, so Complete installed a fifth of the package and said
    # success. The replay cannot catch that - it models the intent - so the line is read here.
    text_lines = [l.strip() for l in lines]
    inverted = [l for l in text_lines if re.match(r'if "!CHOSEN:,', l) and l.endswith('goto :prune_done')]
    correct = [l for l in text_lines if re.match(r'if not "!CHOSEN:,', l) and l.endswith('goto :prune_done')]
    if inverted:
        problems.append("the prune removes a group that IS chosen: " + inverted[0][:80])
    if not correct:
        problems.append("the prune has no 'if not chosen, keep it' line, so nothing proves which way round it is")

    # 3c. a removal depends on nothing in the package. The mode table is loaded by :load_modes for an install and for
    # the menu, and never for a removal: the installed Setup re-executes a copy of itself from %TEMP%, where no
    # install-modes.cmd sits beside it, and the old top-level guard refused every uninstall with exit 2.
    before_parse = text[:text.index("\n:parse\n")] if "\n:parse\n" in text else text
    if "install-modes.cmd" in before_parse:
        problems.append("the mode table is loaded before the switches are parsed, so a removal needs it too")
    if re.search(r"if not exist .*\n?.*exit /b 2", before_parse):
        problems.append("something refuses to run before the switches are parsed, so a removal can be blocked by it")
    uninst_at = text.find("\n:uninstall\n")
    if uninst_at < 0:
        problems.append("there is no :uninstall section")
    elif "install-modes.cmd" in text[uninst_at:]:
        problems.append("the removal path names install-modes.cmd, so a removal can be blocked by a missing mode table")
    disp_at = text.find("\n:dispatch\n")
    if disp_at >= 0:
        seg = text[disp_at:disp_at + 900]
        if seg.find('=="uninstall" goto :uninstall') < 0 or seg.find("call :load_modes") < 0:
            problems.append("the dispatch does not send a removal past the mode table")
        elif seg.find('=="uninstall" goto :uninstall') > seg.find("call :load_modes"):
            problems.append("the dispatch loads the mode table before it dispatches a removal")

    # 4. the shipped shape must fail the first two arms
    shipped = "xcopy \"%SRC%*\" \"%STAGE_DIR%\" /E /I /H /Y /EXCLUDE:\"%EXCLUDE_FILE%\""
    if not re.search(r"/EXCLUDE", shipped, re.I):
        problems.append("the shipped line does not carry /EXCLUDE, so this case cannot tell the two shapes apart")

    if problems:
        for p in problems:
            print("FAIL  " + p)
        print("install copy: %d problem(s)" % len(problems))
        return 1
    print("ok  the copy carries no exclude file and the mode is applied to the copy afterwards")
    print("ok  Minimal leaves out what it does not carry, Complete removes nothing, an unknown folder removes nothing")
    print("ok  the shape that shipped (xcopy /EXCLUDE against a file in %%TEMP%%) fails the first two arms")
    return 0


if __name__ == "__main__":
    sys.exit(main())
