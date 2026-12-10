# Release note: the linking-code format, for the people who run both apps

This build writes entry files in a new format (v2) and still reads the old one (v1). Two things need saying to anyone
who runs RYXO Desktop and RYXO AI together.

## Updating one app and not the other

The pair record is written in the format every build reads, so updating Desktop alone does not cost the pairing: an
older AI app still finds the pair linked and leaves the record alone.

An older AI app cannot open a **v2 entry file**. It will read it as an unknown format and treat Desktop as not linked
for the ecosystem line, until that app is updated to a build that reads v2. Nothing is deleted on either side by that:
the entry file is left exactly as it is, and the pair record stays.

If you see "no linked app yet" after updating only one of the two, update the other one. The pairing comes back; the
pair id is unchanged.

## Going back to an older build

An older build cannot read v2 entry files and reads them as "not linked". Rolling Desktop back therefore shows no
linked app until you go forward again, or until the entry files are rewritten by a build that reads v1. There is no
migration back: the files are not damaged and nothing is lost, but the older build cannot open them.

Keep a copy of the app's settings folder before a rollback if the linked state matters.

## What changed and why

The old format derived the key from the linking code in one pass, so one entry file let anyone who had it test a guess
with a single tag check. The new format stretches the code (PBKDF2-HMAC-SHA256, 200000 iterations) with a fresh salt
for every file, so a guess costs a real derivation. It only helps if the code itself has entropy, which is why a build
now refuses to ship a code shorter than 16 bytes, and a build that finds a shorter one says so instead of pretending.

## How a published jar is made

Any published jar must come from `build.sh` or `packaging/build-ci.sh`. Those are the only two paths that run the
jar gate, and the gate is what keeps the self tests, the probes and a test build's extra trusted keys out of a
package. A jar exported from an IDE, or made by any other script, carries no such check and must not be published.

## Runs that keep their own profile

`--data=DIR` and `--profile-dir=DIR` do the same thing: the run keeps its settings, logs, vault, AI pin and the
ecosystem pair record inside DIR. Both apps have to be started with the same root to see each other, because the pair
record moves with the profile.

`--ai-peer=HOST[:PORT]` aims the AI contract at another address, so a stand-in can answer on a real install. It
changes where the app looks, not what it trusts: a peer still has to prove an identity this build publishes.
