#!/usr/bin/env python3
"""Runs the shipped Windows launcher with a stub runtime and checks the exact tokens the runtime receives.

The launcher's failure was a quoting failure: the command line it handed to cmd.exe carried a doubled quote pair, so
cmd exited 1 before the app ever started and nothing was written to the log. A text match on the script cannot see
that. This runs the launcher's own lines instead.

There is no cscript on the build machine, so the script's own statements are executed by the small VBS subset
interpreter below: assignments, string concatenation with "" escapes, For/Next, If/Then, InStr, Left, Right and the
handful of WScript objects the launcher uses. Everything the launcher does to build the command line is its own text,
read from the file, not a copy of it. The command line that comes out is then split the way Windows splits one
(CommandLineToArgvW rules) and handed to a stub in place of java.exe, which records the arguments it was given.

What this proves: the tokens the runtime would receive are the runtime path, -Dfile.encoding=UTF-8, -cp, the library
wildcard and the main class, with no shell in between and no argument glued to its neighbour. What it does not prove:
that Windows' own CreateProcess agrees, which the Windows runner measures by starting the shortcut.
"""
import os
import re
import subprocess
import sys
import tempfile

FAILS = []


def check(what, ok, detail=""):
    print(("PASS  " if ok else "FAIL  ") + what + ("" if ok or not detail else "  [" + detail + "]"))
    if not ok:
        FAILS.append(what)


# ---------------------------------------------------------------- the launcher's own statements

def read_lines(path):
    """The script as logical lines: continuations joined, blank lines and comments dropped."""
    raw = open(path, encoding="utf-8-sig").read().replace("\r\n", "\n").split("\n")
    out, buf = [], ""
    for line in raw:
        stripped = line.rstrip()
        if buf:
            stripped = buf + stripped.strip()
            buf = ""
        if stripped.endswith(" _"):
            buf = stripped[:-2] + " "
            continue
        s = stripped.strip()
        if not s or s.startswith("'"):
            continue
        out.append(s)
    if buf:
        out.append(buf.strip())
    return out


def split_top(text, sep=","):
    """Splits on a separator that is not inside a string or inside parentheses."""
    parts, depth, cur, in_str = [], 0, [], False
    i = 0
    while i < len(text):
        c = text[i]
        if in_str:
            cur.append(c)
            if c == '"':
                if i + 1 < len(text) and text[i + 1] == '"':
                    cur.append('"')
                    i += 2
                    continue
                in_str = False
            i += 1
            continue
        if c == '"':
            in_str = True
            cur.append(c)
        elif c == "(":
            depth += 1
            cur.append(c)
        elif c == ")":
            depth -= 1
            cur.append(c)
        elif c == sep and depth == 0:
            parts.append("".join(cur))
            cur = []
        else:
            cur.append(c)
        i += 1
    parts.append("".join(cur))
    return [p.strip() for p in parts if p.strip()]


def parse_block(lines, i, terminators):
    nodes = []
    while i < len(lines):
        ln = lines[i]
        low = ln.lower()
        if low in terminators:
            return nodes, i
        if low.startswith("sub ") or low.startswith("function "):
            end = "end sub" if low.startswith("sub ") else "end function"
            i += 1
            while i < len(lines) and lines[i].strip().lower() != end:
                i += 1
            i += 1
            continue
        if low.startswith("if "):
            m = re.search(r"\s+then\s*", ln, re.I)
            cond = ln[3:m.start()].strip()
            rest = ln[m.end():].strip()
            if rest:
                nodes.append(("ifline", cond, rest))
                i += 1
            else:
                body, i = parse_block(lines, i + 1, {"else", "end if"})
                other = []
                if lines[i].strip().lower() == "else":
                    other, i = parse_block(lines, i + 1, {"end if"})
                i += 1
                nodes.append(("if", cond, body, other))
            continue
        if low.startswith("for "):
            m = re.match(r"for\s+(\w+)\s*=\s*(.+?)\s+to\s+(.+)$", ln, re.I)
            body, i = parse_block(lines, i + 1, {"next"})
            i += 1
            nodes.append(("for", m.group(1), m.group(2), m.group(3), body))
            continue
        if low.startswith(("dim ", "option explicit", "rem ")):
            i += 1
            continue
        if low.startswith("set "):
            m = re.match(r"set\s+(\w+)\s*=\s*(.+)$", ln, re.I)
            nodes.append(("set", m.group(1), m.group(2)))
            i += 1
            continue
        if low.startswith("wscript.quit"):
            nodes.append(("quit", ln[len("wscript.quit"):].strip() or "0"))
            i += 1
            continue
        m = re.match(r"([A-Za-z_]\w*)\s*=\s*(.+)$", ln)
        if m:
            nodes.append(("assign", m.group(1), m.group(2)))
            i += 1
            continue
        nodes.append(("call", ln))
        i += 1
    return nodes, i


# ---------------------------------------------------------------- the expression evaluator

class Quit(Exception):
    pass


class Args:
    def __init__(self, values):
        self.values = values

    def __call__(self, i):
        return self.values[int(i)]

    @property
    def Count(self):
        return len(self.values)


class Shell:
    def __init__(self, rc, appdata):
        self.rc = rc
        self.appdata = appdata
        self.runs = []
        self.env = {}
        self.windows = []
        self.CurrentDirectory = None

    def Run(self, command, window, wait):
        self.runs.append(command)
        self.windows.append(int(window))
        return self.rc

    def ExpandEnvironmentStrings(self, s):
        for name, value in (("%APPDATA%", self.appdata), ("%PUBLIC%", r"C:\Users\Public"),
                            ("%SystemDrive%", "C:"), ("%SystemRoot%", r"C:\Windows")):
            s = s.replace(name, value)
        return s

    def Environment(self, name):
        """The process environment the launcher writes the folder into, so it never travels in a command line."""
        return self.env

    def Exec(self, command):
        """PowerShell as the launcher uses it: it prints the path of the junction it made, and nothing else."""
        return PsRun(command)


def short_path(path):
    """The short form Windows would give a path: an ASCII stand-in when the long one carries characters outside it.

    NTFS keeps an 8.3 name for a file whose name the console code page cannot carry, and GetFile(...).ShortPath is how
    the launcher asks for it. A path that is already ASCII comes back unchanged, which is also what a volume with
    short names switched off does.
    """
    if all(ord(c) < 128 for c in path):
        return path
    out = []
    for i, part in enumerate(path.split("\\")):
        if part and any(ord(c) > 127 for c in part):
            part = "SHORT~%d" % i
        out.append(part)
    return "\\".join(out)


class PsRun:
    """The one thing the launcher reads back from PowerShell: the junction path it printed."""

    def __init__(self, command):
        self.command = command
        self.StdOut = self

    def ReadAll(self):
        if "New-Item -ItemType Junction" in self.command:
            return "C:\\Users\\Public\\RyxoRun-123456\r\n"
        return ""


class FakeTextFile:
    def __init__(self, path, store):
        self.path = path
        self.store = store

    def WriteLine(self, line):
        self.store.append(self.path + " :: " + line)

    def Close(self):
        pass


class FakeFolder:
    def __init__(self, path):
        self.ShortPath = short_path(path)


class RegExp:
    """The one regular expression the launcher uses: does this text carry a character outside ASCII."""

    def __init__(self):
        self.Pattern = ""
        self.Global = False

    def Test(self, text):
        return re.search(self.Pattern, text) is not None


class FakeFile:
    def __init__(self, path, size=0):
        self.Size = size
        self.ShortPath = short_path(path)


class Fso:
    def __init__(self, data_folder, log_size):
        self.data_folder = data_folder
        self.log_size = log_size
        self.written = []

    def FolderExists(self, path):
        # the junction the stub PowerShell reports is a real folder holding this copy; everything else follows the
        # scenario's own data folder
        return self.data_folder or "RyxoRun-" in path

    def FileExists(self, path):
        return True

    def GetFile(self, path):
        return FakeFile(path, self.log_size)

    def GetFolder(self, path):
        return FakeFolder(path)

    def OpenTextFile(self, path, mode=1, create=False):
        """A file the launcher writes a line to: the log, and the two lines it leaves for a start that goes wrong."""
        return FakeTextFile(path, self.written)

    def GetParentFolderName(self, path):
        """The folder above a path, the way FileSystemObject names it: backslash is the separator, not a slash."""
        trimmed = path.rstrip("\\")
        if "\\" not in trimmed:
            return ""
        return trimmed.rsplit("\\", 1)[0]

    def CreateFolder(self, path):
        return None

    def DeleteFile(self, path, force=False):
        return None


class Token:
    def __init__(self, kind, value):
        self.kind = kind
        self.value = value


def lex(text):
    toks, i = [], 0
    while i < len(text):
        c = text[i]
        if c in " \t":
            i += 1
        elif c == '"':
            i += 1
            buf = []
            while i < len(text):
                if text[i] == '"':
                    if i + 1 < len(text) and text[i + 1] == '"':
                        buf.append('"')
                        i += 2
                        continue
                    i += 1
                    break
                buf.append(text[i])
                i += 1
            toks.append(Token("str", "".join(buf)))
        elif c.isdigit():
            j = i
            while j < len(text) and text[j].isdigit():
                j += 1
            toks.append(Token("num", int(text[i:j])))
            i = j
        elif c.isalpha() or c == "_":
            j = i
            while j < len(text) and (text[j].isalnum() or text[j] == "_"):
                j += 1
            toks.append(Token("id", text[i:j]))
            i = j
        elif text.startswith("<>", i) or text.startswith("<=", i) or text.startswith(">=", i):
            toks.append(Token("op", text[i:i + 2]))
            i += 2
        elif c in "&=<>(),.+-":
            toks.append(Token("op", c))
            i += 1
        else:
            raise ValueError("unexpected character %r in %r" % (c, text))
    return toks


class Parser:
    def __init__(self, toks, env):
        self.toks = toks
        self.i = 0
        self.env = env

    def peek(self):
        return self.toks[self.i] if self.i < len(self.toks) else Token("end", "")

    def take(self):
        t = self.peek()
        self.i += 1
        return t

    def accept(self, kind, value=None):
        t = self.peek()
        if t.kind == kind and (value is None or t.value.lower() == value):
            self.i += 1
            return t
        return None

    def parse(self):
        return self.or_expr()

    def or_expr(self):
        left = self.and_expr()
        while self.peek().kind == "id" and self.peek().value.lower() == "or":
            self.take()
            right = self.and_expr()
            left = bool(left) or bool(right)
        return left

    def and_expr(self):
        left = self.not_expr()
        while self.peek().kind == "id" and self.peek().value.lower() == "and":
            self.take()
            right = self.not_expr()
            left = bool(left) and bool(right)
        return left

    def not_expr(self):
        t = self.peek()
        if t.kind == "id" and t.value.lower() == "not":
            self.take()
            return not self.not_expr()
        return self.cmp_expr()

    def cmp_expr(self):
        left = self.concat_expr()
        t = self.peek()
        if t.kind == "op" and t.value in ("=", "<>", "<", ">", "<=", ">="):
            self.take()
            right = self.concat_expr()
            a, b = left, right
            if t.value == "=":
                return a == b
            if t.value == "<>":
                return a != b
            if t.value == "<":
                return a < b
            if t.value == ">":
                return a > b
            if t.value == "<=":
                return a <= b
            return a >= b
        return left

    def concat_expr(self):
        left = self.arith_expr()
        while True:
            t = self.peek()
            if t.kind == "op" and t.value == "&":
                self.take()
                left = vbs_str(left) + vbs_str(self.arith_expr())
            else:
                return left

    def arith_expr(self):
        left = self.atom()
        while True:
            t = self.peek()
            if t.kind == "op" and t.value in ("+", "-"):
                self.take()
                right = self.atom()
                left = int(left) + int(right) if t.value == "+" else int(left) - int(right)
            else:
                return left

    def atom(self):
        t = self.take()
        if t.kind == "str":
            return t.value
        if t.kind == "num":
            return t.value
        if t.kind == "op" and t.value == "(":
            v = self.parse()
            self.accept("op", ")")
            return v
        if t.kind == "id":
            value = self.env.get(t.value)
            if value is None and t.value.lower() == "vbcrlf":
                return "\r\n"
            if value is None:
                value = self.env.get(t.value.lower())
            if value is None:
                value = BUILTINS.get(t.value.lower())
            while True:
                nxt = self.peek()
                if nxt.kind == "op" and nxt.value == ".":
                    self.take()
                    name = self.take().value
                    if isinstance(value, dict):
                        value = value[name]
                    else:
                        value = getattr(value, name)
                elif nxt.kind == "op" and nxt.value == "(":
                    self.take()
                    args = []
                    if not (self.peek().kind == "op" and self.peek().value == ")"):
                        args.append(self.parse())
                        while self.accept("op", ","):
                            args.append(self.parse())
                    self.accept("op", ")")
                    value = value(*args) if callable(value) else value
                else:
                    return value
        return None


def vbs_str(v):
    if isinstance(v, bool):
        return "True" if v else "False"
    if v is None:
        return ""
    return str(v)


BUILTINS = {
    "true": True,
    "false": False,
    "instr": lambda hay, needle: (hay.find(needle) + 1) if needle in hay else 0,
    "left": lambda s, n: s[:int(n)],
    "right": lambda s, n: s[len(s) - int(n):] if int(n) else "",
    "len": lambda s: len(s),
    "trim": lambda s: s.strip(),
    "replace": lambda s, a, b: s.replace(a, b),
    "vbcr": "\r",
    "vblf": "\n",
    "vbcrlf": "\r\n",
    "now": lambda: "stamp",
    "lastlines": lambda path, n: "<stub: last %d lines of %s>" % (int(n), path),
    "createfolders": lambda path: None,
}


def execute(nodes, env):
    for node in nodes:
        kind = node[0]
        if kind == "assign" and "." in node[1]:
            # a property set on a shell object, such as shell.CurrentDirectory: recorded on the stub itself
            obj_name, prop = node[1].split(".", 1)
            setattr(env[obj_name], prop, Parser(lex(node[2]), env).parse())
        elif kind == "assign":
            env[node[1]] = Parser(lex(node[2]), env).parse()
        elif kind == "set":
            target, expr = node[1], node[2]
            m = re.match(r"CreateObject\(\s*\"(.+?)\"\s*\)$", expr, re.I)
            if m is None and "." in target:
                obj_name, prop = target.split(".", 1)
                setattr(env[obj_name], prop, Parser(lex(expr), env).parse())
                continue
            if m is None:
                # Set name = shell.Exec(...): the object the expression returns
                env[target] = Parser(lex(expr), env).parse()
                continue
            obj = env["_objects"][m.group(1)]
            env[target] = obj
        elif kind == "if":
            branch = node[2] if Parser(lex(node[1]), env).parse() else node[3]
            execute(branch, env)
        elif kind == "ifline":
            if Parser(lex(node[1]), env).parse():
                execute(parse_block([node[2]], 0, set())[0], env)
        elif kind == "for":
            start = int(Parser(lex(node[2]), env).parse())
            end = int(Parser(lex(node[3]), env).parse())
            for v in range(start, end + 1):
                env[node[1]] = v
                execute(node[4], env)
        elif kind == "quit":
            raise Quit()
        elif kind == "call":
            text = node[1]
            item = re.match(r"^(\w+)\((.+?)\)\s*=\s*(.+)$", text)
            if item:
                # an item set on a collection, such as penv("RYXO_DIR") = target
                env[item.group(1)][Parser(lex(item.group(2)), env).parse()] = Parser(lex(item.group(3)), env).parse()
                continue
            prop = re.match(r"^(\w+)\.(\w+)\s*=\s*(.+)$", text)
            if prop:
                # a property set on an object, such as shell.CurrentDirectory: recorded on the stub itself, so a test
                # can read back the folder the launcher actually handed the runtime
                setattr(env[prop.group(1)], prop.group(2), Parser(lex(prop.group(3)), env).parse())
                continue
            if text.lower().startswith("writeline"):
                parts = split_top(text[len("writeline"):].lstrip())
                env["_objects"]["log"].append(Parser(lex(parts[0]), env).parse() + " :: "
                                              + Parser(lex(parts[1]), env).parse())
            elif text.lower().startswith("msgbox"):
                parts = split_top(text[len("msgbox"):].lstrip())
                env["_objects"]["box"].append(Parser(lex(parts[0]), env).parse())
            elif text.lower().startswith("wscript.quit"):
                raise Quit()
            # anything else is a sub this test stubs out


def run_launcher(path, args, rc=1, data_folder=False, appdata=r"C:\Users\tester\AppData\Roaming", log_size=0):
    """Runs the shipped launcher's own statements and returns what it did."""
    shell = Shell(rc, appdata)
    fso = Fso(data_folder, log_size)
    env = {
        "wscript": {"Arguments": Args(args),
                    # the launcher's own path, which is where it finds its folder when the one it was told about
                    # did not survive the console code page
                    "ScriptFullName": (args[0].rstrip("\\") if args else "") + "\\bin\\launch-hidden.vbs"},
        "_objects": {
            "WScript.Shell": shell,
            "Scripting.FileSystemObject": fso,
            "VBScript.RegExp": RegExp(),
            "log": [],
            "box": [],
        },
    }
    nodes, _ = parse_block(read_lines(path), 0, set())
    try:
        execute(nodes, env)
    except Quit:
        pass
    return shell, fso, env["_objects"]["log"], env["_objects"]["box"]


# ---------------------------------------------------------------- how Windows splits a command line

def win_argv(cmdline):
    """CommandLineToArgvW: the way Windows turns a command line into the argv a program receives."""
    args, i, n = [], 0, len(cmdline)
    while True:
        while i < n and cmdline[i] in " \t":
            i += 1
        if i >= n:
            return args
        buf, in_quotes = [], False
        while i < n:
            c = cmdline[i]
            if c == "\\":
                j = i
                while j < n and cmdline[j] == "\\":
                    j += 1
                count = j - i
                if j < n and cmdline[j] == '"':
                    buf.append("\\" * (count // 2))
                    if count % 2:
                        buf.append('"')
                        i = j + 1
                    else:
                        i = j
                else:
                    buf.append("\\" * count)
                    i = j
            elif c == '"':
                if in_quotes and i + 1 < n and cmdline[i + 1] == '"':
                    buf.append('"')
                    i += 2
                else:
                    in_quotes = not in_quotes
                    i += 1
            elif c in " \t" and not in_quotes:
                break
            else:
                buf.append(c)
                i += 1
        args.append("".join(buf))


STUB = """#!/bin/sh
# Stands in for the runtime: writes the arguments it was given, one per line, then exits 0.
: > "$1"
shift
for a in "$@"; do printf '%s\\n' "$a" >> "$RECORD"; done
"""


def run_stub(tokens, workdir):
    """Hands the tokens to a stub that records them, and returns what it recorded."""
    record = os.path.join(workdir, "recorded.txt")
    stub = os.path.join(workdir, "java-stub.sh")
    with open(stub, "w") as f:
        f.write("#!/bin/sh\n: > \"$RECORD\"\nfor a in \"$@\"; do printf '%s\\n' \"$a\" >> \"$RECORD\"; done\n")
    os.chmod(stub, 0o755)
    open(record, "w").close()
    subprocess.run([stub] + tokens, check=True, env=dict(os.environ, RECORD=record))
    with open(record) as f:
        return [line for line in f.read().split("\n") if line != ""]


def run_bat(path, root):
    """Evaluates the console launcher's own lines with %~dp0 pointing at its bin folder, and returns its tokens."""
    lines = open(path, encoding="utf-8-sig").read().replace("\r\n", "\n").split("\n")
    env = {}
    dp0 = os.path.join(root, "bin") + os.sep
    command = ""
    for line in lines:
        line = line.strip()
        low = line.lower()
        if not line or low.startswith("rem") or low.startswith("::"):
            continue
        if low.startswith("@echo") or low in ("setlocal", "endlocal", "pause"):
            continue
        if low.startswith("if ") and "com.dsx.ui.main" not in low:
            continue
        if low.startswith("set "):
            m = re.match(r'set\s+"?([A-Za-z_]\w*)=(.*?)"?$', line, re.I)
            env[m.group(1).upper()] = m.group(2).replace("%~dp0", dp0)
            continue
        command = line
        if "com.dsx.ui.main" in low:
            break
    # a variable may name another variable, so the expansion runs until nothing changes
    for _ in range(5):
        before = command
        command = re.sub(r"%([A-Za-z_]\w*)%", lambda m: env.get(m.group(1).upper(), ""), command)
        if command == before:
            break
    expanded = command.replace("%*", "")
    return win_argv(expanded)


def main():
    here = "C:\\Program Files\\RYXO\\"
    vbs = "packaging/windows/launch-hidden.vbs"

    # A normal start with an argument that contains a space, and one that does not.
    shell, fso, written, boxes = run_launcher(
        vbs, [here, "--profile", "second screen", "--safe"], rc=0)
    check("the launcher started the runtime exactly once", len(shell.runs) == 1, str(shell.runs))
    command = shell.runs[0] if shell.runs else ""
    check("no shell sits between the launcher and the runtime",
          "cmd" not in command.lower(), command)

    tokens = win_argv(command)
    # The runtime is named by its full path, not by a path relative to the folder it starts in: a relative name leaves
    # the runtime to work out where it lives from the working directory, and from a folder whose name is outside the
    # console code page that answer came back as question marks and the runtime stopped with "could not find java.dll".
    runtime = here + "runtime\\bin\\javaw.exe"
    classpath = here + "lib\\*"
    expected = [runtime, "-Dfile.encoding=UTF-8", "-cp", classpath,
                "com.dsx.ui.Main", "--profile", "second screen", "--safe"]
    check("the runtime receives the exact tokens the app needs", tokens == expected, str(tokens))
    # The buyer's plain start opened no window: the runtime was started with SW_HIDE, and a hidden start became the
    # app's own show state. javaw.exe has no console to hide, and the window is started shown.
    check("the runtime is started shown, not hidden", shell.windows == [1], str(shell.windows))
    check("the runtime it prefers has no console of its own",
          "javaw.exe" in tokens[0], str(tokens[:1]))
    check("the runtime is named by its full path, not one relative to the working directory",
          tokens[0].startswith(here) and "\\runtime\\bin\\javaw.exe" in tokens[0], tokens[0])
    # A folder named in a command line is converted to the console code page, so a folder with Arabic characters
    # reached the runtime as question marks and the app did not start. No folder name travels in the command.
    check("the class path is named from the folder the launcher chose, not from the working directory",
          tokens[2:4] == ["-cp", classpath], str(tokens[2:4]))
    # The folder is handed over as a property of the shell object, which is not a command line.
    check("the folder the launcher chose is set on the shell",
          "shell.CurrentDirectory = work" in open(vbs, encoding="utf-8").read(), "")
    check("a folder name that did not survive the code page falls back to the script's own folder",
          "fso.GetParentFolderName(fso.GetParentFolderName(WScript.ScriptFullName))" in open(vbs, encoding="utf-8").read(),
          "")

    with tempfile.TemporaryDirectory() as tmp:
        recorded = run_stub(tokens[1:], tmp)
    check("a stub runtime records those same tokens, in that order", recorded == expected[1:], str(recorded))
    check("the argument with a space arrives as one token", "second screen" in recorded)
    check("no token carries a stray quote", not any('"' in t for t in recorded), str(recorded))

    log_text = "".join(written)
    check("the command it ran is written to launcher.log",
          "launcher.log" in log_text and command in log_text, str(written))
    check("and the folder it started in is written beside it",
          "starting in: " + here in log_text, str(written))
    check("a clean exit shows no message box", boxes == [], str(boxes))

    # The failure path: the runtime stops with an error.
    shell, fso, written, boxes = run_launcher(vbs, [here], rc=1)
    check("a non-zero exit shows one box", len(boxes) == 1, str(boxes))
    box = boxes[0] if boxes else ""
    check("the box carries the exit code", "exit code 1" in box, box)
    check("the box shows the app's own log, which is where the reason is",
          "ryxo.log" in box and "<stub: last 20 lines" in box, box)
    check("the box says where the launcher's own record is", "launcher.log" in box, box)

    # The portable layout: a data folder beside the launcher keeps the logs inside it.
    shell, fso, written, boxes = run_launcher(vbs, [here], rc=1, data_folder=True)
    check("a data folder beside the launcher keeps the logs there",
          "data\\logs\\ryxo.log" in (boxes[0] if boxes else ""), str(boxes))
    # The first line written is now the start marker the app clears once its window is up, so the record is looked for
    # among the lines rather than in the first one.
    check("and the launcher writes its record there too",
          any("data\\logs\\launcher.log" in w for w in written), str(written))

    # A portable copy: the app reads its data from the working directory, which is now the junction, so the real folder
    # is handed over as well. Without it the copy would quietly start reading %APPDATA%\Ryxo.
    shell, fso, written, boxes = run_launcher(vbs, [here], rc=0, data_folder=True)
    tokens = win_argv(shell.runs[0] if shell.runs else "")
    check("a portable copy is told where its own data folder really is",
          "-Ddsx.home=" + here.rstrip("\\") in tokens, str(tokens))

    # Without a data folder the logs go where the app puts them.
    shell, fso, written, boxes = run_launcher(vbs, [here], rc=1, data_folder=False)
    check("without a data folder the logs go to the app's own folder",
          "AppData\\Roaming\\Ryxo\\logs\\ryxo.log" in (boxes[0] if boxes else ""), str(boxes))

    # No arguments at all: the app's own tokens are the whole command line.
    shell, fso, written, boxes = run_launcher(vbs, [here], rc=0)
    tokens = win_argv(shell.runs[0] if shell.runs else "")
    check("with no arguments the command ends at the main class",
          tokens == expected[:5], str(tokens))

    # A launcher folder written without its trailing backslash still names the right files.
    shell, fso, written, boxes = run_launcher(vbs, ["C:\\RYXO"], rc=0)
    tokens = win_argv(shell.runs[0] if shell.runs else "")
    check("a folder without a trailing backslash still starts the same runtime",
          win_argv(shell.runs[0] if shell.runs else "")[:1] == ["C:\\RYXO\\runtime\\bin\\javaw.exe"],
          str(shell.runs))

    # A folder whose name is outside the console code page: the runtime is still named by a path every code page can
    # carry, which is the short form of its own path, while the working directory stays the real folder so the class
    # path and the app's own files are found. The runner's failure was a runtime that started and then reported
    # "could not find java.dll": it had been left to work out its own location from the folder it started in.
    arabic = "C:\\\u0645\u0634\u0627\u0631\u064a\u0639\\RYXO\\"
    shell, fso, written, boxes = run_launcher(vbs, [arabic], rc=0)
    tokens = win_argv(shell.runs[0] if shell.runs else "")
    check("a folder outside the code page still starts the runtime by a path that survives it",
          bool(tokens) and all(ord(c) < 128 for c in tokens[0]) and tokens[0].endswith("javaw.exe"), str(tokens[:1]))
    # The runtime reads its own DLLs through the folder it starts in, so that folder is the same directory under its
    # short name rather than the Arabic one: same files, a name every code page can carry.
    check("the working directory it starts in is one every code page can carry",
          bool(shell.CurrentDirectory) and all(ord(c) < 128 for c in shell.CurrentDirectory)
          and shell.CurrentDirectory != arabic, str(shell.CurrentDirectory))
    check("the class path is named from that same short form",
          bool(tokens) and all(ord(c) < 128 for c in tokens[tokens.index("-cp") + 1])
          and tokens[tokens.index("-cp") + 1].startswith(shell.CurrentDirectory), str(tokens))
    # The folder is reached through a junction, which is what the runner measured working twice: an ASCII path in
    # front of the same bytes, with nothing copied and nothing moved.
    check("the folder is reached through the junction PowerShell made",
          bool(tokens) and tokens[0].startswith("C:\\Users\\Public\\RyxoRun-"), str(tokens[:1]))
    # The folder is handed to PowerShell in the environment: a command line goes through the ANSI code page on its way
    # to the child, so a name outside it is destroyed before PowerShell can read it.
    check("the folder travels in the process environment, not in a command line",
          shell.env.get("RYXO_DIR") == arabic.rstrip("\\") and arabic not in (shell.runs[0] if shell.runs else ""),
          str(shell.env) + " " + (shell.runs[0] if shell.runs else ""))
    check("the junction is removed once the app has finished, as a link and never walked into",
          any("rmdir" in r and "RyxoRun-" in r for r in shell.runs), str(shell.runs))

    # The console launcher: it sits in bin, and the runtime and the libraries sit beside bin. With %~dp0 alone it
    # asked for bin\runtime\bin\java.exe and bin\lib\*, printed "The system cannot find the path specified." and
    # started nothing. The paths are resolved against a tree laid out the way an install is.
    with tempfile.TemporaryDirectory() as tree:
        os.makedirs(os.path.join(tree, "bin"))
        os.makedirs(os.path.join(tree, "runtime", "bin"))
        os.makedirs(os.path.join(tree, "lib"))
        open(os.path.join(tree, "runtime", "bin", "java.exe"), "w").write("stub")
        open(os.path.join(tree, "lib", "ryxo.jar"), "w").write("stub")
        tokens = run_bat("packaging/windows/ryxo.bat", tree)
        runtime = os.path.normpath(tokens[0].replace("\\", "/")) if tokens else ""
        check("the console launcher finds the runtime beside bin", os.path.isfile(runtime), runtime)
        cp = os.path.normpath(tokens[tokens.index("-cp") + 1].replace("\\", "/").rstrip("*").rstrip("/")) \
            if "-cp" in tokens else ""
        check("and the libraries beside bin", os.path.isdir(cp), cp)
        check("it passes the runtime the main class and the encoding flag",
              "com.dsx.ui.Main" in tokens and "-Dfile.encoding=UTF-8" in tokens, str(tokens))
        recorded = run_stub(tokens[1:], tree)
        check("a stub runtime records exactly those tokens", recorded == tokens[1:], str(recorded))

    print("launcher-argv-test: all checks passed" if not FAILS
          else "launcher-argv-test: %d FAILED" % len(FAILS))
    return 1 if FAILS else 0


if __name__ == "__main__":
    sys.exit(main())
