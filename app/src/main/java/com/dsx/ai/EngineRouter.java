package com.dsx.ai;

import com.dsx.core.Log;
import com.dsx.core.Settings;

import java.util.List;

/**
 * Chooses which engine answers, and guarantees that one always does.
 *
 * <p>Two settings, three tiers. On the built-in setting the link is never opened: the model answers when this copy
 * carries one, and the command engine answers when it does not. On the RYXO AI setting the question is offered to the
 * linked app first, and the built-in tiers answer whenever the link is absent, not ready, refuses or fails. The router
 * records which engine answered and why it stepped down, which is what the page's badge shows, so the page cannot
 * claim an engine that did not answer.
 */
public final class EngineRouter {

    /** "builtin" (default) or "ryxo-ai". Built-in is the default, and that default is the point. */
    public static final String KEY_ENGINE = "ai.engine";
    public static final String MODE_BUILTIN = "builtin";

    /** What the page needs to say about the engines right now. */
    public static final class Status {
        public final String mode;
        public final String answeredBy;
        public final String fallbackReason;
        public final boolean linked;
        public final String linkedEdition;
        public final String modelState;

        Status(String mode, String answeredBy, String fallbackReason, boolean linked, String linkedEdition,
               String modelState) {
            this.mode = mode;
            this.answeredBy = answeredBy;
            this.fallbackReason = fallbackReason;
            this.linked = linked;
            this.linkedEdition = linkedEdition;
            this.modelState = modelState;
        }
    }

    private final String desktopId;
    private final String edition;
    private final String version;
    private final Settings settings;
    private final BuiltinEngine command;
    private final LocalModelEngine model;
    private LinkedEngine linked;
    private boolean linkClassAbsent;
    private volatile String answeredBy;
    private volatile String fallbackReason;
    private volatile String linkedEdition = "";

    public EngineRouter(Settings settings, DesktopActions actions, String desktopId, String edition, String version) {
        this(settings, actions, desktopId, edition, version, new LocalModelEngine());
    }

    /** The same router with the model engine handed in, which is how a test shows each fallback without moving files. */
    public EngineRouter(Settings settings, DesktopActions actions, String desktopId, String edition, String version,
                        LocalModelEngine model) {
        this.settings = settings;
        this.command = new BuiltinEngine(actions);
        this.model = model;
        this.desktopId = desktopId == null ? "" : desktopId;
        this.edition = edition == null ? "" : edition;
        this.version = version == null ? "" : version;
        this.linkedEdition = edition == null ? "" : edition;
        this.answeredBy = model.present() ? AiEngine.BUILTIN_MODEL : AiEngine.BUILTIN_COMMAND;
    }

    public String mode() {
        return AiEngine.RYXO_AI.equals(settings.getString(KEY_ENGINE, MODE_BUILTIN)) ? AiEngine.RYXO_AI : MODE_BUILTIN;
    }

    public void setMode(String mode) {
        settings.set(KEY_ENGINE, AiEngine.RYXO_AI.equals(mode) ? AiEngine.RYXO_AI : MODE_BUILTIN);
        settings.save();
    }

    public BuiltinEngine commandEngine() {
        return command;
    }

    public LocalModelEngine modelEngine() {
        return model;
    }

    /**
     * The linked engine, built on first use and never in the constructor: Lite and Max are cut without the linking
     * class, and touching it there is what stopped those editions from starting at all.
     */
    private LinkedEngine linked() {
        if (linked == null && !linkClassAbsent) {
            try {
                linked = new LinkedEngine(desktopId, edition, version);
            } catch (LinkageError | RuntimeException e) {
                linkClassAbsent = true;
                Log.info("this edition carries no RYXO AI link: " + Log.describe(e));
            }
        }
        return linked;
    }

    /** True only when the link is really there and usable. */
    public boolean linkLive() {
        LinkedEngine l = linked();
        return l != null && l.readiness().isEmpty();
    }

    /** Why RYXO AI cannot answer, or empty when it can. */
    public String linkState() {
        if (linkClassAbsent) return "link-unavailable";
        LinkedEngine l = linked();
        return l == null ? "link-unavailable" : l.readiness();
    }

    /** Blocking: call from a worker thread. Never throws, and never comes back without text. */
    public AiEngine.Answer ask(List<AiEngine.Turn> history, String question) {
        String mode = mode();
        String why = null;
        if (AiEngine.RYXO_AI.equals(mode)) {
            LinkedEngine l = linked();
            AiEngine.Answer a = l == null
                    ? new AiEngine.Answer(null, AiEngine.RYXO_AI, "link-unavailable", false)
                    : l.ask(history, question);
            if (a.ok()) {
                answeredBy = AiEngine.RYXO_AI;
                fallbackReason = null;
                return a;
            }
            why = a.fallbackReason == null ? "unavailable" : a.fallbackReason;
            Log.info("the assistant stepped down from RYXO AI: " + why);
        }
        // A desktop command is carried out by the command engine before any model is asked: it is exact, it is
        // instant, and it is the one thing a small model cannot be trusted with.
        AiEngine.Answer act = command.act(question);
        if (act != null && act.ok()) {
            answeredBy = AiEngine.BUILTIN_COMMAND;
            fallbackReason = why;
            return new AiEngine.Answer(act.text, AiEngine.BUILTIN_COMMAND, why, act.ranAction);
        }
        AiEngine.Answer m = model.ask(history, question);
        if (m.ok()) {
            answeredBy = AiEngine.BUILTIN_MODEL;
            fallbackReason = why;
            return new AiEngine.Answer(m.text, AiEngine.BUILTIN_MODEL, why, m.ranAction);
        }
        String modelWhy = m.fallbackReason == null ? "unavailable" : m.fallbackReason;
        String reason = why == null ? modelWhy : why + "+" + modelWhy;
        AiEngine.Answer c = command.ask(history, question);
        answeredBy = AiEngine.BUILTIN_COMMAND;
        fallbackReason = reason;
        return new AiEngine.Answer(c.ok() ? c.text : "", AiEngine.BUILTIN_COMMAND, reason, c.ranAction);
    }

    public Status status() {
        boolean live = linkLive();
        String edition = live ? linkedEdition : "";
        command.setLinkState(live, edition);
        return new Status(mode(), answeredBy, fallbackReason, live, edition, model.readiness());
    }

    public void close() {
        if (linked != null) linked.close();
    }
}
