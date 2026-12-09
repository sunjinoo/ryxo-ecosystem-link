package com.dsx.desktop;

import com.dsx.core.Log;
import com.dsx.platform.PlatformAdapter;
import com.dsx.platform.Platforms;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Sets the desktop wallpaper through the real platform mechanism.
 *
 * The mechanism itself lives in the platform adapter for the operating system this process runs on:
 * Windows uses SystemParametersInfoW plus the registry values Explorer reads for the fit mode, Linux
 * uses GNOME gsettings, macOS uses System Events. Anywhere else it reports that it is unsupported
 * instead of pretending.
 */
public final class WallpaperService {

    public static final class Result {
        public final boolean ok;
        public final String message;
        public Result(boolean ok, String message) { this.ok = ok; this.message = message; }
    }

    private WallpaperService() { }

    public static boolean supported() {
        return Platforms.current().support("wallpaper.set") == com.dsx.core.PlatformInfo.Support.FULLY_SUPPORTED
                || Platforms.current().support("wallpaper.set") == com.dsx.core.PlatformInfo.Support.PARTIALLY_SUPPORTED;
    }

    public static Result apply(Path image, String fit) {
        if (image == null || !Files.isRegularFile(image)) {
            return new Result(false, "That file does not exist: " + image);
        }
        try {
            PlatformAdapter.Result r = Platforms.current().setWallpaper(image, fit);
            return new Result(r.ok, r.message);
        } catch (Throwable t) {
            Log.error("wallpaper apply failed", t);
            return new Result(false, "Wallpaper change failed: " + Log.describe(t));
        }
    }

    public static String current() {
        try {
            return Platforms.current().currentWallpaper();
        } catch (Exception e) {
            Log.debug("wallpaper read-back failed: " + Log.describe(e));
            return "unknown";
        }
    }
}
