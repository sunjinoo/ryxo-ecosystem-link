package com.dsx.platform;

import com.dsx.core.PlatformInfo;

import java.nio.file.Path;

/** Any other operating system: every operation states that it is unavailable instead of pretending. */
public final class UnsupportedAdapter implements PlatformAdapter {

    @Override public String id() { return "unsupported"; }

    @Override public String label() { return PlatformInfo.OS_NAME; }

    @Override public PlatformInfo.Support support(String capability) { return PlatformInfo.capability(capability); }

    @Override public Result setWallpaper(Path image, String fit) {
        return new Result(false, "Wallpaper is not supported on " + PlatformInfo.OS_NAME);
    }

    @Override public String currentWallpaper() { return "unknown"; }

    @Override public String autostartMethod() { return "unsupported on this platform"; }

    @Override public Path autostartEntry() { return null; }

    @Override public Result enableAutostart(String launchCommand) {
        return new Result(false, "This platform has no autostart mechanism the app can write to.");
    }

    @Override public Result disableAutostart() {
        return new Result(false, "This platform has no autostart mechanism the app can write to.");
    }
}
