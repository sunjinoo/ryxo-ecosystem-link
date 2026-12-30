# RYXO — state for whoever continues

Written 30 Dec 2026, 10:47 Cairo, by the task agent that expires 12:13 Cairo. Everything below was verified by a run
and a photograph, not by reading code.

## What is published

Both repos carry the same files under the same release name («محمد ريكسو ديسكتوب <version> - exe download»):

| version | what changed | public | private |
| --- | --- | --- | --- |
| 2.5.12 | nine? no — the first skins release (four skins, taskbar switches, keep-or-revert) | published | — |
| 2.6.0 | Rainmeter importer + nine skins + cards step aside when a skin draws | published | published |
| 2.6.1 | RYXO's own title bar | published | published |
| 2.6.2 | window resize border for the undecorated window | published | published |
| 2.6.3 | skins as one list, one switch per row | published | published |
| 2.6.6 | the desktop page itself is the list | published | published |

Public repo: `sunjinoo/mohamed-ryxo`. Private repo: `sunjinoo/mohamed-ryxo11th` (private, no personal label anywhere).
2.5.5 (9 assets), 2.5.6 and 2.5.12 untouched. 2.6.4 and 2.6.5 were test-harness fixes and were never released.

## How a build is made and proven (the working recipe)

1. `echo "<version>" > app/version.txt` (one digit per field — the owner's rule; 2.5.12 is the last two-digit one).
2. `JH=/tmp/tc/jdk-17.0.21.1+2 JFX=/tmp/tc/jfx LIBS=/tmp/tc/libs bash build.sh` — it regenerates the notices and runs
   the version check, so run it before committing or the CI fails on a stale generated file.
3. Commit, push to branch `ci/lite-exe-2.5.6` on `sunjinoo/ryxo-ecosystem-link`.
4. Wait for the `windows-exe` workflow (~13 min), then download the **INFINITY** artifact into /tmp with
   `curl -C -` resumed across calls (854 MB, needs several 115 s calls).
5. Look at the pictures with `tools read`: `ryxo-window-infinity.png` (app), `ryxo-deskpage-infinity.png` (desktop page),
   `ryxo-desk-infinity.png` (the desktop itself with the skins, photographed after minimising the window).
6. Publish: create the release as a draft, upload the three `RYXO-Setup-<v>-{infinity,max,lite}.exe`, then PATCH
   `{"draft":false}`. Uploads of the 852 MB infinity file often need a retry.
7. Delete the downloaded artifact set from /tmp.

Token: `tools vault write-file --name "GitHub token - RYXO admin" --key password --return-channel app_chat`, path
`/home/sandbox/.vault/github-token-ryxo-admin-3cc359/password`. Delete the copy after use. It has `delete_repo`, `repo`,
`workflow`, `write:packages`.

## What the product does now (relevant to the remaining work)

- `app/src/main/java/com/dsx/skins/DesktopSkin.java` — parser for our text skin format (`.ryxskin`).
- `.../skins/SkinView.java` — JavaFX renderer: String, Bar and **Image** meters; a skin may carry a rounded panel colour.
- `.../skins/RainmeterImport.java` — converts a Rainmeter .ini to our format; refuses plugins, Lua, WebParser, PerfMon,
  Shape/Rotator/Line/Histogram/Roundline/Bitmap, TransformationMatrix, Container, !bangs, with a named reason.
- `.../skins/SkinImporter.java` — reads a `.ini` or a `.rmskin` (zip), writes `skins/desktop/imported/<name>/skin.ryxskin`
  plus the pictures it draws.
- `.../desktop/DesktopExperience.java` — draws the skins on the desktop layer. `buildTextSkins()` seeds and draws the nine
  shipped skins (honouring `desktop.skin.<name>.on`), `buildImportedSkins()` draws the imported ones; placement is a
  column clear of the icon grid (`ICON_COLUMN = 104`) that wraps at the bottom; a saved position wins.
  When any skin is on, the theme's own cards hide (`desktop.skins.replaceCards`, applied in `setSurface`, which runs
  after the constructor — that ordering matters).
- `.../win/WindowsTuning.java` — taskbar clock format and taskbar look through registry values Windows owns, with a
  base record (for switching off) and a last record plus a pending marker (for the ten-second keep-or-revert). The app
  reverts an unconfirmed change at startup (`DsxApp.start` → `recoverAtStartup`).
- `.../ui/ChromeBar.java` — the undecorated window's title bar and its eight resize strips.
- `.../ui/views/DesktopView.java` — the desktop page. Order today: skins, element colours, taskbar, wallpaper, surface,
  widgets, folders, rotation, experience, architect.

## What is left, in the owner's order

1. **Themes as one list** (the same shape as the skins list): a row per theme with one Apply action, keeping the preview.
2. **Per-theme wallpaper, optional.** Our 275 themes already draw their own backgrounds at build time, so the honest
   implementation is a per-theme switch that applies the theme's own picture as the Windows wallpaper through the same
   ten-second confirm, with the owner's own wallpaper restored in one press (`WallpaperService` already exists;
   the previous wallpaper is in `HKCU\Control Panel\Desktop\Wallpaper`).
3. **Game-mode FPS** — PresentMon/ETW. PresentMon is a separate binary; the realistic route is to bundle it as an
   optional component the app starts for the foreground game and reads its CSV, with the switch off by default and the
   measured cost reported. FPS, frame time and 1% low.
4. **Afterburner** — fetch from Guru3D's own download page in the cloud browser (scripted fetches get 403; do not take a
   mirror), install on the Windows run, photograph it, read its profiles and overlay config, compare with PresentMon.
5. **The dashboard's CPU cost.** Measured: with the window open **318-327% of one core** on a GPU-less runner (software
   rendering), with only the desktop drawing **23-40%** and ~470 MB. The dashboard's one-second refresh is the debt.
6. **Unidentified square.** The 2.6.6 desktop-page photograph shows a small empty checkbox under the Add button. It is
   NOT in the skins card (checked the code). Either it is the first control of the ELEMENT COLOURS card below, or
   something else — photograph the page scrolled before changing anything.
7. **The private build is byte-identical to the public one.** It only becomes "the better one" when it carries extra
   third-party skins, and that needs per-skin licence permission or the importer reading the owner's own downloads.
   Do not bundle someone else's skin without a licence that allows it, even privately — and never publish those publicly.

## Environment facts worth not rediscovering

- The CI runner is Windows Server 2025 with **no GPU** (Microsoft Hyper-V Video), so JavaFX renders in software and CPU
  numbers there are an upper bound for the owner's machine.
- `%LOCALAPPDATA%\RYXO` holds both the program and the user data (settings, skins, logs), so an uninstaller cannot remove
  the folder while the app is running — the run must close every instance before uninstalling.
- `app/resources/THIRD-PARTY-NOTICES.txt` and `packaging/windows/README.txt` are generated; `build.sh` rewrites their
  version line before the check.
- `app/version.txt` checked out with CRLF broke the build twice; all readers now strip `\r` as well as `\n`.
- The workflow photographs: installer pages, the app window, the app window late, the desktop after install, the desktop
  with the skins (window minimised), and the desktop page (`--view=desktop`).
