#!/usr/bin/env python3
"""Writes docs/INFINITY-SIZE-PROPOSAL.md from the .20 packages on disk. No package, asset or file is produced."""
import zipfile, hashlib, collections, os

D = '/downloads/v20/'
E = ('lite', 'max', 'infinity')
Z = {e: zipfile.ZipFile(D + 'ryxo-2.0.0-%s.20-windows-x64.zip' % e) for e in E}
F = {}
for e in E:
    F[e] = {i.filename: (i.file_size, i.compress_size) for i in Z[e].infolist() if not i.filename.endswith('/')}

def raw(e): return sum(v[0] for v in F[e].values())
def zz(e): return os.path.getsize(D + 'ryxo-2.0.0-%s.20-windows-x64.zip' % e)
def member(e): return sum(v[1] for v in F[e].values())
def n(x): return format(x, ',')

def group(e):
    g = collections.Counter(); gc = collections.Counter(); gn = collections.Counter()
    for p, (s, c) in F[e].items():
        t = p.split('/')[0]
        g[t] += s; gc[t] += c; gn[t] += 1
    return g, gc, gn

shared = set(F['lite']) & set(F['max']) & set(F['infinity'])
video = set(F['max']) - set(F['lite'])
assert video == set(F['infinity']) - set(F['lite'])
video_bytes = sum(F['max'][p][0] for p in video)

gl, gcl, gnl = group('lite'); gm, gcm, gnm = group('max'); gi, gci, gni = group('infinity')
jar = {e: F[e]['lib/ryxo.jar'][0] for e in E}

assets_detail = collections.Counter(); assets_files = collections.Counter()
for p, (s, c) in F['infinity'].items():
    if not p.startswith('assets/'): continue
    parts = p.split('/')
    key = '/'.join(parts[:2]) if parts[1] not in ('wallpapers',) else '/'.join(parts[:3])
    assets_detail[key] += s; assets_files[key] += 1

top = sorted(((v[0], k) for k, v in F['infinity'].items()), reverse=True)[:12]

APPENDIX = ['| File | Bytes |', '|---|---:|']
for p in sorted(shared):
    APPENDIX.append('| `%s` | %s |' % (p, n(F['infinity'][p][0])))
for p in sorted(video):
    APPENDIX.append('| `%s` | %s |' % (p, n(F['max'][p][0])))

ENGINE = 522_186_592
CLIP = 15_000_000
POSTER = 29_000
CLIPS = 14
CAP_AVG = (178_929 + 324_528 + 137_337) / 3
CAPTURES = 20 * 7
CAPTURES_NEW = 17 * 7
DOCS = 2_996_211
SAMPLES = 500_000
CUR = zz('infinity')

doc = f"""# Infinity package size: what is in the three packages, why they are close, and what reaching 800 MB would take

Proposal only. Nothing here has been built, generated, downloaded or packaged. Every number is measured on the three
published `.20` packages, downloaded back from the release, except where a line says ESTIMATE, which names what would
make it exact. Written on 9 December 2026, against commit c28b607.

The ask is 800,000,000 bytes for the Infinity package. The numbers below are package bytes, the same measure the sizes
table in `docs/INSTALLER.md` uses, so they compare directly with the target.

## 1. The three packages as they stand

| Edition | Files | Bytes of content | Package bytes | SHA-256 |
|---|---:|---:|---:|---|
| Lite | {len(F['lite'])} | {n(raw('lite'))} | {n(zz('lite'))} | `90fd1ec2cbbd99ed9eac7a712013ea9712364d406e66208fc9d81748ffac419d` |
| Max | {len(F['max'])} | {n(raw('max'))} | {n(zz('max'))} | `282f8eb5134a3b3337f295e49052155558ea8a30c419d03ee624fb0bc943e331` |
| Infinity | {len(F['infinity'])} | {n(raw('infinity'))} | {n(zz('infinity'))} | `9b1a041318c52dc06bf155fa7197def6cc33533a064ed431dd56b5e6437fa657` |

Infinity is {n(800_000_000 - CUR)} bytes short of 800,000,000.

## 2. What each package is made of

Every file is in the appendix. Grouped by top-level folder, Infinity is:

| Folder | Files | Bytes of content | Bytes after compression |
|---|---:|---:|---:|
"""
for k in sorted(gi, key=lambda x: -gi[x]):
    doc += '| `%s` | %d | %s | %s |\n' % (k, gni[k], n(gi[k]), n(gci[k]))
doc += '\nThe compressed column adds up to %s bytes; the package file itself is %s bytes, and the difference of %s bytes is the zip index the format writes for its own members. The package size is the number to compare with the target.\n' % (n(member('infinity')), n(zz('infinity')), n(zz('infinity') - member('infinity')))

doc += f"""
The assets, in the same detail, from the Infinity package:

| Folder | Files | Bytes |
|---|---:|---:|
"""
for k in sorted(assets_detail, key=lambda x: -assets_detail[x]):
    doc += '| `%s` | %d | %s |\n' % (k, assets_files[k], n(assets_detail[k]))

doc += f"""
The twelve largest single files in the package, which is where the size actually is:

| Bytes | File |
|---:|---|
"""
for s, p in top:
    doc += '| %s | `%s` |\n' % (n(s), p)

doc += f"""
## 3. Shared, unique, excluded

| Set | Files | Bytes |
|---|---:|---:|
| Shared by all three editions | {len(shared)} | {n(sum(F['infinity'][p][0] for p in shared))} |
| Only in Max and Infinity (absent from Lite) | {len(video)} | {n(video_bytes)} |
| Only in Infinity | 0 | 0 |

There is nothing in Lite that is not in the other two, and nothing in Infinity that is not in Max. The only file-level
difference between Max and Infinity is the jar itself: {n(jar['max'])} bytes in Max against {n(jar['infinity'])} in
Infinity, a difference of {n(jar['infinity'] - jar['max'])} bytes, because the edition stamp and the classes each
edition keeps are baked into it.

What Lite excludes, and why it costs {n(video_bytes)} bytes: the three animated wallpaper clips and their three posters.
What Lite excludes that costs nothing in bytes: the pages whose classes are cut out of the jar, which is why Lite and
Infinity have the same file count and differ by {n(jar['infinity'] - jar['lite'])} bytes of jar.

## 4. Why the three editions land within 18 MB of each other

Because the package is mostly not content. In Infinity, {n(gi['runtime'])} bytes of the runtime and {n(gi['lib'])} bytes
of jars are {n(gi['runtime'] + gi['lib'])} bytes, {(gi['runtime'] + gi['lib']) * 100 / raw('infinity'):.0f}% of the
{n(raw('infinity'))} bytes of content, and every byte of that is identical in all three editions. Three packages of one
Java application share the runtime and the dependency jars; they do not each carry a copy of the application's worth of
content, because the content is 73 MB and the machine that runs it is 113 MB.

| Component | Lite | Max | Infinity | Same in all three? |
|---|---:|---:|---:|---|
| `runtime/` (the Java runtime image, 180 files) | {n(gl['runtime'])} | {n(gm['runtime'])} | {n(gi['runtime'])} | yes, byte for byte |
| `lib/` (the jar and nine dependency jars) | {n(gl['lib'])} | {n(gm['lib'])} | {n(gi['lib'])} | only `ryxo.jar` differs |
| `assets/` | {n(gl['assets'])} | {n(gm['assets'])} | {n(gi['assets'])} | Max and Infinity identical, Lite 21,678,823 bytes smaller |
| Everything else | {n(raw('lite') - gl['runtime'] - gl['lib'] - gl['assets'])} | {n(raw('max') - gm['runtime'] - gm['lib'] - gm['assets'])} | {n(raw('infinity') - gi['runtime'] - gi['lib'] - gi['assets'])} | two small files differ by their stamp |

The single largest object in the package is `runtime/lib/modules` at {n(F['infinity']['runtime/lib/modules'][0])} bytes,
the Java runtime image itself; after it the application jar at {n(jar['infinity'])} bytes, the SQLite driver at
{n(F['infinity']['lib/sqlite-jdbc-3.46.1.3.jar'][0])} bytes, and the JVM library at
{n(F['infinity']['runtime/bin/server/jvm.dll'][0])} bytes. The three video clips together are {n(video_bytes)} bytes,
less than the SQLite driver and the JVM library put together.

So the honest answer to "why are they so similar": the delta between the editions is content, and content is a small
part of a package whose bulk is a runtime that cannot be split between them. Lite to Max is +{n(video_bytes)} bytes;
Max to Infinity is +{n(jar['infinity'] - jar['max'])} bytes.

## 5. Infinity-specific content and functionality that is missing

Measured against the code and the packages, not against the marketing:

- **The 4K video library is one third attempted and none of it complete.** Three 4K clips ship, 3,840 by 2,160, four
  seconds each. `assets/gen-videos.py` was written to produce fourteen, ten seconds each, from the project's own
  wallpapers. One was started: `assets/video-wallpapers-4k/wallpaper-motion-01.mp4`, {n(12_582_960)} bytes, which is
  unplayable (`ffprobe`: `moov atom not found`) and is not in any package. None of the fourteen exists: the one attempt
  is truncated, and the three clips that do ship are four seconds where the script asks for ten.
- **Skin preview captures.** The product ships 20 application skins. Three have a capture (`site/assets/`); 17 have
  none, and the catalogue wants seven views each, so 119 of 140 captures do not exist.
- **The AI engines are downloaded, not shipped.** `docs/AI-ENGINES.md` names three models with published sizes and
  hashes, and the Components page fetches one at run time. Infinity's AI surface therefore does not work offline on a
  fresh machine, which is the one thing the publisher's requirement says every edition must do.
- **Multi-monitor is implemented and unverified**, not missing. The Screens page ships in Infinity only.
- **Nothing else is missing.** Every theme, render, skin, sound, cursor and page the product shows is in the package,
  and the 4K wallpapers are already in all three editions (14 files, 7,680 by 4,320, {n(12_740_411)} bytes). Three
  repository folders are build inputs and are deliberately not packaged as files: `assets/library/library.json`
  (3,494,501 bytes, compiled into `skins/library.rsk` inside the jar), `assets/icons` (27 files, 345,843 bytes) and
  `assets/brand` (15 files, 108,781 bytes, the source of `ryxo.ico`).

## 6. Additions that fit the product, costed

Each one is content a buyer would use offline. None is filler, none duplicates a file already in the package, and none
is empty.

### 6.1 The small AI engine, shipped inside Infinity (522,186,592 bytes, exact)

`Qwen/Qwen2.5-0.5B-Instruct-GGUF`, file `qwen2.5-0.5b-instruct-q5_k_m.gguf`, 522,186,592 bytes, SHA-256
`041474553fcabfc2a2d67903f9d2c2e50bd92528e670da4f33b5d0ce6e59fd55`, Apache-2.0, read from the Hub's own metadata on
8 December and recorded in `docs/AI-ENGINES.md`. One file. Quantised weights barely compress, so the package grows by
about the file's own size; treat the 522,186,592 bytes as exact and the package delta as 522,186,592 to about 510
million depending on how the zip stores it.

This is the only single artifact that closes most of the gap, it is real, licensed, has a published hash, and the
product already has a surface that asks for it. It makes Infinity's AI work on a machine with no network.

### 6.2 The fourteen 4K clips the project already has a script for (about 210 MB, ESTIMATE)

Fourteen clips, 3,840 by 2,160, 30 fps, 10 seconds, 12 Mbit/s, one per 4K wallpaper, six alternating motion directions,
plus fourteen posters. The script exists and the fourteen source wallpapers exist; nothing has to be designed.

Cost per clip: 12 Mbit/s for 10 seconds is 15,000,000 bytes of video. The one attempted encode is 12,582,960 bytes and
carries no index, consistent with about 8.4 seconds at that rate, so 15,000,000 bytes per finished clip is the right
figure and not a guess from nothing. Posters at the size of the three that ship: 24,074, 30,267 and 33,207 bytes, about
29,000 each.

Total: 14 × 15,000,000 = 210,000,000 bytes of video, plus 14 × 29,000 = 406,000 bytes of posters, so 210,406,000 bytes.
ESTIMATE: exact after one `python3 assets/gen-videos.py` run, which needs ffmpeg and about an hour, and prints the
finished size of every clip. The three clips that ship today were made the same way and are between 1.2 and 2.4 MB per
second of video, so the finished set may land between 170 MB and 340 MB rather than exactly at 210 MB; the script's own
12 Mbit/s cap is what fixes the estimate.

### 6.3 Captures for the twenty shipped skins (about 25 MB for the missing ones, ESTIMATE)

Twenty skins, seven views each: dashboard, navigation, themes, settings, system info, Lisa, dialog. The three captures
that exist are 178,929, 324,528 and 137,337 bytes, 213,598 on average. The 119 missing captures at that average are
25,418,162 bytes; all 140 would be 29,903,720. PNG screenshots of a flat interface, so they do not compress further.

ESTIMATE: exact only after the captures are taken, and they have to be taken from the running application on Windows,
which makes this the one addition that cannot be produced here. 119 captures is a runner job.

### 6.4 Offline documentation (2,996,211 bytes, exact)

`docs/` holds 57 markdown files and 22 screenshots, 2,996,211 bytes. Rendered to HTML with the images and shipped as a
manual beside `README.txt`, that is about 3,000,000 bytes, and it exists today. The screenshots are already in the repo.

### 6.5 Sample projects (about 500,000 bytes, ESTIMATE)

A starter theme package, a mod package, a widget layout and a skin package, built by the repository's own tools
(`MakePackage`, Mod Forge) from files that already exist. Tens of kilobytes each. ESTIMATE: exact after they are built;
this is authoring work, not generation.

## 7. What 800,000,000 bytes would take, split honestly

Reachable from content that exists today:

| Addition | Bytes | Where it comes from |
|---|---:|---|
| Small AI engine | {n(ENGINE)} | published file, hash recorded in `docs/AI-ENGINES.md` |
| Offline documentation | {n(DOCS)} | `docs/`, already in the repository |
| Total reachable today | {n(ENGINE + DOCS)} | |

Needs content that does not exist yet and would have to be produced:

| Addition | Bytes | What it takes |
|---|---:|---|
| 14 clips and posters | {n(CLIPS * CLIP + CLIPS * POSTER)} (ESTIMATE) | one ffmpeg run here, about an hour |
| 119 skin captures | {n(round(CAPTURES_NEW * CAP_AVG))} (ESTIMATE) | a Windows run, 119 screenshots |
| Sample projects | {n(SAMPLES)} (ESTIMATE) | authoring, the repository's own tools |

The arithmetic, starting from the package that exists:

| Step | Package bytes | Against 800,000,000 |
|---|---:|---:|
| `.20` Infinity as published | {n(CUR)} | {n(CUR - 800_000_000)} |
| + small AI engine | {n(CUR + ENGINE)} | {n(CUR + ENGINE - 800_000_000)} |
| + 119 skin captures | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG))} | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) - 800_000_000)} |
| + offline documentation | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS)} | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS - 800_000_000)} |
| + sample projects | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES)} | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES - 800_000_000)} |
| + 7 of the 14 clips | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES + 7 * (CLIP + POSTER))} | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES + 7 * (CLIP + POSTER) - 800_000_000)} |
| + all 14 clips | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES + CLIPS * (CLIP + POSTER))} | {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES + CLIPS * (CLIP + POSTER) - 800_000_000)} |

Read plainly:

- Without the AI engine, nothing else in this proposal comes close: the full clip library, all 140 captures, the
  documentation and the samples together are about 240 MB, so the package would be about 388 MB. The 800 MB target is
  not reachable from assets alone, because there is only so much content in the product.
- With the engine, the target is reachable and slightly over: the engine plus the captures, the documentation, the
  samples and seven of the fourteen clips lands at about {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES + 7 * (CLIP + POSTER))} bytes.
- With the engine and all fourteen clips it overshoots to about {n(CUR + ENGINE + round(CAPTURES_NEW * CAP_AVG) + DOCS + SAMPLES + CLIPS * (CLIP + POSTER))} bytes,
  which is content-complete and over target rather than trimmed to hit a number.

My recommendation is the last one, with one caveat for his decision: choosing a subset of the clip library to land
exactly on 800,000,000 would be trimming real content to a figure, which is the same kind of choice as padding to a
figure. Ship the whole library and let the package be what it is, or ship none of it and say the target is content, not
bytes.

## 8. What would make these numbers exact

- The engine's 522,186,592 bytes is exact today; it is the Hub's published size with a published hash.
- The clip library becomes exact after one `assets/gen-videos.py` run, which prints every finished file size. About an
  hour, and it produces real clips whether or not the package is ever built with them.
- The captures become exact after the Windows run that takes them; 119 files, seven views of seventeen skins.
- The documentation and the samples become exact when they are rendered and built.
- Nothing in this document was measured on a Windows machine, and none of it changes a package.

## Appendix: every file in the `.20` packages

{len(shared)} files are in all three editions and {len(video)} more are in Max and Infinity; that is every file in the
largest package. Sizes are bytes of content, before the zip.

{chr(10).join(APPENDIX)}
"""

open('docs/INFINITY-SIZE-PROPOSAL.md', 'w', encoding='utf-8').write(doc)
print('wrote docs/INFINITY-SIZE-PROPOSAL.md', len(doc), 'bytes,', doc.count('\n'), 'lines')
print('sanity: lite', n(zz('lite')), 'max', n(zz('max')), 'infinity', n(zz('infinity')))
