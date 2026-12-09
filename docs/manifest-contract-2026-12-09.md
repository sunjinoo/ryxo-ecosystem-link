# Component manifest contract, shared by the site and the installers

One file, one shape, both products. RYXO Desktop and RYXO AI emit the same format so the website can render a
download page from measured bytes and the installers can verify what they fetched. Nothing in it is typed by hand:
every byte count and every hash is computed from the file on disk by `tools/build-manifest.py`.

## Document

```json
{
  "schema": "ryxo.components/1",
  "product": "desktop",
  "version": "1.0.0",
  "generated": "2026-12-09T00:35:00+02:00",
  "source_commit": "<git sha of the source the files were built from>",
  "components": [ <record>, ... ]
}
```

## Record

| field | type | required | meaning |
|---|---|---|---|
| `id` | string | yes | stable identifier, `product.component`, never reused or renamed: `desktop.core`, `desktop.themes`, `ai.models.voice-eg` |
| `name` | string | yes | display name, in English; the site localises it, the id never changes |
| `description` | string | yes | one sentence, what the component does. Not marketing copy |
| `licence` | string | yes | SPDX identifier where one exists (`Apache-2.0`, `MIT`, `OFL-1.1`, `LicenseRef-Proprietary`), else `NOASSERTION` with the reason in `licence_note` |
| `licence_note` | string | no | the terms in plain words, and why redistribution is or is not allowed |
| `attribution` | string | no | the exact attribution text the licence requires to travel with the files. Empty when the licence asks for none |
| `packed_bytes` | integer | yes | the size of the downloadable file, measured |
| `unpacked_bytes` | integer | yes | the size after installation, measured, not estimated |
| `sha256` | string | yes | lowercase hex of the file the URL serves |
| `editions` | array of string | yes | which editions include it: any of `lite`, `max`, `infinity` |
| `url` | string | yes | where the file is served from; a relative path is resolved against the manifest's own location |
| `available` | boolean | yes | false while the file is not installable yet, with `availability_note` saying why |
| `availability_note` | string | no | required when `available` is false |
| `kind` | string | yes | `installer`, `runtime`, `asset`, `model`, `sample`, `documentation` |
| `platform` | string | yes | `linux`, `windows`, `macos`, `any` |
| `requires` | array of string | no | component ids that must be installed first |
| `optional` | boolean | yes | true when a complete package may skip it |

A record missing a required field, a record whose `sha256` does not match the file, and a record whose
`unpacked_bytes` is smaller than `packed_bytes` for a `kind` that cannot expand (an installer) are all rejected by
`tools/manifest-check.py`, which the build runs.

## Rules

1. Sizes and hashes are measured. A number typed into a page or a document goes stale; a number the build writes cannot.
2. `available: false` is how an unfinished component appears. It is never silently omitted, because the site has to be
   able to say "not yet" rather than pretend the component does not exist.
3. `editions` is the boundary: a component in no edition is an error, and a complete package contains only the
   components whose `editions` include the chosen one.
4. `attribution` travels with the download, not only with the manifest.
5. Nothing is published until the owner approves. The manifest can be generated and verified locally before that.
