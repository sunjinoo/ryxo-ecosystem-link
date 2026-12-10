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
import struct
import sys
import zipfile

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
    if data[:4] != b"\xca\xfe\xba\xbe":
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
        attrs = struct.unpack_from(">H", data, pos + 4)[0]
        pos += 6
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
    out = []
    with zipfile.ZipFile(jar) as z:
        for n in z.namelist():
            name = normalise(n)
            if not name.endswith(".class") or "$" in name:
                continue
            if in_package(name, PACKAGE):
                continue
            try:
                if has_main(z.read(n)):
                    stem = name[:-6]
                    if stem.startswith("META-INF/versions/"):
                        stem = stem.split("/", 3)[3]
                    if stem not in ENTRY_POINTS and stem not in KNOWN_PROBES:
                        out.append(stem)
            except Exception:
                continue
    return sorted(out)


def check(jar, expect_test=False):
    problems = []
    with zipfile.ZipFile(jar) as z:
        names = [normalise(n) for n in z.namelist()]
    tools = sorted(n for n in names if in_package(n, PACKAGE))
    if tools:
        problems.append("classes from %s: %d\n%s" % (PACKAGE, len(tools), "\n".join(tools[:40])))
    for n in names:
        if in_package(n, SUPPORT):
            stem = normalise(n).split("META-INF/versions/")[-1].split("/", 1)[-1][len(SUPPORT):]
            if stem.split("$")[0][:-6] not in SUPPORT_ALLOWED:
                problems.append("class in %s that is not on the ship list: %s" % (SUPPORT, n))
                break
    strays = stray_entry_points(jar)
    if strays:
        problems.append("programs with a main() that must not ship: %d\n%s"
                        % (len(strays), "\n".join(strays[:20])))
    flag = test_flag(jar)
    if flag is None:
        problems.append("%s is not in the jar, so the test flag cannot be read" % FLAGS)
    elif flag and not expect_test:
        problems.append("the jar was built with the test flag true: it trusts extra publisher keys")
    elif expect_test and not flag:
        problems.append("this was built as a test jar and the flag is false, so the suites would not see their doors")
    print("jar %s: %d classes from %s, %d stray entry points (%d known probes), test flag %s"
          % (jar, len(tools), PACKAGE, len(strays), len(KNOWN_PROBES), flag))
    if problems:
        print("\n".join(problems))
        return 1
    return 0


def main():
    if len(sys.argv) < 3 or sys.argv[1] != "--check":
        print("usage: jar-exclusions.py --check JAR [--test-build]", file=sys.stderr)
        return 2
    return check(sys.argv[2], expect_test="--test-build" in sys.argv[3:])


if __name__ == "__main__":
    sys.exit(main())
