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
 * macOS integration: System Events for the wallpaper, a LaunchAgent for start-with-the-system.
 * Written from the documented mechanisms and compiled here; not executed on macOS.
 */
public final class MacAdapter implements PlatformAdapter {

    @Override public String id() { return "mac"; }

    @Override public String label() { return "macOS"; }

    @Override public PlatformInfo.Support support(String capability) { return PlatformInfo.capability(capability); }

    @Override public Result setWallpaper(Path image, String fit) {
        String script = "tell application \"System Events\" to set picture of every desktop to POSIX file \""
                + image.toAbsolutePath() + "\"";
        List<String> errors = new ArrayList<>();
        boolean ok = run(List.of("osascript", "-e", script), errors);
        return ok ? new Result(true, "Wallpaper set through System Events")
                : new Result(false, "osascript refused: " + errors);
    }

    @Override public String currentWallpaper() { return "read-back not available on this platform"; }

    @Override public String autostartMethod() { return "LaunchAgent"; }

    @Override public Path autostartEntry() {
        return Paths.get(System.getProperty("user.home"), "Library", "LaunchAgents", "com.ryxo.app.plist");
    }

    @Override public Result enableAutostart(String launchCommand) {
        Path p = autostartEntry();
        try {
            Files.createDirectories(p.getParent());
            String plist = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                    + "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n"
                    + "<plist version=\"1.0\"><dict>\n"
                    + "  <key>Label</key><string>com.ryxo.app</string>\n"
                    + "  <key>ProgramArguments</key><array><string>/bin/sh</string><string>-c</string><string>"
                    + escapeXml(launchCommand + " --tray") + "</string></array>\n"
                    + "  <key>RunAtLoad</key><true/>\n"
                    + "  <key>ProcessType</key><string>Interactive</string>\n"
                    + "</dict></plist>\n";
            Files.write(p, plist.getBytes(StandardCharsets.UTF_8));
            run("launchctl", "unload", p.toString());
            run("launchctl", "load", p.toString());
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
            run("launchctl", "unload", p.toString());
            return new Result(true, removed ? "Entry removed: " + p : "There was no entry to remove at " + p, p);
        } catch (Exception e) {
            Log.error("autostart disable failed", e);
            return new Result(false, "Could not remove the entry: " + e.getMessage(), p);
        }
    }

    private static void run(String... cmd) {
        try {
            new ProcessBuilder(cmd).redirectErrorStream(true).start().waitFor();
        } catch (Exception e) {
            Log.warn("autostart helper command failed: " + String.join(" ", cmd) + " - " + e.getMessage());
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

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
