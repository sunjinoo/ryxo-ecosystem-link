# Integration Manager: design

Status: design only. No code written, nothing in the tree but this document.

Scope: RYXO Desktop Infinity connects to RYXO AI Infinity. One connection, Desktop shows and manages it,
and either side can refuse.

## 1. The question this has to answer

When Desktop offers to integrate with RYXO AI, what makes it believe that the product on this machine is
genuinely RYXO AI Infinity, rather than a Lite build, a renamed copy, or a line in a file somebody edited?

The owner's constraint: a config flag a user can edit is not proof. So the answer cannot be a settings key,
a value in `editions.json`, a window title, or a string baked into a jar that anyone can repack.

The question is asked in exactly one place, at the handshake, behind one check: "does the other side prove
it is this product at this edition?" Everything below is how that check is answered today. If an entitlement
layer is ever wanted, it goes behind the same check and nothing else changes.

## 2. What exists to build on

These are real, in the tree today:

- `RyxoPackage` / `PackageSignature`: a signed manifest, Ed25519, verified against `PublisherKeys.trusted()`.
  The private key is the publisher's and is never on a user's machine. A package that fails verification is
  refused, not downgraded.
- `PublisherKeys`: one official public key, fingerprint `ceecfe14df63ea2c`. This is the root of trust we
  already have.
- `PackageService`: installing a signed package writes a record of what was installed, by publisher id.
- `AppPaths.root()`: `~/.config/ryxo`, owner-only permissions, already used to hold the package key.
- `Editions.bakedEdition()`: the edition a build runs as, read from `edition.txt` inside the jar.

## 3. Why the current edition marker is not proof

`edition.txt` and `editions.json` live inside the jar, and the jar is not signed. Anyone can unzip, edit,
re-zip. The build's edition is a convenience for the sidebar, not evidence. It stays that way and is never
used to decide the integration.

## 4. What proves the product and its edition: the signed build identity

Each product package is signed at packaging time with the publisher key, and carries a small identity record
inside it:

    build-identity.json   { format, product_id, edition, version, build_sha256, signed_at }
    build-identity.sig    Ed25519 over the exact bytes of build-identity.json, by the publisher key

- `build_sha256` is the hash of the jar the record belongs to. Verification is two checks, and both must
  pass: the signature verifies against `PublisherKeys.trusted()`, and the hash of the running jar matches
  `build_sha256`. The first stops a hand-written record; the second stops a record lifted out of another
  build and dropped into this one.
- `product_id` and `edition` are inside the signed bytes, so the Infinity record of one product cannot be
  pasted onto the other, and a Lite build cannot present Infinity's record.
- The installer verifies the record before it installs anything, and records what it verified, next to the
  signed package record `PackageService` already writes. The running product presents the same record at the
  handshake and the other side verifies it the same way, so neither side takes the other's word.
- There is no user identity, no machine binding, no serial and no expiry in it. It says what the build is,
  not who owns it. Nothing to issue, nothing to renew, nothing that can break for a user who has done
  nothing wrong.
- What it does not do: it does not stop an administrator on their own machine from patching binaries. The
  claim it supports is narrower and honest: a text edit cannot fake an edition, and one product's edition
  cannot be borrowed by the other.

If an entitlement is ever needed, it is one more check behind the same question: the handshake asks "prove
it", and the answer can grow from "signed build identity" to "signed build identity plus a signed
entitlement" without touching the channel, the handshake shape, the version rules or disconnect.

## 5. The local channel

- RYXO AI listens on `127.0.0.1` only, on a port the operating system assigns. Non-loopback source addresses
  are rejected before any parsing.
- It writes `integration/ai-session.json` under its app-data with owner-only permissions: port, a 128-bit
  random session token, its protocol version, its process id. Deleted when it exits. A stale file whose port
  does not answer is treated as "not running", not as an error to shout about.
- Desktop reads that file as the same OS user. That is what authenticates the channel: file permissions, not
  a password. Stated plainly because it is the weakest link in the design and should not be dressed up.
- Peer pinning: RYXO AI generates a key pair at install time and keeps the private half owner-only. On the
  first successful connection Desktop stores the public half. Later connections must present the same key; a
  different key needs an explicit re-pair, with both products named in the prompt. Pinning gives continuity,
  not identity: anyone can generate a key pair, but not the same one twice.

## 6. Handshake

One exchange, JSON over loopback, both directions carrying the same evidence:

1. Desktop: `GET /integration/v1/hello` with the session token in a header and a nonce.
2. RYXO AI returns: protocol version, product id, product version, edition, its build identity record and
   signature, its capability list, its public key, the nonce echoed.
3. Desktop checks, in this order: token, loopback source, protocol major, pinned key, identity signature,
   jar hash against `build_sha256`, `product_id = ryxo-ai`, `edition = infinity`. All must pass. Anything that
   fails ends the attempt with the reason shown, and nothing is written.
4. Desktop answers `POST /integration/v1/accept` with its own build identity, its version and its public
   key. RYXO AI runs the same checks on Desktop. If it refuses, Desktop shows the refusal and stays
   unconnected.
5. Both sides write one line to their own log: connected, product versions, edition.

Neither side trusts a claim the other makes about itself without the signature and the hash behind it.

## 7. Version mismatch

- Protocol major differs: refuse. The message names both versions and says which side to update. No partial
  connection, no half-registered section.
- Protocol minor differs: connect, and disable only the features that need the newer minor. The Integration
  Manager lists them by name. No greyed-out buttons: a feature that cannot run is absent, not disabled.
- Product version below the minimum the other declares: connect if the protocol allows, and gate by
  capability name, so a new feature simply is not offered rather than failing when pressed.
- Edition is not Infinity on either side: refuse, and say which side and what it is. This is the one rule
  with no partial form.

## 8. What the Integration Manager shows

- Not connected (the default, and a complete state): one line saying Desktop works fully without it, and a
  button to look for RYXO AI.
- Connected: product name, edition, version, the build identity fingerprint, the pinned key fingerprint, what
  the connection enables, and Disconnect.
- Failed: the exact check that failed and what it means, never a generic "something went wrong".

## 9. Disconnect restores

Exactly the Phase 1 surface: the AI section is not registered at all. No page, no settings block, no
placeholder, no disabled button. Desktop behaves as a product that has never heard of RYXO AI.

Removed on disconnect: the pairing record, the session file Desktop wrote, the cached capability list, any
settings keys the integration created, and the log line that says it was removed.

Left alone: the RYXO AI installation and its files, its build identity, Desktop's own settings, themes and
profiles. Reconnecting re-runs the handshake and needs nothing reinstalled. Disconnect is therefore
reversible in both directions and costs the user nothing but the click.

## 10. What this needs from the owner

Nothing tonight. RYXO AI installs and runs with nothing asked of him; the edition matters only at the moment
of integration, and the manager says so plainly then.

Settled: no purchase flow, no account, no serial, no machine binding, no expiry. If he ever sells an edition,
that arrives as one more check behind the same handshake question.

## 11. What is built today, and what the rest of this document asks for

Sections 5 and 6 are the specification. This section says, without softening it, which part of that specification
the shipped build implements and which part it does not, because a reader who takes the whole document as a
description of the product would be wrong about one thing that matters.

**The channel that exists is a line protocol on loopback, not the HTTP handshake.** Desktop opens a TCP connection
to `127.0.0.1:47211` and writes one JSON line; the peer answers with one JSON line. There is no `GET
/integration/v1/hello`, no `POST /integration/v1/accept`, no `ai-session.json` written by the peer, and no nonce
echo. The line protocol is desktop-internal: it is the shape this product's own two halves speak to each other, it
is not published as a contract for anything else to implement, and nothing in it is a security boundary by itself.

**There is no second trusting path, and the build does not pretend there is one.** The desktop verifies the peer's
signed build identity, its edition and its fingerprint against the record it holds, and it refuses an inbound line
whose record does not check out, whose edition does not match, whose version is not this build's, or whose session
token is not the one this desktop minted. What it cannot do today is prove *which process on this machine* is
answering: a local process that binds 47211 before RYXO AI does can answer the pair line and claim a state.

**What that does and does not cost.** Such a process gains no power of its own. It cannot make the desktop run
anything the person did not press, it cannot read the desktop's data, and it receives only the pair line the
desktop would have sent to RYXO AI anyway: edition, signed record, version, session token and the inbound port.
What it can do is lie about the peer's state, so the page can say "Full integration" when the thing on the other
end is not RYXO AI. That is a false claim about the other side, not a grant of authority.

**What closes it.** The hello/accept exchange in sections 5 and 6, with the pinned peer key and the signed identity
checked in the order given there. Until that exists, the pinning rules in section 5 are unenforced on this side and
this document does not claim otherwise. The interim state is deliberately a single trusting path: one line protocol,
one set of checks on it, and no second channel that would be easier to talk to.
