package com.dsx.tools;

import com.dsx.integration.ActionListener;
import com.dsx.integration.AiAction;
import com.dsx.integration.AiLink;
import com.dsx.integration.BuildRecord;
import com.dsx.integration.EcosystemLink;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The link defects that made machine control and the RYXO AI tier unusable, each checked directly rather than by
 * reading the source: the field the session token travels in, the fingerprint the desktop presents, the matrix's
 * machine-control grant, a malformed linking code, the handshake the assistant's linked engine sends, and the game
 * action that was declared but never published.
 *
 * <p>Every check runs against the classes as built. Run it from the repository root, because it reads the signed
 * fixture record under tools/fixtures/ and points the data root at a temporary folder.
 */
public final class AiLinkFixesTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        // R-03: an action the AI asks for now needs a person at this desktop to allow it. This run is the person.
        ActionListener.setConfirmer(req -> true);
        Path root = Files.createTempDirectory("ryxo-fixes");
        // The data root is read once, so it is pointed at a temporary folder before anything asks for it.
        System.setProperty("dsx.home", root.toString());
        // A build with no signed record refuses to pair before it opens a session, so the handshake cases would measure
        // an empty pair line. The record is named through the test-only property, which a shipped build ignores.
        System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");
        Path fixture = Path.of("tools/fixtures/infinity-test-record.json");
        String recordJson = Files.isRegularFile(fixture) ? Files.readString(fixture).trim() : null;

        // R-02: the token travels in the field the listener reads.
        String pair = AiLink.pairRequest("infinity", recordJson, "control", "tok-1234");
        check("R-02 the pair line carries the session token as \"session\"", pair.contains("\"session\":\"tok-1234\""));
        check("R-02 and no longer writes it as \"nonce\"", !pair.contains("\"nonce\""));

        // T-1..T-7: the token both apps derive from the ecosystem code, on the pair line and on every ask.
        tokenOnEveryLine(recordJson);

        // T-8..T-9: the answer read waits two minutes, not the ten seconds a cold local model exceeds.
        check("T-8 the answer read waits two minutes: " + AiLink.ANSWER_TIMEOUT, AiLink.ANSWER_TIMEOUT == 120000);
        slowAnswerStillShown(recordJson);


        // R-09: the fingerprint presented is the one the record stores.
        if (recordJson == null) {
            System.out.println("NOTE  no fixture record, so the fingerprint and record checks cannot run");
        } else {
            BuildRecord r = BuildRecord.of(recordJson);
            check("R-09 the fixture record verifies against the key it carries", r.verified);
            String presented = AiLink.fingerprintOf(recordJson);
            check("R-09 the presented fingerprint is the record's own value: " + presented,
                    presented.equals(r.fingerprintSha256));
        }

        // N-6: there is one fingerprint per record. The spki switch that presented a different value is gone, so asking
        // for it changes nothing.
        if (recordJson != null) {
            String der = AiLink.fingerprintOf(recordJson);
            System.setProperty("dsx.fingerprintForm", "spki");
            String spki = AiLink.fingerprintOf(recordJson);
            System.clearProperty("dsx.fingerprintForm");
            check("N-6 no property makes this build present a fingerprint its record does not store: " + spki,
                    der.equals(spki) && der.equals(BuildRecord.of(recordJson).fingerprintSha256));
        }

        // R-05: the matrix withholds machine control when nothing is published.
        try {
            Class<?> matrix = Class.forName("com.dsx.integration.EditionMatrix");
            java.lang.reflect.Method decide =
                    matrix.getMethod("decide", String.class, String.class, boolean.class);
            Object none = decide.invoke(null, "infinity", "infinity", false);
            Object some = decide.invoke(null, "infinity", "infinity", true);
            check("R-05 a pairing that publishes no action does not claim machine control",
                    Boolean.FALSE.equals(none.getClass().getField("machineControl").get(none))
                            && Boolean.TRUE.equals(none.getClass().getField("integrate").get(none)));
            check("R-05 and still grants it when an action is published",
                    Boolean.TRUE.equals(some.getClass().getField("machineControl").get(some)));
        } catch (NoSuchMethodException missing) {
            check("R-05 the matrix can be asked what this system publishes (decide/3 is absent)", false);
        }

        // R-11: a malformed linking code is "no code", not an exception out of sync().
        System.setProperty("dsx.ecosystemCode", "this is not base64 !!");
        try {
            check("R-11 a malformed linking code is reported as no code", EcosystemLink.code() == null);
        } catch (RuntimeException e) {
            check("R-11 a malformed linking code threw " + e.getClass().getSimpleName(), false);
        } finally {
            System.clearProperty("dsx.ecosystemCode");
        }

        // R-06: an action with a target is published, so run() can reach it.
        Path data = root.resolve("data");
        Files.createDirectories(data);
        // Two games: one that starts, and one whose executable is not there, so the outcome can be measured both ways.
        // The action path reads the bare settings.json from the data root. The earlier reading of these failures was
        // wrong: the file name was never the cause. The cause was the target cache, which the cases above filled while
        // the library was still empty, so the fixture written afterwards was never read. refreshTargets() drops it.
        Files.writeString(data.resolve("settings.json"),
                "{\"gaming.library\":[{\"id\":\"game-1\",\"name\":\"Test Game\",\"exe\":\"/bin/true\"},"
                        + "{\"id\":\"game-2\",\"name\":\"Missing Game\",\"exe\":\"/tmp/ryxo-not-here/game\"}]}");
        com.dsx.integration.AiAction.refreshTargets();
        check("R-06 a game in the library gives open-game a target",
                !AiAction.targets(AiAction.OPEN_GAME).isEmpty());
        check("R-06 and open-game is published once it has one: " + AiAction.publishedHere(),
                AiAction.published(AiAction.OPEN_GAME));

        // N-4: the code and ok follow the outcome. A game whose executable is missing used to come back ok=true with
        // code "launched" and the library's own "Not launched" sentence as its text.
        AiAction.Result missing = AiAction.run(AiAction.OPEN_GAME, "game-2");
        System.out.println("a game that cannot start -> ok=" + missing.ok + " " + missing.message);
        check("N-4 a game that cannot start is a failure, not a run: " + missing.message, !missing.ok);
        check("N-4 and its sentence is the launch-failure sentence, not the library's own wording",
                missing.message.startsWith("The launch did not start:"));
        AiAction.Result started = AiAction.run(AiAction.OPEN_GAME, "game-1");
        check("N-4 a game that does start is still a success: " + started.message, started.ok);

        // R-16: every sentence the integration can show is in all six tables, in that language.
        sentencesTranslated();

        // R-04: the assistant's linked engine sends the handshake the protocol actually takes.
        handshake(recordJson, root);

        // H-1..H-3 run last: they drive the real engine, which opens an inbound listener per handshake, and the
        // handshake check above needs the contract port free to bind its own stand-in.
        tokenProofWithoutHello(recordJson, root);
        retryAfterTransportFailure(recordJson, root);
        retryWhenNothingListens(recordJson, root);

        System.out.println(failures == 0 ? "AI LINK FIXES: all checks passed"
                : "AI LINK FIXES: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    /**
     * The token the AI checks before it will pair or answer: HMAC-SHA256 over "ryxo-pair-v1", keyed with the 32-byte
     * ecosystem code, as lowercase hex. The expected value is a literal worked out outside the code under test, so this
     * fails if the derivation, the field name, or the field's presence changes. The pair line and the ask line are read
     * off a real socket rather than built by the test, because the field the AI reads is the one that goes out.
     */
    private static void tokenOnEveryLine(String recordJson) throws Exception {
        byte[] code = new byte[32];
        for (int i = 0; i < code.length; i++) code[i] = (byte) (i * 7 + 3);
        String expected = "e4b476245b962f83520ffc1d2f736af7720458386c39b9eee3e3db27b367fccc";
        System.setProperty("dsx.ecosystemCode", java.util.Base64.getEncoder().encodeToString(code));
        String pairLine = "";
        String askLine = "";
        try {
            ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            AtomicReference<String> gotPair = new AtomicReference<>("");
            AtomicReference<String> gotAsk = new AtomicReference<>("");
            Thread stand = new Thread(() -> {
                try (Socket s = server.accept()) {
                    BufferedReader in = new BufferedReader(
                            new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    java.io.Writer out = new java.io.OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
                    String first = in.readLine();
                    if (first == null) return;
                    gotPair.set(first);
                    out.write("{\"v\":1,\"ok\":true,\"state\":\"full\",\"product\":\"RYXO AI\","
                            + "\"edition\":\"infinity\",\"reason\":\"\"}\n");
                    out.flush();
                    String second = in.readLine();
                    if (second == null) return;
                    gotAsk.set(second);
                    java.util.regex.Matcher id =
                            java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(second);
                    out.write("{\"v\":1,\"ok\":true,\"kind\":\"answer\",\"id\":\""
                            + (id.find() ? id.group(1) : "") + "\",\"text\":\"4\"}\n");
                    out.flush();
                } catch (Exception ignored) {
                    // the session closing early is the shape of the failure this check is about, not an error here
                }
            }, "ryxo-token-stand-in");
            stand.setDaemon(true);
            stand.start();
            try (AiLink.Session session =
                         AiLink.Session.open(server.getLocalPort(), "infinity", recordJson, "tok-1234")) {
                session.ask("what is a theme");
            }
            stand.join(4000);
            server.close();
            pairLine = gotPair.get();
            askLine = gotAsk.get();
        } finally {
            System.clearProperty("dsx.ecosystemCode");
        }
        check("T-1 the pair line carries the code's token: " + pairLine,
                pairLine.contains("\"token\":\"" + expected + "\""));
        check("T-2 the ask line carries the same token: " + askLine,
                askLine.contains("\"token\":\"" + expected + "\""));
        check("T-3 the pair line still carries the session token and the edition it always did",
                pairLine.contains("\"session\":\"tok-1234\"") && pairLine.contains("\"edition\":\"infinity\""));

        // A build with no code leaves the field out rather than sending a token nobody can check.
        String noCode = AiLink.pairRequest("infinity", recordJson, "control", "tok-1234");
        check("T-4 a build with no ecosystem code sends no token at all", !noCode.contains("\"token\""));
        check("T-5 and the token function is empty, not a default", AiLink.token().isEmpty());

        // One byte of the code changed must change the token, which is what makes it a proof of the code.
        byte[] other = code.clone();
        other[0] ^= 0x01;
        System.setProperty("dsx.ecosystemCode", java.util.Base64.getEncoder().encodeToString(other));
        try {
            String otherToken = AiLink.token();
            check("T-6 a different code gives a different token, still 64 hex: " + otherToken,
                    !expected.equals(otherToken) && otherToken.matches("[0-9a-f]{64}"));
            check("T-7 and the pair line carries that one instead",
                    AiLink.pairRequest("infinity", recordJson, "control", "tok-1234")
                            .contains("\"token\":\"" + otherToken + "\""));
        } finally {
            System.clearProperty("dsx.ecosystemCode");
        }
    }

    /**
     * An answer held back for eleven seconds must still arrive: that is longer than the ten-second read the pair uses,
     * and it is the shape of a local model answering its first question after a cold start. If the answer read is put
     * back to the short timeout this check fails, which is the point of it.
     */
    private static void slowAnswerStillShown(String recordJson) throws Exception {
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread stand = new Thread(() -> {
            try (Socket s = server.accept()) {
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                java.io.Writer out = new java.io.OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
                if (in.readLine() == null) return;
                out.write("{\"v\":1,\"ok\":true,\"state\":\"full\",\"product\":\"RYXO AI\","
                        + "\"edition\":\"infinity\",\"reason\":\"\"}\n");
                out.flush();
                String ask = in.readLine();
                if (ask == null) return;
                java.util.regex.Matcher id =
                        java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(ask);
                Thread.sleep(11000);
                out.write("{\"v\":1,\"ok\":true,\"kind\":\"answer\",\"id\":\""
                        + (id.find() ? id.group(1) : "") + "\",\"text\":\"4\"}\n");
                out.flush();
            } catch (Exception ignored) {
                // a timeout here is the failure the check below reports
            }
        }, "ryxo-slow-stand-in");
        stand.setDaemon(true);
        stand.start();
        long start = System.currentTimeMillis();
        java.util.Map<String, Object> reply = java.util.Map.of();
        String failure = "";
        try (AiLink.Session session =
                     AiLink.Session.open(server.getLocalPort(), "infinity", recordJson, "tok-1234")) {
            reply = session.ask("what is a theme");
        } catch (Exception e) {
            failure = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        long took = System.currentTimeMillis() - start;
        stand.join(2000);
        server.close();
        System.out.println("  ..   the held-back answer came back in " + took + " ms" + (failure.isEmpty() ? "" : " " + failure));
        check("T-9 an answer slower than the old ten second read is still shown" + (failure.isEmpty() ? "" : " (" + failure + ")"),
                failure.isEmpty() && "4".equals(String.valueOf(reply.get("text"))));
    }

    /**
     * The rule that lets a correctly paired AI answer without a hello: the pair token is the proof, and the hello is only
     * for a peer this build has no token to check.
     *
     * <p>Both directions are here because one without the other is not a test: a stand-in that accepts the pair and
     * answers nothing over HTTP must let the question through (H-1), and a stand-in that refuses the pair must still
     * stand the tier down (H-2). The stand-in is a line listener on a port with no HTTP server behind it, which is
     * exactly what the AI app is.
     */
    private static void tokenProofWithoutHello(String recordJson, Path root) throws Exception {
        byte[] code = new byte[32];
        for (int i = 0; i < code.length; i++) code[i] = (byte) (i * 7 + 3);
        Path shared = root.resolve("pair-shared");
        System.setProperty("dsx.sharedDir", shared.toString());
        System.setProperty("dsx.ecosystemCode", java.util.Base64.getEncoder().encodeToString(code));
        System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");
        try {
            EcosystemLink.writeTo(shared.resolve("link").resolve("ryxo-ai.link"), "ryxo-ai", "infinity");

            // H-1: accepted pair, no HTTP listener on the port, so the hello can only time out.
            String pairAccept = "{\"v\":1,\"ok\":true,\"state\":\"assisted\",\"product\":\"RYXO AI\","
                    + "\"edition\":\"infinity\",\"reason\":\"\"}";
            String answered = askThroughStandIn(recordJson, pairAccept);
            check("H-1 a pair the AI accepted lets the question through with no hello answer: " + answered,
                    answered.startsWith("ok") && answered.contains("4"));

            // H-2: the same stand-in refusing the pair must still stand the tier down.
            String pairRefuse = "{\"v\":1,\"ok\":false,\"state\":\"off\",\"reason\":\"bad-token\"}";
            String refused = askThroughStandIn(recordJson, pairRefuse);
            check("H-2 a refused pair still stands the linked tier down: " + refused, refused.startsWith("down"));
        } finally {
            System.clearProperty("dsx.sharedDir");
            System.clearProperty("dsx.ecosystemCode");
            System.clearProperty("dsx.buildRecord");
            AiLink.resetPeer();
        }
    }

    /**
     * One question through the linked engine against a stand-in that answers the pair line and then the ask line, and
     * nothing else: there is no HTTP server on that port. Returns "ok <text>" or "down <reason>".
     */
    private static String askThroughStandIn(String recordJson, String pairReply) throws Exception {
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread stand = new Thread(() -> {
            try (Socket s = server.accept()) {
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                java.io.Writer out = new java.io.OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
                if (in.readLine() == null) return;
                out.write(pairReply + "\n");
                out.flush();
                if (!pairReply.contains("\"ok\":true")) return;
                String ask = in.readLine();
                if (ask == null) return;
                java.util.regex.Matcher id = java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(ask);
                out.write("{\"v\":1,\"ok\":true,\"kind\":\"answer\",\"id\":\""
                        + (id.find() ? id.group(1) : "") + "\",\"answer\":\"4\"}\n");
                out.flush();
            } catch (Exception ignored) {
                // a closed session is the failure the checks report
            }
        }, "ryxo-pair-stand-in");
        stand.setDaemon(true);
        stand.start();
        AiLink.setPeer("127.0.0.1", server.getLocalPort());
        String out;
        try {
            Object engine = Class.forName("com.dsx.ai.LinkedEngine")
                    .getConstructor(String.class, String.class, String.class)
                    .newInstance("desktop", "infinity", "2.0.0");
            Object answer = engine.getClass().getMethod("ask", java.util.List.class, String.class)
                    .invoke(engine, null, "what is a theme");
            boolean ok = Boolean.TRUE.equals(answer.getClass().getMethod("ok").invoke(answer));
            String text = String.valueOf(answer.getClass().getField("text").get(answer));
            Object reason = answer.getClass().getField("fallbackReason").get(answer);
            out = ok ? ("ok " + text) : ("down " + (reason == null ? "" : reason));
        } finally {
            stand.join(4000);
            server.close();
        }
        return out;
    }

    /**
     * The morning case: the AI was closed overnight, is open again, and the session the desktop held died with the old
     * process. The first ask must not reach the person as a step-down: the engine re-pairs once and asks again. The
     * stand-in accepts the first connection, answers the pair, and closes on the ask without a reply; on the second
     * connection it behaves like the AI.
     */
    private static void retryAfterTransportFailure(String recordJson, Path root) throws Exception {
        byte[] code = new byte[32];
        for (int i = 0; i < code.length; i++) code[i] = (byte) (i * 7 + 3);
        Path shared = root.resolve("retry-shared");
        System.setProperty("dsx.sharedDir", shared.toString());
        System.setProperty("dsx.ecosystemCode", java.util.Base64.getEncoder().encodeToString(code));
        System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");
        EcosystemLink.writeTo(shared.resolve("link").resolve("ryxo-ai.link"), "ryxo-ai", "infinity");
        String pairAccept = "{\"v\":1,\"ok\":true,\"state\":\"full\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"reason\":\"\"}";
        ServerSocket server = new ServerSocket(0, 2, InetAddress.getLoopbackAddress());
        Thread stand = new Thread(() -> {
            int conn = 0;
            int asks = 0;
            // The engine runs the hello on every open, and the hello is an HTTP GET that this stand-in answers nothing
            // to: only a line that starts as the pair line is the protocol. Everything else is closed unanswered, which
            // is what the real AI's line listener does with an HTTP request.
            while (conn < 8) {
                try (Socket s = server.accept()) {
                    conn++;
                    BufferedReader in = new BufferedReader(
                            new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    java.io.Writer out = new java.io.OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
                    String line = in.readLine();
                    if (line == null) continue;
                    if (!line.startsWith("{\"v\":1,\"kind\":\"pair\"")) {
                        System.out.println("  ..   stand-in connection " + conn + " was not the pair line, closed unanswered: "
                                + line.substring(0, Math.min(40, line.length())));
                        continue;
                    }
                    out.write(pairAccept + "\n");
                    out.flush();
                    String ask = in.readLine();
                    if (ask == null) continue;
                    asks++;
                    if (asks == 1) {
                        System.out.println("  ..   the stand-in closed on the first ask, as an AI that restarted would");
                        continue;   // no reply, the socket closes: a transport failure
                    }
                    java.util.regex.Matcher id = java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(ask);
                    out.write("{\"v\":1,\"ok\":true,\"kind\":\"answer\",\"id\":\""
                            + (id.find() ? id.group(1) : "") + "\",\"answer\":\"4\"}\n");
                    out.flush();
                } catch (Exception ignored) {
                    // a closed connection is what this stand-in is for
                }
            }
        }, "ryxo-retry-stand-in");
        stand.setDaemon(true);
        stand.start();
        AiLink.setPeer("127.0.0.1", server.getLocalPort());
        String out;
        try {
            Object engine = Class.forName("com.dsx.ai.LinkedEngine")
                    .getConstructor(String.class, String.class, String.class)
                    .newInstance("desktop", "infinity", "2.0.0");
            Object answer = engine.getClass().getMethod("ask", java.util.List.class, String.class)
                    .invoke(engine, null, "what is a theme");
            boolean ok = Boolean.TRUE.equals(answer.getClass().getMethod("ok").invoke(answer));
            String text = String.valueOf(answer.getClass().getField("text").get(answer));
            Object reason = answer.getClass().getField("fallbackReason").get(answer);
            out = ok ? ("ok " + text) : ("down " + (reason == null ? "" : reason));
        } finally {
            stand.join(6000);
            server.close();
            System.clearProperty("dsx.sharedDir");
            System.clearProperty("dsx.ecosystemCode");
            System.clearProperty("dsx.buildRecord");
            AiLink.resetPeer();
        }
        check("H-3 an ask that dies at the transport is re-paired and asked again: " + out, out.startsWith("ok") && out.contains("4"));
    }

    /**
     * The morning case as it actually arrives: the AI was reopened and, for a moment, nothing is listening on its port.
     * The Desktop's pair then fails with ConnectException: Connection refused, which is what harness run 49299962338
     * recorded. One settle and one retry must let the question through.
     */
    private static void retryWhenNothingListens(String recordJson, Path root) throws Exception {
        byte[] code = new byte[32];
        for (int i = 0; i < code.length; i++) code[i] = (byte) (i * 7 + 3);
        Path shared = root.resolve("listen-shared");
        System.setProperty("dsx.sharedDir", shared.toString());
        System.setProperty("dsx.ecosystemCode", java.util.Base64.getEncoder().encodeToString(code));
        System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");
        EcosystemLink.writeTo(shared.resolve("link").resolve("ryxo-ai.link"), "ryxo-ai", "infinity");
        int port;
        try (ServerSocket reserved = new ServerSocket(0, 2, InetAddress.getLoopbackAddress())) {
            port = reserved.getLocalPort();
        }
        // nothing listens on that port yet, so the engine's first connect is refused; the stand-in comes up after it
        Thread stand = new Thread(() -> {
            try {
                Thread.sleep(800);
                try (ServerSocket server = new ServerSocket(port, 2, InetAddress.getLoopbackAddress())) {
                    try (Socket s = server.accept()) {
                        BufferedReader in = new BufferedReader(
                                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                        java.io.Writer out = new java.io.OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
                        String line = in.readLine();
                        if (line != null && line.startsWith("{\"v\":1,\"kind\":\"pair\"")) {
                            out.write("{\"v\":1,\"ok\":true,\"state\":\"full\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"reason\":\"\"}\n");
                            out.flush();
                            String ask = in.readLine();
                            if (ask != null) {
                                java.util.regex.Matcher id = java.util.regex.Pattern.compile("\"id\":\"([^\"]+)\"").matcher(ask);
                                out.write("{\"v\":1,\"ok\":true,\"kind\":\"answer\",\"id\":\""
                                        + (id.find() ? id.group(1) : "") + "\",\"answer\":\"4\"}\n");
                                out.flush();
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
                // the retry is what this case is about; a stand-in that never came up shows as a failure below
            }
        }, "ryxo-listen-stand-in");
        stand.setDaemon(true);
        stand.start();
        AiLink.setPeer("127.0.0.1", port);
        String out;
        try {
            Object engine = Class.forName("com.dsx.ai.LinkedEngine")
                    .getConstructor(String.class, String.class, String.class)
                    .newInstance("desktop", "infinity", "2.0.0");
            Object answer = engine.getClass().getMethod("ask", java.util.List.class, String.class)
                    .invoke(engine, null, "what is a theme");
            boolean ok = Boolean.TRUE.equals(answer.getClass().getMethod("ok").invoke(answer));
            String text = String.valueOf(answer.getClass().getField("text").get(answer));
            Object reason = answer.getClass().getField("fallbackReason").get(answer);
            out = ok ? ("ok " + text) : ("down " + (reason == null ? "" : reason));
        } finally {
            stand.join(4000);
            System.clearProperty("dsx.sharedDir");
            System.clearProperty("dsx.ecosystemCode");
            System.clearProperty("dsx.buildRecord");
            AiLink.resetPeer();
        }
        check("H-4 a pair that is refused because nothing is listening yet is retried and answers: " + out,
                out.startsWith("ok") && out.contains("4"));
    }

    /** Every sentence the integration can return must have a row in each of the six tables. */
    private static void sentencesTranslated() throws Exception {
        java.util.List<String> sentences;
        try {
            @SuppressWarnings("unchecked")
            java.util.List<String> found =
                    (java.util.List<String>) AiAction.class.getMethod("sentences").invoke(null);
            sentences = found;
        } catch (NoSuchMethodException missing) {
            check("R-16 the integration's sentences can be listed (AiAction.sentences is absent)", false);
            return;
        }
        for (String code : new String[]{"ar", "de", "es", "fr", "pt-BR", "zh-CN"}) {
            java.util.Set<String> have = new java.util.HashSet<>();
            try (java.io.InputStream in = AiLinkFixesTest.class.getResourceAsStream("/i18n/" + code + ".tsv")) {
                if (in == null) {
                    check("R-16 the " + code + " table is on the classpath", false);
                    continue;
                }
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                    if (line.isBlank() || line.startsWith("#")) continue;
                    int tab = line.indexOf('\t');
                    if (tab > 0) have.add(line.substring(0, tab));
                }
            }
            java.util.List<String> missing = new java.util.ArrayList<>();
            for (String sentence : sentences) if (!have.contains(sentence)) missing.add(sentence);
            check("R-16 the " + code + " table carries all " + sentences.size() + " integration sentences"
                    + (missing.isEmpty() ? "" : " (missing " + missing.size() + ": " + missing.get(0) + ")"),
                    missing.isEmpty());
        }
    }

    /**
     * Starts a stand-in for the AI app on the contract's port, drives the linked engine's own handshake, and reads the
     * pair line it produced. The engine's open() is private and takes no arguments, so it is called by reflection; the
     * line it writes is the whole point.
     */
    private static void handshake(String recordJson, Path root) throws Exception {
        ServerSocket server;
        try {
            server = new ServerSocket();
            server.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), AiLink.PORT));
        } catch (Exception busy) {
            System.out.println("NOTE  port " + AiLink.PORT + " is in use, so the handshake shape cannot be read");
            return;
        }
        AtomicReference<String> line = new AtomicReference<>("");
        Thread stand = new Thread(() -> {
            try (Socket s = server.accept()) {
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                String got = in.readLine();
                if (got != null) line.set(got);
            } catch (Exception ignored) {
                // the engine closes as soon as it has no answer to read
            }
        }, "ryxo-fake-ai");
        stand.setDaemon(true);
        stand.start();

        System.setProperty("dsx.buildRecord", "tools/fixtures/infinity-test-record.json");
        try {
            Object engine = Class.forName("com.dsx.ai.LinkedEngine")
                    .getConstructor(String.class, String.class, String.class)
                    .newInstance("desktop", "infinity", "2.0.0");
            java.lang.reflect.Method open = engine.getClass().getDeclaredMethod("open");
            open.setAccessible(true);
            try {
                open.invoke(engine);
            } catch (java.lang.reflect.InvocationTargetException expected) {
                // the stand-in answers nothing, so the handshake fails after the line has been written
            }
        } catch (NoSuchMethodException missing) {
            System.out.println("NOTE  LinkedEngine.open() is not present, so the handshake shape cannot be read");
        } finally {
            System.clearProperty("dsx.buildRecord");
            server.close();
        }
        stand.join(4000);

        String got = line.get();
        System.out.println("handshake pair line: " + got);
        check("R-04 the handshake names the edition this build runs as, not the desktop id",
                got.contains("\"edition\":\"infinity\""));
        check("R-04 it carries a 64-hex session token",
                got.matches(".*\"session\":\"[0-9a-f]{64}\".*"));
        check("R-04 and it carries the signed record itself rather than the word for an edition",
                recordJson != null && got.contains("\"record\":{\"product\":\"RYXO Desktop\""));

        // N-3: pairing with no port made the engine able to pair and unable to be driven. The line must name the port
        // the AI sends to, and that port must be one holding this handshake's own token.
        java.util.regex.Matcher portMatcher = java.util.regex.Pattern.compile("\"listen_port\":(\\d+)").matcher(got);
        java.util.regex.Matcher tokenMatcher = java.util.regex.Pattern.compile("\"session\":\"([0-9a-f]{64})\"").matcher(got);
        check("N-3 the pair line names the port the AI sends its actions to", portMatcher.find());
        check("N-3 and the session token travels with it", tokenMatcher.find());
        if (!portMatcher.find(0) || !tokenMatcher.find(0)) return;
        int listenPort = Integer.parseInt(portMatcher.group(1));
        String token = tokenMatcher.group(1);
        if (targetForHandshake().isEmpty()) {
            System.out.println("NOTE  no library game on this machine, so the inbound half of N-3 cannot run");
            return;
        }
        // R-03: the engine's listener only accepts a session that proved itself. This drives the exchange the engine
        // runs, for the same token, and then uses the key it proved on the pair line.
        String record = Files.isRegularFile(Path.of("tools/fixtures/infinity-test-record.json"))
                ? Files.readString(Path.of("tools/fixtures/infinity-test-record.json")).trim() : null;
        String provedKey = "a".repeat(64);
        if (record != null) {
            StandInAi.trust(record);
            try (StandInAi ai = new StandInAi(record, "infinity", true)) {
                com.dsx.integration.PeerHandshake.Result proof =
                        com.dsx.integration.PeerHandshake.run(ai.port(), "infinity", token);
                System.out.println("the engine's AI proved its identity: ok=" + proof.ok + " reason=" + proof.reason);
                if (proof.ok) provedKey = proof.fingerprint;
            }
        }
        String aiPair = "{\"kind\":\"pair\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"session\":\""
                + token + "\",\"fingerprint\":\"" + provedKey + "\"}";
        String control = "{\"kind\":\"control\",\"id\":\"h1\",\"action\":\"open-game\",\"target\":\""
                + targetForHandshake() + "\"}";
        String answer = null;
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), listenPort), 2000);
            s.setSoTimeout(8000);
            java.io.Writer out = new java.io.OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.write(aiPair + "\n");
            out.write(control + "\n");
            out.flush();
            answer = in.readLine();
        } catch (Exception e) {
            answer = "could not connect: " + e.getMessage();
        }
        System.out.println("inbound to the engine's own port -> " + answer);
        check("N-3 the engine's handshake leaves a listener on that port holding that token, with a proved session and the person saying yes: " + answer,
                answer != null && answer.contains("\"ok\":true"));
    }

    private static String targetForHandshake() {
        return AiAction.targets(AiAction.OPEN_GAME).isEmpty() ? "" : AiAction.targets(AiAction.OPEN_GAME).get(0).id;
    }
}
