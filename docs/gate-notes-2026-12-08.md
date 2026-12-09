# Theme gate notes, 2026-12-08 late

## The gate was measuring nodes nobody can see

`-Ddsx.debug.rects` wrote a rect line for every node in the walk, and the walk called the writer once per node, so
one 1000x1200 snapshot held 21,279 lines for twelve widgets: 519 copies of the same geometry. The measurement then
walked every duplicate, which is why a theme took minutes and why a sweep chunk could not finish inside one command.
Worse, the writer included nodes from the second desktop experience in the window, which lays its widgets out at 0,0
while it is not shown, so captions were measured over flat sidebar pixels and read 1.00:1, 1.17:1, 1.31:1.

Fixed in `DsxApp.writeRects`/`dumpBounds`: the writer runs once per snapshot and only for nodes that are painted (it
and every ancestor visible, opacity above zero, a box of at least 4px that intersects the window). `theme-legibility.py`
also drops repeated geometry, which is now belt and braces rather than the fix.

Consequence: **every number measured before commit cf6686c is void**, including the 22 must-fix list reported to the
publisher. The sweep was restarted from theme 1 against the corrected gate.

## Still open: the right-hand column leaves the window at 1000px

Themes 4 (DASHBOARD_SPLIT) and 17 both fail on the caption of the top-right card, at x=764 with a 252px card, in a
window 978px wide: the card ends 38px past the window edge and the caption is cut, so it measures 1.00-1.13:1.

`column()` now takes a share of the width (0.24 of the experience width, floor 252, ceiling 518) instead of a fixed
518, and the pane carries a clip so nothing can draw over the sidebar. That fixed the left-hand overflow (theme 98
went from 1.17:1 to 11.71:1), but the right-hand row is still wider than the pane by about 68px, so the card's right
edge is off-window. The row is clock plus column; something in the clock's centring box is wider than its 300px face.
Next step: measure the row's children widths at 1000px and let the clock's box shrink, rather than shrinking the
column further.

## Second measurement bug, still open: the snapshot is not the scene

The app enforces a minimum window width, so `--size=1000x1200` produced a 1000x1200 image of a scene that is
actually 1080x1200 (the debug dump prints `BOUNDS window=... width:1080.0`). Rect coordinates are in scene space, so
every rect near the right edge was sampled from the wrong pixels or from outside the image. Themes 4 and 17 fail on
the top-right card's caption at x=764 for this reason; the crop of that card shows the caption drawn and legible.

Two changes made: the gate now renders at 1280x1000, and the measurement skips any rect that runs past the captured
image. Neither cleared themes 4 and 17, so there is a third thing to find, and the next step is precise: render one
of those themes, crop the image exactly at the failing rect's coordinates, and look at the pixels the gate sampled.
Do not change any theme's drawing until that crop shows what the gate is actually measuring.

## Third and real cause: an empty caption box was being measured

Cropping the exact failing rect (964,218 27x14 on theme 4) showed a flat card surface with no text in it: the date
card carried an empty caption label, and the gate measured the empty box and called it 1.13:1. Two fixes: the app no
longer draws a caption label whose text is blank, and the measurement skips any box with no luminance spread, counting
it rather than passing or failing it.

After that, theme 4 measures 9.99:1 and theme 17 measures 6.08:1, both passing. Every reading taken before this
commit is void; the sweep restarts from theme 1 at 1280x1000 with this gate.
