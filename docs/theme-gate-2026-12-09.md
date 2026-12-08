# Rendered-pixel gate over the 300 themes — progress, 9 December 2026

This is the second half of Part 3A: the palette pass (`docs/theme-contrast-2026-12-09.md`) proves the colours can
carry readable text; this gate renders the theme and measures every painted element against the pixels behind it.

## How it runs

`tools/theme-sweep.py --from N --to M --workers 2 --delay 4` renders each theme in its own X display at 1000x1200,
dumps the painted-node rectangles, and measures per-element contrast at the internal 5.5:1 floor. `tools/theme-check.sh N`
prints the full per-element report for one theme.

Cost measured here: with six workers on this box the renders contend and time out at 90 s each; with two workers four
themes complete in 21 s, about five seconds of wall time per theme. The whole catalogue is therefore roughly
25 minutes of gate time, to be run in blocks.

## Measured so far

| theme | name | worst ratio | verdict |
|---|---|---|---|
| 11 | Singularity | 4.15:1 before, 6.02:1 after | FAILED, fixed, re-measured PASS |
| 12 | Digital Frontier | 16.99:1 | PASS |
| 13 | Titanium Pulse | 16.99:1 | PASS |
| 14 | HoloSphere | 16.40:1 | PASS |

## Defect found by the gate

Theme 11 "Singularity" drew a widget caption in its accent `#8B5CF6` on a near-black wallpaper: 4.15:1, below the
floor, on a real rendered element. The palette pass had flagged the accent as one of 93 below 5.5:1 and could not
say whether any of them was actually used as text; the rendered gate answered it for this one. The accent is now
`#A78BFA`, the same hue lifted one step, and the theme measures 6.02:1.

That is the shape of the work still to do: the remaining 286 themes have to be rendered, and each accent that is used
as text has to be checked the same way rather than darkened on a ratio alone.

## Not yet measured

Themes 1-10 were started in an earlier block and their renders completed for 1-4, but that block was cut before its
summary lines were captured, so they are not recorded here. They will be re-measured with the rest rather than
claimed.
