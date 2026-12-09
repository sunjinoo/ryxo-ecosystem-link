package com.ryxo.ai.docs;

import com.ryxo.ai.core.Json;
import com.ryxo.ai.core.Log;
import com.ryxo.ai.core.Util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Notes on this machine: one JSON file per note, newest edit first. Nothing here leaves the disk. */
public final class NotesStore {

    private final Path dir;

    public NotesStore(Path dir) {
        this.dir = dir;
        try { Files.createDirectories(dir); } catch (IOException e) { Log.error("notes", "cannot make the notes folder", e); }
    }

    public Path dir() { return dir; }

    public Note create(String title) {
        Note n = new Note(Util.shortId(), title);
        save(n);
        return n;
    }

    public void save(Note n) {
        if (n == null) return;
        n.touch();
        try {
            Files.writeString(fileFor(n.id), Json.write(n.toMap()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Log.warn("notes", "cannot save a note: " + e.getMessage());
        }
    }

    public Note load(String id) {
        Path f = fileFor(id);
        if (!Files.isRegularFile(f)) return null;
        try {
            Map<String, Object> m = Json.parseObject(Files.readString(f, StandardCharsets.UTF_8));
            return m == null ? null : Note.fromMap(m);
        } catch (Exception e) {
            Log.warn("notes", "cannot read a note: " + e.getMessage());
            return null;
        }
    }

    public void delete(String id) {
        try { Files.deleteIfExists(fileFor(id)); } catch (IOException e) { Log.warn("notes", "cannot delete: " + e.getMessage()); }
    }

    /** Every note, most recently edited first. */
    public List<Note> list() {
        List<Note> out = new ArrayList<Note>();
        if (!Files.isDirectory(dir)) return out;
        try (var stream = Files.list(dir)) {
            for (Path p : stream.filter(x -> x.getFileName().toString().endsWith(".json")).toList()) {
                Note n = load(p.getFileName().toString().replace(".json", ""));
                if (n != null) out.add(n);
            }
        } catch (IOException e) {
            Log.warn("notes", "cannot list the notes: " + e.getMessage());
        }
        out.sort(Comparator.comparing((Note n) -> n.updated).reversed());
        return out;
    }

    /** Notes whose title, headings, text or tags contain the words. Every word must appear somewhere. */
    public List<Note> search(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
        if (q.isEmpty()) return list();
        List<Note> out = new ArrayList<Note>();
        for (Note n : list()) {
            String hay = n.haystack();
            boolean all = true;
            for (String word : q.split("\\s+")) if (!hay.contains(word)) { all = false; break; }
            if (all) out.add(n);
        }
        return out;
    }

    private Path fileFor(String id) { return dir.resolve(id + ".json"); }
}
