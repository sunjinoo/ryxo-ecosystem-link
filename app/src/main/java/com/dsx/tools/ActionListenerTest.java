package com.dsx.tools;

import com.dsx.integration.ActionListener;
import com.dsx.integration.AiAction;
import com.dsx.integration.AiLink;
import com.dsx.integration.BuildRecord;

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

    /** What the confirmation was handed, in one line, so a failure says what the person would have seen. */
    private static String describe(ActionListener.Request r) {
        if (r == null) return "nothing";
        return "from=" + r.edition + " key=" + (r.fingerprint.length() > 16 ? r.fingerprint.substring(0, 16) + "…" : r.fingerprint)
                + " trusted=" + r.trusted + " pinnedOnFirstContact=" + r.pinnedOnFirstContact
                + " action=" + r.action + " target=" + r.target + " resolved=" + r.resolved;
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

        // R-03: the gate wants a session this desktop proved through the exchange, and the key it proved must be the
        // one pinned here. Both come from a real exchange against a stand-in AI, not from a test-only shortcut.
        String key = record == null ? "a".repeat(64) : BuildRecord.of(record).fingerprintSha256;
        String goodPair = "{\"kind\":\"pair\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"session\":\"" + token
                + "\",\"fingerprint\":\"" + key + "\"}";
        StandInAi standIn = null;
        if (record != null) {
            String older = Files.isRegularFile(Path.of("tools/fixtures/infinity-test-record-1.0.0.json"))
                    ? Files.readString(Path.of("tools/fixtures/infinity-test-record-1.0.0.json")).trim() : "";
            StandInAi.trust(older.isBlank() ? record : record, older.isBlank() ? record : older);
            standIn = new StandInAi(record, "infinity", true);
            com.dsx.integration.PeerHandshake.clearPin();
            com.dsx.integration.PeerHandshake.Result proof =
                    com.dsx.integration.PeerHandshake.run(standIn.port(), "infinity", token);
            System.out.println("the pairing proved: ok=" + proof.ok + " pinned now=" + proof.pinnedNow
                    + " reason=" + proof.reason);
            check("a real exchange proves the session and pins the key before the gate is asked anything",
                    proof.ok && !com.dsx.integration.PeerHandshake.pinnedFingerprint().isBlank());
        }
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

                ActionListener.setConfirmer(req -> false);
                String declined = call(l.port(), goodPair, control.replace("\"c1\"", "\"c2\""));
                System.out.println("person said no -> " + declined);
                check("and it does not run when the person says no: " + declined,
                        declined != null && declined.contains("\"ok\":false") && declined.contains("did not allow"));

                java.util.concurrent.atomic.AtomicReference<ActionListener.Request> shown =
                        new java.util.concurrent.atomic.AtomicReference<>();
                ActionListener.setConfirmer(req -> { shown.set(req); return true; });
                String ok = call(l.port(), goodPair, control.replace("\"c1\"", "\"c5\""));
                System.out.println("person said yes -> " + ok + " (shown: " + describe(shown.get()) + ")");
                // N-9: this used to count "did not accept" as a pass, which made the accepted case pass on a machine
                // where the action never ran at all.
                check("a published action from a paired Infinity AI, with a record that verifies and the person's yes, "
                        + "is accepted: " + ok, ok != null && ok.contains("\"ok\":true"));
                // A confirmer that could not be installed at all: the state is downgraded and the refusal names that
                // reason instead of reporting "nobody is at this desktop".
                ActionListener.setConfirmer(null);
                com.dsx.integration.LinkStatus.setInboundProblem(
                        "the confirmation for an inbound action could not be installed: stub failure");
                check("a build whose confirmation could not be installed may not claim Full integration",
                        "session".equals(com.dsx.integration.LinkStatus.stateFor("full")));
                String uninstalled = call(l.port(), goodPair, control.replace("\"c1\"", "\"c7\""));
                System.out.println("confirmation not installed -> " + uninstalled);
                check("and the refusal names that reason: " + uninstalled,
                        uninstalled != null && uninstalled.contains("could not be installed"));
                check("and does not say nobody is at this desktop: " + uninstalled,
                        uninstalled != null && !uninstalled.contains("nobody is at this desktop"));
                com.dsx.integration.LinkStatus.setInboundProblem("");
                check("with the confirmation in place, Full integration may be claimed again",
                        "full".equals(com.dsx.integration.LinkStatus.stateFor("full")));
                String nobody = call(l.port(), goodPair, control.replace("\"c1\"", "\"c8\""));
                check("and an uninstalled confirmer that is simply absent still reads as nobody here: " + nobody,
                        nobody != null && nobody.contains("nobody is at this desktop"));

                // A confirmer that throws is not a person saying no: the audit line and the answer must name the real
                // cause, and the action must not run.
                ActionListener.setConfirmer(req -> { throw new IllegalStateException("the confirmation window is gone"); });
                String broken = call(l.port(), goodPair, control.replace("\"c1\"", "\"c6\""));
                System.out.println("confirmer threw -> " + broken);
                check("a confirmer that throws refuses the action: " + broken,
                        broken != null && broken.contains("\"ok\":false"));
                check("and says the confirmation could not be asked: " + broken,
                        broken != null && broken.contains("could not ask the person"));
                check("and does not report it as the person saying no: " + broken,
                        broken != null && !broken.contains("did not allow"));

                check("the confirmation carried the command this desktop resolved, not the AI's words: "
                        + describe(shown.get()), shown.get() != null && !shown.get().resolved.isBlank()
                        && shown.get().resolved.contains(target));
                check("and it named the requester: the proved key, its edition, and that it is a published build: "
                        + describe(shown.get()), shown.get() != null && !shown.get().fingerprint.isBlank()
                        && shown.get().fingerprint.equals(key) && shown.get().trusted
                        && "infinity".equals(shown.get().edition));
                check("and it said the action starts a program: " + describe(shown.get()),
                        shown.get() != null && ActionListener.consequential(shown.get().action));

                // R-03: a session that knows the token but never proved its identity may not launch anything. This
                // listener's token is one nothing ever handshook for.
                String stranger = "sess-never-proved";
                try (ActionListener unprovedListener = ActionListener.start("infinity", record, stranger, audit)) {
                    String unproved = call(unprovedListener.port(),
                            goodPair.replace(token, stranger), control.replace("\"c1\"", "\"u1\""));
                    System.out.println("unproved session -> " + unproved);
                    check("a session that never proved its identity is refused on the action path: " + unproved,
                            unproved != null && unproved.contains("\"ok\":false")
                                    && unproved.contains("has not proved"));
                }

                // and one that proved a different key than the pair line names: a second exchange, for this same
                // token, against an AI whose key is not the one the pair line carries
                String olderRecord = Files.isRegularFile(Path.of("tools/fixtures/infinity-test-record-1.0.0.json"))
                        ? Files.readString(Path.of("tools/fixtures/infinity-test-record-1.0.0.json")).trim() : "";
                if (!olderRecord.isBlank()) {
                    try (StandInAi other = new StandInAi(olderRecord, "infinity", true)) {
                        com.dsx.integration.PeerHandshake.clearPin();
                        com.dsx.integration.PeerHandshake.Result otherProof =
                                com.dsx.integration.PeerHandshake.run(other.port(), "infinity", token);
                        System.out.println("a second AI proved with its own key: ok=" + otherProof.ok
                                + " reason=" + otherProof.reason);
                        if (otherProof.ok) {
                            String wrongKey = call(l.port(), goodPair, control.replace("\"c1\"", "\"u2\""));
                            System.out.println("proved another key -> " + wrongKey);
                            check("a pair line naming a key this session did not prove is refused: " + wrongKey,
                                    wrongKey != null && wrongKey.contains("\"ok\":false")
                                            && wrongKey.contains("not the one this session proved"));
                        } else {
                            check("a second AI with a key that is not the pinned one cannot even be proved: "
                                    + otherProof.reason, true);
                        }
                    }
                    // back to the pairing this listener actually holds
                    com.dsx.integration.PeerHandshake.clearPin();
                    com.dsx.integration.PeerHandshake.Result again =
                            com.dsx.integration.PeerHandshake.run(standIn.port(), "infinity", token);
                    check("the original pairing is proved and pinned again", again.ok);
                }

                // and a key that is proved but not the one pinned here
                Files.writeString(com.dsx.integration.PeerHandshake.pinFile(), "c".repeat(64), StandardCharsets.UTF_8);
                String unpinned = call(l.port(), goodPair, control.replace("\"c1\"", "\"u3\""));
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

            // The inbound half of root_hash: the AI app sends the hash of the folder its profile lives in, and a
            // desktop keeping its profile somewhere else answers with the sentence that says so, rather than an
            // ordinary pairing refusal. Both cases go over the real socket, so the field is measured on the wire.
            String otherRoot = call(l.port(),
                    goodPair.substring(0, goodPair.length() - 1) + ",\"root_hash\":\"" + "b".repeat(64) + "\"}",
                    control);
            System.out.println("another data root -> " + otherRoot);
            check("a pair line naming another data root is refused, and the refusal names --profile-dir: " + otherRoot,
                    otherRoot != null && otherRoot.contains("\"ok\":false")
                            && otherRoot.contains("--profile-dir"));
            String ourRoot = call(l.port(),
                    goodPair.substring(0, goodPair.length() - 1) + ",\"root_hash\":\""
                            + com.dsx.integration.AiLink.rootHash(com.dsx.core.AppPaths.rootPath()) + "\"}",
                    control);
            check("a pair line naming this desktop's own root is not refused over the root: " + ourRoot,
                    ourRoot != null && !ourRoot.contains("different folders"));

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
            // The end-to-end case needs a published target, and open-game is the only action with one, so on a machine
            // with no game library it cannot run. The check itself is still exercised here: the record's version is
            // compared with this build's version, not with the copy inside the record.
            com.dsx.integration.BuildRecord older1 = com.dsx.integration.BuildRecord.of(Files.readString(older).trim());
            String own = com.dsx.ui.DsxApp.version();
            com.dsx.integration.AiAction.Reason r = com.dsx.integration.AiAction.validateReason("infinity", own,
                    older1, com.dsx.integration.AiAction.MEDIA_NEXT, "", true);
            System.out.println("N-1 unit: " + r.english());
            check("N-1 a signed record for another version is refused against this build's version: " + r.english(),
                    r.english().contains("The signed record is for version")
                            && r.english().contains(older1.version) && r.english().contains(own));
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

        if (standIn != null) standIn.close();
        String log = Files.exists(audit) ? Files.readString(audit) : "";
        check("a confirmer that threw is audited as the confirmation failing", log.contains("the confirmation could not be asked"));
        check("and no audit line calls that a person's decision",
                !log.contains("id=c6") || !log.lines().anyMatch(l -> l.contains("id=c6") && l.contains("the person did not allow it")));
        check("every inbound call wrote an audit line", log.contains("inbound"));
        System.out.println(failures == 0 ? "ACTION LISTENER: all checks passed"
                : "ACTION LISTENER: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}
