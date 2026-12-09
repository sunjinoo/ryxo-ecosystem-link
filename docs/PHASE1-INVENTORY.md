# Phase 1 audit: technical inventory

Written against the master specification received 2026-12-08. Statuses use the vocabulary in its section 26:
Not Started, In Progress, Implemented, Build Verified, Tested, Tested on Windows, Tested on Linux, Blocked,
Requires External Environment.

Audited at commit 6457a89 of `/downloads/desktop-studio-x`. Nothing in this file is a claim about a machine other
than the one it was written on: Linux 6.1.189+, no Windows machine, no media player, no session tray host.

## 1. Stack, as it actually is

| Item | Fact | How it was established |
| --- | --- | --- |
| Language | Java | source tree |
| JDK | Temurin OpenJDK 17.0.21.1+2 | `java -version`, `~/jdk/jdk-17.0.21.1+2` |
| Compile target | `--release 17` | `build.sh` |
| GUI framework | JavaFX 17.0.13, classpath launch (no modules, no jlink in use) | `build.sh`, jars in `~/jfx` |
| Build system | plain `javac` + `jar` through `build.sh`; no Maven, no Gradle | `build.sh` |
| Packaging | shell scripts: AppImage, deb, lite/full zips, Windows SFX (7-Zip module) | `packaging/` |
| Dependencies | OSHI 6.6.5, JNA 5.14.0 + jna-platform, sqlite-jdbc 3.46.1.3, slf4j-api 2.0.13 | `~/libs`, `THIRD-PARTY-NOTICES.txt` |
| Source size | 56 Java files, 9,681 lines; 12 view classes | `find`/`wc` |
| Resources | `app.css`, `branding/` (mark at 7 sizes), `i18n/ar.tsv`, `skins/library.rsk` (packed) + `skins/vocabulary.json`, `THIRD-PARTY-NOTICES.txt` | `app/resources/` |
| Automated tests | none: no test framework, no test sources | repository |

## 2. Feature inventory

Statuses are for this machine unless stated.

| Area | What exists | Status |
| --- | --- | --- |
| Application shell, navigation, 12 pages | `ui/Shell`, `ui/views/*` | Tested on Linux |
| Theme engine (apply, live, per-scene stylesheet) | `theme/ThemeEngine` | Tested on Linux |
| Theme editor (colours, fonts, radius, glow, save, export, import) | `ui/views/ThemesView` | Tested on Linux |
| Compose from parts, save composition, apply, persist | `Theme.parts`, `ThemeEngine.applyComposite` | Tested on Linux |
| Theme library | 3,120 generated entries + 14 designed built-in themes, packed in `library.rsk` | Implemented; **does not meet the new target** (see 4) |
| Preview renderer | drawn mock desktops, 8 composition archetypes | Implemented; **the spec now asks for real screenshots instead** |
| Settings, persistence, profiles of settings only | `core/Settings` | Tested on Linux |
| Live system counters (CPU, memory, GPU, disk, network, temperature) | `metrics/MetricsService` via OSHI | Tested on Linux |
| Dashboard | `ui/views/DashboardView` | Tested on Linux |
| Desktop widgets (clock, calendar, CPU, memory, network, storage, notes) | `widgets/WidgetHost`, real always-on-top frameless stages, positions saved | Tested on Linux |
| Widgets that need a media session or audio capture | declared, refuse, and say why (`WidgetKind`) | Implemented, Blocked (no portable API here) |
| Wallpaper set through the OS API | `desktop/WallpaperService`, GNOME path | Tested on Linux; other desktops unsupported |
| Wallpaper rotation | `ui/views/DesktopView` | Implemented, not exercised end to end |
| Folder tiles on the desktop page | `ui/views/DesktopView` | Tested on Linux |
| Automation engine (triggers, actions, rules, history) | `automation/AutomationEngine`, `Rule`, `ui/views/AutomationView` | Tested on Linux |
| Gaming mode (detection, profiles, guarded process handling) | `gaming/GamingMode`, `GameDetector` | Implemented; detection Tested on Linux, Windows path Requires External Environment |
| Plugin host with declared permissions and approval | `plugins/PluginManager`, `PluginApi` | Tested on Linux (no third-party plugin exercised) |
| Backup and restore of settings and user themes | `core/BackupService` | Implemented, not exercised end to end |
| System journal, crash guard, activity log | `system/SystemJournal`, `ui/CrashGuard` | Tested on Linux |
| Tray, close-to-tray, start-with-session | `core/TrayService`, `core/Autostart` | Autostart Tested on Linux; tray Blocked here (no tray host in this environment) |
| Playback detection and apply-on-play | `core/PlaybackWatcher` (MPRIS over dbus-send) | Implemented, wiring Tested with a test hook; **real detection not tested** (no player) |
| Assistant (rule-based answers about the app, presets, self-test) | `ai/Assistant`, `Preset`, `SelfTest` | Implemented, Tested on Linux |
| Notifications | `core/Notifications` | Tested on Linux |
| Arabic localisation, RTL | `i18n/I18n`, `T`, `ar.tsv` | Tested on Linux; incomplete coverage |
| English localisation | source strings are English | Tested on Linux |
| Windows-specific integration | `packaging/build-windows.sh`, `packaging/windows/ryxo.ico`, `ui/PlatformInfo` branches | Implemented; **not Tested on Windows** (no Windows machine) |
| Installer (Linux AppImage, deb, zips; Windows SFX) | `packaging/` | Build Verified on Linux; Windows SFX structurally verified only |
| Website | not part of this repository; assets and data supplied to its agent | out of scope here |

## 3. Missing against the new specification

| Feature | Status | Note |
| --- | --- | --- |
| Lisa voice assistant: speech recognition, TTS, wake word, local models | Not Started | no speech code of any kind in the tree |
| Launcher, application search, file search, command search | Not Started | |
| Clipboard centre and history | Not Started | |
| Screenshot studio, region capture, annotation | Not Started | |
| Profiles system (gaming, work, minimal, custom; switch, export, import) | Not Started | only settings persistence exists |
| Marketplace, extensions SDK, package builder, sandbox | Not Started | plugin host exists; no SDK, no catalog |
| Local AI models and model manager | Not Started | |
| FPS overlay, benchmark lab, resource budget manager | Not Started | |
| Multi-monitor studio, edge panels, desktop blueprint, dynamic desktop | Not Started | |
| Cursor theme manager, icon and folder studio, animated wallpapers | Not Started | wallpaper set and folder tiles exist |
| Installer with per-component selection, dependency resolution, repair | Not Started | current installers are whole-package |
| Accessibility studio | Not Started | reduced-motion switch exists in the theme page |
| Editions named Standard and Mixed | Not present | the build has Lite/Full profiles and an Infinity Edition label; the names in the spec do not exist here |

## 4. The theme library does not meet the new target

The library today is generated: 26 palettes x 12 shapes = 312 full entries, plus 312 for each of nine parts, all
combinations of the same two axes, plus 14 hand-designed themes. The specification asks for about 270 genuinely
distinct complete themes with their own assets, typography, components, metadata (version, author, licence,
compatibility) and real screenshots.

So the 3,120 entries are candidates, not a product. The work is selection and design, not more generation: keep
what can be made genuinely distinct, design the rest toward the category allocation in section 7, and give every
kept theme the metadata and the real preview the spec requires.

## 5. What the specification changes about the work in flight

1. Previews: from drawn mock desktops to real screenshots of the application with the theme applied. The capture
   path already exists (`--snapshot`, `--size`, `-Ddsx.detail=<id>`), so this is a batch capture and a data change,
   not a new renderer.
2. Library: stop generating; move to about 270 designed themes.
3. Language: Arabic stays primary. Only Arabic and English tables exist; fr/es/de are declared in code but absent.
4. Reporting: section 26 statuses from here on.

## 6. Constraints of this environment, stated once

- No Windows machine: every Windows path is Implemented or Build Verified at best, never Tested on Windows.
- No tray host, no media player, no audio capture device: tray, now-playing and visualiser cannot be exercised here.
- No RPM tooling and no root: an rpm package cannot be produced here.

## 7. Phase 2 result (architecture)

The shared-core / platform-adapter split now exists for the system-facing operations:
`com.dsx.platform.PlatformAdapter` with `LinuxAdapter`, `WindowsAdapter`, `MacAdapter` and an
`UnsupportedAdapter`, chosen once by the real operating system in `Platforms.current()`.
`WallpaperService` and `Autostart` became thin facades over it, with their public methods unchanged.

Statuses after that change:
- Wallpaper set, wallpaper read-back, autostart enable/disable/read-back: Tested on Linux.
- The Windows and macOS implementations of the same interface: Build Verified (compiled here), not
  tested on their own systems.
- `PlaybackWatcher`, `GamingMode`, `GameDetector` and the Windows shell integration still branch on the
  platform inside their own classes; they move to adapters as their phases come up.

`./selftest.sh` runs 37 checks over the logic and state paths (JSON, settings, theme and skin-pack round
trips, rules, adapter selection, a real autostart write/read/remove) and reports what it does not cover.
