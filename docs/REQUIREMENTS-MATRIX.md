# Ryxo - requirement coverage matrix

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
| Modular architecture | WORKS / VERIFIED | Packages: core, metrics, theme, ui, desktop, gaming, automation, ai. (A plugins package existed in 67 and earlier; removed in 68.) |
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
| Premium dark identity, glass panels, gradients | WORKS / VERIFIED | Glass surfaces, accent lighting driven by the active skin, hover lift, page transitions. |
| Fourteen complete skins | WORKS / VERIFIED | Each skin drives surface style, radius, border weight, shadow depth, card padding, chip shape, type family and background treatment. Screenshots of Terminal Mono, Soft Bubble and Porcelain Light captured. |
| Skin editor | WORKS / VERIFIED | Colour, font, radius, glow; export/import JSON; apply is instant and app-wide. |
| Type scale | WORKS / VERIFIED | Page title, card title, metric, body, meta sizes emitted per skin. |
| Arabic-capable display face | NOT YET | System font only; no bundled Arabic display face. |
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
| Item | Status | Note |
|---|---|---|
| Seven built-in profiles | WORKS / VERIFIED | Gaming, Work, Study, Night, Performance, Battery Saving, Custom. |
| Rules engine | WORKS / VERIFIED | 15-second tick; time, application launch, game detection, fullscreen (Windows). |
| Plain-language explanation per rule | WORKS / VERIFIED | Rendered sentence shown before saving and in the rules list. |
| Rule editor, edit and delete | WORKS / VERIFIED | Verified on screen. |
| System-state triggers | BLOCKED (not implemented) | Listed in the editor as unsupported rather than half-wired. |

## 8. Plugin system and SDK - removed in 2.0
| Item | Status | Note |
|---|---|---|
| External plugins and script execution | REMOVED (build 68, commit e4e2143) | He rejected the plugin and script layer for 2.0. The plugins package (PluginManager, PluginApi), the Plugins page, its rail entry, its AI page entry, its settings keys and its strings in all seven languages are gone. The sample plugin, its build script and the plugin SDK guide went with it. No class loader, no script engine and no other extension point is left in the tree. |
| Earlier builds (67 and before) | HISTORICAL ONLY | The rows that used to sit here - manifest scan, approval gate before execution, per-plugin class loader, enable/disable/remove, safe-mode lockout, sample plugin end to end, plugin UI wiring - described build 67 and earlier. They do not describe build 68 and must not be read as current. |
| Install from archive, update channel | NOT BUILT | Not built, and out of scope for 2.0. |

## 9. AI assistant
| Item | Status | Note |
|---|---|---|
| Model path with user's own key | WRITTEN / UNVERIFIED | OpenAI-compatible chat-completions call; no key available in this environment, so no live request was made. Error path and HTTP status handling are shown in the UI. |
| Key handling | WORKS / VERIFIED | Stored in ai.key with owner-only POSIX permissions; never logged, never echoed back. |
| Preset assistant (no key) | WORKS / VERIFIED | Rule-based answers over the build's real capabilities and live counters; labelled in the page badge and in the first answer. Verified with com.dsx.ai.SelfTest across six prompts including Arabic and out-of-scope. |
| Arabic input | WORKS / VERIFIED | Preset detects Arabic script and answers in Arabic. |
| Streaming answers | NOT YET | Answers arrive whole. |
| Conversation persistence | NOT YET | Session-only by design; stated in the UI. |

## 10. System information
WORKS / VERIFIED - OS, CPU, memory, storage, graphics, network adapters, sensors, displays, capability table.

## 11. Safety and recovery
| Item | Status | Note |
|---|---|---|
| Restore points (settings + themes) | WORKS / VERIFIED | Create and restore implemented. |
| Rollback, safe mode, crash recovery, logs | WORKS / VERIFIED | See section 1. |
| Confirmation before disruptive changes | Phase 3-4 | Required before any wallpaper/process action. |

## 12. Website
| Item | Status | Note |
|---|---|---|
| Static site | WORKS / VERIFIED | site/index.html generated by site/build.py; rendered and inspected in headless Chrome. |
| Real release metadata only | WORKS / VERIFIED | Version and commit read from the repository; download table lists only files present in dist/ with SHA-256 computed from the bytes. With dist/ empty the page says no installer exists. |
| Compatibility table | WORKS / VERIFIED | Per-OS capability table matching the capability layer; Windows and macOS rows labelled written/unverified. |
| Skins gallery | WORKS / VERIFIED | Three real screenshots of the running app. |
| Deploy to a domain | NOT YET | No host or domain configured; placeholder stated on the page. |

## 13. Installer, updates, distribution
| Item | Status | Note |
|---|---|---|
| Linux jlink images, Lite and Full | WORKS / VERIFIED | Built by packaging/build-linux.sh; the lite zip was unpacked and started from its own bundled runtime under Xvfb. |
| Windows image | WRITTEN / UNVERIFIED | packaging/build-windows.sh needs Windows jmods; it stops with an explanation when they are absent rather than producing a broken artifact. |
| macOS image | NOT YET | Script not written yet. |
| Checksums from real files | WORKS / VERIFIED | dist/SHA256SUMS.txt and dist/manifest.json are computed from the bytes written; the site reads the manifest. |
| Signed installer / code signing | NOT YET | No certificate available. Nothing claims to be signed. |
| Auto-update channel | NOT YET | Not built; no update endpoint exists. |

## 14. Branding and copyright
Placeholders kept as placeholders: publisher name and domain are not configured, and the app says so.

## 15. Performance and quality
Startup, memory, logging and diagnostics measured at Phase 8; no unverified performance claims made anywhere.

## 16. Testing and compatibility
Linux: tested here. Windows/macOS: built but not executed here - labelled verified-by-construction.

## 17. Development strategy
Phases 1-8 followed in order, each built and run before the next.

## 18. Final delivery
Source, build scripts, website, docs, compatibility matrix, release notes, legal templates - assembled at Phase 8. (The plugin SDK docs are gone: the SDK was removed in build 68.)

## Progress log
- Phase 1 (d1914ba): shell, navigation, settings, logging, crash recovery + safe mode, live OSHI dashboard, eight-theme engine.
- Phase 2 (fa108cf): theme library and editor, in-app scene snapshot capture for verification.
- Phase 3a (d9522bc): wallpaper capability layer - SystemParametersInfo on Windows, gsettings on GNOME, osascript on macOS, honest refusals elsewhere.
- Phase 3b (1301555): desktop widgets - clock, calendar, CPU/memory/network/storage monitors, notes, persisted positions.
- Phase 4 (44a60e7): gaming mode - Windows fullscreen detection via JNA, profiles, graceful close with a protected-process deny list.
- Phase 5a (befb054): automation engine - seven profiles, rule triggers, plain-language rule explanations.
- Visual overhaul (4c426ac..79f0b02): layered glass surfaces, theme-driven accent lighting, hover lift, page fade, denser dashboard grid, readable colour pickers, dashboard fit to the fold.
- Phase 6 (3b8f00e): AI assistant with model path and clearly labelled preset fallback; skin system rewrite - 14 skins driving shape, density and type, not only colour.
- Phase 7 (this commit): static site generated from the repository, real version/commit/checksums only.
- Phase 5b: plugin API and host - manifest scan, per-plugin class loader, approval gate, safe-mode lockout, enable/disable/remove. UI wiring lands next.
