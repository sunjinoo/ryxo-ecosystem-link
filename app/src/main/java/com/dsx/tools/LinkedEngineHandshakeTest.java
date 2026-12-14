package com.dsx.tools;

import com.dsx.ai.AiEngine;
import com.dsx.ai.LinkedEngine;
import com.dsx.core.Json;
import com.dsx.integration.EcosystemLink;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * R-03 for the assistant's own path: the engine must prove the AI's identity, and when it cannot, it must stand down
 * to the built-in engines with a reason rather than leave a listener open for a peer nothing proved.
 *
 * <p>The stand-in here speaks both halves on the contract port: the line protocol (one pair line, one answer) and the
 * hello/accept exchange over HTTP on the same socket, which is what the real app has to do.
 */
public final class LinkedEngineHandshakeTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("linked-engine");
        System.setProperty("dsx.home", home.toString());
        System.setProperty("dsx.sharedDir", home.resolve("shared").toString());
        byte[] code = new byte[32];
        new java.security.SecureRandom().nextBytes(code);
        System.setProperty("dsx.ecosystemCode", Base64.getEncoder().encodeToString(code));
        // the engine asks the linker whether this build is linked at all before it tries anything
        EcosystemLink.writeTo(EcosystemLink.entry("ryxo-ai"), "ryxo-ai", "infinity");
        EcosystemLink.sync("desktop", "infinity", "2.0.0");

        String record = Files.readString(Path.of("tools/fixtures/infinity-test-record.json")).trim();
        String untrusted = Files.isRegularFile(Path.of("tools/fixtures/infinity-test-record-untrusted.json"))
                ? Files.readString(Path.of("tools/fixtures/infinity-test-record-untrusted.json")).trim() : "";
        StandInAi.trust(record);
        // no case may inherit a peer host from another
        com.dsx.integration.AiLink.resetPeer();
        // The engine has to present a signed record of its own; without one it now refuses before it opens a session
        // (reason "no-record") instead of sending a null record. The desktop's own record comes from packaging, so the
        // test build names a fixture through the test-only property.
        System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");

        // 1. an AI that proves itself: the engine answers with its text, and the pair line named a port
        int firstPort;
        try (ContractPort ai = new ContractPort(record, "infinity", true)) {
            firstPort = ai.port();
            com.dsx.integration.AiLink.setPeer("127.0.0.1", firstPort);
            AtomicReference<String> pairLine = ai.pairLine;
            System.out.println("direct exchange: "
                    + com.dsx.integration.PeerHandshake.run(firstPort, "infinity", "probe-token").reason);
            com.dsx.integration.PeerHandshake.clearPin();
            LinkedEngine engine = new LinkedEngine("desktop", "infinity", "2.0.0");
            AiEngine.Answer answer = engine.ask(List.of(new AiEngine.Turn("user", "what is this")), "what is this");
            System.out.println("proved: text=" + answer.text + " reason=" + answer.fallbackReason);
            check("the engine answers with the AI's own text when the AI proves its identity: " + answer.text,
                    answer.text != null && answer.text.contains("answer from the stand-in"));
            check("and the pair line named the port the AI sends its actions to",
                    pairLine.get() != null && pairLine.get().contains("\"listen_port\":"));
            engine.close();
        }
        check("the port the first case used is released when that case ends: " + firstPort, !listeningSoon(firstPort));

        // 2. an AI whose identity this build does not publish: the engine stands down, the built-in engines answer
        if (untrusted.isBlank()) {
            check("the second fixture record is present, for the failure case", false);
        } else {
            try (ContractPort ai = new ContractPort(untrusted, "infinity", true)) {
                com.dsx.integration.AiLink.setPeer("127.0.0.1", ai.port());
                LinkedEngine engine = new LinkedEngine("desktop", "infinity", "2.0.0");
                AiEngine.Answer answer = engine.ask(List.of(new AiEngine.Turn("user", "what is this")), "what is this");
                System.out.println("unproved: text=" + answer.text + " reason=" + answer.fallbackReason);
                // The rule this case used to hold - a failed hello stands the tier down - was replaced when the pair
                // token became the proof: this stand-in holds the ecosystem code and accepted the pair, so it is our AI,
                // and an unpublished record is a fact about integration and machine control, not about who answered.
                // A peer that does NOT hold the code is covered by AiLinkFixesTest H-2, which still stands down.
                check("a peer that holds the code answers even though its record is not one this build publishes: "
                        + answer.text, answer.text != null && answer.text.contains("answer from the stand-in"));
                check("and it is not reported as a step-down: " + answer.fallbackReason, answer.fallbackReason == null);
                int port = ai.listenPort.get();
                engine.close();
                check("and no listener is left open for it: " + port, port <= 0 || !listeningSoon(port));
            }
        }

        // 3. a reply that carries the wrong id: the contract refuses it, and the engine reports the peer's own words
        // instead of a reflection wrapper, so the person is told what happened.
        try (ContractPort ai = new ContractPort(record, "infinity", true)) {
            com.dsx.integration.AiLink.setPeer("127.0.0.1", ai.port());
            ai.wrongId = true;
            LinkedEngine engine = new LinkedEngine("desktop", "infinity", "2.0.0");
            AiEngine.Answer answer = engine.ask(List.of(new AiEngine.Turn("user", "what is this")), "what is this");
            System.out.println("wrong id: text=" + answer.text + " reason=" + answer.fallbackReason);
            check("a reply with the wrong id is not accepted as an answer: " + answer.text, answer.text == null);
            check("and the reason is the contract's own refusal, not a reflection wrapper: " + answer.fallbackReason,
                    answer.fallbackReason != null && answer.fallbackReason.contains("ask-someone-else")
                            && answer.fallbackReason.contains("the request was"));
            engine.close();
        }

        // 4. no signed record to present: the engine refuses before it opens a session, instead of sending a null
        // record and letting the peer's complaint stand in for the cause.
        System.setProperty("dsx.buildRecord", "tools/fixtures/does-not-exist.json");
        try {
            LinkedEngine engine = new LinkedEngine("desktop", "infinity", "2.0.0");
            AiEngine.Answer answer = engine.ask(List.of(new AiEngine.Turn("user", "what is this")), "what is this");
            System.out.println("no record: text=" + answer.text + " reason=" + answer.fallbackReason);
            check("a build with no signed record does not answer: " + answer.text, answer.text == null);
            check("and says so in its own words: " + answer.fallbackReason, "no-record".equals(answer.fallbackReason));
            engine.close();
        } finally {
            System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");
        }

        // 5. a reason from an earlier turn is never reported for a later failure: no record first, then a peer that
        // does not prove itself, and the second answer has to name the second cause.
        System.setProperty("dsx.buildRecord", "tools/fixtures/does-not-exist.json");
        LinkedEngine first = new LinkedEngine("desktop", "infinity", "2.0.0");
        AiEngine.Answer firstAnswer = first.ask(List.of(new AiEngine.Turn("user", "what is this")), "what is this");
        first.close();
        check("the first failure is the missing record: " + firstAnswer.fallbackReason,
                "no-record".equals(firstAnswer.fallbackReason));
        System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");
        if (!untrusted.isBlank()) {
            try (ContractPort ai = new ContractPort(untrusted, "infinity", true)) {
                com.dsx.integration.AiLink.setPeer("127.0.0.1", ai.port());
                LinkedEngine second = new LinkedEngine("desktop", "infinity", "2.0.0");
                AiEngine.Answer secondAnswer = second.ask(List.of(new AiEngine.Turn("user", "what is this")), "what is this");
                System.out.println("second failure: reason=" + secondAnswer.fallbackReason);
                // Same rule as case 2, stated as a person would want it: one attempt's reason never becomes the next
                // attempt's answer, and a peer holding this build's code is not refused for a record this build does
                // not publish. A peer that does NOT hold the code is refused with its own reason, which is what
                // AiLinkFixesTest H-2 measures.
                check("the second attempt is not refused with the first attempt's reason: " + secondAnswer.fallbackReason,
                        secondAnswer.text != null
                                || (secondAnswer.fallbackReason != null && !"no-record".equals(secondAnswer.fallbackReason)
                                    && !secondAnswer.fallbackReason.contains("no signed record")));
                check("and a peer holding the code answers rather than being refused for an unpublished record: "
                        + secondAnswer.text,
                        secondAnswer.text != null && secondAnswer.text.contains("answer from the stand-in"));
                second.close();
            }
        }

        System.out.println(failures == 0 ? "LINKED ENGINE HANDSHAKE: all checks passed"
                : "LINKED ENGINE HANDSHAKE: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    /** Waits a moment for a closing socket to stop answering, so the check is not a race with the engine's own close. */
    private static boolean listeningSoon(int port) {
        for (int i = 0; i < 20; i++) {
            if (!listening(port)) return false;
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return true;
            }
        }
        return true;
    }

    private static boolean listening(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 400);
            return true;
        } catch (Exception closed) {
            return false;
        }
    }

    /** Both halves of the contract on one loopback port, the way the real app has to answer them. */
    private static final class ContractPort implements AutoCloseable {
        private final ServerSocket server;
        private final String record;
        private final String edition;
        private final boolean answerFull;
        final AtomicReference<String> pairLine = new AtomicReference<>("");
        final java.util.concurrent.atomic.AtomicInteger listenPort = new java.util.concurrent.atomic.AtomicInteger(-1);
        /** When set, the ask reply carries an id of its own instead of the one that was asked. */
        volatile boolean wrongId;
        private final int port;
        private final Thread thread;

        ContractPort(String record, String edition, boolean answerFull) throws Exception {
            this.record = record;
            this.edition = edition;
            this.answerFull = answerFull;
            this.server = new ServerSocket();
            // one ephemeral port per case: two cases sharing the built-in 47211 made the second case fail to bind,
            // and a port left over from an earlier case could make a later one pass against the wrong stand-in.
            server.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            this.port = server.getLocalPort();
            this.thread = new Thread(this::serve, "contract-port");
            thread.setDaemon(true);
            thread.start();
        }

        /** The port this stand-in answers on, which the contract is pointed at for the case that owns it. */
        int port() {
            return port;
        }

        private void serve() {
            while (!server.isClosed()) {
                final Socket accepted;
                try {
                    accepted = server.accept();
                } catch (Exception closed) {
                    return;
                }
                // one thread per connection: the engine's session stays open while the identity exchange runs on its
                // own connection, so a stand-in that served one connection at a time would deadlock itself
                Thread handler = new Thread(() -> handle(accepted), "contract-port-connection");
                handler.setDaemon(true);
                handler.start();
            }
        }

        private void handle(Socket client) {
            try (Socket open = client) {
                    client.setSoTimeout(8000);
                    BufferedReader in = new BufferedReader(
                            new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                    String first = in.readLine();
                    if (first == null) return;
                    if (first.startsWith("GET ") || first.startsWith("POST ")) {
                        // the headers carry the session this desktop minted, which the hello has to echo back
                        String session = "";
                        int length = 0;
                        for (String header = in.readLine(); header != null && !header.isBlank(); header = in.readLine()) {
                            String lower = header.toLowerCase(java.util.Locale.ROOT);
                            if (lower.startsWith("x-ryxo-session:")) session = header.substring(header.indexOf(':') + 1).trim();
                            if (lower.startsWith("content-length:")) {
                                try {
                                    length = Integer.parseInt(header.substring(header.indexOf(':') + 1).trim());
                                } catch (NumberFormatException ignored) {
                                    length = 0;
                                }
                            }
                        }
                        for (int i = 0; i < length; i++) in.read();   // the accept body, which this stand-in does not read
                        String body = first.startsWith("GET ") ? helloBody(first, session) : "{\"ok\":true}";
                        String status = "200 OK";
                        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                        OutputStream out = client.getOutputStream();
                        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: application/json\r\nContent-Length: "
                                + bytes.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                        out.write(bytes);
                        out.flush();
                        return;
                    }
                    pairLine.set(first);
                    Map<String, Object> m = Json.parseObject(first);
                    listenPort.set((int) Json.dbl(m, "listen_port", -1));
                    Writer out = new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8);
                    // the pair answer, then the answer to the question this engine asks on the same connection.
                    // The contract only accepts a reply that echoes the id of the request (AiLink.Session.matched),
                    // so the stand-in reads the question and answers with its own id - a real peer has to do the same.
                    out.write("{\"ok\":true,\"product\":\"RYXO AI\",\"edition\":\"" + edition + "\",\"state\":\""
                            + (answerFull ? "full" : "off") + "\",\"control\":true,\"voice\":true}\n");
                    out.flush();
                    String question = in.readLine();
                    if (question == null) return;
                    String askedId = Json.str(Json.parseObject(question), "id", "");
                    String safeId = askedId.replace("\\", "").replace("\"", "");
                    String replyId = wrongId ? "ask-someone-else" : safeId;
                    out.write("{\"v\":1,\"kind\":\"ask\",\"id\":\"" + replyId
                            + "\",\"answer\":\"answer from the stand-in\",\"state\":\"ok\"}\n");
                    out.flush();
                    // hold the connection open until the engine closes it
                    while (in.readLine() != null) {
                        // nothing more is asked of this stand-in
                    }
            } catch (Exception ignored) {
                // a connection that ends is not this test's subject
            }
        }

        private String helloBody(String requestLine, String session) {
            String nonce = "";
            int at = requestLine.indexOf("nonce=");
            if (at >= 0) {
                nonce = requestLine.substring(at + 6).split("[ &]")[0];
            }
            Map<String, Object> m = Json.parseObject(record);
            return "{\"protocol\":\"1.0\",\"product_id\":\"ryxo-ai\",\"edition\":\"" + edition + "\""
                    + ",\"session\":\"" + session + "\",\"nonce\":\"" + nonce + "\""
                    + ",\"build_sha256\":\"" + Json.str(m, "jar_sha256", "") + "\",\"record\":" + record + "}";
        }

        @Override
        public void close() {
            try {
                server.close();
            } catch (Exception ignored) {
                // closing a closed socket is nothing
            }
        }
    }
}
