# Integration Manager: design

Status: design only. No code written, nothing in the tree but this document.

Scope: RYXO Desktop Infinity connects to RYXO AI Infinity. One connection, one direction of control
(Desktop shows and manages it), both sides able to refuse.

## 1. The question this has to answer

When Desktop offers to integrate with RYXO AI, what makes it believe that the product on this machine is
genuinely RYXO AI Infinity, rather than a Lite build, a renamed copy, or a line in a file somebody edited?

The owner's constraint: a config flag a user can edit is not proof. So the answer cannot be a settings key,
a value in `editions.json`, a window title, or a string baked into a jar that anyone can repack.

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
used to decide entitlement.

## 4. The entitlement record

A small signed record, in the same cryptographic family as packages, so no new key infrastructure is needed.

    entitlement.json   { format, product_id, edition, issued_to, issued_at, expires_at, machine, serial }
    entitlement.sig    Ed25519 over the exact bytes of entitlement.json, by the publisher key

Rules:

- Desktop verifies the signature against `PublisherKeys.trusted()`, then checks `product_id = ryxo-ai`,
  `edition = infinity`, and the expiry. Any failure is a refusal with the reason named.
- `product_id` is inside the signed bytes, so an Infinity entitlement for one product cannot be pasted onto
  the other. The two records are separate.
- It is written by the installer of the product it belongs to, into that product's own directory and its
  app-data, and read by the other side. It is never written into Desktop by RYXO AI or the reverse.
- It lives on disk, so it can be copied between machines unless `machine` is filled. Whether to bind it is a
  decision for the owner (section 9).
- What it does not do: it does not stop an administrator on their own machine from patching binaries. The
  claim it supports is narrower and honest: a text edit cannot fake an edition, and an edition cannot be
  borrowed across products.

Corroboration, not proof: the signed package record `PackageService` already writes tells Desktop the
product was installed from a signed package, and which publisher. It is shown next to the entitlement.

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
2. RYXO AI returns: protocol version, `product_id`, product version, edition, its entitlement bytes and
   signature, its capability list, its public key, the nonce echoed.
3. Desktop checks, in this order: token, loopback source, protocol major, pinned key, entitlement signature,
   `product_id`, `edition = infinity`, expiry. All must pass. Anything that fails ends the attempt with the
   reason shown, and nothing is written.
4. Desktop answers `POST /integration/v1/accept` with its own entitlement, its version and its public key.
   RYXO AI runs the same checks on Desktop. If it refuses, Desktop shows the refusal and stays unconnected.
5. Both sides write one line to their own log: connected, product versions, licence serial.

Neither side trusts a claim the other makes about itself without the signature behind it.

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
- Connected: product name, edition, version, licence serial, issued to, expiry, the pinned key fingerprint,
  what the connection enables, and Disconnect.
- Failed: the exact check that failed and what it means, never a generic "something went wrong".

## 9. Disconnect restores

Exactly the Phase 1 surface: the AI section is not registered at all. No page, no settings block, no
placeholder, no disabled button. Desktop behaves as a product that has never heard of RYXO AI.

Removed on disconnect: the pairing record, the session file Desktop wrote, the cached capability list, any
settings keys the integration created, and the log line that says it was removed.

Left alone: the RYXO AI installation and its files, its entitlement, Desktop's own settings, themes and
profiles. Reconnecting re-runs the handshake and needs nothing reinstalled. Disconnect is therefore
reversible in both directions and costs the user nothing but the click.

## 10. Decisions this design needs from the owner

1. Where does an entitlement come from: a purchase flow, a manually issued file, or an account service? The
   design works with any of them, but the issue path decides who writes the file.
2. Machine binding: bind it (copies do not travel, re-issue needed when hardware changes) or leave it open?
3. Expiry: perpetual, or annual with a renewal date shown in the manager?
4. Does the AI product's installer require the entitlement to install at all, or only to integrate? The
   second is easier to explain and harder to abuse.
