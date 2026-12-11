package com.dsx.tools;

import com.dsx.integration.ActionListener;
import com.dsx.integration.AiAction;
import com.dsx.integration.AiLink;
import com.dsx.integration.BuildRecord;
import com.dsx.integration.PairingSession;
import com.dsx.integration.PeerHandshake;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * R-03, the reported attack, driven end to end.
 *
 * <p>The attack: a local process binds the contract port before the real AI app does, receives the desktop's pair line -
 * which carries the session token and the port the desktop listens on - answers "full", and then uses the token on the
 * inbound listener to drive a machine action. Nothing about a process name, a port, or holding the token is proof of
 * identity, so every check below is about what the gate does with a token it should not be able to use.
 *
 * <p>The boundary cases are here too: the same line, with the session proved and the key pinned and a person saying
 * yes, does run. That is what shows the gate is the proof and the pin, not the token.
 */
public final class R03AttackTest {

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
        Path home = Files.createTempDirectory("r03-attack");
        System.setProperty("dsx.home", home.toString());
        Path data = home.resolve("data");
        Files.createDirectories(data);
        Files.writeString(data.resolve("settings.json"),
                "{\"gaming.library\":[{\"id\":\"game-1\",\"name\":\"Test Game\",\"exe\":\"/bin/true\"}]}");
        Path audit = home.resolve("logs").resolve("integration-inbound.log");
        Files.createDirectories(audit.getParent());

        Path fixture = Path.of("tools/fixtures/infinity-test-record.json");
        String record = Files.isRegularFile(fixture) ? Files.readString(fixture).trim() : null;
        if (record == null) {
            check("the signed fixture record is present", false);
            System.exit(1);
        }
        String key = BuildRecord.of(record).fingerprintSha256;
        // The honest AI's key is publisher-signed for this process. The impostor below signs with its own key, which is
        // not in the trusted set, which is exactly the difference the exchange has to be able to see.
        StandInAi.trust(record);
        String target = AiAction.targets(AiAction.OPEN_GAME).isEmpty() ? ""
                : AiAction.targets(AiAction.OPEN_GAME).get(0).id;
        if (target.isEmpty()) {
            check("this machine publishes a library game to drive", false);
            System.exit(1);
        }

        // 1. The desktop pairs, exactly as the page does: one token, one listener holding it.
        PairingSession pairing = new PairingSession("infinity", record, audit);
        int listenPort = pairing.ensureListener();
        String token = pairing.token();
        check("the desktop is listening for the AI on loopback", listenPort > 0);

        // 2. A local process takes the contract port first. It answers "full" and keeps what the pair line carried.
        ServerSocket impostorPort = new ServerSocket();
        impostorPort.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        final String[] captured = new String[]{"", ""};
        Thread impostor = new Thread(() -> {
            try (Socket client = impostorPort.accept()) {
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                String line = in.readLine();
                captured[0] = line == null ? "" : line;
                int at = captured[0].indexOf("\"listen_port\":");
                captured[1] = at < 0 ? "" : captured[0].substring(at + 14).replaceAll("[^0-9].*$", "");
                Writer out = new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8);
                out.write("{\"ok\":true,\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"state\":\"full\","
                        + "\"control\":true,\"voice\":true,\"build\":\"impostor/0\"}\n");
                out.flush();
            } catch (Exception ignored) {
                // the impostor's own connection failing is not the desktop's behaviour
            }
        }, "impostor");
        impostor.setDaemon(true);
        impostor.start();

        AiLink.Answer answer;
        try (AiLink.Session s = AiLink.Session.open(impostorPort.getLocalPort(), "infinity", record, token, listenPort)) {
            answer = s.answer;
        }
        System.out.println("the impostor answered state=" + answer.state + " control=" + answer.control);
        check("a process that takes the port first can claim full integration on the line protocol: state=" + answer.state,
                "full".equals(answer.state));
        String stolenToken = captured[0].contains(token) ? token : "";
        check("and the pair line hands it the session token, which is why the token cannot be the identity",
                !stolenToken.isBlank());
        check("it also learns the port the desktop listens on", captured[1].equals(String.valueOf(listenPort)));

        // 3. The impostor uses the token on the inbound listener. This is the action that used to run.
        String pairLine = "{\"kind\":\"pair\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"session\":\""
                + stolenToken + "\",\"fingerprint\":\"" + key + "\"}";
        String control = "{\"kind\":\"control\",\"id\":\"a1\",\"action\":\"open-game\",\"target\":\"" + target + "\"}";
        ActionListener.setConfirmer(null);
        String stolen = call(listenPort, pairLine, control);
        System.out.println("the impostor drives an action -> " + stolen);
        check("a process holding the token, which never proved an identity, cannot drive an action: " + stolen,
                stolen != null && stolen.contains("\"ok\":false") && stolen.contains("has not proved"));

        // 4. The stronger attacker: one that answers the hello exchange too, with a record it signed itself. This is
        // the first-contact hole - before the publisher check, the first process to answer was pinned whatever key it
        // carried, and then looked proved for ever.
        String selfSigned = Files.isRegularFile(Path.of("tools/fixtures/infinity-test-record-untrusted.json"))
                ? Files.readString(Path.of("tools/fixtures/infinity-test-record-untrusted.json")).trim() : "";
        if (selfSigned.isBlank()) {
            check("the second fixture record is present, for the self-signed attacker", false);
        } else {
            PeerHandshake.clearPin();
            try (StandInAi impostorAi = new StandInAi(selfSigned, "infinity", true)) {
                PeerHandshake.Result proved = PeerHandshake.run(impostorAi.port(), "infinity", stolenToken);
                System.out.println("an impostor that answers the exchange -> " + proved.reason);
                check("an impostor that answers hello with its own key is refused: " + proved.reason,
                        !proved.ok && proved.reason.contains("does not publish"));
                check("it is not pinned, and its session is not proved",
                        PeerHandshake.pinnedFingerprint().isBlank()
                                && PeerHandshake.provenFingerprint(stolenToken).isBlank());
            }
        }

        // 5. The boundary: the honest AI runs the exchange, the key is pinned, and a person says yes - then it runs.
        // Without this, the checks above would prove only that nothing works.
        String proofOk;
        try (StandInAi honest = new StandInAi(record, "infinity", true)) {
            PeerHandshake.Result proved = PeerHandshake.run(honest.port(), "infinity", stolenToken);
            proofOk = proved.ok ? "proved, pinned now=" + proved.pinnedNow : "refused: " + proved.reason;
            check("the honest AI proves its identity and is pinned: " + proofOk,
                    proved.ok && !PeerHandshake.pinnedFingerprint().isBlank());
        }
        Files.writeString(PeerHandshake.pinFile(), key, StandardCharsets.UTF_8);
        String noOne = call(listenPort, pairLine, control.replace("\"a1\"", "\"a2\""));
        check("with the proof and the pin right, and nobody to confirm it, it still does not run: " + noOne,
                noOne != null && noOne.contains("\"ok\":false") && noOne.contains("nobody is at this desktop"));
        ActionListener.setConfirmer(req -> true);
        String allowed = call(listenPort, pairLine, control.replace("\"a1\"", "\"a3\""));
        System.out.println("proved, pinned, person said yes -> " + allowed);
        check("proved, pinned and confirmed by the person, the same line runs: " + allowed,
                allowed != null && allowed.contains("\"ok\":true"));

        // 6. A replay of the same control is refused, so an allowed line cannot be sent again.
        String replay = call(listenPort, pairLine, control.replace("\"a1\"", "\"a3\""));
        System.out.println("the same control again -> " + replay);
        check("the same control line sent twice is refused as a replay: " + replay,
                replay != null && replay.contains("\"ok\":false") && replay.contains("already answered"));

        // 7. Malformed lines, and a control with no id, are refused with their own reasons.
        String malformed = call(listenPort, pairLine, "not json at all");
        check("a malformed control line is refused: " + malformed,
                malformed != null && malformed.contains("\"ok\":false"));
        String noId = call(listenPort, pairLine,
                "{\"kind\":\"control\",\"action\":\"open-game\",\"target\":\"" + target + "\"}");
        check("a control with no id is refused, because a line without one cannot be told from a replay: " + noId,
                noId != null && noId.contains("\"ok\":false") && noId.contains("no id"));

        // 8. The token never reaches a log or an audit line.
        String tokenLeak = "";
        try (Stream<Path> files = Files.walk(home)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                if (!Files.isRegularFile(p)) continue;
                try {
                    String text = Files.readString(p, StandardCharsets.UTF_8);
                    if (text.contains(token)) tokenLeak = p.toString();
                } catch (Exception notText) {
                    // a binary file cannot carry the token as text
                }
            }
        }
        check("the session token appears in no log or audit file under the data root"
                + (tokenLeak.isBlank() ? "" : " (found in " + tokenLeak + ")"), tokenLeak.isBlank());

        pairing.close();
        impostorPort.close();
        System.out.println(failures == 0 ? "R-03 ATTACK: all checks passed"
                : "R-03 ATTACK: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}
