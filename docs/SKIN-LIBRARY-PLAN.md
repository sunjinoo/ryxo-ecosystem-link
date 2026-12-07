# Skin library plan

Answers the publisher's specification of 7 December 2026, point by point. Nothing here is built yet; this
is the plan he asked to see before the library grows.

## 1. The skin page (the surface he judges the product by)

Clicking a skin's preview opens that skin's own page. The click does not apply, does not download, and
does not close the library.

The page holds:

- **Preview strip**, several images, all generated from the skin's own parameters, never from a screenshot
  of an unrelated theme:
  1. full application frame (rail, top bar, two cards, a chart),
  2. a panel close-up: corners, border weight, shadow depth, accent bar,
  3. the widget layer: clock, now-playing, system monitor drawn in this skin,
  4. the system layer preview: window frame, taskbar and accent as they would look on Windows, marked
     "Windows preview, unverified on this machine" until the Windows build is tested,
  5. an Arabic/RTL frame of the same skin, because a skin that breaks in RTL is not shippable.
- **What this skin changes**, one plain sentence per surface: window background, panels, accent, borders,
  corner radius, shadow, density, typography, glow, widget styling, system layer coverage. Each line states
  the actual value, not an adjective.
- **Full data**: the palette (background, surface, accent, second accent, text, border, warn, success),
  radii, font family and size, spacing scale, glow strength, effect summary, scope (whole interface or one
  element), target element for component skins, family, and whether it is bundled or custom.
- **Activate** button. One control, no download, no confirmation dialog for a reversible action; the
  previous skin is one click away and the change is instant.
- **Restore** on the same page for system-layer skins: what it will put back, from the journal.

## 2. Search

A search field over the library that matches behaviour, not only the name:

- Index per skin: name, the "what it changes" sentence, palette family words (dark, light, glass, flat,
  neon, paper, terminal, warm, cold), shape words (round, square, hairline, heavy, soft, dense, airy),
  target element, family name, and the colour names of its palette.
- Every indexed word exists in all five languages, so an Arabic query finds skins in Arabic and an English
  one finds the same skins.
- Filters stay: scope (whole interface / component), target element, and a sort by name or family.
- Result count line, and an empty state that says which word found nothing.

## 3. Offline, bundled, activate not download

- Every skin's data ships inside the application. Activation is a local operation: read the record, write
  the settings, regenerate the stylesheet, done.
- No network call anywhere in the library path. No download button, no "get more" state, no placeholder
  cards for content that is not present.
- If the app's size ever becomes a problem, on-demand skins can be added later as an extra family; the
  library keeps working offline either way. Not built now, and not advertised.

## 4. Start with Windows

- Default on, toggleable in Settings > Startup.
- Windows: a per-user startup entry (HKCU Run key), with the option of a Task Scheduler entry for a delayed
  start; both are reversible through the journal like every other system change.
- Linux: `~/.config/autostart/*.desktop`.
- Starts minimised to the tray, applies the last active skin before the window is shown, so the desktop is
  already customised when the computer opens.

## 5. Settings that are genuinely advanced

Sections, each with real controls and no decorative switches:

1. **System layer** - wallpaper (fit, per-monitor, rotate interval), window frames (dark frame, caption,
   border and text colour, which window classes are covered), accent and taskbar colour, Explorer restart
   warning, per-capability status line taken from the capability layer.
2. **Startup** - start with the system, start minimised, delayed start, restore last skin at startup.
3. **Restore** - what is currently applied, what the journal holds, restore now, restore on quit, what
   happens after a crash, and a dry-run that lists what would be restored.
4. **Performance** - effects on/off, animation duration, sampling interval for the dashboard, chart history
   length, background throttle when hidden to tray, memory ceiling for the widget layer.
5. **Widget layer** - enable, per-widget size and position, opacity, click-through, hide on fullscreen, show
   on all monitors, save and load layouts.
6. **Languages** - the five languages from one list, RTL/LTR automatic, Arabic numerals option, date and
   number format, fallback behaviour.
7. **Skin engine** - active skin, base skin for component skins, density scale, radius scale, font family
   override, glow strength, reduce transparency, high-contrast override.
8. **Advanced** - config file location, export/import settings, log level, capability report, reset.

## 6. Coverage: everything that can be customised, and plain statements where it cannot

Customisable and in scope: wallpaper, accent, window frames, taskbar colour, desktop widget layer,
in-app skin engine, icons of the app itself, cursor scheme (where the OS allows), sound scheme, font
rendering, window shadows, corner rounding, per-app rule overrides, startup, and the automation rules that
tie them to triggers.

Deliberately not touched, and said so in the app rather than omitted:

- **Patching `explorer.exe`** (the way third-party tools restyle the Windows 11 taskbar and Start menu):
  refused, because it breaks on updates and can leave a machine unusable.
- **Start menu replacement**: refused for the same reason; the capability layer reports it unsupported.
- **Secure desktop, UAC prompts and the lock screen**: out of scope by OS design.
- **DRM-protected and protected-process windows**: cannot be touched, and pretending otherwise would be a
  lie in the UI.
- **Kernel-level changes**: out of scope.

## 7. Families and counts

The library today: 416 skins - 260 comprehensive (26 palettes x 10 shapes) and 156 component (6 targets).
The families below reorganise that into named groups with a real description each, and add the designed
skins he asked for. Counts are what will exist when the family is done.

| Family | What it is | Skins |
| --- | --- | --- |
| Studio Neutral | quiet, dense, professional. The default look of the app. | 24 |
| Night Glass | dark glass, depth, restrained glow. | 24 |
| Neon Systems | high-saturation, terminal and cyberpunk, heavy glow. | 24 |
| Paper & Ink | light, hairline borders, editorial typography. | 24 |
| Terminal | monospace, green or amber on black, zero decoration. | 18 |
| Warm Materials | sand, clay, brass, serif headings. | 18 |
| Component | one element at a time: buttons, inputs, cards, lists, tables, tabs. | 156 |
| Arabic First | designed for RTL: Arabic typography, mirrored spacing, Arabic numerals. | 16 |

Total after the pass: 304 designed skins plus the 156 component skins, and the 260 generated ones stay as
the searchable base library until each family is filled with designed skins.

## 8. What an Arabic skin actually contains

An Arabic skin is not a translated English skin. It sets:

- an Arabic-first font stack per family (for example IBM Plex Sans Arabic, Noto Kufi Arabic, Cairo) with the
  Latin fallback chosen to match its weight and width,
- line height and letter spacing tuned for Arabic ascenders and descenders, which are taller than Latin,
- mirrored spacing scale (start/end instead of left/right), so paddings and icon order flip correctly,
- an option for Arabic-Indic numerals (٠١٢٣) versus Western numerals, per skin,
- a description written in Arabic first, not composed from an English sentence,
- a preview frame rendered in Arabic, which is part of the skin's own page.

## 9. Order of work

1. Skin page, search index, previews (the surface he judges first).
2. Settings expansion, including startup and restore sections.
3. Arabic First family, 16 skins, with their Arabic descriptions and RTL previews.
4. The five other designed families, in the order he picks.
5. Component skins stay as they are; they gain pages and previews like everything else.
