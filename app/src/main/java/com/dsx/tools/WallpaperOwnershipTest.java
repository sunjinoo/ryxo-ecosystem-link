package com.dsx.tools;

import com.dsx.desktop.WallpaperService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * The theme background is the real desktop wallpaper, set through the documented API, and RYXO holds the wallpaper it
 * replaced until it hands it back. A buyer must never lose his own picture to a crash, so the parts that make that true
 * are held here: the read-back, the saved copy, the restore, and where each of them is called from.
 */
public final class WallpaperOwnershipTest {
    public static void main(String[] a) throws Exception {
        int failures = 0;

        String adapter = read("app/src/main/java/com/dsx/platform/WindowsAdapter.java");
        failures += check("the current wallpaper is read from the value Explorer reads",
                adapter.contains("registryGetStringValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, \"WallPaper\")"));
        failures += check("the read-back is not a placeholder any more",
                !adapter.contains("read-back not available on this platform"));
        failures += check("the saved state carries the wallpaper and the two values that place it",
                adapter.contains("\"WallpaperStyle\"") && adapter.contains("\"TileWallpaper\"")
                        && adapter.contains("public String wallpaperState()"));
        failures += check("putting it back goes through the same documented call as setting it",
                adapter.contains("public Result restoreWallpaperState(String state)")
                        && adapter.contains("SystemParametersInfoW(SPI_SETDESKWALLPAPER"));

        String service = read("app/src/main/java/com/dsx/desktop/WallpaperService.java");
        failures += check("the wallpaper that was there is saved before the first change",
                service.contains("if (!owed()) save();"));
        failures += check("it is saved somewhere that survives a crash",
                service.contains("resolve(\"wallpaper-backup.txt\")") && service.contains("Files.writeString(backupFile()"));
        failures += check("restoring puts it back and forgets it",
                service.contains("restoreWallpaperState(state)") && service.contains("Files.deleteIfExists(backupFile())"));
        failures += check("the theme background is written out of the package as a file the system can be pointed at",
                service.contains("getResourceAsStream(\"/backgrounds/\" + key + \".jpg\")"));

        String app = read("app/src/main/java/com/dsx/ui/DsxApp.java");
        failures += check("a theme background only reaches the desktop while the switch is on",
                app.contains("if (!desktopLayerEnabled(ctx.settings, com.dsx.core.PlatformInfo.WINDOWS)) {")
                        && app.contains("WallpaperService.takeOwnership(image"));
        failures += check("a start with the switch on sets the background, not only a theme change",
                app.contains("applyThemeWallpaper(ctx, desktopThemeKey(ctx))"));
        // One key for the desktop theme: the migration, the pages, the command line and the layer must all name the same
        // one, or a theme applied one way is invisible to the code that reads it the other way.
        failures += check("the desktop theme has one key, and it is the one the layer paints from",
                com.dsx.theme.SkinMigration.KEY_DESKTOP_THEME.equals("desktop.experience.theme")
                        && read("app/src/main/java/com/dsx/ui/views/ThemesView.java")
                                .contains("set(\"desktop.experience.theme\"")
                        && app.contains("SkinMigration.desktopThemeFor"));
        failures += check("a theme applied from the command line is left where a UI apply leaves it",
                app.contains("settings.set(\"desktop.experience.theme\", spec.key())"));
        // The layer and its background belong to the desktop switch, not to the notification area.
        int layerOpen = app.indexOf("boolean layerWanted = desktopLayer || desktopLayerEnabled(");
        // The close handler mentions the same words earlier in the file, so the gate is the last one: the one
        // inside the tray wiring, after the layer block.
        int trayGate = app.lastIndexOf("close to tray is off in settings");
        failures += check("the layer and its background do not wait on the close-to-tray setting",
                layerOpen > 0 && trayGate > 0 && layerOpen < trayGate);
        failures += check("every path that leaves the background unset says why",
                app.contains("the desktop background switch is off")
                        && app.contains("reports no wallpaper API here")
                        && app.contains("the package has no background for theme"));
        failures += check("the call's own answer and the system's error code are logged, not just the intent",
                adapter.contains("returned=") && adapter.contains("GetLastError=")
                        && adapter.contains("Native.getLastError()"));
        failures += check("a plain close hands the buyer's own background back",
                app.contains("the buyer's own background is back"));
        // The registry on a stock Windows image stores the two fit values as REG_SZ, and reading them as numbers threw
        // and took the wallpaper path with it: nothing was saved, and the buyer's own picture was lost on the first apply.
        failures += check("the wallpaper path is read before anything that can throw",
                adapter.indexOf("could not read the current wallpaper path")
                        < adapter.indexOf("int style = registryInt("));
        failures += check("the fit values are read as numbers or as text, and a missing one falls back",
                adapter.contains("int style = registryInt(\"WallpaperStyle\", 10)")
                        && adapter.contains("int tile = registryInt(\"TileWallpaper\", 0)")
                        && adapter.contains("registryGetStringValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, name)"));
        failures += check("a failure writing the fit values does not stop the picture going back",
                adapter.contains("could not write the fit values back, so only the picture was restored"));
        failures += check("RYXO never records its own picture as the one that was there",
                service.contains("nothing of the buyer's") && service.contains("if (ours(current))"));
        failures += check("a backup holding our own picture is kept, not treated as the buyer's handed back",
                service.contains("if (r.ok && !ours(recorded))") && service.contains("backup is kept rather than"));
        failures += check("a backup holding our own picture is dropped on the next apply, so the machine heals itself",
                service.contains("if (Files.isRegularFile(backupFile()) && backupRecordsOurs())")
                        && service.contains("Files.deleteIfExists(backupFile());")
                        && service.contains("return !backupRecordsOurs();"));
        String commands = read("docs/COMMAND-LINE.md");
        failures += check("applying a theme by id and putting the wallpaper back are documented commands",
                app.contains("--apply-theme=") && commands.contains("--apply-theme=<key>")
                        && commands.contains("--restore-wallpaper"));
        failures += check("a run that ended holding the wallpaper hands it back at the next start",
                app.contains("else if (com.dsx.desktop.WallpaperService.owed()) com.dsx.desktop.WallpaperService.restorePrevious();"));
        String themes = read("app/src/main/java/com/dsx/ui/views/ThemesView.java");
        String desk = read("app/src/main/java/com/dsx/ui/views/DesktopView.java");
        // A desktop theme sets the background from either page; an application skin never does, by the owner's order.
        failures += check("applying a desktop theme from either page sets the background",
                themes.contains("DsxApp.applyDesktopTheme(t.key())")
                        && desk.contains("DsxApp.applyDesktopTheme(")
                        && !themes.contains("DsxApp.applyThemeWallpaper(ctx, t.key())"));
        String settings = read("app/src/main/java/com/dsx/ui/views/SettingsView.java");
        failures += check("turning the switch off gives the buyer his own wallpaper back",
                settings.contains("if (!layer.isSelected()) com.dsx.desktop.WallpaperService.restorePrevious();"));
        failures += check("the switch says whose background is on the desktop",
                settings.contains("RYXO is showing its own background instead of yours"));

        // The layer no longer reparents into Explorer: that is injection, which the product rules out, and it did not
        // show on any shell measured. The old path stays for an animated background and nothing calls it.
        String layer = read("app/src/main/java/com/dsx/desktop/windows/DesktopLayer.java");
        failures += check("the layer refuses to reparent into Explorer",
                layer.contains("not reparenting into Explorer"));
        int attachBody = layer.indexOf("static Result attachIntoShell(long hwnd)");
        failures += check("the old attachment path is kept, and nothing calls it",
                attachBody > 0 && count(layer.substring(0, attachBody), "attachIntoShell(") == 0);
        String window = read("app/src/main/java/com/dsx/desktop/windows/DesktopLayerWindow.java");
        failures += check("an unattached background window is hidden instead of left over the desktop",
                window.contains("stage.hide();"));
        failures += check("the line that announces the wallpaper carries what the call did",
                layer.contains("That call: ") && window.contains("The desktop background itself: ")
                        && service.contains("public static String lastOutcome()"));

        // Behaviour: the background really comes out of the package, as a real file at a real path.
        Path home = Files.createTempDirectory("ryxo-wallpaper-");
        System.setProperty("dsx.home", home.toString());
        Path mine = com.dsx.core.AppPaths.root().resolve("wallpapers").resolve("07.jpg");
        // Behaviour: a backup that records our own background counts as absent and is dropped on the next apply.
        Path backup = com.dsx.core.AppPaths.root().resolve("wallpaper-backup.txt");
        Files.createDirectories(com.dsx.core.AppPaths.root().resolve("wallpapers"));
        Files.writeString(backup, com.dsx.core.AppPaths.root().resolve("wallpapers").resolve("07.jpg") + "\n10\n0\n");
        failures += check("a backup that records our own background is treated as absent",
                !WallpaperService.owed());
        Files.writeString(backup, "C:\\Windows\\web\\wallpaper\\Windows\\img0.jpg\n10\n0\n");
        failures += check("a backup that records the buyer's own picture is still owed",
                WallpaperService.owed());
        failures += check("a background RYXO wrote itself is recognised as ours",
                WallpaperService.ours(mine.toString())
                        && !WallpaperService.ours("C:\\Windows\\web\\wallpaper\\Windows\\img0.jpg")
                        && !WallpaperService.ours(""));
        Path image = WallpaperService.themeBackground("01");
        failures += check("a theme background can be handed to the system as a file",
                image != null && Files.isRegularFile(image) && Files.size(image) > 10000,
                String.valueOf(image));

        System.out.println(failures == 0 ? "WallpaperOwnershipTest: all checks passed"
                : "WallpaperOwnershipTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }

    private static int check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what + (ok ? "" : "  [" + detail + "]"));
        return ok ? 0 : 1;
    }

    private static int count(String haystack, String needle) {
        int n = 0;
        for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + 1)) n++;
        return n;
    }

    private static String read(String path) throws Exception {
        return Files.readString(Paths.get(path));
    }
}
