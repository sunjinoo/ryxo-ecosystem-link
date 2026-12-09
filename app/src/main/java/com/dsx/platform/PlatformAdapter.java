package com.dsx.platform;

import com.dsx.core.PlatformInfo;

import java.nio.file.Path;

/**
 * One operating system's integration surface.
 *
 * The shared application core (themes, widgets, automation, profiles, storage, settings, interface)
 * must not contain "if this is Windows" branches. Each operating system gets an adapter that owns its
 * native mechanism, and the core asks the adapter for the operation by name. Everything an adapter
 * cannot do says so in the result instead of returning a success the system did not produce.
 *
 * An adapter is selected once, by the real operating system this process runs on. The presentation
 * flag (dsx.presentation=windows) changes what the interface shows, never which native calls are made:
 * calling a Windows API from a Linux process would fail, and pretending otherwise is exactly the kind
 * of unverified claim this project forbids.
 */
public interface PlatformAdapter {

    /** A result an adapter can return without inventing success. */
    final class Result {
        public final boolean ok;
        public final String message;
        public final Path path;

        public Result(boolean ok, String message) { this(ok, message, null); }

        public Result(boolean ok, String message, Path path) {
            this.ok = ok;
            this.message = message;
            this.path = path;
        }
    }

    /** Stable identifier: linux, windows, mac, unsupported. */
    String id();

    /** Human name of the operating system, for the interface and the journal. */
    String label();

    /** What this platform can do for one capability key, from the capability table. */
    PlatformInfo.Support support(String capability);

    /** Applies a wallpaper image through this platform's own mechanism. */
    Result setWallpaper(Path image, String fit);

    /** The wallpaper path the desktop currently reports, or an honest statement that it cannot be read. */
    String currentWallpaper();

    /** How start-with-the-system is implemented here. */
    String autostartMethod();

    /** The file the autostart entry lives in. */
    Path autostartEntry();

    /** Writes the autostart entry for the given launch command and reads it back. */
    Result enableAutostart(String launchCommand);

    /** Removes the autostart entry. */
    Result disableAutostart();
}
