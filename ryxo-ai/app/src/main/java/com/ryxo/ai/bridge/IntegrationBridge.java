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

        Session(String id, IntegrationPolicy.Decision d, String answer) {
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
            if ("voice".equals(kind) && !voice) {
                audit("integration action id=" + id + " kind=voice result=no-voice");
                return protocol(false, "no-voice");
            }
            audit("integration action id=" + id + " kind=" + (kind.isEmpty() ? "unknown" : kind) + " result=unknown-kind");
            return protocol(false, "unknown-kind");
        }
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
        return new Session(id, d, json(id, d.state, d.control, d.voice, d.reason, nonce));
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
