package com.dsx.platform;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Windows integration.
 *
 * Wallpaper: SystemParametersInfoW (SPI_SETDESKWALLPAPER) plus the two registry values Explorer reads
 * for the fit mode, because the API call alone leaves the previous fit in place.
 * Start-with-the-system: a .cmd in the per-user Startup folder, which is the mechanism the shell runs.
 *
 * This code is written against the documented Windows APIs and compiled on the build machine. It has
 * not been executed on Windows, and it is never reported as tested there.
 */
public final class WindowsAdapter implements PlatformAdapter {

    private interface User32 extends Library {
        User32 INSTANCE = Native.load("user32", User32.class);
        boolean SystemParametersInfoW(int action, int param, WString value, int winIni);
    }

    private static final int SPI_SETDESKWALLPAPER = 20;
    private static final int SPIF_UPDATEINIFILE = 0x01;
    private static final int SPIF_SENDCHANGE = 0x02;

    @Override public String id() { return "windows"; }

    @Override public String label() { return "Windows"; }

    @Override public PlatformInfo.Support support(String capability) { return PlatformInfo.capability(capability); }

    @Override public Result setWallpaper(Path image, String fit) {
        int style;
        int tile = 0;
        switch (fit == null ? "fill" : fit) {
            case "fit": style = 6; break;
            case "stretch": style = 2; break;
            case "center": style = 0; break;
            case "tile": style = 0; tile = 1; break;
            default: style = 10;
        }
        Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, "Control Panel\\Desktop", "WallpaperStyle", style);
        Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, "Control Panel\\Desktop", "TileWallpaper", tile);
        String path = image.toAbsolutePath().toString();
        boolean ok = User32.INSTANCE.SystemParametersInfoW(SPI_SETDESKWALLPAPER, 0,
                new WString(path), SPIF_UPDATEINIFILE | SPIF_SENDCHANGE);
        // What the call was handed and what it answered, in one line: a log that says only what we meant to do cannot be
        // told apart from a call the system refused, which is exactly how the last build announced the wallpaper and
        // changed nothing.
        int lastError = Native.getLastError();
        Log.info("wallpaper: SystemParametersInfoW(SPI_SETDESKWALLPAPER) path=" + path + " bytes=" + bytesOf(path)
                + " WallpaperStyle=" + style + " TileWallpaper=" + tile + " returned=" + ok + " GetLastError=" + lastError);
        return ok
                ? new Result(true, "SystemParametersInfo returned true, GetLastError " + lastError)
                : new Result(false, "SystemParametersInfo returned false, GetLastError " + lastError);
    }

    private static final String DESKTOP_KEY = "Control Panel\\Desktop";

    /**
     * The wallpaper Explorer is showing, read from the same registry value it reads. A percentage name in it
     * (%SystemRoot%\\web\\wallpaper\\...) is expanded, because that is what the value means.
     */
    @Override public String currentWallpaper() {
        try {
            String path = Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, "WallPaper");
            return path == null || path.isBlank() ? "none" : expand(path);
        } catch (Throwable t) {
            Log.warn("wallpaper: could not read the current wallpaper: " + Log.describe(t));
            return "unknown";
        }
    }

    /**
     * The wallpaper and the two values that place it. The path is read first and on its own: it is the thing that must
     * survive, and the two style values are cosmetic. This image stores WallpaperStyle and TileWallpaper as REG_SZ, and
     * reading them as numbers throws, which used to abort the whole read and lose the buyer's own picture on the very
     * first apply.
     */
    @Override public String wallpaperState() {
        String path;
        try {
            path = Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, "WallPaper");
        } catch (Throwable t) {
            Log.warn("wallpaper: could not read the current wallpaper path: " + Log.describe(t));
            return "";
        }
        if (path == null || path.isBlank()) {
            Log.warn("wallpaper: the registry holds no wallpaper path, so there is nothing of the buyer's to save");
            return "";
        }
        int style = registryInt("WallpaperStyle", 10);
        int tile = registryInt("TileWallpaper", 0);
        return path + "\n" + style + "\n" + tile;
    }

    /** A registry number that may have been stored as a string: read either form, and fall back when it is absent. */
    private static int registryInt(String name, int fallback) {
        try {
            return Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, name);
        } catch (Throwable notANumber) {
            // Not a REG_DWORD: read it as the text it is instead.
        }
        try {
            String text = Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, name);
            if (text != null && !text.isBlank()) return number(text.trim(), fallback);
        } catch (Throwable t) {
            Log.warn("wallpaper: could not read " + name + " at all, so " + fallback + " is assumed: " + Log.describe(t));
        }
        return fallback;
    }

    @Override public Result restoreWallpaperState(String state) {
        if (state == null || state.isBlank()) return new Result(false, "no saved wallpaper to put back");
        String[] parts = state.split("\n");
        String path = expand(parts[0].trim());
        int style = parts.length > 1 ? number(parts[1].trim(), 10) : 10;
        int tile = parts.length > 2 ? number(parts[2].trim(), 0) : 0;
        // The fit values are written as numbers, and a failure there must not stop the path going back: the picture is
        // the thing being restored, the fit mode is not.
        try {
            Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, "WallpaperStyle", style);
            Advapi32Util.registrySetIntValue(WinReg.HKEY_CURRENT_USER, DESKTOP_KEY, "TileWallpaper", tile);
        } catch (Throwable t) {
            Log.warn("wallpaper: could not write the fit values back, so only the picture was restored: " + Log.describe(t));
        }
        if (path.isEmpty() || path.equalsIgnoreCase("none")) {
            return new Result(true, "there was no wallpaper before RYXO, so none was put back");
        }
        boolean ok = User32.INSTANCE.SystemParametersInfoW(SPI_SETDESKWALLPAPER, 0, new WString(path),
                SPIF_UPDATEINIFILE | SPIF_SENDCHANGE);
        int lastError = Native.getLastError();
        Log.info("wallpaper: restore SystemParametersInfoW(SPI_SETDESKWALLPAPER) path=" + path + " bytes=" + bytesOf(path)
                + " WallpaperStyle=" + style + " TileWallpaper=" + tile + " returned=" + ok + " GetLastError=" + lastError);
        return ok ? new Result(true, "the wallpaper RYXO found is back (returned true, GetLastError " + lastError + ")")
                : new Result(false, "Windows rejected the restore of the previous wallpaper (returned false, GetLastError "
                        + lastError + ")");
    }

    /** Whether the file the system is being pointed at is really there, and how big: a missing image sets nothing. */
    private static String bytesOf(String path) {
        try {
            Path p = Paths.get(path);
            return Files.isRegularFile(p) ? String.valueOf(Files.size(p)) : "missing";
        } catch (Exception e) {
            return "unreadable";
        }
    }

    private static int number(String text, int fallback) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** A registry wallpaper path in the percentage form Windows writes, with the parts the system knows replaced. */
    private static String expand(String path) {
        String out = path;
        for (String name : new String[]{"SystemRoot", "windir", "USERPROFILE", "APPDATA", "PUBLIC"}) {
            String value = System.getenv(name);
            if (value != null) out = out.replace("%" + name + "%", value);
        }
        return out;
    }

    private static final String RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    private static final String RUN_VALUE = "Ryxo";

    @Override public String autostartMethod() { return com.dsx.i18n.T.t("Run key") + " (HKEY_CURRENT_USER\\" + RUN_KEY + ")"; }

    /**
     * The Startup-folder entry an earlier build wrote. It is no longer the mechanism: the per-user Run key is, so there
     * is one switch instead of two entries that both fired at login. The path stays here so that file gets cleaned up.
     */
    @Override public Path autostartEntry() {
        String appData = System.getenv("APPDATA");
        String base = appData == null ? System.getProperty("user.home") : appData;
        return Paths.get(base, "Microsoft", "Windows", "Start Menu", "Programs", "Startup", "Ryxo.cmd");
    }

    @Override public boolean autostartEnabled() {
        try {
            return Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE);
        } catch (Throwable t) {
            Log.warn("autostart: could not read the Run value: " + Log.describe(t));
            return false;
        }
    }

    @Override public String autostartDescribe() {
        try {
            if (!Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE)) {
                return com.dsx.i18n.T.t("Not set. Nothing runs at sign-in.");
            }
            return autostartMethod() + System.lineSeparator()
                    + Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE);
        } catch (Throwable t) {
            return autostartMethod() + " (unreadable: " + t.getMessage() + ")";
        }
    }

    @Override public Result enableAutostart(String launchCommand) {
        try {
            // A fresh profile may not have the Run key yet; writing a value into a key that is not there fails with
            // "file not found", which is the first thing a new user would hit when turning on start with Windows.
            if (!Advapi32Util.registryKeyExists(WinReg.HKEY_CURRENT_USER, RUN_KEY)) {
                Advapi32Util.registryCreateKey(WinReg.HKEY_CURRENT_USER, RUN_KEY);
                Log.info("autostart: the Run key was missing for this user and has been created");
            }
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE, launchCommand);
            String back = Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE);
            if (!launchCommand.equals(back)) {
                return new Result(false, "The Run value did not survive the write: " + back);
            }
            boolean cleaned = removeLegacyStartupEntry();
            return new Result(true, "Run value written for this user: " + RUN_VALUE + " -> " + back
                    + " (takes effect at the next sign-in)"
                    + (cleaned ? "; the old Startup-folder entry was removed" : ""));
        } catch (Throwable t) {
            Log.error("autostart enable failed", t);
            return new Result(false, "Could not write the Run value: " + t.getMessage());
        }
    }

    @Override public Result disableAutostart() {
        try {
            boolean removed = false;
            if (Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE)) {
                Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE);
                removed = !Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, RUN_VALUE);
            }
            boolean cleaned = removeLegacyStartupEntry();
            if (!removed && !cleaned) return new Result(true, "There was no entry to remove.");
            if (!removed) {
                return new Result(false, "The Run value is still there; the old Startup-folder entry was removed");
            }
            return new Result(true, "Run value removed"
                    + (cleaned ? "; the old Startup-folder entry was removed too" : ""));
        } catch (Throwable t) {
            Log.error("autostart disable failed", t);
            return new Result(false, "Could not remove the Run value: " + t.getMessage());
        }
    }

    /** Deletes the Startup-folder .cmd an earlier build wrote. Returns true when a file was removed. */
    private boolean removeLegacyStartupEntry() {
        Path p = autostartEntry();
        try {
            return Files.deleteIfExists(p);
        } catch (Exception e) {
            Log.warn("autostart: could not remove the old Startup entry " + p + ": " + e.getMessage());
            return false;
        }
    }
}
