package com.dsx.integration;

import com.dsx.core.Json;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * The desktop's listener: the half that lets a paired AI ask this desktop to run one of its published actions.
 *
 * <p>Contract section 15. It binds loopback only, on an ephemeral port, and only while a session exists; the port is
 * published to the AI in the pair line as listen_port and closed when the session ends. One connection, one pair line,
 * one control line, one result, no retry. Every inbound call is checked exactly as an outbound one is: the session must
 * be live, the action id must be one this desktop publishes, the target must be one it published, the edition must be
 * in the compatibility matrix, and the signed record must verify.
 *
 * <p>R-03: the pair line also has to name a key this desktop has actually pinned and a session the hello/accept exchange
 * proved in this process. Knowing the session token is not enough - the token is handed to whoever answers the port
 * first - so a process that never proved its identity is refused here, on the path that launches things, not only on
 * the page. And an allowed action still does not run until a person at this desktop says yes: with nobody to ask, the
 * listener refuses.
 */
public final class ActionListener implements AutoCloseable {

    /** How long one connection may take from accept to result. */
    private static final int READ_TIMEOUT_MS = 8000;
    private static final int MAX_LINE = 8 * 1024;

    private final ServerSocket server;
    private final Thread thread;
    private volatile boolean running = true;
    /** What the pair said, so an inbound call can be checked against it rather than trusted for saying so. */
    private final String edition;
    private final String recordJson;
    /** The record, read once and kept. Never null: an absent or broken record comes back unverified, and is refused. */
    private volatile BuildRecord record;
    private final String sessionToken;
    private final java.nio.file.Path audit;
    private final java.util.concurrent.atomic.AtomicInteger connections = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * Who a person is, for the listener: it asks whether one action may run, and only a yes runs it.
     *
     * <p>An inbound action used to run as soon as the AI allowed it, which meant the AI's own answer was the only gate.
     * The page installs a confirmer that shows the resolved command and waits for the person. With none installed -
     * a headless run, or a page that is not open - nothing runs.
     */
    public interface Confirmer {
        boolean allow(Request request);
    }

    /**
     * What a person is shown before an action runs: the identity that proved itself, what was asked, the command this
     * desktop resolved, and what the action does.
     *
     * <p>The identity is here because a confirmation without one asks a person to approve a command from an unnamed
     * caller. {@code fingerprint} is the key that proved the session and is pinned here; {@code trusted} says whether
     * that identity is a published RYXO build; {@code pinnedOnFirstContact} says this desktop had never seen that key
     * before this pairing. There is no key material beyond the fingerprint the pin row already shows.
     */
    public static final class Request {
        public final String action;
        public final String label;
        public final String target;
        public final String targetLabel;
        public final String resolved;
        public final String edition;
        public final String fingerprint;
        public final boolean trusted;
        public final boolean pinnedOnFirstContact;

        Request(String action, String label, String target, String targetLabel, String resolved, String edition,
                String fingerprint, boolean trusted, boolean pinnedOnFirstContact) {
            this.action = action;
            this.label = label;
            this.target = target;
            this.targetLabel = targetLabel;
            this.resolved = resolved;
            this.edition = edition;
            this.fingerprint = fingerprint;
            this.trusted = trusted;
            this.pinnedOnFirstContact = pinnedOnFirstContact;
        }
    }

    /** Whether this action launches something the person should think about before agreeing to it. */
    public static boolean consequential(String action) {
        return AiAction.OPEN_APP.equals(action) || AiAction.OPEN_GAME.equals(action);
    }

    private static volatile Confirmer confirmer;

    /**
     * The control ids this session has already answered, so the same line sent twice is refused the second time.
     *
     * <p>One connection carries one control line, but nothing stopped a second connection from sending the same line
     * again. A replay of an allowed action would run it again, so an id is answered once and remembered. Bounded: a
     * session that sends more than this has long since stopped being a session this desktop wants to answer.
     */
    private static final int LIMIT = 4096;
    private final java.util.Set<String> answered = java.util.Collections.synchronizedSet(
            new java.util.LinkedHashSet<>() {
                @Override
                public boolean add(String id) {
                    // No eviction: evicting the oldest id would make it replayable again inside one long session,
                    // which is exactly what this set is for. At the limit the session is finished answering.
                    if (size() >= LIMIT) return false;
                    return super.add(id);
                }
            });

    /** Installs the confirmation step. Passing null puts the listener back to refusing every action. */
    public static void setConfirmer(Confirmer c) {
        confirmer = c;
    }

    private ActionListener(ServerSocket server, String edition, String recordJson, String sessionToken,
                           java.nio.file.Path audit) {
        this.server = server;
        this.edition = edition;
        this.recordJson = recordJson;
        this.sessionToken = sessionToken;
        this.audit = audit;
        this.thread = new Thread(this::acceptLoop, "ryxo-action-listener");
        this.thread.setDaemon(true);
    }

    /** Starts listening on loopback, or returns null when no port could be bound. */
    public static ActionListener start(String edition, String recordJson, String sessionToken,
                                       java.nio.file.Path audit) {
        try {
            // one refresh per pairing: the gate answers from this for every connection the pairing accepts
            AiAction.refreshPublished();
            // and a background walk after it, so the answer does not age silently between pairings; it lives here
            // rather than in the shell because the published set exists only where the gate does
            AiAction.startBackgroundRefresh();
            ServerSocket socket = new ServerSocket();
            socket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            socket.setSoTimeout(READ_TIMEOUT_MS);
            ActionListener l = new ActionListener(socket, edition, recordJson, sessionToken, audit);
            l.thread.start();
            return l;
        } catch (IOException e) {
            return null;
        }
    }

    /** How many connections this listener has accepted, for the register and for a live end-to-end report. */
    public int connections() {
        return connections.get();
    }

    public int port() {
        return server == null ? -1 : server.getLocalPort();
    }

    private void acceptLoop() {
        while (running) {
            try (Socket client = server.accept()) {
                connections.incrementAndGet();
                client.setSoTimeout(READ_TIMEOUT_MS);
                serve(client);
            } catch (java.net.SocketTimeoutException e) {
                // nothing waiting: keep listening until the session ends
            } catch (IOException e) {
                if (running) AiAction.audit(audit, "inbound result=listener-error why=" + e.getMessage());
            }
        }
    }

    private void serve(Socket client) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
        Writer out = new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8);
        String pairLine = readLine(in);
        if (pairLine == null) return;
        String refusal = checkPair(pairLine);
        if (!refusal.isEmpty()) {
            send(out, controlResult("", false, refusal));
            AiAction.audit(audit, "inbound result=refused why=" + refusal);
            return;
        }
        String controlLine = readLine(in);
        if (controlLine == null) return;
        send(out, handleControl(controlLine));
    }

    /** The AI's own pair line: product, edition, its session and the fingerprint of the jar it runs from. */
    private String checkPair(String line) {
        Map<String, Object> m;
        try {
            m = Json.parseObjectStrict(line);
        } catch (RuntimeException e) {
            return "the pair line was not a JSON object";
        }
        if (!"pair".equals(Json.str(m, "kind", ""))) return "the first line was not a pair";
        if (!"RYXO AI".equals(Json.str(m, "product", ""))) return "that did not say it was RYXO AI";
        // The compatibility matrix decides this, not an Infinity-only rule: RYXO AI Max carries the bridge too. It is
        // asked with what this machine actually publishes, so a system where nothing is published at that moment is
        // refused here by name instead of being promised and then failing. Which edition has nothing published is not
        // fixed: a Windows machine with a game in the library publishes open-game like any other.
        String aiEdition = Json.str(m, "edition", "");
        // the cached answer: this gate runs on every connection, and working the published set out here meant scanning
        // the launcher index and reading the settings file for each line that arrived
        EditionMatrix.Pair pair = EditionMatrix.decide(edition, aiEdition, !AiAction.publishedCached().isEmpty());
        if (!pair.integrate) {
            String why = AiLink.reasonSentence(pair.reason);
            return why.isBlank() ? "that pairing is not in the compatibility matrix" : why;
        }
        if (!pair.machineControl) {
            return "this desktop publishes no machine action on this system, so it cannot give RYXO AI " + aiEdition
                    + " machine control";
        }
        // The token travels as "session". "nonce" is read too, so an AI build that followed the earlier field name
        // still pairs instead of being refused over the name of a field.
        String token = Json.str(m, "session", Json.str(m, "nonce", ""));
        if (sessionToken == null || sessionToken.isBlank() || !sameToken(sessionToken, token)) {
            return "that session is not the one this desktop paired with";
        }
        String fingerprint = Json.str(m, "fingerprint", "");
        if (fingerprint.isBlank()) return "the pair line carried no fingerprint";
        if (!fingerprint.matches("[0-9a-f]{64}")) return "the fingerprint was not a SHA-256 hex value";
        // R-03: the token is not the identity. The session has to be one this desktop proved in this process, with the
        // key the pair line names, and that key has to be the one pinned here.
        String proven = PeerHandshake.provenFingerprint(token);
        if (proven.isBlank()) {
            return "this pairing has not proved the AI app's identity, so nothing here runs for it";
        }
        if (!proven.equals(fingerprint)) {
            return "the key on the pair line is not the one this session proved";
        }
        String pinned = PeerHandshake.pinnedFingerprint();
        if (pinned.isBlank() || !pinned.equals(fingerprint)) {
            return "the AI app's key is not the one pinned on this desktop";
        }
        // Only after the identity is proved and pinned is the data root compared, and only as a hash: two apps on
        // different roots cannot see each other's pair record. Saying it here keeps this desktop's folder out of an
        // answer to a peer that has not proved anything, and names neither path - the person knows both.
        String theirRoot = Json.str(m, "root_hash", "");
        // The same root the pair record is written under, so the comparison is against the folder that decides whether
        // the two halves can see each other at all.
        if (!theirRoot.isBlank()) {
            String ourHash = AiLink.rootHash(com.dsx.core.AppPaths.rootPath());
            if (!ourHash.isBlank() && !ourHash.equals(theirRoot)) {
                return "the AI app and this desktop keep their profiles in different folders, so start both with"
                        + " the same --profile-dir";
            }
        }
        return "";
    }

    private String handleControl(String line) {
        Map<String, Object> m;
        try {
            m = Json.parseObjectStrict(line);
        } catch (RuntimeException e) {
            AiAction.audit(audit, "inbound result=refused why=malformed");
            return controlResult("", false, "the control line was not a JSON object");
        }
        String id = Json.str(m, "id", "");
        if (!"control".equals(Json.str(m, "kind", ""))) {
            return controlResult(id, false, "the second line was not a control");
        }
        // R-03: an id is what makes a control line answerable and what makes a replay visible. One without an id cannot
        // be told from the next one, and one already answered is not answered again.
        if (id.isBlank()) {
            AiAction.audit(audit, "inbound result=refused why=no id");
            return controlResult("", false, "the control line carried no id");
        }
        if (!answered.add(id)) {
            AiAction.audit(audit, "inbound id=" + id + " result=refused why=replay-or-full");
            return controlResult(id, false, "that control was already answered here, so it was not run again");
        }
        // The same gate as an outbound action: edition, published id, published target, verified record, fingerprint.
        String why = AiAction.validate(edition, version(), record(), Json.str(m, "action", ""),
                Json.str(m, "target", ""), true);
        if (!why.isEmpty()) {
            AiAction.audit(audit, "inbound id=" + id + " action=" + Json.str(m, "action", "")
                    + " target=" + Json.str(m, "target", "") + " result=refused why=" + why);
            return controlResult(id, false, why);
        }
        String action = Json.str(m, "action", "");
        String target = Json.str(m, "target", "");
        // R-03: an allowed action is not a run action. The person at this desktop says yes to the command this desktop
        // resolved, and with nobody there to ask, nothing runs.
        Confirmer person = confirmer;
        String fingerprint = PeerHandshake.provenFingerprint(sessionToken);
        String resolved = AiAction.resolved(action, target);
        // R-03: the confirmation has to show a command this desktop worked out. If it cannot, the AI's own words are
        // all there is, and those are exactly what a person must never be asked to approve.
        if (resolved == null || resolved.isBlank()) {
            AiAction.audit(audit, "inbound id=" + id + " action=" + action + " result=refused why=no resolved command");
            return controlResult(id, false, "this desktop could not work out the command, so it did not run");
        }
        if (person == null) {
            // a desktop whose confirmation could not be installed has nobody to ask for a reason, and that reason is
            // not "nobody is here": the person is there, the desktop could not reach them
            String inboundProblem = LinkStatus.inboundProblem();
            if (!inboundProblem.isBlank()) {
                AiAction.audit(audit, "inbound id=" + id + " action=" + action + " target=" + target
                        + " result=refused why=" + inboundProblem);
                return controlResult(id, false, inboundProblem + ", so it did not run");
            }
            AiAction.audit(audit, "inbound id=" + id + " action=" + action + " target=" + target
                    + " result=refused why=nobody at this desktop to allow it");
            return controlResult(id, false, "nobody is at this desktop to allow it, so it did not run");
        }
        String targetLabel = "";
        for (AiAction.Target t : AiAction.targets(action)) {
            if (t.id.equals(target)) targetLabel = t.label;
        }
        Request request = new Request(action, AiAction.label(action), target, targetLabel, resolved, edition,
                fingerprint, !fingerprint.isBlank() && PeerHandshake.identityTrusted(fingerprint),
                PeerHandshake.wasPinnedOnFirstContact(fingerprint));
        boolean allowed;
        try {
            allowed = person.allow(request);
        } catch (RuntimeException confirmerFailed) {
            // A confirmer that throws is not a person saying no. Reporting it as one put "the person did not allow it"
            // in the audit trail for a decision no person made, and the only trace of the real cause was gone.
            AiAction.audit(audit, "inbound id=" + id + " action=" + action + " target=" + target
                    + " result=refused why=the confirmation could not be asked: "
                    + com.dsx.core.Log.describe(confirmerFailed));
            return controlResult(id, false,
                    "this desktop could not ask the person to confirm it, so it did not run");
        }
        if (!allowed) {
            AiAction.audit(audit, "inbound id=" + id + " action=" + action + " target=" + target
                    + " result=refused why=the person did not allow it");
            return controlResult(id, false, "the person at this desktop did not allow it");
        }
        AiAction.Result r = AiAction.run(action, target);
        AiAction.audit(audit, "inbound id=" + id + " action=" + Json.str(m, "action", "")
                + " target=" + Json.str(m, "target", "") + " result=" + (r.ok ? "ran" : "failed")
                + " build=" + AiAction.buildTag() + " detail=" + r.message.replace('\n', ' '));
        return controlResult(id, r.ok, r.message);
    }

    private static String controlResult(String id, boolean ok, String detail) {
        return "{\"kind\":\"control_result\",\"id\":" + AiLink.quote(id) + ",\"ok\":" + ok
                + ",\"detail\":" + AiLink.quote(detail == null ? "" : detail) + "}";
    }

    private static void send(Writer out, String line) throws IOException {
        out.write(line);
        out.write("\n");
        out.flush();
    }

    private static String readLine(BufferedReader in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') return sb.toString();
            sb.append((char) c);
            if (sb.length() > MAX_LINE) throw new IOException("line longer than " + MAX_LINE + " bytes");
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /**
     * The version the record is checked against: this build's own, never the one the record carries.
     *
     * <p>Reading it out of the record made the check unable to fail - the gate compared the record with itself while the
     * outbound path compared it with the running build, so an inbound record for another version was accepted here and
     * refused there. This is the same value the interface sends, so both halves of the link agree.
     */
    private static String version() {
        return com.dsx.ui.DsxApp.version();
    }

    /**
     * The signed record this desktop paired with, read once and kept. It is never null: a build with no record, or one
     * whose signature does not check out, comes back as an unverified record and {@link AiAction#validate} refuses every
     * inbound action on it. Returning null here is what used to skip the record checks altogether.
     */
    private BuildRecord record() {
        BuildRecord r = record;
        if (r == null) {
            r = BuildRecord.of(recordJson);
            record = r;
        }
        return r;
    }

    /** Constant-time comparison, so the session token is not checked in a way that leaks how much of it matched. */
    private static boolean sameToken(String expected, String presented) {
        if (expected == null || presented == null) return false;
        return java.security.MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                presented.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** The published ids, for a caller that wants to say what it accepts. */
    public static List<String> accepted() {
        return AiAction.declared();
    }

    @Override
    public void close() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (IOException ignored) {
            // closing a listener that is already gone is not an error
        }
    }
}
