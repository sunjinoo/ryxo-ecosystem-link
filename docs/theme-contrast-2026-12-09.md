# Theme contrast and face report — all 300 themes, 9 December 2026

Palette pass over the catalogue itself: the reading ink against the wallpaper it sits on and against the
widget panel, and the accent against both. Ratios are WCAG 2.1 contrast, computed from the theme's own colour
fields by `com.dsx.tools.ThemeContrastReport`. The internal gate is 5.5:1, headroom over the 4.5:1 minimum.

**This is not the rendered-pixel gate.** It proves the palette can carry readable text; it does not look at a
rendered theme. Each theme still has to be rendered and looked at before it counts as visually verified.

## Headline

- themes: **300**
- reading ink below 5.5:1 on its own backdrop: **0**
- worst ink ratio: **1.23** at 158 Manga Studio (accent/panel)
- accent below 5.5:1 against wallpaper or panel: **93** themes. The accent is used as a fill
  behind white text and as a highlight, not as reading ink, so each of those needs a use-level check rather
  than an automatic repair: the rendered-pixel gate is where that is settled.

Defect found and fixed in this pass: theme 258 Stack Trace had its ink (#2A1B4A) and its wallpaper
(#4B3A6E) both dark purple, 1.57:1, which is unreadable text. The ink is now #F7F4FF. `ThemeContrastTest`
asserts the ink floor for all 300 themes so it cannot drift back.

## Faces across the 300

| face | themes |
|---|---|
| two columns, day bar | 63 |
| hexagon | 44 |
| horizon arc | 42 |
| two columns, colon | 41 |
| square frame | 33 |
| two columns, stacked | 27 |
| ring, digital readout | 26 |
| ring, hands only | 24 |

## Categories

| category | themes |
|---|---|
| OTHER | 77 |
| TECHNICAL | 40 |
| SCI_FI | 23 |
| MINIMAL | 23 |
| PRODUCTIVITY | 23 |
| NATURE | 22 |
| CYBERPUNK | 21 |
| GAMING | 21 |
| GLASS | 20 |
| ANIME | 20 |
| ARCHITECTURE | 10 |

## Every theme

| # | theme | category | clock face | ink on wallpaper | ink on panel | accent on wallpaper | accent on panel | verdict |
|---|---|---|---|---|---|---|---|---|
| 01 | Neon Horizon | SCI_FI | hexagon | 17.82 | 16.37 | 10.83 | 9.95 | ink passes |
| 02 | Quantum Core | SCI_FI | hexagon | 18.40 | 17.01 | 5.41 | 5.01 | ink passes; accent needs a use-level check |
| 03 | Cyber Nexus | SCI_FI | hexagon | 18.14 | 17.23 | 11.20 | 10.64 | ink passes |
| 04 | Stellar Command | SCI_FI | hexagon | 17.52 | 15.78 | 12.88 | 11.60 | ink passes |
| 05 | Hyperion Station | SCI_FI | hexagon | 17.89 | 16.26 | 9.16 | 8.33 | ink passes |
| 06 | Neural Grid | SCI_FI | hexagon | 17.80 | 16.71 | 5.04 | 4.73 | ink passes; accent needs a use-level check |
| 07 | Nova Protocol | SCI_FI | hexagon | 18.39 | 17.26 | 5.44 | 5.10 | ink passes; accent needs a use-level check |
| 08 | Orbit Zero | SCI_FI | hexagon | 17.39 | 15.98 | 9.85 | 9.05 | ink passes |
| 09 | Chrono Shift | SCI_FI | hexagon | 17.85 | 16.39 | 6.14 | 5.64 | ink passes |
| 10 | Aether Station | SCI_FI | hexagon | 17.48 | 15.32 | 11.48 | 10.06 | ink passes |
| 11 | Singularity | SCI_FI | hexagon | 17.81 | 16.57 | 4.81 | 4.47 | ink passes; accent needs a use-level check |
| 12 | Digital Frontier | SCI_FI | hexagon | 17.27 | 14.88 | 10.50 | 9.05 | ink passes |
| 13 | Titanium Pulse | SCI_FI | hexagon | 17.87 | 15.97 | 12.31 | 11.01 | ink passes |
| 14 | HoloSphere | SCI_FI | hexagon | 17.63 | 15.65 | 10.55 | 9.37 | ink passes |
| 15 | Deep Space Network | SCI_FI | hexagon | 18.12 | 16.31 | 11.21 | 10.09 | ink passes |
| 16 | Cyber Genesis | SCI_FI | hexagon | 17.62 | 15.30 | 10.45 | 9.08 | ink passes |
| 17 | Astro Command | SCI_FI | hexagon | 17.76 | 15.92 | 7.81 | 7.00 | ink passes |
| 18 | Photon Drive | SCI_FI | hexagon | 18.79 | 17.51 | 5.44 | 5.07 | ink passes; accent needs a use-level check |
| 19 | Infinity Reactor | SCI_FI | hexagon | 17.97 | 17.21 | 5.17 | 4.95 | ink passes; accent needs a use-level check |
| 20 | Future Archive | SCI_FI | hexagon | 17.68 | 16.09 | 10.59 | 9.63 | ink passes |
| 21 | Neon Tokyo | CYBERPUNK | hexagon | 17.81 | 17.06 | 5.86 | 5.62 | ink passes |
| 22 | Night District | CYBERPUNK | hexagon | 17.65 | 16.03 | 8.10 | 7.36 | ink passes |
| 23 | Chrome Alley | CYBERPUNK | hexagon | 17.79 | 15.41 | 12.74 | 11.04 | ink passes |
| 24 | Redline City | CYBERPUNK | hexagon | 18.48 | 17.20 | 5.36 | 4.99 | ink passes; accent needs a use-level check |
| 25 | Ghost Circuit | CYBERPUNK | hexagon | 18.24 | 16.94 | 7.92 | 7.35 | ink passes |
| 26 | Neon Rain | CYBERPUNK | hexagon | 17.42 | 15.31 | 7.72 | 6.78 | ink passes |
| 27 | Black Market 2099 | CYBERPUNK | hexagon | 18.13 | 16.15 | 9.31 | 8.29 | ink passes |
| 28 | Tokyo Afterdark | CYBERPUNK | hexagon | 18.23 | 16.75 | 11.43 | 10.51 | ink passes |
| 29 | Glitch Avenue | CYBERPUNK | hexagon | 18.67 | 16.85 | 11.19 | 10.10 | ink passes |
| 30 | Synthetic Soul | CYBERPUNK | hexagon | 17.71 | 16.02 | 7.55 | 6.84 | ink passes |
| 31 | Red Signal | CYBERPUNK | hexagon | 18.25 | 16.94 | 4.15 | 3.86 | ink passes; accent needs a use-level check |
| 32 | Midnight Protocol | CYBERPUNK | hexagon | 17.70 | 16.32 | 9.25 | 8.53 | ink passes |
| 33 | Neon Samurai | CYBERPUNK | hexagon | 18.38 | 17.40 | 4.18 | 3.96 | ink passes; accent needs a use-level check |
| 34 | Cyber Ronin | CYBERPUNK | hexagon | 18.00 | 15.63 | 3.06 | 2.66 | ink passes; accent needs a use-level check |
| 35 | Digital Outlaw | CYBERPUNK | hexagon | 18.06 | 15.95 | 7.02 | 6.20 | ink passes |
| 36 | Toxic Neon | CYBERPUNK | hexagon | 19.44 | 18.04 | 8.86 | 8.23 | ink passes |
| 37 | Purple District | CYBERPUNK | hexagon | 17.96 | 16.45 | 5.05 | 4.63 | ink passes; accent needs a use-level check |
| 38 | Underground 2099 | CYBERPUNK | hexagon | 18.56 | 16.93 | 13.02 | 11.88 | ink passes |
| 39 | Neon Boulevard | CYBERPUNK | hexagon | 17.91 | 15.63 | 7.44 | 6.49 | ink passes |
| 40 | Cyber Eclipse | CYBERPUNK | hexagon | 17.85 | 16.40 | 4.53 | 4.16 | ink passes; accent needs a use-level check |
| 41 | MSI Overdrive | GAMING | two columns, colon | 18.30 | 16.96 | 4.28 | 3.96 | ink passes; accent needs a use-level check |
| 42 | Razer Venom | GAMING | two columns, colon | 19.43 | 18.31 | 8.81 | 8.31 | ink passes |
| 43 | ROG Dominion | GAMING | two columns, colon | 18.83 | 17.39 | 7.13 | 6.59 | ink passes |
| 44 | Phantom Strike | GAMING | two columns, colon | 17.44 | 15.79 | 5.34 | 4.84 | ink passes; accent needs a use-level check |
| 45 | Shadow Arena | GAMING | two columns, colon | 18.36 | 17.40 | 4.18 | 3.96 | ink passes; accent needs a use-level check |
| 46 | Hyper Gaming | GAMING | two columns, colon | 17.90 | 16.49 | 4.50 | 4.15 | ink passes; accent needs a use-level check |
| 47 | Critical Ops | GAMING | two columns, colon | 18.45 | 16.46 | 9.19 | 8.20 | ink passes |
| 48 | Pixel Warrior | GAMING | two columns, colon | 18.41 | 16.45 | 7.51 | 6.71 | ink passes |
| 49 | Dark Respawn | GAMING | two columns, colon | 19.28 | 17.88 | 5.35 | 4.96 | ink passes; accent needs a use-level check |
| 50 | Velocity X | GAMING | two columns, colon | 19.01 | 17.14 | 7.14 | 6.44 | ink passes |
| 51 | Level Up | GAMING | two columns, colon | 18.08 | 15.96 | 9.19 | 8.11 | ink passes |
| 52 | Arcade Legends | GAMING | two columns, colon | 18.94 | 17.08 | 13.01 | 11.73 | ink passes |
| 53 | Boss Mode | GAMING | two columns, colon | 18.43 | 17.29 | 3.13 | 2.94 | ink passes; accent needs a use-level check |
| 54 | Elite Squadron | GAMING | two columns, colon | 17.99 | 16.26 | 9.18 | 8.29 | ink passes |
| 55 | Frostbite Gaming | GAMING | two columns, colon | 18.70 | 17.13 | 13.67 | 12.52 | ink passes |
| 56 | Inferno Gaming | GAMING | two columns, colon | 18.67 | 17.60 | 7.23 | 6.81 | ink passes |
| 57 | Stealth Mode | GAMING | two columns, colon | 16.06 | 15.30 | 2.03 | 1.94 | ink passes; accent needs a use-level check |
| 58 | Cyber Racer | GAMING | two columns, colon | 18.02 | 16.15 | 10.95 | 9.82 | ink passes |
| 59 | Victory Screen | GAMING | two columns, colon | 19.38 | 18.02 | 10.48 | 9.74 | ink passes |
| 60 | Nexus Player | GAMING | two columns, colon | 17.75 | 15.77 | 6.62 | 5.88 | ink passes |
| 61 | Pure Space | MINIMAL | square frame | 15.39 | 17.21 | 3.29 | 3.68 | ink passes; accent needs a use-level check |
| 62 | Quiet Horizon | MINIMAL | square frame | 11.15 | 12.99 | 2.47 | 2.87 | ink passes; accent needs a use-level check |
| 63 | Monochrome | MINIMAL | square frame | 18.01 | 16.23 | 17.24 | 15.53 | ink passes |
| 64 | White Canvas | MINIMAL | square frame | 15.56 | 16.10 | 2.55 | 2.64 | ink passes; accent needs a use-level check |
| 65 | Soft Geometry | MINIMAL | square frame | 12.31 | 14.35 | 2.46 | 2.86 | ink passes; accent needs a use-level check |
| 66 | Nordic Calm | MINIMAL | square frame | 10.82 | 12.90 | 2.51 | 3.00 | ink passes; accent needs a use-level check |
| 67 | Silent Grid | MINIMAL | square frame | 16.15 | 13.98 | 14.24 | 12.33 | ink passes |
| 68 | Minimal Black | MINIMAL | square frame | 13.54 | 12.76 | 1.92 | 1.81 | ink passes; accent needs a use-level check |
| 69 | Ivory Morning | MINIMAL | square frame | 11.93 | 13.35 | 2.74 | 3.07 | ink passes; accent needs a use-level check |
| 70 | Slate Balance | MINIMAL | square frame | 9.47 | 7.26 | 4.66 | 3.58 | ink passes; accent needs a use-level check |
| 71 | Bare Essentials | MINIMAL | square frame | 13.82 | 15.90 | 3.00 | 3.45 | ink passes; accent needs a use-level check |
| 72 | Linear Form | MINIMAL | square frame | 16.65 | 17.40 | 12.99 | 13.58 | ink passes |
| 73 | Soft Contrast | MINIMAL | square frame | 12.54 | 9.78 | 10.85 | 8.46 | ink passes |
| 74 | Modern Neutral | MINIMAL | square frame | 12.36 | 14.25 | 2.92 | 3.37 | ink passes; accent needs a use-level check |
| 75 | Cloud White | MINIMAL | square frame | 11.70 | 13.08 | 1.88 | 2.10 | ink passes; accent needs a use-level check |
| 76 | Deep Minimal | MINIMAL | square frame | 15.93 | 14.51 | 5.80 | 5.28 | ink passes; accent needs a use-level check |
| 77 | Calm Structure | MINIMAL | square frame | 11.62 | 13.03 | 3.06 | 3.43 | ink passes; accent needs a use-level check |
| 78 | Mono Architecture | MINIMAL | square frame | 5.61 | 7.55 | 4.14 | 5.57 | ink passes; accent needs a use-level check |
| 79 | Open Space | MINIMAL | square frame | 11.31 | 12.62 | 2.23 | 2.49 | ink passes; accent needs a use-level check |
| 80 | Essential Flow | MINIMAL | square frame | 13.91 | 15.69 | 3.11 | 3.51 | ink passes; accent needs a use-level check |
| 81 | Crystal Glass | GLASS | horizon arc | 17.47 | 14.97 | 11.24 | 9.62 | ink passes |
| 82 | Frosted Horizon | GLASS | horizon arc | 12.38 | 8.96 | 7.38 | 5.34 | ink passes; accent needs a use-level check |
| 83 | Liquid Chrome | GLASS | horizon arc | 17.85 | 15.40 | 12.64 | 10.91 | ink passes |
| 84 | Aurora Glass | GLASS | horizon arc | 18.07 | 15.33 | 10.26 | 8.70 | ink passes |
| 85 | Obsidian Luxury | GLASS | horizon arc | 17.74 | 16.29 | 9.60 | 8.82 | ink passes |
| 86 | Silver Mirage | GLASS | horizon arc | 12.63 | 14.21 | 1.82 | 2.05 | ink passes; accent needs a use-level check |
| 87 | Velvet Glass | GLASS | horizon arc | 17.77 | 16.18 | 7.34 | 6.68 | ink passes |
| 88 | Prism Flow | GLASS | horizon arc | 18.90 | 17.21 | 11.84 | 10.78 | ink passes |
| 89 | Arctic Crystal | GLASS | horizon arc | 18.49 | 16.69 | 15.69 | 14.17 | ink passes |
| 90 | Midnight Glass | GLASS | horizon arc | 17.33 | 15.00 | 5.25 | 4.54 | ink passes; accent needs a use-level check |
| 91 | Opal Surface | GLASS | horizon arc | 12.66 | 14.11 | 2.03 | 2.26 | ink passes; accent needs a use-level check |
| 92 | Luminous Layers | GLASS | horizon arc | 17.57 | 15.34 | 10.60 | 9.26 | ink passes |
| 93 | Pearl Interface | GLASS | horizon arc | 14.42 | 16.02 | 1.60 | 1.78 | ink passes; accent needs a use-level check |
| 94 | Graphite Luxe | GLASS | horizon arc | 16.61 | 14.58 | 11.18 | 9.81 | ink passes |
| 95 | Hologlass | GLASS | horizon arc | 17.57 | 15.59 | 10.56 | 9.37 | ink passes |
| 96 | Aurora Prism | GLASS | horizon arc | 18.17 | 15.69 | 12.93 | 11.17 | ink passes |
| 97 | Titanium Glass | GLASS | horizon arc | 17.54 | 15.31 | 7.49 | 6.54 | ink passes |
| 98 | Crystal Night | GLASS | horizon arc | 17.93 | 16.49 | 4.76 | 4.38 | ink passes; accent needs a use-level check |
| 99 | Luxury Spectrum | GLASS | horizon arc | 18.72 | 17.06 | 8.01 | 7.30 | ink passes |
| 100 | Infinite Glass | GLASS | horizon arc | 18.04 | 16.39 | 4.50 | 4.09 | ink passes; accent needs a use-level check |
| 101 | Focus Station | PRODUCTIVITY | two columns, day bar | 16.22 | 13.41 | 5.13 | 4.24 | ink passes; accent needs a use-level check |
| 102 | Deep Work | PRODUCTIVITY | two columns, day bar | 15.55 | 13.97 | 5.72 | 5.14 | ink passes; accent needs a use-level check |
| 103 | Daily Command | PRODUCTIVITY | two columns, day bar | 15.83 | 13.48 | 5.85 | 4.98 | ink passes; accent needs a use-level check |
| 104 | Task Flow | PRODUCTIVITY | two columns, day bar | 12.67 | 14.12 | 3.49 | 3.89 | ink passes; accent needs a use-level check |
| 105 | Study Mode | PRODUCTIVITY | two columns, day bar | 12.52 | 13.56 | 3.10 | 3.36 | ink passes; accent needs a use-level check |
| 106 | Executive Desk | PRODUCTIVITY | two columns, day bar | 16.05 | 13.81 | 7.80 | 6.71 | ink passes |
| 107 | Creator Workspace | PRODUCTIVITY | two columns, day bar | 17.03 | 15.16 | 4.74 | 4.22 | ink passes; accent needs a use-level check |
| 108 | Project Control | PRODUCTIVITY | two columns, day bar | 16.87 | 14.51 | 6.52 | 5.61 | ink passes |
| 109 | Time Architect | PRODUCTIVITY | two columns, day bar | 16.67 | 14.68 | 7.37 | 6.50 | ink passes |
| 110 | Clear Agenda | PRODUCTIVITY | two columns, day bar | 14.97 | 15.51 | 2.47 | 2.56 | ink passes; accent needs a use-level check |
| 111 | Workstation One | PRODUCTIVITY | two columns, day bar | 16.42 | 14.36 | 6.22 | 5.44 | ink passes; accent needs a use-level check |
| 112 | Mindful Desk | PRODUCTIVITY | two columns, day bar | 12.54 | 13.74 | 2.44 | 2.67 | ink passes; accent needs a use-level check |
| 113 | Scholar Space | PRODUCTIVITY | two columns, day bar | 14.97 | 12.83 | 7.73 | 6.62 | ink passes |
| 114 | Meeting Ready | PRODUCTIVITY | two columns, day bar | 15.00 | 12.76 | 3.89 | 3.31 | ink passes; accent needs a use-level check |
| 115 | Flow State | PRODUCTIVITY | two columns, day bar | 17.10 | 15.13 | 6.40 | 5.66 | ink passes |
| 116 | Minimal Office | PRODUCTIVITY | two columns, day bar | 12.73 | 14.13 | 2.82 | 3.13 | ink passes; accent needs a use-level check |
| 117 | Productivity Grid | PRODUCTIVITY | two columns, day bar | 16.81 | 14.48 | 8.71 | 7.50 | ink passes |
| 118 | Workflow Central | PRODUCTIVITY | two columns, day bar | 16.35 | 14.29 | 10.12 | 8.85 | ink passes |
| 119 | Priority First | PRODUCTIVITY | two columns, day bar | 15.99 | 14.10 | 6.32 | 5.58 | ink passes |
| 120 | Balanced Routine | PRODUCTIVITY | two columns, day bar | 12.29 | 13.77 | 2.35 | 2.63 | ink passes; accent needs a use-level check |
| 121 | System Pulse | TECHNICAL | two columns, day bar | 17.44 | 15.59 | 10.70 | 9.57 | ink passes |
| 122 | Hardware Observatory | TECHNICAL | two columns, day bar | 17.21 | 15.37 | 11.54 | 10.31 | ink passes |
| 123 | Performance Matrix | TECHNICAL | two columns, day bar | 17.72 | 15.79 | 5.45 | 4.86 | ink passes; accent needs a use-level check |
| 124 | CPU Command | TECHNICAL | two columns, day bar | 17.89 | 16.25 | 6.98 | 6.34 | ink passes |
| 125 | GPU Vision | TECHNICAL | two columns, day bar | 17.76 | 16.43 | 7.52 | 6.96 | ink passes |
| 126 | Memory Watch | TECHNICAL | two columns, day bar | 16.95 | 14.41 | 7.31 | 6.22 | ink passes |
| 127 | Network Radar | TECHNICAL | two columns, day bar | 17.32 | 14.99 | 10.36 | 8.96 | ink passes |
| 128 | Thermal Control | TECHNICAL | two columns, day bar | 18.21 | 16.58 | 9.20 | 8.38 | ink passes |
| 129 | Resource Command | TECHNICAL | two columns, day bar | 16.70 | 14.51 | 5.06 | 4.40 | ink passes; accent needs a use-level check |
| 130 | Disk Sentinel | TECHNICAL | two columns, day bar | 17.50 | 15.64 | 7.55 | 6.75 | ink passes |
| 131 | Process Observatory | TECHNICAL | two columns, day bar | 17.39 | 15.46 | 10.55 | 9.38 | ink passes |
| 132 | FPS Command | TECHNICAL | two columns, day bar | 18.65 | 17.12 | 5.32 | 4.88 | ink passes; accent needs a use-level check |
| 133 | System Diagnostics | TECHNICAL | two columns, day bar | 18.00 | 15.76 | 11.05 | 9.67 | ink passes |
| 134 | Silicon Monitor | TECHNICAL | two columns, day bar | 17.59 | 15.77 | 7.64 | 6.85 | ink passes |
| 135 | Data Stream | TECHNICAL | two columns, day bar | 19.17 | 17.60 | 8.75 | 8.04 | ink passes |
| 136 | Kernel View | TECHNICAL | two columns, day bar | 17.26 | 15.94 | 7.93 | 7.33 | ink passes |
| 137 | Voltage Station | TECHNICAL | two columns, day bar | 18.17 | 16.41 | 9.17 | 8.28 | ink passes |
| 138 | Benchmark Lab | TECHNICAL | two columns, day bar | 17.16 | 14.72 | 6.76 | 5.80 | ink passes |
| 139 | Uptime Monitor | TECHNICAL | two columns, day bar | 16.97 | 14.39 | 10.63 | 9.01 | ink passes |
| 140 | Tech Control Room | TECHNICAL | two columns, day bar | 17.30 | 15.50 | 5.29 | 4.74 | ink passes; accent needs a use-level check |
| 141 | Sakura Evening | ANIME | two columns, colon | 15.44 | 13.50 | 8.20 | 7.17 | ink passes |
| 142 | Shonen Energy | ANIME | two columns, colon | 17.95 | 16.74 | 6.99 | 6.52 | ink passes |
| 143 | Moonlit Anime | ANIME | two columns, colon | 16.55 | 14.80 | 7.87 | 7.04 | ink passes |
| 144 | Spirit Realm | ANIME | two columns, colon | 17.26 | 14.15 | 9.91 | 8.12 | ink passes |
| 145 | Crimson Blade | ANIME | two columns, colon | 17.73 | 16.87 | 4.18 | 3.98 | ink passes; accent needs a use-level check |
| 146 | Celestial Anime | ANIME | two columns, colon | 16.60 | 14.23 | 11.89 | 10.19 | ink passes |
| 147 | Mecha Frontier | ANIME | two columns, colon | 16.93 | 14.95 | 5.11 | 4.51 | ink passes; accent needs a use-level check |
| 148 | Dreamscape Academy | ANIME | two columns, colon | 16.56 | 14.46 | 11.56 | 10.10 | ink passes |
| 149 | Neon Idol | ANIME | two columns, colon | 17.66 | 16.14 | 7.25 | 6.62 | ink passes |
| 150 | Fantasy Chronicles | ANIME | two columns, colon | 16.88 | 15.38 | 7.86 | 7.16 | ink passes |
| 151 | Mystic Garden | ANIME | two columns, colon | 17.59 | 15.26 | 9.80 | 8.50 | ink passes |
| 152 | Anime Night Drive | ANIME | two columns, colon | 18.08 | 16.50 | 10.90 | 9.95 | ink passes |
| 153 | Pixel Anime World | ANIME | two columns, colon | 17.54 | 15.80 | 7.15 | 6.44 | ink passes |
| 154 | Eternal Summer | ANIME | two columns, colon | 15.41 | 9.37 | 7.74 | 4.71 | ink passes; accent needs a use-level check |
| 155 | Dark Fantasy | ANIME | two columns, colon | 17.08 | 15.70 | 3.05 | 2.81 | ink passes; accent needs a use-level check |
| 156 | Starlight Memories | ANIME | two columns, colon | 17.16 | 15.28 | 8.05 | 7.17 | ink passes |
| 157 | Spirit Blossom | ANIME | two columns, colon | 17.57 | 15.84 | 7.17 | 6.46 | ink passes |
| 158 | Manga Studio | ANIME | two columns, colon | 17.26 | 15.75 | 1.35 | 1.23 | ink passes; accent needs a use-level check |
| 159 | Anime City Lights | ANIME | two columns, colon | 17.70 | 16.25 | 7.16 | 6.58 | ink passes |
| 160 | Dream of Sakura | ANIME | two columns, colon | 17.04 | 14.43 | 9.90 | 8.39 | ink passes |
| 161 | Forest Whisper | NATURE | horizon arc | 15.98 | 13.68 | 7.10 | 6.07 | ink passes |
| 162 | Ocean Depth | NATURE | horizon arc | 17.70 | 13.87 | 10.45 | 8.19 | ink passes |
| 163 | Mountain Dawn | NATURE | horizon arc | 16.02 | 12.33 | 8.31 | 6.39 | ink passes |
| 164 | Desert Mirage | NATURE | horizon arc | 16.87 | 13.42 | 8.59 | 6.83 | ink passes |
| 165 | Arctic Silence | NATURE | horizon arc | 17.78 | 14.78 | 13.64 | 11.34 | ink passes |
| 166 | Tropical Escape | NATURE | horizon arc | 14.31 | 9.45 | 8.18 | 5.41 | ink passes; accent needs a use-level check |
| 167 | Rainforest Life | NATURE | horizon arc | 17.37 | 14.15 | 9.61 | 7.83 | ink passes |
| 168 | Autumn Leaves | NATURE | horizon arc | 17.14 | 15.09 | 8.74 | 7.70 | ink passes |
| 169 | Winter Cabin | NATURE | horizon arc | 17.98 | 15.39 | 13.05 | 11.17 | ink passes |
| 170 | Sakura Garden | NATURE | horizon arc | 17.65 | 15.71 | 10.25 | 9.12 | ink passes |
| 171 | Golden Coast | NATURE | horizon arc | 14.10 | 15.80 | 2.29 | 2.56 | ink passes; accent needs a use-level check |
| 172 | Midnight Ocean | NATURE | horizon arc | 17.34 | 15.46 | 11.51 | 10.26 | ink passes |
| 173 | Wild Savannah | NATURE | horizon arc | 16.76 | 14.61 | 7.57 | 6.60 | ink passes |
| 174 | Misty Valley | NATURE | horizon arc | 16.19 | 14.04 | 9.81 | 8.51 | ink passes |
| 175 | Blooming Fields | NATURE | horizon arc | 14.02 | 15.01 | 2.27 | 2.43 | ink passes; accent needs a use-level check |
| 176 | Volcanic Earth | NATURE | horizon arc | 17.83 | 16.56 | 7.07 | 6.57 | ink passes |
| 177 | Celestial Earth | NATURE | horizon arc | 18.85 | 17.15 | 17.94 | 16.33 | ink passes |
| 178 | River Serenity | NATURE | horizon arc | 16.20 | 14.44 | 7.33 | 6.53 | ink passes |
| 179 | Cloud Kingdom | NATURE | horizon arc | 11.85 | 13.58 | 1.89 | 2.17 | ink passes; accent needs a use-level check |
| 180 | Lunar Landscape | NATURE | horizon arc | 17.66 | 15.80 | 12.65 | 11.32 | ink passes |
| 181 | Retro Wave | OTHER | ring, hands only | 18.01 | 16.81 | 5.71 | 5.33 | ink passes; accent needs a use-level check |
| 182 | VHS Memories | OTHER | ring, digital readout | 15.64 | 13.79 | 7.98 | 7.04 | ink passes |
| 183 | Pixel Era | OTHER | two columns, stacked | 19.72 | 17.84 | 16.18 | 14.64 | ink passes |
| 184 | Analog Dreams | OTHER | ring, hands only | 12.52 | 14.71 | 4.82 | 5.66 | ink passes; accent needs a use-level check |
| 185 | Synthwave Sunset | OTHER | ring, digital readout | 16.80 | 14.92 | 7.50 | 6.66 | ink passes |
| 186 | Classic Terminal | OTHER | two columns, stacked | 18.43 | 17.13 | 15.09 | 14.02 | ink passes |
| 187 | Arcade 1985 | OTHER | ring, hands only | 18.74 | 17.38 | 14.00 | 12.99 | ink passes |
| 188 | Vintage Office | OTHER | ring, digital readout | 11.32 | 13.31 | 4.85 | 5.70 | ink passes; accent needs a use-level check |
| 189 | Old School Tech | OTHER | two columns, stacked | 10.19 | 12.68 | 4.78 | 5.94 | ink passes; accent needs a use-level check |
| 190 | Cassette Dreams | OTHER | ring, hands only | 16.05 | 13.97 | 7.15 | 6.22 | ink passes |
| 191 | Retro Gridline | OTHER | ring, digital readout | 18.02 | 16.76 | 13.16 | 12.24 | ink passes |
| 192 | Neon Nostalgia | OTHER | two columns, stacked | 17.16 | 15.64 | 5.09 | 4.64 | ink passes; accent needs a use-level check |
| 193 | Pixel Sunset | OTHER | ring, hands only | 16.93 | 15.00 | 9.03 | 8.00 | ink passes |
| 194 | Mechanical Age | OTHER | ring, digital readout | 15.77 | 14.20 | 6.27 | 5.65 | ink passes |
| 195 | Typewriter Desk | OTHER | two columns, stacked | 12.94 | 14.51 | 5.51 | 6.18 | ink passes |
| 196 | CRT Vision | OTHER | ring, hands only | 18.12 | 17.08 | 8.87 | 8.36 | ink passes |
| 197 | Golden Age | OTHER | ring, digital readout | 17.82 | 16.10 | 9.06 | 8.18 | ink passes |
| 198 | Retro Future | OTHER | two columns, stacked | 12.59 | 14.55 | 2.46 | 2.84 | ink passes; accent needs a use-level check |
| 199 | Neon Arcade City | OTHER | ring, hands only | 17.69 | 16.24 | 5.72 | 5.25 | ink passes; accent needs a use-level check |
| 200 | Timeless Classic | OTHER | ring, digital readout | 14.09 | 15.79 | 11.68 | 13.09 | ink passes |
| 201 | Fluid Motion | OTHER | two columns, stacked | 17.13 | 15.79 | 5.22 | 4.81 | ink passes; accent needs a use-level check |
| 202 | Color Theory | OTHER | ring, hands only | 17.43 | 15.91 | 5.80 | 5.30 | ink passes; accent needs a use-level check |
| 203 | Abstract Dimension | OTHER | ring, digital readout | 17.06 | 15.12 | 7.52 | 6.66 | ink passes |
| 204 | Liquid Spectrum | OTHER | two columns, stacked | 18.53 | 17.12 | 11.05 | 10.20 | ink passes |
| 205 | Geometric Pulse | OTHER | ring, hands only | 19.80 | 18.26 | 6.90 | 6.36 | ink passes |
| 206 | Chromatic Flow | OTHER | ring, digital readout | 17.34 | 15.42 | 7.72 | 6.87 | ink passes |
| 207 | Fractal Universe | OTHER | two columns, stacked | 16.96 | 15.89 | 4.73 | 4.43 | ink passes; accent needs a use-level check |
| 208 | Motion Canvas | OTHER | ring, hands only | 16.96 | 15.43 | 8.07 | 7.34 | ink passes |
| 209 | Digital Sculpture | OTHER | ring, digital readout | 17.64 | 15.91 | 11.44 | 10.32 | ink passes |
| 210 | Infinite Shapes | OTHER | two columns, stacked | 17.61 | 15.82 | 10.83 | 9.73 | ink passes |
| 211 | Gradient Theory | OTHER | ring, hands only | 16.98 | 15.78 | 8.20 | 7.62 | ink passes |
| 212 | Liquid Marble | OTHER | ring, digital readout | 18.05 | 16.42 | 8.13 | 7.39 | ink passes |
| 213 | Spectrum Wave | OTHER | two columns, stacked | 17.89 | 16.21 | 10.89 | 9.87 | ink passes |
| 214 | Polygon World | OTHER | ring, hands only | 14.69 | 12.65 | 7.14 | 6.15 | ink passes |
| 215 | Optical Illusion | OTHER | ring, digital readout | 18.16 | 16.75 | 16.16 | 14.90 | ink passes |
| 216 | Soft Morph | OTHER | two columns, stacked | 12.90 | 14.96 | 3.06 | 3.55 | ink passes; accent needs a use-level check |
| 217 | Monolith Studio | OTHER | ring, hands only | 16.05 | 14.57 | 6.29 | 5.71 | ink passes |
| 218 | Dream Geometry | OTHER | ring, digital readout | 10.12 | 12.36 | 1.89 | 2.31 | ink passes; accent needs a use-level check |
| 219 | Pixel Fusion | OTHER | two columns, stacked | 17.36 | 15.88 | 10.55 | 9.65 | ink passes |
| 220 | Creative Spectrum | OTHER | ring, hands only | 17.86 | 15.92 | 11.02 | 9.81 | ink passes |
| 221 | RYXO Signature | OTHER | ring, digital readout | 17.43 | 16.43 | 4.42 | 4.16 | ink passes; accent needs a use-level check |
| 222 | Dark Matter | OTHER | two columns, stacked | 17.12 | 16.28 | 2.86 | 2.72 | ink passes; accent needs a use-level check |
| 223 | Solar Empire | OTHER | ring, hands only | 18.59 | 17.52 | 8.80 | 8.29 | ink passes |
| 224 | Elemental Balance | OTHER | ring, digital readout | 16.49 | 14.16 | 7.64 | 6.57 | ink passes |
| 225 | Infinity Garden | OTHER | two columns, stacked | 17.79 | 15.66 | 9.92 | 8.73 | ink passes |
| 226 | Midnight Library | OTHER | ring, hands only | 16.24 | 14.86 | 5.99 | 5.48 | ink passes; accent needs a use-level check |
| 227 | Dream Portal | OTHER | ring, digital readout | 17.38 | 16.01 | 4.65 | 4.28 | ink passes; accent needs a use-level check |
| 228 | Iron Horizon | OTHER | two columns, stacked | 17.42 | 15.39 | 6.99 | 6.18 | ink passes |
| 229 | Blue Silence | OTHER | ring, hands only | 17.45 | 15.91 | 5.34 | 4.87 | ink passes; accent needs a use-level check |
| 230 | Golden Eclipse | OTHER | ring, digital readout | 17.97 | 16.65 | 9.56 | 8.85 | ink passes |
| 231 | Blackout Protocol | OTHER | two columns, stacked | 16.63 | 15.97 | 4.22 | 4.05 | ink passes; accent needs a use-level check |
| 232 | Oceanic Glass | OTHER | ring, hands only | 17.72 | 15.27 | 10.19 | 8.78 | ink passes |
| 233 | Emberfall | OTHER | ring, digital readout | 17.90 | 16.90 | 7.11 | 6.71 | ink passes |
| 234 | Silent Aurora | OTHER | two columns, stacked | 17.99 | 16.61 | 10.28 | 9.49 | ink passes |
| 235 | Crimson Cathedral | OTHER | ring, hands only | 16.69 | 15.73 | 3.06 | 2.89 | ink passes; accent needs a use-level check |
| 236 | Floating Islands | OTHER | ring, digital readout | 16.41 | 13.54 | 10.95 | 9.03 | ink passes |
| 237 | Solar Flare | OTHER | two columns, stacked | 18.95 | 17.55 | 9.40 | 8.70 | ink passes |
| 238 | Ancient Future | OTHER | ring, hands only | 16.40 | 14.86 | 6.27 | 5.68 | ink passes |
| 239 | Dimension X | OTHER | ring, digital readout | 17.76 | 16.61 | 5.51 | 5.15 | ink passes; accent needs a use-level check |
| 240 | Eternal Nexus | OTHER | two columns, stacked | 17.98 | 16.55 | 10.93 | 10.06 | ink passes |
| 241 | Vertical Metropolis | ARCHITECTURE | square frame | 16.99 | 15.58 | 8.20 | 7.52 | ink passes |
| 242 | Concrete Architecture | ARCHITECTURE | square frame | 16.95 | 15.27 | 11.11 | 10.00 | ink passes |
| 243 | Coastal Cityscape | ARCHITECTURE | square frame | 17.24 | 14.72 | 7.79 | 6.65 | ink passes |
| 244 | Quantum Laboratory | TECHNICAL | two columns, day bar | 17.31 | 15.44 | 9.20 | 8.21 | ink passes |
| 245 | Stellar Observatory | TECHNICAL | two columns, day bar | 17.92 | 16.79 | 10.15 | 9.51 | ink passes |
| 246 | Molecular Lab | TECHNICAL | two columns, day bar | 17.16 | 15.32 | 12.99 | 11.60 | ink passes |
| 247 | Aviation Cockpit | TECHNICAL | two columns, day bar | 17.30 | 15.40 | 10.52 | 9.36 | ink passes |
| 248 | Railway Control | ARCHITECTURE | square frame | 17.12 | 14.93 | 8.90 | 7.76 | ink passes |
| 249 | Engine Engineering | TECHNICAL | two columns, day bar | 17.36 | 15.04 | 3.73 | 3.23 | ink passes; accent needs a use-level check |
| 250 | Aurora Borealis | NATURE | horizon arc | 18.01 | 16.63 | 10.29 | 9.50 | ink passes |
| 251 | Compiler Garden | TECHNICAL | two columns, day bar | 18.76 | 17.05 | 11.27 | 10.24 | ink passes |
| 252 | Packet Storm | TECHNICAL | two columns, day bar | 17.65 | 16.40 | 9.41 | 8.74 | ink passes |
| 253 | Night Shift Terminal | TECHNICAL | two columns, day bar | 18.56 | 16.76 | 11.85 | 10.70 | ink passes |
| 254 | Vinyl Loft | OTHER | ring, digital readout | 17.84 | 15.90 | 9.04 | 8.06 | ink passes |
| 255 | Arena Lights | OTHER | two columns, stacked | 18.46 | 16.91 | 7.58 | 6.94 | ink passes |
| 256 | Debug Den | TECHNICAL | two columns, day bar | 18.37 | 17.43 | 7.30 | 6.92 | ink passes |
| 257 | Firmware Bench | TECHNICAL | two columns, day bar | 17.88 | 15.65 | 7.64 | 6.69 | ink passes |
| 258 | Stack Trace | TECHNICAL | two columns, day bar | 9.08 | 5.81 | 8.99 | 5.75 | ink passes |
| 259 | Mixtape Room | OTHER | ring, hands only | 13.59 | 11.25 | 4.14 | 3.43 | ink passes; accent needs a use-level check |
| 260 | Live Set | OTHER | ring, digital readout | 18.99 | 17.07 | 10.93 | 9.83 | ink passes |
| 261 | Cipher Room | TECHNICAL | two columns, day bar | 11.98 | 7.65 | 9.74 | 6.22 | ink passes |
| 262 | Byte Kitchen | TECHNICAL | two columns, day bar | 17.94 | 15.90 | 8.82 | 7.81 | ink passes |
| 263 | Satellite Uplink | TECHNICAL | two columns, day bar | 18.22 | 16.38 | 7.80 | 7.01 | ink passes |
| 264 | Radio Booth | OTHER | two columns, stacked | 18.04 | 16.39 | 7.36 | 6.69 | ink passes |
| 265 | Encore | OTHER | ring, hands only | 19.28 | 17.21 | 11.98 | 10.69 | ink passes |
| 266 | Patch Bay | TECHNICAL | two columns, day bar | 17.69 | 15.74 | 10.68 | 9.50 | ink passes |
| 267 | Final Cut | OTHER | two columns, stacked | 18.08 | 16.42 | 5.41 | 4.91 | ink passes; accent needs a use-level check |
| 268 | Majlis | OTHER | ring, hands only | 17.24 | 15.20 | 8.47 | 7.47 | ink passes |
| 269 | Mashrabiya | OTHER | ring, digital readout | 16.12 | 13.48 | 8.52 | 7.12 | ink passes |
| 270 | Thuluth | OTHER | two columns, stacked | 17.40 | 15.74 | 9.35 | 8.46 | ink passes |
| 271 | Cold Storage | TECHNICAL | two columns, day bar | 15.92 | 13.37 | 9.68 | 8.13 | ink passes |
| 272 | Orchid Hour | OTHER | ring, digital readout | 6.62 | 12.46 | 5.13 | 9.66 | ink passes; accent needs a use-level check |
| 273 | Morning Paper | OTHER | two columns, stacked | 15.46 | 17.12 | 10.20 | 11.30 | ink passes |
| 274 | Tram Line | OTHER | ring, hands only | 10.99 | 8.04 | 7.93 | 5.80 | ink passes |
| 275 | Kiln | OTHER | ring, digital readout | 17.07 | 15.06 | 5.89 | 5.20 | ink passes; accent needs a use-level check |
| 276 | Aurora Drift | NATURE | horizon arc | 17.83 | 16.14 | 11.28 | 10.21 | ink passes |
| 277 | Starfield Warp | SCI_FI | hexagon | 18.65 | 17.26 | 10.26 | 9.50 | ink passes |
| 278 | Neon Rain | CYBERPUNK | hexagon | 18.37 | 17.17 | 11.60 | 10.84 | ink passes |
| 279 | Ember Rise | OTHER | two columns, stacked | 18.57 | 17.15 | 8.77 | 8.10 | ink passes |
| 280 | Plasma Tide | TECHNICAL | two columns, day bar | 18.97 | 16.76 | 10.60 | 9.37 | ink passes |
| 281 | Orbit Rings | SCI_FI | hexagon | 18.04 | 17.02 | 7.63 | 7.20 | ink passes |
| 282 | Grid Pulse | GAMING | two columns, colon | 18.48 | 17.18 | 5.49 | 5.11 | ink passes; accent needs a use-level check |
| 283 | Cloud Morph | MINIMAL | square frame | 18.37 | 16.38 | 10.66 | 9.50 | ink passes |
| 284 | Mashrabiya Light | ARCHITECTURE | square frame | 17.78 | 16.39 | 8.73 | 8.04 | ink passes |
| 285 | Girih Constellation | OTHER | two columns, stacked | 18.37 | 16.15 | 11.85 | 10.42 | ink passes |
| 286 | Naskh Manuscript | PRODUCTIVITY | two columns, day bar | 17.60 | 16.02 | 11.75 | 10.69 | ink passes |
| 287 | Kufic Horizon | MINIMAL | square frame | 18.36 | 15.95 | 10.05 | 8.73 | ink passes |
| 288 | Andalusian Arch | ARCHITECTURE | square frame | 18.42 | 16.66 | 9.85 | 8.91 | ink passes |
| 289 | Muqarnas Dusk | ARCHITECTURE | square frame | 18.83 | 17.42 | 12.71 | 11.75 | ink passes |
| 290 | Dwarf Hall | OTHER | ring, digital readout | 15.97 | 14.59 | 6.37 | 5.82 | ink passes |
| 291 | Chamfered Steel | TECHNICAL | two columns, day bar | 16.43 | 14.80 | 8.84 | 7.96 | ink passes |
| 292 | Paper Cut | MINIMAL | square frame | 14.83 | 16.56 | 8.59 | 9.59 | ink passes |
| 293 | Inner Workshop | PRODUCTIVITY | two columns, day bar | 15.88 | 14.70 | 6.66 | 6.16 | ink passes |
| 294 | Terminal Skin | TECHNICAL | two columns, day bar | 17.71 | 15.77 | 10.21 | 9.09 | ink passes |
| 295 | Ledger Green | PRODUCTIVITY | two columns, day bar | 15.97 | 14.14 | 9.84 | 8.71 | ink passes |
| 296 | Blueprint Room | TECHNICAL | two columns, day bar | 16.42 | 14.46 | 8.23 | 7.24 | ink passes |
| 297 | Diwani Flow | ARCHITECTURE | square frame | 17.04 | 15.50 | 8.29 | 7.54 | ink passes |
| 298 | Andalus Garden | ARCHITECTURE | square frame | 16.84 | 14.92 | 10.10 | 8.95 | ink passes |
| 299 | Kufic Ledger | ARCHITECTURE | square frame | 17.19 | 15.44 | 8.20 | 7.37 | ink passes |
| 300 | Solar Tide | SCI_FI | hexagon | 17.75 | 16.28 | 9.13 | 8.37 | ink passes |
