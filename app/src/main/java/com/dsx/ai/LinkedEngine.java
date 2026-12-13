package com.dsx.ai;

import com.dsx.core.Log;
import com.dsx.integration.LinkStatus;

import java.util.List;
import java.util.Map;

/**
 * The RYXO AI engine, reached over the integration protocol this desktop already uses.
 *
 * <p>Nothing new is defined here: the same link file, the same session handshake, the same permission answers the
 * Integration Manager already uses. This class only puts that into the same Answer shape the built-in engines return,
 * and turns every failure into a reason the router reports, so a broken link is a fallback and never an error in front
 * of the user.
 *
 * <p>The protocol classes are reached by name, never imported. Lite and Max are cut without them, and a class that
 * ships in every edition may not reference one an edition does not carry: that direct reference is a
 * NoClassDefFoundError the moment the class loads, which is how those two editions used to die before a window opened.
 * The shape reached here is the one the protocol documents: {@code Session.open(port, edition, record, nonce)},
 * {@code usable()}, {@code ask(String)} returning the reply map, {@code close()}, and the public {@code answer} field
 * with its {@code ok} and {@code state}.
 */
public final class LinkedEngine implements AiEngine, AutoCloseable {

    private static final String SESSION_CLASS = "com.dsx.integration.AiLink$Session";

    /**
     * The port the link dials. It is the same value as {@code AiLink.PORT} and is written here rather than referenced,
     * because Lite and Max are cut without that class. A test or a probe points it at its own listener.
     */
    public static volatile int port = 47211;

    private final String desktopId;
    private final String edition;
    private final String version;
    /** The signed record this build may present, or null when there is nothing honest to send. */
    private final String recordJson;
    private Object session;
    private Class<?> sessionType;

    public LinkedEngine(String desktopId, String edition, String version) {
        this(desktopId, edition, version, null);
    }

    public LinkedEngine(String desktopId, String edition, String version, String recordJson) {
        this.desktopId = desktopId == null ? "" : desktopId;
        this.edition = edition == null ? "" : edition;
        this.version = version == null ? "" : version;
        this.recordJson = recordJson == null || recordJson.isBlank() ? null : recordJson;
    }

    @Override
    public String id() {
        return RYXO_AI;
    }

    @Override
    public String readiness() {
        try {
            return LinkStatus.linked(desktopId, edition, version) ? "" : "not-linked";
        } catch (RuntimeException | LinkageError e) {
            return "link-unavailable";
        }
    }

    @Override
    public Answer ask(List<Turn> history, String question) {
        String why = readiness();
        if (!why.isEmpty()) return new Answer(null, RYXO_AI, why, false);
        try {
            // One session per question: the linked app may have closed or restarted since the last turn, and a
            // socket that outlived it would answer nothing. A fresh handshake costs a local round trip.
            open();
            if (session == null) return new Answer(null, RYXO_AI, "no-session", false);
            String state = answerState();
            if (!answerOk()) {
                return new Answer(null, RYXO_AI, state.isBlank() ? "refused" : state, false);
            }
            Object reply = sessionType.getMethod("ask", String.class).invoke(session, question);
            if (!(reply instanceof Map<?, ?> map)) return new Answer(null, RYXO_AI, "no-reply", false);
            // The answer travels in "answer"; the protocol document names the same field "text". Both are read, in
            // that order, so neither the shipped AI nor a strictly contract-shaped one is thrown away.
            String text = str(map.get("answer"));
            if (text.isBlank()) text = str(map.get("text"));
            if (text.isBlank()) {
                String replyState = str(map.get("state"));
                return new Answer(null, RYXO_AI, replyState.isBlank() ? "empty-answer" : replyState, false);
            }
            return Answer.of(text, RYXO_AI, false);
        } catch (ClassNotFoundException absent) {
            return new Answer(null, RYXO_AI, "link-unavailable", false);
        } catch (Exception e) {
            Log.warn("RYXO AI did not answer; the built-in engine will: " + Log.describe(e));
            return new Answer(null, RYXO_AI, "error", false);
        } finally {
            closeQuietly();
        }
    }

    private void open() throws Exception {
        sessionType = Class.forName(SESSION_CLASS);
        // The three arguments are the edition, the signed record and the nonce this session sends, which is the shape
        // the protocol's open takes. Passing anything else here makes the pair line malformed on the AI's side.
        Object s = sessionType.getMethod("open", int.class, String.class, String.class, String.class)
                .invoke(null, port, edition, recordJson, nonce());
        session = s;
    }

    /** A fresh nonce for one pairing, so a stale answer cannot be read as the answer to this one. */
    private static String nonce() {
        return String.format("%08x%04x", System.nanoTime() & 0xffffffffL,
                java.util.concurrent.ThreadLocalRandom.current().nextInt(0x10000));
    }

    private boolean usable() {
        try {
            Object u = sessionType.getMethod("usable").invoke(session);
            return Boolean.TRUE.equals(u);
        } catch (Exception e) {
            return false;
        }
    }

    private Object answerField() {
        try {
            return sessionType.getField("answer").get(session);
        } catch (Exception e) {
            return null;
        }
    }

    private boolean answerOk() {
        Object a = answerField();
        if (a == null) return false;
        try {
            return Boolean.TRUE.equals(a.getClass().getField("ok").get(a));
        } catch (Exception e) {
            return false;
        }
    }

    private String answerState() {
        Object a = answerField();
        if (a == null) return "";
        try {
            return str(a.getClass().getField("state").get(a));
        } catch (Exception e) {
            return "";
        }
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private void closeQuietly() {
        try {
            if (session != null && sessionType != null) sessionType.getMethod("close").invoke(session);
        } catch (Exception ignored) {
            // closing a dead socket is not worth a message
        }
        session = null;
    }

    @Override
    public void close() {
        closeQuietly();
    }
}
