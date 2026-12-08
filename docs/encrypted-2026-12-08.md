# Encrypted application files and the launcher handshake — what landed

- `pkg/LaunchHandshake.java` — the chain a package goes through before anything in it is used, with each step recorded:
  the trusted publisher keys this build carries, the signature over the manifest, decryption of the payload with this
  installation's key, every component's size and hash against the manifest, and the version and platform the package
  targets. The first failing step is the refusal and its own words are what the user sees. A build with no trusted
  publisher key refuses before opening anything, and says exactly that.
- `pkg/PackageService.java` — every install now goes through the handshake and installs the package the handshake
  verified, rather than opening the file a second time. A refusal becomes a `PackageException` with the same reason.
- `tools/LaunchHandshakeTest.java` — 19 checks against a real package written by `RyxoPackage.write` with a real Ed25519
  publisher key: the package passes with its own key, the id and component count come back, every step is marked passed,
  no trusted key refuses with the reason and opens nothing, a stranger's key is refused, a package that declares
  platform `any` installs on another platform, bytes flipped in the middle of the sealed payload are refused, and a
  missing file is refused rather than thrown. ALL PASS.

Note on what the tamper check proves: the payload is AES-256-GCM, so a byte changed anywhere inside it fails the tag and
is refused before any component is read. Bytes changed in the zip's own structure that still parse are not caught by the
tag, but the content that matters is the payload, and each component is checked against the manifest's size and hash.

Where the next piece starts (not done):

1. The installer's preview list (`InstallerWindow.prepare`) still opens packages with `RyxoPackage.open` directly rather
   than through the handshake, so the preview cannot show the chain. Wiring it is small and is the next step.
2. Nothing in the interface shows the handshake steps yet; the data for it is in `Result.steps`.
