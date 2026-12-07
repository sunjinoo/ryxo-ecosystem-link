# The Windows integration layer

The layer that makes DESKTOP STUDIO X a desktop customiser rather than an app that restyles itself.
Everything here sits behind `PlatformInfo.capability(...)`, is called from the same UI as the Linux
implementation, and reports `unsupported` where Windows does not allow it.

**Verification state: written and compiled, not executed.** No Windows machine has been available. Every
function below is marked `unverified on Windows` in code until the publisher's machine is here. The Linux
implementation of the same capability keys is what has been run.

## 1. The state journal (built first, before any change)

`com.dsx.system.SystemJournal` - the reason this exists before the first mutation: whatever we change must
be reversible, and closing the app must put things back.

- Location: `<config>/system-state/journal.jsonl`, one JSON object per line, append-only.
- Entry: `{id, capability, target, before, applied_at, verify, restored_at}`.
- **Order of operations is fixed: append + fsync the entry, then mutate.** A crash between the two leaves
  a journal entry for a change that may not have happened; restoring a value that is already the current
  value is harmless. The reverse order would leave an unrestorable change.
- Restore runs the journal newest-first on quit from the tray, and on the next start if the previous
  process did not exit cleanly (a `clean-exit` marker is written on shutdown and cleared on start).
- Every entry carries `verify`: the read-back call that proves the restore took effect, so a restore is
  never assumed.

## 2. Wallpaper

- Apply: `SystemParametersInfoW(SPI_SETDESKWALLPAPER)` + the two registry values Explorer reads
  (`HKCU\Control Panel\Desktop`: `Wallpaper`, `WallpaperStyle`, `TileWallpaper`). Already implemented and
  run on Linux through the same interface (gsettings).
- Capture before: the three registry values plus the file path. Restore: write them back and re-issue
  `SPI_SETDESKWALLPAPER`.
- Per-monitor (`IDesktopWallpaper`, Windows 8+) is `PARTIALLY_SUPPORTED` and second in line.

## 3. Window frames (the Windhawk-style part, done legitimately)

DWM exposes per-window attributes we can set from our own process, with no DLL injection and no patching
of `explorer.exe`:

- `DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE=20, ...)` - dark or light frame.
- `DWMWA_BORDER_COLOR=34`, `DWMWA_CAPTION_COLOR=35`, `DWMWA_TEXT_COLOR=36` - frame, title bar and title
  text colour, Windows 11 22000+.
- Coverage: `EnumWindows` for the current top-level windows, plus `SetWinEventHook(EVENT_OBJECT_CREATE,
  EVENT_OBJECT_SHOW)` to catch windows opened later. Our process never enters another process.
- **Honest limitation:** DWM has no getter for the caption and border colours, so the previous value
  cannot be read. Restore therefore means *reset to the system default* (`DWMWA_COLOR_DEFAULT`,
  `0xFFFFFFFF`), which is what Windows itself shows when no app has set the attribute. The journal records
  `before: "system-default"` rather than inventing a colour it cannot read.
- Windows 10 before 22000 ignores 34-36; capability reported as `PARTIALLY_SUPPORTED` there, with the
  version check named in the UI.

## 4. Taskbar and shell colour

Legitimate surface only:

- Accent colour: `HKCU\Software\Microsoft\Windows\DWM` (`ColorizationColor`, `AccentColor`) and
  `HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize` (`ColorPrevalence`, `AppsUseLightTheme`).
- Taskbar position and most Windows 11 taskbar restyling: `UNSUPPORTED`, stated as such. Windows 11 does
  not expose it and third-party tools achieve it by patching `explorer.exe`, which we deliberately do not
  do.
- Applying an accent that Explorer only reads at start needs an Explorer restart. That is a user-initiated
  action with a warning, not something the app does silently. Journal entry written before the restart.

## 5. Desktop widget layer

The widgets are the visible half of "you open the computer and the change is there".

- Host: one borderless, transparent, always-on-top window with `WS_EX_TOOLWINDOW` (no taskbar button),
  optionally parented to the desktop's `WorkerW` so it sits behind the icons like a real desktop layer.
- Widgets keep running when the main window is closed to the tray: the widget host is owned by the
  background process, not by the main window.
- Positions persist across a restart: written to `<config>/widgets/layout.json` on every drag end and on
  shutdown, restored at start, and clamped to the current monitor bounds so a layout from a larger screen
  is not lost off-screen.
- Hidden automatically when a fullscreen application is in front (`fullscreen.detect`).

## 6. Tray lifecycle and restore

- Close button -> hide to tray, system changes stay applied.
- Quit from the tray -> journal restore pass -> exit. If a restore fails, the tray stays with an error and
  the journal keeps the entry for the next start.
- Crash or kill -> next start detects the missing `clean-exit` marker and offers to restore before showing
  the window.

## What can and cannot be proven here

| Item | On this machine |
| --- | --- |
| Compiles against JNA, all Windows calls | yes |
| Journal, restore order, crash recovery | yes (exercised with a Linux wallpaper capability) |
| Widget host, positions, tray lifecycle | yes (Linux) |
| `SystemParametersInfoW`, DWM attributes, registry writes, `SetWinEventHook` | **unverified on Windows** |
| Explorer restart path | **unverified on Windows** |

## Test plan for the day the Windows machine arrives

1. Journal: change wallpaper, kill the process, restart, confirm the restore prompt and the restored image.
2. Window frames: apply a skin, open a new window after applying, confirm it is caught by the hook;
   quit, confirm frames return to the Windows default.
3. Taskbar: apply accent, confirm the value in Settings > Personalisation matches; restore.
4. Widgets: drag, close to tray, restart, confirm positions; start a fullscreen game, confirm they hide.
5. Full quit: confirm every journal entry is restored and the journal is empty.
