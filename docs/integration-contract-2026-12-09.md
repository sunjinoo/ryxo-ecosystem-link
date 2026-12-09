# RYXO AI / RYXO Desktop integration contract

Version 1. Written for the Desktop side to code against. The AI side implements the same document; where the two
disagree, this document is what both are held to.

## 1. The one rule

Integration is decided by an explicit **edition compatibility matrix**, not by an Infinity-only rule. The earlier rule
("Desktop Infinity with AI Infinity, and nothing else") was superseded on 2026-12-09 at 05:56 by the publisher's
instruction that **RYXO AI Max supports the integration system too**: it connects through the Integration Manager and the
local IPC path, keeps its own edition limits, and must not unlock Infinity-exclusive features. Machine control is part of
the integration system rather than an Infinity feature, so Max carries it; a persistent pairing with unattended operation
stays Infinity-only. The weaker side of a pair caps the pair.

### 1a. The compatibility matrix

Every pairing is decided explicitly. This table is the contract; the Desktop implements it in
`com.dsx.integration.EditionMatrix` and the AI side reads the same nine rows, so neither can drift.

| Desktop edition | RYXO AI edition | Integrates | Machine control | Otherwise |
|---|---|---|---|---|
| lite | lite | no | no | `desktop-has-no-integration` |
| lite | max | no | no | `desktop-has-no-integration` |
| lite | infinity | no | no | `desktop-has-no-integration` |
| max | lite | no | no | `desktop-has-no-integration` |
| max | max | no | no | `desktop-has-no-integration` |
| max | infinity | no | no | `desktop-has-no-integration` |
| infinity | lite | no | no | `ai-has-no-bridge` |
| infinity | max | **yes** | **yes** | - |
| infinity | infinity | **yes** | **yes** | - |

Two readings of this table matter:

* **Desktop Lite and Desktop Max carry no integration at all.** Neither package contains the Integration Manager, the
  assistant page, the client, the listener or the link classes, so those six rows are structural: there is no code to
  make a connection, and the row records why rather than a runtime refusal.
* **AI Max integrates but does not become AI Infinity.** It pairs, it can drive the machine one confirmed action at a
  time, and it stays `assisted`: a persistent pairing with unattended operation remains Infinity-only. Anything else the
  AI product reserves for its own top edition stays reserved there.

## 2. Three states

| State | What it allows | When |
|---|---|---|
| `off` | Nothing. No pairing, no requests, no data. | The Desktop has no Integration Manager (Desktop Lite), or either side cannot state what it is. |
| `assisted` | A session that lasts as long as the connection. Every machine action is confirmed by the person, one at a time. Nothing from the Desktop is persisted. | Both sides carry the bridge capability and the pair is not Infinity + Infinity. |
| `full` | A persistent pairing, and unattended operation inside the AI's permission model. | Desktop Infinity + AI Infinity only. AI Max reaches `assisted`, never `full`. |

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
- One request per connection. The AI app answers and the connection closes unless the request asks for a session
  (`state` other than `off`). A session is a state, not a held socket: the Desktop writes its one request, reads the
  one answer line and closes its side at once. Nothing on either side depends on the socket staying open.
- Framing: one JSON object per line, UTF-8, no BOM, maximum 8 KiB per line. A line that is not a JSON object, or is
  larger, is answered with `{"ok":false,"state":"off","reason":"malformed"}` and closed.
- Timeout: the AI app closes a connection that sends nothing for 10 seconds. The Desktop gives a connection 4
  seconds to open and 10 seconds to answer, then reports that the AI app did not answer; it never retries.

## 5. Pairing request (Desktop to AI)

```json
{"v":1,"kind":"pair","product":"RYXO Desktop","edition":"infinity","record":{"product":"RYXO Desktop","edition":"infinity","version":"1.0.0","source_commit":"03034ca","jar_sha256":"<hex>","publicKey":"<base64 DER certificate>","signature":"<base64 SHA256withRSA>"},"scope":"control","nonce":"6f1c9a2e"}
```

| Field | Required | Meaning |
|---|---|---|
| `v` | yes | Protocol version. `1` is the only version accepted today; anything else is refused as `version`. |
| `kind` | yes | `pair` for this handshake. |
| `product` | yes | Must be `RYXO Desktop`. Anything else is refused as `wrong-product`. |
| `edition` | yes | `lite`, `max` or `infinity`. Anything else is refused as `unknown-edition`. |
| `record` | no | The Desktop's build record, the same shape the Desktop ships. Its presence marks the Desktop as *verified* for the purposes of the ceiling; its absence does not fail the pair, it caps it (section 7). The Desktop sends this field only when the record verifies locally against the key inside it **and** names the edition that is actually running: a record that does not verify, or that belongs to another edition, is left out entirely rather than sent, so the AI side sees `record-missing` and never a foreign or unsigned record. |
| `scope` | no | `read` (default) or `control`. `control` is a request, not a grant. |
| `nonce` | no | Echoed back so the Desktop can match the answer. |

### The build record, field by field

| Field | Required | Meaning |
|---|---|---|
| `product` | yes | `RYXO Desktop`. |
| `edition` | yes | The edition of the build that is asking: `max` or `infinity`. |
| `version` | yes | The build's version, `1.0.0`. |
| `source_commit` | yes | The commit the jar was built from. |
| `jar_sha256` | yes | SHA-256 of the shipped jar. |
| `publicKey` | yes | Base64 of the **DER certificate** (X.509), not a bare SubjectPublicKeyInfo. The fingerprint that gets pinned is the SHA-256 of these bytes, so the pin and this field are the same object. |
| `signature` | yes | Base64 of SHA256withRSA over the signed bytes below. |

### The signed byte string, exactly

The signature covers one line of UTF-8: the five fields, in this order, with no spaces anywhere and no trailing
newline. Nothing else is signed; `publicKey` and `signature` travel beside it, never inside it. A literal example,
with example values (this is the byte string, not a sketch of one):

```
{"product":"RYXO Desktop","edition":"infinity","version":"1.0.0","source_commit":"cd4e065","jar_sha256":"9e9af540d146c8225e1991d008dc0fa58fdd855e42d2ba0e0931095c81ba9359"}
```

A signer that adds a space, reorders the fields, sorts them, or appends a newline produces a record that will not
verify, and the pair answers `signature-invalid`. The Desktop's signer builds this string with `printf` and signs
those bytes with `openssl dgst -sha256 -sign`, which is what the shipped record was made with.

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

## 7. The decision, in order

The AI app answers with the first rule that applies:

1. `v` is not `1` -> `off`, reason `version`.
2. `product` is not `RYXO Desktop` -> `off`, reason `wrong-product`.
3. `edition` is not one of the three -> `off`, reason `unknown-edition`.
4. Desktop edition is `lite` -> `off`, reason `desktop-has-no-integration`.

   **Note, 2026-12-09.** No shipped Desktop Lite build reaches this rule: Lite carries no Integration Manager and no
   client class at all, so it cannot open a connection in the first place. The true sentence is that Lite cannot
   connect, not that it connects and is answered `off`. The rule stays for the record and for any future build that
   carries a client; the nine-pair run of 2026-12-09 showed the three Lite pairs ending at the client's absence, with
   no request sent and no audit line written.
5. The AI package carries no `desktop-bridge` -> `off`, reason `ai-has-no-bridge`. (No shipped edition is in this
   state today; the rule exists so a future one cannot slip through.)
6. Both editions are `infinity` (the matrix row `infinity | infinity`), the Desktop sent a `record`, **and** that record verifies against a key this AI
   build pins -> `full`, reason `both-infinity`. A record that carries its own certificate proves nothing by itself:
   any program can embed a certificate and sign with the matching key, so on its own it would let anything claim
   Full. What makes a Desktop trusted is the fingerprint of that key being pinned inside the AI build. The pin is the
   trust anchor; the record only says which build is asking.
7. Both editions are `infinity` and the Desktop sent a record that does not hold up -> `assisted`, with the specific
   reason: `record-missing` when nothing was sent, `no-pinned-key` when this AI build pins no key at all,
   `fingerprint-not-pinned` when the record's key is not one this build pins, `signature-invalid` when the signature
   does not check out, `record-mismatch` when the record's own fields do not match the request.
8. Otherwise -> `assisted`, reason `pair-capped`. This covers Infinity with Max, Max with Max, and Infinity with Lite on
   the AI side. `pair-capped` is reserved for pairs that are not both Infinity: "connected but capped" and "capped
   because this build has no key" are different sentences to a person.

The five record reasons are the AI side's codes as relayed on 2026-12-09; `pair-capped` is never used for an
Infinity-Infinity pair.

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
| `record-missing` | "Full integration needs a signed build record from the desktop, and this build sent none." |
| `no-pinned-key` | "This AI build has no desktop key pinned, so it cannot check a signed desktop and the pair stays a session." |
| `fingerprint-not-pinned` | "This AI build does not pin the key that signed that desktop's record." |
| `signature-invalid` | "The signed build record from the desktop did not check out." |
| `record-mismatch` | "The signed build record does not match the desktop that sent it." |
| `both-infinity` | (grant, not shown as a refusal) |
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
2. Send its real edition and, when it has one that verifies and matches the running edition, its build record.
3. In `assisted`, send `"confirm":true` per action, and treat a refusal as final for that action. **Not implemented in
   this build**: the Integration Manager pairs and reads the AI's answer; it does not yet send machine actions at all,
   so nothing today depends on this rule. The page says so rather than promising confirmed actions.
4. Close the session when the person closes the Integration Manager, and say so in its own log.
5. Never retry a refused pair with a different edition string; a refusal is an answer.

## 12. Test matrix the AI side runs

Nine pairs, each asserted end to end: Desktop Lite with AI Lite, Max, Infinity; Desktop Max with AI Lite, Max,
Infinity; Desktop Infinity with AI Lite, Max, Infinity. Plus: Infinity with Infinity and no record -> `assisted`, reason `record-missing`;
version 2 -> `off`; wrong product -> `off`; control request in `assisted` without `confirm` -> `needs-confirmation`;
control request from AI Lite -> `no-control`; every decision writes exactly one audit line with the id the answer
carried.

## 13. Machine actions - approved design, not implemented in this build

Nothing in this section runs today. The Integration Manager pairs, reads the answer and shows it; it sends no
machine action. This section exists so that both sides build the same thing when the work is done, and so that the
limits are stated before the feature exists rather than after.

**The split.** The AI decides what to do; the Desktop acts; the person confirms in between. The Desktop never accepts
an instruction from any other source.

**Closed set of action ids.** `open-app`, `open-game`, `media-play`, `media-pause`, `media-next`, `open-url`,
`open-file`. The AI sends an id and a target that the Desktop itself published - never an argument vector, never a
path, never shell text, never a program name. An id this build does not publish is refused and logged.

**Confirmation shows the resolved command.** The dialog the person sees carries the exact program and arguments that
will run, resolved by the Desktop. It never carries the AI's description of the action. This is not a style choice:
the person is consenting to a command, so the command is what must be on the screen.

**What keeps it from being a run-anything hole.** Default deny. An allowlist of apps the person picked. A confirmation
per action that cannot be switched off in this build. A timeout and a kill on every child. No shell, no pipes, no
`sudo`. One audit line per action, in the same file and the same shape as the decision lines.

**Where the targets come from.** Freedesktop entries in `/usr/share/applications` and `~/.local/share/applications`,
the `flatpak list` and `snap list` output, Steam's `libraryfolders.vdf` for `steam -applaunch`, and the GOG and Heroic
libraries the Desktop already reads. Launch through `gio launch` or `gtk-launch` on an entry rather than parsing
`Exec` ourselves, so nothing passes through a shell. Media players are MPRIS on the session bus
(`org.mpris.MediaPlayer2.*`), which is how play, pause and next are asked for.

**Stated limits.** A player that exposes no MPRIS cannot be controlled. On Wayland, a global hotkey and a wake word
need a portal or the compositor's own shortcut, and a wake word needs microphone permission; on X11 the same works
without either. A portable Desktop writes its link file beside itself, so a portable install has no link with an AI
install in the standard place. These are said on the page and in the release notes, not discovered by the person
later.

## 14. The ecosystem linking code

Every RYXO app carries a linking code so that the apps recognise each other as one ecosystem. The code is
**membership, not authority**: having it never grants Full, never grants machine control, and never raises a pair's
state. The pin in rule 6 remains the only thing that does that.

**The code.** 32 random bytes, provisioned at build time, identical across every edition that carries it. It is not
generated per install, not derived from the machine, and never typed by the person.

**Who carries it.** Every Infinity edition of every RYXO app. Max, while the product carries it there. Lite never
carries it. Which Max editions carry it is the one capability string described at the end of this section.

**Where the code lives.** The canonical copy is the private repository
`https://github.com/sunjinoo/ryxo-ecosystem-link`, file `ecosystem-code.txt`. Every build that carries the code takes
its value from there; no build invents one, and the repository must never be made public.

**The file.** One per app, in that app's own settings folder, under `link/`:

| App | Path |
|---|---|
| Desktop | `${XDG_CONFIG_HOME:-$HOME/.config}/ryxo/link/ecosystem.link` |
| AI | `${XDG_DATA_HOME:-$HOME/.local/share}/ryxo-ai/link/ecosystem.link` |
| Player | `${XDG_DATA_HOME:-$HOME/.local/share}/ryxo-player/link/ecosystem.link` |

These are literal strings in each build. Each app writes its own file and reads only the others'; neither writes into
another app's folder. A portable Desktop writes beside itself (`<dir>/data/link/ecosystem.link`) and therefore does
not link with an app installed in the standard place - a stated limit, not a bug.

**The format.** One line of UTF-8 JSON:

```
{"v":1,"app":"desktop","edition":"infinity","alg":"AES-256-GCM","kdf":"HKDF-SHA256","salt":"<b64 16 bytes>","nonce":"<b64 12 bytes>","ct":"<b64>"}
```

`ct` is AES-256-GCM over the payload `{"code":"<b64 32 bytes>","written_at":"<ISO-8601>"}`, with the plaintext
envelope fields `v`, `app` and `edition` as the associated data, so a file cannot be moved to another app or edition
and still open.

**The key.** HKDF-SHA256 over the code, with the file's `salt`, and the info string `ryxo-link-v1:` followed by the
app name. The reader must already hold the code to open a file. That is the whole point: an app without the code
cannot read the file, cannot learn the code from it, and cannot forge one.

**Discovery and the handshake.** No socket, no broadcast, no registry: each app writes its own file at start and when
the Link view is opened, and reads the peers' files at the same moments. A peer is *linked* when its file decrypts
under the reader's code, `v` is a version this build knows, and `app` is one of the known apps. The pair handshake of
sections 4 to 7 is unchanged and happens separately, over loopback.

**What a linked pair can do.** Only what the pair state allows. Linked membership decides whether the integration
surfaces are offered at all: an app with no linked peer shows none. It does not decide Full, which stays
Infinity-plus-Infinity with a record verifying against a pinned key.

**When the codes differ.** The AEAD tag fails, the file is treated as no peer, one line goes to the log, the file is
left untouched on disk, and nothing is shown to the person as an error.

**When the code is missing.** An app that does not carry the code writes no file and reads no peer. It sees nothing,
and it says nothing about it: absence is the default state, not a fault.

**Rotation.** Replacing the code invalidates every existing link by design. Each app rewrites its file on its next
start, and a peer carrying the old code is treated as no peer.

**The edition flag.** The capability id is `ecosystem-link`, and it lives in the per-edition capability list in
`app/resources/editions.json` - the `carries` array of each edition, with `removes` and `reasons` for the editions
that do not have it. Infinity carries it unconditionally. Which Max editions carry it is one entry in that list:

```json
{ "id": "max", "carries": [ "...", "ecosystem-link" ], "removes": [], "reasons": {} }
```

Adding or removing that one string is the whole switch: no code change, no contract change, no rebuild of anything
but the edition that was flipped. Lite removes it and records the reason `the linking code is not in Lite`.

### The shared link directory

Holding the same code is how two apps recognise each other. What actually links them is a directory both of them write
to and read from, and the pair record inside it.

**Where.** `${XDG_DATA_HOME:-$HOME/.local/share}/ryxo-ecosystem/`, mode 0700, owned by the person's own user account.
Not inside either app's settings folder, because both write here.

**What is in it.**

| Entry | Written by | What it is |
|---|---|---|
| `link/<app>.link` | that app only | The app's own entry: the envelope of the section above, carrying its code, its name and its edition. |
| `pair.json` | whichever app completes the link | The pair record, encrypted with the same code: both app names, both editions, both versions, a random pair id, and `linked_at`. |
| `shared/` | either app, once linked | Files the pair agrees on. Empty today; this is where the saved action bindings of section 13 will live when they are built. |

**Who may write.** An app writes only its own `link/<app>.link`. It never writes another app's entry. `pair.json` and
`shared/` are written only after both entries are present and both decrypt under the same code. Nothing in this
directory is ever written by a process that does not hold the code.

**What a linked pair has, and what it can do with it.** The pair id in `pair.json` is what makes two apps one linked
pair rather than two apps that happen to hold the same code: both apps read it, both record it, and either can tell
whether the peer it saw last time is still there. `shared/` is the place the pair keeps what belongs to the pair
rather than to either app, starting with nothing. It is the mechanism the action bindings of section 13 will use, and
the reason a link survives a restart of either app without either one having to be open first.

**Stale entries.** Every entry carries `written_at`. An entry older than 30 days, or stamped with a version this build
does not know, is ignored and left on disk. When an app is uninstalled it removes its own entry and the `pair.json`
that names it; the app that remains sees the peer go and returns to "no link yet". When the code rotates, every entry
is rewritten on the next start and any `pair.json` encrypted with the old code fails its AEAD check and is pruned: the
pair ends, quietly, which is the intended effect of rotation.

**What this never does.** Nothing in the shared directory raises a pair's state, grants machine control, or stands in
for the record. A linked pair is still `assisted` unless the pair is Infinity with Infinity and the record verifies
against a pinned key, exactly as rule 6 says. The shared directory is what makes the link durable and legible; the pin
is what makes it safe.

## 15. The session after the pair: ask, speak, and the desktop's listener

Everything here runs on the one socket the pair opened, one line each way, and only after a pair has been granted.

**Every line after the pair carries the pairing's own fields.** A line may carry `v`, `edition` and `fingerprint`;
when it does, they must be the values that paired, and a mismatch is refused by name (`version-mismatch`,
`edition-mismatch`, `fingerprint-mismatch`) with the incoming value written to the AI's audit line. A line carrying
none of the three is decided on its action alone, so a client that sends only an action still works. This desktop
sends all three on every line.

**The fingerprint, and the form it is computed over.** The desktop key has two hashes and they are different strings:

| form | computed over | value |
|---|---|---|
| key bytes (SubjectPublicKeyInfo) | `openssl pkey -pubin -outform DER` of the key in the record's certificate | `e832d23316b03536d0b6bd69b6a95b57ad31edb2d1713435d6e814750bc83f3c` |
| whole certificate (DER) | the record's `publicKey` bytes, base64-decoded | `f8491a6971740b0b42aae3a9ec76357ed8dc7b6e80b45db3f9876d88da2aaaf5` |

The AI pins both and accepts either, writing `fingerprint-form=spki` or `fingerprint-form=der-cert` into its audit
line. **This desktop sends the key-bytes form** (`e832d233...`); a build pinned only the certificate form can send the
other with `-Ddsx.fingerprintForm=der`. Measured against the live bridge on 2026-12-09: the key-bytes form is accepted
and logged as `fingerprint-form=spki`.

**ask, desktop to AI.** `{"v":1,"kind":"ask","id":"<string id>","text":"<question>","edition":...,"fingerprint":...}`
answered with `{"v":1,"ok":true,"kind":"answer","id":"<the same id>","text":"<answer>"}` or
`{"v":1,"ok":false,"kind":"answer_error","id":"<the same id>","reason":"<why>"}`. One ask in flight per session. A reply
whose `id` is not the one sent is refused and logged `why=id_mismatch`, and nothing is rendered as an answer unless the
matching reply arrived. A timeout is a failure shown in words, never a blank and never a spinner that ends nowhere.

**speak, desktop to AI.** `{"v":1,"kind":"speak","id":"<string id>","text":"<text>"}` answered with
`{"v":1,"ok":true,"kind":"spoken","id":"<the same id>","mime":"audio/wav","audio_b64":"<base64>"}` or
`{"v":1,"ok":false,"kind":"speak_error","id":"<the same id>","reason":"<why>"}`. A machine with no model or no system
voice answers the error form with a readable reason; that is the correct answer and the page shows it as one.

**The desktop's listener, AI to desktop.** The desktop binds `127.0.0.1` only, on an ephemeral port, and publishes it
in the pair line as `listen_port`. Nothing binds before a pair exists, and the port closes when the session ends or the
app exits. The AI connects once per command, sends its own pair line
`{"kind":"pair","product":"RYXO AI","edition":...,"session":<its session id>,"fingerprint":<sha256 of the jar it runs>}`,
then one control line with its own id, then reads the reply. There is one attempt and no retry. The desktop validates
every inbound call exactly as it validates outbound: a live session, the id in the published set, a target it
published, edition Infinity, the record verified, and the fingerprint matching a pinned form. A refusal is
`{"kind":"control_result","id":"<id>","ok":false,"reason":"<why>"}` with `why=` in the audit line; success is
`{"kind":"control_result","id":"<id>","ok":true,"detail":"<what actually ran>"}`. With no `listen_port` published the AI
answers `desktop-not-listening` rather than guessing.

**Which commands reach the desktop.** A command typed or spoken in the AI window runs on the AI's own machine by
default and reaches this listener only when the person explicitly picks the desktop as the target. Silence from the
listener therefore proves nothing about the listener.

### The session token, and the threat model it carries

The listener does not re-verify the signed record on every inbound call. The record is verified once, when the pair is
made; the session is what carries that result, and every line after the pair is checked against it. Three conditions
make that bound sound, and all three are requirements, not descriptions.

1. **The token is 256 bits from the platform's cryptographic random source.** `AiLink.sessionToken()` draws 32 bytes
   from `java.security.SecureRandom` and writes them as 64 hex characters. One token per session, never reused across
   sessions, and refused once the session has ended: the listener holds the token of the live session only, and the
   session ends when the socket closes, the app exits, or the person disconnects.
2. **The listener binds loopback only, on an ephemeral port, and closes when the session ends or the app exits.**
   `ActionListener.start` binds `InetAddress.getLoopbackAddress()` with port 0; nothing binds before a pair exists.
3. **The threat model, in one paragraph.** To drive this desktop, a process on the same machine would have to reach a
   port that only exists while a session does, send the pairing's exact token on the first line of the connection, name
   an action this desktop publishes and a target it published, and carry the edition and fingerprint the pair carried.
   The token is what stops a process that can open sockets but never saw the pair: it is generated in memory, never
   written to a file, never logged, and never sent to the AI after the pair line, so a program that starts after the
   pair cannot guess it. The honest limit: a process running as the same user that can read this process's memory can
   read the token there. Loopback binding and the token raise the cost of a casual local drive; they do not defend
   against a same-user attacker who can inspect another process's memory. Nothing here claims otherwise, and the
   register says the same.

## 16. The ecosystem link: the shared directory, the entries, and what "linked" means

This is membership, not authority. A link never raises a pair's state, never grants control and never stands in for the
signed record: a full pair still needs Infinity with Infinity and a record that verifies against a pinned key. What the
link answers is narrower and it is the only thing it answers: is that other app one of ours, and does its code match
mine. Both halves must write the same thing in the same place, or neither ever sees a link.

**The directory.** `$XDG_DATA_HOME/ryxo-ecosystem`, or `~/.local/share/ryxo-ecosystem` when `XDG_DATA_HOME` is unset.
A build may override it with `-Ddsx.sharedDir=<path>`. It is deliberately outside both apps' own data folders, because
both write to it.

**The files.**

- `<shared>/link/desktop.link` - written by RYXO Desktop, and only by RYXO Desktop.
- `<shared>/link/ai.link` - written by RYXO AI, and only by RYXO AI.
- `<shared>/pair.json` - written by whichever app runs `sync` first after both entries open. It belongs to the pair,
  not to either app.
- `<shared>/shared/` - the directory for anything the pair shares later. `sync` creates it and writes nothing in it.

An app never writes, rewrites or deletes the other app's entry. It reads it, or it ignores it.

**The entry, field by field.** One line of JSON, newline-terminated, exactly these eight fields:

```
{"v":1,"app":"desktop","edition":"infinity","alg":"AES-256-GCM","kdf":"HKDF-SHA256",
 "salt":"<base64, 16 random bytes>","nonce":"<base64, 12 random bytes>","ct":"<base64 ciphertext+tag>"}
```

- `v` - format version, `1`. A reader refuses any other value.
- `app` - the writer's own app id, `desktop` or `ai`. The reader derives its key from *this* name, never from its own,
  so an entry is always opened with the writer's identity.
- `edition` - the writer's edition id, `lite`, `max` or `infinity`. It is a label and it is also bound into the
  ciphertext, so it cannot be changed without breaking the tag.
- `alg` - `AES-256-GCM`. `kdf` - `HKDF-SHA256`. Both are read as labels; a reader does not negotiate, it uses these.
- `salt` - 16 bytes, fresh for every write.
- `nonce` - 12 bytes, fresh for every write, never reused with the same key.
- `ct` - the sealed payload.

A real entry, as this desktop wrote it (ciphertext as it stands on disk, nothing redacted but the plaintext, which is
only ever the code itself):

```
{"v":1,"app":"desktop","edition":"infinity","alg":"AES-256-GCM","kdf":"HKDF-SHA256","salt":"5NXBUoBjU0Dn5uzinadXGg==","nonce":"L/E7k+9pUGcY8jKV","ct":"Q7E1W/OGkgMc+yUzqz1FsAjxxMDy4JIsUXlXLfEMvY2EXzhX8WKLRET+tOKjn18h0pp962/HRyTTi2b/7E8AsfpKhB5z1njR2EQPLUsOCvWGlpxunhHskoFw82KjuPV+4ASysDbqGBDr5eWIUFJicGzgd+hi/YCo0zU="}
```

**How it is sealed.** The key is HKDF-SHA256 over the linking code: IKM is the 32-byte code, the salt is the entry's
`salt`, the info string is `ryxo-link-v1:` followed by the writer's app id, and the first 32 bytes of the output are
the AES-256 key. The additional authenticated data is the ASCII string `1|<app>|<edition>` built from the same three
values. The plaintext is `{"code":"<base64 of the code>","written_at":"<ISO-8601 offset date-time>"}`. Nothing is
signed with a key pair and nothing is hashed on its own: AES-GCM's tag is the whole check, and it fails closed.

**What a reader requires before it reports linked.** For each `*.link` file in `<shared>/link` that is not its own:

1. the file parses as JSON, `v` is `1`, and `app` is not blank;
2. `salt`, `nonce` and `ct` decode as base64;
3. AES-GCM decryption under the key derived from *this build's* code, the peer's `app` and the peer's `edition` as AAD
   succeeds, tag included;
4. the plaintext contains a `code` field.

Anything that fails at any step is not a peer. A tag failure is reported as `the codes do not match`, an unknown `v` as
`unknown version <n>`, an unreadable file as `unreadable: <exception>`. Those strings go to the app's own log and to
the Integration Manager page; they are never shown as a link.

**What it reads rather than verifies.** The reader takes `app` and `edition` from the entry's own header and trusts them
only because the AAD binds both to the tag. It does **not** compare `app` to the file name, so `desktop.link` claiming
`app":"ai"` is opened as `ai`; both halves should write their own name and the file name should match, and a build that
finds a mismatch may log it, but no current build refuses on it. It does not read `written_at` for any decision. It
does not check a version of the other app, and it does not require the peer's edition to be Infinity: a Lite entry
links, and the pair's state is decided separately, by rule 6, from the signed record.

**The pair record.** Once at least one peer entry opens, the app writes `<shared>/pair.json` in the same envelope with
`app":"pair"`, `edition":"pair"`, AAD `1|pair|pair`, and the plaintext
`{"id":"<32 hex chars from 16 random bytes>","apps":[{"app":"desktop","edition":"infinity","version":"1.0.0"},{"app":"ai","edition":"infinity","version":""}],"linked_at":"<ISO-8601 offset date-time>"}`.
The id is the pair's identity and is the only field a later read treats as meaningful: a record whose tag fails, or
whose id is blank, is not a pair, and `sync` deletes it rather than trusting it.

**When it reports no link.** `sync` writes its own entry first, then reads the directory. If no peer entry opens, it
deletes `pair.json` and reports `linked=false` with `no peer` or `no peer: <why the only candidate failed>`. If a peer
opens and a pair record already exists and opens, the record is kept as it is, so the id stays stable across restarts.

**An entry written by an app whose code you do not hold.** It never links. The tag cannot be produced without the same
code, so decryption fails and the file is counted as a stale entry with `the codes do not match`. This is the intended
effect of rotation: when the code changes, every old entry stops opening on the next `sync`, the pair record is pruned,
and the link ends quietly. Nothing is disclosed to the app that cannot open the entry, and no error is written into
another app's folder.

**What both halves must do to make a link exist.** Each app carries the same 32-byte code, from
`-Ddsx.ecosystemCode=<base64>`, from `<its data root>/ecosystem-code.txt`, or from the `/ecosystem-code.txt` resource
baked into its package; each app calls `sync` with its own app id and edition at startup and whenever the Integration
Manager page is opened; each writes only `<shared>/link/<its own app>.link`. A build with no code writes no entry at
all and reports `this build carries no code`.
