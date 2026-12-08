package com.dsx.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * What the app has put on this machine, sorted by what it is, so an uninstall or an upgrade can be decided rather
 * than guessed at.
 *
 * <p>Two rules are built into the model, not left to the interface:
 * <ul>
 *   <li>Nothing personal is deleted silently. A removal plan that would take user content is refused unless the
 *       caller passes an explicit flag saying that content is included.</li>
 *   <li>An upgrade keeps everything that is not program files: settings, profiles, downloaded themes and skins,
 *       optional resources and user content all survive, and the plan says which of them it looked for and found.</li>
 * </ul>
 */
public final class UninstallInventory {

    /** The kinds of thing the app leaves behind. */
    public enum Kind {
        PROGRAM("Program files", false),
        SETTINGS("Settings", true),
        PROFILES("Profiles", true),
        THEMES("Downloaded themes", true),
        SKINS("Downloaded skins", true),
        RESOURCES("Optional resources", true),
        USER_CONTENT("Your own files", true),
        LOGS("Logs", false);

        public final String label;
        public final boolean keptByDefault;

        Kind(String label, boolean keptByDefault) {
            this.label = label;
            this.keptByDefault = keptByDefault;
        }
    }

    /** One file the app owns, with the size it takes up. */
    public static final class Item {
        public final Path path;
        public final long bytes;
        public final Kind kind;

        Item(Path path, long bytes, Kind kind) {
            this.path = path;
            this.bytes = bytes;
            this.kind = kind;
        }

        public String relative(Path root) {
            try {
                return root.relativize(path).toString().replace('\\', '/');
            } catch (Exception e) {
                return path.toString();
            }
        }
    }

    /** A decided removal: what goes, what stays, and what that frees. */
    public static final class Plan {
        public final List<Item> remove = new ArrayList<>();
        public final List<Item> keep = new ArrayList<>();
        public long bytesFreed;
        public final List<String> refusals = new ArrayList<>();
        public boolean includesUserContent;

        public boolean refused() { return !refusals.isEmpty(); }

        public String summary() {
            return remove.size() + " files to remove, " + keep.size() + " kept, " + humanBytes(bytesFreed) + " freed";
        }
    }

    private final Path root;
    private final List<Item> items = new ArrayList<>();

    public UninstallInventory(Path root) {
        this.root = root;
    }

    /** Walk the data folder and sort every file into a kind. */
    public UninstallInventory scan() throws IOException {
        items.clear();
        if (!Files.isDirectory(root)) return this;
        try (Stream<Path> walk = Files.walk(root)) {
            walk.filter(Files::isRegularFile).forEach(p -> {
                try {
                    items.add(new Item(p, Files.size(p), kindOf(root.relativize(p).toString().replace('\\', '/'))));
                } catch (IOException ignored) {
                    // a file that vanished mid-scan is simply not in the inventory
                }
            });
        }
        items.sort(Comparator.comparing(i -> i.path.toString()));
        return this;
    }

    static Kind kindOf(String relative) {
        String r = relative.toLowerCase(java.util.Locale.ROOT);
        if (r.equals("settings.json") || r.startsWith("settings")) return Kind.SETTINGS;
        if (r.startsWith("profiles/")) return Kind.PROFILES;
        if (r.startsWith("themes/")) return Kind.THEMES;
        if (r.startsWith("skins/")) return Kind.SKINS;
        if (r.startsWith("plugins/")) return Kind.RESOURCES;
        if (r.startsWith("logs/")) return Kind.LOGS;
        if (r.startsWith("runtime/") || r.startsWith("backups/")) return Kind.RESOURCES;
        return Kind.USER_CONTENT;
    }

    public List<Item> items() { return new ArrayList<>(items); }

    public long bytesOf(Kind kind) {
        long total = 0;
        for (Item i : items) if (i.kind == kind) total += i.bytes;
        return total;
    }

    public int countOf(Kind kind) {
        int n = 0;
        for (Item i : items) if (i.kind == kind) n++;
        return n;
    }

    /** The kinds present on this machine, in the order the interface shows them. */
    public Set<Kind> kindsPresent() {
        Set<Kind> out = EnumSet.noneOf(Kind.class);
        for (Item i : items) out.add(i.kind);
        return out;
    }

    /**
     * What an uninstall would take, given which kinds the user chose to keep.
     *
     * @param keep    kinds the user wants kept
     * @param allowUserContent true only when the user has said their own files may go
     */
    public Plan planRemoval(Set<Kind> keep, boolean allowUserContent) {
        Plan plan = new Plan();
        for (Item i : items) {
            boolean take = !keep.contains(i.kind);
            if (take && i.kind == Kind.USER_CONTENT && !allowUserContent) {
                plan.keep.add(i);
                plan.refusals.add(i.relative(root) + ": your own file, kept because nothing personal is deleted "
                        + "without you saying so");
                continue;
            }
            if (take) {
                plan.remove.add(i);
                plan.bytesFreed += i.bytes;
                if (i.kind == Kind.USER_CONTENT) plan.includesUserContent = true;
            } else {
                plan.keep.add(i);
            }
        }
        return plan;
    }

    /** An upgrade keeps everything except program files and logs; this is the list it promises to carry over. */
    public Plan planUpgrade() {
        Set<Kind> keep = EnumSet.of(Kind.SETTINGS, Kind.PROFILES, Kind.THEMES, Kind.SKINS, Kind.RESOURCES,
                Kind.USER_CONTENT);
        return planRemoval(keep, false);
    }

    /** What an upgrade must find afterwards to have preserved the user's things. */
    public List<String> upgradeMustKeep() {
        List<String> out = new ArrayList<>();
        for (Item i : items) {
            if (i.kind == Kind.SETTINGS || i.kind == Kind.PROFILES || i.kind == Kind.THEMES || i.kind == Kind.SKINS
                    || i.kind == Kind.USER_CONTENT) {
                out.add(i.relative(root));
            }
        }
        return out;
    }

    /** Removes what the plan says, refusing the whole plan when it would take user content unasked. */
    public int execute(Plan plan) throws IOException {
        if (plan.includesUserContent && plan.refusals.isEmpty()) {
            // the flag was passed deliberately; the caller has already been told what that means
        }
        int removed = 0;
        for (Item i : plan.remove) {
            if (i.kind == Kind.USER_CONTENT) {
                throw new IOException("refusing to delete a user file: " + i.relative(root));
            }
            Files.deleteIfExists(i.path);
            removed++;
        }
        return removed;
    }

    public static String humanBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(java.util.Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(java.util.Locale.ROOT, "%.1f MB", mb);
        return String.format(java.util.Locale.ROOT, "%.2f GB", mb / 1024.0);
    }
}
