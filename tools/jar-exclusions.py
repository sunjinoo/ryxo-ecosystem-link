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
import glob
import os
import struct
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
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


# Two probes still sit in the shipping tree because they reach package-private helpers where they are (MediaTest parses
# MPRIS through MediaSession, LayerProbe reads DesktopLayer's geometry). Moving them needs those helpers made public,
# which widens a package for a probe. They are named here so they cannot be forgotten and so the count is printed on
# every build; anything else with a main() fails the build.
KNOWN_PROBES = {"com/dsx/desktop/MediaTest", "com/dsx/desktop/windows/LayerProbe"}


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


def check(jar, expect_test=False):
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
    print("jar %s: %d classes from %s, %d stray entry points (%d known probes), %d unreadable, test flag %s"
          % (jar, len(tools), PACKAGE, len(strays), len(KNOWN_PROBES), len(unreadable), flag))
    if problems:
        print("\n".join(problems))
        return 1
    return 0


def self_test():
    """A jar with directory entries is clean; a jar with a stray main() is not. Run by the build on every build."""
    import io
    import tempfile
    ok = True
    flags = os.path.join(ROOT, "build", "classes", "com", "dsx", "core", "BuildFlags.class")
    support = os.path.join(ROOT, "build", "classes", "com", "dsx", "support", "ClipboardStore.class")
    if not (os.path.isfile(flags) and os.path.isfile(support)):
        # inside a build that has just compiled, a missing build/classes means the self test cannot run, and a check
        # that cannot run is not a pass
        print("SELF TEST FAILED: build/classes is not there, so the gate cannot be tested")
        return 1
    # a class that can be started, taken from the build tree, to be planted under a name the allow list does not know
    planted = None
    for candidate in sorted(glob.glob(os.path.join(ROOT, "build", "test-classes", "com", "dsx", "tools", "*.class"))):
        with open(candidate, "rb") as f:
            if has_main(f.read()):
                planted = candidate
                break
    if planted is None:
        print("SELF TEST FAILED: no compiled class with a main() to plant, so the detector cannot be tested")
        return 1
    with tempfile.TemporaryDirectory() as tmp:
        clean = os.path.join(tmp, "clean.jar")
        with zipfile.ZipFile(clean, "w") as z:
            # the directory entries a cutter's jar carries, which are not classes
            for d in ("com/", "com/dsx/", "com/dsx/support/", "com/dsx/core/"):
                z.writestr(d, b"")
            z.writestr("com/dsx/support/ClipboardStore.class", open(support, "rb").read())
            z.writestr("com/dsx/core/BuildFlags.class", open(flags, "rb").read())
        # the flag is not what this self test is about; it asserts the directory and allowlist reading
        if check(clean, expect_test=bool(test_flag(clean))) != 0:
            print("SELF TEST FAILED: a jar whose only support entries are directories and the two allowed classes")
            ok = False
        # the negative case: a jar with a stray main() outside the allow list must be refused. A gate that stops
        # detecting is the failure this project already had twice, and a self test that only checks a clean jar
        # cannot see it.
        stray = os.path.join(tmp, "stray.jar")
        with zipfile.ZipFile(stray, "w") as z:
            z.writestr("com/dsx/core/BuildFlags.class", open(flags, "rb").read())
            z.writestr("com/dsx/Evil.class", open(planted, "rb").read())
        if check(stray, expect_test=bool(test_flag(stray))) != 1:
            print("SELF TEST FAILED: a jar carrying a class that can be started was not refused")
            ok = False
    print("self test: directory entries are not classes, and a stray program is refused"
          if ok else "self test failed")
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
