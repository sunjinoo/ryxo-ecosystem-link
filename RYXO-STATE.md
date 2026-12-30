# RYXO — state for whoever continues

The published build is commit `2f700fc` (3.3.0). Any commit after it on this branch is documentation only: this file.

Written 30 Dec 2026, 12:06 Cairo, by the task agent that picked the queue up at 2.6.7. Everything below was verified by a
Windows run and a photograph, not by reading code.

## What is published

Both repos carry the same files under the same release name («محمد ريكسو ديسكتوب <version> - exe download»), tag
`desktop-<version>`, three assets `RYXO-Setup-<version>-{infinity,max,lite}.exe`.

| version | what changed | public | private |
| --- | --- | --- | --- |
| 2.6.0 | Rainmeter importer, nine skins, cards step aside when a skin draws | published | published |
| 2.6.1 | RYXO's own title bar | published | published |
| 2.6.2 | resize border for the undecorated window | published | published |
| 2.6.3 | the skins as one list, one switch per row | published | published |
| 2.6.6 | the desktop page itself is the list | published | published |
| 2.6.7 | the desktop themes as one list, one Apply per row; the empty box under Add removed (it was the import report label styled as a field) and the same leftover at the end of the taskbar card | published | published |
| 2.6.8 | per-theme wallpaper, optional, through the ten-second keep-or-revert countdown, with one-press restore and a pending marker written before the change | published | published |
| 2.6.9 | frame rate / frame time / 1% low from PresentMon (bundled, pinned by sha256, off by default) and the Afterburner reader (read only, never redistributed) | published | published |
| 2.7.0 | NVIDIA temperature, clocks, power, fan and limits read through NVML, with the graphics card as its own card | published | published |
| 2.8.0 | AMD through ADL2 (temperature, clocks, usage), plus the fan and power-limit card with the ten-second probation | published | published |
| 2.9.0 | a vendor-neutral GPU usage floor from the Windows performance counters, so a card with no vendor interface still reports a figure | published | published |
| 3.0.0 | Intel through IGCL, bound from Intel's published header, with the size and version fields the driver checks | published | published |
| 3.1.0 | clocks held at a figure through NVML's locked-clock calls, same probation, restored on demand, on timeout and after a crash | published | published |
| 3.2.0 | the strip over a game opens with fps, 1% low, frame time, GPU temperature and GPU clock, and the same list is one preset | published | published |
| 3.3.0 | the fan's percentage and its revolutions no longer print the same words: the second is "GPU fan speed" in all six tables, and the card refuses to reuse a label | published | published |

Public repo: `sunjinoo/mohamed-ryxo`. Private repo: `sunjinoo/mohamed-ryxo11th` (private, no personal label anywhere).

## How a build is made and proven (the working recipe, 30 Dec)

1. `echo "<version>" > app/version.txt` (one digit per field).
2. Build. **Do not build in /workspace**: it is an S3 mount and a full build there took 115 s+ and timed out; a clone in
   `/tmp` builds in ~16 s. The toolchain lives in `/tmp/tc` (Temurin 17.0.21.1+2, JavaFX 17.0.13 linux jars, the five
   library jars) and is fetched from api.adoptium.net and repo1.maven.org — see `build.sh` for the exact module list.
   `JH=/tmp/tc/jdk-17.0.21.1+2 JFX=/tmp/tc/jfx LIBS=/tmp/tc/libs bash build.sh`
3. Commit, push to branch `ci/lite-exe-2.5.6` on `sunjinoo/ryxo-ecosystem-link`. Every push starts `windows-exe`,
   `windows` and `study-windows`; `windows-exe` is the one that matters (~13-15 min, all three editions).
4. Download the **INFINITY** artifact (`ryxo-infinity-exe`) with the API token; ~855 MB, one curl with `-C -` does it.
5. Look at the pictures with `tools read`: `ryxo-window-infinity.png`, `ryxo-deskpage-infinity.png`,
   `ryxo-deskpage-infinity-bottom.png` (scrolled to the bottom), `ryxo-gamingpage-infinity.png`, `ryxo-desk-infinity.png`.
6. Publish: create the release as a draft in both repos, upload the three exes, then PATCH `{"draft":false}`. Upload with
   `--http1.1 -H "Expect:"`; without them an 852 MB upload stalls and times out.
7. Delete the downloaded artifact set from /tmp.

Token: `tools vault write-file --name "GitHub token - RYXO admin" --key password --return-channel app_chat`, path
`/home/sandbox/.vault/github-token-ryxo-admin-3cc359/password` (in the workspace box). Delete the copy after use.

Local page photographs without Windows: `Xvfb :9x -screen 0 1500x5000x24`, then
`java -Dprism.order=sw -cp build/ryxo.jar:<jfx>:<libs> com.dsx.ui.Main --profile-dir=/tmp/p --view=desktop
--snapshot=/tmp/s.png --snapshot-delay=8 --size=1280x4700 --exit-after-snapshot`. A very tall `--size` renders the whole
page in one frame, which is how the pages are checked without scrolling. Capture hooks (`-Ddsx.*`) need a test build
(`DSX_TEST_BUILD=1`), and a test build takes over two minutes here, so prefer the shipped build and the plain flags.

## What the product does now (relevant to the rest of the queue)

- `.../ui/views/DesktopView.java` — the desktop page. Order: skins, element colours, taskbar, wallpaper, surface,
  widgets, folders, rotation, desktop experience (preview, dwarf options, per-theme wallpaper switch, themes list),
  architect. `themeRow(...)` is the one-row-per-theme list; `applyThemeSpec(...)` is the one path that puts a theme on.
- `.../desktop/WallpaperService.java` — `takeOwnership`, `restorePrevious`, `owed`, plus the pending marker
  (`markPending`, `confirmPending`, `revertPending`, `recoverAtStartup`, called from `DsxApp.start`).
- `.../sensors/PresentMonProvider.java` — the four states, the stdout reader, the elevated CSV path. `found()` looks
  beside the jar and in `<jar dir>/tools`, which is where the package puts `PresentMon.exe`.
- `.../gaming/Afterburner.java` — reads an installed Afterburner: folder, version from its config, newest profile file,
  the overclock keys that profile carries, RTSS presence. Never bundled: Guru3D's own page says only Guru3D and MSI may
  distribute it.
- `.../ui/views/GamingView.java` — gaming page; the frame-rate card and the Afterburner card sit under the tiles.

## The stage list the owner set, and where it stands

1. GPU monitoring: done (2.7.0 NVIDIA, 2.8.0 AMD, 2.9.0 counters, 3.0.0 Intel).
2. Fan and power limit: done (2.8.0, with the probation).
3. Clock offsets: shipped as locked-clock ranges in 3.1.0. NVIDIA documents the pstate structures and
   `NvAPI_GPU_GetPstates20`, but the interface table that maps a name to the ID passed to `nvapi_QueryInterface` lists
   only getters (GetPstates20, GetAllClockFrequencies, GetOverclockStatus, GetCurrentPstate). There is no documented
   offset setter. Do not pass a guessed ID to a graphics driver.
4. The overlay: done in 3.2.0 (fps, 1% low, frame time, GPU temperature, GPU clock as the default rows).

## What is left, in the owner's order

1. **The dashboard's CPU cost.** Measured before this run: with the window open 318-327% of one core on a GPU-less
   runner, with only the desktop drawing 23-40% and ~470 MB. The one-second refresh is the debt. Untouched.
2. **The private build is byte-identical to the public one.** It only becomes "the better one" with extra third-party
   skins, which need per-skin licence permission. Do not bundle someone else's skin without one.
3. **The Afterburner proof.** The reader has only been exercised on a machine without Afterburner installed. The Windows
   run tries to fetch the installer from Guru3D's mirror (`ftp.nluug.nl`) and install it; that host was unreachable from
   the cloud browser and from the sandbox, so whether the runner can reach it is unknown until the run says so.
4. **Every vendor read and every write is still unproven.** No machine in reach has a GPU: the runner is Hyper-V Video,
   and the Linux box has none. What each release proves is that the package installs, starts, uninstalls, the cards draw,
   and every row states a reason instead of inventing a number. The first machine with a real card is the first proof.

## Environment facts worth not rediscovering

- The CI runner is Windows Server 2025 with **no GPU** (Microsoft Hyper-V Video), so JavaFX renders in software and CPU
  numbers there are an upper bound for the owner's machine. It has no desktop session, so a wallpaper change cannot be
  observed there.
- `%LOCALAPPDATA%\RYXO` holds both the program and the user data, so an uninstaller cannot remove the folder while the
  app is running — the run closes every instance before uninstalling.
- `app/resources/THIRD-PARTY-NOTICES.txt` and `packaging/windows/README.txt` are generated; `build.sh` rewrites their
  version line before the check.
- Translation tables are `app/resources/i18n/<code>.tsv` (English TAB translation). A new `T.t("...")` string must be
  added to all six tables or `tools/i18n-coverage.py` reports it falling back to English; `build.sh` does not run that
  check, so run it yourself before committing.
- PresentMon is pinned in `.github/workflows/windows-exe.yml` by size (980320) and sha256 (809c3396...845a).
