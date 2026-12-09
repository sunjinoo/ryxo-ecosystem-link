package com.dsx.profiles;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.core.Profile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Profiles on disk: one JSON file per profile under the application's data folder.
 *
 * Files are the record. Nothing is kept only in memory, so a profile survives a crash and can be
 * copied to another machine by hand.
 */
public final class ProfileStore {

    private ProfileStore() { }

    public static Path dir() { return AppPaths.root().resolve("profiles"); }

    public static List<Profile> list() {
        List<Profile> out = new ArrayList<>();
        Path dir = dir();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(p -> {
                try {
                    out.add(Profile.fromMap(Json.parseObject(new String(Files.readAllBytes(p), StandardCharsets.UTF_8))));
                } catch (Exception e) {
                    Log.warn("profile file unreadable: " + p + " - " + Log.describe(e));
                }
            });
        } catch (Exception e) {
            Log.error("profile folder unreadable", e);
        }
        out.sort(Comparator.comparing((Profile p) -> p.name == null ? "" : p.name.toLowerCase()));
        return out;
    }

    public static Path file(Profile p) { return dir().resolve(p.id + ".json"); }

    public static Path historyDir() { return dir().resolve("history"); }

    /** The state before a switch, kept so the previous configuration can be restored. Newest kept first, twelve at most. */
    public static Path saveHistory(Profile p) {
        try {
            Files.createDirectories(historyDir());
            p.id = "before-" + System.currentTimeMillis();
            p.name = p.name == null || p.name.isBlank() ? "Previous state" : p.name;
            Path f = historyDir().resolve(p.id + ".json");
            Files.write(f, Json.write(p.toMap()).getBytes(StandardCharsets.UTF_8));
            List<Path> all = new ArrayList<>();
            try (Stream<Path> s = Files.list(historyDir())) {
                s.filter(x -> x.getFileName().toString().endsWith(".json")).forEach(all::add);
            }
            all.sort(Comparator.comparingLong((Path x) -> x.toFile().lastModified()).reversed());
            for (int i = 12; i < all.size(); i++) Files.deleteIfExists(all.get(i));
            return f;
        } catch (Exception e) {
            Log.error("profile history write failed", e);
            return null;
        }
    }

    /** Previous states, newest first. */
    public static List<Profile> history() {
        List<Profile> out = new ArrayList<>();
        Path dir = historyDir();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(p -> {
                try {
                    out.add(Profile.fromMap(Json.parseObject(new String(Files.readAllBytes(p), StandardCharsets.UTF_8))));
                } catch (Exception e) {
                    Log.warn("profile history unreadable: " + p);
                }
            });
        } catch (Exception e) {
            Log.error("profile history folder unreadable", e);
        }
        out.sort(Comparator.comparingLong((Profile p) -> p.savedAt).reversed());
        return out;
    }

    public static Path save(Profile p) {
        try {
            Files.createDirectories(dir());
            Path f = file(p);
            Files.write(f, Json.write(p.toMap()).getBytes(StandardCharsets.UTF_8));
            return f;
        } catch (Exception e) {
            Log.error("profile save failed", e);
            return null;
        }
    }

    public static boolean delete(Profile p) {
        try {
            return Files.deleteIfExists(file(p));
        } catch (Exception e) {
            Log.error("profile delete failed", e);
            return false;
        }
    }

    /** Writes a profile somewhere the user chose, as the same JSON the store keeps. */
    public static void exportTo(Profile p, Path target) throws Exception {
        Files.write(target, Json.write(p.toMap()).getBytes(StandardCharsets.UTF_8));
    }

    /** Reads a profile back from a file the user chose. The id is replaced so it cannot overwrite another. */
    public static Profile importFrom(Path source) throws Exception {
        Profile p = Profile.fromMap(Json.parseObjectStrict(new String(Files.readAllBytes(source), StandardCharsets.UTF_8)));
        p.id = "profile-" + (System.currentTimeMillis() % 1000000);
        return p;
    }
}
