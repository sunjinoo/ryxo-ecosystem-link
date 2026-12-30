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

    /**
     * True while RYXO is holding a wallpaper it has not handed back yet, including after a crash.
     *
     * A backup that records one of our own backgrounds is not the buyer's picture: it is the mark of a run that recorded
     * ours by mistake. It counts as absent, so nothing tries to hand it back, and {@link #takeOwnership} drops it.
     */
    public static boolean owed() {
        if (!Files.isRegularFile(backupFile())) return false;
        return !backupRecordsOurs();
    }

    /** True when the backup on disk records a wallpaper path inside our own wallpapers folder. */
    static boolean backupRecordsOurs() {
        try {
            String state = Files.readString(backupFile(), java.nio.charset.StandardCharsets.UTF_8);
            return ours(state.split("\n")[0].trim());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Shows the theme's background as the real desktop wallpaper, keeping the one that was there first. The previous
     * wallpaper is written down once, before the first change, so a crash leaves enough behind to put it back on the
     * next start rather than losing the buyer's own picture.
     */
    public static Result takeOwnership(Path image, String fit) {
        // A backup holding one of our own backgrounds is deleted here rather than left to block every later save: it is
        // not the buyer's wallpaper, so nothing is lost by it, and the machine heals itself instead of needing a hand.
        if (Files.isRegularFile(backupFile()) && backupRecordsOurs()) {
            try {
                Files.deleteIfExists(backupFile());
                Log.warn("wallpaper: the saved wallpaper was one RYXO wrote itself, so it was dropped; the desktop as it"
                        + " is now is what gets saved instead");
            } catch (Exception e) {
                Log.warn("wallpaper: could not drop a backup that holds our own background: " + Log.describe(e));
            }
        }
        if (!owed()) save();
        return apply(image, fit);
    }

    /** True when a wallpaper path is one RYXO wrote itself, so there is nothing of the buyer's in it to keep. */
    public static boolean ours(String path) {
        if (path == null || path.isBlank()) return false;
        try {
            Path mine = com.dsx.core.AppPaths.root().resolve("wallpapers").toAbsolutePath().normalize();
            Path p = Path.of(path.trim()).toAbsolutePath().normalize();
            return p.startsWith(mine);
        } catch (Exception e) {
            return false;
        }
    }

    private static void save() {
        try {
            String state = Platforms.current().wallpaperState();
            if (state == null || state.isBlank()) {
                Log.warn("wallpaper: this platform would not say what the wallpaper is, so nothing was saved");
                return;
            }
            // A second apply must never record RYXO's own picture as "what was there": if the desktop is already showing
            // one of ours, there is nothing of the buyer's to save, and the backup that is there is left alone.
            String current = state.split("\n")[0].trim();
            if (ours(current)) {
                Log.info("wallpaper: the desktop is showing a background RYXO set itself, so there is nothing of the"
                        + " buyer's to save; any backup already written is left as it is");
                return;
            }
            Files.writeString(backupFile(), state, java.nio.charset.StandardCharsets.UTF_8);
            Log.info("wallpaper: saved the wallpaper that was there, so it can be handed back: " + current);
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
            String recorded = state.split("\n")[0].trim();
            PlatformAdapter.Result r = Platforms.current().restoreWallpaperState(state);
            // The backup is only forgotten when the restore really happened and really pointed at something that is not
            // ours. A backup holding our own picture is kept, because deleting it would claim the buyer's was handed
            // back when his was never in it.
            if (r.ok && !ours(recorded)) {
                Files.deleteIfExists(backupFile());
                Log.info("wallpaper: " + r.message);
            } else if (r.ok) {
                Log.warn("wallpaper: the restore pointed at a background RYXO wrote itself (" + recorded + "), so the"
                        + " backup is kept rather than treated as the buyer's own picture handed back");
            }
            lastOutcome = (r.ok ? "put back " : "could not put back ") + recorded + ": " + r.message;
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

    /** The marker that says a wallpaper change is waiting to be kept. Written before the change is made. */
    private static Path pendingFile() {
        return com.dsx.core.AppPaths.root().resolve("wallpaper-pending.txt");
    }

    /** Marks a change as waiting, before anything is written, so an interrupted session can always be undone. */
    public static void markPending() {
        try {
            Files.writeString(pendingFile(), String.valueOf(System.currentTimeMillis()),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.warn("wallpaper: could not write the pending marker: " + Log.describe(e));
        }
    }

    /** True while a wallpaper change is waiting for the person to keep it. */
    public static boolean hasPending() {
        return Files.isRegularFile(pendingFile());
    }

    /** The change is kept: the marker goes, and the saved wallpaper stays so it can still be handed back. */
    public static void confirmPending() {
        try {
            Files.deleteIfExists(pendingFile());
        } catch (Exception e) {
            Log.warn("wallpaper: could not clear the pending marker: " + Log.describe(e));
        }
    }

    /** The countdown ran out: the wallpaper that was there goes back, and the pending change is forgotten. */
    public static Result revertPending() {
        confirmPending();
        return restorePrevious();
    }

    /**
     * Called once when the application starts. A marker here means the last session ended - a crash, a kill, a machine
     * switched off - while a wallpaper change was still waiting to be kept, so the previous picture goes back before
     * the person sees anything.
     */
    public static void recoverAtStartup() {
        if (!hasPending()) return;
        Log.warn("wallpaper: a change from the last session was never kept; putting the previous wallpaper back");
        revertPending();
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
