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
import java.util.Map;

/**
 * The single main conversation, written to disk on this machine. Nothing leaves the computer: the file is a
 * plain JSON document in the app's own folder. Starting a new conversation archives the old one rather than
 * deleting it, so nothing the user said is lost by accident.
 */
public final class ChatStore {

    public static final class Msg {
        public final String role;
        public final String text;
        public final long ts;

        public Msg(String role, String text, long ts) {
            this.role = role; this.text = text; this.ts = ts;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("role", role);
            m.put("text", text);
            m.put("ts", ts);
            return m;
        }

        @SuppressWarnings("unchecked")
        static Msg fromMap(Map<String, Object> m) {
            Object ts = m.get("ts");
            return new Msg(Json.str(m, "role", "user"), Json.str(m, "text", ""),
                    ts instanceof Number ? ((Number) ts).longValue() : 0L);
        }
    }

    private final Path file;
    private final Path archiveDir;

    public ChatStore(Path file) {
        this.file = file;
        this.archiveDir = file.getParent() == null ? Path.of(".") : file.getParent().resolve("conversations");
    }

    public Path file() { return file; }

    private boolean pinned;
    private final Map<Integer, String> ratings = new LinkedHashMap<>();

    public boolean pinned() { return pinned; }

    public void setPinned(boolean value) {
        List<Msg> msgs = load();   // reading repopulates the stored flags, so set this one after it
        this.pinned = value;
        save(msgs);
    }

    public Map<Integer, String> ratings() { return new LinkedHashMap<>(ratings); }

    /** Records the user's judgement of one answer: "good" or "bad". */
    public void rate(int messageIndex, String rating) {
        List<Msg> msgs = load();
        if ("good".equals(rating) || "bad".equals(rating)) ratings.put(messageIndex, rating);
        else ratings.remove(messageIndex);
        save(msgs);
    }

    @SuppressWarnings("unchecked")
    public List<Msg> load() {
        List<Msg> out = new ArrayList<>();
        ratings.clear();
        try {
            if (!Files.exists(file)) return out;
            String json = Files.readString(file, StandardCharsets.UTF_8);
            Object parsed = Json.parse(json);
            Object messages = parsed;
            if (parsed instanceof Map) {
                Map<String, Object> root = (Map<String, Object>) parsed;
                messages = root.get("messages");
                pinned = Boolean.TRUE.equals(root.get("pinned"));
                Object r = root.get("ratings");
                if (r instanceof Map) {
                    for (Map.Entry<String, Object> e : ((Map<String, Object>) r).entrySet()) {
                        try { ratings.put(Integer.parseInt(e.getKey()), String.valueOf(e.getValue())); } catch (Exception ignored) { }
                    }
                }
            }
            if (messages instanceof List) {
                for (Object o : (List<Object>) messages) if (o instanceof Map) out.add(Msg.fromMap((Map<String, Object>) o));
            }
        } catch (Exception e) {
            Log.warn("conversation could not be read: " + Log.describe(e));
        }
        return out;
    }

    public void save(List<Msg> messages) {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            List<Object> raw = new ArrayList<>();
            for (Msg m : messages) raw.add(m.toMap());
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("messages", raw);
            root.put("pinned", pinned);
            Map<String, Object> r = new LinkedHashMap<>();
            for (Map.Entry<Integer, String> e : ratings.entrySet()) r.put(String.valueOf(e.getKey()), e.getValue());
            root.put("ratings", r);
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, Json.write(root), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Log.error("conversation could not be written", e);
        }
    }

    /** Archives the current conversation and empties the live one. Returns the archive path, or null. */
    public Path newConversation() {
        try {
            List<Msg> existing = load();
            if (!existing.isEmpty()) {
                Files.createDirectories(archiveDir);
                Path archived = archiveDir.resolve("conversation-" + System.currentTimeMillis() + ".json");
                Files.copy(file, archived, StandardCopyOption.REPLACE_EXISTING);
                save(new ArrayList<>());
                return archived;
            }
            save(new ArrayList<>());
        } catch (Exception e) {
            Log.warn("could not archive the conversation: " + Log.describe(e));
        }
        return null;
    }
}
