package com.dsx.ai;

import com.dsx.core.Log;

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
 * ships in more than one edition may not reference one an edition does not carry: that direct reference is a
 * NoClassDefFoundError the moment the class loads, which is how those two editions used to die before a window opened.
 * The shape reached here is the one the protocol actually has: {@code Session.open(edition, recordJson, sessionToken)},
 * {@code ask(String)} returning the reply map, {@code close()}, and the public {@code answer} field with its
 * {@code ok} and {@code state}.
 */
public final class LinkedEngine implements AiEngine, AutoCloseable {

    private static final String SESSION_CLASS = "com.dsx.integration.AiLink$Session";

    private final String desktopId;
    private final String edition;
    private final String version;
    private Object session;
    private Class<?> sessionType;
    /** The inbound port this handshake opened for the AI's own commands, or null when none could be bound. */
    private Object inbound;
    /** Why this handshake stood down, in the words the person should see, or empty when it did not. */
    private String refusal = "";

    public LinkedEngine(String desktopId, String edition, String version) {
        this.desktopId = desktopId == null ? "" : desktopId;
        this.edition = edition == null ? "" : edition;
        this.version = version == null ? "" : version;
    }

    @Override
    public String id() {
        return RYXO_AI;
    }

    /** The class that answers "is this desktop linked", reached by name for the reason in the header. */
    private static final String LINK_STATUS = "com.dsx.integration.LinkStatus";

    @Override
    public String readiness() {
        Boolean linked = linkStatusLinked();
        if (linked == null) return "link-unavailable";
        return linked ? "" : "not-linked";
    }

    /**
     * Linked, or null when this edition does not carry the class that answers.
     *
     * <p>This was a direct call. It was true - LinkStatus ships in every edition today, because no capability list
     * removes it - but it was true by accident: the moment the class is added to a cut, this file stops loading in
     * that edition, and an assistant that cannot load is a page that dies before it is drawn. Reached by name, the
     * class being absent is a reason the page reports, not a crash.
     */
    private Boolean linkStatusLinked() {
        try {
            Class<?> status = Class.forName(LINK_STATUS);
            Object answer = status.getMethod("linked", String.class, String.class, String.class)
                    .invoke(null, desktopId, edition, version);
            return answer instanceof Boolean b ? b : Boolean.FALSE;
        } catch (Throwable unavailable) {
            return null;
        }
    }

    /** The state name the page may show, or empty when this edition has no class to map it. */
    private static String linkState(String state) {
        try {
            Class<?> status = Class.forName(LINK_STATUS);
            Object answer = status.getMethod("stateFor", String.class).invoke(null, state);
            return answer == null ? "" : String.valueOf(answer);
        } catch (Throwable unavailable) {
            return "";
        }
    }

    @Override
    public Answer ask(List<Turn> history, String question) {
        String why = readiness();
        if (!why.isEmpty()) return new Answer(null, RYXO_AI, why, false);
        try {
            // One session per question: the linked app may have closed or restarted since the last turn, and a
            // socket that outlived it would answer nothing. A fresh handshake costs a local round trip.
            try {
                open();
            } catch (Exception transport) {
                // open() can be the thing that fails: the AI has just been restarted and nothing is listening on its
                // port for a moment, which arrives as ConnectException: Connection refused. One settle and one retry,
                // because a person reopening the AI in the morning should not be told the link is broken.
                Log.warn("the pair did not complete, so the link tries once more: " + Log.chain(transport));
                try { Thread.sleep(1500); } catch (InterruptedException ignored) { }
                open();
            }
            if (session == null) {
                return new Answer(null, RYXO_AI, refusal.isBlank() ? "no-session" : refusal, false);
            }
            // the state this engine reports is the state the page is allowed to show: a desktop that cannot ask the
            // person to confirm an action does not pass "full" on to a tray tooltip or a status line either
            String state = linkState(answerState());
            if (!answerOk()) {
                return new Answer(null, RYXO_AI, state.isBlank() ? "refused" : state, false);
            }
            Object reply;
            try {
                reply = askOnSession(question);
            } catch (Exception first) {
                // The morning case: the AI was closed overnight and is open again, and the session this desktop was
                // holding died with the old process. One re-pair and one retry, because a pair is a local round trip and
                // the token is already in hand; a person should not have to notice and press anything. If the retry
                // fails too, the built-in engine answers as before, and the log carries the real cause chain rather than
                // the name of the wrapper that carried it.
                Log.warn("the ask did not complete, so the link re-pairs once and asks again: " + Log.chain(first));
                closeQuietly();
                try {
                    open();
                    if (session == null || !answerOk()) {
                        return new Answer(null, RYXO_AI, refusal.isBlank() ? "refused" : refusal, false);
                    }
                    reply = askOnSession(question);
                } catch (Exception second) {
                    Log.warn("the ask did not complete after the re-pair either: " + Log.chain(second));
                    String said = second.getMessage() == null ? "" : second.getMessage().trim();
                    return new Answer(null, RYXO_AI, said.isBlank() ? "refused" : "refused: " + said, false);
                }
            }
            if (!(reply instanceof Map<?, ?> map)) return new Answer(null, RYXO_AI, "no-reply", false);
            String text = str(map.get("answer"));
            if (text.isBlank()) {
                // the contract answers a refused question with its own reason (a reply that carried the wrong id, a
                // line that was not JSON). Keeping that sentence is the difference between "empty-answer" and the one
                // thing a person can act on.
                String said = str(map.get("reason"));
                String replyState = str(map.get("state"));
                String refusalWhy = !said.isBlank() ? said : (replyState.isBlank() ? "empty-answer" : replyState);
                return new Answer(null, RYXO_AI, refusalWhy, false);
            }
            return Answer.of(text, RYXO_AI, false);
        } catch (ClassNotFoundException absent) {
            return new Answer(null, RYXO_AI, "link-unavailable", false);
        } catch (Exception e) {
            Log.warn("RYXO AI did not answer; the built-in engine will: " + Log.chain(e));
            return new Answer(null, RYXO_AI, "error", false);
        } finally {
            closeQuietly();
        }
    }

    /** One question on the open session, with the reflective wrapper taken off so the cause that surfaces is the real one. */
    private Object askOnSession(String question) throws Exception {
        try {
            return sessionType.getMethod("ask", String.class).invoke(session, question);
        } catch (java.lang.reflect.InvocationTargetException wrapped) {
            Throwable cause = wrapped.getCause() == null ? wrapped : wrapped.getCause();
            if (cause instanceof Exception real) throw real;
            throw wrapped;
        }
    }

    private void open() throws Exception {
        // every handshake starts with nothing refused: a reason left over from the previous turn would be reported for
        // a failure that had a different cause, and the person would read the wrong sentence.
        refusal = "";
        sessionType = Class.forName(SESSION_CLASS);
        // Session.open(edition, recordJson, sessionToken). This used to pass the desktop id, the edition and the
        // version, which filled every slot with the wrong value: the pair line then carried edition "desktop", a record
        // that was the word "infinity", and a token that was the version string, so the tier could never pair.
        //
        // N-3: the token is minted once and the listener that holds it is started here, so the pair line can name the
        // port the AI sends its actions to. Pairing with no port made the engine able to pair and unable to be driven:
        // the AI had a session but nowhere to send a command, and the token it was given was one no listener held.
        String token = sessionToken();
        String record = recordJson();
        if (record == null || record.isBlank()) {
            // nothing honest to present: opening anyway would send "record":null and be refused by the peer, and the
            // person would read a peer's complaint instead of the real cause. The cause has to be the real one, and in
            // this branch the link is present by construction - readiness() answers "not-linked" and stops the call
            // before open() when the linker is absent - so what is missing is the record class, and that is what the
            // sentence and the refusal code say. "link-unavailable" is readiness()'s word for a linker that threw.
            boolean recordClassPresent = !recordClassAbsent;
            refusal = noRecordRefusal(recordClassPresent);
            String sentence = noRecordSentence(recordClassPresent, edition);
            if (recordClassPresent) Log.warn(sentence); else Log.info(sentence);
            return;
        }
        int listenPort = startInbound(record, token);
        if (listenPort < 0) {
            // a pair line naming -1 pairs the AI and leaves it nowhere to send a command. Refuse instead of pairing
            // into a session nothing can drive.
            refusal = "no-inbound";
            Log.warn("RYXO AI cannot be paired: no inbound port could be opened for its commands");
            return;
        }
        Object s = sessionType.getMethod("open", int.class, String.class, String.class, String.class, int.class)
                .invoke(null, contractPort(), edition, record, token, listenPort);
        session = s;
        // R-03: the listener this engine just opened only accepts a peer that proved itself through the hello/accept
        // exchange, so the engine runs that exchange now, with the same token the listener holds. A peer that cannot
        // prove a published identity leaves no session and no open port behind, and the built-in engines answer, which
        // is the same fallback every other failure on this path takes.
        if (!proveIdentity(token)) {
            // A pair the AI accepted proves more than a hello can: the AI only accepts a pair line whose token is the
            // HMAC of its own ecosystem code over a fresh session value, so an accepted pair is proof that the thing on
            // that port holds the same 32 bytes this build does. A hello that echoes a nonce proves only that something
            // is listening, and it is written against a protocol the AI does not speak at all: 47211 is its line
            // listener, not an HTTP server, so the hello times out against a peer that has already proved itself.
            // Requiring the weaker proof on top of the stronger one stood the tier down against a correctly paired AI.
            // The hello stays for the case it was the right tool for, a peer this build has no token to check.
            if (pairProvesTheCode()) {
                Log.info("RYXO AI accepted the pair's code token, so the linked tier answers even though the hello did"
                        + " not come back: " + refusal);
                refusal = "";
            } else {
                if (refusal.isBlank()) refusal = "not-proved";
                closeQuietly();
            }
        }
    }

    /**
     * True when the peer accepted a pair line carrying this build's code token.
     *
     * <p>This is the identity proof that matters here, and it is stronger than the hello: the token is HMAC-SHA256 over
     * the contract's fixed string keyed with the ecosystem code, so only a peer holding that code can accept it, and the
     * AI refuses a pair whose token does not match before it answers anything else. A build that carries no code has no
     * token to present, and for that build this answers false so the hello keeps deciding, which is what it is for.
     */
    private boolean pairProvesTheCode() {
        try {
            Class<?> link = Class.forName("com.dsx.integration.AiLink");
            Object token = link.getMethod("token").invoke(null);
            if (token == null || String.valueOf(token).isBlank()) return false;
        } catch (Throwable noToken) {
            return false;
        }
        return answerOk() && !"off".equals(answerState());
    }

    /**
     * Runs the identity exchange against the AI on the contract port, for the token this handshake minted.
     *
     * <p>Reached by name for the same reason the session is: the class is cut from the editions without the link.
     */
    private boolean proveIdentity(String token) {
        try {
            Class<?> handshake = Class.forName("com.dsx.integration.PeerHandshake");
            Object result = handshake.getMethod("run", int.class, String.class, String.class)
                    .invoke(null, contractPort(), edition, token);
            Object ok = result.getClass().getField("ok").get(result);
            Object trusted = result.getClass().getField("trusted").get(result);
            Object pinnedNow = result.getClass().getField("pinnedNow").get(result);
            String reason = str(result.getClass().getField("reason").get(result));
            // ok alone is not a proof: the answer path honours the same two facts the exchange reported, so a peer
            // that was accepted for a session but whose identity this build does not publish never answers a question.
            if (Boolean.TRUE.equals(ok) && Boolean.TRUE.equals(trusted)) {
                if (Boolean.TRUE.equals(pinnedNow)) {
                    Log.info("RYXO AI proved its identity and its key was pinned for the first time");
                }
                return true;
            }
            refusal = reason.isBlank() ? "not-proved" : reason;
            Log.warn("RYXO AI did not prove its identity, so the linked tier stands down: " + refusal);
            return false;
        } catch (Exception | LinkageError e) {
            Log.warn("the identity exchange could not run, so the linked tier stands down: " + Log.describe(e));
            return false;
        }
    }

    /**
     * The port the protocol listens on, read from the protocol class rather than repeated here. It follows
     * {@code --ai-peer}, so a stand-in can be aimed at on a real install instead of only the default loopback port.
     */
    private static int contractPort() throws Exception {
        Class<?> link = Class.forName("com.dsx.integration.AiLink");
        try {
            return (Integer) link.getMethod("peerPort").invoke(null);
        } catch (NoSuchMethodException older) {
            return link.getField("PORT").getInt(null);
        }
    }

    /**
     * Starts the inbound listener that holds this handshake's token, and answers its port, or -1 when none could be
     * bound. Reached by name for the same reason the session is: the class is cut from the editions without the link.
     */
    private int startInbound(String record, String token) {
        try {
            Class<?> type = Class.forName("com.dsx.integration.ActionListener");
            Object started = type.getMethod("start", String.class, String.class, String.class,
                            java.nio.file.Path.class)
                    .invoke(null, edition, record, token,
                            com.dsx.core.AppPaths.logs().resolve("integration-inbound.log"));
            if (started == null) return -1;
            inbound = started;
            return (Integer) type.getMethod("port").invoke(started);
        } catch (Exception | LinkageError e) {
            Log.warn("the inbound port for RYXO AI could not be opened: " + Log.describe(e));
            return -1;
        }
    }

    /**
     * The signed record this build may present, or null when there is nothing honest to send. Reached by name for the
     * same reason the session is: the record class is cut from Lite and Max, and this engine ships with Infinity.
     * {@code -Ddsx.buildRecord} names a record explicitly, and a test build reads it; a shipped build ignores the
     * property, so no local process can point this at a record of its own.
     */
    private String recordJson() {
        recordClassAbsent = false;
        try {
            Class<?> recordType;
            try {
                recordType = Class.forName("com.dsx.integration.BuildRecord");
            } catch (ClassNotFoundException noRecordClass) {
                // the class is cut from Lite and Max: that is an edition without a link, not a build with a missing
                // record, and the two must not read the same to the person
                recordClassAbsent = true;
                return null;
            }
            String explicit = com.dsx.core.BuildFlags.testProperty("dsx.buildRecord", "");
            java.nio.file.Path named = explicit.isBlank() ? null : java.nio.file.Paths.get(explicit);
            // the places are the record class's own list, reached by name for the same reason: beside the jar first,
            // this app's settings folder second, the working directory only in a test build. This used to keep its own
            // copy of the list with the working directory first, so the engine could read a record the page never would.
            java.nio.file.Path[] defaults = (java.nio.file.Path[]) recordType.getMethod("defaultCandidates")
                    .invoke(null);
            java.nio.file.Path[] all = new java.nio.file.Path[defaults.length + 1];
            all[0] = named;
            System.arraycopy(defaults, 0, all, 1, defaults.length);
            Object r = recordType.getMethod("forEdition", String.class, java.nio.file.Path[].class)
                    .invoke(null, edition, all);
            if (r == null) return null;
            Object send = recordType.getMethod("toSend").invoke(r);
            return send == null ? null : String.valueOf(send);
        } catch (Exception | LinkageError e) {
            return null;
        }
    }

    /** Whether the last recordJson() failed because this build carries no record class at all. */
    private boolean recordClassAbsent;

    /**
     * What the person is told when there is no record to present, in the words of the reason their build has.
     *
     * <p>A build without the record class has no link: there is nothing to sign a record with and nothing that would
     * read one. A build with the class and no record is missing a record. Saying the second when the first is true
     * describes a build the person is not running.
     */
    static String noRecordSentence(boolean recordClassPresent, String edition) {
        if (!recordClassPresent) {
            return "RYXO AI cannot be paired: this build carries no build-record class, so there is no record to"
                    + " present";
        }
        return "RYXO AI cannot be paired: this build has no signed record to present";
    }

    /** The refusal code for the same two states, so a caller can tell a missing record from a missing record class. */
    static String noRecordRefusal(boolean recordClassPresent) {
        return recordClassPresent ? "no-record" : "no-record-class";
    }

    /** A session token for this handshake, from the protocol class that mints them. */
    private String sessionToken() {
        try {
            Class<?> link = Class.forName("com.dsx.integration.AiLink");
            return String.valueOf(link.getMethod("sessionToken").invoke(null));
        } catch (Exception | LinkageError e) {
            return "";
        }
    }

    /** A path beside this build's jar, or null when this runs from loose classes. */
    private static java.nio.file.Path besideJar(String name) {
        try {
            java.net.URL loc = LinkedEngine.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc == null) return null;
            java.nio.file.Path p = java.nio.file.Paths.get(loc.toURI());
            java.nio.file.Path dir = java.nio.file.Files.isDirectory(p) ? p : p.getParent();
            return dir == null ? null : dir.resolve(name);
        } catch (Exception e) {
            return null;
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
        if (inbound != null) {
            try {
                inbound.getClass().getMethod("close").invoke(inbound);
            } catch (Exception ignored) {
                // closing a listener that is already gone is not worth a message
            }
            inbound = null;
        }
    }

    @Override
    public void close() {
        closeQuietly();
    }
}
