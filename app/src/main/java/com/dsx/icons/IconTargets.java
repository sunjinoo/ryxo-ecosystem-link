package com.dsx.icons;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Applies an icon to an application's own shortcut, and can put it back.
 *
 * <p>On Linux an application's icon lives in its {@code .desktop} file. Where the file belongs to the user we
 * edit that line and keep a byte-for-byte backup first. Where it belongs to the system (not writable) we write a
 * user-level override of the same name, which is how the desktop itself resolves the two, and restoring means
 * removing the override. Either way the original is untouched and the change can be undone.
 *
 * <p>Windows shortcuts are a different format; this class reports that plainly instead of pretending.
 */
public final class IconTargets {

    /** One application the user can put an icon on. */
    public static final class Target {
        public final Path file;
        public final String name;
        public final String icon;
        public final boolean writable;
        public final boolean override;

        Target(Path file, String name, String icon, boolean writable, boolean override) {
            this.file = file;
            this.name = name;
            this.icon = icon;
            this.writable = writable;
            this.override = override;
        }

        public String label() {
            // The state is copy and goes through the table; the application's own name does not, because it is a name.
            String state = override ? com.dsx.i18n.T.t("user override")
                    : (writable ? com.dsx.i18n.T.t("editable") : com.dsx.i18n.T.t("system, needs an override"));
            return name + "  -  " + state;
        }

        @Override public String toString() { return label(); }
    }

    private IconTargets() {
    }

    public static Path iconsDir() {
        return AppPaths.root().resolve("icons");
    }

    public static Path journalFile() {
        return AppPaths.root().resolve("icon-journal.json");
    }

    private static Path journalDir() {
        return AppPaths.root().resolve("icon-journal");
    }

    public static Path userApplications() {
        return Paths.get(System.getProperty("user.home"), ".local", "share", "applications");
    }

    /** Applications whose icon can be changed on this machine. Empty on platforms this does not cover yet. */
    public static List<Target> discover() {
        List<Target> out = new ArrayList<>();
        if (!isLinux()) return out;
        List<Path> dirs = new ArrayList<>();
        dirs.add(userApplications());
        dirs.add(Paths.get("/usr/share/applications"));
        dirs.add(Paths.get(System.getProperty("user.home"), "Desktop"));
        dirs.add(Paths.get(System.getProperty("user.home"), ".local", "share", "flatpak", "exports", "share", "applications"));

        for (Path dir : dirs) {
            if (!Files.isDirectory(dir)) continue;
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.desktop")) {
                for (Path f : stream) {
                    Map<String, String> kv = read(f);
                    if (kv == null) continue;
                    if (!"Application".equalsIgnoreCase(kv.getOrDefault("Type", "Application"))) continue;
                    String name = kv.getOrDefault("Name", f.getFileName().toString());
                    String icon = kv.getOrDefault("Icon", "");
                    boolean override = f.startsWith(userApplications())
                            && !Files.exists(Paths.get("/usr/share/applications").resolve(f.getFileName()));
                    boolean writable = Files.isWritable(f);
                    out.add(new Target(f, name, icon, writable, override));
                }
            } catch (IOException e) {
                System.err.println("icon targets: cannot read " + dir + " (" + e.getMessage() + ")");
            }
        }
        out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    /** Writes the design into the app's icon folder as both a PNG (for Linux) and a real ICO (for Windows). */
    public static Path writeFiles(IconDesign design, String slug) throws IOException {
        Path dir = iconsDir();
        Files.createDirectories(dir);
        String safe = slug.replaceAll("[^A-Za-z0-9._-]", "-");
        if (safe.isEmpty()) safe = "icon";
        Path ico = dir.resolve(safe + ".ico");
        IcoWriter.write(design, ico);
        javax.imageio.ImageIO.write(design.render(256), "png", dir.resolve(safe + ".png").toFile());
        return ico;
    }

    /**
     * Points one application at the icon. Returns a short sentence describing what was actually done, because
     * "edited", "overrode" and "not writable" are different outcomes and must not be reported as the same.
     */
    public static String apply(Target target, IconDesign design, String slug) throws IOException {
        if (!isLinux()) {
            throw new IOException("Applying an icon to an application is implemented for Linux .desktop entries. "
                    + "Windows shortcuts need the shell link API and are not done yet.");
        }
        Path ico = writeFiles(design, slug);
        Path png = ico.resolveSibling(slug.replaceAll("[^A-Za-z0-9._-]", "-") + ".png");

        Map<String, Object> journal = readJournal();
        List<Object> entries = Json.list(journal, "entries");
        if (entries == null) entries = new ArrayList<>();

        String outcome;
        Path written;
        if (Files.isWritable(target.file)) {
            Files.createDirectories(journalDir());
            Path backup = journalDir().resolve(target.file.getFileName().toString() + ".bak");
            Files.copy(target.file, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("file", target.file.toString());
            entry.put("backup", backup.toString());
            entry.put("kind", "edit");
            entry.put("originalIcon", target.icon);
            entry.put("at", java.time.Instant.now().toString());
            entries.add(entry);
            written = target.file;
            setIcon(target.file, png.toAbsolutePath().toString());
            outcome = "Icon set on " + target.file.getFileName() + ", original kept at " + backup.getFileName();
        } else {
            Path override = userApplications().resolve(target.file.getFileName());
            Files.createDirectories(userApplications());
            Map<String, String> kv = read(target.file);
            if (kv == null) throw new IOException("cannot read " + target.file);
            Files.copy(target.file, override, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            setIcon(override, png.toAbsolutePath().toString());
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("file", override.toString());
            entry.put("kind", "override");
            entry.put("originalIcon", target.icon);
            entry.put("at", java.time.Instant.now().toString());
            entries.add(entry);
            written = override;
            outcome = "The original belongs to the system, so a user override was written at " + override;
        }
        journal.put("entries", entries);
        writeJournal(journal);
        System.out.println("icon applied: " + written + " -> " + png);
        return outcome;
    }

    /** Undoes the last change made to this application, using the journal rather than a guess. */
    public static String restore(Target target) throws IOException {
        Map<String, Object> journal = readJournal();
        List<Object> entries = Json.list(journal, "entries");
        if (entries == null) return "Nothing to restore: no change was recorded for this application.";
        for (int i = entries.size() - 1; i >= 0; i--) {
            @SuppressWarnings("unchecked")
            Map<String, Object> e = (Map<String, Object>) entries.get(i);
            String file = Json.str(e, "file", "");
            if (!file.equals(target.file.toString())
                    && !file.equals(userApplications().resolve(target.file.getFileName()).toString())) continue;
            String kind = Json.str(e, "kind", "edit");
            if ("override".equals(kind)) {
                Files.deleteIfExists(Paths.get(file));
                entries.remove(i);
                journal.put("entries", entries);
                writeJournal(journal);
                return "Override removed: the system's own icon is back.";
            }
            Path backup = Paths.get(Json.str(e, "backup", ""));
            if (!Files.isRegularFile(backup)) return "The backup for this application is missing, so nothing was changed.";
            Files.copy(backup, Paths.get(file), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            entries.remove(i);
            journal.put("entries", entries);
            writeJournal(journal);
            return "Original file restored from " + backup.getFileName();
        }
        return "No recorded change for this application.";
    }

    /**
     * Whether an application's shortcut can be pointed at an icon on this platform.
     *
     * <p>Public because the page has to say the same thing the point of use does: on Windows it refuses, and a
     * subtitle that promises the shortcut anyway is the app contradicting itself in front of the person reading it.
     */
    public static boolean shortcutsWritable() {
        return isLinux();
    }

    private static boolean isLinux() {
        String os = System.getProperty("os.name", "").toLowerCase();
        return os.contains("linux") || os.contains("nux");
    }

    private static Map<String, String> read(Path file) {
        try {
            Map<String, String> kv = new LinkedHashMap<>();
            boolean inMain = false;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String t = line.trim();
                if (t.startsWith("[") && t.endsWith("]")) {
                    inMain = t.equals("[Desktop Entry]");
                    continue;
                }
                if (!inMain || t.isEmpty() || t.startsWith("#")) continue;
                int eq = t.indexOf('=');
                if (eq <= 0) continue;
                kv.putIfAbsent(t.substring(0, eq).trim(), t.substring(eq + 1).trim());
            }
            return kv;
        } catch (IOException e) {
            return null;
        }
    }

    /** Replaces only the Icon line in the main group, leaving every other byte of the file alone. */
    private static void setIcon(Path file, String iconPath) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        List<String> out = new ArrayList<>(lines.size() + 1);
        boolean inMain = false;
        boolean replaced = false;
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("[") && t.endsWith("]")) {
                if (inMain && !replaced) {
                    out.add("Icon=" + iconPath);
                    replaced = true;
                }
                inMain = t.equals("[Desktop Entry]");
                out.add(line);
                continue;
            }
            if (inMain && t.startsWith("Icon=")) {
                out.add("Icon=" + iconPath);
                replaced = true;
                continue;
            }
            out.add(line);
        }
        if (!replaced) out.add("Icon=" + iconPath);
        Files.write(file, out, StandardCharsets.UTF_8);
    }

    private static Map<String, Object> readJournal() {
        Path p = journalFile();
        try {
            if (Files.isRegularFile(p)) {
                Map<String, Object> m = Json.parseObject(new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
                if (m != null) return m;
            }
        } catch (Exception e) {
            System.err.println("icon journal unreadable, starting a new one (" + e.getMessage() + ")");
        }
        Map<String, Object> fresh = new LinkedHashMap<>();
        fresh.put("entries", new ArrayList<>());
        return fresh;
    }

    private static void writeJournal(Map<String, Object> journal) {
        try {
            Path p = journalFile();
            if (p.getParent() != null) Files.createDirectories(p.getParent());
            Files.write(p, Json.write(journal).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("could not write the icon journal (" + e.getMessage() + ")");
        }
    }
}
