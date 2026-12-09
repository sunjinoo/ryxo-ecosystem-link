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
        boolean ok = User32.INSTANCE.SystemParametersInfoW(SPI_SETDESKWALLPAPER, 0,
                new WString(image.toAbsolutePath().toString()), SPIF_UPDATEINIFILE | SPIF_SENDCHANGE);
        return ok
                ? new Result(true, "Wallpaper set through SystemParametersInfo (fit=" + fit + ")")
                : new Result(false, "Windows rejected the wallpaper change (SystemParametersInfo returned false)");
    }

    @Override public String currentWallpaper() { return "read-back not available on this platform"; }

    @Override public String autostartMethod() { return "Startup folder entry"; }

    @Override public Path autostartEntry() {
        String appData = System.getenv("APPDATA");
        String base = appData == null ? System.getProperty("user.home") : appData;
        return Paths.get(base, "Microsoft", "Windows", "Start Menu", "Programs", "Startup", "Ryxo.cmd");
    }

    @Override public Result enableAutostart(String launchCommand) {
        Path p = autostartEntry();
        try {
            Files.createDirectories(p.getParent());
            List<String> lines = new ArrayList<>(Arrays.asList(
                    "@echo off",
                    "rem Ryxo - written by the app's Start with system setting",
                    "start \"\" " + launchCommand + " --tray"));
            Files.write(p, lines, StandardCharsets.UTF_8);
            if (!Files.isRegularFile(p) || Files.size(p) == 0) {
                return new Result(false, "The entry file did not survive the write.", p);
            }
            return new Result(true, "Entry written: " + p + " (takes effect at the next sign-in)", p);
        } catch (Exception e) {
            Log.error("autostart enable failed", e);
            return new Result(false, "Could not write the entry: " + e.getMessage(), p);
        }
    }

    @Override public Result disableAutostart() {
        Path p = autostartEntry();
        try {
            boolean removed = Files.deleteIfExists(p);
            return new Result(true, removed ? "Entry removed: " + p : "There was no entry to remove at " + p, p);
        } catch (Exception e) {
            Log.error("autostart disable failed", e);
            return new Result(false, "Could not remove the entry: " + e.getMessage(), p);
        }
    }
}
