# Per-element colours, saved as one named combination (spec 4)

A theme sets one palette for the whole desktop. This lets the clock, the dock, the widget cards, the media card and the
visualiser each carry a colour of their own, and saves the whole set under a name, so choosing the name puts every
element back at once.

## How it works

- `ElementTheme` is one named set: element -> #RRGGBB. `#RGB` and bare hex are accepted and expanded; anything that is
  not a colour is refused rather than stored.
- `ElementThemes` keeps the saved sets in settings (`desktop.elementThemes`) and the active name
  (`desktop.elementTheme.active`). Saving under an existing name replaces it instead of adding a near-copy; deleting the
  active one clears it, and every element falls back to the theme's own accent.
- `DesktopExperience.accentOf(element)` resolves a colour for each element; `themed(element)` gives the theme a copy
  with that element's accent. The clock face and the visualiser are built from their own copy; the dock border, the
  widget cards and the media card (bar, buttons) resolve their accent directly.
- The Desktop page carries an ELEMENT COLOURS card: a field per element, a name, Save combination, and a list of saved
  combinations with Apply and Remove. Applying redraws the desktop at once.

## Verified

`ElementThemeTest` in the self-test suite: saving, the active name, a reload from the settings file, per-element
resolution with fallbacks, `withAccent` leaving the theme itself untouched, short hex, a refused colour, apply, delete,
and replacing by name.

Rendered and looked at (`/downloads/element-colours2.png`): with the combination "Evening" active (clock #FF8800, dock
#FF3D71, media #00C2FF), the clock ring on the desktop draws orange instead of the theme's cyan, and the card shows the
set, its name, the list with the active combination marked and "3 elements".

Status: TESTED HERE and visually verified for the clock, the media card's accent and the card itself. The dock and
visualiser overrides are wired through the same resolution but have not been seen in a capture; the widgets override
reaches the card borders, which are subtle in the dark themes.
