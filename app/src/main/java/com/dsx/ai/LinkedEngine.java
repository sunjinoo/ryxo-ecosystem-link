package com.dsx.ai;

import com.dsx.core.Log;
import com.dsx.integration.AiLink;
import com.dsx.integration.LinkStatus;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * The RYXO AI engine, reached over the integration protocol this desktop already speaks.
 *
 * <p>Nothing new is defined here: the same link file, the same session handshake, the same permission answers the
 * Integration Manager already uses. This class only puts that into the same Answer shape the built-in engine
 * returns, and turns every failure into a reason the router reports, so a broken link is a fallback and never an
 * error in front of the user.
 */
public final class LinkedEngine implements AiEngine, AutoCloseable {

    private final String desktopId;
    private final String edition;
    private final String version;
    private AiLink.Session session;

    public LinkedEngine(String desktopId, String edition, String version) {
        this.desktopId = desktopId == null ? "" : desktopId;
        this.edition = edition == null ? "" : edition;
        this.version = version == null ? "" : version;
    }

    @Override
    public String id() {
        return RYXO_AI;
    }

    @Override
    public String readiness() {
        try {
            if (!LinkStatus.linked(desktopId, edition, version)) return "not-linked";
        } catch (RuntimeException | LinkageError e) {
            return "link-unavailable";
        }
        return "";
    }

    @Override
    public Answer ask(List<Turn> history, String question) {
        String why = readiness();
        if (!why.isEmpty()) return new Answer(null, RYXO_AI, why, false);
        try {
            if (session == null || !session.usable()) {
                session = AiLink.Session.open(desktopId, edition, version);
            }
            if (session == null || session.answer == null) return new Answer(null, RYXO_AI, "no-answer", false);
            if (!session.answer.ok) {
                String state = session.answer.state == null || session.answer.state.isBlank()
                        ? "refused" : session.answer.state;
                return new Answer(null, RYXO_AI, state, false);
            }
            Map<String, Object> reply = session.ask(question);
            String text = str(reply == null ? null : reply.get("answer"));
            if (text.isBlank()) {
                String state = str(reply == null ? null : reply.get("state"));
                return new Answer(null, RYXO_AI, state.isBlank() ? "empty-answer" : state, false);
            }
            return Answer.of(text, RYXO_AI, false);
        } catch (IOException e) {
            closeQuietly();
            Log.warn("RYXO AI did not answer; the built-in engine will: " + Log.describe(e));
            return new Answer(null, RYXO_AI, "io", false);
        } catch (RuntimeException e) {
            closeQuietly();
            Log.warn("RYXO AI link failed; the built-in engine will: " + Log.describe(e));
            return new Answer(null, RYXO_AI, "error", false);
        }
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private void closeQuietly() {
        try {
            if (session != null) session.close();
        } catch (RuntimeException ignored) {
            // closing a dead socket is not worth a message
        }
        session = null;
    }

    @Override
    public void close() {
        closeQuietly();
    }
}
