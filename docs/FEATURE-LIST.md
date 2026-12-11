# RYXO - what the build actually has

Written for the site's descriptions. One line per feature, grouped the way a customer reads it. Every line below is
something the current build does; anything the build cannot do is in the last section and should be said plainly on the
site rather than left out. Counts are from the code today, not from the plan.

## Look and feel
- 300 desktop themes, each a full redesign: its own wallpaper scene, palette, card shapes, dock, clock face and icon treatment. The last 25 are the deep themes (animated backgrounds, Arabic backgrounds, backgrounds that reshape the window edges and backgrounds that change the application from the inside); all 300 are registered and rendering in the Infinity build. Every edition carries all of them.
- 20 skins that change shape, density, spacing and type as well as colour, and pair with any theme.
- Theme Studio (Infinity only) for building a theme from a palette and a scene, and the theme editor card on the Themes page in every edition: preview a theme, preview it, export and import it, apply it instantly.
- Skin editor: colour, font, corner radius and glow, saved as JSON.
- Performance mode that drops glow and shadows.
- Desktop surface: wallpaper, layered glass cards, a live clock, a dock (34 dock styles), a media card with transport controls, a spectrum visualizer, and an in-app notification centre.
- Desktop widgets: clock, calendar, CPU/memory/network/storage monitors and notes, with positions remembered between runs.
- Visual Studio (Infinity only; Max and Lite ship without it): arrange overlay panels on a canvas, snap to an 8 px grid, reorder layers, undo and redo, save layouts as JSON and import them back with a check before they replace the canvas.
- Wallpaper changes go through the system's own API on Windows and on GNOME, and where the system will not allow it the app says so instead of pretending.

## Dashboard and system
- Live CPU, RAM, storage and network, sampled every second and drawn as sparklines.
- GPU: the app names the adapter. It does not show a load figure, because no portable API exposes one.
- Temperature appears only when the firmware exposes a sensor; otherwise the card says it is not available.
- Cards can be hidden and shown, and the layout persists.
- System page: OS, CPU, memory, storage, graphics, network adapters, sensors, displays, and a capability table that says what this machine can and cannot do.
- Crash recovery: an unclean exit is noticed on the next start, safe mode engages, and the app tells you what happened.

## Gaming (Max and Infinity; Lite ships without gaming mode)
- Game detection and per-game profiles.
- Graceful close of background apps with a protected-process deny list, so system processes are never touched.
- Before-and-after measurements, and no interference with anti-cheat.

## Automation
- Seven profiles: Gaming, Work, Study, Night, Performance, Battery Saving, Custom.
- Rules that fire on a schedule, on an application launching, on a game starting, and on fullscreen.
- Every rule is shown as a plain sentence before you save it.
- Trigger types the build does not support are listed as unsupported rather than half-wired.

## Lisa, the assistant (Infinity only)
- The assistant, and the command engine behind it, are in the Infinity edition. Max and Lite ship without the assistant page, the RYXO AI link and the Integration Manager, so nothing in this section applies to them.
- Works with no key: a preset assistant that answers from the app's own real capabilities and live counters, in English and Arabic.
- Bring your own key for a real model over an OpenAI-compatible endpoint; the key is stored with owner-only permissions and never logged.
- Answers arrive whole, and conversations last for the session only. The page says both.
- Lisa's Egyptian voice and her hearing are optional components, each checked against the publisher's own SHA-256 before it is kept. The page that installed them is gone from every edition; About states the application's own size and licence, and THIRD-PARTY-NOTICES.txt in the installation folder carries the attributions.

## Tools
- Launcher: every application this machine already has, read from the system's own shortcuts. Nothing downloaded, nothing bundled.
- Clipboard Center with history.
- Icon Studio for designing and applying icons (Infinity only).
- Mod Forge (Infinity only): builds .ryxomod packages that carry a description, not a program. It changes nothing on your system by itself.
- Recovery and Backup: a backup of the app's own data with checksums recorded, and a restore.

## Languages
- The interface offers seven languages with a coverage figure beside the selector.
- All seven are complete: English, Arabic, Spanish, French, German, Brazilian Portuguese and Simplified Chinese.
- Measured by `tools/i18n-coverage.py --strict` today: 1167 interface strings, and 0 of them fall back to English in any
  of the six translated languages, with 0 interface-map keys missing. Arabic carries 1935 content rows, Spanish 1804,
  Brazilian Portuguese 1783, and French, German and Simplified Chinese 1781 each.
- English is the source language.

## Editions
- Lite, Max and Infinity are one build with capabilities removed, computed from a single master list, so a lower edition can only lack something, never gain it.

## Packaging
- Linux images (Lite and Full) are built as self-contained bundles and started from their own bundled runtime.
- The Windows build is produced by the packaging script. It has not been run on Windows hardware here, and the site should not claim it has.
- Checksums are computed from the bytes actually written, never typed in.

## What the site must not claim
- A GPU load figure.
- Any sensor the machine does not have.
- An optional-parts page. The Components page left every edition in `2d1628f`; About states the application's size and
  licence, and `THIRD-PARTY-NOTICES.txt` in the installation folder carries the attributions.
- A plugin system. There is no plugin loader, no permission prompt and no plugin page in this build.
- Windows toasts: the notification centre is inside the app.
- A signed installer, or an auto-update channel: neither exists yet.
- That the Windows build was tested on Windows.
