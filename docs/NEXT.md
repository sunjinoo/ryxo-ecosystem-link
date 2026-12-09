> Order set by the publisher on 7 Dec 2026: localisation tranches, then the five missing themes, then the
> skin families (short plan first), then the **Windows integration layer** (state journal and restore first),
> then the installer. The marketplace and the SDK come after the system layer, not before it.
> See docs/ARCHITECTURE.md and docs/WINDOWS-LAYER.md.

# Queue and standing decisions (updated as work lands)

Order set by the publisher on 7 December 2026.

1. **Arabic localisation to completion.** Source-string table `app/resources/i18n/ar.tsv`, looked up with
   `T.t("English source")`, patterns through `T.fmt`. Pages done: dashboard, settings, theme engine, visual
   studio, system information, desktop customisation, plugins, automation. Remaining: gaming, assistant,
   about, the generated rule summaries, the desktop widget area (being rewritten for desktop-level widgets),
   and the top bar.
2. **Skin descriptions generated, not hand-translated.** Approved: the 430 descriptions are built from a
   vocabulary (26 palette identity lines, 10 shape phrases, the glue sentence), so the vocabulary goes in the
   table and the description is composed in the active language. Skin and theme names stay Latin. Any
   hand-written description that does not decompose goes in the table individually and gets reported.
3. **Five missing themes**: Infinity Neon, Quantum Glass, Phantom Dark, Solar Orange, Minimal Studio. Each has
   to differ in layout, navigation, card structure, typography, borders, animation and transparency, not in
   accent colour alone. One capture each when they land.
4. **Desktop-level widget host**: widgets as separate always-on-top, title-bar-less, transparent, draggable
   windows on the real desktop; position saved per widget; the host survives the app being closed to the tray
   and positions persist across a restart. Where a platform cannot do it, the page says so.
5. **Real now-playing widget**: MPRIS over D-Bus on Linux, system transport controls on Windows (written,
   unverified). Shows title, artist and play state, honest when nothing is playing. Prove with a real track.
6. **Installer work**: full-edition installer that installs the whole 1.13 GB tree, plus CMD and PowerShell
   install, uninstall, repair and diagnostics scripts with documented switches, alongside the wizard.

Standing rules: no fabricated values, no fake captures, no claimed compatibility, Windows-only paths marked
unverified, the stack stays Java 17 + JavaFX, the site is not touched from this task.

7. **Skin families (planned, plan required before building).** The library gains distinct families, not one kind:
   injected system skins (the system-level family, Windows-only, written and marked unverified), desktop skins
   (the desktop-widget family, native runtime), full skins that change everything, and partial skins that change
   one element. Over 400 entries, genuinely varied. Separate Arabic and English skin families: an Arabic skin
   carries Arabic-Indic figures where they belong, an Arabic clock and date, RTL as a property of the skin, and a
   visual language from Arabic geometry rather than a recoloured dark dashboard. Full skins reach the wallpaper
   (through the capability layer) and the lock screen (Windows-only, marked unverified). Come back with a short
   plan naming the families, counts per family and what an Arabic skin contains before generating hundreds.

## After the 496560d republish (2026-12-07)
- RPM: no rpmbuild and no root here; plan is to unpack the rpm tooling into a private prefix and validate with that same binary. Not started.
- Coverage counter: ignore separators and the product name so the "missing" number counts real gaps only.
- Skin library pages, search and previews per docs/SKIN-LIBRARY-PLAN.md.
- Windows integration layer implementation (every Windows call stays marked unverified until it runs on Windows).
- Three more languages with real content (fr, es, de); they stay hidden by shippable() until complete.

## Queued for the next rebuild (freeze in place until he has run the Windows build)
- Verification markers removed from the interface and from the Windows README (PlatformInfo notes, README section). Source is done; the published package still carries the old wording.
- Everything else waits for his report: fix the batch of real defects in one rebuild, not one at a time.

## Landed 2026-12-08 (naming split and compose)
- Naming split is in: "theme" means an entry that changes every part. A single-part entry is labelled by the part
  it changes (badge, own page, filter), in Arabic and English. Library count line says entries, not skins.
- Compose from parts is in: base theme plus one entry per part, saved under the user's name, listed with a
  COMPOSED badge, applied as one, persisted across restarts (`Theme.parts`, `ThemeEngine.applyComposite`).
- Library counts: 312 full themes, 312 for each of six parts, 2184 entries plus 14 built-in themes.
- Parts with a surface today: taskbar (.nav-rail), clock and status bar (.topbar), window frames (.card).
  Parts without a surface yet, which say so instead of applying: file lists, open apps, lock screen.

## Next piece: the parts he named that do not exist yet
Folders, the desktop area, the start menu, icon shapes, and the taskbar moved to the bottom. Each needs a real
surface in this application's own interface before entries behind it can be generated; generating 300 entries
per part that cannot change anything is not acceptable. Order: taskbar at the bottom (layout change in Shell),
then icon shapes (chip and badge geometry), then the start menu, then folders, then the desktop area. Each part
arrives with 312 entries, generated descriptions, its own preview and its own page, and a note in this file.

## Landed 2026-12-08, second pass
- Previews are mock desktops: eight composition archetypes, chosen by (paletteIndex * 5 + shapeIndex * 3) mod 8, so
  neighbours differ structurally. Spec for the site: docs/SITE-PREVIEWS.md, with one reference render per archetype.
- The library ships packed: app/resources/skins/library.rsk, magic RYXSKIN, version, entry count, deflated records,
  read only through SkinPack. The readable JSON is a build input under assets/library/. It is packaging, not
  encryption, and the report says so.
- Parts with a real surface: taskbar, taskbar at the bottom (a layout move in Shell), icon shapes (.chip),
  folders (real folder tiles on the desktop page), clock and status bar, window frames. Parts with no surface,
  which say so and refuse to apply: file lists, open apps, lock screen. Withdrawn after testing: desktop area,
  because it changed nothing visible.
- Autostart is on by default (written once, never during a capture run). Playback watcher exists (MPRIS over
  dbus-send, 2.5 s poll) and applies the saved skin with no window; verified only through -Ddsx.playbackTest=1,
  never against a real player.
- Counts: 312 full themes, 312 for each of nine parts, 3120 entries, plus 14 built-in themes. Site export:
  /downloads/site-data/skins-2026-12-08.json.
- Open: a real start-menu surface (or a plain statement that there is none), the eight-language pass on the new
  strings, and the preview renderer's browser implementation on the site.

## Queue from the publisher, 8 December 2026 (04:55), in his order

1. **Square screen / seams - DONE (e70145d).** Two causes: the pane stretched a 16:9 crop to any window
   shape (fixed: the crop now carries the pane's own aspect), and terrain layers were hard-edged flat
   polygons (fixed: composited through blurred masks, desert shimmer no longer runs edge to edge).
   Audit of all 170 wallpapers: `build/wallpaper-seam-audit.md`, 34 flagged, 5 fixed, the rest triaged
   (deliberate pixel-art and manga edges stay; abstract ones get feathered next).
2. **Window effects - DONE (7a13d9c).** `window-effects.json` in the app data folder with enabled,
   windowOpacity, cornerRadius, shadowRadius, shadowOpacity, shadowOffsetY, shadowColor, contentInset,
   backgroundBlur. Settings card shows the values, the path, and Reload / Export / Reset. Blur behind the
   window is stated as unavailable, never faked.
3. **Plugin catalogue and permissions, inside the install flow.** Catalogue signing DONE (e465ea7):
   Ed25519 signature over the official catalogue, status card on the Plugins page, proven UNSIGNED /
   VERIFIED / TAMPERED. The permission screen shown before activation is still open. `PluginApi.permissions()` already declares
   permissions; `PluginManager` has no catalogue and no approval gate. Next: an official-package catalogue
   with a trust marker, a permission screen shown before activation, approvals stored in settings, and
   activation refused until every declared permission is approved.
4. **Package signing and Lisa command execution with confirmation - DONE.** Confirmed by him. Signing
   (e465ea7) as above. Lisa (398ee16): a tool registry where every tool declares its parameters and its
   sensitivity, and a gate that refuses a sensitive or destructive call without a yes for that exact call.
   The assistant page runs the actions with a confirmation dialog; 6/6 gate checks and the four screen
   states are captured in docs/lisa-*.png. Limit: no model chooses tools yet, because no model is installed.
5. **Missing pages** against his section 22 list - first pass done. All fifteen pages in section 22 exist
   as real views and the stub class is unused. Section 19 had no page and no code: Recovery & Backup is now
   built (d3467f0 backend with 12 checks, 39a8ea0 page, capture in docs/recovery-page.png). Section 17 Mod
   Forge authoring half is built (a0439a5, 15 checks, docs/mod-forge.png); applying and importing a mod,
   developer docs and SDK remain. Section 26 encrypted files is untouched and belongs with the installer.
6. **Installer and the encryption launcher - last**, by his instruction.
7. **Games and tools**: start them, same standard as the rest. Not started yet.

## Theme queue
Next block is 171-180 (Golden Coast, Midnight Ocean, Wild Savannah, Misty Valley, Blooming Fields,
Volcanic Earth, Celestial Earth, River Serenity, Cloud Kingdom, Lunar Landscape). Each needs its own scene
recipe rather than a reused one: GOLDEN_COAST, MIDNIGHT_OCEAN, SAVANNAH_SUNSET, MISTY_VALLEY, FLOWER_FIELD,
VOLCANIC_LAVA, EARTH_ORBIT, RIVER_BEND, CLOUD_LAYERS, LUNAR_SURFACE. Reusing the existing coastal or forest
scenes would create exactly the family resemblance he called a defect.

Unparsed sentence held for confirmation: something about the whole project being brought in as an AI with
no limited set of commands. Do not act on it until the publisher confirms what it means.

## Release provenance (queued behind the render pass and the four-block spec)
- Stamp the Windows README.txt with the build commit, exactly as the Linux zips already do.
- Carry that commit in dist/manifest.json for both platforms so the listing page and releases.json read one generated value instead of being written by hand.
- Owner accepted 29c7493 as the commit the 2.0.0.1-infinity.1 Windows full package shipped from (110,778,007 bytes, sha256 737d7a96b95c7befa25ef66a0317ee131678512119c9b00a947eb219a46ec579). Do not rebuild to compare jars.

## Product-copy policy (owner's ruling, 8 Dec, supersedes earlier habits)
- The app is a final release. Nothing in the product may tell the user that something is not implemented, not available,
  not supported, not packaged, not tested or not verified. No disabled controls carrying "not available", no card
  announcing a missing figure, no "not packaged yet" rows, no "unsupported" labels. If a feature cannot work, it does
  not ship; do not ship it with a disclaimer.
- What cannot be made to work is reported to the owner, never to the screen. Ten such places are listed in the report
  of 8 Dec and await his decision each. Until he decides, they stay out of the build rather than shipping labelled.
- Verification honesty is unchanged internally: no Windows behaviour is ever reported to the owner as tested when it was
  not, and that internal record never appears as product copy inside the app.
- Block 4's nine verification items stand; item 7 is reported to the owner as unverified here, not written into the product.

## Autostart (owner's clarification, 8 Dec: essential, not optional)
The app must start with the system the way Discord, WhatsApp, MSI and Rainmeter do, as a normal entry the OS itself
lists and the owner can switch off from the system's own startup manager as well as from Settings. No control that
reports itself unsupported.

Current state: Autostart.java already writes a real entry per OS through the platform adapter - a .cmd in the Windows
Startup folder (the shell runs it and Task Manager lists it in Startup), a freedesktop entry in
$XDG_CONFIG_HOME/autostart on Linux, a LaunchAgent plist on macOS - and reads it back rather than assuming. What is
missing is that the Settings control must be present and working on those three platforms and simply absent where the
adapter cannot write an entry, with the "unsupported on this platform" string gone.

## Components (owner's flow, exact, nothing added)
Optional parts are offered at install time, first thing. Later, Settings has one section listing the downloadable
files: the owner clicks one and it downloads. No badges, no explanations, no extra surface. Anything with no source is
not in the list at all.

## Mac: settled (owner, 8 Dec) - leave it exactly as it is
No Mac version is needed, and the code costs nothing, so nothing is removed and nothing is built. The eleven files that
carry the Mac path stay untouched, and the removal is off the queue for good. No Mac claim on the site.

## Separate per-platform builds (owner's requirement, 8 Dec) - today this is a defect
The Windows build and the Linux build are different builds. No artifact may contain both platforms' code.

Measured today, plainly: they are merged. Both the Linux package and the Windows package carry the same application
jar, byte for byte the same class list (77 classes), and that jar holds every platform adapter plus the Windows
User32 wrapper, so the Linux package contains Windows code and the Windows package contains Linux code. What does
differ between the two packages is the bundled runtime and the JavaFX natives, and nothing else.

The fix, to do with the macOS removal: build the application jar per platform, excluding the adapters and resources
that belong to the other systems, so a Windows jar has no Linux adapter and a Linux jar has no Windows adapter. Then
prove it by listing the classes inside each packaged jar and grepping for the other platform's adapter, and report
that listing rather than an assurance.

## Optional downloads (owner's spec, 8 Dec) - every edition, Infinity, Max and Lite
- The page shows two sizes: the complete package, meaning every file including the optional ones that push the total past
  3 GB, and the main files on their own. Both figures come from the real byte counts in the component catalogue, never typed.
- The optional files are selectable, one by one, and the download button at the end starts the single action.
- That one action delivers everything selected as a single compressed archive, not one file at a time.
This replaces the earlier description of that page. The per-platform jar split remains its own job.

## Editions are data, not builds (measured 8 Dec)
editions.json defines three: Infinity (master, 300 themes, everything), Max (Infinity minus voice assistant, hearing,
simple reading, Icon Studio, deep Windows themes, strong model; 200 themes), Lite (Max minus Lisa chat, gaming, strong
reading; theme count not stated). The master-minus-list computation and its test are real.

The build produces two profiles per platform, "lite" and "full", which are JDK module profiles, not editions: the jar,
themes, skins and backgrounds are identical in both, and full only adds jdk.jshell, jdk.compiler, javafx-media,
javafx-web and the sdk folder. No packaging script reads editions.json and the app has no edition switch at runtime, so
both published packages are the complete product under two names.

To make the editions real: enforce them at build time from editions.json, so each package contains only its own parts,
then build Lite, Max and Infinity per platform. Infinity as the complete offline bundle adds the voice model files
(about 3.2 GB). Windows packaging needs an unpacked Windows x64 JDK 17 with jmods, which is not on this machine.

## Queue as of 3d36e38

1. Inventory of everything removed, hidden or weakened because it could not be tested on Windows, project-wide,
   with the reason each was pulled and the test it now needs. Then put each back and test it on the runner.
   Anything that truly cannot run there stays out and is reported as unverified with the exact reason.
2. Finish the German table (500 of 781), write Portuguese (Brazil) and Simplified Chinese against the same 781
   keys, then rerun tools/i18n-coverage.py. Arabic, Spanish and French are complete at 781/781.
   The four newer tables are a machine first pass with product names held in English; say so in the report.
3. Packaging order: Lite first, then Max, then Infinity. Each ships only when it matches its own edition.
4. Installed-copy inventory view: what is installed, what has an update, download missing or newer from the
   site with a real size and hash and verify it. Driven by the same inventory the installer's component
   selection uses, in all three editions.
5. Widget Studio, Mod Forge, AI Desktop Architect, window effects and multi-monitor are mandatory and belong
   in Infinity only.
6. Downloads page: each edition offers a complete single archive plus, for Max and Infinity only, a selective
   download listing file names. Lite offers the complete package alone.
7. The 300 themes must include the dwarfs set and the Arabic set; confirm each by name and report the names.

## Infinity-only, mandatory (owner ruled: build, do not ask)

All five go in Infinity only: Studio, Mod Forge, AI Desktop Architect, window effects, multi-monitor.
Each must work for real and must show its own state and the reason when it cannot work, in the user's language.

AI path, both, no decision deferred:
- local model downloaded through ComponentInstaller on first use, works with no key afterwards;
- online provider path, off until the user enters their own key in settings; falls back to the local model
  when there is no key or no network. No key, endpoint or credential in the tree.

Transport work that applies to all of them:
- read proxy settings from the system (env, Windows registry, GNOME) instead of ignoring them;
- a network check that returns a reason (DNS, connect, TLS, proxy, HTTP status) rather than a boolean;
- surface that reason in each component's own state line.

## AI engines (owner spec, 09:18)

Three selectable engines by size, none baked into the main package:
- normal, 522 MB (522,186,592 bytes; the Qwen2.5-0.5B already in ai/llm/LlmManifest.java)
- a second, roughly 1 GB or a little more
- a third, very large, that covers everything

Plus a separate dedicated assistant program with its own installer: the voice assistant. It installs its model
into the add-ons folder, not the main program's tree, and manages its own model versions. A large variant of
that assistant at 7 GB or more.

All engines come from the add-ons download path through ComponentInstaller, installed on demand, each with a
published size and SHA-256 and a verification step. Every state visible with its reason. No key, endpoint or
credential in the tree.

## State at 26bc2a3

Done since the queue above: all seven languages complete at 781/781 strings; transport layer (system proxy,
readable failure reasons, verified downloads, verified shard sets); three AI engines in the catalogue with the
Hub's real sizes and checksums; visible AI state line in Studio and Mod Forge with the install action.

Placement settled by the owner: small in every edition, medium in Max and Infinity, large in Infinity only.
Infinity adds no content filters or topic limits; limits belong to Lite.

Still to build for the five Infinity components:
- AI Desktop Architect: no code at all yet. Must produce something the person can run, and show its state.
- Window effects: applied to a real window.
- Multi-monitor: real enumeration and placement.

Then: Windows test on the runner, packaging in the order Lite, Max, Infinity, then publishing, which needs the
Windows test to pass and the release confirmed.

## Installer rule (owner, 09:49)

Anything the application needs is downloaded during installation, the way a game installer installs DirectX and
the VC++ runtimes - not afterwards from inside the app.

So the installer offers the AI engine and every other required component with its real size, downloads and
verifies it during setup, and the app is complete and working on first launch. A component the person skips can
still be added later from inside the app, but that is the exception, never the default path.

The component catalogue, the engine manifests and the transport layer already carry what this needs: real sizes,
published SHA-256 values per file, set verification, progress and readable failure reasons. The installer's
component step has to drive them directly instead of the in-app state line being the first place they appear.

## Packaging state at 66e50ac

Lite for Linux exists: dist/ryxo-2.0.0-lite-linux-x64.zip, 83,389,109 bytes, sha256 20bf878f..., built
2026-12-08T11:36:11Z from 66e50ac. Verified by unzipping it, running it with its own runtime, and looking at the
window: LITE EDITION in the sidebar and the five Infinity pages absent.

Open defects and next steps, in order:
1. The footer reads "v2.0.0 infinity-1" in a Lite build because the product version string carries the edition
   word. Split the version from the edition, rebuild Lite, and look at the footer before calling it done.
2. Cut Max the same way (medium engine included, large engine absent) and verify its navigation and footer.
3. Windows: packaging/build-edition.sh <edition> windows is written but must run on a Windows machine; the one
   line that confirms it on real hardware is running it on the runner and launching the image.
4. Then the Infinity components (Architect, window effects, multi-monitor) and the Infinity package.
