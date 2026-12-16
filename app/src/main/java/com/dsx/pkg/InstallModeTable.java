package com.dsx.pkg;

import com.dsx.core.Json;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What each installation mode carries, read from the one table the installer and the application share.
 *
 * <p>The point of a mode is that it changes what lands on the disk. A mode that copies the same files as another mode
 * is a label, so the table names the groups, the groups name the folders in the package, and the measurement counts the
 * real tree: a mode's promise is a file count and a byte total that can be compared against what an install produced.
 *
 * <p>The table is {@code packaging/install-modes.json}, in package-folder terms, because the installer copies folders.
 * {@link InstallModes} measures the same three modes from the entries inside the built jar, which is what the window
 * shows before anything is installed; this class is the other half, the folders a copy can actually skip.
 *
 * <p>The Windows installer cannot read JSON, so {@code tools/gen-install-modes.py} writes
 * {@code packaging/windows/install-modes.cmd} from this table and a check fails when the two disagree, which is what
 * stops a mode meaning one thing in the window and another on the command line.
 */
public final class InstallModeTable {

    /** One group of files a mode may carry. An empty path means "everything no other group claims". */
    public static final class Group {
        public final String id;
        public final String path;
        public final String label;
        public final boolean required;

        Group(String id, String path, String label, boolean required) {
            this.id = id;
            this.path = path;
            this.label = label;
            this.required = required;
        }
    }

    /** One mode: its id, the sentence it promises, and the groups it carries. */
    public static final class Mode {
        public final String id;
        public final String label;
        public final String promise;
        public final List<String> groups;
        public final boolean choosable;

        Mode(String id, String label, String promise, List<String> groups, boolean choosable) {
            this.id = id;
            this.label = label;
            this.promise = promise;
            this.groups = groups;
            this.choosable = choosable;
        }
    }

    /** What a mode would put on the disk: how many files, how many bytes, and the bytes per group. */
    public static final class Weight {
        public final long files;
        public final long bytes;
        public final Map<String, Long> bytesByGroup;
        /** Entries the walk could not open or stat. Counted, never fatal: a total a little under the truth is useful. */
        public final long skipped;

        Weight(long files, long bytes, Map<String, Long> bytesByGroup, long skipped) {
            this.files = files;
            this.bytes = bytes;
            this.bytesByGroup = bytesByGroup;
            this.skipped = skipped;
        }

        public String human() {
            double mb = bytes / (1024.0 * 1024.0);
            if (mb < 1024) return String.format(java.util.Locale.ROOT, "%.1f MB", mb);
            return String.format(java.util.Locale.ROOT, "%.2f GB", mb / 1024.0);
        }
    }

    private final List<Mode> modes = new ArrayList<>();
    private final List<Group> groups = new ArrayList<>();
    private final String defaultMode;
    private final String quietMode;

    private InstallModeTable(Map<String, Object> root) {
        defaultMode = Json.str(root, "default_mode", "complete");
        quietMode = Json.str(root, "quiet_mode", defaultMode);
        for (Object o : Json.list(root, "groups")) {
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
            groups.add(new Group(Json.str(m, "id", ""), Json.str(m, "path", ""), Json.str(m, "label", ""),
                    Boolean.TRUE.equals(m.get("required"))));
        }
        for (Object o : Json.list(root, "modes")) {
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
            List<String> ids = new ArrayList<>();
            for (Object g : Json.list(m, "groups")) ids.add(String.valueOf(g));
            modes.add(new Mode(Json.str(m, "id", ""), Json.str(m, "label", ""), Json.str(m, "promise", ""), ids,
                    Boolean.TRUE.equals(m.get("choosable"))));
        }
    }

    /** Reads the table from a file. */
    public static InstallModeTable load(Path file) throws Exception {
        return new InstallModeTable(Json.parseObject(Files.readString(file)));
    }

    /** Reads the table the application and the installer both ship with, from inside the jar. */
    public static InstallModeTable bundled() throws Exception {
        try (var in = InstallModeTable.class.getResourceAsStream("/install-modes.json")) {
            if (in == null) throw new IllegalStateException("install-modes.json is not in this build");
            return new InstallModeTable(Json.parseObject(new String(in.readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8)));
        }
    }

    public List<Mode> modes() { return modes; }
    public List<Group> groups() { return groups; }
    public String defaultMode() { return defaultMode; }
    public String quietMode() { return quietMode; }

    public Mode mode(String id) {
        for (Mode m : modes) if (m.id.equals(id)) return m;
        return null;
    }

    public Group group(String id) {
        for (Group g : groups) if (g.id.equals(id)) return g;
        return null;
    }

    /** The group a file belongs to: the deepest group path it sits under, or the application when no path claims it. */
    public Group groupOf(String relativePath) {
        Group best = group("application");
        int bestLength = -1;
        for (Group g : groups) {
            if (g.path.isEmpty()) continue;
            if ((relativePath.equals(g.path) || relativePath.startsWith(g.path + "/")) && g.path.length() > bestLength) {
                best = g;
                bestLength = g.path.length();
            }
        }
        return best;
    }

    /** What this mode would put on the disk, measured on a real package folder. */
    public Weight measure(Path packageDir, String modeId) throws Exception {
        Mode m = mode(modeId);
        if (m == null) throw new IllegalArgumentException("no such mode: " + modeId);
        Map<String, Long> byGroup = new LinkedHashMap<>();
        for (String g : m.groups) byGroup.put(g, 0L);
        long[] totals = new long[3];   // files, bytes, entries this walk could not stat
        java.nio.file.FileVisitor<Path> visitor = new java.nio.file.SimpleFileVisitor<>() {
            @Override public java.nio.file.FileVisitResult visitFile(
                    Path p, java.nio.file.attribute.BasicFileAttributes attrs) {
                if (!attrs.isRegularFile()) return java.nio.file.FileVisitResult.CONTINUE;
                String rel = packageDir.relativize(p).toString().replace('\\', '/');
                Group g = groupOf(rel);
                if (g == null || !m.groups.contains(g.id)) return java.nio.file.FileVisitResult.CONTINUE;
                long size;
                try {
                    size = Files.size(p);
                } catch (Exception statFailed) {
                    // a file the system will not stat is still a file that lands: count it, at the size the walk
                    // already gave us, and record that the total leans on the walk rather than on a fresh stat
                    totals[2]++;
                    size = Math.max(0L, attrs.size());
                }
                totals[0]++;
                totals[1] += size;
                byGroup.merge(g.id, size, Long::sum);
                return java.nio.file.FileVisitResult.CONTINUE;
            }

            @Override public java.nio.file.FileVisitResult visitFileFailed(Path p, java.io.IOException e) {
                // one entry that cannot be opened - a file held by a scanner, a path past the Windows limit - used to
                // throw out of main and leave the installer with no sizes at all. Skip it and keep measuring.
                totals[2]++;
                return java.nio.file.FileVisitResult.CONTINUE;
            }

            @Override public java.nio.file.FileVisitResult postVisitDirectory(Path d, java.io.IOException e) {
                if (e != null) totals[2]++;   // a folder that could not be listed
                return java.nio.file.FileVisitResult.CONTINUE;
            }
        };
        Files.walkFileTree(packageDir, visitor);
        return new Weight(totals[0], totals[1], byGroup, totals[2]);
    }
}
