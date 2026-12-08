#!/usr/bin/env python3
"""Builds a translation table for one language from the interface's own English strings.

The source strings are collected from the calls that render them, so the table covers exactly what the
interface asks for and nothing else. Product names and placeholder tokens are held in English and put
back after the pass, so a name never comes back translated. Entries already in the table are never
touched, which makes a rerun resume rather than start over.

Usage: tools/translate-tables.py <code> [<code> ...]
"""
import concurrent.futures as cf
import json
import os
import re
import subprocess
import sys
import time
import urllib.parse
import urllib.error
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app/src/main/java")
OUT = os.path.join(ROOT, "app/resources/i18n")

# Names and terms the product keeps in English, in every language.
KEEP = ["RYXO", "Start X", "Explorer X", "Widget Studio", "AI Desktop Architect", "Lisa", "Naama",
        "Infinity", "Max", "Lite", "Windows", "Linux", "macOS", "Android"]

JUNK = re.compile(r"^[\W_]*$")


def source_strings():
    out = subprocess.run(
        ["grep", "-rho", r'T\.\(t\|fmt\)("[^"]*"', SRC], capture_output=True, text=True).stdout
    keys = set()
    for line in out.splitlines():
        m = re.match(r'T\.[a-z]+\("(.*)"$', line)
        if not m:
            continue
        s = m.group(1)
        if len(s.strip()) < 2 or JUNK.match(s):
            continue
        if re.match(r"^[a-z]+\.[a-z]+$", s) or " = " in s:
            continue
        keys.add(s)
    return sorted(keys)


def load(code):
    path = os.path.join(OUT, code + ".tsv")
    have = {}
    if os.path.exists(path):
        for line in open(path, encoding="utf-8"):
            if line.startswith("#") or "\t" not in line:
                continue
            k, v = line.rstrip("\n").split("\t", 1)
            have[k] = v
    return have


def protect(text, mapping):
    for i, term in enumerate(KEEP):
        if term in text:
            tok = "\u27e6%d\u27e7" % i
            text = text.replace(term, tok)
            mapping[tok] = term
    text = re.sub(r"\{(\d)\}", lambda m: "\u27e8%s\u27e9" % m.group(1), text)
    return text


def restore(text, mapping):
    for tok, term in mapping.items():
        text = text.replace(tok, term)
    text = re.sub(r"\u27e8(\d)\u27e9", lambda m: "{%s}" % m.group(1), text)
    return text


def translate(text, code):
    q = urllib.parse.quote(text)
    url = ("https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=%s&dt=t&q=%s"
           % (code, q))
    for attempt in range(6):
        try:
            with urllib.request.urlopen(url, timeout=25) as r:
                data = json.loads(r.read().decode("utf-8"))
            parts = [seg[0] for seg in data[0] if seg and seg[0]]
            return "".join(parts).strip()
        except urllib.error.HTTPError as e:
            if e.code == 429:
                time.sleep(min(30, 4 * (attempt + 1)))
                continue
            time.sleep(2)
        except Exception:
            time.sleep(2)
    return None


def translate_batch(texts, code):
    """Translates up to 15 strings in one request. The endpoint answers with one string per question, in order."""
    url = ("https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=en&tl=%s&%s"
           % (code, urllib.parse.urlencode([("q", t) for t in texts])))
    for attempt in range(6):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=30) as r:
                data = json.loads(r.read().decode("utf-8"))
            if isinstance(data, str):
                data = [data]
            if len(data) != len(texts):
                return None
            return [str(x).strip() for x in data]
        except urllib.error.HTTPError as e:
            if e.code == 429:
                time.sleep(min(30, 3 * (attempt + 1)))
                continue
            time.sleep(2)
        except Exception:
            time.sleep(2)
    return None


def run(code):
    have = load(code)
    todo = [k for k in source_strings() if k not in have]
    print("%s: %d already, %d to translate" % (code, len(have), len(todo)), flush=True)
    if not todo:
        return
    path = os.path.join(OUT, code + ".tsv")
    done = 0
    failed = 0
    batch = 15
    with open(path, "a", encoding="utf-8") as f:
        for i in range(0, len(todo), batch):
            chunk = todo[i:i + batch]
            maps = []
            prepared = []
            for k in chunk:
                m = {}
                prepared.append(protect(k, m))
                maps.append(m)
            out = translate_batch(prepared, code)
            if out is None:
                failed += len(chunk)
                time.sleep(2)
                continue
            for k, v, m in zip(chunk, out, maps):
                f.write(k + "\t" + restore(v, m) + "\n")
                done += 1
            f.flush()
            print("  %s %d/%d" % (code, done, len(todo)), flush=True)
    print("%s: wrote %d, failed %d" % (code, done, failed), flush=True)


if __name__ == "__main__":
    for c in sys.argv[1:]:
        run(c)
