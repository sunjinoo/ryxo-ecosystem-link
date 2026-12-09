# RYXO AI / RYXO Desktop integration contract

Version 1. Written for the Desktop side to code against. The AI side implements the same document; where the two
disagree, this document is what both are held to.

## 1. The one rule

Full integration is **Desktop Infinity with AI Infinity, and nothing else**. Every other combination is either
assisted or off. The weaker side of a pair caps the pair.

## 2. Three states

| State | What it allows | When |
|---|---|---|
| `off` | Nothing. No pairing, no requests, no data. | The Desktop has no Integration Manager (Desktop Lite), or either side cannot state what it is. |
| `assisted` | A session that lasts as long as the connection. Every machine action is confirmed by the person, one at a time. Nothing from the Desktop is persisted. | Both sides carry the bridge capability and the pair is not Infinity + Infinity. |
| `full` | A persistent pairing, and unattended operation inside the AI's permission model. | Desktop Infinity + AI Infinity only. |

Lisa **operating the machine** additionally requires `lisa-desktop-control` on the AI side. Lisa **speaking** requires
`lisa-voice`. A pair that lacks either still pairs; it refuses that kind of request by name.

Capabilities come from the AI package's own edition (the stamp beside its jar), not from anything the Desktop claims:

| AI edition | desktop-bridge | lisa-desktop-control | lisa-voice |
|---|---|---|---|
| Lite | yes | no | no |
| Max | yes | yes | no |
| Infinity | yes | yes | yes |

## 3. Who asks

The Desktop asks. The AI app never advertises, never broadcasts, never writes a file another build can read to find
it (register R-001: the old link file was deleted because any Desktop build could read it, unmanaged and
unrevocable). The AI app listens only when the person has switched on "Allow RYXO Desktop to connect" in its
settings; the switch is off by default and turning it off closes the listener immediately.

## 4. Transport

- Loopback TCP only: `127.0.0.1:47211`. The listener binds to the loopback interface; it never binds to `0.0.0.0`.
- One request per connection. The AI app answers, and the connection closes unless the request asks for a session
  (`state` other than `off`). A session connection stays open until either side closes it.
- Framing: one JSON object per line, UTF-8, no BOM, maximum 8 KiB per line. A line that is not a JSON object, or is
  larger, is answered with `{"ok":false,"state":"off","reason":"malformed"}` and closed.
- Timeout: the AI app closes a connection that sends nothing for 10 seconds.

## 5. Pairing request (Desktop to AI)

```json
{"v":1,"kind":"pair","product":"RYXO Desktop","edition":"infinity","record":{"body":"{\"product\":\"RYXO Desktop\",\"edition\":\"infinity\",\"version\":\"1.0.0\",\"source_commit\":\"a0a1fb9\",\"jar_sha256\":\"3f0c...64-hex\"}","key":"base64-der-subjectpublickeyinfo","signature":"base64-rsa-sha256"},"scope":"control","nonce":"6f1c9a2e"}
```

| Field | Required | Meaning |
|---|---|---|
| `v` | yes | Protocol version. `1` is the only version accepted today; anything else is refused as `version`. |
| `kind` | yes | `pair` for this handshake. |
| `product` | yes | Must be `RYXO Desktop`. Anything else is refused as `wrong-product`. |
| `edition` | yes | `lite`, `max` or `infinity`. Anything else is refused as `unknown-edition`. |
| `record` | no | The Desktop's signed build record (section 6a). Its presence does not by itself make the Desktop verified: the signature must check out against a key this AI build already carries. A record that does not verify caps the pair at `assisted`. |
| `scope` | no | `read` (default) or `control`. `control` is a request, not a grant. |
| `nonce` | no | Echoed back so the Desktop can match the answer. |

## 6. Answer (AI to Desktop)

```json
{"v":1,"ok":true,"product":"RYXO AI","edition":"infinity","state":"full","control":true,"voice":true,"reason":"both-infinity","audit":"9c31ab07","nonce":"6f1c9a2e"}
```

| Field | Meaning |
|---|---|
| `ok` | `true` when a session was opened or a refusal was answered in protocol; `false` only for malformed or wrong-product requests. |
| `edition` | The AI's own edition, from its package stamp. The Desktop may show it. |
| `state` | `full`, `assisted` or `off`. |
| `control` | Whether machine control requests will be honoured in this session. |
| `voice` | Whether Lisa will speak inside this session. |
| `reason` | The refusal or grant reason, from the list in section 8. |
| `audit` | The id of the audit line written for this decision. |

## 6a. How the build record is verified, and what that is worth

This document now follows the canonical file, `docs/integration-contract-2026-12-09.md` in the desktop repository at
commit cd4e065. The record is the five fields below, carried flat inside the `record` object, with `publicKey` and
`signature` beside them; the AI side also still reads the earlier wrapped shape (`body` holding the five fields as one
JSON string) so a Desktop built to either one can pair.

| Field | Meaning |
|---|---|
| `body` | The Desktop's statement, as the exact UTF-8 bytes it signed: one line of JSON, no whitespace, naming `product`, `edition`, `version`, `source_commit` and `jar_sha256`. |
| `publicKey` | Base64 of the DER certificate that holds the signing key (a bare DER `SubjectPublicKeyInfo` is also accepted). Public half only, never a private key. |
| `signature` | Base64 of `SHA256withRSA` over the five fields, as one line of JSON in the order above with no spaces: `{"product":"…","edition":"…","version":"…","source_commit":"…","jar_sha256":"…"}`. |

`body` is exactly the five fields RYXO Desktop can state about itself without any key:

```json
{"product":"RYXO Desktop","edition":"infinity","version":"1.0.0","source_commit":"a0a1fb9","jar_sha256":"3f0c...64-hex"}
```

| Body field | Shape | Checked how |
|---|---|---|
| `product` | `RYXO Desktop` | Must equal the `product` the request claimed. |
| `edition` | `lite`, `max` or `infinity` | Must equal the `edition` the request claimed, ignoring case. |
| `version` | the Desktop's own version string | Must be present and non-empty. Not compared to anything. |
| `source_commit` | the commit it was built from | Must be present and non-empty. Not compared to anything. |
| `jar_sha256` | 64 hex characters, the SHA-256 of its own jar | Must be present and that shape. Not compared to anything: the AI holds no copy of the Desktop's jar and does not pretend to. |

The Desktop's existing unsigned manifest already carries product, edition, version and source commit; adding the jar
hash and signing those bytes is the whole change on its side. `version`, `source_commit` and `jar_sha256` are written to
the audit line so a pairing can be traced to a build later.

Verification, in this order, all of it local and free:

1. The SHA-256 of the record's DER public key must be in the pins this AI build carries: `integration-pins.txt`, next
   to the application jar, one lowercase hex fingerprint per line, `#` starts a comment. The file is written when the
   package is built, from the Desktop release key the release process names. It is never written by the Desktop at run
   time.
2. The signature must verify over the exact bytes of `body` with that public key.
3. `body` must parse as a JSON object and carry all five fields in the shapes above.
4. The `product` and `edition` in `body` must equal the `product` and `edition` the request claimed.

Only then is the record **verified**. Any failure is **unverified**: the reason names which step failed, and the pair
runs `assisted`, never `full`.

| What the Desktop sent | Verdict | `reason` in the answer |
|---|---|---|
| no `record` field at all | `MISSING` | `record-missing` |
| a `body` with no `key` or no `signature` | `UNSIGNED` | `unsigned-record` |
| a signed record, but this build carries no pins | `NO_PINNED_KEY` | `no-pinned-key` |
| a key whose fingerprint is not pinned | `FINGERPRINT_NOT_PINNED` | `fingerprint-not-pinned` |
| a signature that does not verify over the body | `SIGNATURE_INVALID` | `signature-invalid` |
| a body that does not parse, or lacks one of the five fields | `INCOMPLETE` | `record-incomplete` |
| a body whose product or edition disagrees with the claim | `RECORD_MISMATCH` | `record-mismatch` |
| a signed record from a pinned key, fields agreeing | `VERIFIED` | grants `full` when both sides are Infinity |

**What this proves, and what it does not.** It proves the record was signed by the holder of a key this AI build was
built to expect. It does not prove the Desktop binary on this machine is that build: the record is a claim by a process
that has the key, and a person who can run code as themselves can run anything. What it does stop is the cheap case:
some other program on the machine announcing itself as Desktop Infinity to get a Full pairing.

**This is a well-formedness marker, not a security boundary.** The record says a build was assembled in the release
process and names which one; it is not a line an attacker cannot cross, because the same person who runs the Desktop
can run a program that says anything. The security story rests where it actually rests: the switch is off by default,
assisted mode confirms every action, and Full is a deliberate choice by the person on their own machine. The record
keeps Full from being handed out by accident or by a program that never went through the release process. It is not
what protects the person, and nothing in this contract should be read as claiming it is.

**No pins means no Full.** If `integration-pins.txt` is missing or empty - which is the state of this build today,
because the two products have not yet agreed a release key - then no record can be verified, and every pair caps at
`assisted`, Infinity with Infinity included. Every answer carries that in its `reason` (`no-pinned-key`) and every
decision writes it to the audit line, so neither side can mistake an assisted session for a full one. The switch is a
settings key (`integration.allowDesktop`) that defaults to off; this build has no settings screen for it yet, so turning
it on today is a settings edit, not a button, and nothing in the app claims otherwise. We do not accept a record that
carries its own certificate as proof of anything: that would make the record worthless and leave the person's switch
as the only real protection.

## 7. The decision, in order

The AI app answers with the first rule that applies:

1. `v` is not `1` -> `off`, reason `version`.
2. `product` is not `RYXO Desktop` -> `off`, reason `wrong-product`.
3. `edition` is not one of the three -> `off`, reason `unknown-edition`.
4. Desktop edition is `lite` -> `off`, reason `desktop-has-no-integration`.
5. The AI package carries no `desktop-bridge` -> `off`, reason `ai-has-no-bridge`. (No shipped edition is in this
   state today; the rule exists so a future one cannot slip through.)
6. Both editions are `infinity` **and** the record is verified (section 6a) -> `full`, reason `both-infinity`.
7. Otherwise -> `assisted`, reason `pair-capped`. This covers Infinity with Max, Max with Max, Infinity with Lite on
   the AI side, and Infinity with Infinity when the record is missing or unverified - an unverified Desktop never gets
   full. When the pair would otherwise have been full, the reason names why it was capped instead: `record-missing`,
   `no-pinned-key`, `fingerprint-not-pinned`, `signature-invalid`, or `record-mismatch`.

Within the answered state:

- `control` is `true` only when the AI edition carries `lisa-desktop-control` **and** the state is not `off`. In
  `assisted`, a control request must carry `"confirm":true` from the Desktop for each action, and the AI app shows
  the action to the person and waits; a request without it is refused with `needs-confirmation`.
- `voice` is `true` only when the AI edition carries `lisa-voice` and the state is not `off`. In `assisted`, voice may
  read answers aloud but never carries a control action.

## 8. Refusal reasons, verbatim

| `reason` | Shown to the person (English; the Arabic comes from the app's own strings) |
|---|---|
| `version` | "This version of the desktop link is not one this build understands." |
| `wrong-product` | "That request did not come from RYXO Desktop." |
| `unknown-edition` | "That desktop did not say which edition it is, or named one this build does not know." |
| `desktop-has-no-integration` | "This desktop edition does not include the Integration Manager, so it cannot connect to RYXO AI." |
| `ai-has-no-bridge` | "This AI edition does not include the desktop bridge." |
| `pair-capped` | "Connected for this session only. Full integration needs RYXO Desktop Infinity with RYXO AI Infinity." |
| `both-infinity` | (grant, not shown as a refusal) |
| `record-missing` | "That desktop sent no build record, so it cannot be fully integrated." |
| `unsigned-record` | "That desktop's build record is not signed, so it cannot be fully integrated." |
| `record-incomplete` | "That desktop's build record is missing something this build needs." |
| `no-pinned-key` | "This build carries no pinned desktop key, so full integration is not available." |
| `fingerprint-not-pinned` | "That desktop's certificate is not one this build was built to expect." |
| `signature-invalid` | "That desktop's build record did not check out." |
| `record-mismatch` | "That desktop's build record names a different product or edition than it asked for." |
| `needs-confirmation` | "That action needs your confirmation before it runs." |
| `no-control` | "This AI edition cannot operate the machine." |
| `no-voice` | "This AI edition has no voice, so Lisa cannot speak this answer." |
| `session-ended` | "The desktop session ended." |
| `malformed` | (protocol error, not shown) |

## 9. Audit line

One line per decision and one per control action, appended to `audit/integration.log` in the AI's data folder. Plain
text, one record per line, fields space-separated, values never contain spaces:

```
2026-12-09T02:15:41+02:00 integration decision id=9c31ab07 desktop=infinity ai=infinity state=full control=yes voice=yes reason=both-infinity
2026-12-09T02:16:02+02:00 integration action id=9c31ab07 kind=control confirmed=yes result=allowed
2026-12-09T02:16:30+02:00 integration session id=9c31ab07 ended=closed
```

`id` is 8 hex characters, unique per session, and is the same id the answer carried. The audit log is append-only;
the AI app never rewrites or deletes a line.

## 10. Revocation, and what is never stored

- Either side closes the connection; the session is over. There is no token on disk to revoke, because there is no
  token on disk.
- The AI app stores nothing from the Desktop: no instruction, no file path, no permission. In `full`, what persists
  is the person's own switch ("Allow RYXO Desktop to connect") and the audit lines, nothing else.
- The AI app refuses, in every state, a request to write a file that another build could read to discover it.

## 11. What the Desktop side must do

1. Ask, never assume: no request is sent until the person starts it from the Integration Manager.
2. Send its real edition and, when it has one, its build record.
3. In `assisted`, send `"confirm":true` per action, and treat a refusal as final for that action.
4. Close the session when the person closes the Integration Manager, and say so in its own log.
5. Never retry a refused pair with a different edition string; a refusal is an answer.

## 12. Test matrix the AI side runs

Record verification, asserted directly: a verified record with both Infinity reaches `full`; the same record with no
pins file reaches `assisted` with `no-pinned-key`; a record signed by an unpinned certificate reaches `assisted` with
`fingerprint-not-pinned`; a tampered body reaches `assisted` with `signature-invalid`; a record with no signature reaches
`assisted` with `unsigned-record`; a body missing `source_commit` reaches `assisted` with `record-incomplete`; a record
naming `max` while the request claims `infinity` reaches `assisted` with `record-mismatch`.

Nine pairs, each asserted end to end: Desktop Lite with AI Lite, Max, Infinity; Desktop Max with AI Lite, Max,
Infinity; Desktop Infinity with AI Lite, Max, Infinity. Plus: Infinity with Infinity and no record -> `assisted`;
version 2 -> `off`; wrong product -> `off`; control request in `assisted` without `confirm` -> `needs-confirmation`;
control request from AI Lite -> `no-control`; every decision writes exactly one audit line with the id the answer
carried.
