package com.dsx.ai;

import com.dsx.core.AppPaths;
import com.dsx.core.Log;
import com.dsx.core.Settings;

import java.util.List;

/**
 * Lisa answers from one place: the language model installed on this machine.
 *
 * <p>There is no endpoint, no key and no network path. When the local model cannot start, the reply says exactly
 * why, and a small rule-based preset answers questions about this build's own features, labelled as the preset it
 * is. Nothing is sent anywhere, so the privacy line on the page is true without a caveat.
 */
public final class Assistant {

    public static final class Reply {
        public final String text;
        public final boolean fromModel;
        public final String source;         // "local model" when this machine answered, null otherwise
        public final String suggestedTheme; // nullable
        public final String error;          // nullable, human readable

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

    public Assistant(Settings settings) {
        this.settings = settings;
        this.localModel = new com.dsx.ai.llm.LocalLlm(settings);
        this.chatStore = new ChatStore(AppPaths.root().resolve("conversation.json"));
        this.memoryStore = new MemoryStore(AppPaths.root().resolve("memory-notes.json"));
        this.personas = new Personas(AppPaths.root().resolve("personas.json"));
        this.personas.ensureDefaults();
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
        return Preset.answer(userText, this);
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
}
