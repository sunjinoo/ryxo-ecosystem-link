package com.dsx.launcher;

import com.dsx.core.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/**
 * Finds the applications this machine already has. Nothing is bundled and nothing is downloaded: the launcher
 * reads the same desktop entry files, shortcuts and bundles the operating system itself uses.
 *
 * The parsing is separate from the scanning so it can be checked from a terminal with a fixed set of files,
 * and the scanning is separate from launching so a list can be built without starting anything.
 */
public final class LauncherIndex {

    private LauncherIndex() { }

    /** Where each system keeps its application entries. */
    public static List<Path> defaultDirs() {
        // a capture run, or a test, can point the reader at one folder; nothing else changes about how it reads
        String override = com.dsx.core.BuildFlags.testProperty("dsx.launcherDirs", "");
        if (!override.isBlank()) {
            List<Path> out = new ArrayList<>();
            for (String part : override.split(java.io.File.pathSeparator)) if (!part.isBlank()) out.add(Paths.get(part));
            return out;
        }
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home", "");
        List<Path> dirs = new ArrayList<>();
        if (os.contains("win")) {
            String programData = System.getenv("PROGRAMDATA");
            String appData = System.getenv("APPDATA");
            if (programData != null) dirs.add(Paths.get(programData, "Microsoft", "Windows", "Start Menu", "Programs"));
            if (appData != null) dirs.add(Paths.get(appData, "Microsoft", "Windows", "Start Menu", "Programs"));
        } else if (os.contains("mac")) {
            dirs.add(Paths.get("/Applications"));
            dirs.add(Paths.get(home, "Applications"));
            dirs.add(Paths.get("/System/Applications"));
        } else {
            dirs.add(Paths.get("/usr/share/applications"));
            dirs.add(Paths.get("/usr/local/share/applications"));
            dirs.add(Paths.get(home, ".local/share/applications"));
            dirs.add(Paths.get("/var/lib/flatpak/exports/share/applications"));
            dirs.add(Paths.get(home, ".local/share/flatpak/exports/share/applications"));
            dirs.add(Paths.get("/var/lib/snapd/desktop/applications"));
        }
        return dirs;
    }

    /** Every application the given folders describe, sorted by name, one entry per command. */
    public static List<AppEntry> scan(List<Path> dirs) {
        return scan(dirs, Long.MAX_VALUE, Integer.MAX_VALUE);
    }

    /**
     * The same scan, with a deadline and an entry budget, returning what it found so far.
     *
     * <p>The application directories are the machine's, not this app's data folder: a large or slow-mounted
     * /usr/share/applications used to be walked in full before the first pairing could be answered, because the cap on
     * what was kept did not bound what was walked. This bounds the walk itself. A truncated answer is a partial answer,
     * never "this desktop publishes nothing": the caller keeps what it found and the rest arrives from a later refresh.
     */
    public static List<AppEntry> scan(List<Path> dirs, long deadlineNanos, int entryBudget) {
        List<AppEntry> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Path dir : dirs) {
            if (dir == null || !Files.isDirectory(dir)) continue;
            if (System.nanoTime() > deadlineNanos || out.size() >= entryBudget) break;
            try (Stream<Path> s = Files.walk(dir, 4)) {
                java.util.Iterator<Path> it = s.filter(Files::isRegularFile).iterator();
                while (it.hasNext()) {
                    if (System.nanoTime() > deadlineNanos || out.size() >= entryBudget) break;
                    Path p = it.next();
                    String file = p.getFileName().toString().toLowerCase();
                    AppEntry e = null;
                    if (file.endsWith(".desktop")) e = fromDesktopFile(p);
                    else if (file.endsWith(".app")) e = new AppEntry(stripSuffix(p.getFileName().toString(), ".app"), "", p.toString(), "", "", "", p.toString());
                    else if (file.endsWith(".lnk") || file.endsWith(".url")) e = new AppEntry(stripSuffix(p.getFileName().toString(), file.substring(file.lastIndexOf('.'))), "", p.toString(), "", "", "", p.toString());
                    if (e != null && !e.name.isBlank() && seen.add(e.key())) out.add(e);
                }
            } catch (Exception ex) {
                Log.warn("launcher could not read " + dir + ": " + Log.describe(ex));
            }
        }
        out.sort(Comparator.comparing((AppEntry e) -> e.name.toLowerCase()));
        return out;
    }

    /** Reads one desktop entry. Returns null when the entry is hidden or says nothing usable. */
    public static AppEntry fromDesktopFile(Path file) {
        try {
            return parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), file.toString());
        } catch (Exception e) {
            Log.warn("desktop entry unreadable: " + file + " - " + Log.describe(e));
            return null;
        }
    }

    /**
     * Parses the [Desktop Entry] group of a desktop file. Only the group that describes the application is read;
     * actions and translations other than the plain keys are ignored, which is what a launcher list needs.
     */
    public static AppEntry parse(String content, String source) {
        if (content == null) return null;
        boolean inEntry = false;
        String name = "", exec = "", icon = "", comment = "", categories = "";
        boolean noDisplay = false, hidden = false;
        for (String raw : content.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("[")) { inEntry = line.equals("[Desktop Entry]"); continue; }
            if (!inEntry) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq).trim();
            String v = line.substring(eq + 1).trim();
            switch (k) {
                case "Name": if (name.isEmpty()) name = v; break;
                case "Exec": if (exec.isEmpty()) exec = cleanExec(v); break;
                case "Icon": if (icon.isEmpty()) icon = v; break;
                case "Comment": if (comment.isEmpty()) comment = v; break;
                case "Categories": if (categories.isEmpty()) categories = v; break;
                case "NoDisplay": noDisplay = "true".equalsIgnoreCase(v); break;
                case "Hidden": hidden = "true".equalsIgnoreCase(v); break;
                default: break;
            }
        }
        if (noDisplay || hidden || name.isBlank()) return null;
        if (exec.isBlank()) return null;
        return new AppEntry(name, exec, "", icon, comment, categories, source);
    }

    /** Drops the field codes a desktop file uses (%f, %U, ...) and the quoting around them. */
    public static String cleanExec(String exec) {
        if (exec == null) return "";
        String out = exec.replaceAll("%[fFuUdDnNickvm]", "").trim();
        return out.replaceAll("\\s+", " ");
    }

    /** Search by name, then by comment and category. Prefix matches come first, then word starts, then anything. */
    public static List<AppEntry> search(List<AppEntry> all, String query) {
        if (query == null || query.isBlank()) return new ArrayList<>(all);
        String q = query.toLowerCase().trim();
        List<AppEntry> prefix = new ArrayList<>(), word = new ArrayList<>(), contains = new ArrayList<>();
        for (AppEntry e : all) {
            String n = e.name.toLowerCase();
            if (n.startsWith(q)) { prefix.add(e); continue; }
            boolean atWord = false;
            for (String part : n.split("[\\s\\-_]+")) if (part.startsWith(q)) { atWord = true; break; }
            if (atWord) { word.add(e); continue; }
            if (n.contains(q) || e.comment.toLowerCase().contains(q) || e.categories.toLowerCase().contains(q)) contains.add(e);
        }
        List<AppEntry> out = new ArrayList<>(prefix);
        out.addAll(word);
        out.addAll(contains);
        return out;
    }

    /**
     * Starts an entry. Returns null on success, or a sentence saying what stopped it, so the caller can show it
     * instead of a control that looks like it worked.
     */
    public static String launch(AppEntry e) {
        if (e == null) return "There is no application to start.";
        try {
            if (!e.exec.isEmpty()) {
                List<String> cmd = new ArrayList<>();
                String os = System.getProperty("os.name", "").toLowerCase();
                if (os.contains("win")) { cmd.add("cmd.exe"); cmd.add("/c"); cmd.add(e.exec); }
                else { cmd.add("/bin/sh"); cmd.add("-c"); cmd.add(e.exec); }
                new ProcessBuilder(cmd).redirectErrorStream(true).start();
                return null;
            }
            if (!e.path.isEmpty()) {
                java.awt.Desktop desktop = java.awt.Desktop.isDesktopSupported() ? java.awt.Desktop.getDesktop() : null;
                if (desktop == null) return "This session cannot open files from here.";
                desktop.open(new java.io.File(e.path));
                return null;
            }
            return "This entry has neither a command nor a file to open.";
        } catch (IOException | UnsupportedOperationException ex) {
            Log.warn("launch failed for " + e.name + ": " + Log.describe(ex));
            return "Could not start " + e.name + ": " + Log.describe(ex);
        }
    }

    private static String stripSuffix(String name, String suffix) {
        return name.toLowerCase().endsWith(suffix.toLowerCase())
                ? name.substring(0, name.length() - suffix.length()) : name;
    }
}
