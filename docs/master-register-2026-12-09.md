# RYXO master register — Desktop

Built 2026-12-09 00:35 from the source, the build queue and the tests actually run. Statuses are the seven
the mission brief allows and nothing else. Counts below are computed from the records, not written by hand.

**RYXO AI records are not in this file**: they belong to the AI workstream and are not mine to invent.

## Counts

| status | records | share |
|---|---|---|
| VERIFIED COMPLETE | 18 | 41% |
| IMPLEMENTED NOT FULLY VERIFIED | 15 | 34% |
| PARTIALLY IMPLEMENTED | 7 | 16% |
| BLOCKED | 3 | 7% |
| INTENTIONALLY REMOVED | 1 | 2% |

Nothing here is a percentage of "done": a record is only VERIFIED COMPLETE when the behaviour was exercised
and the evidence is named. Windows is WINDOWS-UNVERIFIED in every record that touches it.

## A themes

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-THM-001 | 300-theme catalogue | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | ThemeDump over DesktopThemes.ALL: 300 records, unique numbers and names | none; platform: Linux tested; Windows inherits, WINDOWS-UNVERIFIED |
| D-THM-002 | Eight clock faces distributed across the 300 | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | ClockShapeTest: 8 faces, ring 50/300 (16%), no face under 24 themes; sheet /downloads/clock-spread.png looked at | none; platform: Linux tested; Windows WINDOWS-UNVERIFIED |
| D-THM-003 | Per-theme contrast verification, all 300 | Lite, Max, Infinity | **PARTIALLY IMPLEMENTED** | P0 | palette pass over all 300: reading ink clears 5.5:1 everywhere (worst 5.61), ThemeContrastTest pins it; theme 258 was 1.57:1 and is fixed | the rendered-pixel gate has not been run over all 300, and 93 themes have an accent below 5.5:1 that needs a use-level check; platform: Linux; Windows WINDOWS-UNVERIFIED |
| D-THM-004 | Per-element theme combination saved as a named composition | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | ElementThemeTest: save, reload, apply, delete; capture /downloads/mixed-themes.png | none; platform: Linux tested |
| D-THM-005 | Arabic RTL theme layouts | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P1 | Arabic desktop captured full-bleed (/downloads/desktop-card-ar.png), RTL mirrored, labels and date localised | RTL audit over the theme set, not one theme; platform: Linux tested on one theme; Windows WINDOWS-UNVERIFIED |
| D-THM-006 | Themes genuinely distinct, not renamed copies | Lite, Max, Infinity | **PARTIALLY IMPLEMENTED** | P1 | palette and look fields differ per theme; no duplicate-palette sweep has run | a duplicate detector over palette+look and a report of any collisions; platform: Linux |

## B widgets

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-WDG-001 | Media widget reads and controls the real player | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | MediaTest against a real MPRIS player on a private bus; capture with a track playing and 0:42/3:18 position | none; platform: Linux tested; Windows WINDOWS-UNVERIFIED |
| D-WDG-002 | Track length and position shown | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | MediaTest asserts the length from the player, not a guess | none; platform: Linux tested |
| D-WDG-003 | Right-click close, pin, pass clicks through | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | WidgetMenuTest; menu captured with a window manager (/downloads/widget-menu4.png) | pass-through depends on the platform helper; where unsupported the item is disabled with the reason; platform: Linux tested; Windows WINDOWS-UNVERIFIED |
| D-WDG-004 | Pass-through settings reachable inside the app | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | capture /downloads/widget-studio6.png | none; platform: Linux tested |
| D-WDG-005 | Widgets move anywhere; positions survive restart | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | WidgetRestartTest (9 checks): three widgets written through the settings path the host uses, the settings object discarded, a fresh one read the file, all fields came back; a moved widget came back at 1024,96; a hidden one stayed hidden; a damaged neighbour did not take the good entry with it | none; platform: Linux tested |
| D-WDG-006 | Widgets on a second monitor; disconnect and resolution changes | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | WidgetBoundsTest: 8 headless cases including a vanished monitor and an unplugged second display | no second display exists in this environment; platform: Linux single display; Windows WINDOWS-UNVERIFIED |
| D-WDG-007 | Widgets cannot be lost off the desktop | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | WidgetBoundsTest covers open, drag release and screen-list change | none; platform: Linux tested |

## C remaining four

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-REG-001 | Multi-monitor support | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | see D-WDG-006 | real two-display test; platform: Linux single display |
| D-REG-002 | Smart Engineer | Lite, Max, Infinity | **PARTIALLY IMPLEMENTED** | P1 | the page and the architect exist; end-to-end behaviour not verified this session | identity from the source register, then finish and test; platform: Linux |
| D-REG-003 | Installation modes | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | full install exercised; Minimal and Custom tested headlessly only | Minimal and Custom never installed on a real machine; platform: Linux partial; Windows WINDOWS-UNVERIFIED |
| D-REG-004 | Upgrade and removal behaviour | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | documented and unit-tested; not exercised as a real upgrade over an installed copy | a real upgrade and a real uninstall run; platform: Linux partial |
| D-REG-005 | Encryption and package boundaries | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | encrypted files and the launcher handshake exist; at-rest proof not captured this session | prove files are encrypted at rest, keys handled, edition boundaries enforced; platform: Linux |

## D import/export

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-IEX-001 | Theme import and export with round trip | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | ImportExportTest: export to JSON, import through Themes.importFile, name, colours and type settings identical and present in the library; a truncated file, and JSON carrying no theme field, are refused with the library unchanged | none; platform: Linux tested |
| D-IEX-002 | Composition, skin, widget and icon import/export | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | ImportExportTest: per-element composition, widget definition and ICO icon round trips all pass, and a broken profile and a broken widget file are refused | skins are not exported as files at all: the library is built in and chosen by id; platform: Linux tested |

## E skins/studios

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-SKN-001 | Twenty application skins with real visual differences | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | twenty skins rendered as the real application in the Infinity build, fresh data folder each, 1280x800, and the 20-tile dashboard sheet looked at: five card forms, six metric treatments, four layouts | none; platform: Linux tested |
| D-SKN-002 | Theme Studio creates, saves, reopens and exports a real theme | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | editor writes through to a stylesheet and applies instantly (earlier phases); reopen and export of a created theme not re-tested this session | a create/save/reopen/export proof; platform: Linux |
| D-SKN-003 | Widget Studio creates, saves, reopens and exports a widget | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | spec 7 verified: settings reachable in the app and captured | a create/save/reopen/export proof for a widget definition; platform: Linux |
| D-SKN-004 | Icon Studio | Lite, Max, Infinity | **PARTIALLY IMPLEMENTED** | P1 | page and export exist (docs/icon-studio-export.png); round trip unproven | create/save/reopen/export proof; platform: Linux |
| D-SKN-005 | Mod Forge | Lite, Max, Infinity | **PARTIALLY IMPLEMENTED** | P1 | not verified this session | identity and state from the source register; platform: Linux |

## F gaming

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-GAM-001 | Gaming Center: library detection, code level (Steam, Epic, GOG each read from the launcher's own files) | Lite, Max, Infinity | **VERIFIED COMPLETE** | P1 | InstalledGamesTest: 13 checks pass, covering a GOG game found from its goggame info file with the executable its play task names, a GOG folder with no info file skipped rather than named as a game, a GOG game in Heroic's library found with Galaxy absent, scanning returning candidates only without writing a library, and a scan on this machine naming what it could not read; Steam is read from libraryfolders.vdf and each appmanifest, Epic from its .item manifests, GOG from goggame info files and from Heroic's gog_library.json on Linux | platform: Linux tested; the Windows branches of the same scanner are D-GAM-005 and are WINDOWS-UNVERIFIED; nothing here proves Epic detection on Linux, because this build states plainly that it does not read Epic there |
| D-GAM-002 | Per-game profiles, safe launch, graceful close and restore | Lite, Max, Infinity | **VERIFIED COMPLETE** | P1 | GamingTest: 44 checks pass, including a library and profile flags surviving a restart, a launch of a missing executable refused rather than faked, a folder and an entry with no path refused, system, antivirus, anti-cheat, session-bus, display-server and audio-server processes refused by the deny list, a real test process closed gracefully, confirmed gone, recorded with its real executable and arguments, and restored with one line per application plus the window caveat | platform: Linux tested against a real process, not a real game; the Windows close and restore path is WINDOWS-UNVERIFIED |
| D-GAM-005 | Gaming Center: Windows launcher integration | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P1 | the Windows branch exists in code: Steam under %PROGRAMFILES% and %PROGRAMFILES(X86)%, Epic manifests under %PROGRAMDATA%\Epic\EpicGamesLauncher\Data\Manifests, GOG Galaxy under both Program Files roots; GameDetector asks the foreground window for fullscreen on Windows, ProcessPriority uses SetPriorityClass, GamingMode closes with taskkill without /F | one run on a Windows machine with Steam, Epic and GOG each installed, launched and closed through this app; platform: Windows. Nothing in this line has been executed anywhere |

## G telemetry

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-GAM-003 | FPS, frame time, 1% low, GPU load, temperatures | Lite, Max, Infinity | **BLOCKED** | P1 | no sensor and no GPU on this machine; the interface says unavailable rather than inventing numbers | real hardware and the approved RTSS/Afterburner path; platform: not available here |
| D-GAM-004 | Overlay behaviour | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P1 | overlay renders in captures | a real game overlay test; platform: Linux captures only |

## H integration

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-INT-001 | Integration Manager: nine edition combinations | Lite, Max, Infinity | **PARTIALLY IMPLEMENTED** | P0 | all nine combinations run as real processes with real packages; Infinity+Infinity with a signed record answers no-pinned-key; Lite carries no client at all | the action path (desktop to AI, AI to desktop, AI pages returning while linked) is designed and approved but not built; the AI side has not pinned this build key |
| D-INT-002 | Old bridge file stays removed | Lite, Max, Infinity | **INTENTIONALLY REMOVED** | P0 | no bridge file in the tree (checked by build) | none, by decision; platform: n/a |
| D-INT-003 | Assistant page: the link state, ask and speak over the paired socket | Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P1 | the page registers only while the ecosystem link reports linked, and it was captured in that state on 2026-12-09 with the live link in place: page title Assistant, card "The link: Linked", Ask field, Ask RYXO AI, Read it aloud, sidebar entry "AI Assistant" (/downloads/assistant-live.png); with no link the page is absent by design | the failure path is proved end to end and the success path is not: asked "what can you do", the answer area showed the AI's own reason verbatim, "RYXO AI answered with a reason: no model is loaded in this build on this machine, so there is nothing to answer with", and Read it aloud showed "RYXO AI answered with a reason: this edition has no voice"; no answer with a model loaded and no audio have been seen here; platform: Linux; Windows WINDOWS-UNVERIFIED |
| D-INT-004 | Desktop listener: a paired AI asks this desktop to run one of its published actions | Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | ActionListenerTest 6 checks pass; the listener is started by the Integration page itself, binds loopback on an ephemeral port, publishes listen_port in the pair line and closes when the session ends; every inbound call is checked for a live session, a published id, a published target, edition Infinity and the fingerprint form; a harness round-trips a control line through it and gets a control_result back | no action has yet arrived from the real AI window: its composer's target picker does not open on a pointer click in this environment on two builds (4500eea and 2d9d6b6), so the AI-to-desktop link is unexercised end to end and must not be reported as working |
| D-INT-005 | Edition compatibility matrix: which Desktop and AI editions may link, and what the link carries | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | EditionMatrix decides all nine pairings explicitly, 17 checks pass in EditionMatrixTest; the outbound gate (AiAction.validate) and the inbound listener (ActionListener.checkPair) both read the matrix instead of an Infinity-only rule; contract section 1a carries the same nine rows; AI Max integrates with machine control, AI Lite has no bridge, Desktop Lite and Desktop Max carry no integration class at all | the AI side must adopt the same table, and one real RYXO AI Max pairing must be run; platform: Linux |

## 5 packaging

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-PKG-001 | Linux Infinity package from current source | Infinity | **VERIFIED COMPLETE** | P0 | cut from 4463714: ryxo-1.0.0-infinity-linux-x64.zip, 92,855,093 bytes, sha256 3c9a6e6e..., opened, jar hash matches its build record, signature verified with openssl, edition stamp infinity, launched from its own runtime and captured | none; platform: Linux tested |
| D-PKG-002 | Lite and Max packages with edition boundaries | Lite, Max | **VERIFIED COMPLETE** | P0 | ryxo-1.0.0-lite-linux-x64.zip (92,763,954 bytes) and -max- (92,815,844 bytes), both opened: Lite carries no IntegrationView and no studios, Max carries the Integration Manager; both launched from their own runtime | none; platform: Linux tested |
| D-PKG-003 | SHA-256 checksums and measured sizes from real files | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | dist/SHA256SUMS.txt regenerated from the three files and checked with sha256sum -c (all OK); dist/manifest.json carries one entry per edition with the size and hash measured from disk | none; platform: Linux tested |

## 6 signing

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-SGN-001 | Package signing readiness | Lite, Max, Infinity | **BLOCKED** | P1 | no certificate and none may be bought without the owner | the owner's production certificate and key storage; platform: n/a |

## 7 windows

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-WIN-001 | Windows build and verification | Lite, Max, Infinity | **IMPLEMENTED NOT FULLY VERIFIED** | P0 | script stops with an explanation when Windows jmods are absent; never claims a result | a Windows machine or CI; platform: WINDOWS-UNVERIFIED |

## 8 manifest

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-MAN-001 | One authoritative modular manifest shared by site and installer | Lite, Max, Infinity | **PARTIALLY IMPLEMENTED** | P0 | a manifest exists for the site; the modular component manifest with per-component sizes and hashes is not complete | the component manifest; platform: Linux |

## 9 website

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-SIT-001 | Website: product cards from real captures | Lite, Max, Infinity | **VERIFIED COMPLETE** | P1 | five real element captures and two full-bleed card captures, all verified 200 | none for the desktop card; platform: Linux |
| D-SIT-002 | Website publication | Lite, Max, Infinity | **BLOCKED** | P0 | live site is unpublished pending the owner's word | the owner's go-ahead; platform: n/a |

## 10 testing

| ID | feature | editions | status | priority | evidence | missing / required verification |
|---|---|---|---|---|---|---|
| D-TST-001 | Complete test suite, Linux | Lite, Max, Infinity | **VERIFIED COMPLETE** | P0 | 346 checks, 0 failed, exit 0, manifest-check 0 failed, after the import/export work (WidgetRestartTest and ImportExportTest now in selftest.sh) | none; platform: Linux tested |

## Source files and tests

| ID | source |
|---|---|
| D-THM-001 | desktop/DesktopThemes.java, desktop/DesktopThemesDeep.java |
| D-THM-002 | desktop/ClockFace.java, desktop/ClockOutlines.java, tools/ClockShapeTest.java |
| D-THM-003 | desktop/ContrastGate, tools/ThemeContrastReport.java, tools/ThemeContrastTest.java, docs/theme-contrast-2026-12-09.md |
| D-THM-004 | desktop/ElementTheme.java, desktop/ElementThemes.java, tools/ElementThemeTest.java |
| D-THM-005 | desktop surface mirroring, ui i18n |
| D-THM-006 | desktop/DesktopThemes*.java |
| D-WDG-001 | widgets/WidgetHost.java, desktop/MediaSession.java, desktop/MediaTest.java, tools/fake-mpris.py |
| D-WDG-002 | desktop/MediaSession.java |
| D-WDG-003 | widgets/WidgetMenu.java, desktop/ClickThrough.java, tools/WidgetMenuTest.java |
| D-WDG-004 | widgets/WidgetStudio.java |
| D-WDG-005 | widgets/WidgetHost.java |
| D-WDG-006 | widgets/WidgetHost.java, tools/WidgetBoundsTest.java |
| D-WDG-007 | widgets/WidgetHost.java |
| D-REG-001 | widgets/WidgetHost.java |
| D-REG-002 | ui Smart Engineer page, desktop/DesktopArchitect.java |
| D-REG-003 | pkg install modes, docs/install-modes-2026-12-08.md |
| D-REG-004 | pkg upgrade/uninstall, docs/upgrade-uninstall-2026-12-08.md |
| D-REG-005 | pkg encryption, docs/encrypted-2026-12-08.md |
| D-IEX-001 | theme editor export/import |
| D-IEX-002 | ElementThemes, skins, widget studio, icon studio |
| D-SKN-001 | skin engine, docs/SKIN-LIBRARY-PLAN.md |
| D-SKN-002 | ui theme editor |
| D-SKN-003 | widgets/WidgetStudio.java |
| D-SKN-004 | icon studio page |
| D-SKN-005 | mod forge module |
| D-GAM-001 | gaming module |
| D-GAM-002 | gaming profiles, deny list |
| D-GAM-005 | gaming Windows launcher integration |
| D-GAM-003 | gaming telemetry, Afterburner/RTSS integration |
| D-GAM-004 | gaming overlay |
| D-INT-001 | docs/INTEGRATION-MANAGER-DESIGN.md, integration module |
| D-INT-002 | none |
| D-INT-003 | AssistantView, AiLink ask/speak |
| D-INT-004 | ActionListener, contract section 15 |
| D-INT-005 | EditionMatrix, contract section 1a |
| D-PKG-001 | build.sh, packaging |
| D-PKG-002 | edition definitions, package build |
| D-PKG-003 | dist/SHA256SUMS.txt, dist/manifest.json |
| D-SGN-001 | docs on signing |
| D-WIN-001 | packaging/build-windows.sh |
| D-MAN-001 | site manifest generation, pkg manifest |
| D-SIT-001 | site desktop.html, desktop-ar.html, desktop/index*.html |
| D-SIT-002 | site |
| D-TST-001 | selftest.sh and per-class tests |
