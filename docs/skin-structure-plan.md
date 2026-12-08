# Skin structure: making a skin change the app's form, not its colours

His verdict on the first twenty: they all look alike. Changing shape, colour and width is not enough;
the app's own form has to change. This is the plan for that, written down so the next run starts here.

## What exists today

- `com/dsx/appskin/AppSkin.java` already carries a `structure(card, nav, header, hero)` builder
  (line ~472) plus `shape(radius, glow, padding)` and `type(size, title)`. The structure values are
  emitted as CSS strings only, so a "different structure" today means a different border radius and
  padding. That is the defect he named.
- Cards are built in `com/dsx/ui/components/Card.java`; metrics are drawn in
  `com/dsx/ui/views/DashboardView.java`; the rail and header are in `com/dsx/ui/Shell.java`.
- `SkinText.paint(node, skin, darkMode)` sets inline text colours from the palette; that stays.

## The five axes to add to the skin contract

1. `CardForm`: ROUNDED, PILL, CIRCLE_CLUSTER, FRAMED (header bar + body), SHEET (borderless, hairline rule).
2. `MetricForm`: BAR, RADIAL_GAUGE, FIGURE_DELTA, DOT_MATRIX, TICKER, RING.
   Each draws the same number a different way; the number is real data either way.
3. `ControlForm`: CIRCLE_ICON, PILL, SQUARE_BEVEL, TEXT_UNDERLINE.
4. `TypeForm`: family + weight + size scale + letter spacing, per skin, not one scale tinted.
5. `LayoutForm`: SINGLE_COLUMN, TWO_COLUMN, RAIL_TOP, FLOATING_PANELS.

Read sites: `Card.java` for 1 and 3, `DashboardView` for 2, `Shell` for 5, the skin's CSS for 4.

## Rules that must not bend

- No skin may share a full structure tuple with another; the matrix is checked the way
  `tools/differentiation-audit.py` checks theme look-alikes, and the check runs over the batch.
- Every skin is rendered full-frame and read back before it is called done.
- The number on screen stays a real measurement; a different drawing never becomes an invented value.
- The four blue skins are back in scope.

## Next run, in order

1. Add the five enums and thread them through AppSkin and the three read sites.
2. Fill the matrix for 20 skins, no duplicate structure.
3. Render each, read each, fix what looks wrong, then report with the count and the renders.
