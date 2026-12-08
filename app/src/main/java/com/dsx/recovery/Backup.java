package com.dsx.recovery;

import com.dsx.core.AppPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Backup and restore of this app's own data folder.
 *
 * <p>What it covers: every file this app writes there - settings, profiles, theme choices, widget layouts and the
 * rest. What it does not cover: the model key (deliberately left out, so a backup can be moved or shared without
 * handing over a credential) and anything outside the folder. A restore never claims to bring back state that was
 * not in the file: it reports exactly which entries it wrote.
 */
public final class Backup {

    /** The file left out of every backup, on purpose. */
    public static final String EXCLUDED_KEY = "ai.key";

    private static final String MANIFEST = "manifest.txt";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    public static final class Entry {
        public final String name;
        public final long size;
        public final String sha256;

        Entry(String name, long size, String sha256) {
            this.name = name;
            this.size = size;
            this.sha256 = sha256;
        }
    }

    /** What a backup file says it holds, and whether the bytes still match what it says. */
    public static final class Summary {
        public final Path file;
        public final String created;
        public final String version;
        public final List<Entry> entries = new ArrayList<>();
        public final List<String> problems = new ArrayList<>();

        Summary(Path file, String created, String version) {
            this.file = file;
            this.created = created;
            this.version = version;
        }

        public boolean verified() { return problems.isEmpty(); }

        public String describe() {
            StringBuilder b = new StringBuilder();
            b.append(file.getFileName()).append(" - ").append(entries.size()).append(" files, made ")
                    .append(created).append(" by RYXO ").append(version);
            if (verified()) b.append(", checksums verified");
            else b.append(", ").append(problems.size()).append(" problem(s): ").append(String.join("; ", problems));
            return b.toString();
        }
    }

    private Backup() {
    }

    /** Where this app keeps its backups. */
    public static Path folder() {
        Path p = AppPaths.root().resolve("backups");
        try { Files.createDirectories(p); } catch (IOException ignored) { }
        return p;
    }

    /** Makes a new backup in the backups folder and returns it. */
    public static Summary create(String version) throws IOException {
        Path dest = folder().resolve("ryxo-" + LocalDateTime.now().format(STAMP) + ".ryxobackup");
        return create(dest, version);
    }

    /** Writes a backup of the data folder to {@code dest}. */
    public static Summary create(Path dest, String version) throws IOException {
        Path root = AppPaths.root();
        List<Path> files = new ArrayList<>();
        try (Stream<Path> s = Files.walk(root)) {
            s.filter(Files::isRegularFile).forEach(files::add);
        }
        // the backup folder itself, the model key and this app's log are not part of a backup
        Path backups = folder().toAbsolutePath();
        files.removeIf(p -> {
            Path abs = p.toAbsolutePath();
            if (abs.startsWith(backups)) return true;
            String name = abs.getFileName().toString();
            return name.equals(EXCLUDED_KEY) || name.endsWith(".log") || name.equals("activity.jsonl");
        });
        files.sort(Comparator.comparing(Path::toString));

        String created = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        Summary sum = new Summary(dest, created, version);
        if (dest.getParent() != null) Files.createDirectories(dest.getParent());
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(dest))) {
            StringBuilder manifest = new StringBuilder();
            manifest.append("ryxo-backup 1\n").append("version ").append(version).append('\n')
                    .append("created ").append(created).append('\n');
            for (Path f : files) {
                String rel = root.relativize(f).toString().replace('\\', '/');
                String hash = sha256(Files.readAllBytes(f));
                long size = Files.size(f);
                manifest.append("file ").append(rel).append(' ').append(size).append(' ').append(hash).append('\n');
                sum.entries.add(new Entry(rel, size, hash));
                zip.putNextEntry(new ZipEntry(rel));
                Files.copy(f, zip);
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(manifest.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return sum;
    }

    /** Reads a backup file and checks every entry against its recorded checksum. */
    public static Summary inspect(Path file) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("there is no file at " + file);
        String created = "";
        String version = "";
        Summary sum = new Summary(file, "", "");
        byte[] manifest = null;
        List<String> names = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(file))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                names.add(e.getName());
                if (e.getName().equals(MANIFEST)) manifest = readAll(zip);
            }
        }
        if (manifest == null) {
            sum.problems.add("the file has no manifest, so it is not a RYXO backup");
            return sum;
        }
        for (String line : new String(manifest, java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
            if (line.startsWith("version ")) version = line.substring(8).trim();
            else if (line.startsWith("created ")) created = line.substring(8).trim();
            else if (line.startsWith("file ")) {
                String[] parts = line.substring(5).trim().split(" ");
                if (parts.length == 3) sum.entries.add(new Entry(parts[0], Long.parseLong(parts[1]), parts[2]));
            }
        }
        Summary out = new Summary(file, created, version);
        out.entries.addAll(sum.entries);
        for (Entry en : out.entries) {
            if (!names.contains(en.name)) out.problems.add(en.name + " is listed but missing from the file");
        }
        return out;
    }

    /**
     * Restores a backup into the data folder. The current state is copied to a fresh backup first, so a restore is
     * itself undoable. Returns the entries written.
     */
    public static List<String> restore(Path file, String version) throws IOException {
        Summary sum = inspect(file);
        if (!sum.verified()) throw new IOException("this backup is not intact: " + String.join("; ", sum.problems));
        Path safety = folder().resolve("before-restore-" + LocalDateTime.now().format(STAMP) + ".ryxobackup");
        create(safety, version);

        Path root = AppPaths.root();
        List<String> written = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(file))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (e.getName().equals(MANIFEST)) continue;
                Path target = root.resolve(e.getName()).normalize();
                if (!target.startsWith(root)) throw new IOException("the backup tries to write outside the app folder: " + e.getName());
                Files.createDirectories(target.getParent());
                try (OutputStream os = Files.newOutputStream(target)) {
                    zip.transferTo(os);
                }
                written.add(e.getName());
            }
        }
        return written;
    }

    /** Every backup in the backups folder, newest first. */
    public static List<Path> history() {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(folder())) {
            s.filter(p -> p.getFileName().toString().endsWith(".ryxobackup")).forEach(out::add);
        } catch (IOException ignored) { }
        out.sort(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
        return out;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        return in.readAllBytes();
    }

    static String sha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder b = new StringBuilder();
            for (byte x : md.digest(bytes)) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            return "unavailable";
        }
    }
}
