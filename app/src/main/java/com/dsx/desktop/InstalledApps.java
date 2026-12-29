package com.dsx.desktop;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The programs already on this machine, for the dock to open.
 *
 * <p>The dock used to be six buttons that switched pages inside RYXO, so the bar at the bottom of the desktop opened
 * nothing on the machine. This class answers one question - what can be opened from here - and the dock draws the
 * answer. Nothing is bundled: an entry appears only when the program is actually installed, checked against the
 * places Windows installs it and the shortcuts in the user's own Start menu.
 */
public final class InstalledApps {

    private InstalledApps() { }

    /** One program the dock can open: what to call it, the glyph to draw, and what to start. */
    public record App(String id, String label, String glyph, String path) { }

    private static final String PF = System.getenv("ProgramFiles");
    private static final String PF86 = System.getenv("ProgramFiles(x86)");
    private static final String LOCAL = System.getenv("LOCALAPPDATA");
    private static final String ROAMING = System.getenv("APPDATA");
    private static final String WINDIR = System.getenv("windir");

    private static File f(String dir, String rest) {
        return dir == null ? null : new File(dir, rest);
    }

    private static String firstExisting(File... candidates) {
        for (File c : candidates) {
            if (c != null && c.isFile()) return c.getAbsolutePath();
        }
        return null;
    }

    /**
     * The programs this machine has, in a fixed order so the bar does not rearrange itself between starts: the ones
     * most people open first, then whatever the Start menu holds that the list did not cover.
     */
    public static List<App> discover() {
        List<App> apps = new ArrayList<>();
        add(apps, "chrome", "Chrome", "\u25CF", firstExisting(
                f(PF, "Google\\Chrome\\Application\\chrome.exe"),
                f(PF86, "Google\\Chrome\\Application\\chrome.exe"),
                f(LOCAL, "Google\\Chrome\\Application\\chrome.exe")));
        add(apps, "edge", "Edge", "\u25CE", firstExisting(
                f(PF86, "Microsoft\\Edge\\Application\\msedge.exe"),
                f(PF, "Microsoft\\Edge\\Application\\msedge.exe")));
        add(apps, "whatsapp", "WhatsApp", "\u2709", firstExisting(
                f(LOCAL, "WhatsApp\\WhatsApp.exe"),
                f(PF, "WindowsApps\\WhatsApp.exe")));
        add(apps, "telegram", "Telegram", "\u2708", firstExisting(
                f(ROAMING, "Telegram Desktop\\Telegram.exe"),
                f(LOCAL, "Telegram Desktop\\Telegram.exe")));
        add(apps, "code", "VS Code", "\u2318", firstExisting(
                f(LOCAL, "Programs\\Microsoft VS Code\\Code.exe"),
                f(PF, "Microsoft VS Code\\Code.exe")));
        add(apps, "files", "الملفات", "\u25A4", firstExisting(f(WINDIR, "explorer.exe")));
        add(apps, "notepad", "Notepad", "\u270E", firstExisting(f(WINDIR, "notepad.exe"), f(WINDIR, "System32\\notepad.exe")));
        add(apps, "calc", "الحاسبة", "\u229E", firstExisting(f(WINDIR, "System32\\calc.exe"), f(WINDIR, "calc.exe")));

        // The Start menu is where the programs the list above does not know about are: one shortcut per program, and
        // only the top level of the user's own folder, so a vendor's folder of uninstallers does not fill the bar.
        Set<String> known = new LinkedHashSet<>();
        for (App a : apps) known.add(a.label().toLowerCase(Locale.ROOT));
        File start = f(ROAMING, "Microsoft\\Windows\\Start Menu\\Programs");
        File[] shortcuts = start == null ? null : start.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".lnk"));
        if (shortcuts != null) {
            java.util.Arrays.sort(shortcuts, java.util.Comparator.comparing(File::getName));
            for (File lnk : shortcuts) {
                String label = lnk.getName().substring(0, lnk.getName().length() - 4);
                String key = label.toLowerCase(Locale.ROOT);
                if (key.contains("uninstall") || key.contains("readme") || key.contains("help")) continue;
                if (!known.add(key)) continue;
                if (apps.size() >= 12) break;
                apps.add(new App("lnk-" + key.replaceAll("[^a-z0-9]+", "-"), label, "\u25AA", lnk.getAbsolutePath()));
            }
        }
        return apps;
    }

    private static void add(List<App> apps, String id, String label, String glyph, String path) {
        if (path != null && !path.isBlank()) apps.add(new App(id, label, glyph, path));
    }

    /** Opens one entry. Answers whether the machine accepted it, so the dock can say so instead of doing nothing. */
    public static boolean launch(App app) {
        if (app == null || app.path() == null) return false;
        try {
            File target = new File(app.path());
            if (app.path().toLowerCase(Locale.ROOT).endsWith(".lnk") && java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(target);
                return true;
            }
            new ProcessBuilder(app.path()).directory(target.getParentFile()).start();
            return true;
        } catch (Exception e) {
            com.dsx.core.Log.warn("dock: could not open " + app.label() + " (" + app.path() + "): " + e.getMessage());
            return false;
        }
    }
}
