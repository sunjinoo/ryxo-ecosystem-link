package com.dsx.system;

import com.dsx.core.Json;
import com.dsx.core.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The record of every change this application has made to the operating system, and the way back.
 *
 * The order is deliberate and must not be reversed: an entry is appended and flushed to disk <em>before</em>
 * the call that mutates the system. A crash between the two leaves an entry for a change that may not have
 * happened, and restoring a value that is already current does nothing. The other order would leave a change
 * on the machine that nothing knows how to undo.
 *
 * A clean-exit marker distinguishes "the user quit and we restored" from "the process died", so the next
 * start can offer a restore instead of assuming one happened.
 */
public final class SystemJournal {

    /** One reversible change. {@code before} is what the system held before we touched it. */
    public static final class Entry {
        public String id;
        public String capability;
        public String target;
        public String before;
        public String appliedAt;
        public String verify;
        public String restoredAt;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("capability", capability);
            m.put("target", target);
            m.put("before", before);
            m.put("applied_at", appliedAt);
            m.put("verify", verify == null ? "" : verify);
            if (restoredAt != null) m.put("restored_at", restoredAt);
            return m;
        }
    }

    /** How a capability puts a value back. Returns true only when the read-back confirmed it. */
    public interface Restorer {
        boolean restore(Entry entry);
    }

    private final Path dir;
    private final Path journalFile;
    private final Path cleanExitMarker;
    private final List<Entry> entries = new ArrayList<>();

    public SystemJournal(Path dir) {
        this.dir = dir;
        this.journalFile = dir.resolve("journal.jsonl");
        this.cleanExitMarker = dir.resolve("clean-exit");
    }

    public synchronized void load() {
        entries.clear();
        try {
            Files.createDirectories(dir);
            if (!Files.isRegularFile(journalFile)) return;
            for (String line : Files.readAllLines(journalFile, StandardCharsets.UTF_8)) {
                if (line.isBlank()) continue;
                try {
                    Map<String, Object> m = Json.parseObject(line);
                    Entry e = new Entry();
                    e.id = str(m.get("id"));
                    e.capability = str(m.get("capability"));
                    e.target = str(m.get("target"));
                    e.before = str(m.get("before"));
                    e.appliedAt = str(m.get("applied_at"));
                    e.verify = str(m.get("verify"));
                    e.restoredAt = m.get("restored_at") == null ? null : str(m.get("restored_at"));
                    if (e.restoredAt == null) entries.add(e);
                } catch (Exception bad) {
                    Log.warn("journal: unreadable line skipped");
                }
            }
        } catch (IOException e) {
            Log.error("journal: cannot read " + journalFile, e);
        }
    }

    /** True when the previous run did not exit through {@link #markCleanExit()}. */
    public boolean previousRunCrashed() {
        return !Files.isRegularFile(cleanExitMarker);
    }

    /**
     * Record a change and flush it. Call this immediately before the mutating call, never after.
     * Returns the entry so the caller can pass it to {@link #restore} later.
     */
    public synchronized Entry record(String capability, String target, String before, String verify) {
        Entry e = new Entry();
        e.id = capability + ":" + target + ":" + Instant.now().toEpochMilli();
        e.capability = capability;
        e.target = target;
        e.before = before;
        e.appliedAt = Instant.now().toString();
        e.verify = verify;
        try {
            Files.createDirectories(dir);
            String line = toJson(e) + "\n";
            Files.write(journalFile, line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.SYNC);
            entries.add(e);
        } catch (IOException ex) {
            Log.error("journal: cannot write " + journalFile + " - refusing to change the system untracked", ex);
            return null;
        }
        return e;
    }

    /** Newest first: later changes to the same target are undone before earlier ones. */
    public synchronized List<Entry> restoreAll(Restorer restorer) {
        List<Entry> failed = new ArrayList<>();
        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry e = entries.get(i);
            boolean ok;
            try {
                ok = restorer.restore(e);
            } catch (Throwable t) {
                Log.error("journal: restore failed for " + e.capability, t);
                ok = false;
            }
            if (ok) {
                e.restoredAt = Instant.now().toString();
                entries.remove(i);
                rewrite();
            } else {
                failed.add(e);
            }
        }
        return failed;
    }

    public synchronized int pending() { return entries.size(); }

    public synchronized List<Entry> pendingEntries() { return new ArrayList<>(entries); }

    public synchronized void markCleanExit() {
        try {
            Files.createDirectories(dir);
            Files.write(cleanExitMarker, Instant.now().toString().getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.SYNC);
        } catch (IOException e) {
            Log.warn("journal: cannot write the clean-exit marker");
        }
    }

    public synchronized void clearCleanExit() {
        try { Files.deleteIfExists(cleanExitMarker); } catch (IOException ignored) { }
    }

    private void rewrite() {
        try {
            StringBuilder sb = new StringBuilder();
            for (Entry e : entries) sb.append(toJson(e)).append('\n');
            Files.write(journalFile, sb.toString().getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.SYNC);
        } catch (IOException e) {
            Log.error("journal: cannot rewrite " + journalFile, e);
        }
    }

    private static String toJson(Entry e) {
        StringBuilder sb = new StringBuilder("{");
        Map<String, Object> m = e.toMap();
        boolean first = true;
        for (Map.Entry<String, Object> kv : m.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('"').append(kv.getKey()).append("\":\"").append(esc(str(kv.getValue()))).append('"');
        }
        return sb.append('}').toString();
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}
