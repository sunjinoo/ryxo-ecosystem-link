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
