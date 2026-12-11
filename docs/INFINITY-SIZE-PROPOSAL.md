# Infinity package size: what is in the three packages, why they are close, and what reaching 800 MB would take

Proposal only. Nothing here has been built, generated, downloaded or packaged. Every number is measured on the three
published `.20` packages, downloaded back from the release, except where a line says ESTIMATE, which names what would
make it exact. Written on 9 December 2026, against commit c28b607.

The ask is 800,000,000 bytes for the Infinity package. The numbers below are package bytes, the same measure the sizes
table in `docs/INSTALLER.md` uses, so they compare directly with the target.

## 1. The three packages as they stand

| Edition | Files | Bytes of content | Package bytes | SHA-256 |
|---|---:|---:|---:|---|
| Lite | 565 | 165,063,284 | 129,070,740 | `90fd1ec2cbbd99ed9eac7a712013ea9712364d406e66208fc9d81748ffac419d` |
| Max | 571 | 186,826,391 | 147,607,599 | `282f8eb5134a3b3337f295e49052155558ea8a30c419d03ee624fb0bc943e331` |
| Infinity | 571 | 186,889,691 | 147,669,819 | `9b1a041318c52dc06bf155fa7197def6cc33533a064ed431dd56b5e6437fa657` |

Infinity is 652,330,181 bytes short of 800,000,000.

## 2. What each package is made of

Every file is in the appendix. Grouped by top-level folder, Infinity is:

| Folder | Files | Bytes of content | Bytes after compression |
|---|---:|---:|---:|
| `assets` | 374 | 73,387,603 | 51,286,663 |
| `lib` | 10 | 57,807,643 | 56,512,198 |
| `runtime` | 180 | 55,535,115 | 39,687,837 |
| `THIRD-PARTY-NOTICES.txt` | 1 | 67,104 | 21,520 |
| `Setup.cmd` | 1 | 50,408 | 13,834 |
| `ryxo.ico` | 1 | 23,926 | 23,349 |
| `bin` | 2 | 15,040 | 5,993 |
| `README.txt` | 1 | 2,472 | 1,253 |
| `Ryxo.cmd` | 1 | 380 | 258 |

The compressed column adds up to 147,552,905 bytes; the package file itself is 147,669,819 bytes, and the difference of 116,914 bytes is the zip index the format writes for its own members. The package size is the number to compare with the target.

The assets, in the same detail, from the Infinity package:

| Folder | Files | Bytes |
|---|---:|---:|
| `assets/renders` | 300 | 38,742,608 |
| `assets/video-wallpapers` | 6 | 21,678,823 |
| `assets/wallpapers/4K wallpapers` | 14 | 12,736,315 |
| `assets/sounds` | 18 | 218,918 |
| `assets/cursors` | 36 | 10,939 |

The twelve largest single files in the package, which is where the size actually is:

| Bytes | File |
|---:|---|
| 32,128,182 | `runtime/lib/modules` |
| 28,919,287 | `lib/ryxo.jar` |
| 14,127,503 | `lib/sqlite-jdbc-3.46.1.3.jar` |
| 12,681,320 | `runtime/bin/server/jvm.dll` |
| 9,586,109 | `assets/video-wallpapers/matrix-flow-4k.mp4` |
| 7,205,857 | `assets/video-wallpapers/ember-drift-4k.mp4` |
| 5,910,927 | `lib/javafx-graphics-17.0.13-win.jar` |
| 4,799,309 | `assets/video-wallpapers/aurora-drift-4k.mp4` |
| 3,274,471 | `assets/wallpapers/4K wallpapers/13.jpg` |
| 2,551,599 | `lib/javafx-controls-17.0.13-win.jar` |
| 2,458,444 | `assets/wallpapers/4K wallpapers/11.jpg` |
| 2,001,532 | `lib/jna-5.15.0.jar` |

## 3. Shared, unique, excluded

| Set | Files | Bytes |
|---|---:|---:|
| Shared by all three editions | 565 | 165,210,868 |
| Only in Max and Infinity (absent from Lite) | 6 | 21,678,823 |
| Only in Infinity | 0 | 0 |

There is nothing in Lite that is not in the other two, and nothing in Infinity that is not in Max. The only file-level
difference between Max and Infinity is the jar itself: 28,856,012 bytes in Max against 28,919,287 in
Infinity, a difference of 63,275 bytes, because the edition stamp and the classes each
edition keeps are baked into it.

What Lite excludes, and why it costs 21,678,823 bytes: the three animated wallpaper clips and their three posters.
What Lite excludes that costs nothing in bytes: the pages whose classes are cut out of the jar, which is why Lite and
Infinity have the same file count and differ by 147,564 bytes of jar.

## 4. Why the three editions land within 18 MB of each other

Because the package is mostly not content. In Infinity, 55,535,115 bytes of the runtime and 57,807,643 bytes
of jars are 113,342,758 bytes, 61% of the
186,889,691 bytes of content, and every byte of that is identical in all three editions. Three packages of one
Java application share the runtime and the dependency jars; they do not each carry a copy of the application's worth of
content, because the content is 73 MB and the machine that runs it is 113 MB.

| Component | Lite | Max | Infinity | Same in all three? |
|---|---:|---:|---:|---|
| `runtime/` (the Java runtime image, 180 files) | 55,535,115 | 55,535,115 | 55,535,115 | yes, byte for byte |
| `lib/` (the jar and nine dependency jars) | 57,660,079 | 57,744,368 | 57,807,643 | only `ryxo.jar` differs |
| `assets/` | 51,708,780 | 73,387,603 | 73,387,603 | Max and Infinity identical, Lite 21,678,823 bytes smaller |
| Everything else | 159,310 | 159,305 | 159,330 | two small files differ by their stamp |

The single largest object in the package is `runtime/lib/modules` at 32,128,182 bytes,
the Java runtime image itself; after it the application jar at 28,919,287 bytes, the SQLite driver at
14,127,503 bytes, and the JVM library at
12,681,320 bytes. The three video clips together are 21,678,823 bytes,
less than the SQLite driver and the JVM library put together.

So the honest answer to "why are they so similar": the delta between the editions is content, and content is a small
part of a package whose bulk is a runtime that cannot be split between them. Lite to Max is +21,678,823 bytes;
Max to Infinity is +63,275 bytes.

## 5. Infinity-specific content and functionality that is missing

Measured against the code and the packages, not against the marketing:

- **The 4K video library is one third attempted and none of it complete.** Three 4K clips ship, 3,840 by 2,160, four
  seconds each. `assets/gen-videos.py` was written to produce fourteen, ten seconds each, from the project's own
  wallpapers. One was started: `assets/video-wallpapers-4k/wallpaper-motion-01.mp4`, 12,582,960 bytes, which is
  unplayable (`ffprobe`: `moov atom not found`) and is not in any package. None of the fourteen exists: the one attempt
  is truncated, and the three clips that do ship are four seconds where the script asks for ten.
- **Skin preview captures.** The product ships 20 application skins. Three have a capture (`site/assets/`); 17 have
  none, and the catalogue wants seven views each, so 119 of 140 captures do not exist.
- **The AI engines are downloaded, not shipped.** `docs/AI-ENGINES.md` names three models with published sizes and
  hashes. The in-app Components page that used to fetch them was removed in `2d1628f`; the engines are in no package,
  so Infinity's AI surface does not work offline on a fresh machine, which is the one thing the publisher's
  requirement says every edition must do.
- **Multi-monitor is implemented and unverified**, not missing. The Screens page ships in Infinity only.
- **Nothing else is missing.** Every theme, render, skin, sound, cursor and page the product shows is in the package,
  and the 4K wallpapers are already in all three editions (14 files, 7,680 by 4,320, 12,740,411 bytes). Three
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
| Small AI engine | 522,186,592 | published file, hash recorded in `docs/AI-ENGINES.md` |
| Offline documentation | 2,996,211 | `docs/`, already in the repository |
| Total reachable today | 525,182,803 | |

Needs content that does not exist yet and would have to be produced:

| Addition | Bytes | What it takes |
|---|---:|---|
| 14 clips and posters | 210,406,000 (ESTIMATE) | one ffmpeg run here, about an hour |
| 119 skin captures | 25,418,162 (ESTIMATE) | a Windows run, 119 screenshots |
| Sample projects | 500,000 (ESTIMATE) | authoring, the repository's own tools |

The arithmetic, starting from the package that exists:

| Step | Package bytes | Against 800,000,000 |
|---|---:|---:|
| `.20` Infinity as published | 147,669,819 | -652,330,181 |
| + small AI engine | 669,856,411 | -130,143,589 |
| + 119 skin captures | 695,274,573 | -104,725,427 |
| + offline documentation | 698,270,784 | -101,729,216 |
| + sample projects | 698,770,784 | -101,229,216 |
| + 7 of the 14 clips | 803,973,784 | 3,973,784 |
| + all 14 clips | 909,176,784 | 109,176,784 |

Read plainly:

- Without the AI engine, nothing else in this proposal comes close: the full clip library, all 140 captures, the
  documentation and the samples together are about 240 MB, so the package would be about 388 MB. The 800 MB target is
  not reachable from assets alone, because there is only so much content in the product.
- With the engine, the target is reachable and slightly over: the engine plus the captures, the documentation, the
  samples and seven of the fourteen clips lands at about 803,973,784 bytes.
- With the engine and all fourteen clips it overshoots to about 909,176,784 bytes,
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

565 files are in all three editions and 6 more are in Max and Infinity; that is every file in the
largest package. Sizes are bytes of content, before the zip.

| File | Bytes |
|---|---:|
| `README.txt` | 2,472 |
| `Ryxo.cmd` | 380 |
| `Setup.cmd` | 50,408 |
| `THIRD-PARTY-NOTICES.txt` | 67,104 |
| `assets/cursors/gold/busy.png` | 267 |
| `assets/cursors/gold/link.png` | 220 |
| `assets/cursors/gold/manifest.json` | 899 |
| `assets/cursors/gold/move.png` | 304 |
| `assets/cursors/gold/normal.png` | 272 |
| `assets/cursors/gold/precision.png` | 237 |
| `assets/cursors/gold/resize-h.png` | 245 |
| `assets/cursors/gold/resize-v.png` | 218 |
| `assets/cursors/gold/text.png` | 150 |
| `assets/cursors/neon/busy.png` | 255 |
| `assets/cursors/neon/link.png` | 215 |
| `assets/cursors/neon/manifest.json` | 899 |
| `assets/cursors/neon/move.png` | 255 |
| `assets/cursors/neon/normal.png` | 260 |
| `assets/cursors/neon/precision.png` | 234 |
| `assets/cursors/neon/resize-h.png` | 213 |
| `assets/cursors/neon/resize-v.png` | 169 |
| `assets/cursors/neon/text.png` | 150 |
| `assets/cursors/obsidian/busy.png` | 261 |
| `assets/cursors/obsidian/link.png` | 220 |
| `assets/cursors/obsidian/manifest.json` | 903 |
| `assets/cursors/obsidian/move.png` | 265 |
| `assets/cursors/obsidian/normal.png` | 263 |
| `assets/cursors/obsidian/precision.png` | 243 |
| `assets/cursors/obsidian/resize-h.png` | 223 |
| `assets/cursors/obsidian/resize-v.png` | 198 |
| `assets/cursors/obsidian/text.png` | 152 |
| `assets/cursors/paper/busy.png` | 262 |
| `assets/cursors/paper/link.png` | 220 |
| `assets/cursors/paper/manifest.json` | 900 |
| `assets/cursors/paper/move.png` | 286 |
| `assets/cursors/paper/normal.png` | 271 |
| `assets/cursors/paper/precision.png` | 231 |
| `assets/cursors/paper/resize-h.png` | 220 |
| `assets/cursors/paper/resize-v.png` | 209 |
| `assets/cursors/paper/text.png` | 150 |
| `assets/renders/theme-1.jpg` | 129,280 |
| `assets/renders/theme-10.jpg` | 112,497 |
| `assets/renders/theme-100.jpg` | 123,635 |
| `assets/renders/theme-101.jpg` | 107,433 |
| `assets/renders/theme-102.jpg` | 102,436 |
| `assets/renders/theme-103.jpg` | 118,599 |
| `assets/renders/theme-104.jpg` | 108,761 |
| `assets/renders/theme-105.jpg` | 112,716 |
| `assets/renders/theme-106.jpg` | 116,959 |
| `assets/renders/theme-107.jpg` | 110,308 |
| `assets/renders/theme-108.jpg` | 135,454 |
| `assets/renders/theme-109.jpg` | 157,009 |
| `assets/renders/theme-11.jpg` | 202,725 |
| `assets/renders/theme-110.jpg` | 110,031 |
| `assets/renders/theme-111.jpg` | 114,558 |
| `assets/renders/theme-112.jpg` | 108,721 |
| `assets/renders/theme-113.jpg` | 110,587 |
| `assets/renders/theme-114.jpg` | 111,637 |
| `assets/renders/theme-115.jpg` | 124,923 |
| `assets/renders/theme-116.jpg` | 145,254 |
| `assets/renders/theme-117.jpg` | 119,772 |
| `assets/renders/theme-118.jpg` | 115,708 |
| `assets/renders/theme-119.jpg` | 120,225 |
| `assets/renders/theme-12.jpg` | 129,444 |
| `assets/renders/theme-120.jpg` | 110,568 |
| `assets/renders/theme-121.jpg` | 116,696 |
| `assets/renders/theme-122.jpg` | 135,111 |
| `assets/renders/theme-123.jpg` | 194,899 |
| `assets/renders/theme-124.jpg` | 159,108 |
| `assets/renders/theme-125.jpg` | 121,468 |
| `assets/renders/theme-126.jpg` | 156,954 |
| `assets/renders/theme-127.jpg` | 122,913 |
| `assets/renders/theme-128.jpg` | 193,583 |
| `assets/renders/theme-129.jpg` | 125,633 |
| `assets/renders/theme-13.jpg` | 192,166 |
| `assets/renders/theme-130.jpg` | 187,310 |
| `assets/renders/theme-131.jpg` | 109,265 |
| `assets/renders/theme-132.jpg` | 170,963 |
| `assets/renders/theme-133.jpg` | 153,479 |
| `assets/renders/theme-134.jpg` | 130,272 |
| `assets/renders/theme-135.jpg` | 179,518 |
| `assets/renders/theme-136.jpg` | 104,066 |
| `assets/renders/theme-137.jpg` | 148,667 |
| `assets/renders/theme-138.jpg` | 117,031 |
| `assets/renders/theme-139.jpg` | 157,735 |
| `assets/renders/theme-14.jpg` | 159,460 |
| `assets/renders/theme-140.jpg` | 126,285 |
| `assets/renders/theme-141.jpg` | 124,412 |
| `assets/renders/theme-142.jpg` | 171,371 |
| `assets/renders/theme-143.jpg` | 116,611 |
| `assets/renders/theme-144.jpg` | 119,535 |
| `assets/renders/theme-145.jpg` | 113,420 |
| `assets/renders/theme-146.jpg` | 125,415 |
| `assets/renders/theme-147.jpg` | 194,449 |
| `assets/renders/theme-148.jpg` | 120,840 |
| `assets/renders/theme-149.jpg` | 116,084 |
| `assets/renders/theme-15.jpg` | 123,269 |
| `assets/renders/theme-150.jpg` | 116,741 |
| `assets/renders/theme-151.jpg` | 133,993 |
| `assets/renders/theme-152.jpg` | 202,033 |
| `assets/renders/theme-153.jpg` | 127,249 |
| `assets/renders/theme-154.jpg` | 118,349 |
| `assets/renders/theme-155.jpg` | 117,103 |
| `assets/renders/theme-156.jpg` | 121,344 |
| `assets/renders/theme-157.jpg` | 116,475 |
| `assets/renders/theme-158.jpg` | 160,022 |
| `assets/renders/theme-159.jpg` | 159,100 |
| `assets/renders/theme-16.jpg` | 114,289 |
| `assets/renders/theme-160.jpg` | 120,607 |
| `assets/renders/theme-161.jpg` | 129,703 |
| `assets/renders/theme-162.jpg` | 113,116 |
| `assets/renders/theme-163.jpg` | 120,238 |
| `assets/renders/theme-164.jpg` | 115,366 |
| `assets/renders/theme-165.jpg` | 114,954 |
| `assets/renders/theme-166.jpg` | 129,271 |
| `assets/renders/theme-167.jpg` | 117,170 |
| `assets/renders/theme-168.jpg` | 115,880 |
| `assets/renders/theme-169.jpg` | 114,790 |
| `assets/renders/theme-17.jpg` | 232,417 |
| `assets/renders/theme-170.jpg` | 141,751 |
| `assets/renders/theme-171.jpg` | 119,726 |
| `assets/renders/theme-172.jpg` | 109,708 |
| `assets/renders/theme-173.jpg` | 118,484 |
| `assets/renders/theme-174.jpg` | 116,103 |
| `assets/renders/theme-175.jpg` | 108,484 |
| `assets/renders/theme-176.jpg` | 118,271 |
| `assets/renders/theme-177.jpg` | 123,207 |
| `assets/renders/theme-178.jpg` | 122,174 |
| `assets/renders/theme-179.jpg` | 109,006 |
| `assets/renders/theme-18.jpg` | 191,165 |
| `assets/renders/theme-180.jpg` | 115,718 |
| `assets/renders/theme-181.jpg` | 108,911 |
| `assets/renders/theme-182.jpg` | 167,270 |
| `assets/renders/theme-183.jpg` | 137,179 |
| `assets/renders/theme-184.jpg` | 108,163 |
| `assets/renders/theme-185.jpg` | 136,108 |
| `assets/renders/theme-186.jpg` | 190,913 |
| `assets/renders/theme-187.jpg` | 162,026 |
| `assets/renders/theme-188.jpg` | 144,923 |
| `assets/renders/theme-189.jpg` | 233,432 |
| `assets/renders/theme-19.jpg` | 118,352 |
| `assets/renders/theme-190.jpg` | 103,470 |
| `assets/renders/theme-191.jpg` | 127,516 |
| `assets/renders/theme-192.jpg` | 161,259 |
| `assets/renders/theme-193.jpg` | 132,684 |
| `assets/renders/theme-194.jpg` | 151,261 |
| `assets/renders/theme-195.jpg` | 110,192 |
| `assets/renders/theme-196.jpg` | 149,233 |
| `assets/renders/theme-197.jpg` | 120,421 |
| `assets/renders/theme-198.jpg` | 114,255 |
| `assets/renders/theme-199.jpg` | 107,764 |
| `assets/renders/theme-2.jpg` | 168,317 |
| `assets/renders/theme-20.jpg` | 123,143 |
| `assets/renders/theme-200.jpg` | 110,229 |
| `assets/renders/theme-201.jpg` | 109,905 |
| `assets/renders/theme-202.jpg` | 113,081 |
| `assets/renders/theme-203.jpg` | 127,697 |
| `assets/renders/theme-204.jpg` | 118,369 |
| `assets/renders/theme-205.jpg` | 130,089 |
| `assets/renders/theme-206.jpg` | 109,524 |
| `assets/renders/theme-207.jpg` | 156,190 |
| `assets/renders/theme-208.jpg` | 103,754 |
| `assets/renders/theme-209.jpg` | 140,895 |
| `assets/renders/theme-21.jpg` | 161,661 |
| `assets/renders/theme-210.jpg` | 108,362 |
| `assets/renders/theme-211.jpg` | 109,770 |
| `assets/renders/theme-212.jpg` | 126,950 |
| `assets/renders/theme-213.jpg` | 136,521 |
| `assets/renders/theme-214.jpg` | 115,088 |
| `assets/renders/theme-215.jpg` | 153,472 |
| `assets/renders/theme-216.jpg` | 114,934 |
| `assets/renders/theme-217.jpg` | 121,714 |
| `assets/renders/theme-218.jpg` | 119,174 |
| `assets/renders/theme-219.jpg` | 140,186 |
| `assets/renders/theme-22.jpg` | 130,244 |
| `assets/renders/theme-220.jpg` | 130,407 |
| `assets/renders/theme-221.jpg` | 127,801 |
| `assets/renders/theme-222.jpg` | 110,715 |
| `assets/renders/theme-223.jpg` | 118,198 |
| `assets/renders/theme-224.jpg` | 116,532 |
| `assets/renders/theme-225.jpg` | 120,985 |
| `assets/renders/theme-226.jpg` | 146,526 |
| `assets/renders/theme-227.jpg` | 124,805 |
| `assets/renders/theme-228.jpg` | 126,385 |
| `assets/renders/theme-229.jpg` | 109,969 |
| `assets/renders/theme-23.jpg` | 114,390 |
| `assets/renders/theme-230.jpg` | 117,135 |
| `assets/renders/theme-231.jpg` | 102,296 |
| `assets/renders/theme-232.jpg` | 119,534 |
| `assets/renders/theme-233.jpg` | 108,954 |
| `assets/renders/theme-234.jpg` | 124,279 |
| `assets/renders/theme-235.jpg` | 117,997 |
| `assets/renders/theme-236.jpg` | 130,530 |
| `assets/renders/theme-237.jpg` | 119,316 |
| `assets/renders/theme-238.jpg` | 110,731 |
| `assets/renders/theme-239.jpg` | 123,929 |
| `assets/renders/theme-24.jpg` | 136,564 |
| `assets/renders/theme-240.jpg` | 123,656 |
| `assets/renders/theme-241.jpg` | 173,883 |
| `assets/renders/theme-242.jpg` | 113,525 |
| `assets/renders/theme-243.jpg` | 122,629 |
| `assets/renders/theme-244.jpg` | 128,085 |
| `assets/renders/theme-245.jpg` | 124,557 |
| `assets/renders/theme-246.jpg` | 132,688 |
| `assets/renders/theme-247.jpg` | 116,852 |
| `assets/renders/theme-248.jpg` | 124,213 |
| `assets/renders/theme-249.jpg` | 112,181 |
| `assets/renders/theme-25.jpg` | 149,577 |
| `assets/renders/theme-250.jpg` | 114,130 |
| `assets/renders/theme-251.jpg` | 113,105 |
| `assets/renders/theme-252.jpg` | 106,848 |
| `assets/renders/theme-253.jpg` | 109,620 |
| `assets/renders/theme-254.jpg` | 118,309 |
| `assets/renders/theme-255.jpg` | 118,395 |
| `assets/renders/theme-256.jpg` | 113,345 |
| `assets/renders/theme-257.jpg` | 108,808 |
| `assets/renders/theme-258.jpg` | 110,385 |
| `assets/renders/theme-259.jpg` | 114,735 |
| `assets/renders/theme-26.jpg` | 187,816 |
| `assets/renders/theme-260.jpg` | 112,342 |
| `assets/renders/theme-261.jpg` | 114,917 |
| `assets/renders/theme-262.jpg` | 109,399 |
| `assets/renders/theme-263.jpg` | 109,902 |
| `assets/renders/theme-264.jpg` | 113,090 |
| `assets/renders/theme-265.jpg` | 111,742 |
| `assets/renders/theme-266.jpg` | 109,371 |
| `assets/renders/theme-267.jpg` | 112,722 |
| `assets/renders/theme-268.jpg` | 108,217 |
| `assets/renders/theme-269.jpg` | 113,737 |
| `assets/renders/theme-27.jpg` | 161,562 |
| `assets/renders/theme-270.jpg` | 112,462 |
| `assets/renders/theme-271.jpg` | 112,349 |
| `assets/renders/theme-272.jpg` | 122,878 |
| `assets/renders/theme-273.jpg` | 117,110 |
| `assets/renders/theme-274.jpg` | 116,511 |
| `assets/renders/theme-275.jpg` | 114,247 |
| `assets/renders/theme-276.jpg` | 113,118 |
| `assets/renders/theme-277.jpg` | 124,608 |
| `assets/renders/theme-278.jpg` | 115,974 |
| `assets/renders/theme-279.jpg` | 108,203 |
| `assets/renders/theme-28.jpg` | 128,802 |
| `assets/renders/theme-280.jpg` | 152,544 |
| `assets/renders/theme-281.jpg` | 115,782 |
| `assets/renders/theme-282.jpg` | 146,308 |
| `assets/renders/theme-283.jpg` | 112,693 |
| `assets/renders/theme-284.jpg` | 270,440 |
| `assets/renders/theme-285.jpg` | 225,131 |
| `assets/renders/theme-286.jpg` | 134,710 |
| `assets/renders/theme-287.jpg` | 125,277 |
| `assets/renders/theme-288.jpg` | 148,034 |
| `assets/renders/theme-289.jpg` | 176,665 |
| `assets/renders/theme-29.jpg` | 166,783 |
| `assets/renders/theme-290.jpg` | 123,111 |
| `assets/renders/theme-291.jpg` | 105,070 |
| `assets/renders/theme-292.jpg` | 113,888 |
| `assets/renders/theme-293.jpg` | 105,551 |
| `assets/renders/theme-294.jpg` | 103,976 |
| `assets/renders/theme-295.jpg` | 105,434 |
| `assets/renders/theme-296.jpg` | 109,004 |
| `assets/renders/theme-297.jpg` | 113,023 |
| `assets/renders/theme-298.jpg` | 106,967 |
| `assets/renders/theme-299.jpg` | 109,463 |
| `assets/renders/theme-3.jpg` | 125,094 |
| `assets/renders/theme-30.jpg` | 124,914 |
| `assets/renders/theme-300.jpg` | 161,521 |
| `assets/renders/theme-31.jpg` | 122,210 |
| `assets/renders/theme-32.jpg` | 121,226 |
| `assets/renders/theme-33.jpg` | 164,906 |
| `assets/renders/theme-34.jpg` | 107,275 |
| `assets/renders/theme-35.jpg` | 193,765 |
| `assets/renders/theme-36.jpg` | 120,531 |
| `assets/renders/theme-37.jpg` | 162,814 |
| `assets/renders/theme-38.jpg` | 148,131 |
| `assets/renders/theme-39.jpg` | 156,533 |
| `assets/renders/theme-4.jpg` | 143,085 |
| `assets/renders/theme-40.jpg` | 118,510 |
| `assets/renders/theme-41.jpg` | 184,521 |
| `assets/renders/theme-42.jpg` | 148,477 |
| `assets/renders/theme-43.jpg` | 118,547 |
| `assets/renders/theme-44.jpg` | 117,515 |
| `assets/renders/theme-45.jpg` | 116,488 |
| `assets/renders/theme-46.jpg` | 165,428 |
| `assets/renders/theme-47.jpg` | 120,572 |
| `assets/renders/theme-48.jpg` | 133,513 |
| `assets/renders/theme-49.jpg` | 108,296 |
| `assets/renders/theme-5.jpg` | 117,834 |
| `assets/renders/theme-50.jpg` | 186,196 |
| `assets/renders/theme-51.jpg` | 167,501 |
| `assets/renders/theme-52.jpg` | 141,269 |
| `assets/renders/theme-53.jpg` | 106,304 |
| `assets/renders/theme-54.jpg` | 119,856 |
| `assets/renders/theme-55.jpg` | 121,221 |
| `assets/renders/theme-56.jpg` | 130,904 |
| `assets/renders/theme-57.jpg` | 101,399 |
| `assets/renders/theme-58.jpg` | 155,654 |
| `assets/renders/theme-59.jpg` | 118,740 |
| `assets/renders/theme-6.jpg` | 122,052 |
| `assets/renders/theme-60.jpg` | 118,891 |
| `assets/renders/theme-61.jpg` | 108,926 |
| `assets/renders/theme-62.jpg` | 108,135 |
| `assets/renders/theme-63.jpg` | 127,883 |
| `assets/renders/theme-64.jpg` | 113,769 |
| `assets/renders/theme-65.jpg` | 117,458 |
| `assets/renders/theme-66.jpg` | 146,630 |
| `assets/renders/theme-67.jpg` | 119,076 |
| `assets/renders/theme-68.jpg` | 100,262 |
| `assets/renders/theme-69.jpg` | 112,105 |
| `assets/renders/theme-7.jpg` | 119,159 |
| `assets/renders/theme-70.jpg` | 118,510 |
| `assets/renders/theme-71.jpg` | 109,032 |
| `assets/renders/theme-72.jpg` | 144,421 |
| `assets/renders/theme-73.jpg` | 111,871 |
| `assets/renders/theme-74.jpg` | 112,798 |
| `assets/renders/theme-75.jpg` | 114,202 |
| `assets/renders/theme-76.jpg` | 105,500 |
| `assets/renders/theme-77.jpg` | 115,490 |
| `assets/renders/theme-78.jpg` | 131,823 |
| `assets/renders/theme-79.jpg` | 108,762 |
| `assets/renders/theme-8.jpg` | 145,684 |
| `assets/renders/theme-80.jpg` | 118,117 |
| `assets/renders/theme-81.jpg` | 124,193 |
| `assets/renders/theme-82.jpg` | 108,869 |
| `assets/renders/theme-83.jpg` | 187,839 |
| `assets/renders/theme-84.jpg` | 121,836 |
| `assets/renders/theme-85.jpg` | 105,838 |
| `assets/renders/theme-86.jpg` | 116,022 |
| `assets/renders/theme-87.jpg` | 109,355 |
| `assets/renders/theme-88.jpg` | 127,487 |
| `assets/renders/theme-89.jpg` | 140,777 |
| `assets/renders/theme-9.jpg` | 131,669 |
| `assets/renders/theme-90.jpg` | 108,160 |
| `assets/renders/theme-91.jpg` | 110,320 |
| `assets/renders/theme-92.jpg` | 122,344 |
| `assets/renders/theme-93.jpg` | 110,422 |
| `assets/renders/theme-94.jpg` | 188,135 |
| `assets/renders/theme-95.jpg` | 129,956 |
| `assets/renders/theme-96.jpg` | 127,888 |
| `assets/renders/theme-97.jpg` | 117,103 |
| `assets/renders/theme-98.jpg` | 115,714 |
| `assets/renders/theme-99.jpg` | 123,102 |
| `assets/sounds/glass/close.wav` | 12,392 |
| `assets/sounds/glass/error.wav` | 19,448 |
| `assets/sounds/glass/manifest.json` | 429 |
| `assets/sounds/glass/minimise.wav` | 10,628 |
| `assets/sounds/glass/notification.wav` | 15,920 |
| `assets/sounds/glass/open.wav` | 14,156 |
| `assets/sounds/metal/close.wav` | 12,392 |
| `assets/sounds/metal/error.wav` | 19,448 |
| `assets/sounds/metal/manifest.json` | 429 |
| `assets/sounds/metal/minimise.wav` | 10,628 |
| `assets/sounds/metal/notification.wav` | 15,920 |
| `assets/sounds/metal/open.wav` | 14,156 |
| `assets/sounds/soft/close.wav` | 12,392 |
| `assets/sounds/soft/error.wav` | 19,448 |
| `assets/sounds/soft/manifest.json` | 428 |
| `assets/sounds/soft/minimise.wav` | 10,628 |
| `assets/sounds/soft/notification.wav` | 15,920 |
| `assets/sounds/soft/open.wav` | 14,156 |
| `assets/wallpapers/4K wallpapers/01.jpg` | 922,234 |
| `assets/wallpapers/4K wallpapers/02.jpg` | 1,080,641 |
| `assets/wallpapers/4K wallpapers/03.jpg` | 504,843 |
| `assets/wallpapers/4K wallpapers/04.jpg` | 393,889 |
| `assets/wallpapers/4K wallpapers/05.jpg` | 305,691 |
| `assets/wallpapers/4K wallpapers/06.jpg` | 365,273 |
| `assets/wallpapers/4K wallpapers/07.jpg` | 317,695 |
| `assets/wallpapers/4K wallpapers/08.jpg` | 589,733 |
| `assets/wallpapers/4K wallpapers/09.jpg` | 676,432 |
| `assets/wallpapers/4K wallpapers/10.jpg` | 239,713 |
| `assets/wallpapers/4K wallpapers/11.jpg` | 2,458,444 |
| `assets/wallpapers/4K wallpapers/12.jpg` | 674,614 |
| `assets/wallpapers/4K wallpapers/13.jpg` | 3,274,471 |
| `assets/wallpapers/4K wallpapers/14.jpg` | 932,642 |
| `bin/launch-hidden.vbs` | 12,773 |
| `bin/ryxo.bat` | 2,267 |
| `lib/javafx-base-17.0.13-win.jar` | 746,012 |
| `lib/javafx-controls-17.0.13-win.jar` | 2,551,599 |
| `lib/javafx-graphics-17.0.13-win.jar` | 5,910,927 |
| `lib/javafx-media-17.0.13-win.jar` | 1,114,132 |
| `lib/jna-5.15.0.jar` | 2,001,532 |
| `lib/jna-platform-5.15.0.jar` | 1,376,668 |
| `lib/oshi-core-6.6.5.jar` | 991,378 |
| `lib/ryxo.jar` | 28,919,287 |
| `lib/slf4j-api-2.0.13.jar` | 68,605 |
| `lib/sqlite-jdbc-3.46.1.3.jar` | 14,127,503 |
| `runtime/bin/api-ms-win-core-console-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-console-l1-2-0.dll` | 32,312 |
| `runtime/bin/api-ms-win-core-datetime-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-debug-l1-1-0.dll` | 32,312 |
| `runtime/bin/api-ms-win-core-errorhandling-l1-1-0.dll` | 32,400 |
| `runtime/bin/api-ms-win-core-fibers-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-fibers-l1-1-1.dll` | 32,312 |
| `runtime/bin/api-ms-win-core-file-l1-1-0.dll` | 36,408 |
| `runtime/bin/api-ms-win-core-file-l1-2-0.dll` | 32,424 |
| `runtime/bin/api-ms-win-core-file-l2-1-0.dll` | 32,400 |
| `runtime/bin/api-ms-win-core-handle-l1-1-0.dll` | 32,424 |
| `runtime/bin/api-ms-win-core-heap-l1-1-0.dll` | 32,424 |
| `runtime/bin/api-ms-win-core-interlocked-l1-1-0.dll` | 32,424 |
| `runtime/bin/api-ms-win-core-kernel32-legacy-l1-1-1.dll` | 32,312 |
| `runtime/bin/api-ms-win-core-libraryloader-l1-1-0.dll` | 32,312 |
| `runtime/bin/api-ms-win-core-localization-l1-2-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-memory-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-namedpipe-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-processenvironment-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-processthreads-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-core-processthreads-l1-1-1.dll` | 32,424 |
| `runtime/bin/api-ms-win-core-profile-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-core-rtlsupport-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-core-string-l1-1-0.dll` | 32,424 |
| `runtime/bin/api-ms-win-core-synch-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-core-synch-l1-2-0.dll` | 32,424 |
| `runtime/bin/api-ms-win-core-sysinfo-l1-1-0.dll` | 32,312 |
| `runtime/bin/api-ms-win-core-sysinfo-l1-2-0.dll` | 32,312 |
| `runtime/bin/api-ms-win-core-timezone-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-core-util-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-crt-conio-l1-1-0.dll` | 32,424 |
| `runtime/bin/api-ms-win-crt-convert-l1-1-0.dll` | 36,392 |
| `runtime/bin/api-ms-win-crt-environment-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-crt-filesystem-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-crt-heap-l1-1-0.dll` | 32,408 |
| `runtime/bin/api-ms-win-crt-locale-l1-1-0.dll` | 32,416 |
| `runtime/bin/api-ms-win-crt-math-l1-1-0.dll` | 40,600 |
| `runtime/bin/api-ms-win-crt-multibyte-l1-1-0.dll` | 40,616 |
| `runtime/bin/api-ms-win-crt-private-l1-1-0.dll` | 85,672 |
| `runtime/bin/api-ms-win-crt-process-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-crt-runtime-l1-1-0.dll` | 36,520 |
| `runtime/bin/api-ms-win-crt-stdio-l1-1-0.dll` | 36,520 |
| `runtime/bin/api-ms-win-crt-string-l1-1-0.dll` | 36,520 |
| `runtime/bin/api-ms-win-crt-time-l1-1-0.dll` | 32,296 |
| `runtime/bin/api-ms-win-crt-utility-l1-1-0.dll` | 32,296 |
| `runtime/bin/awt.dll` | 1,487,976 |
| `runtime/bin/fontmanager.dll` | 880,744 |
| `runtime/bin/freetype.dll` | 548,456 |
| `runtime/bin/java.dll` | 147,048 |
| `runtime/bin/java.exe` | 39,424 |
| `runtime/bin/javajpeg.dll` | 182,376 |
| `runtime/bin/javaw.exe` | 39,424 |
| `runtime/bin/jawt.dll` | 21,096 |
| `runtime/bin/jimage.dll` | 33,384 |
| `runtime/bin/jli.dll` | 89,192 |
| `runtime/bin/jrunscript.exe` | 13,312 |
| `runtime/bin/jsound.dll` | 61,032 |
| `runtime/bin/keytool.exe` | 13,312 |
| `runtime/bin/lcms.dll` | 258,152 |
| `runtime/bin/management.dll` | 29,288 |
| `runtime/bin/management_ext.dll` | 35,944 |
| `runtime/bin/mlib_image.dll` | 525,928 |
| `runtime/bin/msvcp140.dll` | 585,384 |
| `runtime/bin/net.dll` | 96,872 |
| `runtime/bin/nio.dll` | 79,976 |
| `runtime/bin/prefs.dll` | 25,704 |
| `runtime/bin/server/jvm.dll` | 12,681,320 |
| `runtime/bin/splashscreen.dll` | 221,288 |
| `runtime/bin/ucrtbase.dll` | 1,367,608 |
| `runtime/bin/vcruntime140.dll` | 130,224 |
| `runtime/bin/vcruntime140_1.dll` | 59,968 |
| `runtime/bin/verify.dll` | 54,888 |
| `runtime/bin/zip.dll` | 89,192 |
| `runtime/conf/logging.properties` | 2,732 |
| `runtime/conf/net.properties` | 7,504 |
| `runtime/conf/security/java.policy` | 2,293 |
| `runtime/conf/security/java.security` | 59,491 |
| `runtime/conf/security/policy/README.txt` | 2,390 |
| `runtime/conf/security/policy/limited/default_US_export.policy` | 146 |
| `runtime/conf/security/policy/limited/default_local.policy` | 647 |
| `runtime/conf/security/policy/limited/exempt_local.policy` | 566 |
| `runtime/conf/security/policy/unlimited/default_US_export.policy` | 146 |
| `runtime/conf/security/policy/unlimited/default_local.policy` | 193 |
| `runtime/conf/sound.properties` | 1,210 |
| `runtime/legal/java.base/ADDITIONAL_LICENSE_INFO` | 2,114 |
| `runtime/legal/java.base/ASSEMBLY_EXCEPTION` | 1,522 |
| `runtime/legal/java.base/LICENSE` | 19,274 |
| `runtime/legal/java.base/aes.md` | 1,444 |
| `runtime/legal/java.base/asm.md` | 1,584 |
| `runtime/legal/java.base/c-libutl.md` | 1,556 |
| `runtime/legal/java.base/cldr.md` | 9,130 |
| `runtime/legal/java.base/icu.md` | 11,086 |
| `runtime/legal/java.base/public_suffix.md` | 17,785 |
| `runtime/legal/java.base/siphash.md` | 8,256 |
| `runtime/legal/java.base/unicode.md` | 2,384 |
| `runtime/legal/java.base/wepoll.md` | 1,454 |
| `runtime/legal/java.base/zlib.md` | 1,010 |
| `runtime/legal/java.datatransfer/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.datatransfer/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.datatransfer/LICENSE` | 32 |
| `runtime/legal/java.desktop/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.desktop/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.desktop/LICENSE` | 32 |
| `runtime/legal/java.desktop/colorimaging.md` | 167 |
| `runtime/legal/java.desktop/freetype.md` | 30,422 |
| `runtime/legal/java.desktop/giflib.md` | 1,646 |
| `runtime/legal/java.desktop/harfbuzz.md` | 3,627 |
| `runtime/legal/java.desktop/jpeg.md` | 3,475 |
| `runtime/legal/java.desktop/lcms.md` | 2,544 |
| `runtime/legal/java.desktop/libpng.md` | 7,195 |
| `runtime/legal/java.desktop/mesa3d.md` | 5,732 |
| `runtime/legal/java.logging/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.logging/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.logging/LICENSE` | 32 |
| `runtime/legal/java.management/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.management/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.management/LICENSE` | 32 |
| `runtime/legal/java.naming/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.naming/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.naming/LICENSE` | 32 |
| `runtime/legal/java.net.http/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.net.http/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.net.http/LICENSE` | 32 |
| `runtime/legal/java.prefs/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.prefs/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.prefs/LICENSE` | 32 |
| `runtime/legal/java.scripting/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.scripting/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.scripting/LICENSE` | 32 |
| `runtime/legal/java.security.sasl/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.security.sasl/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.security.sasl/LICENSE` | 32 |
| `runtime/legal/java.sql/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.sql/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.sql/LICENSE` | 32 |
| `runtime/legal/java.transaction.xa/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.transaction.xa/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.transaction.xa/LICENSE` | 32 |
| `runtime/legal/java.xml/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/java.xml/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/java.xml/LICENSE` | 32 |
| `runtime/legal/java.xml/bcel.md` | 11,195 |
| `runtime/legal/java.xml/dom.md` | 3,761 |
| `runtime/legal/java.xml/jcup.md` | 1,448 |
| `runtime/legal/java.xml/xalan.md` | 13,494 |
| `runtime/legal/java.xml/xerces.md` | 11,852 |
| `runtime/legal/jdk.crypto.ec/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/jdk.crypto.ec/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/jdk.crypto.ec/LICENSE` | 32 |
| `runtime/legal/jdk.localedata/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/jdk.localedata/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/jdk.localedata/LICENSE` | 32 |
| `runtime/legal/jdk.localedata/cldr.md` | 32 |
| `runtime/legal/jdk.localedata/thaidict.md` | 1,346 |
| `runtime/legal/jdk.management/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/jdk.management/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/jdk.management/LICENSE` | 32 |
| `runtime/legal/jdk.unsupported/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/jdk.unsupported/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/jdk.unsupported/LICENSE` | 32 |
| `runtime/legal/jdk.zipfs/ADDITIONAL_LICENSE_INFO` | 48 |
| `runtime/legal/jdk.zipfs/ASSEMBLY_EXCEPTION` | 43 |
| `runtime/legal/jdk.zipfs/LICENSE` | 32 |
| `runtime/lib/classlist` | 73,092 |
| `runtime/lib/fontconfig.bfc` | 4,630 |
| `runtime/lib/fontconfig.properties.src` | 12,345 |
| `runtime/lib/jawt.lib` | 1,682 |
| `runtime/lib/jrt-fs.jar` | 110,512 |
| `runtime/lib/jvm.cfg` | 29 |
| `runtime/lib/jvm.lib` | 1,040,870 |
| `runtime/lib/modules` | 32,128,182 |
| `runtime/lib/psfont.properties.ja` | 3,793 |
| `runtime/lib/psfontj2d.properties` | 11,390 |
| `runtime/lib/security/blocked.certs` | 2,527 |
| `runtime/lib/security/cacerts` | 176,903 |
| `runtime/lib/security/default.policy` | 10,852 |
| `runtime/lib/security/public_suffix_list.dat` | 230,480 |
| `runtime/lib/tzdb.dat` | 104,163 |
| `runtime/lib/tzmappings` | 22,143 |
| `runtime/release` | 282 |
| `ryxo.ico` | 23,926 |
| `assets/video-wallpapers/aurora-drift-4k.mp4` | 4,799,309 |
| `assets/video-wallpapers/aurora-drift-poster.jpg` | 24,074 |
| `assets/video-wallpapers/ember-drift-4k.mp4` | 7,205,857 |
| `assets/video-wallpapers/ember-drift-poster.jpg` | 30,267 |
| `assets/video-wallpapers/matrix-flow-4k.mp4` | 9,586,109 |
| `assets/video-wallpapers/matrix-flow-poster.jpg` | 33,207 |
