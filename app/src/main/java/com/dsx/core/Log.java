package com.dsx.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Application log: rotating file plus an in-memory ring buffer the UI reads for the activity feed. */
public final class Log {
    public enum Level { DEBUG, INFO, WARN, ERROR, CRASH }

    public static final class Entry {
        public final LocalDateTime at;
        public final Level level;
        public final String message;
        Entry(LocalDateTime at, Level level, String message) { this.at = at; this.level = level; this.message = message; }
        public String timeText() { return at.format(DateTimeFormatter.ofPattern("HH:mm:ss")); }
        public String fullText() { return at.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + " " + level + " " + message; }
    }

    private static final int RING = 500;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final LinkedList<Entry> ring = new LinkedList<>();
    private static final List<Consumer<Entry>> listeners = new CopyOnWriteArrayList<>();
    private static Path logFile;
    private static boolean ready;

    private Log() { }

    public static synchronized void init(Path dir) {
        try {
            Files.createDirectories(dir);
            logFile = dir.resolve("ryxo.log");
            rotateIfLarge(dir);
            ready = true;
            info("Log started, file=" + logFile);
        } catch (Exception e) {
            ready = false;
            System.err.println("log init failed: " + e);
        }
    }

    private static void rotateIfLarge(Path dir) {
        try {
            if (Files.exists(logFile) && Files.size(logFile) > 4L * 1024 * 1024) {
                Path old = dir.resolve("ryxo.log.1");
                Files.deleteIfExists(old);
                Files.move(logFile, old, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) { }
    }

    public static void onEntry(Consumer<Entry> c) { listeners.add(c); }

    public static List<Entry> recent(int n) {
        synchronized (ring) {
            int from = Math.max(0, ring.size() - n);
            return new ArrayList<>(ring.subList(from, ring.size()));
        }
    }

    public static void debug(String m) { add(Level.DEBUG, m); }
    public static void info(String m) { add(Level.INFO, m); }
    public static void warn(String m) { add(Level.WARN, m); }
    public static void error(String m) { add(Level.ERROR, m); }
    public static void error(String m, Throwable t) { add(Level.ERROR, m + ": " + describe(t)); }

    /**
     * Records something the user did or was told. The dashboard's activity card shows these and nothing else: what the
     * app found on this machine while starting up is a log, not an activity feed, and a buyer reading "nvidia-smi not
     * usable here" on the dashboard reads a defect.
     */
    public static void user(String m) { add(Level.INFO, USER_PREFIX + m); }

    public static final String USER_PREFIX = "user: ";

    /** True when the run before this one left a crash report, and clears the marker so it is read once. */
    public static boolean takeCrashMarker() {
        try {
            Path marker = AppPaths.root().resolve("last-run-crashed");
            if (!Files.isRegularFile(marker)) return false;
            Files.deleteIfExists(marker);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void crash(String m, Throwable t) {
        add(Level.CRASH, m + ": " + describe(t));
        // The marker the next start reads. A run that was killed, or a machine that was restarted, writes no crash
        // report and no marker, so it can no longer be mistaken for a crash and can no longer put the app in safe mode.
        try {
            Files.createDirectories(AppPaths.root());
            Files.writeString(AppPaths.root().resolve("last-run-crashed"), String.valueOf(System.currentTimeMillis()),
                    StandardCharsets.UTF_8);
        } catch (Exception ignored) { }
        try {
            Path dir = AppPaths.logs();
            Files.createDirectories(dir);
            Path f = dir.resolve("crash-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".log");
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(f, StandardCharsets.UTF_8))) {
                w.println("Ryxo crash report");
                w.println("time: " + LocalDateTime.now().format(STAMP));
                w.println("message: " + m);
                t.printStackTrace(w);
                w.println();
                w.println("--- last log lines ---");
                for (Entry e : recent(60)) w.println(e.fullText());
            }
        } catch (Exception ignored) { }
    }

    /**
     * Every link of a cause chain on one line: "A: msg &lt;- B: msg &lt;- C: msg".
     *
     * <p>describe() names only the exception that arrived, and an exception thrown through reflection arrives as
     * InvocationTargetException at NativeMethodAccessorImpl.invoke0, which says nothing about what actually failed. A log
     * line that stops at the wrapper is a shrug: this walks the chain so the real cause is in the log.
     */
    public static String chain(Throwable t) {
        if (t == null) return "unknown";
        StringBuilder b = new StringBuilder();
        Throwable c = t;
        int guard = 0;
        while (c != null && guard < 12) {
            if (b.length() > 0) b.append(" <- ");
            b.append(c.getClass().getSimpleName());
            if (c.getMessage() != null && !c.getMessage().isBlank()) b.append(": ").append(c.getMessage().trim());
            c = c.getCause() == c ? null : c.getCause();
            guard++;
        }
        return b.toString();
    }

    /**
     * What a person is told about a failure, in the language the interface is in.
     *
     * <p>describe() stays English on purpose: it goes into the log, and a log that starts printing Arabic is harder to
     * read when something has broken and the person debugging it may not read Arabic. So the notification takes this,
     * and the log keeps the English sentence and the frame it came from.
     */
    public static String describeForPerson(Throwable t) {
        if (t == null) return com.dsx.i18n.T.t("unknown");
        if (t instanceof com.dsx.pkg.PackageException pe) return com.dsx.i18n.T.t(pe.reason.message);
        String m = t.getMessage();
        return com.dsx.i18n.T.t(m == null || m.isBlank() ? t.getClass().getSimpleName() : m);
    }

    public static String describe(Throwable t) {
        if (t == null) return "unknown";
        StringBuilder b = new StringBuilder(t.getClass().getSimpleName());
        if (t.getMessage() != null) b.append(": ").append(t.getMessage());
        StackTraceElement[] st = t.getStackTrace();
        if (st.length > 0) b.append(" at ").append(st[0]);
        return b.toString();
    }

    private static void add(Level lvl, String msg) {
        Entry e = new Entry(LocalDateTime.now(), lvl, msg);
        synchronized (ring) {
            ring.add(e);
            while (ring.size() > RING) ring.removeFirst();
        }
        if (ready) {
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(logFile, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND))) {
                w.println(e.fullText());
            } catch (Exception ignored) { }
        }
        if (lvl != Level.DEBUG) for (Consumer<Entry> c : listeners) {
            try { c.accept(e); } catch (Exception ignored) { }
        }
    }
}
