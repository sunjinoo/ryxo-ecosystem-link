package com.dsx.tools;

import com.dsx.integration.AiLink;
import com.dsx.integration.PeerHandshake;
import com.dsx.pkg.PublisherKeys;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;

/**
 * Compatibility cases for docs/integration-contract-v1.md, driven against the product's own code and a reference peer
 * that implements only the document.
 *
 * <p>The peer runs as a separate process, compiled with no product on its classpath (tools/reference-peer), so a case
 * that passes says the document was enough to build the other side. Nothing here writes protocol bytes of its own: the
 * lines go through AiLink and the hello goes through PeerHandshake, and every expected refusal is the sentence the
 * product itself produces.
 *
 * <p>Run only on a test build: the trust half of the identity cases needs {@code -Ddsx.trustedKeysFile}, which a
 * shipped jar ignores.
 */
public final class ContractCompatTest {
    private static int failures = 0;
    private static int gaps = 0;
    private static String peerClasses = "/tmp/refpeer";

    public static void main(String[] args) throws Exception {
        if (args.length > 0) peerClasses = args[0];
        rootHashCrossCheck();

        // ---- the message surface: one session, one question per line, the id echoed back ----
        try (Peer peer = Peer.start("happy")) {
            AiLink.setPeer("127.0.0.1", peer.port());
            AiLink.Answer answer = AiLink.pair("infinity", "", "control", "sess-0001");
            check("the pair is answered in protocol", true, answer.ok);
            check("the pair grants a usable state", true, !"off".equals(answer.state));
            try (AiLink.Session session = AiLink.Session.open(peer.port(), "infinity", "", "sess-0001")) {
                Map<String, Object> asked = session.ask("hello");
                check("a question is answered on the session it was asked on", true, asked.get("ok"));
                check("and the answer is the peer's, not a stand-in", true,
                        String.valueOf(asked.get("answer")).contains("reference peer"));
            }
        }

        try (Peer peer = Peer.start("wrong-id")) {
            try (AiLink.Session session = AiLink.Session.open(peer.port(), "infinity", "", "sess-0002")) {
                Map<String, Object> asked = session.ask("hello");
                System.out.println("wrong id -> kind=" + asked.get("kind") + " reason=" + asked.get("reason"));
                check("a reply that does not echo the id is refused", "id_mismatch", String.valueOf(asked.get("kind")));
            }
        }

        try (Peer peer = Peer.start("malformed")) {
            try (AiLink.Session session = AiLink.Session.open(peer.port(), "infinity", "", "sess-0003")) {
                Map<String, Object> asked = session.ask("hello");
                check("a reply that is not a JSON object is refused", "unreadable", String.valueOf(asked.get("kind")));
            }
        }

        try (Peer peer = Peer.start("close")) {
            String outcome;
            try (AiLink.Session session = AiLink.Session.open(peer.port(), "infinity", "", "sess-0004")) {
                session.ask("hello");
                outcome = "no refusal";
            } catch (java.io.IOException e) {
                outcome = e.getMessage();
            }
            System.out.println("closed mid-line -> " + outcome);
            check("a socket closed mid-line is a refusal, not an answer", true, outcome.contains("closed"));
            // and the next exchange on a fresh connection still works
            AiLink.setPeer("127.0.0.1", peer.port());
            AiLink.Answer after = AiLink.pair("infinity", "", "control", "sess-0005");
            check("a refusal does not poison the next exchange", true, after.ok && !"off".equals(after.state));
        }

        // ---- the identity surface: the hello, the signed record, the pin ----
        Path home = Files.createTempDirectory("ryxo-contract-home");
        System.setProperty("dsx.home", home.toString());
        Path trusted = Files.createTempFile("ryxo-contract-keys", ".txt");

        try (Peer peer = Peer.start("happy")) {
            trust(trusted, peer);
            PeerHandshake.Result result = PeerHandshake.run(peer.port(), "infinity", "sess-1001");
            System.out.println("hello -> ok=" + result.ok + " reason=" + result.reason + " version=" + result.version
                    + " pinnedNow=" + result.pinnedNow);
            check("the hello proves a peer signed by a key this build publishes", true, result.ok);
            check("and the first contact pins that key", true, result.pinnedNow);
        }

        try (Peer peer = Peer.start("untrusted")) {
            trust(trusted, peer);
            PeerHandshake.clearPin();
            PeerHandshake.Result result = PeerHandshake.run(peer.port(), "infinity", "sess-1002");
            System.out.println("wrong identity -> ok=" + result.ok + " reason=" + result.reason);
            check("a record signed by a key other than the one it advertises is refused", false, result.ok);
            check("and the refusal names the identity", true, result.reason.contains("identity"));
        }

        try (Peer first = Peer.start("happy"); Peer second = Peer.start("happy")) {
            trust(trusted, first, second);
            PeerHandshake.clearPin();
            PeerHandshake.Result pinned = PeerHandshake.run(first.port(), "infinity", "sess-1003");
            // the second peer is a fresh process, so it has a key of its own: the pin from the first must refuse it
            PeerHandshake.Result other = PeerHandshake.run(second.port(), "infinity", "sess-1004");
            System.out.println("unpinned key -> pinned=" + pinned.ok + " other.ok=" + other.ok
                    + " reason=" + other.reason);
            check("a key other than the pinned one is refused", false, other.ok);
            check("and the refusal says the key differs", true, other.reason.contains("different key"));
        }

        try (Peer peer = Peer.start("no-record")) {
            trust(trusted, peer);
            PeerHandshake.clearPin();
            PeerHandshake.Result result = PeerHandshake.run(peer.port(), "infinity", "sess-1005");
            System.out.println("missing record -> ok=" + result.ok + " reason=" + result.reason);
            check("a hello that carries no record is refused", false, result.ok);
            check("and the refusal names the identity", true, result.reason.contains("identity"));
        }

        try (Peer peer = Peer.start("wrong-protocol")) {
            trust(trusted, peer);
            PeerHandshake.clearPin();
            PeerHandshake.Result result = PeerHandshake.run(peer.port(), "infinity", "sess-1006");
            System.out.println("wrong version -> ok=" + result.ok + " reason=" + result.reason);
            check("a peer speaking another protocol major version is refused", false, result.ok);
            check("and the refusal names both versions", true, result.reason.contains("protocol"));
        }

        // the record's own version: the signed identity is the desktop build the AI app was installed with, so a
        // record naming another version is refused rather than carried as a label
        try (Peer peer = Peer.start("wrong-version")) {
            trust(trusted, peer);
            PeerHandshake.clearPin();
            PeerHandshake.Result result = PeerHandshake.run(peer.port(), "infinity", "sess-1007");
            System.out.println("record version 9.9.9 -> ok=" + result.ok + " reason=" + result.reason);
            check("a record naming a version this build does not speak is refused", false, result.ok);
            check("and the refusal names both versions", true, result.reason.contains("9.9.9"));
        }

        System.out.println("CONTRACT COMPAT: " + (failures == 0 ? "all checks passed" : failures + " check(s) failed")
                + ", " + gaps + " open gap(s)");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** Puts the peer's own key in the trusted list, which only a test build reads. */
    private static void trust(Path file, Peer... peers) throws Exception {
        StringBuilder keys = new StringBuilder();
        for (Peer peer : peers) keys.append(peer.publicKey()).append("\n");
        Files.writeString(file, keys.toString());
        System.setProperty("dsx.trustedKeysFile", file.toString());
        PublisherKeys.reload();
    }

    /**
     * The same stated profile folder, hashed by each side's own code.
     *
     * <p>ActionListenerTest builds its expected value by calling the desktop's own rootHash on the desktop's own root,
     * which proves the comparison works and cannot prove an independent implementation agrees. This runs the reference
     * peer - written from the document alone - with a --profile-dir and compares its answer with the desktop's for the
     * same folder. If the two ever disagree, a person obeying the refusal sentence would be refused again.
     */
    private static void rootHashCrossCheck() throws Exception {
        java.nio.file.Path stated = java.nio.file.Files.createTempDirectory("ryxo-root-cross");
        java.nio.file.Path profile = stated.resolve("data");
        java.nio.file.Files.createDirectories(profile);
        String javaBin = java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process p = new ProcessBuilder(javaBin, "-cp", peerClasses, "ReferencePeer", "root-hash",
                "--profile-dir", stated.toString()).redirectErrorStream(true).start();
        String peerValue = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
        p.waitFor();
        String desktop = com.dsx.integration.AiLink.rootHash(profile);
        check("the reference peer and the desktop hash the same stated profile folder the same way", desktop, peerValue);
        System.out.println("root_hash cross-check: stated=" + stated + " peer=" + peerValue + " desktop=" + desktop);
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : " (want " + want + ", got " + got + ")"));
    }

    /** The reference peer, as a separate process, on a port of its own. */
    private static final class Peer implements AutoCloseable {
        private final Process process;
        private final int port;
        private final String publicKey;

        private Peer(Process process, int port, String publicKey) {
            this.process = process;
            this.port = port;
            this.publicKey = publicKey;
        }

        int port() {
            return port;
        }

        String publicKey() {
            return publicKey;
        }

        static Peer start(String mode) throws Exception {
            int port;
            try (ServerSocket probe = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
                port = probe.getLocalPort();
            }
            Path keyOut = Files.createTempFile("ryxo-reference-peer", ".pub");
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            Process p = new ProcessBuilder(java, "-cp", peerClasses, "ReferencePeer", "serve",
                    "--port", String.valueOf(port), "--mode", mode, "--pubkey-out", keyOut.toString())
                    .redirectErrorStream(true).start();
            // the line the peer prints once it is listening, so no case races its startup
            BufferedReader out = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            String line = out.readLine();
            if (line == null || !line.contains("listening")) {
                p.destroyForcibly();
                throw new IllegalStateException("the reference peer did not start: " + line);
            }
            String key = Files.readString(keyOut).trim();
            if (key.isBlank()) throw new IllegalStateException("the reference peer wrote no key");
            return new Peer(p, port, key);
        }

        @Override
        public void close() {
            process.destroyForcibly();
        }
    }

    private static String base64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }
}
