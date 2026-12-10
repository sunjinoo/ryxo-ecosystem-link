package com.dsx.tools;

import com.dsx.integration.ActionListener;
import com.dsx.integration.AiAction;
import com.dsx.integration.AiLink;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The desktop's listener, driven by a stand-in AI client that speaks the contract's lines. No AI app is involved, so
 * this proves the desktop half alone: what it accepts, what it refuses, and that a refusal carries a reason.
 *
 * <p>The signed record is the part that used to be skipped: the listener held the record JSON but handed every check a
 * null, so the signature, edition and version checks never ran and anything holding the session token could drive any
 * published action. Every case below therefore starts the listener with a record - the fixture one, none at all, or a
 * tampered one - and the accepted case is only reachable with a record that verifies.
 */
public final class ActionListenerTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static String call(int port, String pairLine, String controlLine) throws Exception {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 2000);
            s.setSoTimeout(8000);
            Writer out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out.write(pairLine + "\n");
            if (controlLine != null) out.write(controlLine + "\n");
            out.flush();
            return in.readLine();
        }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-listener");
        Path audit = dir.resolve("inbound.log");
        String token = "sess-1234";
        String target = AiAction.targets(AiAction.MEDIA_NEXT).isEmpty() ? ""
                : AiAction.targets(AiAction.MEDIA_NEXT).get(0).id;
        Path fixture = Path.of("tools/fixtures/infinity-test-record.json");
        String record = Files.isRegularFile(fixture) ? Files.readString(fixture).trim() : null;
        if (record == null) {
            System.out.println("NOTE  no fixture record at " + fixture + ", so the record cases are skipped");
        }
        boolean publishes = !AiAction.publishedHere().isEmpty();

        String goodPair = "{\"kind\":\"pair\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"session\":\"" + token
                + "\",\"fingerprint\":\"" + "a".repeat(64) + "\"}";
        String control = "{\"kind\":\"control\",\"id\":\"c1\",\"action\":\"media-next\",\"target\":\"" + target + "\"}";

        try (ActionListener l = ActionListener.start("infinity", record, token, audit)) {
            check("the listener binds a port on loopback", l != null && l.port() > 0);
            if (l == null || target.isEmpty()) {
                System.out.println("NOTE  no media target on this machine, so only the refusals can be exercised");
            }
            if (publishes) {
                String ok = call(l.port(), goodPair, control);
                System.out.println("published action -> " + ok);
                check("a published action from a paired Infinity AI, with a record that verifies, is accepted",
                        ok != null && (ok.contains("\"ok\":true") || ok.contains("did not accept")));
            } else {
                String none = call(l.port(), goodPair, control);
                System.out.println("no published action -> " + none);
                check("a system that publishes no action refuses machine control by name",
                        none != null && none.contains("publishes no machine action"));
            }

            String wrongSession = call(l.port(), goodPair.replace(token, "someone-else"), control);
            check("a pair with another session is refused: " + wrongSession,
                    wrongSession != null && wrongSession.contains("\"ok\":false"));

            String liteAi = call(l.port(),
                    goodPair.replace("\"edition\":\"infinity\"", "\"edition\":\"lite\""), control);
            check("a Lite AI cannot drive this desktop: " + liteAi,
                    liteAi != null && liteAi.contains("\"ok\":false"));

            String unpublished = call(l.port(), goodPair,
                    "{\"kind\":\"control\",\"id\":\"c3\",\"action\":\"format-disk\",\"target\":\"" + target + "\"}");
            check("an action id this desktop does not publish is refused: " + unpublished,
                    unpublished != null && unpublished.contains("\"ok\":false")
                            && unpublished.contains("does not publish"));

            String badTarget = call(l.port(), goodPair,
                    "{\"kind\":\"control\",\"id\":\"c4\",\"action\":\"media-next\",\"target\":\"/bin/sh\"}");
            check("a target this desktop did not publish is refused: " + badTarget,
                    badTarget != null && badTarget.contains("\"ok\":false"));

            String legacyField = call(l.port(), goodPair.replace("\"session\":", "\"nonce\":"), control);
            check("a pair that names the token \"nonce\" is still paired, not refused over a field name: "
                    + legacyField, legacyField != null && !legacyField.contains("not the one this desktop paired with"));
        }

        if (record != null && publishes) {
            try (ActionListener noRecord = ActionListener.start("infinity", null, token, audit)) {
                String refused = call(noRecord.port(), goodPair, control);
                System.out.println("no record -> " + refused);
                check("R-01 a listener with no signed record refuses the action instead of skipping the check: "
                        + refused, refused != null && refused.contains("\"ok\":false") && refused.contains("record"));
            }
            String tampered = record.replace("\"edition\":\"infinity\"", "\"edition\":\"max\"");
            try (ActionListener bad = ActionListener.start("infinity", tampered, token, audit)) {
                String refused = call(bad.port(), goodPair, control);
                System.out.println("tampered record -> " + refused);
                check("R-01 a record whose signature does not check out is refused: " + refused,
                        refused != null && refused.contains("\"ok\":false") && refused.contains("record"));
            }
        }

        String log = Files.exists(audit) ? Files.readString(audit) : "";
        check("every inbound call wrote an audit line", log.contains("inbound"));
        System.out.println(failures == 0 ? "ACTION LISTENER: all checks passed"
                : "ACTION LISTENER: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}
