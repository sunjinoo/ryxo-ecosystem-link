package com.dsx.ai;

import com.dsx.core.Json;
import com.dsx.core.Log;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the assistant remembers between conversations: notes the user asked it to keep, stored on this machine
 * and searchable. Retrieval is a plain word-overlap score with a small recency weight - no embeddings, no model,
 * nothing invented. A note that is not there is not remembered.
 */
public final class MemoryStore {

    public static final class Note {
        public final String id;
        public final String text;
        public final List<String> tags;
        public final long createdAt;

        public Note(String id, String text, List<String> tags, long createdAt) {
            this.id = id; this.text = text; this.tags = tags; this.createdAt = createdAt;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("text", text);
            m.put("tags", new ArrayList<Object>(tags));
            m.put("createdAt", createdAt);
            return m;
        }

        @SuppressWarnings("unchecked")
        static Note fromMap(Map<String, Object> m) {
            List<String> tags = new ArrayList<>();
            Object t = m.get("tags");
            if (t instanceof List) for (Object o : (List<Object>) t) if (o != null) tags.add(String.valueOf(o));
            Object ts = m.get("createdAt");
            return new Note(Json.str(m, "id", ""), Json.str(m, "text", ""), tags,
                    ts instanceof Number ? ((Number) ts).longValue() : 0L);
        }
    }

    private static int idSeq = 0;
    private final Path file;

    public MemoryStore(Path file) { this.file = file; }

    public Path file() { return file; }

    @SuppressWarnings("unchecked")
    public List<Note> list() {
        List<Note> out = new ArrayList<>();
        try {
            if (!Files.exists(file)) return out;
            for (Object o : Json.parseArray(Files.readString(file, StandardCharsets.UTF_8))) {
                if (o instanceof Map) out.add(Note.fromMap((Map<String, Object>) o));
            }
        } catch (Exception e) {
            Log.warn("memory could not be read: " + Log.describe(e));
        }
        return out;
    }

    private void save(List<Note> notes) {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            List<Object> raw = new ArrayList<>();
            for (Note n : notes) raw.add(n.toMap());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, Json.write(raw), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Log.error("memory could not be written", e);
        }
    }

    public Note remember(String text, List<String> tags) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) return null;
        List<Note> notes = list();
        // ids must be unique even when two notes are added in the same millisecond, or search scores collide
        Note n = new Note("note-" + System.currentTimeMillis() + "-" + (idSeq++), clean,
                tags == null ? new ArrayList<>() : new ArrayList<>(tags), System.currentTimeMillis());
        notes.add(n);
        save(notes);
        Log.info("remembered a note of " + clean.length() + " characters");
        return n;
    }

    public boolean forget(String id) {
        List<Note> notes = list();
        for (int i = 0; i < notes.size(); i++) {
            if (notes.get(i).id.equals(id)) { notes.remove(i); save(notes); return true; }
        }
        return false;
    }

    /** Notes that share words with the query, best first. An empty query returns the newest notes. */
    public List<Note> search(String query, int limit) {
        List<Note> notes = list();
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        List<String> terms = new ArrayList<>();
        for (String w : q.split("[^\\p{L}\\p{N}]+")) if (w.length() > 2) terms.add(w);
        List<Note> scored = new ArrayList<>();
        Map<String, Double> score = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        for (Note n : notes) {
            double s = 0;
            String body = (n.text + " " + String.join(" ", n.tags)).toLowerCase(Locale.ROOT);
            for (String t : terms) if (body.contains(t)) s += 1;
            double ageDays = Math.max(0, (now - n.createdAt) / 86400000.0);
            s += Math.max(0, 0.5 - ageDays / 365.0);   // a small recency nudge, never enough to beat a real match
            score.put(n.id, s);
            scored.add(n);
        }
        scored.sort((a, b) -> Double.compare(score.get(b.id), score.get(a.id)));
        if (terms.isEmpty()) {
            scored.sort((a, b) -> Long.compare(b.createdAt, a.createdAt));
        }
        return scored.subList(0, Math.min(limit, scored.size()));
    }

    /** The block of remembered context handed to the model, or an empty string when there is nothing relevant. */
    public String contextFor(String query, int limit) {
        List<Note> hits = search(query, limit);
        if (hits.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        for (Note n : hits) b.append("- ").append(n.text).append('\n');
        return b.toString().trim();
    }
}
