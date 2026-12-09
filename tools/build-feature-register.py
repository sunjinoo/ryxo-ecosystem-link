import csv

# Builds the master feature register (CSV and Markdown) from the table below. Every row is a feature that exists
# or was ordered; statuses are the seven agreed labels. Regenerate with: python3 tools/build-feature-register.py
# Output: /downloads/RYXO-DESKTOP-FEATURE-REGISTER.csv and .md
V="VERIFIED COMPLETE"; W="IMPLEMENTED NOT FULLY VERIFIED"; P="PARTIALLY IMPLEMENTED"; D="NOT IMPLEMENTED"; R="INTENTIONALLY REMOVED"
rows=[
("DSX-001","Core shell: navigation, settings, logging, crash recovery","App needs a shell, navigation, persisted settings, logging and recovery from a bad exit",V,"app/src/main/java/com/dsx/ui/{Shell,DsxApp}.java, com/dsx/core/*","SelfTest (headless suite)","nothing known","none","headless suite plus a rendered window","Linux, Windows, macOS","P0"),
("DSX-002","Live dashboard: CPU, RAM, storage, network with sparklines","Dashboard shows live system counters, sampled every second",V,"com/dsx/metrics/*, views/DashboardView.java","SelfTest, dashboard render","GPU load figure (no portable API) is stated as unavailable","OSHI","suite plus rendered dashboard","all","P0"),
("DSX-003","Theme engine: palette to stylesheet, applied app-wide","Applying a theme rewrites the stylesheet for every open window without a restart",V,"com/dsx/theme/*","ThemeEngineTest, EditionTest","none known","none","suite plus rendered theme switch","all","P0"),
("DSX-004","Theme editor: build from palette and scene, preview, export, import","User can author a theme and keep it",V,"views/ThemesView.java, com/dsx/theme/*","ThemeEngineTest","scene authoring limited to the catalogue's recipes","DSX-003","rendered editor plus export/import round trip","all","P1"),
("DSX-005","Wallpaper capability layer","Wallpaper changes go through the system API where one exists, and say so where it does not",W,"com/dsx/platform/*, WallpaperService.java","platform adapter tests (Linux paths)","Windows API path never executed","OS per platform","GNOME run here; Windows run pending","Linux verified, Windows pending","P0"),
("DSX-006","Desktop widget host","Floating widgets with remembered positions",V,"com/dsx/widgets/*","WidgetHost checks","none known","none","rendered widgets plus position persistence","all","P1"),
("DSX-007","Gaming mode library and per-game profiles","Games get their own profiles and launch entries",V,"com/dsx/gaming/*","GamingTest","none known","none","suite plus rendered page","all","P1"),
("DSX-008","Gaming foreground detection","Detect the running game and apply its profile",W,"com/dsx/gaming/GameDetector.java","GamingTest (parsers)","X11 window matching only; Windows API path unrun","DSX-007","Windows run pending","Linux partial, Windows pending","P1"),
("DSX-009","Gaming graceful close with protected-process deny list","Close background apps without touching system processes",V,"com/dsx/gaming/GamingMode.java","GamingTest (44 checks)","none known","DSX-007","suite","Linux verified","P1"),
("DSX-010","Automation engine","Seven profiles, four trigger kinds, every rule shown as a sentence",V,"com/dsx/automation/*","SelfTest","unsupported triggers are named as unsupported","none","suite plus rendered rules","all","P1"),
("DSX-011","Plugin host with approval gate","Plugins declare permissions, the user approves before load, safe mode disables all",V,"com/dsx/plugins/*","SelfTest plugin checks","none known","none","suite","all","P2"),
("DSX-012","Application skin system: 20 skins on five form axes","Skins change shape, density, spacing and type as well as colour",V,"com/dsx/ui/skin/*, resources/skins/*","SkinFormTest, isolation tests","none known","DSX-003","suite plus rendered skins","all","P0"),
("DSX-013","Theme and skin separation with migration","A theme never styles the interface; a saved selection survives the split",V,"ThemeEngine.withoutInterfaceChrome, migration code","isolation tests, migration test","migration not wired to startup in every path","DSX-003, DSX-012","suite","all","P0"),
("DSX-014","Visual Studio overlay layout editor","Arrange overlay panels, snap to grid, layers, undo, save and import",V,"views/VisualStudioView.java","SelfTest layout checks","none known","none","suite plus render","all","P2"),
("DSX-015","Desktop surface","Wallpaper, icon column, widget tiles, taskbar and lock screen",V,"com/dsx/desktop/DesktopSurface.java","SelfTest","none known","none","render","all","P0"),
("DSX-016","Wallpaper generator","Every background drawn from its theme's palette and seed",V,"tools/gen-desktop-wallpapers.py, gen-deep-wallpapers.py","generation is deterministic; outputs inspected","none known","none","byte comparison plus render","build-time","P0"),
("DSX-017","Desktop themes 1-275","The owner's catalogue built with its own scenes, clocks, docks and layouts",V,"com/dsx/desktop/DesktopThemes.java, tools/theme-design.py","differentiation audit","edge-subject compositions to be checked against the pane crop","DSX-016","audit plus rendered themes","all","P0"),
("DSX-018","Deep themes 276-283, animated","Backgrounds that animate rather than sit still",V,"com/dsx/desktop/DeepWalls.java, DesktopThemesDeep.java","FrameStatsTest not applicable; motion proved by pixel diff","none known","DSX-015","two captures four seconds apart, 16,913 px changed vs 95 frozen","all; frozen by default on Lite","P0"),
("DSX-019","Deep themes 284-289, Arabic","Arabic design in the wallpaper and the interface follows it",P,"DesktopThemesDeep.java, tools/gen-deep-wallpapers.py","none yet","286 composition outside the pane crop; 287 block unattributed; no test for the shaping path","DSX-016","render each theme; 4 of 6 read as designed","all","P0"),
("DSX-020","Deep themes 290-300, edge and interior","Chrome reshaped and application interior restyled",D,"ChromeShape.java written, not wired","none","the whole mechanism and 11 themes","DSX-015","render each theme","all","P0"),
("DSX-021","Differentiation audit over themes and wallpapers","No two themes or wallpapers read as relatives",V,"tools/differentiation-audit.py","audit run recorded","must be re-run after any palette change","DSX-017","audit output plus renders","build-time","P0"),
("DSX-022","Profiles: capture, apply, export, import","Save a working setup and re-apply it",V,"com/dsx/profiles/*","SelfTest","none known","none","suite","all","P2"),
("DSX-023","Clipboard centre","History on disk, pinning, search, and a truthful message where the machine has no clipboard",V,"views/ClipboardView.java, com/dsx/clipboard/*","SelfTest","none known","none","suite plus render","Linux verified, Windows pending","P2"),
("DSX-024","Launcher","The applications this machine already has, from its own shortcuts",V,"views/LauncherView.java","LauncherTest (10 checks)","none known","none","suite","all","P2"),
("DSX-025","Icon Studio","Design an icon, export a multi-size ICO, apply reversibly",V,"views/IconStudioView.java","SelfTest","none known","none","suite plus render","all","P2"),
("DSX-026","Mod Forge","Build .ryxomod projects validated against installed themes and skins",V,"com/dsx/modforge/*","ModForgeTest (15 checks)","none known","DSX-017","suite","all","P2"),
("DSX-027","Recovery and Backup","Checksummed backup, verify, restore with a before-restore copy",V,"views/RecoveryView.java, com/dsx/recovery/*","RecoveryTest (12 checks)","none known","none","suite","all","P0"),
("DSX-028","Components and optional parts","Catalogue with measured sizes, per-file checksum install, honest not-packaged states",P,"com/dsx/components/*, views/ComponentsView.java","ComponentCatalogue checks","parts with no publisher file say not packaged yet","publisher files","suite plus render","all","P0"),
("DSX-029","RYXO package format and installer","Signed manifest, AES-256-GCM payload, per-install key, explicit refusals",V,"com/dsx/pkg/*","PackageService checks","none known","none","suite","all","P0"),
("DSX-030","Notification centre","Notifications inside the app",V,"com/dsx/ui/notifications/*","SelfTest","none known","none","suite","all","P2"),
("DSX-031","Tray, close-to-tray, autostart","Present in the notification area, close to tray, start with the system",W,"com/dsx/platform/Tray*, autostart adapters","SelfTest","Windows autostart path unrun","OS","Linux verified, Windows pending","P1"),
("DSX-032","Window effects","Rounded corners, shadow, opacity from a JSON definition, with a settings card",V,"com/dsx/desktop/WindowEffects.java, views/SettingsView.java","SelfTest","applies to RYXO's own windows only","none","suite plus render","all","P2"),
("DSX-033","Monitor overlay strip","Always-on-top OSD reading the sensor hub, click-through and locked by default",V,"com/dsx/overlay/MonitorOverlay.java","SelfTest","none known","DSX-036","render","all","P1"),
("DSX-034","Window management: raise, minimise, graceful close","Act on other applications' windows",P,"com/dsx/desktop/WindowManager.java","WindowTest (10 checks)","Windows window API path unrun","OS","Linux verified, Windows pending","P2"),
("DSX-035","Restart manager","Register RYXO for restart after a crash or update",W,"platform restart adapter","none","Windows API only","OS","Windows run pending","P2"),
("DSX-036","Sensor layer with the Reading rule","A measured value must name its source, a missing one must give a reason",V,"com/dsx/sensors/*","SensorHubTest (17 checks)","none known","none","suite","all","P0"),
("DSX-037","GPU sensors through NVML and LibreHardwareMonitor","NVIDIA without a dependency, AMD and Intel with the one library the user installs",W,"NvmlProvider.java, LibreHardwareMonitorProvider.java","SensorHubTest","no GPU on this machine; absent path only","vendor drivers","Windows with a GPU pending","Linux absent path verified","P0"),
("DSX-038","Frame statistics from PresentMon","Frame rate, frame time and 1% low from a real frame source",W,"PresentMonProvider.java, PresentMonCsv.java, FrameStats.java","FrameStatsTest (22 checks)","no frame ever measured; Windows only","PresentMon","Windows with a game pending","Windows pending","P1"),
("DSX-039","Installed-game detection: Steam and Epic","Find games the machine already has, offer them for confirmation, never add silently",V,"com/dsx/gaming/InstalledGames.java","InstalledGamesTest (10 checks)","GOG not read","none","suite plus render","all","P1"),
("DSX-040","GOG detection","Read GOG installs with metadata and no modification",D,"none","none","the whole feature","DSX-039","suite plus render","all","P2"),
("DSX-041","Interface languages: seven offered, Arabic complete","Every string translatable, no silent fallback",P,"com/dsx/i18n/*, resources/i18n/*","i18n audit tools","Spanish about half, four languages partial","none","audit counts plus renders","all","P0"),
("DSX-042","Editions from one master list","Lite, Max and Infinity computed by removing capabilities, never adding",V,"resources/editions.json, com/dsx/components/Editions.java","EditionTest (25 checks)","theme counts and Max/Lite skin split now stated, per the owner's latest definitions","none","suite","all","P0"),
("DSX-043","Linux packages","Self-contained images, deb, AppImage, checksums from the bytes written",V,"packaging/*.sh","packaging script checks","none known","none","build and run","Linux","P0"),
("DSX-044","Windows packages","jpackage plus the WiX workflow",W,"packaging/build-windows-edition.sh, .github workflow","none executed","never run on Windows","WiX, a Windows runner","Windows run pending","Windows pending","P0"),
("DSX-045","Static site with the Arabic layer and download page","A site generated from the tree, real sizes only",V,"site/*, tools/build-download-site.py","site build","unpublished by instruction","DSX-043, DSX-044","local render","web","P1"),
("DSX-046","Integration Manager","Link Desktop and AI, AI pages appear only while linked, full rollback",D,"docs/INTEGRATION-MANAGER-DESIGN.md","none","the whole Phase 2 build","DSX-001, DSX-029","nine edition combinations plus disconnect","all","P0"),
("DSX-047","Multi-screen","Span and position across displays, a theme per display, placement surviving a change",D,"none","none","the whole feature","DSX-005","needs two displays","all","P0"),
("DSX-048","GNOME desktop interaction","A physics loop and per-gnome state on the GNOME desktop",D,"docs/QUEUED-SCOPE.md","none","the whole feature","DSX-005","GNOME session","Linux","P2"),
("DSX-049","Auto-update channel","Versioned update manifests, staged updates, rollback",D,"none","none","the whole feature plus a signing key from the owner","DSX-029","test mode only until a key exists","all","P1"),
("DSX-050","Signed installer","An installer signed with a real production key",D,"none","none","the feature and the owner's key","DSX-029","signature verification test","Windows","P1"),
("DSX-051","AI assistant, voice and hearing inside Desktop","The assistant and its voice lived in this product",R,"deleted in Phase 1 (29 classes); the six kept classes went to RYXO AI","none","not applicable: the products are separate","none","absence is the test: no AI page in a Desktop build","all","n/a"),
("DSX-052","AI engines and voice models in Desktop manifests","Desktop manifests offered engines and voice runtimes",R,"tools/build-manifest.py","manifest tests","not applicable","none","manifest contains no engine","all","n/a"),
("DSX-053","macOS support","Desktop on macOS",D,"platform code paths kept, unrun","none","nothing has run on a Mac and the site does not claim it","Apple hardware","a Mac run","macOS pending","P3"),
]
rows=[tuple(list(r)+[""]*(11-len(r))) for r in rows]
rows=[(r[0],"RYXO Desktop")+tuple(r[1:]) for r in rows]
print("field counts", sorted({len(r) for r in rows}))
cols=["ID","Product","Feature","Original requirement","Status","Source files","Existing tests","What is missing","Dependencies","How it will be verified","Platform requirement","Release priority"]
with open('/downloads/RYXO-DESKTOP-FEATURE-REGISTER.csv','w',newline='',encoding='utf-8') as f:
    w=csv.writer(f); w.writerow(cols); [w.writerow(r) for r in rows]
counts={}
for r in rows: counts[r[4]]=counts.get(r[4],0)+1
with open('/downloads/RYXO-DESKTOP-FEATURE-REGISTER.md','w',encoding='utf-8') as f:
    f.write("# RYXO Desktop - master feature register\n\n")
    f.write("One row per feature, in build order. Statuses are the seven agreed labels and nothing else.\n\n")
    f.write("| Status | Rows |\n|---|---|\n")
    for k in (V,W,P,D,R,"BLOCKED","SUPERSEDED"):
        f.write(f"| {k} | {counts.get(k,0)} |\n")
    f.write(f"| **total** | **{len(rows)}** |\n\n")
    for r in rows:
        f.write(f"## {r[0]} - {r[2]}\n\n")
        f.write(f"- **Status:** {r[4]}\n- **Product:** RYXO Desktop\n")
        f.write(f"- **Original requirement:** {r[3]}\n- **Source files:** {r[5]}\n- **Existing tests:** {r[6]}\n")
        f.write(f"- **What is missing:** {r[7]}\n- **Dependencies:** {r[8]}\n- **How it will be verified:** {r[9]}\n")
        f.write(f"- **Platform requirement:** {r[10]}\n- **Release priority:** {r[11]}\n\n")
print("rows", len(rows), counts)
