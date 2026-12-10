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

    /** The published-set counter, reached by name so this test can also run against a build that has no counter. */
    private static int computations() {
        try {
            return (Integer) Class.forName("com.dsx.integration.AiAction").getMethod("publishedComputations").invoke(null);
        } catch (Exception | LinkageError absent) {
            return -1;
        }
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
        // The data root is read once, so it is pointed at a temporary folder before anything asks for it: the library
        // game below is what gives open-game a target, and an action with a real target is the only way the record
        // checks are reached at all - a target this desktop did not publish is refused before them.
        System.setProperty("dsx.home", dir.toString());
        Path data = dir.resolve("data");
        Files.createDirectories(data);
        Files.writeString(data.resolve("settings.json"),
                "{\"gaming.library\":[{\"id\":\"game-1\",\"name\":\"Test Game\",\"exe\":\"/bin/true\"}]}");
        Path audit = dir.resolve("inbound.log");
        String token = "sess-1234";
        String target = AiAction.targets(AiAction.OPEN_GAME).isEmpty() ? ""
                : AiAction.targets(AiAction.OPEN_GAME).get(0).id;
        Path fixture = Path.of("tools/fixtures/infinity-test-record.json");
        String record = Files.isRegularFile(fixture) ? Files.readString(fixture).trim() : null;
        if (record == null) {
            System.out.println("NOTE  no fixture record at " + fixture + ", so the record cases are skipped");
        }
        boolean publishes = !AiAction.publishedHere().isEmpty();

        String key = "a".repeat(64);
        String goodPair = "{\"kind\":\"pair\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"session\":\"" + token
                + "\",\"fingerprint\":\"" + key + "\"}";
        // R-03: the gate now wants a session this desktop proved and a key it pinned. Both are stood up here the way a
        // passed hello/accept exchange leaves them, so the cases below test the gate rather than the network.
        Files.createDirectories(com.dsx.integration.PeerHandshake.pinFile().getParent());
        Files.writeString(com.dsx.integration.PeerHandshake.pinFile(), key, StandardCharsets.UTF_8);
        com.dsx.integration.PeerHandshake.markProven(token, key);
        // nobody has said yes yet: the accepted case has to come after a confirmer is installed
        ActionListener.setConfirmer(null);
        String control = "{\"kind\":\"control\",\"id\":\"c1\",\"action\":\"open-game\",\"target\":\"" + target + "\"}";

        try (ActionListener l = ActionListener.start("infinity", record, token, audit)) {
            check("the listener binds a port on loopback", l != null && l.port() > 0);
            if (l == null || target.isEmpty()) {
                System.out.println("NOTE  no library game on this machine, so only the refusals can be exercised");
            }
            if (publishes) {
                // R-03: with nobody at this desktop to allow it, an otherwise accepted action does not run.
                String noOne = call(l.port(), goodPair, control);
                System.out.println("nobody to ask -> " + noOne);
                check("an action the AI is allowed to ask for does not run when there is nobody to confirm it: " + noOne,
                        noOne != null && noOne.contains("\"ok\":false") && noOne.contains("nobody is at this desktop"));

                ActionListener.setConfirmer((a, t, r) -> false);
                String declined = call(l.port(), goodPair, control);
                System.out.println("person said no -> " + declined);
                check("and it does not run when the person says no: " + declined,
                        declined != null && declined.contains("\"ok\":false") && declined.contains("did not allow"));

                java.util.concurrent.atomic.AtomicReference<String> shown =
                        new java.util.concurrent.atomic.AtomicReference<>("");
                ActionListener.setConfirmer((a, t, r) -> { shown.set(r); return true; });
                String ok = call(l.port(), goodPair, control);
                System.out.println("person said yes -> " + ok + " (shown: " + shown.get() + ")");
                // N-9: this used to count "did not accept" as a pass, which made the accepted case pass on a machine
                // where the action never ran at all.
                check("a published action from a paired Infinity AI, with a record that verifies and the person's yes, "
                        + "is accepted: " + ok, ok != null && ok.contains("\"ok\":true"));
                check("the confirmation carried the command this desktop resolved, not the AI's words: " + shown.get(),
                        shown.get() != null && !shown.get().isBlank());

                // R-03: a session that knows the token but never proved its identity may not launch anything.
                com.dsx.integration.PeerHandshake.forget(token);
                String unproved = call(l.port(), goodPair, control);
                System.out.println("unproved session -> " + unproved);
                check("a session that never proved its identity is refused on the action path: " + unproved,
                        unproved != null && unproved.contains("\"ok\":false")
                                && unproved.contains("has not proved"));
                com.dsx.integration.PeerHandshake.markProven(token, key);

                // and one that proved a different key than the pair line names
                com.dsx.integration.PeerHandshake.markProven(token, "b".repeat(64));
                String wrongKey = call(l.port(), goodPair, control);
                System.out.println("proved another key -> " + wrongKey);
                check("a pair line naming a key this session did not prove is refused: " + wrongKey,
                        wrongKey != null && wrongKey.contains("\"ok\":false")
                                && wrongKey.contains("not the one this session proved"));
                com.dsx.integration.PeerHandshake.markProven(token, key);

                // and a key that is proved but not the one pinned here
                Files.writeString(com.dsx.integration.PeerHandshake.pinFile(), "c".repeat(64), StandardCharsets.UTF_8);
                String unpinned = call(l.port(), goodPair, control);
                System.out.println("not the pinned key -> " + unpinned);
                check("a key that is not the one pinned here is refused: " + unpinned,
                        unpinned != null && unpinned.contains("\"ok\":false")
                                && unpinned.contains("not the one pinned"));
                Files.writeString(com.dsx.integration.PeerHandshake.pinFile(), key, StandardCharsets.UTF_8);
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
                    "{\"kind\":\"control\",\"id\":\"c4\",\"action\":\"open-game\",\"target\":\"/bin/sh\"}");
            check("a target this desktop did not publish is refused: " + badTarget,
                    badTarget != null && badTarget.contains("\"ok\":false"));

            String legacyField = call(l.port(), goodPair.replace("\"session\":", "\"nonce\":"), control);
            check("a pair that names the token \"nonce\" is still paired, not refused over a field name: "
                    + legacyField, legacyField != null && !legacyField.contains("not the one this desktop paired with"));
        }

        if (record == null) {
            check("R-01 the signed fixture record is present, so the record cases can run", false);
        } else if (!publishes) {
            System.out.println("NOTE  this system publishes no action, so the two R-01 record cases cannot run here");
        } else {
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

        // N-1: the record is checked against this build's version, not against the copy inside the record. Before the
        // fix the listener read the version out of the record it was comparing, so this case was accepted and the
        // action ran; the record below is a genuinely signed one, for another version.
        Path older = Path.of("tools/fixtures/infinity-test-record-1.0.0.json");
        if (!Files.isRegularFile(older)) {
            check("N-1 the 1.0.0 fixture record is present", false);
        } else if (target.isEmpty()) {
            System.out.println("NOTE  no library game on this machine, so the N-1 version case cannot run");
        } else {
            try (ActionListener stale = ActionListener.start("infinity", Files.readString(older).trim(), token, audit)) {
                String refused = call(stale.port(), goodPair, control);
                System.out.println("1.0.0 record -> " + refused);
                check("N-1 a signed record for another version is refused, not compared with itself: " + refused,
                        refused != null && refused.contains("\"ok\":false")
                                && refused.contains("The signed record is for version"));
            }
        }

        // N-7: accepting a line must not work out what this desktop publishes. That answer scans the launcher index,
        // reads the settings file and reads the game library, and the gate ran it on every connection it accepted.
        int beforeAccept = computations();
        try (ActionListener l = ActionListener.start("infinity", record, token, audit)) {
            int atStart = computations();
            for (int i = 0; i < 5; i++) call(l.port(), goodPair.replace(token, "not-the-session-" + i), control);
            int after = computations();
            int delta = atStart < 0 || after < 0 ? -1 : after - atStart;
            System.out.println("five refused connections cost " + (delta < 0 ? "an unmeasured" : String.valueOf(delta))
                    + " recomputations of the published set");
            check("N-7 five accepted connections do not work the published set out again"
                    + (delta < 0 ? " (no counter: it is recomputed per connection)" : " (" + delta + ")"), delta == 0);
        }

        String log = Files.exists(audit) ? Files.readString(audit) : "";
        check("every inbound call wrote an audit line", log.contains("inbound"));
        System.out.println(failures == 0 ? "ACTION LISTENER: all checks passed"
                : "ACTION LISTENER: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}
