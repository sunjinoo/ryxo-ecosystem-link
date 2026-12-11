package com.dsx.explorer;

import com.dsx.i18n.T;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Explorer X's file model: what is in a folder, how it is ordered, what the path looks like, and what the
 * operations do. It holds no window, so every rule here can be tested without one.
 */
public final class Explorer {

    /** One entry in a folder. */
    public static final class Entry {
        public final Path path;
        public final String name;
        public final boolean directory;
        public final long bytes;
        public final long modified;

        public Entry(Path path, String name, boolean directory, long bytes, long modified) {
            this.path = path; this.name = name; this.directory = directory;
            this.bytes = bytes; this.modified = modified;
        }

        public String kind() { return directory ? "folder" : extension(name); }

        public String humanSize() {
            if (directory) return "";
            if (bytes < 1024) return bytes + " B";
            if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
            if (bytes < 1024L * 1024 * 1024) return (bytes / (1024 * 1024)) + " MB";
            return String.format(Locale.ROOT, "%.1f GB", bytes / (1024.0 * 1024 * 1024));
        }

        private static String extension(String n) {
            int dot = n.lastIndexOf('.');
            return dot <= 0 || dot == n.length() - 1 ? "" : n.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
    }

    public enum Sort { NAME, SIZE, MODIFIED, KIND }

    private final List<Path> history = new ArrayList<>();
    private int position = -1;
    private Sort sort = Sort.NAME;
    private boolean ascending = true;

    /** Reads a folder. An unreadable folder returns the reason rather than an empty list pretending it is empty. */
    public static final class Listing {
        public final List<Entry> entries;
        public final String error;
        public Listing(List<Entry> entries, String error) { this.entries = entries; this.error = error; }
    }

    public Listing list(Path dir, String filter) {
        List<Entry> out = new ArrayList<>();
        if (dir == null || !Files.isDirectory(dir)) {
            return new Listing(out, "That folder cannot be opened: " + dir);
        }
        try (Stream<Path> stream = Files.list(dir)) {
            stream.forEach(p -> {
                try {
                    boolean isDir = Files.isDirectory(p);
                    long size = isDir ? 0 : Files.size(p);
                    long modified = Files.getLastModifiedTime(p).toMillis();
                    String name = p.getFileName().toString();
                    if (filter != null && !filter.isBlank()
                            && !name.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT))) return;
                    out.add(new Entry(p, name, isDir, size, modified));
                } catch (IOException ignored) {
                    // an entry that vanished between listing and reading is simply not shown
                }
            });
        } catch (IOException e) {
            return new Listing(out, "That folder cannot be read: " + e.getMessage());
        }
        out.sort(comparator());
        return new Listing(out, "");
    }

    public Comparator<Entry> comparator() {
        Comparator<Entry> by;
        switch (sort) {
            case SIZE: by = Comparator.comparingLong(e -> e.bytes); break;
            case MODIFIED: by = Comparator.comparingLong(e -> e.modified); break;
            case KIND: by = Comparator.comparing(Entry::kind).thenComparing(e -> e.name.toLowerCase(Locale.ROOT)); break;
            default: by = Comparator.comparing(e -> e.name.toLowerCase(Locale.ROOT));
        }
        // folders always come first, whichever column is chosen
        Comparator<Entry> foldersFirst = Comparator.comparing((Entry e) -> !e.directory);
        Comparator<Entry> full = foldersFirst.thenComparing(ascending ? by : by.reversed());
        return full;
    }

    public void sortBy(Sort s) {
        if (s == sort) ascending = !ascending;
        else { sort = s; ascending = true; }
    }

    public Sort sort() { return sort; }
    public boolean ascending() { return ascending; }

    /** The path shown above the list: Home > Documents > Work. */
    public static String breadcrumb(Path dir) {
        if (dir == null) return "";
        List<String> parts = new ArrayList<>();
        for (Path p : dir) {
            String n = p.getFileName() == null ? p.toString() : p.getFileName().toString();
            if (!n.isEmpty()) parts.add(n);
        }
        return String.join(" > ", parts);
    }

    /** Where Back goes, or null when there is nowhere back to go. */
    public Path back() {
        if (position <= 0) return null;
        position--;
        return history.get(position);
    }

    /** Where Forward goes, or null when the last step was not a step back. */
    public Path forward() {
        if (position >= history.size() - 1) return null;
        position++;
        return history.get(position);
    }

    /** Records a move. Anything ahead of the cursor is discarded, the way a browser drops forward history. */
    public void visit(Path dir) {
        if (position >= 0 && history.get(position).equals(dir)) return;
        while (history.size() > position + 1) history.remove(history.size() - 1);
        history.add(dir);
        position = history.size() - 1;
    }

    public Path current() { return position < 0 ? null : history.get(position); }

    /**
     * Renames an entry on disk. Refuses rather than overwriting an existing name, and refuses a name that cannot be one:
     * an empty name, a name carrying a folder separator (which would move the file somewhere else rather than rename it),
     * and "." or ".." which name a folder rather than an entry in it.
     */
    public String rename(Path from, String newName) {
        if (newName == null || newName.isBlank()) return T.t("Type a name to rename it to.");
        String name = newName.trim();
        if (name.equals(".") || name.equals("..")) return T.t("That is not a name a file can have.");
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) {
            return T.t("A name cannot contain a folder separator; the file stays in this folder.");
        }
        if (from == null || from.getFileName() == null) return T.t("There is nothing here to rename.");
        if (name.equals(from.getFileName().toString())) return "";
        try {
            Path target = from.resolveSibling(name);
            if (Files.exists(target)) return T.fmt("There is already something called {0} in that folder.", name);
            Files.move(from, target);
            return "";
        } catch (Exception e) {
            return T.fmt("That could not be renamed: {0}", String.valueOf(e.getMessage()));
        }
    }

    /** Deletes an entry. A folder must be empty, so nothing disappears with its contents by accident. */
    public String delete(Path p) {
        if (p == null) return T.t("There is nothing here to delete.");
        try {
            if (Files.isDirectory(p)) {
                boolean holdsSomething;
                try (java.util.stream.Stream<Path> inside = Files.list(p)) {
                    holdsSomething = inside.findAny().isPresent();
                }
                if (holdsSomething) return T.t("That folder is not empty, so it was not deleted.");
            }
            Files.delete(p);
            return "";
        } catch (Exception e) {
            return T.fmt("That could not be deleted: {0}", String.valueOf(e.getMessage()));
        }
    }

    /** Creates a folder, returning the reason when it cannot. */
    public String newFolder(Path parent, String name) {
        try {
            Path target = parent.resolve(name);
            if (Files.exists(target)) return "There is already something called " + name + " in that folder.";
            Files.createDirectory(target);
            return "";
        } catch (Exception e) {
            return "That folder could not be created: " + e.getMessage();
        }
    }
}
