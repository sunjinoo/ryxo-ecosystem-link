package com.dsx.pkg;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Minimal, Custom and Complete, with sizes measured from the package itself.
 *
 * <p>Every size here is read from the entries in the built package, never estimated: a mode's size is the sum of the
 * uncompressed bytes of the groups it carries. The program group cannot be left out, so Minimal is the program alone
 * and Complete is everything; Custom is whatever the user ticked, with the program always counted.
 */
public final class InstallModes {

    /** What a mode is called in the installer. */
    public enum Mode { MINIMAL, CUSTOM, COMPLETE }

    /** One group of files a user can choose between. */
    public static final class Group {
        public final String id;
        public final String label;
        public final long bytes;
        public final int entries;
        public final boolean required;

        Group(String id, String label, long bytes, int entries, boolean required) {
            this.id = id;
            this.label = label;
            this.bytes = bytes;
            this.entries = entries;
            this.required = required;
        }
    }

    private InstallModes() { }

    /** Groups, in the order the installer shows them: the program first, then what can be left out. */
    public static List<Group> measure(Path archive) throws IOException {
        Map<String, long[]> acc = new LinkedHashMap<>();
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            Enumeration<? extends ZipEntry> e = zip.entries();
            while (e.hasMoreElements()) {
                ZipEntry entry = e.nextElement();
                if (entry.isDirectory()) continue;
                String id = groupOf(entry.getName());
                long[] cell = acc.computeIfAbsent(id, k -> new long[2]);
                cell[0] += Math.max(0, entry.getSize());
                cell[1] += 1;
            }
        }
        List<Group> out = new ArrayList<>();
        for (Map.Entry<String, long[]> en : acc.entrySet()) {
            String id = en.getKey();
            out.add(new Group(id, labelOf(id), en.getValue()[0], (int) en.getValue()[1], "program".equals(id)));
        }
        out.sort((a, b) -> {
            if (a.required != b.required) return a.required ? -1 : 1;
            return Long.compare(b.bytes, a.bytes);
        });
        return out;
    }

    static String groupOf(String entryName) {
        String n = entryName.replace('\\', '/');
        int slash = n.indexOf('/');
        String top = slash < 0 ? n : n.substring(0, slash);
        if (top.equals("com") || top.equals("META-INF") || top.equals("module-info.class")) return "program";
        if (top.equals("backgrounds")) return "backgrounds";
        if (top.equals("skins")) return "skins";
        if (top.equals("assets") || top.equals("i18n") || top.equals("web")) return "assets";
        if (top.endsWith(".class")) return "program";
        return "other";
    }

    static String labelOf(String id) {
        switch (id) {
            case "program": return "Program files (always installed)";
            case "backgrounds": return "Theme backgrounds";
            case "skins": return "Skin library";
            case "assets": return "Other bundled assets";
            default: return "Other files";
        }
    }

    /** The size of a choice: the program group always counts, whatever else is ticked. */
    public static long bytesFor(List<Group> groups, Set<String> chosen) {
        long total = 0;
        for (Group g : groups) {
            if (g.required || chosen.contains(g.id)) total += g.bytes;
        }
        return total;
    }

    public static long bytesFor(List<Group> groups, Mode mode) {
        if (mode == Mode.MINIMAL) return bytesFor(groups, Set.of());
        if (mode == Mode.COMPLETE) {
            Set<String> all = new LinkedHashSet<>();
            for (Group g : groups) all.add(g.id);
            return bytesFor(groups, all);
        }
        return -1; // Custom has no size until the user has chosen something
    }

    /** What each mode carries, in words the installer can show as-is. */
    public static String describe(Mode mode) {
        switch (mode) {
            case MINIMAL:
                return "The program only. No theme backgrounds and no skin library: the desktop falls back to the plain "
                        + "gradient and the built-in skins.";
            case COMPLETE:
                return "Everything in this package: program, theme backgrounds, the skin library and the other bundled "
                        + "assets.";
            default:
                return "You choose. The program is always installed; backgrounds, the skin library and the other assets "
                        + "are yours to tick.";
        }
    }

    public static String humanBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
    }

    /** A one-line report per mode, with the measured size, for the installer and for the build's JSON. */
    public static List<String> report(List<Group> groups) {
        List<String> out = new ArrayList<>();
        out.add("Minimal: " + humanBytes(bytesFor(groups, Mode.MINIMAL)));
        out.add("Complete: " + humanBytes(bytesFor(groups, Mode.COMPLETE)));
        out.add("Custom: the program plus whatever is ticked, from "
                + humanBytes(bytesFor(groups, Mode.MINIMAL)) + " up");
        return out;
    }

    /** Writes the measured groups and mode sizes as JSON, so a page never has to carry a number someone typed. */
    public static void writeJson(List<Group> groups, Path out) throws IOException {
        StringBuilder b = new StringBuilder("{\n  \"groups\": [\n");
        for (int i = 0; i < groups.size(); i++) {
            Group g = groups.get(i);
            b.append("    {\"id\": \"").append(g.id).append("\", \"label\": \"").append(g.label)
             .append("\", \"bytes\": ").append(g.bytes).append(", \"entries\": ").append(g.entries)
             .append(", \"required\": ").append(g.required).append("}");
            b.append(i + 1 < groups.size() ? ",\n" : "\n");
        }
        b.append("  ],\n  \"modes\": {\n");
        b.append("    \"minimal\": ").append(bytesFor(groups, Mode.MINIMAL)).append(",\n");
        b.append("    \"complete\": ").append(bytesFor(groups, Mode.COMPLETE)).append("\n");
        b.append("  }\n}\n");
        if (out.getParent() != null) Files.createDirectories(out.getParent());
        Files.write(out, b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
