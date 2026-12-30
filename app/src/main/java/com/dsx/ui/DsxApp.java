package com.dsx.ui;

import com.dsx.core.*;
import com.dsx.i18n.I18n;
import com.dsx.metrics.MetricsService;
import com.dsx.theme.Theme;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Application entry point: crash guard, logging, settings, theme, metrics, then the shell. */
public final class DsxApp extends Application {
    public static final String VERSION = com.dsx.core.AppVersion.VERSION;
    private static final String BUILD = "1";

    private Shell shell;
    private AppContext ctx;
    private String snapshotPath;
    /**
     * A verification aid, not a product feature: {@code --maximized} opens the window filling the screen so a run can
     * photograph what the app looks like in that state. Without it the only window anybody photographs is the floating
     * one, and a defect that only appears when the window is maximised is a defect no run has ever seen.
     */
    private boolean startMaximized;
    /** "not started", "installing", "active" or "failed": what the notification area is doing right now. */
    private volatile String trayState = "not started";
    private String snapshotDialogPath;
    private double snapshotDelay = 6;
    /**
     * Seconds after the window is up at which the verification switch fires the tray's own Exit action, or a negative
     * number when the switch was not given. Off unless {@code --tray-exit-after=<seconds>} is on the command line.
     */
    private double trayExitAfter = -1;
    /**
     * Seconds after the window is up at which the verification switch hides it, or a negative number when the switch was
     * not given. Off unless {@code --hide-window-after=<seconds>} is on the command line.
     */
    private double hideWindowAfter = -1;
    /**
     * The quit the notification area's "Exit - restore the Windows desktop" item runs. It is one object, held here, so
     * the menu item and the verification switch cannot drift apart: whatever proves the switch proves the item.
     */
    private final Runnable trayExit = () -> Platform.runLater(() -> {
        shutdown();
        Platform.exit();
        System.exit(0);
    });
    private double snapshotScale = 1.0;
    private int windowWidth = 1420, windowHeight = 900;
    private boolean exitAfterSnapshot;
    private boolean startHidden;
    /** True on the very first start after installing: that start always shows the window. */
    private boolean firstRun;
    /** The teardown runs once, however many paths ask for it. */
    private boolean shutDown;
    private String sweepDir;
    private boolean desktopLayer;
    private int sweepFrom = 1, sweepTo = 0;
    /** Render every step-th theme in the range, so a smaller set still covers the whole library instead of its head. */
    private int sweepStep = 1;
    private double sweepDelay = 0.9;
    // The notification-area service is reached by name, not held as a field type: a copy without the class used to
    // stop before the window. Null until the tray is wired, which happens after the window is on screen.
    private com.dsx.core.TrayLink tray;
    private Stage layerStage;
    private static DsxApp current;

    /** What {@code --help} prints: the flags a proof run or a support call needs, one sentence each. */
    private static final String USAGE = String.join(System.lineSeparator(),
            "RYXO",
            "  --data=DIR             Keep this run's whole profile in DIR.",
            "  --profile-dir=DIR      Keep this run's settings, logs, vault, AI pin and ecosystem pair record in DIR;",
            "                         both apps have to be started with the same root to see each other.",
            "  --ai-peer=HOST[:PORT]  Aim the RYXO AI contract at that address instead of 127.0.0.1:47211; it changes",
            "                         where the app looks, not what it trusts.",
            "  --help                 Print this.");

    public static void main(String[] args) {
        for (String a : args) {
            if (a.equals("--help") || a.equals("-h")) {
                System.out.println(USAGE);
                return;
            }
        }
        // The build's own version, stated once so every reader of dsx.version names the same build. An audit line that
        // says "unknown" cannot be matched against anything.
        com.dsx.core.BuildFlags.setOwn("dsx.version", VERSION);
        // --data has to be read before anything opens the data directory: AppPaths caches its root on first use, and
        // init() asks for the log folder, so parsing the arguments inside start() was too late and --data was
        // silently ignored, which is also why a capture session kept reading the profile of every earlier session.
        // The data folder is settled in a pass of its own first: a wallpaper command may be written before --data on
        // the command line, and it reads the same folder the rest of the app would.
        for (String a : args) {
            applyRootFlag(a);
        }
        for (String a : args) {
            if (a.equals("--restore-wallpaper")) {
                // The uninstaller runs this before it removes anything: a copy that is being deleted must not leave the
                // buyer's desktop showing RYXO's background with nothing left to switch it off.
                Log.init(AppPaths.logs());
                com.dsx.desktop.WallpaperService.Result r = com.dsx.desktop.WallpaperService.restorePrevious();
                Log.info("wallpaper: " + r.message + "; the wallpaper is now " + com.dsx.desktop.WallpaperService.current());
                System.exit(r.ok || !com.dsx.desktop.WallpaperService.owed() ? 0 : 1);
            }
            if (a.startsWith("--apply-theme=")) System.exit(applyThemeCommand(a.substring(14)));
        }
        // Chosen before the toolkit starts, so a key this build does not carry is a line in the log and nothing else: it
        // used to be resolved inside start(), where anything that went wrong took the whole start with it and left the
        // launcher putting a modal box on screen - for a typed key, which should simply open the app on the theme it
        // already had.
        try {
            chooseDesktopThemeFromCommandLine(args);
        } catch (Throwable t) {
            Log.warn("the desktop theme named on the command line was ignored: " + Log.describe(t));
        }
        launch(args);
    }

    /**
     * A desktop theme named on the command line, as {@code --desktop-theme=<key>}. The property
     * {@code -Ddsx.desktopTheme=<key>} is a developer switch read only in a test build, never in a shipped one.
     *
     * <p>The key is the theme's two-digit number or the plain number in its own name: 09, 9, 104. It is written where
     * the layer and the wallpaper both read it, so the start that follows puts that theme's own background on the
     * desktop and brings the dock and the widgets up, with nothing clicked. A key this build does not carry writes
     * nothing, changes nothing, logs an error naming the key, and the app starts on the theme it already had.
     */
    static void chooseDesktopThemeFromCommandLine(String[] args) {
        // The property is a developer switch and is read only in a test build; the command-line argument is the one
        // supported route, because a theme a person chose must not be replaceable by an environment variable.
        String wanted = com.dsx.core.BuildFlags.testProperty("dsx.desktopTheme", null);
        if (args != null) {
            for (String a : args) {
                if (a.startsWith("--desktop-theme=")) wanted = a.substring("--desktop-theme=".length());
            }
        }
        if (wanted == null || wanted.isBlank()) return;
        String key = wanted.trim();
        if (key.matches("\\d")) key = "0" + key;
        com.dsx.desktop.DesktopThemeSpec spec = null;
        for (com.dsx.desktop.DesktopThemeSpec t : com.dsx.desktop.DesktopThemes.ALL) {
            if (t.key().equals(key) || String.valueOf(t.number).equals(key)) { spec = t; break; }
        }
        Log.init(AppPaths.logs());
        if (spec == null) {
            Log.error("--desktop-theme " + wanted + ": this build has no desktop theme with that key, so nothing was"
                    + " applied and the desktop keeps the theme it had");
            return;
        }
        Settings settings = new Settings(AppPaths.settingsFile());
        settings.load();
        settings.set("desktop.experience.theme", spec.key());
        settings.save();
        com.dsx.core.BuildFlags.setOwn("dsx.deskTheme", spec.key());
        Log.info("--desktop-theme " + spec.key() + " (" + spec.nameEn + "): recorded as the desktop theme, so the"
                + " wallpaper and the layer use it from this start");
    }

    /**
     * {@code --apply-theme=<key>} puts a desktop theme's own background on the real desktop and leaves it there, so the
     * desktop can be measured with nothing of RYXO running and a buyer can script it; {@code --restore-wallpaper} is its
     * opposite. Both are documented in docs/COMMAND-LINE.md. The key is the theme's two-digit number, and a single digit
     * is accepted as it is written in the theme's name.
     *
     * Exit codes: 0 the background is set, 1 the package has no such background or the system refused it, 2 the desktop
     * background switch is off, 3 no desktop theme carries that key.
     */
    static int applyThemeCommand(String key) {
        Log.init(AppPaths.logs());
        String wanted = key == null ? "" : key.trim();
        if (wanted.matches("\\d")) wanted = "0" + wanted;
        com.dsx.desktop.DesktopThemeSpec spec = null;
        for (com.dsx.desktop.DesktopThemeSpec s : com.dsx.desktop.DesktopThemes.ALL) {
            if (s.key().equals(wanted)) { spec = s; break; }
        }
        if (spec == null) {
            Log.error("--apply-theme: no desktop theme carries the key " + wanted);
            return 3;
        }
        Settings settings = new Settings(AppPaths.settingsFile());
        settings.load();
        if (!desktopLayerEnabled(settings, com.dsx.core.PlatformInfo.WINDOWS)) {
            Log.error("--apply-theme " + spec.key() + ": the desktop background switch is off, so nothing was set."
                    + " Turn it on in Settings first, or the switch would be overruled by a command line.");
            return 2;
        }
        settings.set("desktop.experience.theme", spec.key());
        settings.save();
        Path image = com.dsx.desktop.WallpaperService.themeBackground(spec.key());
        if (image == null) {
            Log.error("--apply-theme " + spec.key() + ": the package has no background for that theme");
            return 1;
        }
        com.dsx.desktop.WallpaperService.Result r = com.dsx.desktop.WallpaperService.takeOwnership(image,
                settings.getString("desktop.wallpaper.fit", "fill"));
        Log.info("--apply-theme " + spec.key() + " (" + spec.nameEn + "): " + (r.ok ? "set" : "refused") + " - " + r.message
                + "; the wallpaper is now " + com.dsx.desktop.WallpaperService.current());
        return r.ok ? 0 : 1;
    }

    public static String version() { return VERSION; }

    /** The window title, in the interface's language: the edition and the version are values, the words are the table's. */
    private static String describe(javafx.scene.Node n) {
        if (!(n instanceof javafx.scene.Parent p)) return "";
        StringBuilder sb = new StringBuilder();
        for (javafx.scene.Node c : p.getChildrenUnmodifiable()) {
            sb.append(c.getClass().getSimpleName());
            if (c instanceof javafx.scene.control.Labeled l && l.getText() != null && !l.getText().isBlank()) {
                sb.append("'").append(l.getText().length() > 18 ? l.getText().substring(0, 18) : l.getText()).append("'");
            }
            sb.append(" ");
        }
        return sb.toString();
    }

    /** Debug: every piece of text on the surface, with its ink and where it sits in the tree. */
    private static void dumpText(javafx.scene.Node n, int depth) {
        String text = null;
        String ink = "-";
        if (n instanceof javafx.scene.text.Text t) {
            text = t.getText();
            ink = "fill " + t.getFill() + " opacity " + t.getOpacity();
        } else if (n instanceof javafx.scene.control.Labeled l) {
            text = l.getText();
            ink = "style[" + l.getStyle() + "] fill " + l.getTextFill() + " opacity " + l.getOpacity();
        }
        if (n instanceof com.dsx.desktop.DesktopComposition) {
            int k = 0;
            for (javafx.scene.Node c : ((javafx.scene.Parent) n).getChildrenUnmodifiable()) {
                javafx.geometry.Bounds b = c.localToScene(c.getBoundsInLocal());
                com.dsx.core.Log.info("TEXTDUMP child " + (k++) + " " + c.getClass().getSimpleName() + " "
                        + Math.round(b.getMinX()) + "," + Math.round(b.getMinY()) + " "
                        + Math.round(b.getWidth()) + "x" + Math.round(b.getHeight()) + " " + describe(c));
            }
        }
        if (text != null && text.toLowerCase(java.util.Locale.ROOT).contains("december")) {
            com.dsx.core.Log.info("TEXTDUMP depth " + depth + " [" + n.getClass().getSimpleName() + " parent "
                    + (n.getParent() == null ? "-" : n.getParent().getClass().getSimpleName()) + "] " + text + " :: " + ink);
            StringBuilder chain = new StringBuilder();
            for (javafx.scene.Node up = n; up != null; up = up.getParent()) {
                chain.append(up.getClass().getSimpleName()).append("{op ").append(up.getOpacity())
                     .append(up instanceof javafx.scene.layout.Region r ? " style[" + r.getStyle() + "]" : "")
                     .append("} < ");
            }
            com.dsx.core.Log.info("TEXTDUMP chain " + chain);
        }
        if (n instanceof javafx.scene.Parent p) {
            for (javafx.scene.Node c : p.getChildrenUnmodifiable()) dumpText(c, depth + 1);
        }
    }

    private static String windowTitle() {
        return com.dsx.i18n.T.fmt("Ryxo - {0} Edition {1}", com.dsx.components.Editions.activeName(), VERSION);
    }
    public static String build() { return BUILD; }

    @Override
    public void init() {
        CrashGuard.install();
        Path root = AppPaths.root();
        Log.init(AppPaths.logs());
        Log.info("Ryxo " + VERSION + " (" + BUILD + ") starting on " + PlatformInfo.describe());
        logBuildIdentity();
        publishLinkFile();
    }

    /**
     * Writes this app's link file on every start, before any button is pressed.
     *
     * <p>The owner described the link as: each edition leaves a small file in its own folder, and the link button looks
     * for the other one. That only works if the file is already there when the other app looks, so the file is written
     * here, at startup, and the button in the Integration Manager only searches and shows the state. Written on a
     * button press alone, a person who installed both apps and pressed link in the other one was told this app was not
     * installed, which was false.
     *
     * <p>Reflective for the same reason as the line above: the bridge class ships in every edition today, but a build
     * that cuts it must still start. A failure here is logged and never stops the application.
     */
    private static void publishLinkFile() {
        try {
            Class<?> bridge = Class.forName("com.dsx.integration.DesktopBridge");
            Object part = bridge.getMethod("partOfThisEdition").invoke(null);
            if (!Boolean.TRUE.equals(part)) {
                Log.info("link file: not written, the desktop bridge is not part of this edition");
                return;
            }
            bridge.getMethod("write").invoke(null);
            Log.info(String.valueOf(bridge.getMethod("stateLine").invoke(null)));
        } catch (ClassNotFoundException | NoClassDefFoundError notInThisEdition) {
            Log.info("link file: not written, the bridge is not part of this edition");
        } catch (Throwable failed) {
            Log.info("link file: not written, " + Log.describe(failed));
        }
    }

    /**
     * One line every start that states what this build can say about its own signed record, and why.
     *
     * <p>Reflective on purpose: Lite is cut without the record-check classes, and a shipped build that named them
     * directly would fail to start there. In that edition the line says the check is not part of it, which is true,
     * rather than throwing or staying silent. Nothing here changes what the application does about a bad record: the
     * decision is the owner's, and this only makes the outcome readable in the log on a real machine.
     */
    private static void logBuildIdentity() {
        String line;
        try {
            Class<?> identity = Class.forName("com.dsx.integration.BuildIdentity");
            line = String.valueOf(identity.getMethod("startupLine").invoke(null));
        } catch (ClassNotFoundException | NoClassDefFoundError notInThisEdition) {
            line = "build record: present=false outcome=[refused] reason=[the record check is not part of this edition]";
        } catch (Throwable broken) {
            line = "build record: present=false outcome=[refused] reason=[the record check could not run: "
                    + Log.describe(broken) + "]";
        }
        Log.info(line);
    }

    @Override
    public void start(Stage stage) {
        // A machine that had a Setup.cmd build keeps that build's Add or remove entry after this installer replaces
        // the files, and the entry points at a script that no longer exists. It is removed here, once, and only when
        // every part of it matches the old installer's own shape; see LegacyInstallEntry.
        com.dsx.platform.LegacyInstallEntry.removeIfStale();
        // A change to the desktop or the taskbar that was still on probation when the last session ended - a crash, a
        // kill, the machine switched off during the ten-second countdown - is put back before anything is drawn, so
        // the person never starts on a look they never kept.
        try {
            com.dsx.win.WindowsTuning.recoverAtStartup();
            com.dsx.desktop.WallpaperService.recoverAtStartup();
        } catch (Throwable t) {
            com.dsx.core.Log.warn("windows tuning: start-up recovery failed: " + com.dsx.core.Log.describe(t));
        }
        Settings settings = new Settings(AppPaths.settingsFile());
        settings.load();
        // Sound is off unless the user turned it on, and the choice carries across starts like every other setting.
        com.dsx.theme.SoundPacks.setEnabled(settings.getBool("ui.sounds", false));

        String forcedView = null;
        String forcedTheme = null;
        String forcedDesktopTheme = null;
        String forcedLang = null;
        String forcedSkin = null;
        String forcedNav = null;
        String forcedPackage = null;
        for (String a : getParameters().getRaw()) {
            if (a.startsWith("--view=")) forcedView = a.substring(7);
            if (a.startsWith("--theme=")) forcedTheme = a.substring(8);
            if (a.startsWith("--desk-theme=")) com.dsx.core.BuildFlags.setOwn("dsx.deskTheme", a.substring(13));
            if (a.startsWith("--desk-capture=")) com.dsx.core.BuildFlags.setOwn("dsx.deskCapture", a.substring(15));
            if (a.startsWith("--lang=")) forcedLang = a.substring(7);
            if (a.startsWith("--skin=")) forcedSkin = a.substring(7);
            if (a.startsWith("--nav=")) forcedNav = a.substring(6);
            if (a.startsWith("--layout=")) com.dsx.core.BuildFlags.setOwn("dsx.layout", a.substring(9));
            if (a.startsWith("--install-package=")) forcedPackage = a.substring(18);
            applyRootFlag(a);
            if ("--maximized".equals(a)) startMaximized = true;
            if (a.startsWith("--snapshot=")) snapshotPath = a.substring(11);
            if (a.startsWith("--snapshot-dialog=")) snapshotDialogPath = a.substring(18);
            if (a.startsWith("--snapshot-delay=")) snapshotDelay = Double.parseDouble(a.substring(17));
            if (a.startsWith("--snapshot-scale=")) snapshotScale = Double.parseDouble(a.substring(17));
            if (a.startsWith("--size=")) {
                String[] wh = a.substring(7).split("[x,]");
                windowWidth = Integer.parseInt(wh[0].trim());
                windowHeight = Integer.parseInt(wh[1].trim());
            }
            if (a.startsWith("--sweep-dir=")) sweepDir = a.substring(12);
            if (a.startsWith("--sweep-from=")) sweepFrom = Integer.parseInt(a.substring(13));
            if (a.startsWith("--sweep-to=")) sweepTo = Integer.parseInt(a.substring(11));
            if (a.startsWith("--sweep-delay=")) sweepDelay = Double.parseDouble(a.substring(14));
            if (a.startsWith("--sweep-step=")) sweepStep = Integer.parseInt(a.substring(13));
            if (a.equals("--exit-after-snapshot")) exitAfterSnapshot = true;
            if (a.equals("--tray")) startHidden = true;
            if (a.startsWith("--desktop-theme=")) forcedDesktopTheme = a.substring(16);
            if (a.equals("--desktop-layer")) desktopLayer = true;
            if (a.startsWith("--tray-exit-after=")) trayExitAfter = Double.parseDouble(a.substring(18));
            if (a.startsWith("--hide-window-after=")) hideWindowAfter = Double.parseDouble(a.substring(20));
        }
        // One copy per user. A second launch - a double-click while the app is resident, or a login that fires more
        // than one entry - asks the copy that is running to come forward and exits, instead of adding a second window,
        // a second tray icon and a second desktop layer to the same machine.
        current = this;
        if (snapshotPath == null && !exitAfterSnapshot && trayExitAfter < 0) {
            if (!SingleInstance.acquire()) {
                Log.info("another Ryxo is already running; asked it to come to the front and exiting");
                SingleInstance.requestFocus();
                Platform.exit();
                return;
            }
        }
        if (forcedPackage != null) {
            try {
                com.dsx.pkg.PackageService.Result r =
                        com.dsx.pkg.PackageService.install(java.nio.file.Path.of(forcedPackage), VERSION);
                Log.info("package installed at start: " + r.summary() + " signed by " + r.publisher);
            } catch (com.dsx.pkg.PackageException ex) {
                Log.warn("package refused at start: " + com.dsx.core.Log.describe(ex));
            }
        }
        // The same key through -Ddsx.detail=<key> opens the Desktop page on that theme instead of the skin's detail page,
        // which is what it used to do for every value: the skin catalogue and the desktop catalogue are different, and a
        // desktop theme key has no skin to open.
        String detailWanted = com.dsx.core.BuildFlags.testProperty("dsx.detail", "");
        if (!detailWanted.isBlank()) {
            String want = detailWanted.trim();
            if (want.matches("\\d")) want = "0" + want;
            for (com.dsx.desktop.DesktopThemeSpec t : com.dsx.desktop.DesktopThemes.ALL) {
                if (t.key().equals(want) || String.valueOf(t.number).equals(want)) {
                    com.dsx.core.BuildFlags.setOwn("dsx.deskTheme", t.key());
                    if (forcedView == null) forcedView = "desktop";
                    Log.info("-Ddsx.detail=" + detailWanted + " names desktop theme " + t.key() + " (" + t.nameEn
                            + "), so the Desktop page opens on it");
                    break;
                }
            }
        }
        if (forcedSkin == null) forcedSkin = com.dsx.core.BuildFlags.testProperty("dsx.skin", null);
        if (forcedTheme == null) forcedTheme = com.dsx.core.BuildFlags.testProperty("dsx.theme", null);

        if (forcedTheme != null) {
            settings.set("ui.theme", forcedTheme);
            // a theme named on the command line is a chosen theme for this run, so a capture run renders it
            settings.set("ui.themeChosen", true);
        }
        if (forcedLang != null) I18n.set(forcedLang);
        else if (com.dsx.core.BuildFlags.testProperty("dsx.lang", null) != null) I18n.set(com.dsx.core.BuildFlags.testProperty("dsx.lang", null));
        else I18n.set(settings.getString("ui.language", "en"));

        // Read before the flag below is written: this is the only moment that knows whether this is the first start.
        firstRun = !settings.getBool("app.firstRunDone", false);
        // A crash report is the evidence. A run that was killed, an uninstall that stopped the app, or a machine that
        // was restarted all leave app.cleanExit false with no crash behind them, and every one of them used to put the
        // app in safe mode and write that into the settings file for good.
        boolean crashedLastTime = settings.getBool("app.cleanExit", true) == false
                && settings.getBool("app.firstRunDone", false)
                && com.dsx.core.Log.takeCrashMarker();
        com.dsx.core.SafeModeStartup.apply(settings, crashedLastTime);
        settings.set("app.cleanExit", false);
        settings.set("app.firstRunDone", true);
        settings.save();

        ctx = new AppContext(settings);
        AppContext.install(ctx);

        // read before either engine touches a scene: with no theme chosen the scene carries exactly what it
        // carried before this change, which is what keeps the default first run identical
        com.dsx.theme.SceneStyles.setThemeChosen(settings.getBool("ui.themeChosen", false));
        ctx.themeEngine.setAppCss(cssUrl());
        ctx.themeEngine.setReduceEffects(settings.getBool("ui.reduceEffects", false));
        java.util.Map<String, Object> legacyTheme = settings.getMap("ui.theme");
        if (!legacyTheme.isEmpty()) {
            Object base = legacyTheme.get("base");
            settings.set("ui.theme", base == null ? "stealth-black" : String.valueOf(base));
            Log.warn("settings held a nested skin block; recovered the base skin " + base);
        }
        // one migration, once: the desktop keeps the theme it had, the interface gets its own skin, and
        // the window says so rather than changing a selection behind the user's back
        com.dsx.theme.SkinMigration.Result migrated =
                com.dsx.theme.SkinMigration.applyTo(settings, com.dsx.appskin.AppSkins.defaultSkin().id);

        String savedSkin = com.dsx.theme.SkinMigration.skinFor(
                com.dsx.theme.SkinMigration.flat(settings), com.dsx.appskin.AppSkins.defaultSkin().id);
        // a skin named on the command line is used for this run only and is not written to the settings, so a
        // capture run can never change which skin the user has chosen
        if (forcedSkin != null && com.dsx.appskin.AppSkins.exists(forcedSkin)) {
            savedSkin = forcedSkin;
        } else if (forcedSkin != null) {
            // The 20 application skins are not the only interface themes: the theme engine also carries its own
            // catalogue, and a capture run has to be able to name any of them by its own id. An id in neither is
            // reported rather than silently ignored, which is what a typo used to do.
            if (com.dsx.theme.Themes.exists(forcedSkin)) {
                settings.set("ui.theme", forcedSkin);
                settings.set("ui.themeChosen", true);
                settings.save();
                Log.info("--skin " + forcedSkin + ": an interface theme from the theme engine, applied for this run");
            } else {
                Log.error("--skin " + forcedSkin + ": this build has no application skin and no interface theme with"
                        + " that id, so the interface is unchanged");
            }
        }

        com.dsx.appskin.AppSkin wanted = com.dsx.appskin.AppSkins.byId(savedSkin);
        if (wanted != null) {
            // the appearance mode belongs to the skin and survives a restart the same way the skin does
            // each skin remembers its own appearance mode, and a skin the user has never switched keeps the
            // mode its identity was built for: a light-first skin must not open in dark because another skin
            // was last used in dark
            String savedMode = settings.getString("ui.skinMode." + wanted.id,
                    settings.getString("ui.skinMode", wanted.darkByDefault ? "dark" : "light"));
            boolean dark = wanted.hasVariant() && "dark".equals(savedMode);
            // A part borrowed from another skin is composed back on before anything is applied. The settings keep the
            // chosen skin's own id and the part beside it, so a restart wears the same interface instead of quietly
            // returning to the whole skin the person had moved away from.
            String partName = settings.getString("ui.skinPart", "");
            String partFrom = settings.getString("ui.skinPartFrom", "");
            if (!partName.isBlank() && !partFrom.isBlank()) {
                com.dsx.appskin.AppSkin from = com.dsx.appskin.AppSkins.byId(partFrom);
                if (from == null) {
                    Log.warn("ui.skinPartFrom names " + partFrom + ", which is not in this build; the skin is applied whole");
                } else {
                    try {
                        wanted = wanted.wearing(com.dsx.appskin.AppSkin.Part.valueOf(partName), from);
                        Log.info("skin " + savedSkin + " wears " + partName + " from " + partFrom);
                    } catch (IllegalArgumentException badPart) {
                        Log.warn("ui.skinPart names " + partName + ", which is not a part of a skin; the skin is applied whole");
                    }
                }
            }
            ctx.appSkins.apply(wanted, dark);
        } else {
            ctx.notice(com.dsx.i18n.T.fmt("The saved interface skin ({0}) is not in this build, so the default skin is in use.", savedSkin));
        }
        // the migration note is written after the skin is in place, and it names the skin actually in use:
        // a notice that claims one skin while another is on screen is a false statement in the window
        if (migrated.needed && migrated.note != null) {
            // a one-time migration the person cannot act on: recorded, not thrown in their face as a banner
            String actualSkin = ctx.appSkins.current().id;
            String note = (migrated.skin == null || migrated.skin.equals(actualSkin))
                    ? migrated.note : migrated.note.replace(migrated.skin, actualSkin);
            Log.info("interface skin migration: " + note);
        }

        String savedTheme = com.dsx.theme.SkinMigration.desktopThemeFor(
                com.dsx.theme.SkinMigration.flat(settings), "stealth-black");
        // A desktop theme key was being checked against the skin catalogue, so a perfectly good desktop theme was
        // announced as missing on every start. The two catalogues are different lists; the check belongs to the one
        // the value came from.
        if (!desktopThemeExists(savedTheme)) {
            ctx.notice(com.dsx.i18n.T.fmt("The saved desktop theme ({0}) is not in this build, so the default is in use.", savedTheme));
        }
        String savedBaseId = settings.getString("ui.themeBase", "stealth-black");
        if (!com.dsx.theme.Themes.exists(savedBaseId)) {
            ctx.notice(com.dsx.i18n.T.fmt("The skin the last arrangement was built on ({0}) is not in this build.", savedBaseId));
        }
        Theme savedBase = com.dsx.theme.Themes.byId(savedBaseId);
        if (!"component".equals(savedBase.scope)) ctx.themeEngine.apply(savedBase);
        // the interface theme comes from ui.theme, which is the application-theme catalogue. savedTheme is a
        // desktop theme id from the other catalogue; resolving it here fell back on every start and then wrote the
        // fallback back over the person's saved base, so their interface theme never survived a restart.
        String appThemeId = settings.getString("ui.theme", "stealth-black");
        Theme restored = com.dsx.theme.Themes.byId(com.dsx.theme.Themes.exists(appThemeId) ? appThemeId : "stealth-black");
        if ("component".equals(restored.scope)) {
            if (!ctx.themeEngine.applyComponent(restored)) {
                Log.warn("saved component skin " + restored.id + " has no surface here; base skin kept");
            }
        } else {
            ctx.themeEngine.apply(restored);
            // repair a saved base that does not resolve; never overwrite one that does
            if (!com.dsx.theme.Themes.exists(savedBaseId)) settings.set("ui.themeBase", restored.id);
        }

        if (com.dsx.i18n.I18n.fallbackNote() != null) ctx.notice(com.dsx.i18n.I18n.fallbackNote());


        // R-03: an action the AI asks for is confirmed by a person before it runs, whatever page is open - the
        // assistant's own listener asks here too, not only the integration page.
        // The class is reached by name and only in an edition that carries the integration, so the editions cut
        // without the link never load it: the branch is whether the capability is here, not a swallowed error.
        if (com.dsx.integration.EditionMatrix.desktopCarriesIntegration(com.dsx.core.AppPaths.edition())) {
            installInboundConfirmer();
        }
        shell = new Shell(ctx, stage);
        if ("collapsed".equals(forcedNav)) shell.setNavCollapsed(true);
        else if (forcedNav != null) shell.show(forcedNav);
        if (forcedView != null) { shell.setStartOverride(forcedView); shell.show(forcedView); }
        javafx.scene.Parent rootNode = shell;
        // ownProperty, not testProperty: --desk-capture= records the value the app owns, and reading only the test
        // property meant the command-line switch did nothing at all in a capture build.
        String deskCapture = com.dsx.core.BuildFlags.ownProperty("dsx.deskCapture", null);
        if (deskCapture != null && !deskCapture.isBlank()) {
            com.dsx.desktop.DesktopThemeSpec spec = null;
            for (com.dsx.desktop.DesktopThemeSpec t : com.dsx.desktop.DesktopThemes.ALL) {
                if (t.key().equals(deskCapture) || String.valueOf(t.number).equals(deskCapture)) spec = t;
            }
            com.dsx.desktop.DesktopExperience exp = new com.dsx.desktop.DesktopExperience(ctx, shell);
            if (spec != null) exp.setTheme(spec);
            rootNode = exp;
        }
        // Our own title bar in the application's palette, in place of the stock Windows one. The stock bar cannot be
        // recoloured from here, so the window is undecorated and this carries the three buttons, the drag and the
        // double-click. Anything that fails here leaves the stock bar in place rather than a window that cannot close.
        try {
            if (!com.dsx.core.BuildFlags.ownProperty("ryxo.stockChrome", "").equals("1")) {
                stage.initStyle(javafx.stage.StageStyle.UNDECORATED);
                javafx.scene.layout.BorderPane chrome = new javafx.scene.layout.BorderPane();
                chrome.setTop(com.dsx.ui.ChromeBar.build(stage, DsxApp::windowTitle));
                chrome.setCenter(rootNode);
                javafx.scene.layout.StackPane host = new javafx.scene.layout.StackPane(chrome);
                com.dsx.ui.ChromeBar.addResizeHandles(stage, host, 1080, 700);
                rootNode = host;
            }
        } catch (Throwable t) {
            Log.warn("custom title bar not used: " + Log.describe(t));
        }
        Scene scene = new Scene(rootNode, windowWidth, windowHeight);
        // TEMPORARY DIAGNOSTIC (rev 26): whether a wheel event reaches this application's scene at all, what it was
        // aimed at, and whether anything consumed it before it left. If neither line appears for a wheel over the rail,
        // the event never got to this window and the cause is outside the layout.
        scene.addEventFilter(javafx.scene.input.ScrollEvent.SCROLL, e -> {
            Log.info("SCROLL into scene: target="
                + (e.getTarget() == null ? "null" : e.getTarget().getClass().getSimpleName())
                + " deltaY=" + e.getDeltaY() + " x=" + Math.round(e.getSceneX()) + " y=" + Math.round(e.getSceneY())
                + " appFocused=" + stage.isFocused() + " appShowing=" + stage.isShowing()
                + " path=" + path(e.getTarget()));
            // The surfaces are logged again here, on the first wheel of the run, so the two readings sit at the same
            // moment: if a desktop-layer window sits over the rail and takes the wheel, it is named in the same run.
            if (!surfacesLoggedAtWheel && com.dsx.core.PlatformInfo.WINDOWS) {
                surfacesLoggedAtWheel = true;
                Log.info("SURFACES at the first wheel of this run");
                logSurfaceStack(stage);
            }
            // A wheel aimed at anything else while the pointer sits over the rail still scrolls the rail.
            if (e.getTarget() != null
                    && !shell.railWheelFallback(e.getDeltaY(), e.getSceneX(), e.getSceneY(), e.getTarget())) {
                // nothing to do: not over the rail, or nothing to scroll
            }
        });
        // The rail counts as focused when any stop inside it holds the keyboard, and that is a line in the log.
        final boolean[] railHadFocus = {false};
        scene.focusOwnerProperty().addListener((o, was, now) -> {
            boolean inRail = shell.railHoldsFocus(now);
            if (inRail == railHadFocus[0]) return;
            railHadFocus[0] = inRail;
            if (inRail) shell.railFocusGained();
            else Log.info("RAILFOCUS lost: the keyboard is on "
                    + (now == null ? "nothing" : now.getClass().getSimpleName()
                    + (now.getId() == null ? "" : "#" + now.getId())));
        });
        // Tab between the rail and the page, wired rather than left to the default order: nine presses across three
        // editions never brought the keyboard back to the rail.
        scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() != javafx.scene.input.KeyCode.TAB || e.isControlDown() || e.isAltDown() || e.isMetaDown()) return;
            if (shell.railTab(e.isShiftDown(), scene.getFocusOwner())) e.consume();
        });
        scene.addEventHandler(javafx.scene.input.ScrollEvent.SCROLL, e -> Log.info("SCROLL leaving scene: consumed="
                + e.isConsumed() + " deltaY=" + e.getDeltaY()));
        ctx.themeEngine.register(scene);
        ctx.appSkins.register(scene);
        Theme t = ctx.themeEngine.current();
        shell.refreshThemeChips(t);

        // The title names the edition this build really is. A Lite or Max build that called itself Infinity Edition
        // was a lie the user could see in the window and in the notification area.
        stage.setTitle(windowTitle());
        // A title set once at startup is a title in the language the app started in: after a live language switch the
        // window kept the old language while everything inside it changed. The title is one string, so it is built
        // from the table and built again whenever the language changes.
        com.dsx.i18n.I18n.onChange(lang -> stage.setTitle(windowTitle()));
        // the mark, at every size the window and the taskbar ask for
        for (int size : new int[]{16, 24, 32, 48, 64, 128, 256}) {
            java.io.InputStream in = DsxApp.class.getResourceAsStream("/branding/ryxo-" + size + ".png");
            if (in != null) {
                try (java.io.InputStream stream = in) {
                    stage.getIcons().add(new javafx.scene.image.Image(stream));
                } catch (Exception ignored) { }
            }
        }
        stage.setScene(scene);
        // read the widgets before the first view is shown, so a view that lists them is not blank at startup
        ctx.widgets.load();
        // window effects come from a JSON file the owner can edit and export
        com.dsx.desktop.WindowEffects windowEffects = com.dsx.desktop.WindowEffects.load();
        // safe mode and "reduce visual effects" reduce the window's own shadow and opacity too, which used to be applied
        // whatever the setting said
        windowEffects.apply(stage, rootNode, ctx.themeEngine.reduceEffects());
        // Maximised and restored are two different windows, so the effects are applied again whenever that changes:
        // the rounded clip and the shadow belong to a window that floats, not to one that fills the screen.
        {
            final javafx.scene.Parent effectRoot = rootNode;
            final com.dsx.desktop.WindowEffects effects = windowEffects;
            Runnable restate = () -> {
                try {
                    effects.applyForWindowState(stage, effectRoot,
                            stage.isMaximized() || stage.isFullScreen(), ctx.themeEngine.reduceEffects());
                } catch (Throwable effectsFailed) {
                    Log.warn("window effects not applied for the new window state: " + Log.describe(effectsFailed));
                }
            };
            stage.maximizedProperty().addListener((o, was, now) -> restate.run());
            stage.fullScreenProperty().addListener((o, was, now) -> restate.run());
        }
        // A window larger than the screen opens with its title bar above the top edge, where nobody can drag it back:
        // on a 1024x768 screen the 1420x900 window the app asks for landed at -206,-73. The remembered size is cut
        // down to the usable area and centred in it, and the minimum size with it, because a 1080 wide minimum cannot
        // be honoured by a 1024 wide screen. A capture session keeps the size it asked for.
        if (snapshotPath == null) {
            javafx.geometry.Rectangle2D usable = javafx.stage.Screen.getPrimary().getVisualBounds();
            double[] fit = StartWindow.fitWindow(windowWidth, windowHeight,
                    usable.getMinX(), usable.getMinY(), usable.getWidth(), usable.getHeight());
            stage.setMinWidth(StartWindow.fitMinimum(1080, usable.getWidth()));
            stage.setMinHeight(StartWindow.fitMinimum(700, usable.getHeight()));
            stage.setWidth(fit[2]);
            stage.setHeight(fit[3]);
            stage.setX(fit[0]);
            stage.setY(fit[1]);
            if (fit[2] != windowWidth || fit[3] != windowHeight) {
                Log.info("window cut down to this screen: " + Math.round(fit[2]) + "x" + Math.round(fit[3])
                        + " on " + Math.round(usable.getWidth()) + "x" + Math.round(usable.getHeight()));
            }
        } else {
            stage.setMinWidth(1080);
            stage.setMinHeight(700);
        }
        // Before the window is on screen: a close that arrives while the rest of the startup is still running must
        // already have a handler, or the event waits for the queue to drain and the window sits there looking broken.
        javafx.application.Platform.setImplicitExit(false);
        stage.setOnCloseRequest(e -> handleCloseRequest(e, stage));
        stage.show();
        if (startMaximized) {
            // after the window is on screen, so the state change reaches the effects listener the same way the maximise
            // button's does
            stage.setMaximized(true);
        }
        // TEMPORARY DIAGNOSTIC (rev 26): the rail as laid out at the first frame and again once it has settled.
        try {
            shell.dumpRail("startup");
            javafx.animation.PauseTransition settle = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(2));
            settle.setOnFinished(ev -> {
                shell.revealActive();
                shell.dumpRail("settled");
            });
            settle.play();
        } catch (Throwable railDumpFailed) {
            Log.warn("RAILGEOM startup dump failed: " + railDumpFailed);
        }
        wireTray(stage, scene);
        // A verification aid, not a product feature: with --tray-exit-after=<seconds> the app runs the tray's own Exit
        // action after that delay, so the restore path can be proven end to end in a script where no mouse can reach
        // the notification area's menu. It is the same Runnable the menu item runs, so a pass here is a pass for the
        // item. Nothing in the interface, the menus or the shortcuts mentions it, and without the flag it never runs.
        // The second verification aid: hide the main window the way the tray's Open item toggles it, without needing a
        // notification area. A session with no tray cannot hide the window at all - every close either quits the app or
        // has to be fought with the close box - so a capture of the desktop with the app still running was impossible
        // there. Documented, off by default, named nowhere in the interface, and it says so in the log when it runs.
        if (hideWindowAfter >= 0) {
            Log.info("window hide switch: the main window will be hidden in " + hideWindowAfter + " s"
                    + " (--hide-window-after, verification aid)");
            PauseTransition hideSwitch = new PauseTransition(Duration.seconds(hideWindowAfter));
            hideSwitch.setOnFinished(ev -> {
                stage.hide();
                Log.info("window hide switch: the main window is hidden, the app is still running as pid "
                        + ProcessHandle.current().pid() + ", desktop layer "
                        + (com.dsx.desktop.windows.DesktopLayerWindow.up() ? "up" : "not up"));
            });
            hideSwitch.play();
        }
        if (trayExitAfter >= 0) {
            Log.info("tray exit switch: the tray's Exit action will run in " + trayExitAfter + " s"
                    + " (--tray-exit-after, verification aid)");
            PauseTransition quitSwitch = new PauseTransition(Duration.seconds(trayExitAfter));
            quitSwitch.setOnFinished(ev -> {
                Log.info("tray exit switch: running the tray's Exit action now");
                trayExit.run();
            });
            quitSwitch.play();
        }
        // TEMPORARY DIAGNOSTIC (rev 26): which windows exist over the app window, where they are, and whether they take
        // the mouse. The dock surface was measured at desktop 0,640 1024x80, which overlaps a 1024x720 window.
        if (com.dsx.core.PlatformInfo.WINDOWS) {
            javafx.animation.PauseTransition surfaces = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3));
            surfaces.setOnFinished(ev -> logSurfaceStack(stage));
            surfaces.play();
        }

        // A second launch asks this one to come forward rather than opening its own window.
        final long[] focusSeen = {SingleInstance.focusRequestedAt()};
        javafx.animation.Timeline focusWatch = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1.5), e -> {
                    long asked = SingleInstance.focusRequestedAt();
                    if (asked > focusSeen[0]) {
                        focusSeen[0] = asked;
                        bringForward(stage);
                        Log.info("another launch asked for the window; brought it to the front");
                    }
                }));
        focusWatch.setCycleCount(javafx.animation.Animation.INDEFINITE);
        focusWatch.play();

        // start with the session is the default, not an opt-in: the app is meant to be resident, and it only
        // writes the entry once, so turning it off in settings stays off. The choice is recorded inside
        // chooseOnFirstRun and only when the platform really wrote the entry: a failed write leaves it unmade so
        // the next start tries again instead of the app telling itself the job is done.
        if (!com.dsx.core.PlatformInfo.CAPTURE) {
            com.dsx.core.Autostart.chooseOnFirstRun(ctx.settings,
                    desktopLayerEnabled(ctx.settings, com.dsx.core.PlatformInfo.WINDOWS));
        }
        startPlaybackWatch();

        ctx.metrics.start(settings.getInt("metrics.intervalMs", 1000));
        ctx.hwmon.start(settings.getInt("metrics.hwIntervalMs", 1000));
        ctx.widgets.openAll();
        javafx.animation.Timeline automationTick = new javafx.animation.Timeline(
                new javafx.animation.KeyFrame(javafx.util.Duration.seconds(15), e -> ctx.automation.tick()));
        automationTick.setCycleCount(javafx.animation.Timeline.INDEFINITE);
        automationTick.play();
        Log.info("automation engine started, " + ctx.automation.rules().size() + " rules");
        // Built through the table rather than concatenated: "Running on " + a machine description is a sentence with
        // an English prefix whatever the platform says, and it showed as English on an Arabic dashboard.
        // The pattern, not the finished sentence: the note is read later, and it must read in the language the
        // interface is in then, not the one it was written in.
        ctx.notifications.success("Application started",
                () -> com.dsx.i18n.T.fmt("Running on {0}", PlatformInfo.describe()));

        if (settings.getBool("ui.safeMode", false)) {
            ctx.notifications.warn("Safe mode is on", "This warning shows at every start until you turn safe mode off. After a crash, effects start reduced as well.");
        }

        Log.info("window shown, theme=" + t.id);
        // The launcher writes this before it starts the app and reads it after: a run that ended with a non-zero code
        // while the marker is still here never got as far as its window, which is the only case that deserves a dialog.
        try {
            java.nio.file.Files.deleteIfExists(AppPaths.logs().resolve("launcher-starting.txt"));
        } catch (Exception e) {
            Log.debug("could not clear the launcher's start marker: " + Log.describe(e));
        }
        maybeSnapshot(scene);
        maybeSweep(scene);
    }

    private com.dsx.core.PlaybackWatcher playback;

    /**
     * Watches for playback starting and applies the active skin when it does, with no window in front. The skin
     * and every part of it were already saved when the user chose them, so this asks nothing and shows no dialog.
     */
    private void startPlaybackWatch() {
        if (!ctx.settings.getBool("ui.applyOnPlayback", true)) {
            Log.info("apply on playback is off in settings");
            return;
        }
        playback = new com.dsx.core.PlaybackWatcher(new com.dsx.core.PlaybackWatcher.Listener() {
            @Override public void playbackStarted(String player) {
                javafx.application.Platform.runLater(() -> applyActiveSkin());
            }
            @Override public void playbackStopped() { }
        });
        playback.start();
    }

    /** Applies whatever skin is currently saved, without a window and without asking anything. */
    void applyActiveSkin() {
        String id = ctx.settings.getString("ui.theme", "stealth-black");
        Theme t = com.dsx.theme.Themes.byId(id);
        if (t == null) return;
        if (t.isComposite()) {
            int n = ctx.themeEngine.applyComposite(t);
            Log.info("playback applied composition " + t.id + " (" + n + " parts)");
        } else if ("component".equals(t.scope)) {
            boolean ok = ctx.themeEngine.applyComponent(t);
            Log.info("playback applied part skin " + t.id + " ok=" + ok);
        } else {
            ctx.themeEngine.apply(t);
            Log.info("playback applied theme " + t.id);
        }
        shell.refreshThemeChips(ctx.themeEngine.current());
        ctx.notifications.info("Skin applied on playback", t.name + " is live. Nothing to confirm.");
    }

    private boolean trayActive() { return tray != null && tray.status().startsWith("active"); }

    private String trayStatus() { return tray == null ? "the tray was never wired" : tray.status(); }

    /** Tray presence plus close-to-tray. If the desktop has no tray host the window keeps its normal close. */
    /**
     * Brings the app window back into use: restored if it is minimised, shown if it was closed to the tray, then in
     * front and focused. Every path that opens the app from outside it comes through here - the tray icon, a second
     * launch, and a click on a dock item on the desktop layer - so they cannot drift apart. Showing an iconified window
     * does not restore it on Windows, which is why the restore happens first.
     */
    static void bringForward(Stage stage) {
        if (stage == null) return;
        if (stage.isIconified()) stage.setIconified(false);
        if (!stage.isShowing()) stage.show();
        stage.toFront();
        stage.requestFocus();
    }

    /**
     * What a close of the main window does, and it does it here and now: hide, measure how long the hide took, and
     * write it. The event is consumed and the window is gone before anything else on this thread runs, because every
     * second the window stays on screen after a close reads as a button that does not work.
     *
     * <p>The app only stays alive when there is somewhere to stay alive: the notification area, either already up or
     * still being installed. If it was still being installed and it then fails, the window comes back rather than
     * leaving the buyer with nothing on screen and nothing in the tray.
     */
    private void handleCloseRequest(javafx.stage.WindowEvent e, Stage stage) {
        // The conditions live in CloseDecision so they can be checked without a live tray; the bodies below are the
        // ones this method has always had.
        boolean closeToTrayOn = ctx != null && ctx.settings.getBool("ui.closeToTray", true);
        CloseDecision.Outcome outcome = CloseDecision.decide(closeToTrayOn, exitAfterSnapshot, trayActive(), trayState,
                layerStage != null && layerStage.isShowing());
        boolean wantKeep = !exitAfterSnapshot && ctx != null && closeToTrayOn;
        boolean trayComing = trayActive() || "installing".equals(trayState);
        if (outcome == CloseDecision.Outcome.HIDE && wantKeep && trayComing) {
            e.consume();
            long t0 = System.nanoTime();
            stage.hide();
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            if (!stage.isShowing()) {
                Log.info("window hidden to the notification area in " + ms + " ms; still running as pid "
                        + ProcessHandle.current().pid() + " (tray: " + trayStatus() + ")");
                ctx.notifications.info("Still running", "Ryxo is in the notification area. Open it from the tray icon, or quit from its menu.");
                // The note above lives in this app's own notification list, which is inside the window that has just
                // gone. A person who pressed the close button needs the answer on the desktop, from the icon that is
                // still there, or the close reads as the app having quit and left their desktop changed.
                if (tray != null) {
                    tray.notify("Ryxo is still running",
                            "Your desktop stays themed. Open it from this icon; Exit from its menu restores the Windows desktop.");
                }
                if (!trayActive()) {
                    javafx.animation.PauseTransition check = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(2));
                    check.setOnFinished(ev -> {
                        if (!trayActive() && !stage.isShowing()) {
                            Log.warn("the notification area did not come up, so the window is back: " + trayStatus());
                            stage.show();
                            stage.toFront();
                            ctx.notifications.warn("No notification area",
                                    "Ryxo could not put an icon in the notification area, so the window stays open. " + trayStatus());
                        }
                    });
                    check.play();
                }
            } else {
                // A window that will not hide would leave a close that appears to do nothing: end the app instead.
                Log.warn("the window could not be hidden (" + ms + " ms), so the close ends the app");
                shutdown();
                javafx.application.Platform.exit();
            }
        } else if (outcome == CloseDecision.Outcome.REFUSE_LAYER_NO_TRAY) {
            // The desktop layer is up and there is no notification area to bring the window back from. Quitting here took
            // the whole desktop with it: the layer closed, the dock and the cards went, and the wallpaper stayed. The
            // window therefore stays open and says why, which is recoverable; a desktop with no layer is not.
            e.consume();
            Log.warn("the window stays open: the desktop layer is up and there is no notification area to reopen it from"
                    + " (" + trayStatus() + "). Closing it would take the themed desktop with it.");
            ctx.notifications.warn("The window stays open",
                    "This desktop has no notification area, so a closed window could not be reopened, and closing it"
                            + " would also take the themed desktop away. Turn the desktop layer off in Settings if you"
                            + " want to close it.");
        } else {
            Log.info("closing the window ends the app: "
                    + (ctx == null ? "no context yet"
                    : !ctx.settings.getBool("ui.closeToTray", true) ? "close to tray is off in settings"
                    : !trayActive() ? "no notification area: " + trayStatus() : "capture session"));
            shutdown();
            // explicit, because the implicit exit that used to do this is switched off
            javafx.application.Platform.exit();
        }
    }

    private void wireTray(Stage stage, Scene scene) {
        // A capture session runs headless, where there is no notification area to install into; the warning it would
        // raise describes the capture machine, not the product, so the capture does not attempt it.
        if (snapshotPath != null) {
            Log.info("capture session: no tray is installed");
            return;
        }
        // The desktop layer and the desktop background are not the notification area's business: they belong to the
        // desktop switch. This used to sit after the close-to-tray check, so a buyer who turned close-to-tray off lost
        // the layer and the wallpaper as well, with nothing in the log to say why.
        boolean layerWanted = desktopLayer || desktopLayerEnabled(ctx.settings, com.dsx.core.PlatformInfo.WINDOWS);
        Log.info("desktop layer: switch is " + (layerWanted ? "on" : "off")
                + " (ui.desktopLayer=" + ctx.settings.getBool("ui.desktopLayer", com.dsx.core.PlatformInfo.WINDOWS)
                + ", command line " + (desktopLayer ? "on" : "not given") + ")");
        if (layerWanted) openLayer();
        else if (com.dsx.desktop.WallpaperService.owed()) com.dsx.desktop.WallpaperService.restorePrevious();

        // The taskbar setting is applied here, where the rest of what this build does to the desktop is applied, and
        // only when it was switched on. It defaults to off and nothing is touched unless the buyer turned it on.
        // Reached by name through the facade, inside a catch of everything: a copy of this build with the taskbar
        // classes missing or damaged reports it and carries on. A feature that is not there must not be able to stop
        // the window from opening, which is what a direct call did.
        if (ctx.settings.getBool("ui.hideTaskbar", false) && snapshotPath == null) {
            try {
                String problem = com.dsx.desktop.taskbar.TaskbarFeature.enable();
                if (!problem.isEmpty()) Log.warn("taskbar not hidden: " + problem);
            } catch (Throwable t) {
                Log.warn("taskbar: the feature could not be used at startup (" + t.getClass().getSimpleName() + ")");
            }
        }

        boolean wanted = ctx.settings.getBool("ui.closeToTray", true);
        if (!wanted) {
            Log.info("close to tray is off in settings");
            return;
        }
        trayState = "installing";
        tray = com.dsx.core.TrayLink.create();
        // The tray menu is the quick way to reach the parts a desktop app is opened for. It is filled here, before the
        // icon is installed, so the icon is built with it rather than rebuilt afterwards.
        com.dsx.core.TrayService.clearMenuItems();
        for (String[] entry : new String[][]{{"Themes", "themes"}, {"Skins", "skins"}, {"Desktop", "desktop"}, {"System", "system"}}) {
            final String page = entry[1];
            com.dsx.core.TrayService.addMenuItem(com.dsx.i18n.T.t(entry[0]),
                    () -> Platform.runLater(() -> { shell.show(page); bringForward(stage); }));
        }
        com.dsx.core.TrayService.addMenuItem(com.dsx.i18n.T.t("Cards above other windows"), () -> Platform.runLater(() -> {
            boolean now = !ctx.settings.getBool("desktop.widgets.aboveWindows.v2", false);
            ctx.settings.set("desktop.widgets.aboveWindows.v2", now);
            ctx.settings.save();
            ctx.notifications.info(com.dsx.i18n.T.t("Cards"),
                    now ? com.dsx.i18n.T.t("The cards sit above other windows from the next start")
                        : com.dsx.i18n.T.t("The cards stay under other windows from the next start"));
            Log.info("tray: cards above other windows is now " + now + " (applies at the next start)");
        }));
        boolean ok = tray.install(com.dsx.i18n.T.fmt("Ryxo - {0} Edition", com.dsx.components.Editions.activeName())
                        + (layerWanted ? " - desktop themed" : ""),
                () -> Platform.runLater(() -> bringForward(stage)),
                trayExit);
        trayState = ok ? "active" : "failed";
        if (!ok) {
            Log.warn("tray unavailable: " + trayStatus());
            ctx.notifications.warn("No notification area", "This desktop does not expose a system tray, so the window closes normally. " + trayStatus());
        }
        // A first run always shows the window, whatever flags it was started with: a tray icon and a dock with no
        // window reads as a broken app to someone who has just double-clicked the shortcut.
        if (StartWindow.startsHidden(startHidden, ctx.settings.getBool("ui.startMinimised", false),
                firstRun, ok, snapshotPath != null)) {
            stage.hide();
            Log.info("started hidden in the notification area");
        } else if (startHidden) {
            Log.info("the window is shown: " + (firstRun ? "this is the first run" : "the notification area is unavailable"));
        }
        // The layer was opened above, before anything about the notification area could return early, and a run that
        // ended holding the wallpaper was settled there too.
    }


    /**
     * TEMPORARY DIAGNOSTIC (rev 26). The chain from the node that received the wheel up to the root, so the line names
     * every container the event passed through instead of only its first target.
     */
    /** Whether the surface stack has already been logged on the first wheel of this run. */
    private boolean surfacesLoggedAtWheel;

    private static String path(javafx.event.EventTarget target) {
        if (!(target instanceof javafx.scene.Node)) return String.valueOf(target);
        StringBuilder sb = new StringBuilder();
        for (javafx.scene.Node n = (javafx.scene.Node) target; n != null; n = n.getParent()) {
            if (sb.length() > 0) sb.append('<');
            sb.append(n.getClass().getSimpleName());
            if (n.getId() != null && !n.getId().isEmpty()) sb.append('#').append(n.getId());
        }
        return sb.toString();
    }

    /**
     * TEMPORARY DIAGNOSTIC (rev 26): every top-level window of this process with its rectangle and the extended styles
     * that decide whether it is hit-testable, plus the app window's own handle, so a surface sitting over the rail can be
     * named instead of guessed at.
     */
    /**
     * TEMPORARY DIAGNOSTIC (rev 33). Every top-level window this process owns, in z-order from the top, with the class,
     * the title, the rectangle, the style, the extended style and the two bits that decide whether a window takes the
     * mouse: WS_EX_TRANSPARENT (0x20, click-through) and WS_EX_LAYERED (0x80000). The rail's own rectangle on the screen
     * is printed with them, so a window sitting over the rail is a comparison rather than a guess. The earlier version
     * looked each window up by title, so a window whose title differed, or that did not exist yet, came back "not found"
     * and answered nothing.
     */
    private void logSurfaceStack(Stage stage) {
        try {
            com.sun.jna.platform.win32.User32 u = com.sun.jna.platform.win32.User32.INSTANCE;
            long pid = ProcessHandle.current().pid();
            StringBuilder railRect = new StringBuilder("unknown");
            try {
                javafx.scene.Node rail = stage.getScene().lookup("#nav-rail");
                if (rail == null) rail = stage.getScene().lookup(".nav-rail");
                if (rail != null) {
                    javafx.geometry.Bounds b = rail.localToScreen(rail.getBoundsInLocal());
                    if (b != null) {
                        railRect = new StringBuilder(Math.round(b.getMinX()) + "," + Math.round(b.getMinY()) + " "
                                + Math.round(b.getWidth()) + "x" + Math.round(b.getHeight()));
                    }
                }
            } catch (Throwable ignored) {
            }
            Log.info("SURFACES pid=" + pid + " rail=" + railRect + " scene=" + Math.round(stage.getScene().getWidth())
                    + "x" + Math.round(stage.getScene().getHeight()));
            final int[] z = {0};
            final int[] found = {0};
            u.EnumWindows((hwnd, data) -> {
                com.sun.jna.ptr.IntByReference p = new com.sun.jna.ptr.IntByReference();
                u.GetWindowThreadProcessId(hwnd, p);
                if (p.getValue() != pid) return true;
                found[0]++;
                com.sun.jna.platform.win32.WinDef.RECT r = new com.sun.jna.platform.win32.WinDef.RECT();
                u.GetWindowRect(hwnd, r);
                int style = u.GetWindowLong(hwnd, com.sun.jna.platform.win32.WinUser.GWL_STYLE);
                int ex = u.GetWindowLong(hwnd, com.sun.jna.platform.win32.WinUser.GWL_EXSTYLE);
                char[] cls = new char[256];
                u.GetClassName(hwnd, cls, cls.length);
                char[] title = new char[256];
                u.GetWindowText(hwnd, title, title.length);
                Log.info("SURFACES z=" + (z[0]++) + " handle=" + hex(hwnd)
                        + " class=" + new String(cls).trim()
                        + " title=\"" + new String(title).trim() + "\""
                        + " rect=" + r.left + "," + r.top + " " + (r.right - r.left) + "x" + (r.bottom - r.top)
                        + " style=0x" + Integer.toHexString(style)
                        + " exStyle=0x" + Integer.toHexString(ex)
                        + " clickThrough=" + ((ex & 0x20) != 0) + " layered=" + ((ex & 0x80000) != 0)
                        + " visible=" + u.IsWindowVisible(hwnd));
                return true;
            }, null);
            Log.info("SURFACES windows=" + found[0] + " (top-level windows owned by this process)");
        } catch (Throwable t) {
            Log.warn("SURFACES dump failed: " + t);
        }
    }

    private static String hex(com.sun.jna.platform.win32.WinDef.HWND h) {
        return "0x" + Long.toHexString(com.sun.jna.Pointer.nativeValue(h.getPointer()));
    }

    private void dumpLabels(javafx.scene.Node n, int depth) {
        if (n instanceof javafx.scene.control.Label l && l.getText() != null && !l.getText().isEmpty()
                && depth < 40 && l.getText().matches("^[0-9].*")) {
            Log.info("DEBUG label '" + l.getText() + "' classes=" + l.getStyleClass() + " fill=" + l.getTextFill()
                    + " style=" + l.getStyle());
        }
        if (n instanceof javafx.scene.Parent p) for (javafx.scene.Node c : p.getChildrenUnmodifiable()) dumpLabels(c, depth + 1);
    }

    private String cssUrl() {
        try {
            java.net.URL u = DsxApp.class.getResource("/app.css");
            if (u != null) return u.toExternalForm();
        } catch (Exception ignored) { }
        return null;
    }

    /**
     * The flags that state where this run keeps its profile and where it looks for the AI app. Read in both argument
     * passes, so a flag means the same thing whichever pass sees it first.
     */
    private static void applyRootFlag(String a) {
        if (a.startsWith("--data=")) com.dsx.core.AppPaths.setPortableRoot(java.nio.file.Paths.get(a.substring(7)));
        // --profile-dir is the same statement as --data under the name the proof runner uses: this run keeps its
        // settings, logs, vault, AI pin and ecosystem pair record here and nowhere else. Both apps have to be started
        // with the same root to see each other.
        if (a.startsWith("--profile-dir=")) {
            com.dsx.core.AppPaths.setPortableRoot(java.nio.file.Paths.get(a.substring(14)));
        }
        // --ai-peer=host:port aims the AI contract at a stand-in, and changes nothing about what this build trusts.
        if (a.startsWith("--ai-peer=")) {
            String value = a.substring(10);
            try {
                Class.forName("com.dsx.integration.AiLink").getMethod("setPeer", String.class).invoke(null, value);
            } catch (java.lang.reflect.InvocationTargetException refused) {
                // a flag that cannot be honoured is said out loud, never half-applied: the run continues on the
                // default address and the log carries the reason.
                Throwable why = refused.getCause() == null ? refused : refused.getCause();
                com.dsx.core.Log.warn("--ai-peer was not used: " + (why.getMessage() == null ? why.toString() : why.getMessage()));
            } catch (Exception | LinkageError ignored) {
                // the editions without the link have nothing to point at
            }
        }
    }

    /**
     * R-03: installs the person's confirmation for an action the AI asks for. Reached by name because the listener is
     * cut from the editions without the link; the caller checks the capability first, so this never runs there.
     */
    private static void installInboundConfirmer() {
        try {
            Class<?> listener = Class.forName("com.dsx.integration.ActionListener");
            Class<?> confirmerType = Class.forName("com.dsx.integration.ActionListener$Confirmer");
            Object confirmer = java.lang.reflect.Proxy.newProxyInstance(DsxApp.class.getClassLoader(),
                    new Class<?>[]{confirmerType}, (proxy, method, args) -> {
                        if (args == null || args.length != 1 || args[0] == null) return Boolean.FALSE;
                        // the page is a cut class too, so it is reached by name for the same reason
                        Class<?> page = Class.forName("com.dsx.ui.views.IntegrationView");
                        java.lang.reflect.Method ask = page.getMethod("confirmInbound", args[0].getClass());
                        return ask.invoke(null, args[0]);
                    });
            listener.getMethod("setConfirmer", confirmerType).invoke(null, confirmer);
            com.dsx.integration.LinkStatus.setInboundProblem("");
        } catch (Exception | LinkageError e) {
            // the page reads this, so a desktop that cannot ask anybody to allow an action stops claiming Full
            // integration instead of leaving one warning in a log while every action is refused for an unseen reason
            String why = "the confirmation for an inbound action could not be installed: " + Log.describe(e);
            com.dsx.integration.LinkStatus.setInboundProblem(why);
            Log.warn(why);
        }
    }

    /** Test and documentation helper: writes the real rendered window to a PNG without any external capture tool. */
    private void maybeSnapshot(Scene scene) {
        if (snapshotPath == null) return;
        final boolean debugCss = com.dsx.core.BuildFlags.testProperty("dsx.debug.css", null) != null;
        PauseTransition wait = new PauseTransition(Duration.seconds(snapshotDelay));
        wait.setOnFinished(e -> {
            if (debugCss) {
                Log.info("DEBUG stylesheets: " + scene.getStylesheets());
                dumpLabels(scene.getRoot(), 0);
            }
            try {
                javafx.scene.SnapshotParameters params = new javafx.scene.SnapshotParameters();
                params.setFill(javafx.scene.paint.Color.TRANSPARENT);
                if (snapshotScale != 1.0) {
                    params.setTransform(new javafx.scene.transform.Scale(snapshotScale, snapshotScale));
                }
                if (Boolean.getBoolean("dsx.debug.text")) dumpText(scene.getRoot(), 0);
                WritableImage img = new WritableImage((int) Math.round(windowWidth * snapshotScale), (int) Math.round(windowHeight * snapshotScale));
                if (com.dsx.core.BuildFlags.testProperty("dsx.debug.bounds", null) != null) dumpBounds(scene.getRoot());
                scene.getRoot().snapshot(params, img);
                Path out = Paths.get(snapshotPath);
                if (out.getParent() != null) Files.createDirectories(out.getParent());
                writePng(img, out);
                Log.info("snapshot written to " + out.toAbsolutePath() + " (" + (int) img.getWidth() + "x" + (int) img.getHeight() + ")");
                captureOpenDialogs();
            } catch (Exception ex) {
                Log.error("snapshot failed", ex);
            }
            if (exitAfterSnapshot) {
                shutdown();
                Platform.exit();
            }
        });
        wait.play();
    }

    /**
     * Snapshots any dialog windows that are open. A dialog is its own window, so the main window snapshot never
     * contains it; this walks the real windows and writes each one it finds.
     */
    private void captureOpenDialogs() {
        if (snapshotDialogPath == null) return;
        javafx.stage.Window primary = shell == null ? null : shell.stage();
        java.util.List<javafx.stage.Window> dialogs = new java.util.ArrayList<>();
        for (javafx.stage.Window w : javafx.stage.Window.getWindows()) {
            if (!w.isShowing() || w == primary || w.getScene() == null) continue;
            dialogs.add(w);
        }
        // the toolkit can hold more than one window object for the same dialog; the focused one is the live dialog
        boolean anyFocused = false;
        for (javafx.stage.Window w : dialogs) if (w.isFocused()) anyFocused = true;
        if (anyFocused) dialogs.removeIf(w -> !w.isFocused());

        int index = 0;
        java.util.List<javafx.stage.Window> captured = new java.util.ArrayList<>();
        java.util.Set<javafx.scene.Scene> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (javafx.stage.Window w : dialogs) {
            try {
                javafx.scene.Scene sc = w.getScene();
                if (!seen.add(sc)) continue;
                index++;
                double width = Math.max(1, sc.getWidth());
                double height = Math.max(1, sc.getHeight());
                javafx.scene.SnapshotParameters params = new javafx.scene.SnapshotParameters();
                params.setFill(javafx.scene.paint.Color.TRANSPARENT);
                WritableImage img = new WritableImage((int) Math.round(width), (int) Math.round(height));
                sc.getRoot().snapshot(params, img);
                String base = snapshotDialogPath.endsWith(".png")
                        ? snapshotDialogPath.substring(0, snapshotDialogPath.length() - 4) : snapshotDialogPath;
                Path out = Paths.get(base + "-" + index + ".png");
                if (out.getParent() != null) Files.createDirectories(out.getParent());
                writePng(img, out);
                captured.add(w);
                Log.info("dialog snapshot written to " + out.toAbsolutePath() + " (" + (int) img.getWidth() + "x" + (int) img.getHeight() + ")");
            } catch (Exception ex) {
                Log.error("dialog snapshot failed", ex);
            }
        }
        // close the dialogs before the window system tears down: leaving a modal window open while the process
        // exits crashes the native toolkit on this platform
        for (javafx.stage.Window w : new java.util.ArrayList<>(javafx.stage.Window.getWindows())) {
            if (w == primary) continue;
            try { w.hide(); } catch (Exception ignored) { }
        }
        if (index == 0) Log.warn("no dialog window was open, so no dialog snapshot was written");
    }

    private static void writePng(WritableImage img, Path out) throws Exception {
        ImageIO.write(toBufferedImage(img, BufferedImage.TYPE_INT_ARGB), "png", out.toFile());
    }

    /**
     * Copies a JavaFX image into an AWT image for ImageIO, a row of pixels at a time rather than a pixel at a time.
     * Both loops produce the same picture; the per-pixel one cost about seven seconds on a 4K frame on one core,
     * and a 300-theme capture pays that 300 times per resolution. Public so a test can compare the two.
     */
    public static BufferedImage toBufferedImage(WritableImage img, int awtType) {
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        BufferedImage bi = new BufferedImage(w, h, awtType);
        int[] px = new int[w * h];
        img.getPixelReader().getPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbInstance(), px, 0, w);
        bi.setRGB(0, 0, w, h, px, 0, w);
        return bi;
    }

    /** Opens the desktop layer if it is not already up. The log says what actually happened. */
    private void openLayer() {
        try {
            // The background belongs to the same switch as the layer, and it is set here so that a start with the switch
            // on shows the theme's background: it used to be set only where someone re-picked the theme, so a start that
            // never opened those pages announced the wallpaper and changed nothing.
            applyThemeWallpaper(ctx, desktopThemeKey(ctx));
            if (com.dsx.desktop.windows.DesktopLayerWindow.up()) return;
            layerStage = com.dsx.desktop.windows.DesktopLayerWindow.open(ctx, shell);
            if (layerStage != null) Log.info("desktop layer: window opened");
            else Log.info("desktop layer: not started, another instance owns it");
        } catch (Throwable t) {
            Log.error("desktop layer failed to start", t);
        }
    }

    /** Closes the layer and clears its single-instance file, so the next start is never blocked by a stale pid. */
    private void closeLayer() {
        try {
            if (layerStage != null) {
                layerStage.close();
                layerStage = null;
            }
            // The surfaces are the layer's windows now: closing the background stage alone left the dock and the widget
            // surface on the screen with the switch turned off, because the attach path returns before closing them.
            com.dsx.desktop.windows.DesktopLayerWindow.closeAll();
            com.dsx.desktop.windows.DesktopLayerWindow.releasePidFile();
            Log.info("desktop layer: closed");
        } catch (Throwable t) {
            Log.warn("desktop layer: close failed: " + Log.describe(t));
        }
    }

    /**
     * A desktop setting changed: the layer is rebuilt, and brought up when the switch says the desktop is themed but
     * nothing is showing. It never touches the wallpaper. The desktop themes and the application skins are two
     * separate things by the owner's order: a desktop theme changes the wallpaper, the dock and the widgets, and an
     * application skin changes the RYXO interface only. Nothing on a skin's path may reach a desktop setting.
     */
    public static void refreshDesktop() {
        DsxApp app = current;
        if (app == null || app.ctx == null) return;
        Platform.runLater(() -> {
            if (app.snapshotPath != null) {
                Log.info("desktop layer: a capture session, so the desktop is left alone");
                return;
            }
            // An explicit off stays off: with the switch off, a desktop change rebuilds nothing and stores nothing.
            if (!desktopLayerEnabled(app.ctx.settings, com.dsx.core.PlatformInfo.WINDOWS)) {
                Log.info("desktop layer: the switch is off, so a desktop change rebuilds nothing");
                return;
            }
            // The question is whether a surface is on the screen, not whether the background stage is showing: on
            // Windows the background hides itself as soon as the start finishes (the theme background is the real
            // wallpaper now), so asking it answered "nothing is showing" on every run and every desktop change opened
            // a whole new layer instead of re-theming the one that was up.
            if (!com.dsx.desktop.windows.DesktopLayerWindow.up()) {
                Log.info("desktop layer: the switch is on and no surface is showing, so the layer is opened now");
                app.openLayer();
                return;
            }
            // The theme is given to the layer that is already up. Closing it and opening a new one used to detach the
            // background from Explorer and then fail to find its own new window, which left the desktop with no layer
            // at all - and a theme change that also writes a wallpaper takes exactly this path.
            if (com.dsx.desktop.windows.DesktopLayerWindow.retheme(app.ctx)) {
                Log.info("desktop layer: the running layer took the new theme; no window was closed");
            } else {
                // A layer that is up is never closed to show a new theme. Closing it detached the background from
                // Explorer and the replacement could not find its own window, which left the desktop with no layer at
                // all. A desktop still showing the previous theme is recoverable; a desktop with no layer is the defect.
                Log.warn("desktop layer: the running layer did not take the new theme, so it is left standing as it is"
                        + " rather than closed and rebuilt");
            }
        });
    }

    /**
     * A desktop theme was chosen: that theme's own background becomes the wallpaper, and then the desktop is rebuilt
     * or brought up. This is the only path from a theme choice to the Windows wallpaper, and the only place a
     * background file is handed to the system.
     */
    public static void applyDesktopTheme(String themeKey) {
        DsxApp app = current;
        if (app == null || app.ctx == null) return;
        Platform.runLater(() -> {
            // Every way out of this path says which one it took. A silent return here is what made a theme choice
            // look like a dead click: nothing in the log said the apply had been skipped.
            Log.info("desktop theme " + themeKey + ": applying it to the desktop now");
            if (app.snapshotPath != null) {
                Log.info("desktop theme " + themeKey + ": this is a capture session, so the desktop is left alone");
                return;
            }
            applyThemeWallpaper(app.ctx, themeKey);
            refreshDesktop();
        });
    }

    /**
     * Rebuilds the layer only while it is already up, for a change that only the layer draws. It opens nothing and
     * sets no wallpaper: a caller that is not a desktop change must not be able to put a desktop on the machine.
     */
    public static void refreshDesktopLayer() {
        DsxApp app = current;
        if (app == null) return;
        Platform.runLater(() -> {
            if (!com.dsx.desktop.windows.DesktopLayerWindow.up()) return;
            // The theme is given to the layer that is already up. Closing it and opening a new one used to detach the
            // background from Explorer and then fail to find its own new window, which left the desktop with no layer
            // at all - and a theme change that also writes a wallpaper takes exactly this path.
            if (com.dsx.desktop.windows.DesktopLayerWindow.retheme(app.ctx)) {
                Log.info("desktop layer: the running layer took the new theme; no window was closed");
            } else {
                // A layer that is up is never closed to show a new theme. Closing it detached the background from
                // Explorer and the replacement could not find its own window, which left the desktop with no layer at
                // all. A desktop still showing the previous theme is recoverable; a desktop with no layer is the defect.
                Log.warn("desktop layer: the running layer did not take the new theme, so it is left standing as it is"
                        + " rather than closed and rebuilt");
            }
        });
    }

    /**
     * Whether the desktop layer should be up. On a system that can host it the layer is on unless the person turned
     * it off: the themed desktop is the product, and a theme that changes nothing outside the app window is the
     * defect this replaced. Only the switch on the Settings page writes the choice.
     */
    public static boolean desktopLayerEnabled(Settings settings, boolean windows) {
        return settings.getBool("ui.desktopLayer", windows);
    }

    /**
     * The theme's own background on the real desktop, through the documented wallpaper API. Only while the desktop
     * background switch is on: a theme on its own changes the frames, the taskbar and our Start menu, and it does not
     * take a buyer's own picture away from him.
     */
    public static void applyThemeWallpaper(AppContext ctx, String themeKey) {
        // Every path out of here says why it left, because a line that announces the wallpaper and then does nothing
        // cannot be told apart from one that worked.
        if (ctx == null) {
            Log.info("wallpaper: skipped, there is no context to read the switch from");
            return;
        }
        if (!desktopLayerEnabled(ctx.settings, com.dsx.core.PlatformInfo.WINDOWS)) {
            Log.info("wallpaper: skipped, the desktop background switch is off");
            return;
        }
        if (themeKey == null || themeKey.isBlank()) {
            Log.info("wallpaper: skipped, no desktop theme is chosen");
            return;
        }
        if (!com.dsx.desktop.WallpaperService.supported()) {
            Log.info("wallpaper: skipped, " + com.dsx.core.PlatformInfo.describe() + " reports no wallpaper API here");
            return;
        }
        java.nio.file.Path image = com.dsx.desktop.WallpaperService.themeBackground(themeKey);
        if (image == null) {
            Log.warn("wallpaper: skipped, the package has no background for theme " + themeKey);
            return;
        }
        com.dsx.desktop.WallpaperService.Result r = com.dsx.desktop.WallpaperService.takeOwnership(image,
                ctx.settings.getString("desktop.wallpaper.fit", "fill"));
        if (r.ok) Log.info("wallpaper: the background of theme " + themeKey + " is the desktop wallpaper now (" + r.message + ")");
        else Log.warn("wallpaper: the background of theme " + themeKey + " was not set: " + r.message);
    }

    /**
     * Which desktop theme's background belongs on the desktop: the saved one, and the first the build carries when
     * nothing has been chosen yet. This is the same order the layer paints in, so the window and the wallpaper never
     * show two different themes.
     */
    static String desktopThemeKey(AppContext ctx) {
        String chosen = ctx.settings.getString("desktop.experience.theme", "");
        if (chosen != null && !chosen.isBlank()) return chosen;
        return com.dsx.desktop.DesktopThemes.ALL.isEmpty() ? "" : com.dsx.desktop.DesktopThemes.ALL.get(0).key();
    }

    /** Called from Settings when the Desktop layer switch changes, so the change happens now, not at the next start. */
    public static void applyDesktopLayer(boolean on) {
        DsxApp app = current;
        if (app == null) return;
        Platform.runLater(() -> {
            if (on) app.openLayer();
            else app.closeLayer();
        });
    }

    private void shutdown() {
        // A launch that never got as far as building the context - the second copy, which asks the running one to
        // come forward and exits - has nothing to tear down. It used to run the whole teardown against a null context
        // and throw on the way out, so a normal double-click wrote a NullPointerException into the log.
        if (ctx == null) {
            SingleInstance.release();
            Log.info("nothing to shut down: this launch never built a context");
            return;
        }
        if (shutDown) return;
        shutDown = true;
        // The clean exit is recorded first, before anything is torn down: it used to be written after the widgets were
        // closed, so a widget that threw on the way out left the flag false and the next start told the user their
        // previous session had ended unexpectedly and put the app in safe mode. A teardown fault is not a crash.
        try {
            ctx.settings.set("app.cleanExit", true);
            ctx.settings.save();
            Log.info("clean exit recorded");
        } catch (Exception e) {
            Log.error("could not record the clean exit", e);
        }
        try {
            Log.info("shutting down");
            ctx.metrics.stop();
            ctx.hwmon.stop();
            ctx.widgets.closeAll();
            closeLayer();
            // A plain close gives the taskbar back. The watchdog covers the close that never runs.
            try {
                if (com.dsx.desktop.taskbar.TaskbarFeature.isHidden()) {
                    String problem = com.dsx.desktop.taskbar.TaskbarFeature.disable();
                    Log.info("taskbar: " + (problem.isEmpty() ? "the taskbar is showing" : "not put back: " + problem));
                }
            } catch (Throwable t) {
                Log.warn("taskbar: could not be restored at exit (" + t.getClass().getSimpleName() + ")");
            }
            // A plain close hands the buyer his own picture back: RYXO holds the wallpaper only while it is running, so
            // a close that left it behind would look like a wallpaper he cannot get rid of. A run that was killed never
            // reaches here, which is what the backup file is for.
            if (com.dsx.desktop.WallpaperService.owed()) {
                com.dsx.desktop.WallpaperService.Result w = com.dsx.desktop.WallpaperService.restorePrevious();
                Log.info("wallpaper: " + (w.ok ? "the buyer's own background is back" : "not put back: " + w.message));
            }
            if (tray != null) tray.remove();
            SingleInstance.release();
        } catch (Exception e) {
            Log.error("shutdown problem", e);
        }
    }

    @Override
    public void stop() { shutdown(); }
    /**
     * Writes the scene rectangles the legibility checker measures: the desktop pane, the clock, the date and every
     * widget label, with the class names the checker reads.
     */
    private static void writeRects(javafx.scene.Node root, String path, boolean append) {
        java.util.ArrayDeque<javafx.scene.Node> q = new java.util.ArrayDeque<>();
        q.add(root);
        javafx.geometry.Bounds win = root.localToScene(root.getLayoutBounds());
        try (java.io.FileWriter fw = new java.io.FileWriter(path, append)) {
            while (!q.isEmpty()) {
                javafx.scene.Node n = q.poll();
                String cls = String.join(".", n.getStyleClass());
                // Only what is painted is measured. A second desktop experience exists in this window with its
                // widgets laid out at 0,0 while it is not shown, and measuring those rects read flat sidebar pixels
                // as if they were a theme's own text: that is where the 1.00:1 and 1.17:1 readings came from.
                if ((cls.contains("desktop-experience") || cls.contains("desktop-clock")
                        || cls.contains("widget") || cls.contains("desktop-date") || cls.contains("clock"))
                        && painted(n, win)) {
                    javafx.geometry.Bounds b = n.localToScene(n.getLayoutBounds());
                    fw.write("{\"class\":\"" + cls + "\",\"x\":" + Math.round(b.getMinX())
                            + ",\"y\":" + Math.round(b.getMinY()) + ",\"w\":" + Math.round(b.getWidth())
                            + ",\"h\":" + Math.round(b.getHeight()) + "}\n");
                }
                if (n instanceof javafx.scene.Parent p) for (javafx.scene.Node c : p.getChildrenUnmodifiable()) q.add(c);
            }
        } catch (Exception ignored) { }
    }

    /** Whether a node is actually drawn: it and every ancestor visible, and its box on screen. */
    private static boolean painted(javafx.scene.Node n, javafx.geometry.Bounds win) {
        for (javafx.scene.Node p = n; p != null; p = p.getParent()) {
            if (!p.isVisible() || p.getOpacity() <= 0.01) return false;
        }
        javafx.geometry.Bounds b = n.localToScene(n.getLayoutBounds());
        if (b.getWidth() < 4 || b.getHeight() < 4) return false;
        return b.getMaxX() > win.getMinX() && b.getMinX() < win.getMaxX()
                && b.getMaxY() > win.getMinY() && b.getMinY() < win.getMaxY();
    }

    /** The desktop experience node, wherever the shell put it. */
    private static com.dsx.desktop.DesktopExperience findExperience(javafx.scene.Node n) {
        if (n instanceof com.dsx.desktop.DesktopExperience e) return e;
        if (n instanceof javafx.scene.Parent p) {
            for (javafx.scene.Node c : p.getChildrenUnmodifiable()) {
                com.dsx.desktop.DesktopExperience found = findExperience(c);
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * Renders a range of desktop themes in one run. The gate over the whole catalogue needs 275 renders, and a fresh
     * JVM and window per theme cost more than the render itself; the theme is switched through the same setTheme the
     * picker calls, so the desktop measured here is the one a user gets. Each theme writes its PNG and its rectangles,
     * and a SWEEP line names the theme so a log with many renders can still be read per theme.
     */
    private void maybeSweep(Scene scene) {
        if (sweepDir == null || sweepTo < sweepFrom) return;
        com.dsx.desktop.DesktopExperience experience = findExperience(scene.getRoot());
        if (experience == null) {
            Log.error("sweep: no desktop experience was found in the scene");
            if (exitAfterSnapshot) { shutdown(); Platform.exit(); }
            return;
        }
        java.util.List<com.dsx.desktop.DesktopThemeSpec> run = new java.util.ArrayList<>();
        for (com.dsx.desktop.DesktopThemeSpec t : com.dsx.desktop.DesktopThemes.ALL) {
            if (t.number >= sweepFrom && t.number <= sweepTo && (t.number - sweepFrom) % Math.max(1, sweepStep) == 0) {
                run.add(t);
            }
        }
        Log.info("sweep of " + run.size() + " themes into " + sweepDir);
        final int[] at = {0};
        final Runnable[] step = new Runnable[1];
        step[0] = () -> {
            if (at[0] >= run.size()) {
                System.out.println("SWEEP done " + run.size());
                shutdown();
                Platform.exit();
                return;
            }
            com.dsx.desktop.DesktopThemeSpec spec = run.get(at[0]);
            experience.setTheme(spec);
            PauseTransition wait = new PauseTransition(Duration.seconds(sweepDelay));
            wait.setOnFinished(e -> {
                try {
                    scene.getRoot().applyCss();
                    scene.getRoot().layout();
                    javafx.scene.SnapshotParameters params = new javafx.scene.SnapshotParameters();
                    params.setFill(javafx.scene.paint.Color.TRANSPARENT);
                    WritableImage img = new WritableImage((int) Math.round(windowWidth * snapshotScale),
                            (int) Math.round(windowHeight * snapshotScale));
                    Path png = Paths.get(sweepDir, "render-" + spec.number + ".png");
                    Files.createDirectories(png.getParent());
                    Path rectPath = Paths.get(sweepDir, "rects-" + spec.number + ".json");
                    Files.deleteIfExists(rectPath);
                    writeRects(scene.getRoot(), rectPath.toString(), false);
                    scene.getRoot().snapshot(params, img);
                    writePng(img, png);
                    // The theme gallery reads renders/theme-N.jpg, so a render set can be produced in one process
                    // instead of one application start per theme.
                    if (com.dsx.core.BuildFlags.testProperty("dsx.sweepJpg", null) != null) {
                        java.awt.image.BufferedImage bi = toBufferedImage(img, java.awt.image.BufferedImage.TYPE_INT_RGB);
                        java.nio.file.Path jpg = Paths.get(sweepDir, "theme-" + spec.number + ".jpg");
                        // Written under a name the capture does not read, then renamed into place. A capture killed
                        // while writing used to leave a truncated theme-N.jpg that every later resume counted as done,
                        // so a short file could ship as a finished render.
                        java.nio.file.Path part = Paths.get(sweepDir, "theme-" + spec.number + ".jpg.part");
                        ImageIO.write(bi, "jpg", part.toFile());
                        Files.move(part, jpg, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        Files.deleteIfExists(png);
                    }
                    System.out.println("SWEEP " + spec.number + " " + png.toAbsolutePath());
                } catch (Exception ex) {
                    Log.error("sweep failed for theme " + spec.number, ex);
                }
                at[0]++;
                Platform.runLater(step[0]);
            });
            wait.play();
        };
        Platform.runLater(step[0]);
    }

    /**
     * Temporary diagnostic: prints every node that paints wallpaper or desktop content, with its scene bounds
     * and whether it is clipped. Used to find what draws a theme's artwork outside the desktop pane.
     */
    private static void dumpBounds(javafx.scene.Node root) {
        javafx.geometry.Bounds win = root.localToScene(root.getLayoutBounds());
        System.out.println("BOUNDS window=" + win);
        java.util.ArrayDeque<javafx.scene.Node> q = new java.util.ArrayDeque<>();
        q.add(root);
        boolean first = true;
        while (!q.isEmpty()) {
            javafx.scene.Node n = q.poll();
            String cls = String.join(".", n.getStyleClass());
            javafx.geometry.Bounds b = n.localToScene(n.getLayoutBounds());
            boolean interest = cls.contains("wallpaper") || cls.contains("desktop") || cls.contains("deep")
                    || cls.contains("nav");
            boolean outside = b.getMaxY() > win.getMaxY() + 0.5 || b.getMaxX() > win.getMaxX() + 0.5
                    || b.getMinY() < win.getMinY() - 0.5 || b.getMinX() < win.getMinX() - 0.5;
            String rects = com.dsx.core.BuildFlags.testProperty("dsx.debug.rects", null);
            // Once, not once per node: this used to run inside the walk, so one snapshot wrote 519 copies of the
            // same twelve widgets and the measurement walked every duplicate.
            if (rects != null && first) { writeRects(root, rects, false); first = false; }
            if (interest || outside) {
                System.out.println("BOUNDS " + n.getClass().getSimpleName() + " [" + cls + "] " + b
                        + " clip=" + (n.getClip() != null ? n.getClip().getClass().getSimpleName() + n.getClip().getLayoutBounds() : "none")
                        + (outside ? "  <-- outside window" : ""));
            }
            if (n instanceof javafx.scene.Parent par) for (javafx.scene.Node c : par.getChildrenUnmodifiable()) q.add(c);
        }
    }


    /** Whether a saved desktop theme key or number is one of the themes this build carries. */
    private static boolean desktopThemeExists(String key) {
        if (key == null || key.isEmpty()) return false;
        for (com.dsx.desktop.DesktopThemeSpec t : com.dsx.desktop.DesktopThemes.ALL) {
            if (t.key().equals(key) || String.valueOf(t.number).equals(key)) return true;
        }
        return false;
    }
}
