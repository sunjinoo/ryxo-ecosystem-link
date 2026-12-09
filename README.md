# RYXO ecosystem linking code

This repository holds the one code the RYXO apps use to recognise each other as one ecosystem.

## What is in here

- `ecosystem-code.txt` - the code: one base64 line, 32 random bytes. Every RYXO build that carries the linking code
  takes its value from this file. It is not generated per install, not derived from a machine, and never typed by a
  person.

## Rules

- **This repository must never be made public.** The code is what makes two apps recognise each other; publishing it
  would let anything claim membership.
- Do not copy the value into a chat, an issue, a log, a screenshot or a release note. Builds read it from here.
- Rotating the code invalidates every existing link by design: every app rewrites its entry on its next start, and a
  peer carrying the old code is treated as no peer.
- The code is **membership, not authority**. Holding it never grants Full integration, never grants machine control and
  never raises a pair's state. Full still requires a signed build record verifying against a key the AI side pins.

## Which editions carry it

Infinity, always. Max, while the product carries it there. Lite, never.

## Where the specification lives

Contract section 14 of the RYXO Desktop repository's integration contract: the file paths, the envelope, the key
derivation, the shared link directory and the behaviour when a code is missing, stale or different.
