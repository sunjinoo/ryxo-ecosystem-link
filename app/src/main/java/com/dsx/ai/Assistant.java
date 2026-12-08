package com.dsx.ai;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.core.Settings;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Two answering paths, and the interface always says which one produced an answer.
 *
 * 1. Model path: only when the user has stored their own API key. Requests go to the endpoint they configured,
 *    in the OpenAI chat-completions shape. The key is read from a separate file with owner-only permissions and is
 *    never written to the log, the settings file, the UI, or a crash report.
 * 2. Preset path: a deterministic rule-based assistant that answers from this build's own capabilities and from the
 *    live counters. It is labelled as a preset everywhere it speaks, because it is not a language model.
 */
public final class Assistant {

    public static final class Reply {
        public final String text;
        public final boolean fromModel;
        public final String source;      // "local model" when this machine answered, null otherwise
        public final String suggestedTheme; // nullable
        public final String error;         // nullable, human readable

        Reply(String text, boolean fromModel, String suggestedTheme, String error) {
            this(text, fromModel, suggestedTheme, error, null);
        }

        Reply(String text, boolean fromModel, String suggestedTheme, String error, String source) {
            this.text = text;
            this.fromModel = fromModel;
            this.suggestedTheme = suggestedTheme;
            this.error = error;
            this.source = source;
        }
    }

    /** A single turn kept in memory by the view. */
    public static final class Turn {
        public final String role; // "user" or "assistant"
        public final String text;
        public Turn(String role, String text) { this.role = role; this.text = text; }
    }

    private final Settings settings;
    private final com.dsx.ai.llm.LocalLlm localModel;
    private final ChatStore chatStore;
    private final MemoryStore memoryStore;
    private final Personas personas;
    private final Path keyFile;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    public Assistant(Settings settings) {
        this.settings = settings;
        this.keyFile = AppPaths.root().resolve("ai.key");
        this.localModel = new com.dsx.ai.llm.LocalLlm(settings);
        this.chatStore = new ChatStore(AppPaths.root().resolve("conversation.json"));
        this.memoryStore = new MemoryStore(AppPaths.root().resolve("memory-notes.json"));
        this.personas = new Personas(AppPaths.root().resolve("personas.json"));
        this.personas.ensureDefaults();
    }

    public String endpoint() {
        Object v = settings.get("ai.endpoint", "https://api.openai.com/v1/chat/completions");
        return v == null ? "" : String.valueOf(v).trim();
    }

    public String model() {
        Object v = settings.get("ai.model", "gpt-4o-mini");
        return v == null ? "" : String.valueOf(v).trim();
    }

    public void setEndpoint(String s) { settings.set("ai.endpoint", s == null ? "" : s.trim()); }

    public void setModel(String s) { settings.set("ai.model", s == null ? "" : s.trim()); }

    public Path keyFile() { return keyFile; }

    /** True only when a non-empty key is on disk. Never reveals the key itself. */
    public boolean configured() {
        String k = readKey();
        return k != null && !k.isBlank();
    }

    public String readKey() {
        try {
            if (!Files.exists(keyFile)) return null;
            return new String(Files.readAllBytes(keyFile), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            Log.error("could not read the AI key file", e);
            return null;
        }
    }

    /** Stores the key owner-read/write only where the filesystem supports POSIX permissions. */
    public void saveKey(String key) throws IOException {
        Files.write(keyFile, key.getBytes(StandardCharsets.UTF_8));
        try {
            Set<PosixFilePermission> perms = EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
            Files.setPosixFilePermissions(keyFile, perms);
        } catch (UnsupportedOperationException ignored) {
            // Windows: the file inherits the user profile ACL, which is already per-user.
        }
        Log.info("AI key stored in " + keyFile + " (value not logged)");
    }

    public void clearKey() {
        try {
            Files.deleteIfExists(keyFile);
            Log.info("AI key removed");
        } catch (IOException e) {
            Log.error("could not remove the AI key file", e);
        }
    }

    /** Blocking. Call from a worker thread, never from the JavaFX thread. */
    public Reply ask(String userText, List<Turn> history) {
        String localWhy = localModel.readiness();
        if (localWhy.isEmpty()) {
            StringBuilder prompt = new StringBuilder(personaPrompt());
            String recalled = memoryStore.contextFor(userText, 4);
            if (!recalled.isEmpty()) {
                prompt.append("Things the user asked you to remember, from this machine only:\n")
                        .append(recalled).append("\n\n");
            }
            for (Turn t : history.subList(Math.max(0, history.size() - 6), history.size())) {
                prompt.append(t.role).append(": ").append(t.text).append('\n');
            }
            prompt.append("user: ").append(userText).append("\nassistant:");
            com.dsx.ai.llm.LocalLlm.Answer a = localModel.generate(prompt.toString(), 160);
            if (a.ok) return new Reply(a.text, true, null, null, "local model");
            Log.warn("local model did not answer: " + a.error);
            return new Reply(null, false, null, "Local model: " + a.error);
        }
        if (!configured()) {
            Reply r = Preset.answer(userText, this);
            return r;
        }
        try {
            return callModel(userText, history);
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            Log.error("AI request failed", e);
            return new Reply(null, true, null, "Request failed: " + msg);
        }
    }

    /** The conversation as stored on disk, and what the assistant remembers. */
    public ChatStore chat() { return chatStore; }

    public MemoryStore memory() { return memoryStore; }

    public com.dsx.ai.llm.LocalLlm localModel() { return localModel; }

    public Personas personas() { return personas; }

    /** The persona and language the user picked, in the words the model is given. */
    private String personaPrompt() {
        Personas.Persona p = personas.active();
        String name = p == null ? "the assistant" : p.name;
        String lang = personas.activeLanguageId();
        String language = "ar-EG".equals(lang) ? "Egyptian Arabic (write in Arabic, as Egyptians speak it)"
                : ("en".equals(lang) ? "English" : lang);
        String cutoff = com.dsx.ai.llm.LlmManifest.QWEN_05B_Q4KM.knowledgeCutoff;
        return "You are " + name + ", the assistant inside RYXO, a desktop customisation app running on this machine. "
                + "Answer in " + language + ". Be brief and concrete. "
                + "Your knowledge ends in 2024 and the publisher declares no exact cut-off, so if you are asked about anything later, say so plainly. "
                + "Never invent system values, download links, version numbers or test results.\n\n";
    }

    private Reply callModel(String userText, List<Turn> history) throws IOException, InterruptedException {
        List<Object> messages = new ArrayList<>();
        messages.add(msg("system",
                "You are the assistant inside Ryxo, a desktop customisation app. "
                        + "Answer briefly and concretely. Never invent system values, download links, version numbers or test results; "
                        + "if you do not know something about this machine, say so and name the page that shows it."));
        int start = Math.max(0, history.size() - 12);
        for (Turn t : history.subList(start, history.size())) messages.add(msg(t.role, t.text));
        messages.add(msg("user", userText));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model());
        body.put("messages", messages);
        body.put("temperature", 0.4);

        HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint()))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + readKey())
                .POST(HttpRequest.BodyPublishers.ofString(Json.write(body), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() / 100 != 2) {
            String snippet = res.body() == null ? "" : res.body().replaceAll("\\s+", " ").trim();
            if (snippet.length() > 300) snippet = snippet.substring(0, 300) + "...";
            return new Reply(null, true, null, "The endpoint answered HTTP " + res.statusCode() + ". " + snippet);
        }
        Map<String, Object> root = Json.parseObject(res.body());
        List<Object> choices = Json.list(root, "choices");
        if (choices.isEmpty()) return new Reply(null, true, null, "The endpoint returned no choices.");
        Map<String, Object> first = asMap(choices.get(0));
        Map<String, Object> message = Json.obj(first, "message");
        String text = Json.str(message, "content", "");
        if (text.isBlank()) return new Reply(null, true, null, "The endpoint returned an empty message.");
        return new Reply(text.trim(), true, null, null);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
    }

    private static Map<String, Object> msg(String role, String content) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    /** A tiny round trip used by the Test button, so "connected" is a measured fact, not a claim. */
    public Reply test() {
        if (!configured()) return new Reply(null, false, null, "No key is stored, so there is nothing to test.");
        long t0 = System.currentTimeMillis();
        Reply r = ask("Reply with the single word: ready", new ArrayList<>());
        if (r.error != null) return r;
        long ms = System.currentTimeMillis() - t0;
        return new Reply("Endpoint answered in " + ms + " ms with: \"" + shorten(r.text) + "\"", true, null, null);
    }

    private static String shorten(String s) {
        String one = s == null ? "" : s.replaceAll("\\s+", " ").trim();
        return one.length() > 60 ? one.substring(0, 60) + "..." : one;
    }
}
