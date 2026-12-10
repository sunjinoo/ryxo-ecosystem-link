package com.dsx.tools;

import com.dsx.integration.ActionListener;
import com.dsx.integration.AiAction;
import com.dsx.integration.AiLink;
import com.dsx.integration.PairingSession;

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
 * The two halves of a pairing have to name the same session, or the pair succeeds and no action can arrive.
 *
 * <p>N-2: the interface minted a token for the inbound listener and then paired on its action path with a fresh 12-hex
 * nonce and no listen port, so the AI was given a session the desktop's own listener had never heard of. N-3: the
 * linked engine paired with no port at all and a token nothing was listening for. This measures the old shape against
 * the new one and then proves the new one end to end: the pair line a {@link PairingSession} produces is accepted by the
 * listener that session started, with that session's own token.
 */
public final class PairingSessionTest {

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
        // R-03: an action the AI asks for now needs a person at this desktop to allow it. This run is the person.
        ActionListener.setConfirmer(req -> true);
        Path dir = Files.createTempDirectory("ryxo-pairing");
        System.setProperty("dsx.home", dir.toString());
        Path data = dir.resolve("data");
        Files.createDirectories(data);
        Files.writeString(data.resolve("settings.json"),
                "{\"gaming.library\":[{\"id\":\"game-1\",\"name\":\"Test Game\",\"exe\":\"/bin/true\"}]}");
        Path audit = dir.resolve("inbound.log");
        Path fixture = Path.of("tools/fixtures/infinity-test-record.json");
        String record = Files.isRegularFile(fixture) ? Files.readString(fixture).trim() : null;
        if (record == null) {
            check("the signed fixture record is present", false);
            System.exit(1);
        }
        String target = AiAction.targets(AiAction.OPEN_GAME).isEmpty() ? ""
                : AiAction.targets(AiAction.OPEN_GAME).get(0).id;

        // The shape the action path used to pair with: a 12-hex nonce and no port. Nothing was listening for it.
        String oldToken = AiLink.nonce();
        String oldLine = AiLink.pairRequest("infinity", record, "control", oldToken, -1);
        System.out.println("the old action path paired with: " + oldToken + " (no listen_port: "
                + !oldLine.contains("listen_port") + ")");
        check("N-2 the old shape was a 12-hex nonce with no listen port, a session no listener held",
                oldToken.length() == 12 && !oldLine.contains("listen_port"));

        PairingSession p = new PairingSession("infinity", record, audit);
        String token = p.token();
        int port = p.ensureListener();
        System.out.println("the session now pairs with token " + token.length() + " hex chars on port " + port);
        check("N-2 the session's token is the 64-hex one the listener takes", token.matches("[0-9a-f]{64}"));
        check("N-2 and the port it hands the AI is an open one", port > 0 && p.port() == port);
        check("N-2 the token is minted once, so both halves keep naming the same session", token.equals(p.token()));
        check("N-2 starting the listener twice keeps the same port", p.ensureListener() == port);

        String line = AiLink.pairRequest("infinity", record, "control", p.token(), p.ensureListener());
        check("N-2 the pair line carries that token as \"session\"", line.contains("\"session\":\"" + token + "\""));
        check("N-2 and names the port the AI should answer on", line.contains("\"listen_port\":" + port));

        if (target.isEmpty()) {
            System.out.println("NOTE  no library game on this machine, so the end-to-end half cannot run");
        } else {
            // R-03: the listener only accepts a session that proved itself, so the AI half runs the exchange first,
            // exactly as the real app has to. The key on the pair line is then the key that proved.
            String proofRecord = Files.isRegularFile(Path.of("tools/fixtures/infinity-test-record.json"))
                    ? Files.readString(Path.of("tools/fixtures/infinity-test-record.json")).trim() : null;
            String provedKey = "a".repeat(64);
            if (proofRecord != null) {
                StandInAi.trust(proofRecord);
                try (StandInAi ai = new StandInAi(proofRecord, "infinity", true)) {
                    com.dsx.integration.PeerHandshake.Result proof =
                            com.dsx.integration.PeerHandshake.run(ai.port(), "infinity", p.token());
                    System.out.println("the AI proved its identity: ok=" + proof.ok + " reason=" + proof.reason);
                    if (proof.ok) provedKey = proof.fingerprint;
                }
            }
            // The AI answers with its own pair line, naming the session the desktop just gave it: that is the token the
            // listener has to be holding for an action to arrive at all.
            String aiPair = "{\"kind\":\"pair\",\"product\":\"RYXO AI\",\"edition\":\"infinity\",\"session\":\""
                    + p.token() + "\",\"fingerprint\":\"" + provedKey + "\"}";
            String control = "{\"kind\":\"control\",\"id\":\"p1\",\"action\":\"open-game\",\"target\":\"" + target + "\"}";
            String answer = call(port, aiPair, control);
            System.out.println("the AI's own pair line -> " + answer);
            check("N-2 the listener accepts the pair line this session produced, with a proved session and the person saying yes: " + answer,
                    answer != null && answer.contains("\"ok\":true"));
        }

        p.close();
        check("N-2 closing the session closes the inbound port", p.port() == -1);
        boolean refused;
        try {
            call(port, line, null);
            refused = false;
        } catch (java.io.IOException closed) {
            refused = true;
        }
        check("N-2 and a connection to that port afterwards is refused", refused);

        System.out.println(failures == 0 ? "PAIRING SESSION: all checks passed"
                : "PAIRING SESSION: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}
