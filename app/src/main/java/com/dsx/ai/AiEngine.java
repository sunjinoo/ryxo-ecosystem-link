package com.dsx.ai;

import java.util.List;

/**
 * One thing that can answer in the assistant page.
 *
 * <p>Three of them exist and the page always says which one answered: the local model this build carries (Infinity
 * only), the command engine that needs nothing and ships with that same edition, and RYXO AI when the two apps are
 * linked. The assistant is Infinity only - the Max and Lite editions remove the page and everything behind it - so
 * the command engine is not in every edition either.
 * They share this shape so the page cannot tell them apart by accident, and so a failing engine is a fallback with a
 * reason rather than an error in front of the person using the app.
 */
public interface AiEngine {

    /** One earlier turn, for the engines that use context. */
    final class Turn {
        public final String role;   // "user" or "assistant"
        public final String text;

        public Turn(String role, String text) {
            this.role = role;
            this.text = text == null ? "" : text;
        }
    }

    /** What one turn produced. {@code text} is null only when this engine failed; the router never returns that. */
    final class Answer {
        public final String text;
        public final String engineId;
        public final String fallbackReason;
        public final boolean ranAction;

        public Answer(String text, String engineId, String fallbackReason, boolean ranAction) {
            this.text = text;
            this.engineId = engineId;
            this.fallbackReason = fallbackReason;
            this.ranAction = ranAction;
        }

        public static Answer of(String text, String engineId, boolean ranAction) {
            return new Answer(text, engineId, null, ranAction);
        }

        public boolean ok() {
            return text != null && !text.isBlank();
        }
    }

    /** The local model this build carries. Infinity only, because only Infinity ships the model. */
    String BUILTIN_MODEL = "builtin-model";
    /** The command engine: no model, no network, no account, and it ships wherever the assistant does. */
    String BUILTIN_COMMAND = "builtin-command";
    /** The RYXO AI application, over the integration protocol. */
    String RYXO_AI = "ryxo-ai";

    String id();

    /** Empty when this engine can answer right now, otherwise the one reason it cannot. */
    String readiness();

    /** Blocking: call from a worker thread. Never throws. */
    Answer ask(List<Turn> history, String question);
}
