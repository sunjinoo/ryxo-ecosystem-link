# Ecosystem link: the reference implementation

Copy this, do not invent it. Contract section 14 is the specification; this page is the shortest path to a build that
links with the others. The reference class is `app/src/main/java/com/dsx/integration/EcosystemLink.java` in the
Desktop repository, and it is attached with this page.

## 0. Where the code comes from

The canonical copy is the private repository https://github.com/sunjinoo/ryxo-ecosystem-link, file
`ecosystem-code.txt`. Take the value from there; do not invent one and never commit a different one.

## 1. Carry the code

The code is 32 random bytes, base64, the same in every app that carries it. It is provisioned, never generated per
install and never typed by a person. Two places are read, in this order:

1. `<settings folder>/ecosystem-code.txt`, mode 0600, one base64 line. The installer writes it.
2. `/ecosystem-code.txt` inside the jar, when a build chooses to ship it.

No code, no file written, no peer read, nothing shown. That is the default state for Lite and for any Max build that
does not carry the capability.

## 2. The file, in your app's own settings folder

| App | Path |
|---|---|
| Desktop | `${XDG_CONFIG_HOME:-$HOME/.config}/ryxo/link/ecosystem.link` |
| AI | `${XDG_DATA_HOME:-$HOME/.local/share}/ryxo-ai/link/ecosystem.link` |
| Player | `${XDG_DATA_HOME:-$HOME/.local/share}/ryxo-player/link/ecosystem.link` |

Write your own. Read the others'. Never write into another app's folder.

## 3. The exact bytes

One line of UTF-8 JSON, and these values are not negotiable:

```
{"v":2,"app":"<your app name>","edition":"<your edition>","alg":"AES-256-GCM","kdf":"PBKDF2-HMAC-SHA256","iters":200000,"salt":"<b64 16>","nonce":"<b64 12>","ct":"<b64>"}
```

- Key: PBKDF2-HMAC-SHA256 over the code bytes, 200000 iterations, 256-bit output. The password is the code bytes
  themselves, with no character set between them: the HMAC loop runs over the bytes, so there is no char encoding to
  reproduce. The PBKDF2 salt is the file's 16-byte `salt` followed by the UTF-8 bytes of `ryxo-link-v1:` + **the app
  name in the file you are reading**, never your own, and the block index follows as four big-endian bytes (`0x00000001`,
  one block). A peer in another language implements exactly this: `U1 = HMAC-SHA256(code, salt||info||00000001)`, then
  `Ui = HMAC-SHA256(code, U(i-1))` for `iters-1` more rounds, and the key is the XOR of all of them. This is the one place a linking bug hides: derive with your own name and no two different apps
  can ever link, while a test that pairs an app with itself still passes. The app name and the edition are the
  writer's, read from the header, and the edition is not a gate: any two apps carrying the code link, whatever
  their editions.
- `iters` is read from the file, so a file written with a different count still opens. A reader that finds no
  `iters` and `v` 1 is reading a file from before this format: it opens that one with HKDF-SHA256 exactly as
  section 3 read before this change (IKM = the code bytes, salt = the file's `salt`, info = `ryxo-link-v1:` + the
  app name), and it writes every new file as `v` 2. An install that upgrades must keep reading `v` 1, or the peers
  it was already linked to disappear.
- The pair record is written in the v1 envelope and under the v1 construction on purpose. It is the file an older
  build deletes when it cannot open it, so a v2 pair record would cost the pairing the first time an older build ran
  alone. The work factor covers the entry files, which are the files that carry the code inside them.
- The reason for the stretch: with one HKDF pass, one entry file was an offline oracle at one tag check per guess.
  At 200000 iterations a guess costs a real derivation instead of a hash, so a short code is a slow attack rather
  than a free one. It does not make a short code safe, which is why the code itself has a floor: a build refuses to
  bake a code shorter than 16 bytes, and a build that finds a shorter one links as before and reports it.
- Cipher: AES-256-GCM, 128-bit tag, the file's `nonce`.
- Associated data: `v|app|edition` with the values from the envelope, ASCII, pipes between.
- Payload before encryption: `{"code":"<b64 32>","written_at":"<ISO-8601 offset date time>"}`.

An app without the code cannot open the file, cannot learn the code from it and cannot forge one, because the key is
derived from the code. That is the whole security property, and it is a membership property: a linked peer never
raises a pair's state and never grants control.

## 4. Behaviour

- Write at start and when the Link view opens. Read the peers at the same moments.
- Linked means: the file exists, `v` is 1 or 2, `app` is a known app, and the AEAD check passes.
- Codes differ: the tag fails. Treat as no peer, one log line, leave the file alone, show nothing to the person.
- Missing file: no peer, no message. Absence is the default state.
- Never print the code, never show it, never log it.

## 5. The shared link directory

Both apps also use `${XDG_DATA_HOME:-$HOME/.local/share}/ryxo-ecosystem/`, mode 0700: `link/<app>.link` for each app's
own entry (write only your own), `pair.json` for the pair record once both entries decrypt under the same code, and
`shared/` for what belongs to the pair. Contract section 14 has the details. Same rule as everywhere else: this
directory is membership, not authority.

## 6. The test to copy

Sixteen checks, and they are the ones that matter, including the cross-app pair that proves the thing itself - an
entry written by one app opening in another, and the same entries answering "the codes do not match" under a different
code: a build with the code writes its file; the file is one line; the
code is not readable in it; the same code links; a different code gives "the codes do not match"; a tampered file is
not a peer; a missing file is not a peer and not an error; a build with no code writes nothing and sees nothing.
`com.dsx.tools.EcosystemLinkTest` in the Desktop repository is that test, and it runs in the suite.
