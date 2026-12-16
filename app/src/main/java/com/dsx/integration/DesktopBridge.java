package com.dsx.integration;

import com.dsx.core.AppPaths;
import com.dsx.core.AppVersion;
import com.dsx.core.Json;

import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The link file: where this desktop says, in a documented shape, where its data is and which two folders it shares.
 *
 * <p>Until now the link between the two apps was a capability name in the edition matrix and a refusal message. The AI
 * side declared that it carried a desktop bridge, this side declared that it could reach one, and nothing on either
 * disk said where. This writes the missing half: {@code ryxo-link.json} at the root of this app's data folder, in the
 * shape both products agreed, plus the two folders it names. No sockets, no service, no registry, no environment
 * variable - a file a person can read and a path that is the truth even after the install moves.
 *
 * <p>What it does not do: it grants nothing. {@link EcosystemLink} decides membership and the signed record decides
 * identity. This file only says where the files are.
 *
 * <p>The three states are kept apart on purpose, because they are three different facts and only one of them is
 * knowable from an absence: no file means the other app is not installed here; a file that will not parse means it is
 * here and unreadable; a {@code linkSchema} above this build's means it is newer than this build.
 */
public final class DesktopBridge {

    /** The agreed file name, at the root of each app's own data folder. */
    public static final String FILE_NAME = "ryxo-link.json";
    /** The schema this build writes and the highest it reads. */
    public static final int SCHEMA = 1;
    /** What this side calls itself in the file, and how a reader tells its own file from the other side's. */
    public static final String PRODUCT = "RYXO Desktop";

    private DesktopBridge() {
    }

    public static Path dataDir() {
        return AppPaths.root();
    }

    /** Files this side offers to the other one. */
    public static Path outbox() {
        return dataDir().resolve("shared").resolve("outbox");
    }

    /** Files the other side leaves for this one. */
    public static Path inbox() {
        return dataDir().resolve("shared").resolve("inbox");
    }

    public static Path linkFile() {
        return dataDir().resolve(FILE_NAME);
    }

    /**
     * Writes this side's link file, creating both folders first.
     *
     * <p>Atomic: written under a temporary name and moved into place, so a reader sees the previous file or this one
     * and never half of either. The other side may be reading while this side writes, which is the whole reason.
     */
    public static Path write() throws Exception {
        if (!partOfThisEdition()) {
            // Lite and Max are cut without the bridge: editions.json removes "desktop-bridge" from both. Writing the
            // file anyway would be this build announcing a capability its edition does not carry - the exact defect
            // the exclusion test exists for - so nothing is written and the caller says why.
            throw new IllegalStateException("the desktop bridge is not part of the " + edition() + " edition");
        }
        Files.createDirectories(outbox());
        Files.createDirectories(inbox());
        Map<String, Object> shared = new LinkedHashMap<>();
        shared.put("outbox", outbox().toAbsolutePath().toString());
        shared.put("inbox", inbox().toAbsolutePath().toString());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("linkSchema", SCHEMA);
        body.put("product", PRODUCT);
        body.put("edition", edition());
        body.put("version", AppVersion.VERSION);
        body.put("sourceCommit", commit());
        body.put("dataDir", dataDir().toAbsolutePath().toString());
        body.put("shared", shared);
        body.put("writtenAt", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
        Path target = linkFile();
        Path temp = target.resolveSibling(FILE_NAME + ".tmp");
        Files.write(temp, Json.write(body).getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException notAtomic) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    /** Whether this edition carries the bridge at all. Only Infinity does; Lite and Max remove it. */
    public static boolean partOfThisEdition() {
        try {
            java.util.Set<String> caps = com.dsx.components.Editions.capabilities(edition());
            return caps != null && caps.contains("desktop-bridge");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String edition() {
        try {
            return com.dsx.components.Editions.activeId();
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** The commit this build names, when a record beside it names one. Informational: nothing refuses on it. */
    /**
     * The commit this build names, read from the record file itself.
     *
     * <p>Not through {@link BuildRecord}: that class is cut from Lite, and this one ships in every edition, so calling
     * it here would be the very defect the exclusion test exists for - a class that is always present reaching for one
     * an edition does not carry. The record is one line of JSON and the field is named in the contract, so it is read
     * as JSON and nothing else.
     */
    public static String commit() {
        for (Path candidate : recordCandidates()) {
            if (!Files.isRegularFile(candidate)) continue;
            try {
                Map<String, Object> record =
                        Json.parseObject(new String(Files.readAllBytes(candidate), StandardCharsets.UTF_8));
                Object commit = record == null ? null : record.get("source_commit");
                if (commit != null) return String.valueOf(commit);
            } catch (Exception unreadable) {
                continue;
            }
        }
        return "";
    }

    /** Where the record can be: beside the running jar, in the data folder, and in the working folder. */
    private static List<Path> recordCandidates() {
        List<Path> out = new ArrayList<>();
        Path running = runningFolder();
        if (running != null) out.add(running.resolve("build-record.json"));
        out.add(dataDir().resolve("build-record.json"));
        out.add(Path.of("build-record.json"));
        out.add(dataDir().getParent() == null ? dataDir().resolve("build-record.json")
                : dataDir().getParent().resolve("build-record.json"));
        return out;
    }

    /** What reading the other side's file found. Three failures that must not be shown as one. */
    public enum State { ABSENT, UNREADABLE, NEWER, PRESENT }

    /** One reading of the other side's file, with the path it was read from so the screen can show the truth. */
    public static final class Other {
        public final State state;
        public final Path path;
        public final Map<String, Object> body;
        /** How many places were tried. A sentence that names one path reads as though it were the only one tried. */
        public final int searched;

        Other(State state, Path path, Map<String, Object> body) {
            this(state, path, body, 0);
        }

        Other(State state, Path path, Map<String, Object> body, int searched) {
            this.state = state;
            this.path = path;
            this.body = body;
            this.searched = searched;
        }

        /**
         * The short line the card shows, as a key: the paths and counts in {@link #text()} are for the log.
         *
         * <p>The card used to print the whole sentence, which put a filesystem path and a count of places searched on
         * a customer's screen. A person needs to know whether the other app is there, not where we looked for it.
         */
        public String cause() {
            switch (state) {
                case ABSENT: return "RYXO AI is not installed on this machine";
                case UNREADABLE: return "RYXO AI's link file cannot be read";
                case NEWER: return "RYXO AI's link file is newer than this version";
                default: return com.dsx.i18n.T.fmt("Linked to {0} {1}", body.get("product"), body.get("version"));
            }
        }

        public String text() {
            switch (state) {
                case ABSENT:
                    // What was searched, not only the last place tried. The first version named one path - the last
                    // one - and read as though that were the only place looked, which sent a person hunting a folder
                    // that was never the whole story.
                    return "RYXO AI is not installed here: no " + FILE_NAME + " in " + searched
                            + " place(s) searched, the last being " + path;
                case UNREADABLE:
                    return "RYXO AI's link file is at " + path + " and cannot be read";
                case NEWER:
                    return "RYXO AI's link file at " + path + " is newer than this build (linkSchema "
                            + body.get("linkSchema") + ", this build reads " + SCHEMA + ")";
                default:
                    return "linked to " + body.get("product") + " " + body.get("version") + " at " + body.get("dataDir");
            }
        }
    }

    /**
     * Reads the other side's file.
     *
     * <p>Both apps write into their own data folder, so the other side's folder has to be found rather than assumed.
     * A folder the person pointed at wins; otherwise the places another RYXO app keeps its data on this platform are
     * tried in order, and the first file that names a different product is the one. A file naming this product is this
     * side's own and is skipped, so a reader can never mistake its own outbox for the other app's.
     */
    public static Other readOther() {
        List<Path> candidates = searchOrder();
        Path last = candidates.isEmpty() ? dataDir().resolve(FILE_NAME) : candidates.get(0);
        for (Path candidate : candidates) {
            last = candidate;
            if (!Files.isRegularFile(candidate)) continue;
            Map<String, Object> body;
            try {
                body = Json.parseObject(new String(Files.readAllBytes(candidate), StandardCharsets.UTF_8));
            } catch (Exception unreadable) {
                return new Other(State.UNREADABLE, candidate, new LinkedHashMap<>());
            }
            if (body == null || body.isEmpty()) return new Other(State.UNREADABLE, candidate, new LinkedHashMap<>());
            if (PRODUCT.equals(body.get("product"))) continue;   // this side's own file
            Object schema = body.get("linkSchema");
            int seen = schema instanceof Number ? ((Number) schema).intValue() : -1;
            if (seen < 0) return new Other(State.UNREADABLE, candidate, body);
            if (seen > SCHEMA) return new Other(State.NEWER, candidate, body);
            return new Other(State.PRESENT, candidate, body);
        }
        return new Other(State.ABSENT, last, new LinkedHashMap<>(), candidates.size());
    }

    /** The folder a person pointed this build at, when they did. The page sets it; nothing else does. */
    private static volatile Path peerFolder;

    public static void setPeerFolder(Path folder) {
        peerFolder = folder != null && Files.isDirectory(folder) ? folder : null;
    }

    public static Path peerFolder() {
        return peerFolder;
    }

    private static Path chosenFolder() {
        return peerFolder;
    }

    /**
     * Every place the other app's file can be, in the order a link tries them.
     *
     * <p>The owner asked for one link button that finds the other app by itself, so this list is the whole of "by
     * itself": the other app's data root beside ours, the same folder the running app is in, then the platform's own
     * application data folders, both the roaming and the local one, and then the home config folder elsewhere. A
     * folder a person pointed at is tried first when there is one - it is an answer they gave, and an answer beats a
     * guess.
     */
    public static List<Path> searchOrder() {
        List<Path> out = new ArrayList<>();
        Path chosen = chosenFolder();
        if (chosen != null) out.add(chosen.resolve(FILE_NAME));
        String os = System.getProperty("os.name", "").toLowerCase();
        String appData = System.getenv("APPDATA");
        String local = System.getenv("LOCALAPPDATA");
        String home = System.getProperty("user.home", "");
        // Every spelling another RYXO app plausibly uses, and every folder on Windows a per-user app puts its data
        // in. A link that fails because two installers spelled one folder differently is not something a person can
        // diagnose, and it is exactly what happened: Desktop wrote %APPDATA%\Ryxo and the AI side's own root was
        // under %LOCALAPPDATA%, so a list that tried one and not the other said "not installed" on a machine where
        // both apps were running.
        String[] names = {"Ryxo AI", "RYXO AI", "RyxoAI", "Ryxo-AI", "Ryxo_AI", "ryxo-ai", "ryxoai", "Ryxo",
                "RYXO", "ryxo"};
        // 1. the other app's data root beside this one: %APPDATA%\Ryxo AI\ and its own data subfolder.
        for (String name : names) {
            if (appData != null) {
                out.add(Path.of(appData, name, FILE_NAME));
                out.add(Path.of(appData, name, "data", FILE_NAME));
            }
        }
        // 2. the folder the running app is in, and the one beside it - a portable copy keeps its data there.
        Path running = runningFolder();
        if (running != null) {
            out.add(running.resolve(FILE_NAME));
            out.add(running.resolve("data").resolve(FILE_NAME));
            Path beside = running.getParent();
            if (beside != null) out.add(beside.resolve(FILE_NAME));
        }
        // 3. the platform's application data, roaming then local, and the home config folder off Windows.
        for (String name : names) {
            if (local != null) {
                out.add(Path.of(local, name, FILE_NAME));
                out.add(Path.of(local, name, "data", FILE_NAME));
            }
            if (os.contains("mac")) out.add(Path.of(home, "Library", "Application Support", name, FILE_NAME));
            if (!os.contains("win") && !os.contains("mac")) {
                out.add(Path.of(home, ".config", name.toLowerCase().replace(" ", "-"), FILE_NAME));
            }
        }
        return out;
    }

    /**
     * The folder this build is running from. Read from the class's own code source rather than from a helper class
     * that only some editions ship, for the same reason the record is read as JSON.
     */
    private static Path runningFolder() {
        try {
            java.security.CodeSource source = DesktopBridge.class.getProtectionDomain().getCodeSource();
            if (source == null) return null;
            Path location = Path.of(source.getLocation().toURI());
            return Files.isDirectory(location) ? location : location.getParent();
        } catch (Exception noLocation) {
            return null;
        }
    }

    /**
     * The link button: publish this side's file, then find the other side's without asking the person to choose a
     * folder. A picker is offered by the page only when this comes back ABSENT.
     */
    public static Other link() {
        try {
            write();
        } catch (Exception notWritten) {
            // The state line reports the file as not written; the search still runs, so a half of the link works.
        }
        return readOther();
    }

    /** Files this side offers to the other one. */
    public static List<Path> outboxFiles() {
        return files(outbox());
    }

    /** Files the other side left for this one. */
    public static List<Path> inboxFiles() {
        return files(inbox());
    }

    private static List<Path> files(Path dir) {
        List<Path> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) if (Files.isRegularFile(p)) out.add(p);
        } catch (Exception ignored) {
            return out;
        }
        out.sort((a, b) -> a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString()));
        return out;
    }

    /**
     * One line naming the files in a folder, with the count in front: what the page shows and what the case checks.
     *
     * <p>Pure text, so the sentence a person reads can be asserted without a screen. The page puts this exact string
     * on a label, which is why the case is about the wording and not about the widget.
     */
    public static String listLine(String label, List<Path> files, String empty) {
        StringBuilder b = new StringBuilder(label).append(" (").append(files.size()).append("): ");
        if (files.isEmpty()) return b.append(empty).toString();
        for (int i = 0; i < files.size(); i++) {
            if (i > 0) b.append(", ");
            b.append(files.get(i).getFileName());
        }
        return b.toString();
    }

    /** One honest line for the log: what this side published and what it found on the other side. */
    /**
     * What the card says about the link, as a key.
     *
     * <p>The detail - the file's own path, the places searched, the counts in each folder - goes to the log. It used
     * to be printed here, which put a filesystem path and a search count on a customer's screen.
     */
    public static String stateLine() {
        if (!Files.isRegularFile(linkFile())) {
            com.dsx.core.Log.info("integration: link file not written: this desktop has not published where its data is");
            return "This desktop has not published its link file yet";
        }
        Other other = readOther();
        com.dsx.core.Log.info("integration: link file " + linkFile() + "; " + other.text()
                + "; outbox " + outboxFiles().size() + " file(s), inbox " + inboxFiles().size() + " file(s)");
        return other.cause();
    }
}
