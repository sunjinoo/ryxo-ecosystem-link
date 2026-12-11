#!/usr/bin/env python3
"""Checks a built jar: no class from com/dsx/tools inside, and no true test flag baked in.

Every class in com/dsx/tools is a self test, a probe or a screenshot helper. They are compiled so the tests can run
here, and they must never ship. The rule is the package - not a name list, and not "has a main()", because a helper
without one is still a test helper and a name list only ever agrees with itself.

The flag matters as much as the package. A jar built with the test flag true trusts extra publisher keys, which makes
an attacker's key a publisher for opening and installing packages, so a published test jar is not a cosmetic problem.
The value is a compile-time constant, so it is read out of com/dsx/core/BuildFlags.class in the jar itself.

Run with --check JAR. Exit 1 when the jar carries a class from that package, a true test flag, or a class in
com/dsx/support that is not on the list of what may ship.
"""
import contextlib
import glob
import io
import os
import struct
import tempfile
import sys
import zipfile

ROOT = os.environ.get("RYXO_ROOT") or os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACKAGE = "com/dsx/tools/"
SUPPORT = "com/dsx/support/"
# What com/dsx/support may contain. Anything else there is either a test that was moved by accident or a new class
# nobody decided to ship, and this list is where that decision gets made.
SUPPORT_ALLOWED = {"ClipboardStore", "ClipboardWatcher"}
FLAGS = "com/dsx/core/BuildFlags.class"
# The only classes allowed to have a main() in a shipped jar: the product's own entry points.
ENTRY_POINTS = {
    "com/dsx/ui/Main",
    "com/dsx/ui/DsxApp",
    "com/dsx/ui/SheetMain",
    "com/dsx/core/TrayService",
    "com/dsx/desktop/taskbar/TaskbarWatchdog",
    "com/dsx/pkg/InstallerPreview",
    # The console installer. Stage 4 made the install-mode choice a feature, and its console half is started from the
    # packaged jar by the install scripts, so it is a product entry point and is declared here rather than left to be
    # caught as a stray on every build. The graphical half is InstallerPreview, above.
    "com/dsx/pkg/InstallModesTool",
    "com/dsx/theme/SkinPackMain",
}


def normalise(name):
    while name.startswith("./"):
        name = name[2:]
    return name.lstrip("/")


def is_directory(name):
    """A jar entry that is a folder, not a class. 42 of them are normal in a jar made by hand or by a cutter."""
    return name.endswith("/")


def in_package(name, package):
    name = normalise(name)
    if name.startswith(package):
        return True
    # the JVM loads these as well
    if name.startswith("META-INF/versions/"):
        rest = name.split("/", 3)
        if len(rest) == 4 and rest[3].startswith(package):
            return True
    return False


def test_flag(jar):
    """True/False from the compiled constant, or None when the class is not in the jar."""
    try:
        with zipfile.ZipFile(jar) as z:
            data = z.read(FLAGS)
    except (KeyError, zipfile.BadZipFile):
        return None
    if len(data) < 10 or data[:4] != b"\xca\xfe\xba\xbe":
        return None
    pos = 8
    count = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    utf8 = {}
    integers = {}
    i = 1
    while i < count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack_from(">H", data, pos)[0]
            pos += 2
            utf8[i] = data[pos:pos + length].decode("utf-8", "replace")
            pos += length
        elif tag == 3:
            integers[i] = struct.unpack_from(">i", data, pos)[0]
            pos += 4
        elif tag == 4:
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            pos += 2
        elif tag in (9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag == 15:
            pos += 3
        else:
            return None
        i += 1
    pos += 6  # access, this, super
    interfaces = struct.unpack_from(">H", data, pos)[0]
    pos += 2 + 2 * interfaces
    fields = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    for _ in range(fields):
        pos += 2
        name_index = struct.unpack_from(">H", data, pos)[0]
        pos += 4
        attrs = struct.unpack_from(">H", data, pos)[0]
        pos += 2
        value = None
        for _ in range(attrs):
            attr_name = utf8.get(struct.unpack_from(">H", data, pos)[0], "")
            length = struct.unpack_from(">I", data, pos + 2)[0]
            if attr_name == "ConstantValue":
                index = struct.unpack_from(">H", data, pos + 6)[0]
                value = integers.get(index)
            pos += 6 + length
        if utf8.get(name_index) == "TEST_BUILD":
            return bool(value)
    return None


def _pool(data):
    """Constant pool strings and integers, and the position just after the pool."""
    pos = 8
    count = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    utf8, integers = {}, {}
    i = 1
    while i < count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack_from(">H", data, pos)[0]
            pos += 2
            utf8[i] = data[pos:pos + length].decode("utf-8", "replace")
            pos += length
        elif tag == 3:
            integers[i] = struct.unpack_from(">i", data, pos)[0]
            pos += 4
        elif tag == 4:
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            pos += 2
        elif tag in (9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag == 15:
            pos += 3
        else:
            raise ValueError("constant pool tag %d" % tag)
        i += 1
    return utf8, integers, pos


def has_main(data):
    """True when the class declares public static void main(String[])."""
    utf8, _, pos = _pool(data)
    pos += 6
    interfaces = struct.unpack_from(">H", data, pos)[0]
    pos += 2 + 2 * interfaces
    fields = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    for _ in range(fields):
        # a field_info is 8 bytes - access, name, descriptor, attribute count - then the attributes
        attrs = struct.unpack_from(">H", data, pos + 6)[0]
        pos += 8
        for _ in range(attrs):
            length = struct.unpack_from(">I", data, pos + 2)[0]
            pos += 6 + length
    methods = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    for _ in range(methods):
        flags, name_index, desc_index = struct.unpack_from(">HHH", data, pos)
        attrs = struct.unpack_from(">H", data, pos + 6)[0]
        pos += 8
        for _ in range(attrs):
            length = struct.unpack_from(">I", data, pos + 2)[0]
            pos += 6 + length
        if (flags & 0x0001 and flags & 0x0008
                and utf8.get(name_index) == "main"
                and utf8.get(desc_index) == "([Ljava/lang/String;)V"):
            return True
    return False


# One probe still sits in the shipping tree because it reaches package-private helpers where it is: LayerProbe reads
# DesktopLayer's geometry. Moving it needs that helper made public, which widens a package for a probe. It is named
# here so it cannot be forgotten and so the count is printed on every build; anything else with a main() fails.
KNOWN_PROBES = {"com/dsx/desktop/windows/LayerProbe"}

# Classes that live in a product package and still must not ship. MediaTest reads MediaSession's package-private MPRIS
# parse, so it cannot move to com/dsx/tools without widening that package for a probe; build.sh takes it out of the
# classes folder instead, the way it takes out com/dsx/tools. The rule is enforced here, on the artifact, by name -
# not by "has a main()", because a test program without one is still a test program, and because the arm that catches
# a startable class would otherwise be the only thing standing between a buyer and this file.
MUST_NOT_SHIP = {"com/dsx/desktop/MediaTest"}


def stray_entry_points(jar):
    """Every class that can be started, and every class the parser could not read. A failure is never a pass."""
    out = []
    unreadable = []
    with zipfile.ZipFile(jar) as z:
        entries = [n for n in z.namelist() if not is_directory(n)]
        for n in entries:
            name = normalise(n)
            # nested classes run too: java -cp jar Outer$Inner starts a static nested main
            if not name.endswith(".class") or in_package(name, PACKAGE):
                continue
            try:
                started = has_main(z.read(n))
            except Exception as failure:
                unreadable.append("%s (%s)" % (name, failure))
                continue
            if started:
                stem = name[:-6]
                if stem.startswith("META-INF/versions/"):
                    parts = stem.split("/", 3)
                    if len(parts) == 4:
                        stem = parts[3]
                if stem not in ENTRY_POINTS and stem not in KNOWN_PROBES:
                    out.append(stem)
        # the manifest can start a class too, and those are entry points whatever their main() says
        if "META-INF/MANIFEST.MF" in z.namelist():
            manifest = z.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
            # a manifest line longer than 72 bytes is folded: the continuation starts with one space
            joined, for_line = [], ""
            for line in manifest.splitlines():
                if line.startswith(" ") and for_line:
                    for_line += line[1:]
                    continue
                if for_line:
                    joined.append(for_line)
                for_line = line
            if for_line:
                joined.append(for_line)
            for line in joined:
                if ":" not in line:
                    continue
                key, _, value = line.partition(":")
                if key.strip() in ("Premain-Class", "Launcher-Agent-Class", "Agent-Class"):
                    stem = value.strip().replace(".", "/")
                    if stem and stem not in ENTRY_POINTS and stem not in KNOWN_PROBES:
                        out.append("%s (from the manifest: %s)" % (stem, key.strip()))
    return sorted(out), unreadable


def flag_with(data, value):
    """The compiled BuildFlags with TEST_BUILD's ConstantValue set to value.

    The flag arm of the check has two directions and a jar built one way can only show one of them, so the self test
    rewrites the constant in the class bytes instead of needing a second build.
    """
    data = bytearray(data)
    pos = 8
    count = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    utf8, ints = {}, {}
    i = 1
    while i < count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack_from(">H", data, pos)[0]
            pos += 2
            utf8[i] = bytes(data[pos:pos + length]).decode("utf-8", "replace")
            pos += length
        elif tag == 3:
            ints[i] = pos
            pos += 4
        elif tag == 4:
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            pos += 2
        elif tag in (9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag == 15:
            pos += 3
        else:
            raise ValueError("constant pool tag %d" % tag)
        i += 1
    pos += 6
    interfaces = struct.unpack_from(">H", data, pos)[0]
    pos += 2 + 2 * interfaces
    fields = struct.unpack_from(">H", data, pos)[0]
    pos += 2
    for _ in range(fields):
        name_index = struct.unpack_from(">H", data, pos + 2)[0]
        attrs = struct.unpack_from(">H", data, pos + 6)[0]
        pos += 8
        for _ in range(attrs):
            attr_name = utf8.get(struct.unpack_from(">H", data, pos)[0], "")
            length = struct.unpack_from(">I", data, pos + 2)[0]
            if attr_name == "ConstantValue" and utf8.get(name_index) == "TEST_BUILD":
                index = struct.unpack_from(">H", data, pos + 6)[0]
                struct.pack_into(">i", data, ints[index], 1 if value else 0)
                return bytes(data)
            pos += 6 + length
    raise ValueError("no TEST_BUILD constant")


def problems_for(jar, expect_test=False):
    """Every reason this jar must not ship, and the numbers behind them. One function so the self test and the build
    ask exactly the same question."""
    problems = []
    with zipfile.ZipFile(jar) as z:
        names = [normalise(n) for n in z.namelist() if not is_directory(n)]
    tools = sorted(n for n in names if in_package(n, PACKAGE))
    if tools:
        problems.append("classes from %s: %d\n%s" % (PACKAGE, len(tools), "\n".join(tools[:40])))
    for n in names:
        stem = n
        if stem.startswith("META-INF/versions/"):
            parts = stem.split("/", 3)
            if len(parts) == 4:
                stem = parts[3]
        if not stem.startswith(SUPPORT) or not stem.endswith(".class"):
            continue
        # a nested class ships with its outer class, so the decision is made on the outer name
        simple = stem[len(SUPPORT):-6].split("$")[0]
        if simple not in SUPPORT_ALLOWED:
            problems.append("class in %s that is not on the ship list: %s" % (SUPPORT, n))
            break
    named = sorted(stem for stem in {n[:-6] for n in names if n.endswith(".class")}
                   for base in MUST_NOT_SHIP
                   if stem == base or stem.startswith(base + "$"))
    if named:
        problems.append("a test program that must not ship is in the jar: %d\n%s"
                        % (len(named), "\n".join(named[:20])))
    strays, unreadable = stray_entry_points(jar)
    if strays:
        problems.append("programs that can be started and must not ship: %d\n%s"
                        % (len(strays), "\n".join(strays[:20])))
    if unreadable:
        # a class the checker cannot read is a class it cannot clear, so it is a failure, not a skip
        problems.append("classes the checker could not read: %d\n%s"
                        % (len(unreadable), "\n".join(unreadable[:20])))
    flag = test_flag(jar)
    if flag is None:
        problems.append("%s is not in the jar, so the test flag cannot be read" % FLAGS)
    elif flag and not expect_test:
        problems.append("the jar was built with the test flag true: it trusts extra publisher keys")
    elif expect_test and not flag:
        problems.append("this was built as a test jar and the flag is false, so the suites would not see their doors")
    return problems, {"tools": len(tools), "strays": len(strays), "unreadable": len(unreadable), "flag": flag}


def check(jar, expect_test=False):
    problems, info = problems_for(jar, expect_test)
    print("jar %s: %d classes from %s, %d stray entry points (%d known probes), %d unreadable, test flag %s"
          % (jar, info["tools"], PACKAGE, info["strays"], len(KNOWN_PROBES), info["unreadable"], info["flag"]))
    if problems:
        print("\n".join(problems))
        return 1
    return 0


def refused_for(problems, phrase):
    """The reason has to be the one this case is about: the phrase starts a reason, and any second phrase is present.

    Matching anywhere in the text is not enough - a versioned com/dsx/tools class caught by the stray-program arm
    still mentions the package name, which would pass a loose test while the arm that should have caught it is dead.
    """
    starts, also = phrase if isinstance(phrase, tuple) else (phrase, None)
    if not any(p.startswith(starts) for p in problems):
        return False
    return also is None or any(also in p for p in problems)


def self_test():
    """One jar per arm of the check, each violating exactly that arm, each refused for that reason.

    The gate has five arms and they have all been broken at some point. A self test that exercises one of them says
    nothing about the other four, and a jar that trips the wrong arm is not proof that the right one works, so each
    case asserts the reason as well as the exit code.
    """
    flags = os.path.join(ROOT, "build", "classes", "com", "dsx", "core", "BuildFlags.class")
    support = os.path.join(ROOT, "build", "classes", "com", "dsx", "support", "ClipboardStore.class")
    if not (os.path.isfile(flags) and os.path.isfile(support)):
        print("SELF TEST FAILED: build/classes is not there, so the gate cannot be tested")
        return 1
    planted = None
    for candidate in sorted(glob.glob(os.path.join(ROOT, "build", "test-classes", "com", "dsx", "tools", "*.class"))):
        with open(candidate, "rb") as f:
            if has_main(f.read()):
                planted = open(candidate, "rb").read()
                break
    if planted is None:
        print("SELF TEST FAILED: no compiled class with a main() to plant, so the detector cannot be tested")
        return 1
    flag_bytes = open(flags, "rb").read()
    support_bytes = open(support, "rb").read()
    # Every synthetic jar here states its own flag instead of inheriting the tree's. Taking the flag from
    # build/classes made the cases describe whichever build happened to run last: in a test build the "clean jar"
    # case became a test-flag jar and was refused for the wrong reason, and the "test jar whose flag is false" case
    # became consistent and passed. A case that names a flag has to carry that flag.
    base = [("com/dsx/core/BuildFlags.class", flag_with(flag_bytes, False))]
    dirs = [("com/", b""), ("com/dsx/", b""), ("com/dsx/support/", b""), ("com/dsx/core/", b"")]

    # each case: name, extra entries, expected exit, a phrase the refusal must contain, and its own expect_test.
    # expect_test is never derived from the jar: deriving it made three branches of the check unreachable here, and
    # an unreachable branch is an arm nobody has ever tested.
    cases = [
        ("clean jar with directory entries", dirs + [("com/dsx/support/ClipboardStore.class", support_bytes)],
         [], 0, "", False),
        ("a class from com/dsx/tools", [("com/dsx/tools/EditionTest.class", planted)], [], 1,
         ("classes from " + PACKAGE, None), False),
        ("a class in com/dsx/support that is not on the ship list",
         [("com/dsx/support/Evil.class", planted)], [], 1, "class in " + SUPPORT + " that is not on the ship list", False),
        ("a class the checker cannot read", [("com/dsx/Broken.class", b"\xca\xfe\xba\xbe\x00\x00")], [], 1,
         "classes the checker could not read", False),
        # planted WITHOUT a main(): if this case is caught by the startable-program arm instead, the name arm is dead
        ("a test program that must not ship", [("com/dsx/desktop/MediaTest.class", support_bytes)], [], 1,
         ("a test program that must not ship", "MediaTest"), False),
        ("a manifest that starts a class",
         [("META-INF/MANIFEST.MF", b"Manifest-Version: 1.0\nPremain-Class: com.dsx.Evil\n")], [], 1,
         ("programs that can be started", "Premain-Class"), False),
        ("a folded manifest line",
         [("META-INF/MANIFEST.MF", b"Manifest-Version: 1.0\nLauncher-Agent-Class: com.dsx.\n Evil\n")], [], 1,
         ("programs that can be started", "Launcher-Agent-Class"), False),
        ("a program that can be started", [("com/dsx/Evil.class", planted)], [], 1,
         ("programs that can be started", None), False),
        ("a jar with the test flag true", [], [("com/dsx/core/BuildFlags.class", flag_with(flag_bytes, True))], 1,
         "the jar was built with the test flag true", False),
        ("a manifest with Agent-Class",
         [("META-INF/MANIFEST.MF", b"Manifest-Version: 1.0\nAgent-Class: com.dsx.Evil\n")], [], 1,
         ("programs that can be started", "Agent-Class"), False),
        ("a class under META-INF/versions from com/dsx/tools",
         [("META-INF/versions/11/com/dsx/tools/EditionTest.class", planted)], [], 1,
         ("classes from " + PACKAGE, None), False),
        ("a class under META-INF/versions in com/dsx/support that is not on the ship list",
         [("META-INF/versions/11/com/dsx/support/Evil.class", planted)], [], 1, "class in " + SUPPORT + " that is not on the ship list", False),

        # The jar this case describes has the flag FALSE, so it has to be written that way: taking the flag from
        # build/classes made the case mean "flag true, expect_test true" in a test build, which is consistent and
        # therefore passed - the case was silently describing a different jar than its name says.
        ("a jar built as a test jar whose flag is false", [],
         [("com/dsx/core/BuildFlags.class", flag_with(flag_bytes, False))], 1, "this was built as a test jar", True),
        ("a jar with no BuildFlags at all", [], [("com/dsx/core/BuildFlags.class", None)], 1,
         FLAGS + " is not in the jar", False),
    ]
    ok = True

    # The only negative assertions in this file, and they pin the tightening that closed the versions hole.
    # A reason that merely mentions the phrase somewhere is not the reason this case is about: a versioned
    # com/dsx/tools class caught by the stray-program arm still mentions the package name.
    stray_message = ["programs that can be started and must not ship: 1\ncom/dsx/tools/EditionTest"]
    if refused_for(stray_message, ("classes from " + PACKAGE, None)):
        print("SELF TEST FAILED: refused_for accepted a reason that only mentions the phrase mid-text")
        ok = False
    if refused_for(["a reason that mentions classes from com/dsx/tools/ halfway through"],
                   ("classes from " + PACKAGE, None)):
        print("SELF TEST FAILED: refused_for matched the phrase anywhere instead of at the start")
        ok = False
    if refused_for(["programs that can be started and must not ship: 1\ncom/dsx/Evil"],
                   ("programs that can be started", "Premain-Class")):
        print("SELF TEST FAILED: refused_for accepted a case without its second distinguishing phrase")
        ok = False

    with tempfile.TemporaryDirectory() as tmp:
        for index, (name, entries, override, want, phrase, expect) in enumerate(cases):
            jar = os.path.join(tmp, "case%d.jar" % index)
            written = {}
            for entry, data in base + entries:
                written[entry] = data
            for entry, data in override:
                if data is None:
                    written.pop(entry, None)
                else:
                    written[entry] = data
            with zipfile.ZipFile(jar, "w") as z:
                for entry, data in written.items():
                    z.writestr(entry, data)
            # The self test calls check(), the same function build.sh and the cutters run, so the wrapper that turns
            # the analysis into a build failure is exercised too. Testing problems_for alone left check() free to
            # stop failing the build with nothing noticing.
            printed = io.StringIO()
            with contextlib.redirect_stdout(printed):
                got = check(jar, expect_test=expect)
            text = printed.getvalue()
            problems = [line for line in text.splitlines() if not line.startswith("jar ")]
            if got != want:
                print("SELF TEST FAILED: %s -> exit %d, wanted %d" % (name, got, want))
                ok = False
            elif want == 1 and not refused_for(problems, phrase):
                print("SELF TEST FAILED: %s was refused for the wrong reason: %s" % (name, problems))
                ok = False
            elif want == 1 and not text.strip():
                print("SELF TEST FAILED: %s refused but printed nothing" % name)
                ok = False
            else:
                print("self test: %-46s exit %d%s" % (name, got, "" if want == 0 else " (%s)" % (phrase,)))
    print("self test: every arm of the gate refuses its own case" if ok else "self test failed")
    return 0 if ok else 1


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "--self-test":
        return self_test()
    if len(sys.argv) < 3 or sys.argv[1] != "--check":
        print("usage: jar-exclusions.py --check JAR [--test-build]", file=sys.stderr)
        return 2
    return check(sys.argv[2], expect_test="--test-build" in sys.argv[3:])


if __name__ == "__main__":
    sys.exit(main())
