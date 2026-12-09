# The four studios: what each one actually does

Checked against the source and the headless programs, not against the page copy.
The question each row answers is the publisher's: when a person uses this studio,
does the thing it controls change?

| Studio | Page | Writes | Consumed by | Status |
| --- | --- | --- | --- | --- |
| Layout studio | `StudioView` | `settings["studio.layout"]`, `layouts/<name>.json`, `layouts/layout.json` | only itself (`StudioView` reads it back) | **SAVES, NOTHING DRAWS IT** |
| Icon studio | `IconStudioView` | a real PNG through `ImageIO.write(design.render(size), "png", out)` | the file the person saves | writes a real file; check whether it can be applied to a shortcut |
| Widget studio | `WidgetStudioView` + `com.dsx.widgets.WidgetStudio` | the same widget records the desktop draws, through `ctx.widgets.save()` | `WidgetHost` on the desktop | working; rules covered by `WidgetStudioTest` (resize by kind, remove, too-small screen) |
| Desktop architect | `DesktopView` + `com.dsx.desktop.DesktopArchitect` | theme and desktop choices through the settings the desktop reads | `DesktopExperience` | rules covered by `DesktopArchitectTest`, 21 checks |

## Headless evidence, run tonight against `build/ryxo.jar`

- `com.dsx.tools.WidgetStudioTest` - ALL PASS (resizing by kind reaches every widget of that kind; removing takes it off the desktop; a screen too small reports how many it placed and why).
- `com.dsx.tools.DesktopArchitectTest` - ALL PASS (21 checks).
- `com.dsx.tools.WidgetMenuTest` - ALL PASS (pinned, pass-through and kind survive a save and reload).

## The gap that matters

The layout studio is the one that fails the publisher's test. `settings["studio.layout"]`
is written by `StudioView` at line 386 and read back only by `StudioView` at line 394;
nothing in `DesktopExperience`, `WidgetHost` or the desktop views reads it, and
`layouts/*.json` is not read anywhere else in the tree either. So a person can arrange
panels, snap them to the grid, undo, redo, save a named layout and export it, and the
desktop does not change. That is a studio that saves a file rather than a studio that
lays out the desktop.

Two honest ways to close it, and they are not equivalent:

1. Make the desktop draw the saved layout - the panels in `studio.layout` become the
   arrangement the desktop actually uses, with the widget host reading positions from it.
   This is the one that makes it a working tool.
2. State on the page that a layout is a file to be applied elsewhere - honest, and still
   not a tool that does the thing the publisher asked for.

Taking route 1. It is a real change to `DesktopExperience`/`WidgetHost`, not a label, and
it needs the same restart-persistence check the brief asks for ("widget positions restored
after restart").

## Closed, 03:40

The layout studio now edits the real widgets instead of a private drawing.

- The canvas is built from `ctx.widgets.widgets()` on show and rebuilt whenever the widget list changes
  (`WidgetHost.addListener`), so it cannot show a desktop that is not there. The canvas is the primary screen drawn
  to scale, so a panel's position is the widget's position.
- Dragging a panel writes the widget record and re-seats the open window (`WidgetHost.reseat`), so the change is on
  screen at once. `Apply to the desktop` does the same for the whole canvas; add, remove and duplicate act on real
  widgets.
- The mapping lives in one place, `WidgetHost.applyRects`, and the page and `LayoutStudioTest` call the same method.
  Six checks: a moved panel moves the widget; a widget not in the layout is left alone; applying twice changes
  nothing the second time; a panel dragged past the edge lands on the screen; a layout naming a gone widget changes
  nothing; resizing a panel resizes the widget. It runs in `selftest.sh` after `WidgetStudioTest`.
- Two startup defects were behind the blank canvas, and both are fixed: widgets were loaded *after* the first view
  was shown, and `openAll()` never announced the widgets it opened. Both now happen before or announce to the pages.

The icon studio was in the build but had no way in: `Shell` had no rail entry for it, and `PAGE_CAPABILITY` listed
`icons` while the page's id is `iconstudio`, so its Infinity-only capability was never applied. Both fixed; the page
is now reachable, titled, and its `.ico` export and "Apply this icon" path are the ones `IconApplyTest` exercises.

The widget studio lists the widgets that are really on the desktop with their sizes and switches, and the desktop
architect's 21 checks pass. Visual evidence: `/downloads/studio-live.png` (canvas showing three real widgets at their
real positions), `/downloads/widgetstudio-live.png`, `/downloads/iconstudio-title.png`.
