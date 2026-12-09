# Window chrome families

Thirty frames, one per entry, in `com.dsx.chrome`. A family is the outline, the title bar and the surface of a window
frame: the outline cuts the frame (chamfer, arch, notch, wave, hexagon, stepped, bracket and so on), the title bar is
where the name sits (rule, tab, plate, ribbon, chip, ledge, hairline, side strip, centred) and the surface is a
material (flat, matte, glass, frost, paper, metal, hatch, neon, pixel).

## What a family is applied to

Exactly what RYXO draws itself: the Start menu opened from this application's taskbar, and the sample windows on the
Window chrome page. No third-party window is touched, and nothing is injected into Explorer: `docs/DECISIONS.md`
items 1-3 stand.

## Which family a theme wears

Derived from the theme's own id, so the same theme opens in the same frame everywhere and nothing is written for a
theme nobody touched. Choosing another family for a theme stores that choice per theme in the settings file, and
"Back to this theme's own frame" drops the choice again.

## Proof

- `com.dsx.tools.ChromeFamilyTest`, 28 checks: thirty distinct families, no two sharing a frame, sixteen outlines,
  ten title treatments, nine materials, every outline inside the frame's own box, the derived family stable, a
  choice kept for its own theme only and surviving a restart.
- `docs/chrome-families-2026-12-09.png`: the page under Xvfb at 1500x2400, all thirty families rendered.
- `docs/start-menu-2026-12-09.png`: the Start menu opened from this application's own taskbar in a capture run,
  wearing the running theme's chrome family. The capture points the reader at a representative set of shortcuts
  (`-Ddsx.launcherDirs=`) so the picture shows the product rather than the build machine's own programs.
- `docs/files-page-2026-12-09.png`: the Files page (`-Ddsx.filesStart=` for the folder it opens).

## The Start menu

`com.dsx.desktop.StartMenu` is a real popup window, framed by the theme's chrome family. It lists what the machine
has, read from the system's own shortcuts: pinned entries first, then groups, then recents, then everything else,
with a search that flattens the sections because a search split into sections buries the match. The keyboard walks
the rows (arrows wrap at both ends, Enter launches, Esc closes) and a launch that fails states the reason instead of
disappearing. `com.dsx.tools.StartMenuModelTest` proves the ordering, the filtering and the keyboard walk with 27
checks and no window.

Capture runs set `-Ddsx.startMenuCapture=<file.png>`: the desktop surface opens the menu by itself and snapshots it,
because a popup is its own window and a snapshot of the main window can never contain it. In that mode the popup does
not auto-hide, because under Xvfb with no window manager it loses focus the moment it opens.

## The Files page and the "file lists" part

`com.dsx.ui.views.FilesView` lists a folder from `explorer/Explorer.java`: breadcrumb, back, forward, up, refresh, new
folder, sort by name, size, modified or kind with a direction, a filter field, and rows carrying size and date. A
folder that cannot be read states the reason the model returned; an empty folder says it is empty; a file opens with
the desktop's own handler and a machine that has none is told so rather than nothing happening.

`Theme.selectorFor("files")` used to return null, which made the "file lists" part refuse to apply anywhere. It now
maps to `.file-row, .file-list, .file-name, .file-kind`, so a full theme that carries the part restyles the list for
real. Single-part entries for "files" are still not generated in the library: the surface exists, the 312 per-part
entries for it do not yet.

## Where the Start menu reads applications from

`LauncherIndex.defaultDirs()`: on Windows the Start Menu shortcut folders under PROGRAMDATA (all users) and APPDATA
(this user), both walked to four levels; on Linux the four XDG application folders plus the Flatpak and Snap export
folders; on macOS /Applications, ~/Applications and /System/Applications. Only `.desktop`, `.app`, `.lnk` and `.url`
entries become rows, one per command.

When those folders are absent the scan returns an empty list and the menu says "No applications were found on this
machine." with no error and no invented rows; a filter with no match says the search matched nothing. Not read: the
registry uninstall keys, so a program that installed itself without a shortcut does not appear. That is a gap, not a
claim, and it is the row this belongs in on the evidence ledger.
