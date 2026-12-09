# Decisions taken without the owner

One line per decision, with the alternative rejected and why. Owner asleep from 07:20 on 9 December 2026 and every
pending decision delegated to the coordinating agent. Newest last.

1. Desktop layer paints into the empty WorkerW behind the icon host, never into the icon host itself. Rejected: painting into the WorkerW that carries SHELLDLL_DefView, which fights the icon list view for the same window. Why: the icons must stay Explorer's and stay clickable.

2. Two surfaces for the real desktop: the theme background behind the icons and click-through, and the dock and widgets in their own window at desktop level. Rejected: one click-through window, which makes widgets unclickable; and one interactive window over the icons, which steals their clicks. Why: a window behind the icon host receives no clicks at all on Windows, so interactivity and background cannot be the same window.

3. No injection into explorer.exe, no msstyles patching, no DWM hooking, whatever a competitor does. Rejected: StartAllBack, WindowBlinds and ExplorerPatcher style injection. Why: it breaks on Windows updates and is the behaviour Defender flags; the owner forbade bypassing Defender.

4. The real taskbar is set to auto-hide while a RYXO taskbar is active and restored exactly when it is turned off. Rejected: covering it with our own bar. Why: the roadmap forbids covering or disabling the taskbar, and a documented setting we undo is the only route that leaves the shell untouched.

5. Applying selected theme parts works on the theme that is running, not on a rebuild from the library. Rejected: rebuilding from the stored base theme. Why: a draft that has not been saved has no library entry, so a rebuild would refuse its own parts.

6. The desktop wallpaper is read and recorded at attach and detach, never written. Rejected: saving and restoring it on disable. Why: RYXO never changes it, so restoring would undo a wallpaper change the user made on purpose.
   **Superseded on 9 Dec** by the owner's ruling that the theme's background is the real desktop wallpaper. The record is still read, and it is now also written: saved once before the first change, put back when the switch goes off, on a plain close, at the next start after a run that was killed while holding it, and before an uninstall deletes the app. What the old entry was protecting is kept: RYXO never takes a buyer's picture away on a theme change alone, only while the desktop background switch is on.

7. Cursor and sound packs are in-app: image cursors per role, short generated audio per event, applied and reverted through the same parts path as the other theme parts. Rejected: changing the system cursor scheme or sound scheme. Why: that writes the user's Windows settings, is hard to undo, and would need approval for every switch.
- Layer paint surface: a screen-sized WorkerW if one appears, otherwise Progman itself when it covers the screen, otherwise refuse and name what was found. Rejected: refusing when only Progman exists - the runner's session hosts SHELLDLL_DefView and SysListView32 inside Progman with no background WorkerW, so the strict rule refused the one surface that exists. Progman also detected as the icon host now, and the layer is set to the bottom of Progman's z-order so the icons stay above it.
8. The desktop layer is on by default where it can exist, and an explicit off stays off. A desktop change made while the layer is closed rebuilds nothing and stores nothing; with the layer open it is rebuilt in place. Only the Settings switch writes ui.desktopLayer. Rejected: leaving it off until someone finds the switch, and rejected: letting a theme change switch it back on. Why: the owner's rule is that everything takes effect on the real desktop, so a fresh install has to show a themed desktop with no flag; but a person who turned the layer off made a choice that a later theme change must not undo.
