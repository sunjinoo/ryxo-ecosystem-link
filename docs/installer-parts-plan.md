# Installer: per-part theme install

His requirement: a theme is not all-or-nothing. A theme may change the screen, the desktop and the app
edges together, and the user must be able to take only the app edges, or only the desktop, or only one
part. Every theme's install page lists its parts individually, each independently selectable.

## What exists (verified in the source)

- `com/dsx/pkg/InstallerWindow.java` already ticks whole files. `filesStep()` (line 194) builds one row per
  `BundleInstaller.Found` - a checkbox, the role name, the file name and its size - and `updateTotal()`
  adds the ticked sizes into the running total. That machinery is reusable as-is.
- The package format already carries parts: `RyxoPackage.components()` (line 87) reads the manifest's
  `components` array, and `file(componentId)` returns one component's bytes in memory. So the parts are
  named in the package; nothing new has to be invented.
- `BundleInstaller.ROLES` is the whole-file role list (that is why his screen shows four rows: only four
  of the seven packages are built).

## The change

1. In `filesStep()`, when a found file is a package that parses, expand it: a parent row for the theme,
   then one child row per `RyxoPackage.Component` with its own name, its own byte size and its own tick.
   Parent tick = all children; unticking one child leaves the parent indeterminate.
2. Sizes per part come from the component bytes already in memory, so the running total stays a real
   measurement rather than an estimate.
3. `BundleInstaller.install(...)` takes the selected component ids and writes only those. A part that is
   not ticked is not written, and the finish step says what was installed and what was left out.
4. Defaults: a theme's own required parts are preselected, optional parts are offered but not forced.

## Order

Parts page first, then the three missing part packages so the screen shows the full set, then re-render at
phone width and desktop width and read both back before reporting.

## Note

`RyxoPackage.Component`'s exact fields (id, label, required flag, size) must be confirmed at the point of
use rather than assumed; the manifest is the source of truth for what a part is called.
