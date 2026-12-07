package com.dsx.desktop;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Sets the desktop wallpaper through the real platform mechanism.
 * Windows: SystemParametersInfoW plus the registry values Explorer reads for fit mode.
 * Linux: GNOME gsettings. macOS: System Events through osascript.
 * Anywhere else it reports that it is unsupported instead of pretending.
 */
public final class WallpaperService {

    public static final class Result {
        public final boolean ok;
        public final String message;
        public Result(boolean ok, String message) { this.ok = ok; this.message = message; }
    }

    private interface User32 extends Library {
        User32 INSTANCE = Native.load("user32", User32.class);
        boolean SystemParametersInfoW(int action, int param, WString value, int winIni);
    }

    private static final int SPI_SETDESKWALLPAPER = 20;
    private static final int SPIF_UPDATEINIFILE = 0x01;
    private static final int SPIF_SENDCHANGE = 0x02;

    private WallpaperService() { }

    public static boolean supported() {
        return PlatformInfo.capability("wallpaper.set") == PlatformInfo.Support.FULLY_SUPPORTED
                || PlatformInfo.capability("wallpaper.set") == PlatformInfo.Support.PARTIALLY_SUPPORTED;
    }

    public static Result apply(Path image, String fit) {
        if (image == null || !Files.isRegularFile(image)) {
            return new Result(false, "That file does not exist: " + image);
        }
        try {
            if (PlatformInfo.WINDOWS) return applyWindows(image, fit);
            if (PlatformInfo.LINUX) return applyLinux(image, fit);
            if (PlatformInfo.MAC) return applyMac(image, fit);
            return new Result(false, "Wallpaper is not supported on " + PlatformInfo.OS_NAME);
        } catch (Throwable t) {
            Log.error("wallpaper apply failed", t);
            return new Result(false, "Wallpaper change failed: " + Log.describe(t));
        }
    }

    private static Result applyWindows(Path image, String fit) {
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

    private static Result applyLinux(Path image, String fit) {
        String uri = image.toAbsolutePath().toUri().toString();
        List<String> errors = new ArrayList<>();
        boolean any = run(List.of("gsettings", "set", "org.gnome.desktop.background", "picture-uri", uri), errors);
        any |= run(List.of("gsettings", "set", "org.gnome.desktop.background", "picture-uri-dark", uri), errors);
        String mode;
        switch (fit == null ? "fill" : fit) {
            case "fit": mode = "scaled"; break;
            case "stretch": mode = "stretched"; break;
            case "center": mode = "centered"; break;
            case "tile": mode = "wallpaper"; break;
            default: mode = "zoom";
        }
        run(List.of("gsettings", "set", "org.gnome.desktop.background", "picture-options", mode), errors);
        if (any) return new Result(true, "Wallpaper set through GNOME gsettings (fit=" + fit + ")");
        return new Result(false, "This desktop environment has no supported wallpaper interface"
                + (errors.isEmpty() ? "" : " (" + errors.get(0) + ")"));
    }

    private static Result applyMac(Path image, String fit) {
        String script = "tell application \"System Events\" to set picture of every desktop to POSIX file \""
                + image.toAbsolutePath() + "\"";
        List<String> errors = new ArrayList<>();
        boolean ok = run(List.of("osascript", "-e", script), errors);
        return ok ? new Result(true, "Wallpaper set through System Events")
                : new Result(false, "osascript refused: " + errors);
    }

    public static String current() {
        try {
            if (PlatformInfo.LINUX) {
                Process p = new ProcessBuilder("gsettings", "get", "org.gnome.desktop.background", "picture-uri")
                        .redirectErrorStream(true).start();
                p.waitFor(5, TimeUnit.SECONDS);
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line = r.readLine();
                    return line == null ? "unknown" : line.replace("'", "").replace("file://", "");
                }
            }
            if (PlatformInfo.WINDOWS) return "read-back not implemented on Windows in this build";
            if (PlatformInfo.MAC) return "read-back not implemented on macOS in this build";
        } catch (Exception e) {
            Log.debug("wallpaper read-back failed: " + Log.describe(e));
        }
        return "unknown";
    }

    private static boolean run(List<String> cmd, List<String> errors) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                StringBuilder b = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) b.append(line).append(' ');
                out = b.toString().trim();
            }
            boolean done = p.waitFor(8, TimeUnit.SECONDS);
            if (!done || p.exitValue() != 0) {
                if (!out.isEmpty()) errors.add(out);
                return false;
            }
            return true;
        } catch (Exception e) {
            errors.add(Log.describe(e));
            return false;
        }
    }
}
