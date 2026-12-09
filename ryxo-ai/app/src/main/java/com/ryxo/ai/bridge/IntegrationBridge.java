package com.ryxo.ai.bridge;

import com.ryxo.ai.core.Json;
import com.ryxo.ai.core.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The AI side of the desktop integration contract (docs/integration-contract.md).
 *
 * <p>The Desktop asks; this answers. It listens on loopback only, and only while the person has allowed it. It decides
 * with {@link IntegrationPolicy}, writes one audit line per decision and per control action, and stores nothing the
 * Desktop sends.
 */
public final class IntegrationBridge implements AutoCloseable {

    /** The loopback port the contract names. */
    public static final int PORT = 47211;
    /** A request line larger than this is refused rather than read. */
    private static final int MAX_LINE = 8 * 1024;
    private static final int READ_TIMEOUT_MS = 10_000;

    private final ServerSocket server;
    private final Path auditFile;
    private final String aiEdition;
    private final boolean bridge, control, voice;
    private final java.util.List<String> pinnedKeys;
    private volatile boolean running = true;
    private Thread thread;
    /** What the desktop may ask of the assistant; null when this build has no answer or voice path. */
    private volatile Assistant assistant;
    /** Told about every pairing decision, so the window's own link state follows the pair instead of contradicting it. */
    private volatile java.util.function.BiConsumer<String, String> paired;
    /** The session that published a port the AI may connect back to, if any. */
    private volatile Session desktopSession;

    private IntegrationBridge(ServerSocket server, Path auditFile, String aiEdition,
                              boolean bridge, boolean control, boolean voice, java.util.List<String> pinnedKeys) {
        this.server = server;
        this.auditFile = auditFile;
        this.aiEdition = aiEdition;
        this.bridge = bridge;
        this.control = control;
        this.voice = voice;
        this.pinnedKeys = pinnedKeys == null ? new java.util.ArrayList<String>() : pinnedKeys;
    }

    /** Starts listening on the loopback interface. The caller closes it to stop listening. */
    public static IntegrationBridge start(Path auditDir, String aiEdition, boolean bridge, boolean control,
                                          boolean voice) throws IOException {
        return startWith(auditDir, aiEdition, bridge, control, voice,
                IntegrationRecord.pinnedKeys(com.ryxo.ai.core.PackagedEdition.installDir()));
    }

    /**
     * Starts with the pins given rather than read from the install folder: for a headless pairing run
     * ({@link BridgeMain}) and for the self-tests, so the wire itself can be exercised with a session that reaches Full.
     */
    public static IntegrationBridge start(Path auditDir, String aiEdition, boolean bridge, boolean control,
                                          boolean voice, java.util.List<String> pinnedKeys) throws IOException {
        return startWith(auditDir, aiEdition, bridge, control, voice, pinnedKeys);
    }

    /** The older name for the same call, kept so the self-tests read as what they are. */
    public static IntegrationBridge startForTests(Path auditDir, String aiEdition, boolean bridge, boolean control,
                                                  boolean voice, java.util.List<String> pinnedKeys) throws IOException {
        return start(auditDir, aiEdition, bridge, control, voice, pinnedKeys);
    }

    private static IntegrationBridge startWith(Path auditDir, String aiEdition, boolean bridge, boolean control,
                                               boolean voice, java.util.List<String> pinnedKeys) throws IOException {
        ServerSocket socket = new ServerSocket();
        // Bind to the IPv4 loopback address by name, not to whatever getLoopbackAddress() resolves to on this
        // machine, so the listening address is unambiguous in any tool that inspects it: 127.0.0.1, and nothing else.
        socket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), PORT));
        socket.setSoTimeout(500);
        Files.createDirectories(auditDir);
        IntegrationBridge b = new IntegrationBridge(socket, auditDir.resolve("integration.log"), aiEdition,
                bridge, control, voice, pinnedKeys);
        b.thread = new Thread(b::acceptLoop, "ryxo-desktop-bridge");
        b.thread.setDaemon(true);
        b.thread.start();
        Log.info("integration", "desktop bridge listening on 127.0.0.1:" + b.port());
        return b;
    }

    /** For the self-tests: the same decisions and audit lines, without a socket. */
    public static IntegrationBridge forTests(Path auditDir, String aiEdition, boolean bridge, boolean control,
                                             boolean voice, java.util.List<String> pinnedKeys) throws IOException {
        Files.createDirectories(auditDir);
        return new IntegrationBridge(null, auditDir.resolve("integration.log"), aiEdition, bridge, control, voice,
                pinnedKeys);
    }

    public int port() { return server == null ? -1 : server.getLocalPort(); }

    /** Whether a Desktop has paired and published the port it listens on. */
    public boolean desktopPaired() {
        Session s = desktopSession;
        return s != null && s.desktopPort() > 0;
    }

    /**
     * Sends one command to the paired Desktop, on the reverse connection, and returns what it answered. A refusal is
     * returned as a refusal; there is no second attempt and no fallback to this machine.
     */
    public ControlResult sendToDesktop(String action, String target, boolean confirmed, String source) {
        Session s = desktopSession;
        if (s == null) return ControlResult.refused("desktop-not-paired", "no Desktop has paired with a listen_port");
        return s.control(action, target, confirmed, source);
    }

    /** Sets the answer and voice path the desktop may use. Without it, both kinds answer with the error kind. */
    public void setAssistant(Assistant a) { this.assistant = a; }

    /** Sets what is told about a pairing decision: the state it reached, and the edition that paired. */
    public void setPairedListener(java.util.function.BiConsumer<String, String> listener) { this.paired = listener; }

    @Override public void close() {
        running = false;
        if (server != null) {
            try { server.close(); } catch (IOException ignored) { }
        }
    }

    private void acceptLoop() {
        while (running) {
            try (Socket client = server.accept()) {
                client.setSoTimeout(READ_TIMEOUT_MS);
                serve(client);
            } catch (SocketTimeoutException e) {
                // nothing waiting to connect; keep listening
            } catch (IOException e) {
                if (running) Log.warn("integration", "bridge: " + e.getMessage());
            }
        }
    }

    private void serve(Socket client) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
        Writer out = new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8);
        String first = readLine(in);
        Session session = answer(first);
        send(out, session.answer);
        if (session.state.equals(IntegrationPolicy.OFF)) return;
        while (running) {
            String line = readLine(in);
            if (line == null) break;
            send(out, session.handle(line));
        }
        audit("integration session id=" + session.id + " ended=closed");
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
            if (sb.length() > MAX_LINE) throw new IOException("request line longer than " + MAX_LINE + " bytes");
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** A field of a control line, made safe for one audit line: no newlines, no unbounded length. */
    private static String show(String v) {
        if (v == null || v.isEmpty()) return "-";
        String one = v.replace('\n', ' ').replace('\r', ' ');
        return one.length() > 120 ? one.substring(0, 120) + "..." : one;
    }

    /** A pairing answer, and what the rest of that session is allowed to do. */
    public final class Session {
        public final String id;
        final String state;
        final boolean control;
        final boolean voice;
        public final String answer;
        /** One permission per action: the session carries the transport, never the authority. */
        private final ActionPermission permissions = new ActionPermission();
        /** The port the desktop listens on for the reverse direction, or -1 when it did not publish one. */
        private final int desktopPort;
        /** What paired, so every later line can be checked against it rather than trusted because the session is open. */
        private final String desktopEdition;
        private final String desktopFingerprint;

        Session(String id, IntegrationPolicy.Decision d, String answer) {
            this(id, d, answer, -1, "", "");
        }

        Session(String id, IntegrationPolicy.Decision d, String answer, int desktopPort, String desktopEdition,
                String desktopFingerprint) {
            this.desktopPort = desktopPort;
            this.desktopEdition = desktopEdition == null ? "" : desktopEdition;
            this.desktopFingerprint = desktopFingerprint == null ? "" : desktopFingerprint;
            this.id = id;
            this.state = d.state;
            this.control = d.control;
            this.voice = d.voice;
            this.answer = answer;
        }

        /** Handles one line inside the session and returns the answer line. */
        public String handle(String line) {
            Map<String, Object> o;
            try { o = Json.parseObject(line); } catch (Exception e) { return protocol(false, "malformed"); }
            if (o == null) return protocol(false, "malformed");
            String kind = Json.str(o.get("kind"), "");
            // Every line, not just the pairing line: a version, edition or fingerprint that comes with it has to be the
            // one that paired. A line that carries none of them is still decided on its action alone.
            String callVersion = o.get("v") instanceof Number n ? String.valueOf(n.intValue())
                    : Json.str(o.get("v"), "");
            String callEdition = Json.str(o.get("edition"), "");
            String callFingerprint = Json.str(o.get("fingerprint"), "");
            if (!callVersion.isEmpty() && !"1".equals(callVersion)) {
                audit("integration session id=" + id + " kind=" + (kind.isEmpty() ? "unknown" : kind)
                        + " result=version-mismatch got=" + show(callVersion));
                return protocol(false, "version-mismatch");
            }
            if (!callEdition.isEmpty() && !desktopEdition.isEmpty() && !callEdition.equals(desktopEdition)) {
                audit("integration session id=" + id + " kind=" + (kind.isEmpty() ? "unknown" : kind)
                        + " result=edition-mismatch got=" + show(callEdition) + " paired=" + show(desktopEdition));
                return protocol(false, "edition-mismatch");
            }
            if (!callFingerprint.isEmpty()) {
                // The Desktop key has two hashes and both are pinned, so either one on the wire is the same key. What
                // matched is written down; anything that matches neither is still a refusal by name.
                String form = callFingerprint.equalsIgnoreCase(desktopFingerprint) ? "record-key"
                        : IntegrationRecord.keyForm(callFingerprint);
                if (form == null && pinnedKeys.contains(callFingerprint.toLowerCase(java.util.Locale.ROOT))) {
                    form = "pinned";
                }
                if (form == null) {
                    audit("integration session id=" + id + " kind=" + (kind.isEmpty() ? "unknown" : kind)
                            + " result=fingerprint-mismatch got=" + show(callFingerprint));
                    return protocol(false, "fingerprint-mismatch");
                }
                audit("integration session id=" + id + " kind=" + (kind.isEmpty() ? "unknown" : kind)
                        + " fingerprint-form=" + form);
            }
            if ("control".equals(kind)) {
                boolean confirmed = Json.bool(o.get("confirm"), false);
                String action = Json.str(o.get("action"), "");
                String target = Json.str(o.get("target"), "");
                String args = Json.str(o.get("args"), "");
                String source = ActionPermission.source(Json.str(o.get("source"), ""));
                if (!control) {
                    audit("integration session id=" + id + " action=" + show(action) + " target=" + show(target)
                            + " source=" + source + " confirmed=" + yesNo(confirmed) + " result=no-control");
                    return protocol(false, "no-control");
                }
                // Every action is decided on its own, whatever the session was granted when it paired.
                String verdict = permissions.decide(action, target, args, confirmed, source);
                audit("integration session id=" + id + " action=" + show(action) + " target=" + show(target)
                        + " source=" + source + " confirmed=" + yesNo(confirmed) + " result=" + verdict);
                return protocol(ActionPermission.ALLOWED.equals(verdict), verdict);
            }
            if ("ask".equals(kind)) return ask(o);
            if ("speak".equals(kind)) return speak(o);
            if ("voice".equals(kind) && !voice) {
                audit("integration action id=" + id + " kind=voice result=no-voice");
                return protocol(false, "no-voice");
            }
            audit("integration action id=" + id + " kind=" + (kind.isEmpty() ? "unknown" : kind) + " result=unknown-kind");
            return protocol(false, "unknown-kind");
        }

        /** One question from the desktop, answered or refused with a reason; the id comes back exactly as it came in. */
        private String ask(Map<String, Object> o) {
            String mid = Json.str(o.get("id"), "");
            String text = Json.str(o.get("text"), "");
            Assistant a = assistant;
            if (a == null || !a.canAnswer()) {
                String why = a == null ? "this build has no answer path" : a.noAnswerReason();
                audit("integration session id=" + id + " kind=ask id=" + show(mid) + " result=answer_error reason="
                        + show(why));
                return named(false, "answer_error", mid, "reason", why);
            }
            if (text.trim().isEmpty()) {
                audit("integration session id=" + id + " kind=ask id=" + show(mid) + " result=answer_error reason=empty");
                return named(false, "answer_error", mid, "reason", "the question was empty");
            }
            try {
                String answer = a.answer(text);
                audit("integration session id=" + id + " kind=ask id=" + show(mid) + " result=answer chars="
                        + answer.length());
                return named(true, "answer", mid, "text", answer);
            } catch (Exception e) {
                String why = e.getMessage() == null || e.getMessage().isEmpty() ? e.getClass().getSimpleName()
                        : e.getMessage();
                audit("integration session id=" + id + " kind=ask id=" + show(mid) + " result=answer_error reason="
                        + show(why));
                return named(false, "answer_error", mid, "reason", why);
            }
        }

        /** One utterance to read aloud, handed back as base64 WAV, or refused with a reason. */
        private String speak(Map<String, Object> o) {
            String mid = Json.str(o.get("id"), "");
            String text = Json.str(o.get("text"), "");
            Assistant a = assistant;
            if (!voice || a == null || !a.canSpeak()) {
                String why = !voice ? "this edition has no voice"
                        : a == null ? "this build has no voice path" : a.noSpeakReason();
                audit("integration session id=" + id + " kind=speak id=" + show(mid) + " result=speak_error reason="
                        + show(why));
                return named(false, "speak_error", mid, "reason", why);
            }
            if (text.trim().isEmpty()) {
                audit("integration session id=" + id + " kind=speak id=" + show(mid) + " result=speak_error reason=empty");
                return named(false, "speak_error", mid, "reason", "there was no text to read");
            }
            try {
                byte[] wav = a.wav(text);
                if (wav == null || wav.length < 44) throw new java.io.IOException("the voice produced no audio");
                String b64 = java.util.Base64.getEncoder().encodeToString(wav);
                audit("integration session id=" + id + " kind=speak id=" + show(mid) + " result=spoken bytes="
                        + wav.length);
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("v", 1);
                m.put("ok", true);
                m.put("kind", "spoken");
                m.put("id", mid);
                m.put("mime", "audio/wav");
                m.put("audio_b64", b64);
                return Json.write(m);
            } catch (Exception e) {
                String why = e.getMessage() == null || e.getMessage().isEmpty() ? e.getClass().getSimpleName()
                        : e.getMessage();
                audit("integration session id=" + id + " kind=speak id=" + show(mid) + " result=speak_error reason="
                        + show(why));
                return named(false, "speak_error", mid, "reason", why);
            }
        }

        /**
         * The reverse direction: connect to the port the desktop published, send the pair line back, then one control
         * line, and take the desktop's answer. One attempt only; a refusal is returned as a refusal, never retried.
         */
        public ControlResult control(String action, String target, boolean confirm, String source) {
            if (desktopPort <= 0) {
                return ControlResult.refused("desktop-not-listening", "the desktop did not publish a listen_port");
            }
            String cid = newId();
            String how = ActionPermission.source(source);
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), desktopPort), 5000);
                s.setSoTimeout(20_000);
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(),
                        StandardCharsets.UTF_8));
                Writer out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
                Map<String, Object> hello = new LinkedHashMap<String, Object>();
                hello.put("v", 1);
                hello.put("kind", "pair");
                hello.put("product", "RYXO AI");
                hello.put("edition", aiEdition);
                hello.put("session", id);
                hello.put("fingerprint", fingerprint());
                send(out, Json.write(hello));
                String greeting = in.readLine();
                Map<String, Object> g = greeting == null ? null : Json.parseObject(greeting);
                if (g == null || !Json.bool(g.get("ok"), false)) {
                    audit("integration outbound session id=" + id + " action=" + show(action) + " target="
                            + show(target) + " source=" + how + " result=pair-refused");
                    return ControlResult.refused("desktop-refused-pair",
                            greeting == null ? "the desktop closed the connection" : Json.str(g.get("reason"), ""));
                }
                Map<String, Object> ctl = new LinkedHashMap<String, Object>();
                ctl.put("v", 1);
                ctl.put("kind", "control");
                ctl.put("id", cid);
                ctl.put("session", id);
                ctl.put("action", action);
                ctl.put("target", target);
                ctl.put("confirm", confirm);
                ctl.put("source", how);
                send(out, Json.write(ctl));
                String answer = in.readLine();
                Map<String, Object> r = answer == null ? null : Json.parseObject(answer);
                if (r == null) {
                    audit("integration outbound session id=" + id + " action=" + show(action) + " target="
                            + show(target) + " source=" + how + " result=no-answer");
                    return ControlResult.refused("desktop-no-answer", "the desktop closed the connection");
                }
                String back = Json.str(r.get("id"), "");
                boolean ok = Json.bool(r.get("ok"), false);
                String detail = Json.str(r.get("detail"), "");
                String reason = Json.str(r.get("reason"), "");
                audit("integration outbound session id=" + id + " action=" + show(action) + " target="
                        + show(target) + " source=" + how + " confirmed=" + yesNo(confirm) + " result="
                        + (ok ? "accepted" : "refused") + (reason.isEmpty() ? "" : " reason=" + show(reason)));
                if (!cid.equals(back)) {
                    return ControlResult.refused("id-mismatch", "the desktop answered for a different action id");
                }
                return ok ? ControlResult.accepted(detail) : ControlResult.refused(reason.isEmpty() ? "refused"
                        : reason, detail);
            } catch (IOException e) {
                audit("integration outbound session id=" + id + " action=" + show(action) + " target=" + show(target)
                        + " source=" + how + " result=unreachable reason=" + show(e.getMessage()));
                return ControlResult.refused("desktop-unreachable", String.valueOf(e.getMessage()));
            }
        }

        public int desktopPort() { return desktopPort; }
    }

    /** The desktop's answer to one control line the AI sent it. */
    public static final class ControlResult {
        public final boolean ok;
        public final String detail;
        public final String reason;

        ControlResult(boolean ok, String detail, String reason) {
            this.ok = ok;
            this.detail = detail;
            this.reason = reason;
        }

        static ControlResult accepted(String detail) { return new ControlResult(true, detail, ""); }

        static ControlResult refused(String reason, String detail) { return new ControlResult(false, detail, reason); }
    }

    /** A line of the contract that names its own kind and echoes the id the desktop sent. */
    private static String named(boolean ok, String kind, String id, String field, String value) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("v", 1);
        m.put("ok", ok);
        m.put("kind", kind);
        m.put("id", id);
        m.put(field, value);
        return Json.write(m);
    }

    /** The fingerprint this build publishes: the SHA-256 of the jar it runs from. */
    String fingerprint() {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            Path where = java.nio.file.Paths.get(IntegrationBridge.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI());
            if (Files.isRegularFile(where)) {
                byte[] digest = md.digest(Files.readAllBytes(where));
                StringBuilder sb = new StringBuilder();
                for (byte b : digest) sb.append(String.format("%02x", b));
                return sb.toString();
            }
        } catch (Exception ignored) {
        }
        return "unavailable";
    }

    /** Answers a pairing line and writes its audit line. Public so the self-tests can drive it without a socket. */
    public Session answer(String line) {
        String nonce = "";
        String edition = "";
        Map<String, Object> o = null;
        try { o = Json.parseObject(line); } catch (Exception ignored) { }
        if (o == null) {
            String id = newId();
            audit("integration decision id=" + id + " desktop=unknown ai=" + aiEdition + " state=off control=no voice=no reason=malformed");
            return new Session(id, new IntegrationPolicy.Decision(IntegrationPolicy.OFF, false, false, "malformed"),
                    json(id, IntegrationPolicy.OFF, false, false, "malformed", ""));
        }
        Object rawVersion = o.get("v");
        String version = rawVersion instanceof Number n ? String.valueOf(n.intValue()) : Json.str(rawVersion, "");
        edition = Json.str(o.get("edition"), "");
        nonce = Json.str(o.get("nonce"), "");
        String product = Json.str(o.get("product"), "");
        IntegrationRecord.Verdict verdict = IntegrationRecord.verify(o.get("record"), product, edition, pinnedKeys);
        IntegrationPolicy.Decision d = IntegrationPolicy.decide(version, product, edition, verdict,
                aiEdition, bridge, control, voice);
        String id = newId();
        audit("integration decision id=" + id + " desktop=" + (edition.isEmpty() ? "unknown" : edition)
                + " ai=" + aiEdition + " state=" + d.state + " control=" + yesNo(d.control)
                + " voice=" + yesNo(d.voice) + " reason=" + d.reason
                + (verdict == IntegrationRecord.Verdict.VERIFIED
                        ? " build=" + IntegrationRecord.buildRef(o.get("record")) : ""));
        int listenPort = Json.i(o.get("listen_port"), -1);
        String recordKey = "";
        Map<String, Object> rec = Json.obj(o.get("record"));
        if (rec != null) {
            String raw = Json.str(rec.get("key"), Json.str(rec.get("publicKey"), ""));
            if (!raw.isEmpty()) {
                try {
                    recordKey = IntegrationRecord.sha256Hex(java.util.Base64.getDecoder().decode(raw));
                } catch (RuntimeException ignored) {
                }
            }
        }
        Session session = new Session(id, d, json(id, d.state, d.control, d.voice, d.reason, nonce), listenPort,
                edition, recordKey);
        if (listenPort > 0 && d.control) desktopSession = session;
        java.util.function.BiConsumer<String, String> told = paired;
        if (told != null && verdict == IntegrationRecord.Verdict.VERIFIED) {
            try {
                told.accept(d.state, edition);
            } catch (RuntimeException ignored) {
                // A listener that fails must not change the pairing answer.
            }
        }
        return session;
    }

    private String json(String id, String state, boolean control, boolean voice, String reason, String nonce) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("v", 1);
        m.put("ok", !"malformed".equals(reason));
        m.put("product", "RYXO AI");
        m.put("edition", aiEdition);
        m.put("state", state);
        m.put("control", control);
        m.put("voice", voice);
        m.put("reason", reason);
        m.put("audit", id);
        if (nonce != null && !nonce.isEmpty()) m.put("nonce", nonce);
        return Json.write(m);
    }

    private static String protocol(boolean ok, String reason) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("v", 1);
        m.put("ok", ok);
        m.put("result", reason);
        m.put("reason", reason);
        return Json.write(m);
    }

    private static String yesNo(boolean b) { return b ? "yes" : "no"; }

    private static String newId() {
        return String.format("%08x", ThreadLocalRandom.current().nextInt());
    }

    /** One append-only line per decision, action and session end. Never rewritten, never deleted. */
    void audit(String what) {
        String line = OffsetDateTime.now().toString() + " " + what + System.lineSeparator();
        try {
            Files.writeString(auditFile, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            Log.warn("integration", "cannot write the audit line: " + e.getMessage());
        }
    }
}
