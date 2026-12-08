# Desktop Architect — what landed and where the next piece starts

- `desktop/DesktopArchitect.java` — four answers (what the machine is mostly for, how busy the screen should be, the
  light, whether it is used at night) turned into a desktop by rules that are readable in the source: a theme, a layout
  and a widget set, each with the reason it was chosen. The class states in its own words that it is rules, not a model,
  and that the same answers always produce the same desktop.
- `ui/views/DesktopView.java` — a "Desktop Architect" card above the desktop preview: the four controls, "Design my
  desktop" showing the plan and every reason, and "Apply this theme", which writes the chosen theme to the desktop
  setting and rebuilds the page so the preview above it changes in the same visit.
- `tools/DesktopArchitectTest.java` — 21 headless checks: the theme per purpose, the layout per density, the widget set
  per purpose and density (a calm screen drops the network widget, a busy one adds storage and network), night use
  acknowledged, the same answers giving the same desktop, no answers falling back to a work desktop, and the statement's
  own wording. ALL PASS.
- Rendered at 1500x1400 with the capture hook `-Ddsx.architect=Studio,Calm,Cool,night` and looked at: the card shows
  "Theme 290 · layout focus · widgets cpu, memory" with five reasons underneath.

Where the next piece starts (not done):

1. Only the theme is applied. The layout and the widget set are composed and shown but not yet written to the desktop:
   the icon layout needs the icon column to read it (the same gap the Screens page has) and the widget set needs
   `WidgetHost` to accept a composed list.
2. The theme keys the rules name (02, 12, 17, 290) are checked against the theme list only by eye; the next step is to
   have the architect pick from the keys the build actually carries, so a removed theme cannot be proposed.
