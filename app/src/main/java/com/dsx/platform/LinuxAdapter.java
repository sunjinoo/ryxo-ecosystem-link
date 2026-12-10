package com.dsx.platform;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Linux integration.
 *
 * Wallpaper goes through GNOME's gsettings schema, which is the interface the desktop actually reads.
 * Start-with-the-system is a freedesktop autostart entry, which GNOME, KDE, XFCE and Cinnamon all read.
 * Neither is portable beyond those desktops, so an unsupported desktop gets a stated failure, not a
 * silent no-op.
 */
public final class LinuxAdapter implements PlatformAdapter {

    @Override public String id() { return "linux"; }

    @Override public String label() { return "Linux"; }

    @Override public PlatformInfo.Support support(String capability) { return PlatformInfo.capability(capability); }

    @Override public Result setWallpaper(Path image, String fit) {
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

    @Override public String currentWallpaper() {
        try {
            Process p = new ProcessBuilder("gsettings", "get", "org.gnome.desktop.background", "picture-uri")
                    .redirectErrorStream(true).start();
            p.waitFor(5, TimeUnit.SECONDS);
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = r.readLine();
                return line == null ? "unknown" : line.replace("'", "").replace("file://", "");
            }
        } catch (Exception e) {
            Log.debug("wallpaper read-back failed: " + Log.describe(e));
            return "unknown";
        }
    }

    @Override public String autostartMethod() { return com.dsx.i18n.T.t("freedesktop autostart entry"); }

    @Override public Path autostartEntry() {
        String xdg = System.getenv("XDG_CONFIG_HOME");
        String base = xdg == null ? System.getProperty("user.home") + "/.config" : xdg;
        return Paths.get(base, "autostart", "ryxo.desktop");
    }

    @Override public Result enableAutostart(String launchCommand) {
        Path p = autostartEntry();
        try {
            Files.createDirectories(p.getParent());
            String entry = "[Desktop Entry]\n"
                    + "Type=Application\n"
                    + "Name=Ryxo\n"
                    + "Comment=Desktop customisation, metrics and theming\n"
                    + "Exec=" + launchCommand + "\n"
                    + "Terminal=false\n"
                    + "X-GNOME-Autostart-enabled=true\n"
                    + "Categories=Utility;\n";
            Files.write(p, entry.getBytes(StandardCharsets.UTF_8));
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
