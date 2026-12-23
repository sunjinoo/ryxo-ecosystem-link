# Release signing key: where it lives, who may use it, and how a build finds it

Written 11 December 2026. This page is the lifecycle for the key that signs `build-record.json` inside every RYXO
Desktop package. The record is the build's identity at the handshake: the AI side reads it, verifies the signature,
and compares the identity's fingerprint with the one compiled into its own build. A package whose record does not
verify, or whose identity is not the pinned one, is a package that cannot pair.

## What is compiled in, and what is not

Only public material goes into the build:

- `app/src/main/java/com/dsx/pkg/PublisherKeys.java`, `OFFICIAL`, holds the publisher public key as X.509
  SubjectPublicKeyInfo, base64.
- The same file, `OFFICIAL_CERT_FINGERPRINTS`, holds the SHA-256 fingerprints of the certificates this build trusts,
  as build-time constants. The packaging step refuses to produce a package unless the record it just signed carries
  an identity whose fingerprint is in that list.

State on 11 December 2026: the Ed25519 release key exists (below) and `OFFICIAL_CERT_FINGERPRINTS` is still empty,
so the cut refuses every Max and Infinity package. That is the intended failure and it was measured: at 57e309b the
Infinity cut signed its record and then stopped with `refusing to cut infinity: PublisherKeys.java pins no publisher
certificate fingerprint`, exit 1, no ZIP written.

The cut never writes `PublisherKeys.java`. It reads the pin out of the source and refuses when the record it just
produced does not match it, so the shipped source and the shipped artifact always agree and a release note never has
to explain a difference between them.

Filling it is one line, by the publisher or whoever owns the app code, with the Ed25519 fingerprint below. With a
certificate-carrying record there are two equivalent anchors, and only one is needed: the certificate's SHA-256 in
`OFFICIAL_CERT_FINGERPRINTS`, or the same key's SubjectPublicKeyInfo base64 in `OFFICIAL`, which
`PeerHandshake.publisherTrusted` compares through `PublisherKeys.trustsKey` because a certificate's public key
encoding is exactly that value. The array exists for the certificate form; if the publisher prefers one anchor, the
key goes in `OFFICIAL` and the array can be deleted.

The private key never goes into the build, the repository, a package, a log, a message or a chat. Nothing in the
source tree can sign anything; a checkout alone cannot produce a valid record.

## Where the private key lives

Two copies, both private, neither in the repository:

1. The publisher's Drive, in the existing private folder `مفاتيح توقيع التطبيقات - App signing keys`, subfolder
   `RYXO Desktop release signing key`. That folder's only permission is the owner. This is the durable copy, the one
   that survives a machine, a container or a build agent.
2. The machine that cuts the release, at `$HOME/.ryxo-release/desktop-release-ed25519.key`, mode 0600, with the
   matching self-signed certificate at `$HOME/.ryxo-release/desktop-release-ed25519.der` and the bare
   SubjectPublicKeyInfo at `$HOME/.ryxo-release/desktop-release-ed25519.pub.der`. This is the working copy the cut
   reads. The RSA fallback pair sits beside them as `desktop-release.key` and `desktop-release.der`.

The vault was tried first and cannot hold it: a vault login's password field takes at most 128 characters, and even
the certificate alone is 1520 characters of base64. Splitting a signing key across nineteen vault entries would be a
worse risk than a private Drive folder, so the key does not live in the vault.

## Who may sign

Only the publisher, or an agent acting on the publisher's explicit instruction for a named cut. A build machine holds
the key only while a release is being cut. Signing a package that will be published is the publisher's decision; a
build agent does not publish on its own.

## How a build finds it

`packaging/build-windows-edition.sh` reads, in this order:

- `RYXO_RELEASE_KEY` and `RYXO_RELEASE_CERT` when set, otherwise
- `$HOME/.ryxo-release/desktop-release-ed25519.key` and `$HOME/.ryxo-release/desktop-release-ed25519.der`.

If either is missing the cut stops with `refusing to cut <edition>: no release key or certificate ...`. It does not
fall back to a generated key, and it never signs with a key it made up. `tools/make-build-record.sh <jar> <edition>
<version> <commit> [key] [cert]` is the only thing that signs, and it signs the jar that actually ships.

After signing, the cut reads the pinned fingerprints out of `PublisherKeys.java` and compares them with the
fingerprint of the record it just produced. No pinned fingerprint, or a different one, stops the cut. A package with
a broken chain cannot be produced, whatever the key file says.

## Backup and recovery

- The Drive copy is the backup. It is the copy to restore from after a lost machine.
- The certificate and its fingerprint belong in this page, in `PublisherKeys.java`, and in the release record. They
  are public and are meant to be copied around.
- Losing the private key means the next build cannot present the identity the app pins. Recovery is not silent:
  a new key means a new fingerprint, a new `PublisherKeys.java` constant, a new release, and a note to the user that
  the old packages cannot pair any more. That is a decision for the publisher, not a build step.
- The certificate is valid to 2036-12-07. Renewing it means the same: a new fingerprint compiled in, and a release.

## The rules that do not bend

1. The private key never enters a package, a repository, a log, a chat or a message. If a cut would print it, the
   cut is wrong.
2. The trusted key is never regenerated silently. A build that generates a key, or that signs with a key whose
   fingerprint is not compiled in, is a build that must fail instead.
3. The trust anchor is compiled in. It is not read from app settings, an environment variable, a remote config or a
   file at run time. The `-Ddsx.trustedKeysFile` escape hatch exists for test runs only and must stay unreachable in
   a shipped package.
4. One identity for the release line. Every edition of a release is signed by the same key, so a Lite package and an
   Infinity package from the same cut can be told apart from any other build and trusted together.

## The shipping identity: Ed25519, second key, from 2.5.4

Generated 23 December 2026 on the machine that cuts the release, after the first key below was destroyed on the
publisher's instruction. This is the identity 2.5.4 and every later cut presents:

- key `desktop-release-ed25519.key`, PKCS#8, Ed25519, mode 0600
- self-signed certificate `desktop-release-ed25519.der`, subject `O=RYXO, OU=Release Signing, CN=RYXO Desktop
  Ed25519`, valid 2026-12-23 to 2036-12-20, DER 425 bytes
- SubjectPublicKeyInfo `desktop-release-ed25519.pub.der`, DER 44 bytes,
  base64 `MCowBQYDK2VwAyEA/RwhQjeFb4ly5aj47EhEjZVMTcO47LLULCiJuTRj8fY=`
- fingerprint of the certificate, which is what the record carries: `e8d42c369ce83b14156a9649644afbac50bdacdd337e1e2157b8b96fd71aca68`
- fingerprint of the bare key, which is the `OFFICIAL` form in `PublisherKeys.java`:
  `d065e95e3e648bc941e94c3a78c48c2adba4e6b8d529998be1b55d7a6003bc8d`

The signature scheme, the pin check at the cut and the reading side are unchanged from the section below. What
changed is the identity, and with it one consequence that has to be said plainly: a build that carries only this
key does not treat a record signed by the first key as published. Packages cut before 2.5.4 keep the old identity
and keep working, but they cannot pair with a 2.5.4 desktop, and an AI build pinned to the old key cannot accept a
2.5.4 desktop until it is cut with this one. That is the cost the lifecycle below names for a lost key; it is not
silent, and the old fingerprint stays in this page so the two lines can be told apart.

## The first identity: Ed25519, 11 December 2026, retired 23 December 2026

Generated 11 December 2026, once, on the machine that cuts the release. It signed 2.5.3 and every cut before it.
Its private half was destroyed on 23 December 2026 on the publisher's instruction, after the 2.5.3 cut, so it can
sign nothing further; the values stay here because the 2.5.3 packages still carry them.

- key `desktop-release-ed25519.key`, PKCS#8, Ed25519, mode 0600
- self-signed certificate `desktop-release-ed25519.der`, subject `O=RYXO, OU=Release Signing, CN=RYXO Desktop
  Ed25519`, valid 2026-12-10 to 2036-12-07, DER 425 bytes
- SubjectPublicKeyInfo `desktop-release-ed25519.pub.der`, DER 44 bytes,
  base64 `MCowBQYDK2VwAyEApPgf7jZENJlCpmuqFJrYRq5CtBP1TvlILrgClWBqBXM=`
- fingerprint of the certificate, which is what the record carries and what is pinned:
  `a9e3e0ba8896c76779a1b194fc4e54fd6f033a300c3dd9f2ed486f3b668a0a2b`
- fingerprint of the bare key, for the `OFFICIAL` form:
  `ae85471a2fde400bb5f5120ca7fbc09f9e58f15082ede0a27259a17421758247`

The record carries the certificate, so the pinned value is the certificate's SHA-256. Ed25519 signs the message
itself: `tools/make-build-record.sh` signs with `openssl pkeyutl -sign -rawin` for an Ed25519 key and with
`openssl dgst -sha256 -sign` for the RSA fallback, and the reading side picks the algorithm from the key the same
way (`BuildRecord.signatureAlgorithm`). A record signed by an Ed25519 key and checked with SHA256withRSA, or the
reverse, verifies as nothing.

Measured on the real jar at 57e309b: a record signed with this key gives `BuildRecord.of verified=true`, edition
infinity, commit 57e309b, fingerprint `a9e3e0ba...`; and `PeerHandshake.publisherTrusted` returns true once the pin
is in the source and false while it is empty.

## The other release identity: RYXO AI signs its own packages

RYXO AI is a separate product in a separate repository (`sunjinoo/ryxo-ai`), and it does not use the Ed25519 key on
this page. It has its own signing identity, and the two are deliberately unrelated:

- `packaging/sign-release.sh` in that repository uses `$HOME/ryxo-release-keys/ryxo-release.key` and
  `ryxo-release.crt`, and creates them on first run if they are not there: RSA 3072, self-signed, 3650 days,
  subject `CN=RYXO AI release (self-signed, internal verification only), O=RYXO AI`.
- Each archive gets a detached signature beside it (`openssl dgst -sha256 -sign`), written as `<archive>.sig` and
  verified against that self-signed certificate as it is written. The same run writes `SHA256SUMS` and a
  `-components.sha256` list measured from the unpacked bytes.
- The key never enters the repository, the packages or a message. The certificate is public and is the thing a
  stranger needs to check a `.sig`; it is not published on the release today, so a downloader cannot verify a
  signature without being given the certificate separately. That is a gap to close, not a property of the key.

What this identity is not: it is not the Ed25519 release key, and the desktop does not check it. A desktop package
is verified through `manifest.sig` inside the `.ryxopkg` (`RyxoPackage.ENTRY_SIGNATURE`); nothing in the desktop reads
a `.sig` beside an AI archive. The AI packages carry no `build-record.json` and no `build-identity.json` either
(measured on `ryxo-ai-lite-windows-x64.zip`, 39,180,122 bytes: `ryxo-ai.bat`, `edition.json`, `edition.txt`,
`runtime/`, `ryxo-ai.jar`, `lib/*.jar`), so no AI artifact presents an identity signed by the key on this page.

Consequence, stated plainly because it was assumed otherwise once: rotating the desktop key (2.5.4, above) changes
nothing about AI packages, and an AI cut is not needed for a desktop build to pair with it. If the AI ever ships a
signed build identity, that is a new decision with its own pin, and it belongs in this page beside the two above.

## Lite carries no record, and needs no key

Lite ships without `build-record.json`: its jar has no `BuildRecord` class, so nothing in a Lite install could read
one and a record there would be an unchecked file. The cut therefore does not ask for a key when the edition is
lite, and it refuses a Lite tree that has a record in it. Max and Infinity carry the record and cannot be cut
without the key.

## The RSA pair that is not the shipping identity

An RSA 3072 pair was generated on 11 December 2026 before the publisher settled on Ed25519. It is kept as a
documented fallback, and it is not the shipping identity:

- certificate subject `O=RYXO, OU=Release Signing, CN=RYXO Desktop`, valid 2026-12-10 to 2036-12-07
- SHA-256 fingerprint `b8a12eb06f8ef6ca3e29325cd9b34adf16f2e1d70855a039580519514b62d864`
- stored beside the Ed25519 pair in the same Drive subfolder, and at `$HOME/.ryxo-release/` as the working copy

It must not be compiled into the build while the shipping identity is Ed25519. If it is ever promoted, that is a
publisher decision and it goes into `PublisherKeys.java` with the same fingerprint check on the cut.
