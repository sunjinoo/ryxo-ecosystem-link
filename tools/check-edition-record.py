#!/usr/bin/env python3
"""Refuse an edition cut that ships a build record it cannot check.

The rule: a package that carries a signed build record must carry the classes that verify it, and the record's
version field must agree with the AppVersion.VERSION compiled into the jar it ships beside. Max used to ship the
record with the verifier cut out of it, so the record was there and nothing in the package could read it.

Usage:
  check-edition-record.py --jar JAR --edition EDITION [--record RECORD] [--javap PATH]
  check-edition-record.py --self-test

Exit 0 when the cut is honest, 1 with a loud reason when it is not.
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

REQUIRED = ["com/dsx/integration/SelfCheck.class", "com/dsx/integration/BuildRecord.class"]
VERSION_CLASS = "com.dsx.core.AppVersion"


def fail(msg):
    print("refusing to package: " + msg, file=sys.stderr)
    return 1


def find_javap(explicit):
    for cand in (explicit, os.environ.get("JAVA_HOME", "") and os.path.join(os.environ["JAVA_HOME"], "bin", "javap")):
        if cand and os.path.isfile(cand):
            return cand
    found = shutil.which("javap")
    return found


def jar_version(jar, javap):
    """The AppVersion.VERSION string as compiled into this jar, or None when it cannot be read."""
    if not javap:
        return None, "no javap available to read " + VERSION_CLASS + " from the jar"
    try:
        out = subprocess.run([javap, "-p", "-constants", "-cp", jar, VERSION_CLASS],
                             capture_output=True, text=True, timeout=120)
    except (OSError, subprocess.SubprocessError) as e:
        return None, "javap could not read %s from the jar: %s" % (VERSION_CLASS, e)
    if out.returncode != 0:
        return None, "javap could not read %s from the jar: %s" % (VERSION_CLASS, (out.stderr or out.stdout).strip()[:300])
    m = re.search(r'VERSION\s*=\s*"([^"]*)"', out.stdout)
    if not m:
        return None, VERSION_CLASS + ".VERSION is not a readable string constant in the jar"
    return m.group(1), None


def rec_edition_of(rec):
    return str(rec.get("edition", "") or "").strip()


def check(jar, edition, record, javap, require_verifier=False):
    if not os.path.isfile(jar):
        return fail("the jar to check is not there: " + jar)
    try:
        names = set(zipfile.ZipFile(jar).namelist())
    except (OSError, zipfile.BadZipFile) as e:
        return fail("the jar to check cannot be read: %s" % e)

    if require_verifier:
        missing = [c for c in REQUIRED if c not in names]
        if missing:
            return fail("the %s package carries no %s, so a build record it ships could not be checked"
                        % (edition, ", ".join(missing)))

    if not record:
        return 0  # nothing shipped a record, so nothing needs to verify one

    if not os.path.isfile(record):
        return fail("a record was expected at %s and it is not there" % record)

    # Every Windows edition carries the record, Lite included: the owner overruled the earlier Lite decision at 00:21
    # on 2026-12-11. Lite's jar still carries no BuildRecord class, and that cut stands, so for Lite the record is
    # checked against the jar it ships beside - edition, version and jar hash - rather than read by the app. Max and
    # Infinity must still carry the classes that read it.
    if edition != "lite":
        missing = [c for c in REQUIRED if c not in names]
        if missing:
            return fail("the %s package ships a build record and the jar carries no %s to check it"
                        % (edition, ", ".join(missing)))

    try:
        with open(record, encoding="utf-8") as f:
            rec = json.load(f)
    except (OSError, ValueError) as e:
        return fail("the build record at %s cannot be read: %s" % (record, e))

    rec_version = str(rec.get("version", "") or "").strip()
    if not rec_version:
        return fail("the build record at %s carries no version field" % record)
    jar_v, why = jar_version(jar, javap)
    if jar_v is None:
        return fail(why)
    if rec_version != jar_v:
        return fail("the build record says version %s and the jar it ships beside says %s"
                    % (rec_version, jar_v))
    rec_edition = str(rec.get("edition", "") or "").strip()
    if rec_edition and rec_edition != edition:
        return fail("the build record says edition %s and this is the %s package" % (rec_edition, edition))
    # The installer prints build-record.txt rather than parsing the JSON, so the text file has to say the same thing.
    # A text file that drifts from the record is a second claim about the same build, which is the defect this whole
    # check exists to prevent - so it is compared here, field by field, at the cut.
    txt = os.path.splitext(record)[0] + ".txt"
    if os.path.isfile(txt):
        printed = {}
        with open(txt, encoding="utf-8") as f:
            for line in f:
                name, _, value = line.strip().partition(": ")
                if name.startswith("build "):
                    printed[name[6:]] = value
        for field, want in (("source_commit", str(rec.get("source_commit", "") or "").strip()),
                            ("edition", rec_edition_of(rec)), ("version", rec_version)):
            if printed.get(field, "") != want:
                return fail("the printed record at %s says %s is %r and the signed record says %r"
                            % (txt, field, printed.get(field, ""), want))
    rec_jar = str(rec.get("jar_sha256", "") or "").strip()
    if rec_jar:
        with open(jar, "rb") as f:
            actual = hashlib.sha256(f.read()).hexdigest()
        if rec_jar != actual:
            return fail("the build record's jar_sha256 is %s and the jar it ships beside is %s"
                        % (rec_jar, actual))
    return 0


def self_test():
    """Three cases against a real jar: honest cut passes, wrong version fails, missing verifier fails."""
    jar = os.environ.get("RYXO_TEST_JAR") or "build/ryxo.jar"
    if not os.path.isfile(jar):
        print("self-test needs a built jar at %s (or RYXO_TEST_JAR)" % jar, file=sys.stderr)
        return 2
    javap = find_javap(None)
    jar_v, why = jar_version(jar, javap)
    if jar_v is None:
        print("self-test: " + why, file=sys.stderr)
        return 2
    tmp = tempfile.mkdtemp(prefix="record-check-")
    good = os.path.join(tmp, "good.json")
    bad = os.path.join(tmp, "bad.json")
    with open(good, "w", encoding="utf-8") as f:
        json.dump({"version": jar_v, "edition": "max"}, f)
    with open(bad, "w", encoding="utf-8") as f:
        json.dump({"version": jar_v + "-other", "edition": "max"}, f)
    # Lite carries a record as of the owner's 00:21 order, so its arms are about a record that is there and wrong,
    # not about a record that must be absent.
    lite_good = os.path.join(tmp, "lite-good.json")
    bad_edition = os.path.join(tmp, "lite-bad-edition.json")
    with open(lite_good, "w", encoding="utf-8") as f:
        json.dump({"version": jar_v, "edition": "lite"}, f)
    with open(bad_edition, "w", encoding="utf-8") as f:
        json.dump({"version": jar_v, "edition": "max"}, f)
    stripped = os.path.join(tmp, "stripped.jar")
    with zipfile.ZipFile(jar) as src, zipfile.ZipFile(stripped, "w", zipfile.ZIP_DEFLATED) as dst:
        for item in src.infolist():
            if item.filename in REQUIRED:
                continue
            dst.writestr(item, src.read(item.filename))

    cases = [
        ("a record whose version agrees with the jar is accepted", jar, "max", good, 0),
        ("a record whose version disagrees with the jar is refused", jar, "max", bad, 1),
        ("a record shipped without the classes to check it is refused", stripped, "max", good, 1),
        ("a lite record that agrees with the jar is accepted", jar, "lite", lite_good, 0),
        ("a lite record naming the wrong edition is refused", jar, "lite", bad_edition, 1),
        ("an edition that ships no record is accepted", stripped, "max", None, 0),
        ("an edition that must validate and carries no verifier is refused", stripped, "max", None, 1, True),
    ]
    failed = 0
    for case in cases:
        name, j, ed, rec, want = case[:5]
        req = case[5] if len(case) > 5 else False
        got = check(j, ed, rec, javap, req)
        ok = got == want
        print(("ok   " if ok else "FAIL ") + name)
        if not ok:
            failed += 1
    shutil.rmtree(tmp, ignore_errors=True)
    print("check-edition-record self-test: %d passed, %d failed" % (len(cases) - failed, failed))
    return 0 if failed == 0 else 1


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jar")
    ap.add_argument("--edition")
    ap.add_argument("--record")
    ap.add_argument("--javap")
    ap.add_argument("--require-verifier", action="store_true")
    ap.add_argument("--self-test", action="store_true")
    a = ap.parse_args()
    if a.self_test:
        return self_test()
    if not a.jar or not a.edition:
        print("usage: check-edition-record.py --jar JAR --edition EDITION [--record RECORD]", file=sys.stderr)
        return 2
    return check(a.jar, a.edition, a.record, find_javap(a.javap), a.require_verifier)


if __name__ == "__main__":
    sys.exit(main())
