# DESKTOP STUDIO X - architecture principle

Set by the publisher on 7 December 2026, and it governs everything after it:

> Why would you build an app to change the app's own look? The app's job is to sit on the desktop and
> control Windows itself, the way a system-level customiser does. You do not open the app to see the change - you open the
> computer and the change is there. It runs in the background so the result stays visible, and when you
> close it from the background everything goes back to normal.

## What that means for the product

1. **The subject of the product is the operating system, not our windows.** Wallpaper, window frames,
   taskbar, the desktop widget layer and the accent/colour scheme of the shell are what DESKTOP STUDIO X
   changes. The app window is the control panel for those changes.
2. **The engine is unchanged.** Skin parameters, stylesheet generation, the widget host, the automation
   rules and the plugin API stay as built. What changes is what they are pointed at. The same `Theme`
   record that produces an in-app stylesheet also produces the parameters for the system layer, so a skin
   is one artefact that restyles both.
3. **Background by design.** The app runs from the tray. Closing the window leaves the system changes in
   place; quitting from the tray restores the system. Neither path needs a restart.
4. **Restore is part of the promise.** Every change to the system is reversible. State is captured before
   the first change, not after: a journal entry is written to disk before the call that mutates the
   system, and a restore pass reads that journal on quit and on the next start after a crash.
5. **The Windows layer is the centre of the product.** It is not a nice-to-have behind the store. It is
   built against the real Windows APIs, behind the capability interface (`PlatformInfo`), so the same UI
   drives it and every unsupported call reports unsupported instead of pretending.

## What is honest about it

The Windows layer cannot be executed on the machine this is built on. It is written in full, compiled,
and every function that touches a Windows API is marked **unverified on Windows** in the code and in the
UI until the publisher's Windows machine is available. The Linux implementation of the same capabilities
(wallpaper through gsettings, widget overlay through JavaFX) is the proof that the layer's shape and its
restore path work; it is not proof that the Windows calls work.

The rule for anything shown to the publisher: **fixed in source** and **fixed in the shipped build** are
different claims, and a Windows capture will always say which build produced it.

## Consequences for the order of work

The order is now:

1. Finish localisation (Arabic first, then the other seven languages).
2. The five missing themes.
3. Skin families, after a short plan sent to the publisher.
4. **The Windows integration layer**: state journal and restore first, then window frames, taskbar,
   wallpapers, the desktop widget layer, the tray lifecycle.
5. Installer for the full edition, with the CMD and PowerShell tooling.
6. Marketplace and SDK. These come after the system layer, not before it: the store around the product
   is worth nothing if the product does not change the system.

## Where the framing shows

- In the app: the Dashboard says what is currently applied to the system and offers the restore action;
  the Theme engine says "applied to the system" when a skin has been pushed to the shell, not only to our
  own window.
- On the site and in the docs: the first sentence is about the desktop, not about the app's own theme.
- In every report to the publisher: the system layer is described with its verification state attached.
