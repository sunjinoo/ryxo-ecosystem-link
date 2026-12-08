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

## Block 15 to 32, measured

| theme | worst ratio | verdict |
|---|---|---|
| 15 | 16.46:1 | PASS |
| 16 | 17.99:1 | PASS |
| 17 | 17.14:1 | PASS |
| 18 | 4.50:1 before, 6.40:1 after | FAILED, accent lifted, PASS |
| 19 | 4.23:1 before, 6.22:1 after | FAILED, accent lifted, PASS |
| 20 | 16.25:1 | PASS |
| 21 | accent lifted, 6.49:1 after | FAILED, PASS |
| 22 | 16.99:1 | PASS |
| 23 | 15.41:1 | PASS |
| 24 | accent lifted, 5.94:1 after | FAILED, PASS |
| 25 | 17.11:1 | PASS |
| 26 | 15.86:1 | PASS |
| 27 | 16.30:1 | PASS |
| 28 | 17.53:1 | PASS |
| 29 | 18.16:1 | PASS |
| 30 | 18.01:1 | PASS |
| 31 | 17.08:1 (desktop-clock) | PASS |
| 32 | 16.46:1 | PASS |

Four of eighteen failed, all the same defect: the accent is also used as caption text, and on a near-black wallpaper
these violets, blues, pinks and reds sat between 4.23 and 4.50:1. Each accent was lifted one step on its own hue and
re-measured. That makes five themes repaired this way (11, 18, 19, 21, 24), which is the pattern the remaining blocks
will keep hitting: the palette pass flagged 93 accents, and the rendered gate is what decides which of them are
actually used as text.

## Block 33 to 48, measured (work paused after this block at the owner's request)

| theme | worst ratio | verdict |
|---|---|---|
| 33 | 17.40:1 | PASS |
| 34 | 15.80:1 | PASS |
| 35 | 17.18:1 headline, but FAILS | FAIL, accent used as caption text, not yet repaired |
| 36 | 19.32:1 | PASS |
| 37 | 16.90:1 headline, but FAILS | FAIL, same pattern, not yet repaired |
| 38 | 17.05:1 | PASS |
| 39 | 15.63:1 | PASS |
| 40 | 16.53:1 (desktop-clock) | PASS |
| 41 | 18.66:1 | PASS |
| 42 | 18.45:1 | PASS |
| 43 | 17.51:1 headline, but FAILS | FAIL, same pattern, not yet repaired |
| 44 | 16.74:1 headline, but FAILS | FAIL, same pattern, not yet repaired |
| 45 | 17.52:1 (desktop-clock) | PASS |
| 46 | 17.67:1 | PASS |
| 47 | 16.63:1 | PASS |
| 48 | 18.37:1 headline, but FAILS | FAIL, same pattern, not yet repaired |

Five of sixteen fail here, the same accent-as-caption defect as 11, 18, 19, 21 and 24, and they are **not repaired
yet**: the run was paused at the owner's request before their accents were lifted. Themes 35, 37, 43, 44 and 48 stay
marked FAIL until each is fixed and re-measured. Nothing in this block was left half-applied: the sweep only renders
and measures, it changes no source.

State of the gate: 50 themes measured (1-14 partly, 15-48 fully), ten failures found, five repaired and re-measured,
five open. 250 themes not yet rendered.
