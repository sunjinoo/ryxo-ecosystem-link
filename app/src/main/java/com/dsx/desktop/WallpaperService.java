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

    /**
     * What the last attempt actually did. The layer announces that the theme background is the desktop wallpaper, and a
     * line that announces an intention next to no result is unreadable: this is what that announcement refers to.
     */
    private static volatile String lastOutcome = "no wallpaper change attempted yet";

    public static String lastOutcome() { return lastOutcome; }

    private WallpaperService() { }

    public static boolean supported() {
        return Platforms.current().support("wallpaper.set") == com.dsx.core.PlatformInfo.Support.FULLY_SUPPORTED
                || Platforms.current().support("wallpaper.set") == com.dsx.core.PlatformInfo.Support.PARTIALLY_SUPPORTED;
    }

    public static Result apply(Path image, String fit) {
        if (image == null || !Files.isRegularFile(image)) {
            lastOutcome = "nothing to set: " + image + " is not a file";
            return new Result(false, "That file does not exist: " + image);
        }
        try {
            PlatformAdapter.Result r = Platforms.current().setWallpaper(image, fit);
            lastOutcome = (r.ok ? "set " : "refused ") + image + " (fit=" + fit + "): " + r.message;
            return new Result(r.ok, r.message);
        } catch (Throwable t) {
            Log.error("wallpaper apply failed", t);
            lastOutcome = "failed: " + Log.describe(t);
            return new Result(false, "Wallpaper change failed: " + Log.describe(t));
        }
    }

    /** Where the wallpaper RYXO found is kept while RYXO is showing its own. */
    private static Path backupFile() {
        return com.dsx.core.AppPaths.root().resolve("wallpaper-backup.txt");
    }

    /** True while RYXO is holding a wallpaper it has not handed back yet, including after a crash. */
    public static boolean owed() {
        return Files.isRegularFile(backupFile());
    }

    /**
     * Shows the theme's background as the real desktop wallpaper, keeping the one that was there first. The previous
     * wallpaper is written down once, before the first change, so a crash leaves enough behind to put it back on the
     * next start rather than losing the buyer's own picture.
     */
    public static Result takeOwnership(Path image, String fit) {
        if (!owed()) save();
        return apply(image, fit);
    }

    private static void save() {
        try {
            String state = Platforms.current().wallpaperState();
            if (state == null || state.isBlank()) {
                Log.warn("wallpaper: this platform would not say what the wallpaper is, so nothing was saved");
                return;
            }
            Files.writeString(backupFile(), state, java.nio.charset.StandardCharsets.UTF_8);
            Log.info("wallpaper: saved the wallpaper that was there, so it can be handed back");
        } catch (Exception e) {
            Log.warn("wallpaper: could not save the previous wallpaper: " + Log.describe(e));
        }
    }

    /** Puts back the wallpaper RYXO found, and forgets it. Nothing happens when RYXO is not holding one. */
    public static Result restorePrevious() {
        if (!owed()) {
            lastOutcome = "nothing to put back: RYXO is not holding a wallpaper";
            return new Result(false, "RYXO is not holding a wallpaper");
        }
        try {
            String state = Files.readString(backupFile(), java.nio.charset.StandardCharsets.UTF_8);
            PlatformAdapter.Result r = Platforms.current().restoreWallpaperState(state);
            if (r.ok) {
                Files.deleteIfExists(backupFile());
                Log.info("wallpaper: " + r.message);
            }
            lastOutcome = (r.ok ? "put back " : "could not put back ") + state.split("\n")[0] + ": " + r.message;
            return new Result(r.ok, r.message);
        } catch (Exception e) {
            Log.warn("wallpaper: could not put the previous wallpaper back: " + Log.describe(e));
            return new Result(false, "could not put the previous wallpaper back: " + Log.describe(e));
        }
    }

    /**
     * The theme's own background as a file the system can be pointed at. The images ship inside the package, and the
     * wallpaper API takes a path, so the one that is asked for is written out once and reused.
     */
    public static Path themeBackground(String key) {
        if (key == null || key.isBlank()) return null;
        Path dir = com.dsx.core.AppPaths.root().resolve("wallpapers");
        Path out = dir.resolve(key + ".jpg");
        if (Files.isRegularFile(out)) return out;
        try (java.io.InputStream in = WallpaperService.class.getResourceAsStream("/backgrounds/" + key + ".jpg")) {
            if (in == null) {
                Log.warn("wallpaper: the package has no background called " + key);
                return null;
            }
            Files.createDirectories(dir);
            Files.copy(in, out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return out;
        } catch (Exception e) {
            Log.warn("wallpaper: could not write the theme background out: " + Log.describe(e));
            return null;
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
