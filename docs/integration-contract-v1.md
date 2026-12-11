# RYXO Desktop / RYXO AI integration contract, v1

Frozen for RYXO AI to implement against. Written from the code at the head it was frozen at, not from the earlier
design notes: where this document and the code disagree, the code is right and this document is the bug.

Two directions, one protocol:

- **Desktop asks the AI.** The desktop opens a TCP connection to the AI app, sends one line, reads one line, and
  closes. This is the pair, the question and the read-aloud.
- **AI asks the desktop.** The AI opens a TCP connection to the desktop's listener, proves its identity over HTTP on
  the same port, then sends one control line and reads one result.

Nothing is a push. There is no subscription, no long-lived session on the wire and no callback. One connection, one
exchange, closed. A refusal is an answer: the desktop never retries with a different edition or a different identity.

## 1. Transport

| Item | Rule |
|---|---|
| Address | Loopback only. The desktop connects to `127.0.0.1:47211` unless it was started with `--ai-peer=HOST[:PORT]`. The AI connects to the desktop on the port the desktop names in `listen_port`. |
| Encoding | UTF-8. |
| Framing | One JSON object per line, `\n` terminated. A line longer than 8192 bytes is malformed and is refused, never truncated. |
| Reading | Exactly one line is read per request. Anything after it on the connection is ignored. |
| Closing | The sender closes the connection when it has its answer. A close before the answer is a refusal, not a retry. |
| Timeouts | Desktop connect 4 s, read 10 s. Identity exchange: connect 2 s, request 3 s. |

## 2. The desktop asks: the pair line

```json
{"v":1,"kind":"pair","product":"RYXO Desktop","edition":"infinity","record":{...},"scope":"control","session":"d89a4e9c...","listen_port":37159,"root_hash":"6f1c9a2e..."}
```

| Field | Required | Meaning |
|---|---|---|
| `v` | yes | `1`. The only protocol version. Anything else is refused as `version`. |
| `kind` | yes | `pair`. |
| `product` | yes | Exactly `RYXO Desktop`. |
| `edition` | yes | The desktop's own edition: `lite`, `max` or `infinity`. |
| `record` | no | The desktop's signed build record (section 5). Omitted entirely when this build has nothing honest to send: a record that does not verify, or that names another edition, is left out rather than sent. Omission caps the session; it is never a failed pair by itself. |
| `scope` | no | `read` (default) or `control`. A request, not a grant. |
| `session` | yes | The session token this desktop minted for this pairing: 64 hex characters. Read as `session`; `nonce` is also accepted so an AI build that used the earlier field name still pairs. |
| `listen_port` | when listening | The port the desktop opened for the AI's own control lines (section 8). Omitted when the desktop could not open one; a desktop that omits it cannot be driven. |
| `root_hash` | no | SHA-256 of the profile folder this side keeps its record in: the real path when the folder exists (so a symlinked home or macOS /private/tmp is one folder, not two), normalised when it does not, case-folded on Windows, hashed so the path never travels. Always sent. Defaults, so a bare peer and a default desktop agree: `$XDG_CONFIG_HOME/ryxo` (or `~/.config/ryxo`) on Linux, `%APPDATA%/Ryxo` on Windows, `~/Library/Application Support/Ryxo` on macOS; `--profile-dir` overrides it, and names a PARENT whose data folder is the profile: `--profile-dir=/x` means the profile is `/x/data`, on both sides. Two apps on different roots cannot see each other's pair record, and the desktop refuses with "start both with the same --profile-dir". What the reference-peer case proves: a stranger can send this field and be understood, and the desktop compares it only after the identity is proved and pinned. What it does not prove: that the comparison is free of shared bugs, since both sides implement the same rule from this document. |

The pair line is one line. A pretty-printed record would be read as a malformed first line, so the record is collapsed
onto one line before it is sent.

## 3. The AI answers the pair

```json
{"ok":true,"product":"RYXO AI","edition":"infinity","state":"full","control":true,"voice":true,"reason":"both-infinity","audit":"9c31ab07"}
```

| Field | Meaning |
|---|---|
| `ok` | `true` when the answer is in protocol (a grant or a refusal). `false` only for a request that was not readable or not from this product. |
| `product` | `RYXO AI`. |
| `edition` | The AI's own edition. |
| `state` | `full`, `assisted` or `off`. `off` is a refusal. `assisted` is a session without the full integration. `full` is the full integration. |
| `control` | Whether control lines will be honoured in this session. |
| `voice` | Whether the AI will speak inside this session. |
| `reason` | One of the codes in section 7. |
| `audit` | The id of the AI's own audit line for this decision. |

The desktop reads `state`, and treats anything other than `off` as usable. It never invents a state: if the answer is
missing, unreadable, or carries another product, the desktop's own answer is "refused".

## 4. The desktop asks a question, and asks for speech

```json
{"v":1,"kind":"ask","id":"ask-14f299719656","text":"what is this","edition":"infinity","fingerprint":"ae8547..."}
{"v":1,"kind":"speak","id":"speak-71ab03","text":"read this out","edition":"infinity","fingerprint":"ae8547..."}
```

| Field | Required | Meaning |
|---|---|---|
| `v` | yes | `1`. |
| `kind` | yes | `ask` or `speak`. |
| `id` | yes | `ask-` or `speak-` followed by 12 lowercase hex characters. The AI must echo it. |
| `text` | yes | The question, or the text to read. May be empty for `ask`. |
| `edition` | yes | The desktop's edition. |
| `fingerprint` | yes | SHA-256 hex of the desktop's own public key. |

The reply must be one line of JSON and **must carry the same `id`**:

```json
{"v":1,"kind":"ask","id":"ask-14f299719656","answer":"...","state":"ok"}
```

A reply that does not echo the id is refused by the desktop with `kind=id_mismatch` and the sentence "the reply carried
id X and the request was Y". A reply that is not a JSON object is refused as `unreadable`. A reply whose `answer` is
blank is a refusal, and its `reason` (or `state`) is passed to the person instead of a made-up sentence.

## 5. The signed build record

One line of JSON, exactly six fields:

```json
{"product":"RYXO Desktop","edition":"infinity","version":"2.0.0","source_commit":"<40 hex>","jar_sha256":"<64 hex>","publicKey":"<base64 SPKI DER>","signature":"<base64 Ed25519 signature>"}
```

| Field | Meaning |
|---|---|
| `product` | `RYXO Desktop`. |
| `edition` | The edition the record was cut for. Must equal the running edition or the record is not sent. |
| `version` | The build's version. Must equal the running build's version. |
| `source_commit` | 40 lowercase hex characters. |
| `jar_sha256` | 64 lowercase hex characters: SHA-256 of the shipped jar. |
| `publicKey` | Base64 of the **SubjectPublicKeyInfo DER** of an **Ed25519** key. Nothing else is accepted: an RSA key is refused by name. |
| `signature` | Base64 of the Ed25519 signature over the signed byte string below. |

The signed byte string is exactly these five fields, in this order, no spaces, no newline, UTF-8:

```
{"product":"RYXO Desktop","edition":"infinity","version":"2.0.0","source_commit":"<40 hex>","jar_sha256":"<64 hex>"}
```

`publicKey` and `signature` travel beside the signed string, never inside it.

The fingerprint that gets pinned is the SHA-256 of the `publicKey` bytes. A record proves only that it agrees with the
key it carries; whether that key is one this build publishes is a separate check, and an identity signed by a key the
build does not publish is refused before anything is pinned.

## 6. Identity proof: hello, accept, pin

Before the AI may send a control line, it proves its identity on the desktop's listener port.

1. **Hello.** The AI answers `GET /integration/v1/hello?nonce=<32 hex>` with headers `X-Ryxo-Session: <session>` and
   `X-Ryxo-Protocol: 1.0`, returning `200` and:

```json
{"protocol":"1.0","product_id":"ryxo-ai","edition":"infinity","session":"<the session, echoed>","nonce":"<the nonce, echoed>","build_sha256":"<64 hex>","record":{...}}
```

   The desktop requires, in this order: `session` echoed exactly; `nonce` echoed exactly (so an old answer cannot be
   replayed); protocol major `1`; `product_id` exactly `ryxo-ai`; an edition that carries the bridge; a verified record;
   the record's edition equal to the hello's edition; `build_sha256` matching the record's `jar_sha256`; a usable key;
   and that key published by this build. Only then is the key compared with the pinned one, and a different key is
   refused without naming either value.

2. **Accept.** The AI answers `POST /integration/v1/accept` with header `X-Ryxo-Session: <session>` and:

```json
{"protocol":"1.0","product_id":"ryxo-desktop","version":"2.0.0","edition":"infinity","record":{...}}
```

   `200` means the AI accepted the desktop's own identity. Anything else, and the desktop stands down.

3. **Pin.** The pin is written only after the accept half succeeds, and only on first contact. A peer that proves a key
   and then fails accept is not left pinned.

## 7. Refusal codes, and the sentences the person sees

The AI chooses the code; the desktop owns the sentence. Codes and their sentences, verbatim:

| Code | Sentence |
|---|---|
| `version` | This version of the desktop link is not one this build understands. |
| `wrong-product` | That request did not come from RYXO Desktop. |
| `unknown-edition` | That desktop did not say which edition it is, or named one this build does not know. |
| `desktop-has-no-integration` | This desktop edition does not include the Integration Manager, so it cannot connect to RYXO AI. |
| `ai-has-no-bridge` | This AI edition does not include the desktop bridge. |
| `pair-capped` | Connected for this session only. Full integration needs a desktop that carries the integration, with RYXO AI Max or Infinity. |
| `needs-confirmation` | That action needs your confirmation before it runs. |
| `no-control` | This AI edition cannot operate the machine. |
| `no-voice` | This AI edition has no voice, so Lisa cannot speak this answer. |
| `session-ended` | The desktop session ended. |
| `both-infinity` | RYXO Desktop Infinity and RYXO AI are connected. |
| `record-missing` | Full integration needs a signed build record from the desktop, and this build sent none. |
| `no-pinned-key` | This AI build has no desktop key pinned, so it cannot check a signed desktop and the pair stays a session. |
| `fingerprint-not-pinned` | This AI build does not pin the key that signed that desktop's record. |
| `signature-invalid` | The signed build record from the desktop did not check out. |
| `record-mismatch` | The signed build record does not match the desktop that sent it. |
| `allowed` | RYXO AI allowed the action. |
| `unknown-kind` | RYXO AI does not know that kind of request. |
| `unknown-action` | RYXO AI does not publish that action, so it refused it. |
| `target-not-published` | RYXO AI refused it: the action arrived with no target it recognises. |
| `malformed` | (no sentence: the line never became a request) |

The desktop's own listener refuses with its own sentences, which the AI passes through to the person unchanged:

| Refusal | Sentence |
|---|---|
| not a JSON object | the pair line was not a JSON object |
| wrong kind | the first line was not a pair |
| wrong product | that did not say it was RYXO AI |
| not in the matrix | that pairing is not in the compatibility matrix |
| no machine action | this desktop publishes no machine action on this system, so it cannot give RYXO AI `<edition>` machine control |
| wrong session | that session is not the one this desktop paired with |
| no fingerprint | the pair line carried no fingerprint |
| fingerprint not hex | the fingerprint was not a SHA-256 hex value |
| not proved | this pairing has not proved the AI app's identity, so nothing here runs for it |
| proved a different key | the key on the pair line is not the one this session proved |
| pin differs | the AI app's key is not the one pinned on this desktop |
| different roots | the AI app and this desktop keep their profiles in different folders, so start both with the same `--profile-dir` |
| control without id | the control line carried no id |
| replayed control | that control was already answered here, so it was not run again |
| nothing to run | nobody is at this desktop to allow it, so it did not run |
| person said no | the person at this desktop did not allow it |

## 8. The AI asks the desktop to run something

Same connection as the identity proof, after it succeeded: one control line, one result line.

```json
{"kind":"control","id":"c1","action":"open-game","target":"game-1"}
{"kind":"control_result","id":"c1","ok":true,"detail":"..."}
```

| Field | Required | Meaning |
|---|---|---|
| `kind` | yes | `control`. |
| `id` | yes | Any non-empty string, unique per control. An id already answered on this listener is refused as a replay; a control without an id is refused. |
| `action` | yes | One of the desktop's published action ids. |
| `target` | per action | The target id the desktop published for that action. |

The desktop re-checks everything on its own side before anything runs: edition, published action, published target, the
signed record, its fingerprint, and the person's confirmation of the exact command the desktop resolved. `ok:true`
means it ran; `ok:false` carries the refusal sentence in `detail`. An allowed action is not a run action.

## 9. Version compatibility

- Protocol major must match: `1.0` today. A different major is refused before anything else.
- The desktop edition must carry the integration: `infinity`. `lite` and `max` are cut without it.
- The AI edition must carry the bridge: `max` or `infinity`.
- The record's `version` must equal the running desktop's version, and the desktop refuses a hello whose record names
  another one, naming both versions. Until this was enforced the version field was carried and reported and never
  compared, so a peer whose signed identity named any version at all was accepted as proved; the compatibility case
  "wrong version" measured it accepted before and refused after. The one place that version is written down is
  `com.dsx.core.AppVersion.VERSION`; the window, the installer, the record check and the audit tag all read it.
- The record's `edition` must equal the hello's edition.

## 10. What is never done

- No identity from a process name, a port owner, or the fact that a connection arrived on loopback.
- No action runs on the strength of the session token alone: the token must belong to a session this desktop proved in
  this process, with the key the pair line names, and that key must be the pinned one.
- No token in a log line. No key material in a refusal sentence.
- No retry with a different identity or edition after a refusal.
- No peer on any address but loopback.

## 11. What this contract does not yet cover

Stated so a stranger does not assume it is complete:

- There is no distributable RYXO AI package. The AI side of this document has never been implemented by the product;
  it has only been implemented by a reference peer written from this document (section 12).
- Voice: `speak` is specified and exercised, but no audio transport is defined here. The reply carries text only.
- No revocation channel: a pin is cleared by the person on the desktop, and the AI is told nothing.
- No multi-desktop pairing: one desktop, one AI app.

## 12. The reference peer

`tools/reference-peer/ReferencePeer.java` is a single file with no imports from the product. It implements this
document only: the pair answer, the ask and speak replies with the id echo, the hello and accept endpoints, and the
control line. It is compiled and driven by `tools/contract-tests.sh`, which runs the compatibility cases in
`app/src/main/java/com/dsx/tools/ContractCompatTest.java` against the real product code.

If the peer needs to change to make a case pass, the document is wrong or the product is; the peer is never adjusted to
match the product's behaviour silently.

**How the test-flag gate is proven.** The five properties that can name a record, a link code, the shared folder, the KDF stretch count or the working-directory record candidate are read only through `BuildFlags.testProperty`, and in a release build that method returns the fallback without ever calling `System.getProperty`. The property name strings do stay in the callers' constant pools even in a release jar, so "the string is absent from the jar" proves nothing; the method body does, and tools/release-gate-test.sh checks it against BuildFlags generated from build.sh with the flag false.

The supported way to start on a named desktop theme is the command-line argument `--desktop-theme=<key>`. The system property `-Ddsx.desktopTheme` and `-Ddsx.deskTheme` are developer switches read only in a test build: a theme a person chose must not be replaceable by an environment variable.

**ecosystem-code.txt is not a secret.** The link code identifies this product's ecosystem link and is mixed into the key
material the pair record is encrypted with. It ships inside every package that carries the link (as the
`/ecosystem-code.txt` resource, copied at build time from the file the packaging step names), and a copy sits in the
data root at `ecosystem-code.txt` with mode 0600. Because it travels in the package, treating it as a credential would
be theatre: anyone with the installer has it. What protects the pair record is the signed build record and the pinned
key, not the confidentiality of this value. It must not be described as a password, rotated as one, or kept out of the
repository as though its exposure were a breach; what matters is that every build of an edition carries the same one,
because two apps with different codes cannot read each other's records.

## Reconciled against the Phase 2 survey (11 December 2026)

The survey `ryxo-ai-vs-desktop-contract-2026-12-11-1de96531.md` describes this link as the code defined it. Each claim
below was checked against the code at the time of writing. Where the code won, the survey line is the one that is wrong;
where the code changed, the change is named; where neither side could settle it, it is in Unknown with what would.

| Survey claim | What the code says | Outcome |
| --- | --- | --- |
| `root_hash` is "only sent when the desktop was started with a stated root" | `AiLink.pairRequest` sends it always, and hashes `AppPaths.rootPath()` - the data root the pair record is written under - resolved to its real path | Survey line is stale. Code changed on 11 Dec (a1d12b6): it used to hash `portableRoot()` and send nothing on a default root, so a default desktop and a profile-dir AI could never be told apart |
| "The contract document the code cites does not exist" | This file exists, cites the same sections the code cites, and is a DRAFT | True when written; now wrong. This file is the document |
| One port carries two protocols: raw JSON lines and the HTTP hello/accept exchange, both on 47211 | `AiLink.PORT = 47211` (AiLink:29); `PeerHandshake` posts to `http://127.0.0.1:<port>/integration/v1/hello` on the same number (PeerHandshake:109) | Verified, and it is a fact an implementer must know, so it is stated in section 1 |
| `MAX_LINE` 8192 | `AiLink:33`, enforced on send at `AiLink:212-213` | Verified |
| The second trusted-key form (certificate fingerprint) is honoured only when `BuildFlags.TEST_BUILD` and `-Ddsx.trustedKeysFile` are both set | `PublisherKeys:52` guards the read on `harnessPresent()`, and `harnessPresent()` returns `BuildFlags.TEST_BUILD` (PublisherKeys:119-126) | Verified, and now covered by `tools/release-gate-test.sh` (command 93) |
| The desktop's linked-AI tier never runs because `EcosystemLink.peerFile("ryxo-ai")` reads `~/.local/share/ryxo-ai/link/ecosystem.link`, which the AI never writes | `EcosystemLink:88-98` reads exactly that path, and nothing in this repository writes it | Verified. This is a Phase 2 gap, not a defect here: the desktop half is waiting for a file the AI has to produce |
| `AiAction.publishedHere()` publishes nothing on Windows, so machine control is withheld there (R-02) | `AiAction:585` has a Windows branch, and the published set is computed per platform | UNKNOWN. No Windows machine here, and a claim about Windows measured on Linux would be a guess. Settling it needs one run on Windows reading `AiAction.publishedHere()` and the page's own line |

### Unknown, with what would settle each

- Whether the pin in `PublisherKeys.OFFICIAL` is the key the cutter signs with. Neither the key nor the certificate is in
  this repository. Settled by signing a throwaway record with the release key and checking `publisherTrusted` accepts it
  (the throwaway-key fixture delivered 11 Dec proves the refusal path, not the acceptance path).
- Whether the AI's edition vocabulary matches at runtime. `EditionMatrix` lowercases before comparing, and no test runs
  the pair across the two products. Settled by one pairing between a real AI build and this desktop.
- Whether anything already binds 47211 on a real install. Settled by one run on a machine with the AI installed,
  reading the bind failure rather than assuming it.
- The AI's Windows engine story. Not recorded in anything read here. Settled by the AI side's own inventory.
