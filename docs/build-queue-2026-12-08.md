# Build queue, parked 2026-12-08 23:09

The user asked for the Gaming Center at 23:08 ("اعمل مركز الالعاب يلا"), so the theme work stops
here in a state that builds and is committed, and resumes after the Gaming Center is done.

## Where the themes are

- The theme set is complete: `tools/build-theme-catalogue.py` reports **300 built of 300, 0 outstanding,
  highest number 300**. Themes 290-300 are in `DesktopThemesDeep.TAIL` (290 Dwarf Hall, 291 Chamfered
  Steel, 292 Paper Cut, 293 Inner Workshop, 294 Terminal Skin, 295 Ledger Green, 296 Blueprint Room,
  297 Diwani Flow, 298 Andalus Garden, 299 Kufic Ledger, 300 Solar Tide).
- Theme 290 carries the two axes the publisher asked for: appearance (Carved stone, Forged iron, Painted
  wood, Cut crystal) and environment (Cavern hall, Mountain forge, Night market, Snowfield), 4 x 4 = 16
  combinations, remembered in settings under `desktop.dwarf.*`. The dwarfs were rebuilt as figures -
  boots, barrel torso, belt, beard to the belt, big head with a nose, helmet with a brim, one hand on a
  tool - and each appearance carries its own marks (chisel facets, riveted plate seams, wood grain, cut
  facets). Verified by rendering four combinations and looking at each: cavern/stone, forge/iron,
  market/wood, snow/crystal all differ in ground, light, props and dwarf material.
- Known cosmetic gap on 290: the wall clock card sits as a plain panel over the scene rather than
  following the theme's material. Not a contrast failure, a looks issue.

## Order when the themes resume (the user's order, set at 23:03)

1. Nothing is outstanding in the build itself. The sweep is stopped, per the user.
2. One contrast pass across all 300 themes with the corrected gate (`tools/theme-check.sh`,
   `tools/theme-sweep-report.py`), producing `build/sweep/results.json`. Do not run it in chunks and do
   not report partial numbers.
3. Fix pass on the must-fix readings; shade pass where a colour change settles it.
4. The consolidated review: measured count against 300, must-fix list with before/after, at least four
   before/after captures of drawing faults, captures of the dwarfs theme in more than one combination,
   the three editions' full-install sizes from their manifests, and anything unfixed named plainly.

## Open question still unanswered by the user

Where the download page's Linux size and hash come from. Either `dist/packages/desktop-*.json` becomes
the source the page reads, or the page stops pretending it is one. Asked 23:13, no reply yet.

## Gate history (why earlier numbers were void)

Every reading taken before commit 8229e2f is void; `docs/gate-notes-2026-12-08.md` records the three
gate defects (rect dump per layout pass, 1000-wide snapshot against a 1080 scene, empty captions
measured as text). Old 22-must-fix list was withdrawn to the user.

## Note added 23:16

The one-shot wake `wakeschedule-01M9BPRF2T6B609NKB2Y28YVD6` (23:05, "continue the sweep, eight themes per
command") has fired and is spent. Its sweep instruction is void: the publisher stopped the sweep at 23:03 and
the set is now complete at 300, so the next measurement is the single contrast pass across all 300, not chunks.
Nothing was measured from that wake.

## Added 23:53, dictated by the publisher (widgets and theme composition)

Every point is a feature, not a preference. Nothing is reported as done until the control actually changes something.

1. **A widget knows what is actually running.** The media widget must reflect the real player on the machine and its
   own controls must act on that player: stop, next, previous. Not a display of a state the app invented.
2. **The media widget shows the length of the track**, not only its title.
3. **Clock shapes: several genuinely different ones**, distinctive rather than the same ring in another colour. He said
   "distinctive" three times.
4. **Per-element theming.** Applying a theme means either the whole theme, or one element from one theme combined with
   an element from another, saved as a combination.
5. **Widgets can be moved anywhere on the screen.**
6. **Right-click a widget gives a menu**: close, pin, and pass clicks through it.
7. **A widget whose clicks pass through must still be reachable.** Once clicks pass through, the right-click menu is
   gone, so its settings must be reachable inside the app, from its own page. Otherwise the widget becomes
   unmanageable.

Points 4, 6 and 7 are what make this real rather than a gallery.

## Live site defects found at 23:54 while replacing the mock desktop image

- `desktop.html` and `desktop-ar.html` reference twelve images under `assets/img/desktop/` that do not exist:
  desk-clock, desk-desktop-surface, desk-dock, desk-media-card, desk-notifications, desk-visualizer, desk-widget-bar,
  desk-widget-dot-matrix, desk-widget-figure-delta, desk-widget-radial-gauge, desk-widget-ring, desk-widget-ticker.
  All return 404 on the live site, so the element gallery on the desktop page is broken in both languages.
- `assets/img/og-1200.png`, the share card, did not exist either (404) although every page names it. It is now a real
  1200x630 crop of the live desktop capture.
- The mock desktop image has been replaced by `assets/img/desktop/desk-real-01.png`, a real capture of theme 01 from the
  running app, and the old file is deleted (404).

### What the twelve element names actually map to (checked 23:54)

`WidgetKind` in this build carries nine widgets: CLOCK, CALENDAR, CPU, MEMORY, NETWORK, STORAGE, NOTES, and two marked
**not functional** - MUSIC ("needs the OS media session; no portable API, so it shows the reason instead of fake track
data") and VISUALIZER ("needs audio capture from the output device, which this build does not implement").

So of the twelve images the desktop page asks for:

| page name | in the build? |
|---|---|
| desk-clock | yes - clock faces exist in `desktop/ClockFace` |
| desk-desktop-surface | yes - `desktop/DesktopSurface` |
| desk-dock | yes - the dock is drawn by the desktop surface |
| desk-media-card | the desktop experience draws a media tile from `desktop/MediaSession`; the MUSIC *widget* is marked non-functional, and that note now looks stale |
| desk-notifications | `core/Notifications` exists; the notification element needs a capture to prove it |
| desk-visualizer | `desktop/SpectrumView` and `AudioSpectrum` exist, but the VISUALIZER widget is marked non-functional - capture only if the element really renders |
| desk-widget-bar, desk-widget-ring, desk-widget-dot-matrix, desk-widget-figure-delta, desk-widget-radial-gauge, desk-widget-ticker | **no such widget styles exist in `WidgetKind`** - these look like invented styles |

Rule for the page, from the publisher: an element that is not in the build is dropped from the list or the page says it
is not there. No picture is captured for something the build does not draw.

## Desktop page gallery, rebuilt at 23:56 with real elements only

Captured from the running build with `-Ddsx.captureElements=<dir>` (each element is a real node, snapshotted on the
desktop's own fill, after the sampler had produced live readings):

- `desk-desktop-surface.png` 1286x500 - the surface with the icon column, six live widget tiles (CLOCK, CPU, MEMORY,
  NETWORK, STORAGE, UPTIME) and the taskbar.
- `desk-clock.png` 300x300 - the ring clock face at 23:55 with today's date.
- `desk-dock.png` 1286x75 - the dock as drawn.
- `desk-real-01.png` 1336x660 - the full desktop, theme 01, already published as the hero image.

Dropped from the page, because the build does not draw them: the media card (the tile renders empty when nothing is
playing, and the media widget is still marked non-functional), notifications (no such element), the visualizer (the
widget is marked non-functional) and the six invented widget styles (bar, ring, radial gauge, dot matrix, ticker,
figure delta - `WidgetKind` has no such styles).

The page also claimed "Seventeen widget types" with chips for GPU, temperature, moon phase, star map, sun position and
quick info. `WidgetKind` carries nine, seven of which read a real source, so the claim and the chips now say that.

Verified live: all four images return 200 and both language versions of the page reference only those four.

## Right-click menu on a desktop widget (spec 6, in progress)

Each widget window now carries a right-click menu: Close, Pin on top, and Pass clicks through. Pin and pass-through
are saved per widget with the rest of its state, so a widget comes back the way it was left.

Pass-through is the one widget behaviour the toolkit does not offer, so it goes to the platform: on Windows
`ClickThrough` sets WS_EX_TRANSPARENT and WS_EX_LAYERED on the window and reads the style back to confirm. On Linux
and macOS this build cannot set it, so the menu item is disabled and says why rather than doing nothing when clicked.

`WidgetMenu` holds the rules away from the window and a test checks them: a refusal leaves the widget taking the
mouse, an applied change is recorded, close keeps the widget in the studio with its state, and both new fields
survive a save and reload.

Status: rules TESTED HERE. The Windows call is IMPLEMENTED NOT VERIFIED (no Windows machine here). The menu itself has
not been opened and clicked in a running window yet, so it is not visually verified. Spec 7 - a pass-through widget's
settings staying reachable inside the app - is not written yet.

### Menu verification attempt (headless) and a settings defect found on the way

The widget window opens under Xvfb (`Ryxo Digital clock`, log line "widget opened: Digital clock at 140,160"), and a
synthetic right-click with xdotool reached it, but the context menu never mapped in a screenshot: three attempts, with
the popup owned by the node and then by the stage. There is no window manager and no focus in that environment, so
this is unverified rather than proven broken. It needs a look on a real desktop before it counts.

Getting a widget to open at all exposed a real defect: `Settings.defaults()` wrote keys with dots in them as literal
names ("desktop.widgets"), while `get`/`set` treat a dot as a path (desktop -> widgets). Every default written that
way was invisible to the code that reads it. Defaults now go in through `set()`, so they can be read back.

### The menu, verified, and spec 7 in the studio

With a window manager running in the headless session (xfwm4 on the same display) the menu appears: Close, Pin on top
(ticked, because the widget is pinned), and Pass clicks through greyed with the reason. Screenshot:
`/downloads/widget-menu4.png`. The earlier silence was the missing window manager, not the menu.

The Widget Studio's per-widget row now carries Pin on top and Pass clicks through beside Showing, Duplicate and
Remove, and both go through `WidgetHost.setPinned` / `setPassThrough`, so the state and the window agree and the answer
is printed in the page's own report line. On a machine that cannot pass clicks through, the box is greyed with the
reason as a tooltip. That is spec 7's requirement: a widget that ignores the mouse cannot be right-clicked, so this
page is where its settings stay reachable.

Status: the menu is VISUALLY VERIFIED. The studio row is built and the suite is green, but I have not yet captured the
Widget Studio page with the new row in it - two attempts landed on the wrong sidebar item - so it is not visually
verified. Next run starts there.

### Spec 7 verified, and two widget defects found on the way

Captured and looked at (`/downloads/widget-studio6.png`): the Widget Studio row carries Pin on top and Pass clicks
through beside Showing, Duplicate and Remove, with the pass-through box greyed on this machine and the reason on it.
The Add card offers Digital clock and names the one kind this build cannot draw - the audio visualiser - rather than
offering it and failing.

Two defects the capture exposed, both fixed:

- `WidgetHost` loaded the saved widgets twice (once in its constructor, once when the application restored the
  desktop), so every saved widget came back twice and every save wrote both copies back. A settings file that had been
  through that is now healed on load: load() replaces the list and takes each id once. Verified by launching twice -
  the saved count stays at one.
- The Add card's kind box showed "Audio visualiser", a kind it cannot add, because its value was set before its button
  cell was: the box displayed the last kind it had built a cell for. The value is set after the cell now.

### Spec 3 — distinct clock shapes: verified 2026-12-09 00:26

Read `ClockFace.java` first. Finding: all 40 `ClockStyle` values mapped into 15
distinct `Cfg` records, and 7 styles (MONO_MINIMAL, TYPO_PRECISE,
THIN_ATMOSPHERIC, PHANTOM_THIN, ARCHIVE_PLAIN, NORDIC_SIMPLE, GRID_STRICT) were
byte-for-byte the same config, so "distinct shapes" was not true: it was one
ring recoloured.

Fix: `ClockFace.shape()` now selects one of five outlines, and each draws
differently:

- RING (23 styles): the ring, ticks, hands, moon as before.
- SQUARE (5): rounded frame, a second inner frame, corner marks; date inside.
- HEX (3): two nested hexagons with vertices marked; ticks follow the hexagon.
- ARC (4): a horizon arc whose accent span is the day's elapsed fraction.
- COLUMNS (5): two large numbers. Three faces inside it: side-by-side with a
  colon (BILLBOARD_VERTICAL, VERTICAL_BAND), stacked hours-over-minutes with a
  rule carrying the seconds (TYPO_DELICATE, TYPO_PRECISE), and side-by-side
  with a day-progress bar (TIMELINE_DUAL).

Verification: `tools/ClockShapeTest` (in `selftest.sh`) asserts 40 styles over
5 outlines with no outline carrying a single style: RING=23, SQUARE=5, HEX=3,
ARC=4, COLUMNS=5. Suite 210 PASS, 0 FAIL. Rendered eight styles side by side
from the real `ClockFace` at the real system time: `/downloads/clock-shapes3.png`.

Defects found by looking at the first two sheets and fixed: the square frame was
sized from the ring radius and fell outside the node (no frame visible at all),
and the COLUMNS seconds sat past the right edge and were clipped.

Honest limit: 23 of the 40 styles are still on the ring outline, distinguished
by ticks, glow, pixel weight, date placement and colour rather than by outline.
That is a real difference, but it is not 40 shapes.

### Spec 3b — the eight faces distributed across the 300 themes: 2026-12-09 00:33

The owner counted eight faces, not five, and asked for them spread across the
300 themes so the ring is not the default. That is what `ClockOutlines` does: it
assigns a face from what a theme is, not from its position in the list.

| face | drawn by | themes |
|---|---|---|
| horizon arc | THIN_ATMOSPHERIC | 42 (NATURE, GLASS) |
| square frame | GRID_STRICT | 33 (ARCHITECTURE, MINIMAL) |
| hexagon | NATURAL_GEOMETRIC | 44 (SCI_FI, CYBERPUNK) |
| two columns, day bar | TIMELINE_DUAL | 63 (TECHNICAL, PRODUCTIVITY) |
| two columns, colon | BILLBOARD_VERTICAL | 41 (GAMING, ANIME) |
| two columns, stacked | TYPO_PRECISE | 27 (OTHER, number % 3 == 0) |
| ring, hands only | ANALOG_SERIF | 24 (OTHER, number % 3 == 1) |
| ring, digital readout | RING_ASTRONOMICAL | 26 (OTHER, number % 3 == 2) |

Ring total 50 of 300, 16%. No face below 24 themes. `ClockShapeTest` asserts
all of it: 300 themes, every theme on the face its category calls for, all eight
faces carried, no face under 5%, ring at or under 20%.

Applied once in `DesktopThemes.all()` through `DesktopThemeSpec.withClock`, so
the catalogue, the studio, the gallery captures and the packages all see the
same assignment.

Spread evidence: `/downloads/clock-spread.png`, sixteen real themes, two per
face (the lightest and darkest that carry it), each drawn in its own palette.
Looked at: no clipped text; the stacked face's rule sits close to the date at
190px, which is tight but not overlapping.

### Spec 5 — widgets move anywhere and onto a second monitor: 2026-12-09 00:34

What already worked: dragging set the window's screen position from the mouse's screen position, so a widget could
already be dragged past the edge of the first display; positions were saved on release and restored on launch.

What was missing, and is now in `WidgetHost`:
- `clampToScreens(x, y, w, h, screens)`: a widget keeps its place while a grabbable part of it (80 x 40) sits on some
  screen, so a deliberate half-off position survives. A position on a display that is gone, above the top edge, or
  otherwise unreachable moves onto the nearest screen, inset 24px, and an oversized widget keeps its corner reachable.
- Applied in three places: when a widget opens (a stale saved position is corrected before it shows), when a drag ends,
  and through `reflowToScreens()` whenever the screen list changes, so unplugging a monitor brings its widgets back.

Evidence: `tools/WidgetBoundsTest` (in `selftest.sh`) covers eight cases headless: second-monitor position kept,
chosen half-off position kept, position on a vanished monitor recovered, unplugged second monitor, above the top edge,
oversized widget on screen, oversized widget with its corner off the edge, and no screens reported.

Honest limit: this machine reports a single screen. `Screen.getScreens()` returns one 1280x800 display under Xvfb, and
an Xvfb with two screens merged by Xinerama still reports one. The two-screen cases in the test are geometry, not a
real second monitor. So the multi-monitor behaviour is IMPLEMENTED NOT FULLY VERIFIED: the clamp logic is proven, the
real second-display path is not, and the same is true on Windows.
