# The Windows installer

One file, `installer.cmd`. No administrator rights, no editing, nothing to unzip by hand. It is written for the buyer
who has never installed this program: double-click it, pick an edition, and the desktop is ready.

## What it offers

| Menu | Edition | What the buyer gets |
|---|---|---|
| 1 | Lite | The desktop, its editors and its pages |
| 2 | Max | Lite plus gaming mode and its pages |
| 3 | Infinity | Everything: every page and editor, every theme and skin, Icon Studio, the widget studio, Mod Forge, window effects |
| 4 | Uninstall | Removes the installation (see below) |
| 5 | Check | What is installed here, which edition, and which editions this copy can install |

An edition is listed only when this copy of the installer carries both its file name and its checksum. An edition that
is missing from the stamped file is not listed at all, so the menu can never offer a download that would fail or a
package that cannot be verified.

## Where it installs

`%LOCALAPPDATA%\Ryxo`, that is `C:\Users\<name>\AppData\Local\Ryxo`. Per user, no elevation. Settings and the
wallpaper backup live beside it in `%APPDATA%\Ryxo` and survive an uninstall.

The package is downloaded to `%TEMP%`, checked against the published SHA-256, unpacked into
`%LOCALAPPDATA%\Ryxo-staging`, and only moved into place once it is complete and verified. A download that does not
match its checksum is deleted and nothing is installed. An existing installation is moved aside and put back if the new
one cannot be moved into place.

## The Start menu entry

The entry is named **Ryxo**: `%APPDATA%\Microsoft\Windows\Start Menu\Programs\Ryxo.lnk`, pointing at
`%LOCALAPPDATA%\Ryxo\Ryxo.cmd` with the product icon and the install folder as its working directory. A desktop
shortcut is not created, so the buyer's desktop is left as it is. The app also writes itself into
`HKCU\Software\Microsoft\Windows\CurrentVersion\Run` as `Ryxo`, so the desktop is customised when the PC opens; the
app's own Settings - Startup switch removes that entry.

## Add or remove programs

Installing writes one entry under
`HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\Ryxo`:

- Display name: `Ryxo 2.0.0 (Lite)`, `Ryxo 2.0.0 (Max)` or `Ryxo 2.0.0 (Infinity)`, whichever was installed
- Version `2.0.0`, publisher `Mohamed.A.F`, install location, the product icon
- `UninstallString`: `"<install folder>\installer.cmd" /uninstall`

So yes: **Add or remove programs runs the same removal the menu does, including the process-id stop.** The entry runs
a copy of the installer that the install itself put in the install folder, because that command has to exist on disk.
`/uninstall` asks nothing beyond the confirmation Windows has already shown, then:

1. Stops the running copy, by the process id the app wrote to `%APPDATA%\Ryxo\desktop-layer.pid`, and only when that
   id is a number and the process holding it is `java.exe` or `javaw.exe`. With no pid file, or a pid that is not a
   running Java process, nothing is killed and it says `No running copy to stop`.
2. Hands the buyer's own wallpaper back, if RYXO is holding it, by running the app once with `--restore-wallpaper`
   while the app is still on disk.
3. Deletes the Run entry, the Start menu shortcut, the desktop shortcut if one was ever made, the Add or remove entry
   and the install folder. Settings in `%APPDATA%\Ryxo` are kept.

A batch file cannot delete the folder it is being read from, and Add or remove programs runs the copy that lives inside
the install folder. When that is the case the entry hands the work to a copy in `%TEMP%` and exits, so the folder is
free by the time it is removed.

## How it is stamped

`packaging/build-cmd-installer.sh` writes `dist/installer.cmd` from `packaging/windows/installer.cmd`, taking the file
name and the checksum of each edition from a `SHA256SUMS.txt` and never from a hand-typed list. For a release it is
stamped against the release's own file, so the installer offers exactly what is downloadable:

    curl -fsSL https://github.com/sunjinoo/ryxo-downloads/releases/download/v2.0.0/SHA256SUMS.txt \
      -o /tmp/published-SHA256SUMS.txt
    SUMS_FILE=/tmp/published-SHA256SUMS.txt packaging/build-cmd-installer.sh

A placeholder left unstamped is an error, not a warning: the stamp fails rather than shipping a literal `__MAX_SHA__`.

## Where the buyer gets it

The stamped file is published as an asset on the same release that carries the packages:
`https://github.com/sunjinoo/ryxo-downloads/releases/download/v2.0.0/installer.cmd`.

The address it is meant to live at is `https://dsx-downloads.surge.sh/installer.cmd`. Nothing in this environment can
publish there: there are no surge credentials (no token in the environment, no `~/.netrc`, no surge install, no deploy
step in the repo's workflows). Until it is uploaded, that address returns 404 and the release asset above is the only
working link.

## Not tested

The install, the Add or remove entry and the removal have never run on Windows from this box. The script has been read
and checked (every `goto` target exists, one label each, no unstamped placeholder), and its stamped copy has been
downloaded back and read, but a real install on a real Windows machine is the runner's measurement.
