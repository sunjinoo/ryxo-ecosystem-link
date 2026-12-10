package com.dsx.tools;

import com.dsx.integration.AiLink;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * The desktop half of the AI link against a stand-in for the AI app: the same one line out, one line back, on
 * loopback. What is proved here is that the desktop reads the answer the contract defines and never upgrades it.
 */
public final class IntegrationLinkTest {

    private static int failed;

    public static void main(String[] args) throws Exception {
        // the answer the AI app gives when the pair is not Infinity plus Infinity, or no record was sent
        check("an assisted answer is read as assisted",
                answerFor("{\"v\":1,\"ok\":true,\"product\":\"RYXO AI\",\"edition\":\"max\",\"state\":\"assisted\",\"control\":true,\"voice\":false,\"reason\":\"pair-capped\",\"audit\":\"9c31ab07\"}")
                        .state.equals("assisted"));
        check("the refusal sentence is the contract's own wording",
                answerFor("{\"v\":1,\"ok\":true,\"state\":\"assisted\",\"reason\":\"pair-capped\"}").sentence()
                        .equals("Connected for this session only. Full integration needs a desktop that carries the integration, with RYXO AI Max or Infinity."));
        check("a version refusal is off, not assisted",
                answerFor("{\"v\":1,\"ok\":false,\"state\":\"off\",\"reason\":\"version\"}").state.equals("off"));
        check("a state this build does not know is treated as off, never as full",
                answerFor("{\"v\":1,\"ok\":true,\"state\":\"unlimited\",\"reason\":\"both-infinity\"}").state.equals("off"));
        check("full is only full when the AI app says full",
                answerFor("{\"v\":1,\"ok\":true,\"edition\":\"infinity\",\"state\":\"full\",\"control\":true,\"voice\":true,\"reason\":\"both-infinity\",\"audit\":\"9c31ab07\"}")
                        .state.equals("full"));

        for (String code : new String[]{"record-missing", "no-pinned-key", "fingerprint-not-pinned", "signature-invalid", "record-mismatch"}) {
            check("the record reason " + code + " has its own sentence, not the capped one",
                    !AiLink.reasonSentence(code).isBlank()
                            && !AiLink.reasonSentence(code).equals(AiLink.reasonSentence("pair-capped")));
        }
        check("an Infinity pair with no key answers with its own reason, never pair-capped",
                answerFor("{\"v\":1,\"ok\":true,\"state\":\"assisted\",\"reason\":\"no-pinned-key\"}").sentence()
                        .equals(AiLink.reasonSentence("no-pinned-key")));

        AiLink.Answer malformed = AiLink.parse("not json at all");
        check("a line that is not a JSON object is refused as malformed", malformed.state.equals("off") && malformed.reason.equals("malformed"));

        String request = AiLink.pairRequest("infinity", null, "control", "6f1c9a2e");
        java.util.Map<String, Object> sent = com.dsx.core.Json.parseObject(request);
        check("the request carries the fields the contract asks for",
                com.dsx.core.Json.dbl(sent, "v", 0) == 1
                        && "pair".equals(com.dsx.core.Json.str(sent, "kind", ""))
                        && "RYXO Desktop".equals(com.dsx.core.Json.str(sent, "product", ""))
                        && "infinity".equals(com.dsx.core.Json.str(sent, "edition", ""))
                        && "control".equals(com.dsx.core.Json.str(sent, "scope", ""))
                        // The session token travels as "session": the field the desktop's own listener reads. It was
                        // written as "nonce" here and read as "session" there, so the two halves never agreed.
                        && "6f1c9a2e".equals(com.dsx.core.Json.str(sent, "session", "")));
        check("a build with no record sends no record rather than an empty one", !sent.containsKey("record"));
        check("the request is a single line even though it carries nested JSON",
                !request.contains("\n") && AiLink.oneLine("{\n \"a\": \"b c\" \n}").equals("{\"a\":\"b c\"}"));

        // ---- a real socket, so the framing is proved and not just the parsing
        try (ServerSocket server = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            Thread answerer = new Thread(() -> {
                try (Socket s = server.accept()) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    String line = in.readLine();
                    boolean oneLine = line != null && line.startsWith("{") && !line.contains("\n");
                    OutputStream out = s.getOutputStream();
                    out.write(("{\"v\":1,\"ok\":true,\"state\":\"assisted\",\"reason\":\"pair-capped\",\"nonce\":\"6f1c9a2e\"}\n")
                            .getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    check("the request is one line of JSON", oneLine);
                } catch (Exception e) {
                    check("the request is one line of JSON", false);
                }
            });
            answerer.start();
            AiLink.Answer a = AiLink.ask(server.getLocalPort(), AiLink.pairRequest("infinity", null, "control", "6f1c9a2e"));
            answerer.join(3000);
            check("the answer comes back over a real connection", a.state.equals("assisted") && a.reason.equals("pair-capped"));
        }

        // ---- nothing is retried: a refused pair is an answer, and a second connection is never opened
        int[] connections = {0};
        try (ServerSocket server = new ServerSocket(0, 4, java.net.InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(1200);
            Thread answerer = new Thread(() -> {
                try {
                    while (true) {
                        try (Socket s = server.accept()) {
                            connections[0]++;
                            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                            in.readLine();
                            OutputStream out = s.getOutputStream();
                            out.write("{\"v\":1,\"ok\":true,\"state\":\"assisted\",\"reason\":\"pair-capped\"}\n".getBytes(StandardCharsets.UTF_8));
                            out.flush();
                        }
                    }
                } catch (Exception ignored) {
                    // the listener closing is how this thread ends
                }
            });
            answerer.start();
            AiLink.ask(server.getLocalPort(), AiLink.pairRequest("infinity", null, "control", "a"));
            answerer.join(2000);
            check("one ask opens exactly one connection and does not retry a refusal", connections[0] == 1);
        }

        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static AiLink.Answer answerFor(String line) {
        try {
            return AiLink.parse(line);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void check(String what, boolean ok) {
        if (!ok) failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }
}
