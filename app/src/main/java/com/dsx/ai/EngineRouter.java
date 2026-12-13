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
    /** Whether this desktop may use the link at all. Turning it off is the manual disconnect. */
    public static final String KEY_LINK_USE = "ai.link.use";
    public static final String MODE_BUILTIN = "builtin";

    /** What the page needs to say about the engines right now. */
    public static final class Status {
        public final String mode;
        public final String answeredBy;
        public final String fallbackReason;
        public final boolean linked;
        public final String linkedEdition;
        public final String modelState;
        public final boolean linkAllowed;

        Status(String mode, String answeredBy, String fallbackReason, boolean linked, String linkedEdition,
               String modelState, boolean linkAllowed) {
            this.linkAllowed = linkAllowed;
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
    /** The signed record this desktop may present to RYXO AI, or null when there is nothing honest to send. */
    private final String recordJson;
    private final Settings settings;
    private final BuiltinEngine command;
    private final LocalModelEngine model;
    private AiEngine linkEngine;
    private LinkedEngine linked;
    private boolean linkClassAbsent;
    private volatile String answeredBy;
    private volatile String fallbackReason;
    private volatile String linkedEdition = "";

    public EngineRouter(Settings settings, DesktopActions actions, String desktopId, String edition, String version) {
        this(settings, actions, desktopId, edition, version, new LocalModelEngine());
    }

    /**
     * The same router carrying the signed record the assistant's page found for this build, so a question offered to
     * RYXO AI arrives with the same record the Integration Manager sends rather than with an edition name in its place.
     */
    public EngineRouter(Settings settings, DesktopActions actions, String desktopId, String edition, String version,
                        String recordJson) {
        this(settings, actions, desktopId, edition, version, new LocalModelEngine(), null, recordJson);
    }

    /** The same router with the model engine handed in, which is how a test shows each fallback without moving files. */
    public EngineRouter(Settings settings, DesktopActions actions, String desktopId, String edition, String version,
                        LocalModelEngine model) {
        this(settings, actions, desktopId, edition, version, model, null, null);
    }

    /**
     * The same router with the link tier handed in, which is how a test shows what happens when RYXO AI answers,
     * refuses, or is not there at all, without a second application on the other end of the socket.
     */
    public EngineRouter(Settings settings, DesktopActions actions, String desktopId, String edition, String version,
                        LocalModelEngine model, AiEngine linkEngine) {
        this(settings, actions, desktopId, edition, version, model, linkEngine, null);
    }

    /** The full router: the model and the link tier handed in, and the record this desktop may present. */
    public EngineRouter(Settings settings, DesktopActions actions, String desktopId, String edition, String version,
                        LocalModelEngine model, AiEngine linkEngine, String recordJson) {
        this.settings = settings;
        this.command = new BuiltinEngine(actions);
        this.model = model;
        this.linkEngine = linkEngine;
        this.desktopId = desktopId == null ? "" : desktopId;
        this.edition = edition == null ? "" : edition;
        this.version = version == null ? "" : version;
        this.recordJson = recordJson;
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
    private AiEngine linkEngine() {
        if (linkEngine == null && !linkClassAbsent) {
            try {
                linked = new LinkedEngine(desktopId, edition, version, recordJson);
                linkEngine = linked;
            } catch (LinkageError | RuntimeException e) {
                linkClassAbsent = true;
                Log.info("this edition carries no RYXO AI link: " + Log.describe(e));
            }
        }
        return linkEngine;
    }

    /** Whether the person has left the link available to this desktop. */
    public boolean linkAllowed() {
        return settings.getBool(KEY_LINK_USE, true);
    }

    /** The manual disconnect and its undo. Nothing about the other app changes: this desktop stops using it. */
    public void setLinkAllowed(boolean allowed) {
        settings.set(KEY_LINK_USE, allowed);
        settings.save();
        if (!allowed) close();
    }

    /** True only when the link is really there, usable, and allowed. */
    public boolean linkLive() {
        return linkState().isEmpty();
    }

    /** Why RYXO AI cannot answer, or empty when it can. */
    public String linkState() {
        if (!linkAllowed()) return "disconnected";
        if (linkClassAbsent) return "link-unavailable";
        AiEngine l = linkEngine();
        return l == null ? "link-unavailable" : l.readiness();
    }

    /**
     * Which engine would answer the next question, as the settings page puts it.
     *
     * <p>Computed, never remembered: the mode that is set, the link that is there, and the model this copy carries.
     * The assistant page's badge shows what actually answered; this shows what will.
     */
    public String nextEngine() {
        if (AiEngine.RYXO_AI.equals(mode()) && linkLive()) return AiEngine.RYXO_AI;
        if (model.readiness().isEmpty()) return AiEngine.BUILTIN_MODEL;
        return AiEngine.BUILTIN_COMMAND;
    }

    /** Blocking: call from a worker thread. Never throws, and never comes back without text. */
    public AiEngine.Answer ask(List<AiEngine.Turn> history, String question) {
        String mode = mode();
        String why = null;
        if (AiEngine.RYXO_AI.equals(mode)) {
            AiEngine l = linkEngine();
            String linkWhy = linkState();
            AiEngine.Answer a = !linkWhy.isEmpty()
                    ? new AiEngine.Answer(null, AiEngine.RYXO_AI, linkWhy, false)
                    : (l == null ? new AiEngine.Answer(null, AiEngine.RYXO_AI, "link-unavailable", false)
                                 : l.ask(history, question));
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
        return new Status(mode(), answeredBy, fallbackReason, live, edition, model.readiness(), linkAllowed());
    }

    public void close() {
        if (linked != null) linked.close();
    }

    /** Whether the link tier was asked at all, for the tests that prove a disconnect is not a silent retry. */
    boolean linkAsked() {
        return linkEngine != null;
    }
}
