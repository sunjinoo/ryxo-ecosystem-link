package com.dsx.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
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
        Point(String id, String label, LocalDateTime at, Path dir) { this.id = id; this.label = label; this.at = at; this.dir = dir; }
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

    /** Restores settings and themes from a point. Returns true when the copy succeeded. */
    public static boolean restore(Point p) {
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
            return true;
        } catch (Exception e) {
            Log.error("restore failed", e);
            return false;
        }
    }
}
