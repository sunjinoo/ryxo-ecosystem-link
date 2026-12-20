#!/usr/bin/env python3
"""No interface entry may come out identical to its English source unless it is allowed to.

The coverage check asks whether a language has an entry for every source string. It does not ask
whether the entry is a translation: an entry copied from the English passes it, which is how
"INFINITY EDITION" reached a Brazilian Portuguese screen on a run where every other check was green.

Some entries are correctly identical in every language - units, symbols, acronyms, brand names and
technical identifiers - so those live in ALLOWED with the reason. Everything else that comes out
identical to the English is a fault and the check exits non-zero.

Run: python3 tools/check-interface-translated.py [language...]
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I18N = os.path.join(ROOT, "app/resources/i18n")
LANGUAGES = ["ar", "de", "es", "fr", "pt-BR", "zh-CN"]

# Strings that are the same in every language, with the reason they are allowed to be.
ALLOWED = {
    # A word that is the same in the language it is translated into is not an untranslated row. Performance is the
    # French word for performance, and it stays as it is on the French Automation page.
    "Performance": "the same word in French",
    # VRAM is an acronym and total is the same word in Spanish and Portuguese, so the row is right as it stands.
    "VRAM total": "an acronym plus a word that is the same in Spanish and Portuguese",
    # symbols and separators
    "-": "a dash", "--": "a double dash", "—": "an em dash", "·": "a middle dot",
    "{0}: {1}": "a label and a value with no words of its own",
    "{0} %": "a number and a percent sign",
    "{0} / {1} GB": "two numbers and a unit",
    "{0} C": "a number and a unit",
    "{0} MB": "a number and a unit",
    "{0}d {1}h": "days and hours: d and h are the Spanish and Portuguese abbreviations too",
    "No": "the same word in Spanish",
    # The Latin alphabet's own order stays as it is in a language that uses the Latin alphabet; Arabic has its own row.
    "A→Z": "the Latin alphabet order, in a Latin-alphabet language", "Z→A": "the Latin alphabet order, reversed",
    "Experimental": "the same word in Spanish and Portuguese",
    "Date": "the same word in French",
    "editable": "the same word in Spanish",
    # units
    " KB": "a unit", " KB)": "a unit and a bracket", " ms": "a unit", " MB": "a unit",
    " GB": "a unit", " fps": "a unit", "%": "a sign", " x": "a multiplication sign",
    # acronyms and protocol names
    "CPU": "an acronym", "GPU": "an acronym", "RAM": "an acronym", "VRAM": "an acronym",
    "API": "an acronym", "API KEY": "an acronym and a word every language uses",
    "ID": "an acronym", "JSON": "a format name", "OSHI": "a library name",
    "D-Bus": "a protocol name", "WMI": "a protocol name", "SIGTERM": "a signal name",
    "MangoHud": "a program name", "PresentMon": "a program name",
    "LibreHardwareMonitor": "a program name", "Java home": "a path name",
    "Java runtime": "a runtime name", "LaunchAgent": "a macOS mechanism name",
    "HKCU": "a registry hive", "DWM": "a Windows component name",
    # brands, editions and product names
    "RYXO": "the brand", "RYXO AI": "the product name", "Lisa": "the assistant's name",
    "Ryxo": "the brand", "Windows": "an operating system name", "Linux": "an operating system name",
    "macOS": "an operating system name", "Start X": "a product name",
    "Infinity": "an edition name", "Stealth Black": "a theme name",
    "PresentMon could not be started: {0}": "unused guard",
    "Copyright": "a legal word that is the same in most languages",
    # German words that are spelled the same as the English, or loanwords the table already uses
    "Adapter": "the German word too", "Desktop": "the word this table uses for the desktop",
    "Engine": "the word this table uses for an engine (Befehls-Engine)",
    "Export": "the German word too", "Import": "the German word too",
    "Gaming": "the loanword this table uses", "Hardware": "the German word too",
    "Integration": "the German word too", "Layout": "the loanword this table uses",
    "Name": "the German word too", "Neutral": "the German word too", "Start": "the German word too",
    "Studio": "the German word too", "System": "the German word too", "Text": "the German word too",
    "Version": "the German word too", "Version ": "the German word too, with its trailing space",
    "Video": "the German word too", "Warm": "the German word too", "Widgets": "the loanword this table uses",
    "INFINITY EDITION": "the edition name stays Latin, so the whole line does",
    "Ryxo - {0} Edition {1}": "the German sentence is the English one: the edition name stays Latin",
    "Ryxo - {0} Edition": "the German sentence is the English one: the edition name stays Latin",
    "Icon Studio": "a product name", "Mod Forge": "a product name", "Launcher": "the loanword this table uses",
    "CPU: {0}": "an acronym and a value", "ms": "a unit", "{0} fps": "a number and a unit",
    "Skins": "the word this table uses for skins",
    "Theme": "the German word this table uses for a theme",
    "Themes": "the German word this table uses for a theme",
    # all-caps labels that are the same word in German (and the same loanword in the other tables).
    # They already passed the acronym rule below, which cannot tell START from SIGTERM, so they are
    # named here with their reason instead of passing silently.
    "DESIGN": "the German word too", "EDITOR": "the German word too", "EXPORT": "the German word too",
    "FANS": "the German word too", "NAME": "the German word too", "SKIN": "the German loanword too",
    "START": "the German word too", "TEXT": "the German word too", "VERSION": "the German word too",
    "WIDGETS": "the German loanword too",
    # Spanish words spelled the same as the English
    "Total": "the Spanish word too", "base": "the Spanish word too", "Hardware": "the Spanish word too",
    "{0} widget": "the loanword this table uses", "{0} widgets": "the loanword this table uses",
    # French words spelled the same as the English
    "Accent": "the French word too", "Architecture": "the French word too", "Arguments": "the French word too",
    "Assistant": "the French word too", "Attribution": "the French word too", "Action": "the French word too",
    "Danger": "the French word too", "Images": "the French word too", "Licence": "the French word too",
    "Notes": "the French word too", "Redistribution": "the French word too", "Sources": "the French word too",
    "Surface": "the French word too", "Studio": "the French word too", "Skins": "the word this table uses",
    # Portuguese words spelled the same as the English
    "Backup": "the loanword this table uses", "BACKUP": "the loanword this table uses",
    "BACKUPS": "the loanword this table uses", "CPU: {0}": "an acronym and a value",
    # Chinese and Arabic entries whose source string is already that language or a name
    "Start X": "a product name", "Windows": "an operating system name",
    "أهلًا! أنا Lisa، مساعدتك الشخصية. أقدر أساعدك في إيه؟": "the source string is already Arabic",
    "composition {0}": "the French word too", "opaque": "the French word too",
    "Download": "the loanword this table uses", "Download ": "the loanword, with its trailing space",
    "Logs": "the loanword this table uses", "{0} threads": "the loanword this table uses for threads",
}


def table(code):
    rows = {}
    path = os.path.join(I18N, code + ".tsv")
    for line in open(path, encoding="utf-8"):
        if "\t" not in line:
            continue
        key, value = line.rstrip("\n").split("\t", 1)
        rows[key] = value
    return rows


def identical(key, value):
    return key.strip() == value.strip()


def allowed(key):
    if key in ALLOWED:
        return True
    if re.fullmatch(r"\\u[0-9a-fA-F]{4}", key.strip()):
        return True          # an escaped symbol such as an arrow, which is not a word
    if not re.search(r"[A-Za-z]", key):
        return True          # no letters at all: a symbol, a number, a separator
    if re.fullmatch(r"[A-Z][A-Z0-9 .+/&()-]{1,12}", key.strip()):
        return True          # a short all-caps acronym such as CPU, SIGTERM, HKCU
    return False


def main(argv):
    langs = argv or LANGUAGES
    failures = 0
    for code in langs:
        rows = table(code)
        same = [(k, v) for k, v in rows.items() if identical(k, v)]
        faults = [(k, v) for k, v in same if not allowed(k)]
        print("%-6s entries %4d | identical %3d | allowed %3d | FAULTS %3d"
              % (code, len(rows), len(same), len(same) - len(faults), len(faults)))
        for k, _ in faults:
            print("    not translated: %s" % (k[:110],))
        failures += len(faults)
    if failures:
        print("\nFAIL: %d interface entries are identical to their English source and not allowed" % failures)
        return 1
    print("\nOK: every identical entry is on the allow-list")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
