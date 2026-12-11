# Command line

Everything RYXO does with the desktop background can be done from a command line, without a window, so a buyer can
script it and a measurement can read the registry with nothing of ours running.

The supported surface is what `RYXO --help` prints (`--profile-dir`, `--data`, `--ai-peer`, `--help`) together with the
theme and background commands in this document (`--apply-theme`, `--desktop-theme`, `--skin`, `--restore-wallpaper`).
The rest of the flags in the launcher (`--snapshot=`, `--view=`, `--sweep-*`, `--exit-after-snapshot`) are capture and
test hooks, not a supported surface, and a developer switch written as `-Ddsx.<name>` is read only in a test build.

## How a command reaches the app

The package is started through `Ryxo.cmd` (the Start menu shortcut points at it), which hands every argument on to the
app, so `Ryxo.cmd --apply-theme=07` is the whole invocation. `Ryxo.cmd` starts the app and returns, so a script that
reads the registry afterwards should let a second or two pass, or wait for the process it started.

Without the launcher, from the install folder:

    runtime\bin\java.exe -Dfile.encoding=UTF-8 -cp "lib\*" com.dsx.ui.Main --apply-theme=07

## `--apply-theme=<key>`

Puts a desktop theme's own background on the real desktop and leaves it there.

- `<key>` is the desktop theme's two-digit number, the number in the theme's own name (`07`, `104`). A single digit is
  accepted as written: `--apply-theme=7` means `07`.
- It also records the theme as the chosen desktop theme, the same setting the Desktop page writes, so the next start
  shows that theme rather than the one that was there before.
- It only works while the desktop background switch is on. A command line does not overrule a switch the buyer turned
  off: with the switch off it sets nothing and says so.
- It leaves the background in place when it exits. That is the point: a measurement can then read
  `HKCU\Control Panel\Desktop` with no RYXO process running. The wallpaper that was there before the first RYXO
  background is written down once, in `%APPDATA%\Ryxo\wallpaper-backup.txt`, and is never overwritten while RYXO is
  holding it.

Exit codes: `0` the background is set, `1` the package has no background for that theme or Windows refused the change,
`2` the desktop background switch is off, `3` no desktop theme carries that key. Every run writes what it did to
`%APPDATA%\Ryxo\logs\ryxo.log`, including what `SystemParametersInfo` returned and the system's own error code.

## `--desktop-theme=<key>` and `-Ddsx.desktopTheme=<key>`

Opens the app with a desktop theme chosen, so the theme's own wallpaper is on the real Windows desktop and the dock and
the widgets are up, with no click anywhere. This is the form a capture run uses for the 300 desktop themes.

- `<key>` is the theme's two-digit number or the number in its own name: `--desktop-theme=09`, `--desktop-theme=9`,
  `--desktop-theme=104`. The JVM form, `-Ddsx.desktopTheme=9`, does the same in a test build only: a shipped build
  ignores it and opens on the recorded theme.
- It writes the same setting the Desktop page writes, `desktop.experience.theme`, and saves it, so the choice survives
  closing and reopening the app.
- A key this build does not carry writes nothing, changes nothing and puts an error line in the log naming the key.
- It is a desktop theme only. It never changes the application's skin.

## `--skin=<id>`

Opens the app with an application skin chosen, for the 20 application skins (`ryxo-nexus`, `msi-overdrive`,
`arctic-minimal`, ...) or any theme-engine interface theme by its own id (`arctic-white`, ...). It changes the RYXO
interface only: no wallpaper, no dock, no widgets. An id this build does not carry is reported and changes nothing.

The JVM form, `-Ddsx.skin=<id>`, does the same in a test build only: a shipped build ignores it, so a stray `-D` or a
`JAVA_TOOL_OPTIONS` cannot change what a buyer sees. The command-line form above is the supported route.

## `-Ddsx.detail=<key>` (test build only)

A developer switch: a shipped build ignores it, and this is the one place it is written down so a capture run can find
it. In a test build it opens one entry's own page at start. A desktop theme key (two digits or the plain number) opens the Desktop page with
that theme selected; an interface theme or skin id opens that skin's detail page in the Theme Engine. It used to accept
only a skin id, so a desktop theme key resolved to nothing.

## `--profile-dir=DIR`

Keeps this run's settings, logs, vault, AI pin and ecosystem pair record in one folder, instead of the per-user folder
the app would use. It names a parent, not the profile itself: `--profile-dir=D:\ryxo-test` keeps the profile in
`D:\ryxo-test\data`, and the same rule holds on every platform. Both apps have to be started with the same value to see
each other, which is what the link's own refusal says when they do not: two apps on different folders cannot read each
other's pair record. It changes only where this run keeps its files, never what the app trusts.

## `--data=DIR`

Keeps this run's whole profile in `DIR` itself, with no `data` folder under it: the portable form, for a run from a USB
stick. It is the same statement as `--profile-dir` under the other name, so a script picks one and not both.

## `--ai-peer=HOST[:PORT]`

Aims the RYXO AI contract at that address instead of `127.0.0.1:47211`. It changes where the app looks, not what it
trusts: the peer still has to prove the identity pinned on this desktop before anything is accepted. A value the app
cannot parse is logged and the default address is used.

## `--help`

Prints the flag list above and exits `0`.

## `--restore-wallpaper`

Puts back the wallpaper RYXO found, with the fit mode it had, and forgets it. Nothing happens, and nothing is
reported as a failure, when RYXO is not holding a wallpaper. The uninstaller runs this before it removes the app, so
removing RYXO never leaves the buyer's desktop wearing a background with nothing left to switch it off.

Exit code: `0` when the wallpaper is back or none was owed, `1` when one was owed and could not be put back.

## Closing the app cleanly

A plain close hands the buyer's own wallpaper back: RYXO holds the background only while it is running, and a run that
was killed leaves the backup file for the next start to settle.

- Main window title: `Ryxo - <Edition> Edition 2.0.0`, for example `Ryxo - Infinity Edition 2.0.0`.
- Window class: `GlassWndClass-3`, which is the class every JavaFX window in this app carries, so the title is what
  tells the main window from the desktop layer (`RYXO Desktop Layer`), the dock (`RYXO Desktop Dock`) and the widgets
  (`RYXO Desktop Widgets`).
- Closing the window keeps RYXO running in the notification area when `ui.closeToTray` is on, which is the default
  while a notification area exists. A close that is meant to end the app needs that setting off, or the exit from the
  tray menu. Both paths run the same teardown, so both hand the wallpaper back.
