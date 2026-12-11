package com.dsx.tools;

import com.dsx.integration.BuildRecord;
import com.dsx.integration.PeerHandshake;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

/**
 * R-03: the hello/accept exchange, driven against a stand-in AI that answers on loopback.
 *
 * <p>Every refusal below is a case the line protocol cannot tell apart from the real thing: a process that answers the
 * port and says whatever it likes. The exchange is what separates them, so the test drives the real client against a
 * real HTTP server and reads what the desktop concludes.
 */
public final class PeerHandshakeTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("peer-handshake");
        System.setProperty("dsx.home", home.toString());
        Path fixture = Path.of("tools/fixtures/infinity-test-record.json");
        String record = Files.isRegularFile(fixture) ? Files.readString(fixture).trim() : "";
        if (record.isBlank()) {
            check("the signed fixture record is present", false);
            System.exit(1);
        }
        String jarHash = BuildRecord.of(record).jarSha256;
        // the fixture's key is publisher-signed for this process only, the way an operator's own signing key would be
        StandInAi.trust(record);
        String token = "a".repeat(64);

        // A stand-in AI: it echoes whatever the fields below say, so each refusal can be produced deliberately.
        AtomicReference<String> session = new AtomicReference<>(token);
        AtomicReference<String> edition = new AtomicReference<>("infinity");
        AtomicReference<String> recordJson = new AtomicReference<>(record);
        AtomicReference<String> protocol = new AtomicReference<>("1.0");
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/integration/v1/hello", exchange -> {
            String nonce = query(exchange.getRequestURI().getQuery(), "nonce");
            String body = "{\"protocol\":\"" + protocol.get() + "\",\"product_id\":\"ryxo-ai\""
                    + ",\"edition\":\"" + edition.get() + "\",\"session\":\"" + session.get() + "\""
                    + ",\"nonce\":\"" + nonce + "\",\"build_sha256\":\"" + jarHash + "\""
                    + ",\"record\":" + recordJson.get() + "}";
            reply(exchange, 200, body);
        });
        server.createContext("/integration/v1/accept", exchange -> reply(exchange, 200, "{\"ok\":true}"));
        server.start();
        // a second stand-in that answers the hello honestly and then refuses the accept half
        HttpServer refusesAccept = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        refusesAccept.createContext("/integration/v1/hello", exchange -> {
            String nonce = query(exchange.getRequestURI().getQuery(), "nonce");
            String body = "{\"protocol\":\"1.0\",\"product_id\":\"ryxo-ai\",\"edition\":\"infinity\""
                    + ",\"session\":\"" + token + "\",\"nonce\":\"" + nonce + "\""
                    + ",\"build_sha256\":\"" + jarHash + "\",\"record\":" + record + "}";
            reply(exchange, 200, body);
        });
        refusesAccept.createContext("/integration/v1/accept", exchange -> reply(exchange, 500, "{\"ok\":false}"));
        refusesAccept.start();
        int port = server.getAddress().getPort();

        PeerHandshake.Result first = PeerHandshake.run(port, "infinity", token);
        System.out.println("first exchange: ok=" + first.ok + " reason=" + first.reason
                + " pinned now=" + first.pinnedNow);
        check("a peer that proves its identity is accepted", first.ok);
        check("it is read as the AI product at its edition", "ryxo-ai".equals(first.product) && "infinity".equals(first.edition));
        check("and its key is pinned the first time it is seen", first.pinnedNow
                && Files.isRegularFile(PeerHandshake.pinFile()));
        String pinned = PeerHandshake.pinnedFingerprint();
        check("the pin is the key the identity carried", pinned.equals(BuildRecord.of(record).fingerprintSha256));

        PeerHandshake.Result second = PeerHandshake.run(port, "infinity", token);
        check("the same peer is accepted again without re-pinning", second.ok && !second.pinnedNow);
        check("the session is recorded as proved, with the key that proved it",
                BuildRecord.of(record).fingerprintSha256.equals(PeerHandshake.provenFingerprint(token)));
        check("a session nobody proved is not recorded as proved",
                PeerHandshake.provenFingerprint("not-a-session").isBlank());
        check("the identity is signed by a key this build publishes, and the result says so", second.trusted);

        // R-03: an impostor that answers hello with a record it signed itself is refused, and is never pinned. This is
        // the first-contact hole: before this check, the first process to answer was pinned whatever key it carried.
        // The fixture claims the version this build is, so the gate this case is about - the key - is the one it
        // reaches. It used to claim 1.0.0 and was stopped at the version gate two gates earlier, which left the key
        // check unmeasured while the test still passed its "refused" half.
        Path untrustedFixture = Path.of("tools/fixtures/infinity-test-record-untrusted.json");
        if (Files.isRegularFile(untrustedFixture)) {
            PeerHandshake.clearPin();
            try (StandInAi selfSigned = new StandInAi(Files.readString(untrustedFixture).trim(), "infinity", true)) {
                PeerHandshake.Result impostor = PeerHandshake.run(selfSigned.port(), "infinity", token);
                System.out.println("self-signed identity -> " + impostor.reason);
                check("an identity signed by a key this build does not publish is refused: " + impostor.reason,
                        !impostor.ok && impostor.reason.contains("does not publish"));
                check("and it is not pinned, and its session is not recorded as proved",
                        PeerHandshake.pinnedFingerprint().isBlank()
                                && PeerHandshake.provenFingerprint(token).isBlank());
            }
            PeerHandshake.run(port, "infinity", token);
        } else {
            check("the untrusted-key fixture record is present, for the self-signed case", false);
        }

        // A peer built for another version is refused for that reason, and says so: the gate is not weakened to let a
        // fixture through, the fixture that measures the key gate simply no longer trips this one.
        Path oldVersion = Path.of("tools/fixtures/infinity-test-record-1.0.0.json");
        if (Files.isRegularFile(oldVersion)) {
            PeerHandshake.clearPin();
            try (StandInAi older = new StandInAi(Files.readString(oldVersion).trim(), "infinity", true)) {
                PeerHandshake.Result refused = PeerHandshake.run(older.port(), "infinity", token);
                System.out.println("other-version identity -> " + refused.reason);
                check("a peer built for another version is refused, and the refusal names the version: "
                        + refused.reason, !refused.ok && refused.reason.contains("names version")
                                && PeerHandshake.pinnedFingerprint().isBlank());
            }
            PeerHandshake.run(port, "infinity", token);
        } else {
            check("the 1.0.0 fixture record is present, for the version gate case", false);
        }

        // the pin is written only after the accept half passes
        PeerHandshake.clearPin();
        check("clearing the pin forgets it", PeerHandshake.pinnedFingerprint().isBlank());
        PeerHandshake.Result afterAcceptRefused = PeerHandshake.run(refusesAccept.getAddress().getPort(),
                "infinity", token);
        System.out.println("accept refused -> " + afterAcceptRefused.reason);
        check("a peer that proves a key and then fails the accept half is not left pinned: " + afterAcceptRefused.reason,
                !afterAcceptRefused.ok && PeerHandshake.pinnedFingerprint().isBlank()
                        && !Files.exists(PeerHandshake.pinFile()));
        PeerHandshake.Result rePinned = PeerHandshake.run(port, "infinity", token);
        check("after clearing, the next honest pairing pins again", rePinned.ok && rePinned.pinnedNow);

        session.set("b".repeat(64));
        PeerHandshake.Result wrongSession = PeerHandshake.run(port, "infinity", token);
        System.out.println("wrong session -> " + wrongSession.reason);
        check("a peer that does not echo this desktop's session is refused: " + wrongSession.reason,
                !wrongSession.ok && wrongSession.reason.contains("session"));
        session.set(token);

        edition.set("lite");
        PeerHandshake.Result lite = PeerHandshake.run(port, "infinity", token);
        check("an AI edition with no bridge is refused: " + lite.reason, !lite.ok && lite.reason.contains("bridge"));
        edition.set("infinity");

        protocol.set("2.0");
        PeerHandshake.Result major = PeerHandshake.run(port, "infinity", token);
        check("a different protocol major is refused: " + major.reason,
                !major.ok && major.reason.contains("protocol"));
        protocol.set("1.0");

        String tampered = record.replace("\"edition\":\"infinity\"", "\"edition\":\"max\"");
        recordJson.set(tampered);
        PeerHandshake.Result broken = PeerHandshake.run(port, "infinity", token);
        check("an identity whose signature does not check out is refused: " + broken.reason,
                !broken.ok && broken.reason.contains("did not verify"));
        recordJson.set(record);

        // a peer that presents a different key than the pinned one
        Files.createDirectories(PeerHandshake.pinFile().getParent());
        Files.writeString(PeerHandshake.pinFile(), "c".repeat(64), StandardCharsets.UTF_8);
        PeerHandshake.Result repinned = PeerHandshake.run(port, "infinity", token);
        System.out.println("different key -> " + repinned.reason);
        check("a peer presenting a different key from the pinned one is refused: " + repinned.reason,
                !repinned.ok && repinned.reason.contains("different key"));
        Files.deleteIfExists(PeerHandshake.pinFile());

        refusesAccept.stop(0);
        server.stop(0);
        PeerHandshake.Result silent = PeerHandshake.run(port, "infinity", token);
        check("a port that answers nothing is not a pairing: " + silent.reason, !silent.ok);

        // what the page shows, driven: the claim alone never earns Full integration
        PeerHandshake.Result refusedProof = PeerHandshake.run(port, "infinity", token);
        check("the page shows Full integration only after the proof passes",
                "full".equals(com.dsx.ui.views.IntegrationView.stateAfterProof("full", second)));
        check("a refused proof leaves the page at Connected for this session: " + refusedProof.reason,
                "session".equals(com.dsx.ui.views.IntegrationView.stateAfterProof("full", refusedProof)));
        check("a session-only answer is not upgraded by anything",
                "session".equals(com.dsx.ui.views.IntegrationView.stateAfterProof("session", second)));
        check("a peer that said off is not shown as connected",
                "off".equals(com.dsx.ui.views.IntegrationView.stateAfterProof("off", second)));

        System.out.println(failures == 0 ? "PEER HANDSHAKE: all checks passed"
                : "PEER HANDSHAKE: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    private static String query(String query, String name) {
        if (query == null) return "";
        for (String part : query.split("&")) {
            int eq = part.indexOf('=');
            if (eq > 0 && part.substring(0, eq).equals(name)) return part.substring(eq + 1);
        }
        return "";
    }

    private static void reply(HttpExchange exchange, int status, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
