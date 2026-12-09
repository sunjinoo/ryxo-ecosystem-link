# Skin previews: the archetype rule and the drawing recipe

Written for the agent that builds the website. The site's skin and theme cards must show the same kind of
picture the application shows: a small desktop with the skin applied, not a recoloured template and not colour
chips. This file is the rule and the recipe; eight reference renders sit beside it, one per archetype, drawn at
460 x 196 (the application's card preview size). Scale them to the site's card size; do not crop them.

## What a preview is

A miniature desktop. It contains a wallpaper, desktop icons, at least one open window with its own chrome, a
taskbar in one of several positions, and in some archetypes a start menu, a dock or a widget panel. Every colour,
corner radius, border weight, shadow depth and chip shape comes from the entry's own values. Nothing is invented:
if an entry has no accent colour, the picture has no accent colour.

## The archetype rule

Eight compositions. An entry's composition is fixed by its own place in the library, so it never changes between
runs and never depends on the order the site lists them in.

    archetype = (paletteIndex * 5 + shapeIndex * 3) mod 8

`paletteIndex` is the entry's palette (0-25) and `shapeIndex` its shape (0-11); both are in the library data.
Entries that are single-part changes carry the same two indices, so they compose the same way.

This weighting matters: consecutive shapes of one palette land on different compositions (the step is 3 mod 8),
which is what stops a row of cards reading as one picture in twelve colours.

## The eight compositions

Each row lists: taskbar, desktop icons, window, extras. These lines describe what the renderer actually draws;
where a line and a reference render disagree, the render is right and this text is wrong.

1. Bottom bar, full width. Icons on the left, circles (four of them). One centred window with a title bar and
   three window buttons. No start menu, no dock, no widget.
2. Bottom floating pill, centred, 55% of the width. Icons on the left, rounded tiles (five). Main window offset
   left plus a small dialog overlapping its lower right. No start menu, no dock, no widget.
3. Left vertical rail. Icons on the left, circles (six). One maximised window with a three-tab strip across the
   top. No start menu, no dock, no widget.
4. Top bar with the clock at the right. Icons on the left, rounded tiles (seven). One frameless window: no title
   bar, its own sidebar of four rows with an accent heading, a heading bar, two dim lines, two cards and a large
   accent block at the foot. No start menu, no dock, no widget.
5. No taskbar at all. Icons on the right, circles (four). One centred window with a title bar. A dock of six
   round icons along the bottom centre, the second accent and the fifth second-accent.
6. Bottom bar, full width. Icons on the right, rounded tiles (five). Main window offset left plus a small dialog
   overlapping its lower right. No start menu, no dock, no widget.
7. Bottom floating pill, centred. Icons on the right, circles (six). One maximised window with a three-tab
   strip, and the start menu is open over the lower left: a panel with a heading and an eight-tile grid.
8. Left vertical rail. Icons on the right, rounded tiles (seven). One frameless window with its own sidebar. A
   widget panel on the upper right: a heading, an accent block, two dim lines.

## Drawing recipe

Design space is 244 x 104 units; draw in that space and scale the whole picture to the card, so a card preview
and a full-page preview are the same picture at two sizes rather than a stretched one.

Order of drawing, back to front: wallpaper, desktop icons, windows, taskbar, start menu, dock or widget panel.

Wallpaper, by `archetype mod 4`:
- 0 diagonal linear gradient, `bg` to `bgAlt`.
- 1 flat `bg` plus a radial glow of `accent` at 30% opacity, centred right of middle.
- 2 flat `bg`, a band of `bgAlt` across the top 42%, a thin band of `accent2` at 10% below it.
- 3 flat `bg` with a faint grid of `border` at 35%, lines every 14 units.

Windows: fill `surface` at 97%, stroke `border`, line width = the entry's `borderWidth` clamped to 0.5-2, corner
radius = the entry's `radius` x 0.6 clamped to 2-14. Shadow: drop shadow, blur = `shadowBlur` x 0.35 clamped to
2-13, y offset 2, black at 55%, only when `shadowBlur` > 0.5. Title bar: `surfaceAlt`, an `accent` dot at the
left, a `textDim` title bar, three `textDim` dots at the right.

Content inside a window: a `text` heading bar, two `textDim` lines at 85%, then two content cards in `surfaceAlt`
with a hairline `border`; the first card's chip is `accent`, the second's `accent2`; chip radius is the entry's
`chipRadius` x 0.5 clamped to 1-4. Primary action at the foot: `accent`, height 9, width min(34, 40% of content).

Desktop icons: 4 to 7 of them, 9-11 units, circles or rounded tiles, filled `surfaceAlt` at 92% with a hairline
`border`, an `accent` dot inside, and a `textDim` label line under it. Left or right edge, 6 units in.

Taskbar: full-width bar 13 units high in `surfaceAlt` at 97% with a `border` hairline; a floating pill of 55% of
the width and 12 units high with half-height radius; a vertical rail 13 units wide; or a top bar 11 units high.
Start button and running items use `accent` and `textDim`, and take the entry's chip radius.

Start menu: 74 x 46 units in `surface`, `border` hairline, corner radius = entry radius x 0.6; a `text` heading
line and an eight-tile grid where every third tile is `accent` and the rest are `textDim`.

Dock: 96 x 15 units in `surfaceAlt` at 94%, radius 7, six round icons where the second is `accent`, the fifth
`accent2`, the rest `textDim`.

Widget panel: 46 x 40 units in `surfaceAlt` at 95%, a `text` heading line, an `accent` block 22 x 10, two
`textDim` lines.

## What not to do

- Do not pick a composition from the card's position on the page, or from a random seed: two visits would show
  two different pictures for the same skin.
- Do not reuse one composition for a whole row. The rule above is what prevents it.
- Do not write marketing words onto the picture. Names stay outside the frame.
- Do not recolour a stock desktop illustration. Every shape here is drawn from the entry's values.

## Reference renders

`ryxo-archetype-1.png` through `ryxo-archetype-8.png`, one per composition, 488 x 261 (the 460 x 196 canvas plus
its label block). The entries used: the first library entry that falls on each archetype. A browser drawing is
correct when it reads as the same picture at card size, not when it matches pixel for pixel.
