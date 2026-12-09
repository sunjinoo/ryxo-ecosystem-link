package com.dsx.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Restore points for application configuration: settings plus every user theme. */
public final class BackupService {
    public static final class Point {
        public final String id;
        public final String label;
        public final LocalDateTime at;
        public final Path dir;
        public Point(String id, String label, LocalDateTime at, Path dir) { this.id = id; this.label = label; this.at = at; this.dir = dir; }
        public String describe() { return at.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " - " + label; }
    }

    private BackupService() { }

    public static Point create(String label) throws IOException {
        Path root = AppPaths.backups();
        Files.createDirectories(root);
        String id = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path dir = root.resolve(id);
        Files.createDirectories(dir);
        Path settings = AppPaths.settingsFile();
        if (Files.exists(settings)) Files.copy(settings, dir.resolve("settings.json"), StandardCopyOption.REPLACE_EXISTING);
        Path themes = AppPaths.themes();
        if (Files.isDirectory(themes)) {
            Path td = dir.resolve("themes");
            Files.createDirectories(td);
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(themes, "*.json")) {
                for (Path p : ds) Files.copy(p, td.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        String meta = Json.write(new java.util.LinkedHashMap<String, Object>() {{
            put("id", id);
            put("label", label);
            put("at", LocalDateTime.now().toString());
        }});
        Files.write(dir.resolve("meta.json"), meta.getBytes(StandardCharsets.UTF_8));
        Log.info("restore point created: " + id + " (" + label + ") at " + dir);
        return new Point(id, label, LocalDateTime.now(), dir);
    }

    public static List<Point> list() {
        List<Point> out = new ArrayList<>();
        Path root = AppPaths.backups();
        if (!Files.isDirectory(root)) return out;
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(root)) {
            for (Path p : ds) {
                if (!Files.isDirectory(p)) continue;
                Path meta = p.resolve("meta.json");
                String label = "restore point";
                LocalDateTime at = LocalDateTime.now();
                try {
                    var m = Json.parseObject(new String(Files.readAllBytes(meta), StandardCharsets.UTF_8));
                    label = Json.str(m, "label", label);
                    at = LocalDateTime.parse(Json.str(m, "at", at.toString()));
                } catch (Exception ignored) { }
                out.add(new Point(p.getFileName().toString(), label, at, p));
            }
        } catch (IOException e) {
            Log.error("listing restore points failed", e);
        }
        out.sort(Comparator.comparing((Point p) -> p.at).reversed());
        return out;
    }

    /** The outcome of a restore: whether it happened, and what it refused to do and why. */
    public static final class Restore {
        public final boolean ok;
        public final java.util.List<String> problems;
        public final String message;
        Restore(boolean ok, java.util.List<String> problems, String message) {
            this.ok = ok; this.problems = problems; this.message = message;
        }
    }

    /**
     * Checks a restore point before anything is copied: if the settings it carries name a skin this build
     * does not have, the restore is refused and the current configuration is left exactly as it is.
     */
    public static java.util.List<String> problems(Point p) {
        java.util.List<String> out = new java.util.ArrayList<>();
        Path settings = p.dir.resolve("settings.json");
        if (!Files.isRegularFile(settings)) {
            out.add("The restore point has no settings file.");
            return out;
        }
        try {
            Map<String, Object> map = Json.parseObject(new String(Files.readAllBytes(settings), java.nio.charset.StandardCharsets.UTF_8));
            Object theme = map.get("ui") instanceof Map ? ((Map<?, ?>) map.get("ui")).get("theme") : null;
            Object base = map.get("ui") instanceof Map ? ((Map<?, ?>) map.get("ui")).get("themeBase") : null;
            if (theme != null && !com.dsx.theme.Themes.exists(String.valueOf(theme))) {
                out.add("The skin it restores (" + theme + ") is not in this build.");
            }
            if (base != null && !com.dsx.theme.Themes.exists(String.valueOf(base))) {
                out.add("The skin its arrangement stands on (" + base + ") is not in this build.");
            }
            Path themes = p.dir.resolve("themes");
            if (Files.isDirectory(themes)) {
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(themes, "*.json")) {
                    for (Path f : ds) {
                        try {
                            Json.parseObject(new String(Files.readAllBytes(f), java.nio.charset.StandardCharsets.UTF_8));
                        } catch (Exception e) {
                            out.add("One of its theme files cannot be read: " + f.getFileName());
                        }
                    }
                }
            }
        } catch (Exception e) {
            out.add("Its settings file cannot be read: " + Log.describe(e));
        }
        return out;
    }

    /** Restores settings and themes from a point, after checking it. Nothing is copied when the check fails. */
    public static Restore restore(Point p) {
        java.util.List<String> problems = problems(p);
        if (!problems.isEmpty()) {
            Log.warn("restore refused: " + String.join("; ", problems));
            return new Restore(false, problems, "Nothing was restored. " + String.join(" ", problems));
        }
        try {
            Path settings = p.dir.resolve("settings.json");
            if (Files.exists(settings)) Files.copy(settings, AppPaths.settingsFile(), StandardCopyOption.REPLACE_EXISTING);
            Path themes = p.dir.resolve("themes");
            if (Files.isDirectory(themes)) {
                Files.createDirectories(AppPaths.themes());
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(themes, "*.json")) {
                    for (Path f : ds) Files.copy(f, AppPaths.themes().resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
            Log.info("restore point applied: " + p.id);
            return new Restore(true, java.util.List.of(), "Restored from " + p.label + ".");
        } catch (Exception e) {
            Log.error("restore failed", e);
            return new Restore(false, java.util.List.of(Log.describe(e)), "The restore failed: " + Log.describe(e));
        }
    }
}
