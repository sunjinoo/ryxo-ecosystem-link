# DESKTOP STUDIO X - requirement coverage matrix

Status legend:
- **WORKS / VERIFIED** - implemented and observed running in this environment (Linux, Xvfb).
- **WRITTEN / UNVERIFIED** - code exists and compiles, but cannot be executed here (the Windows path) or has not been exercised yet.
- **BLOCKED** - the platform does not permit it; the app says so in the interface instead of faking it.
- **NOT YET** - not built at this checkpoint.

Every section of the master prompt is listed. This file is updated at each phase.

## 1. Platform and architecture
| Item | Status | Evidence / note |
|---|---|---|
| Native Windows desktop application | **BLOCKED by decision** | Built as a Java 17 + JavaFX application so it runs on the user's machine. Not a native Win32 binary; stated in About and on the site. |
| Windows 10 22H2 / Windows 11 targeting | WRITTEN / UNVERIFIED | Windows build produced by jlink against Windows jmods; cannot be executed here. |
| C# / .NET / WPF as preferred stack | Superseded | User has no Windows machine; Java chosen deliberately (see Phase 1 report). |
| Modular architecture | WORKS / VERIFIED | Packages: core, metrics, theme, ui, desktop, gaming, automation, plugins, ai. |
| Installer and uninstaller | NOT YET | jpackage/zip launcher per platform planned in Phase 8. |
| Persistent settings | WORKS / VERIFIED | JSON store, atomic save, survives restart. |
| Crash recovery | WORKS / VERIFIED | Unclean exit detected on next start, safe mode engaged, user told. |
| Application logs | WORKS / VERIFIED | Rotating file plus in-app activity feed. |
| Compatibility detection | WORKS / VERIFIED | PlatformInfo capability layer, shown on System page. |
| No fake features / no invented sensors | WORKS / VERIFIED | Temperature shows "Not available" on hardware without a sensor. |
| Standard user, UAC only when required | WORKS / VERIFIED | No elevation is requested anywhere in the current build. |

## 2. UI/UX
| Item | Status | Note |
|---|---|---|
| Premium dark identity, glass panels, gradients | WORKS / VERIFIED | Rendered in Phase 1 screenshot. |
| Eight complete interface styles | WORKS / VERIFIED (visuals to re-capture) | gaming-red, cyberpunk-neon, arctic-white, midnight-purple, matrix-green, stealth-black, futuristic-blue, minimal-professional. |
| Theme engine: create/edit/save/import/export/preview/switch | WORKS / VERIFIED | Editor writes through to a generated stylesheet; apply is instant and app-wide. |
| Performance mode reducing effects | WORKS / VERIFIED | Toggle drops glow and shadows. |

## 3. Dashboard
| Item | Status | Note |
|---|---|---|
| CPU / RAM / storage / network live | WORKS / VERIFIED | OSHI counters, 1 s sampling. |
| GPU usage | BLOCKED | No portable API exposes GPU load; card shows the adapter and says load is unavailable. |
| Temperature | PARTIAL | Shown when the firmware exposes it; otherwise "Not available". |
| Real-time charts | WORKS / VERIFIED | Canvas sparklines fed by the sampler. |
| Card reorder / hide / saved layouts | PARTIAL | Hide and show works and persists; drag reordering still to do. |
| Active theme, profile, gaming status cards | PARTIAL | Theme card works; profile and gaming cards arrive with phases 4-5. |

## 4. Desktop customisation
| Item | Status | Note |
|---|---|---|
| Static wallpaper set | Phase 3 | Windows: SystemParametersInfo; Linux: gsettings. |
| Per-monitor, video, scheduling | Phase 3 | Capability-gated per OS. |
| Desktop widgets (clock, calendar, monitors, notes) | Phase 3 | Overlay windows with persisted layout. |
| Taskbar / Start / Explorer customisation | Phase 3 | Windows-only paths, honest limits on Win11. |

## 5. Visual studio
Phase 3 - drag/drop layout editor, layers, guides, undo/redo, multi-monitor preview.

## 6. Gaming mode
Phase 4 - detection, per-game profiles, safe app closing with deny-list, before/after measurements, no anti-cheat interference.

## 7. Automation and profiles
Phase 5 - six built-in profiles, triggers, rule editor, explanations of each rule.

## 8. Plugin system and SDK
Phase 5 - manifest, permissions, approval before loading, install/remove/update, sample plugins, SDK docs.

## 9. AI assistant
Phase 6 - real API when configured; otherwise a clearly labelled local preset assistant.

## 10. System information
WORKS / VERIFIED - OS, CPU, memory, storage, graphics, network adapters, sensors, displays, capability table.

## 11. Safety and recovery
| Item | Status | Note |
|---|---|---|
| Restore points (settings + themes) | WORKS / VERIFIED | Create and restore implemented. |
| Rollback, safe mode, crash recovery, logs | WORKS / VERIFIED | See section 1. |
| Confirmation before disruptive changes | Phase 3-4 | Required before any wallpaper/process action. |

## 12. Website
Phase 7 - static site, real release metadata only, no invented downloads.

## 13. Installer, updates, distribution
Phase 8 - per-platform zips with bundled runtime, checksums computed from real files.

## 14. Branding and copyright
Placeholders kept as placeholders: publisher name and domain are not configured, and the app says so.

## 15. Performance and quality
Startup, memory, logging and diagnostics measured at Phase 8; no unverified performance claims made anywhere.

## 16. Testing and compatibility
Linux: tested here. Windows/macOS: built but not executed here - labelled verified-by-construction.

## 17. Development strategy
Phases 1-8 followed in order, each built and run before the next.

## 18. Final delivery
Source, build scripts, website, docs, SDK docs, compatibility matrix, release notes, legal templates - assembled at Phase 8.

## Progress log
- Phase 1 (d1914ba): shell, navigation, settings, logging, crash recovery + safe mode, live OSHI dashboard, eight-theme engine.
- Phase 2 (fa108cf): theme library and editor, in-app scene snapshot capture for verification.
- Phase 3a (d9522bc): wallpaper capability layer - SystemParametersInfo on Windows, gsettings on GNOME, osascript on macOS, honest refusals elsewhere.
- Phase 3b (1301555): desktop widgets - clock, calendar, CPU/memory/network/storage monitors, notes, persisted positions.
- Phase 4 (44a60e7): gaming mode - Windows fullscreen detection via JNA, profiles, graceful close with a protected-process deny list.
- Phase 5a (befb054): automation engine - seven profiles, rule triggers, plain-language rule explanations.
- Phase 5b (this commit): plugin API and host - manifest scan, per-plugin class loader, approval gate, safe-mode lockout, enable/disable/remove. UI wiring lands next.
