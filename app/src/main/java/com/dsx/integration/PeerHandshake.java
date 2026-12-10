package com.dsx.integration;

import com.dsx.core.Json;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/**
 * The hello/accept exchange from the integration design document, sections 5 and 6.
 *
 * <p>This is the part that proves <em>which process on this machine</em> is answering. The line protocol on the contract
 * port is desktop-internal: it carries a session and it is checked, but a local process that binds the port first can
 * answer it and claim any state it likes. This exchange is the one that requires the peer to present a signed build
 * identity, a protocol version and a key that is the same one it presented last time.
 *
 * <p>The checks run in the document's order and stop at the first failure: session token echoed, loopback only, protocol
 * major, pinned key, identity signature, jar hash, product id, edition. Nothing is pinned and nothing is written until
 * they have all passed.
 */
public final class PeerHandshake {

    /** The protocol this build speaks. A different major is a refusal, not a negotiation. */
    public static final String PROTOCOL = "1.0";
    private static final SecureRandom NONCE = new SecureRandom();
    /** The product id the AI app states. Anything else is not this product. */
    public static final String AI_PRODUCT = "ryxo-ai";

    /** What the exchange found. A refusal carries the reason and never looks like a grant. */
    public static final class Result {
        public final boolean ok;
        public final String reason;
        public final String product;
        public final String edition;
        public final String version;
        public final String protocol;
        public final String fingerprint;
        public final boolean pinnedNow;

        Result(boolean ok, String reason, String product, String edition, String version, String protocol,
               String fingerprint, boolean pinnedNow) {
            this.ok = ok;
            this.reason = reason;
            this.product = product;
            this.edition = edition;
            this.version = version;
            this.protocol = protocol;
            this.fingerprint = fingerprint;
            this.pinnedNow = pinnedNow;
        }

        static Result refused(String reason) {
            return new Result(false, reason, "", "", "", "", "", false);
        }
    }

    private PeerHandshake() {
    }

    /**
     * Runs the exchange against the AI on the given loopback port and answers whether it proved itself.
     *
     * @param expectedEdition the AI edition this desktop is willing to link with
     * @param sessionToken    the token this desktop minted for the pairing; the peer has to echo it
     */
    public static Result run(int port, String expectedEdition, String sessionToken) {
        if (port <= 0) return Result.refused("the AI app has no port to answer on");
        if (sessionToken == null || sessionToken.isBlank()) return Result.refused("this desktop minted no session");
        // fresh for every hello, so an answer to an earlier exchange cannot be replayed at this one
        byte[] raw = new byte[16];
        NONCE.nextBytes(raw);
        StringBuilder sb = new StringBuilder(32);
        for (byte b : raw) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        String nonce = sb.toString();
        String url = "http://127.0.0.1:" + port + "/integration/v1/hello?nonce=" + nonce;
        // loopback only, and not negotiable: a peer on any other address is not on this machine
        if (!URI.create(url).getHost().equals("127.0.0.1")) return Result.refused("not a loopback peer");

        String body;
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(3))
                    .header("X-Ryxo-Session", sessionToken)
                    .header("X-Ryxo-Protocol", PROTOCOL)
                    .GET().build();
            HttpResponse<String> answer = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (answer.statusCode() != 200) return Result.refused("the AI app answered " + answer.statusCode());
            body = answer.body();
        } catch (Exception e) {
            return Result.refused("the AI app did not answer the hello: " + e.getClass().getSimpleName());
        }

        Map<String, Object> m;
        try {
            m = Json.parseObjectStrict(body);
        } catch (RuntimeException e) {
            return Result.refused("the hello answer was not a JSON object");
        }

        // 1. the session this desktop minted, echoed back
        String echoed = Json.str(m, "session", "");
        if (!echoed.equals(sessionToken)) return Result.refused("the hello did not echo this desktop's session");
        // 1b. the nonce, so an old answer cannot be replayed
        if (!nonce.equals(Json.str(m, "nonce", ""))) return Result.refused("the hello did not echo the nonce");
        // 2. protocol major
        String protocol = Json.str(m, "protocol", "");
        if (!major(protocol).equals(major(PROTOCOL))) {
            return Result.refused("the AI app speaks protocol " + (protocol.isBlank() ? "unknown" : protocol)
                    + " and this build speaks " + PROTOCOL);
        }
        // 3. product and edition
        String product = Json.str(m, "product_id", "");
        if (!AI_PRODUCT.equals(product)) return Result.refused("that did not say it was " + AI_PRODUCT);
        String edition = Json.str(m, "edition", "");
        if (!EditionMatrix.aiCarriesBridge(edition)) {
            return Result.refused("the AI edition " + (edition.isBlank() ? "unknown" : edition) + " carries no bridge");
        }
        if (!edition.equalsIgnoreCase(expectedEdition)) {
            return Result.refused("the AI app is " + edition + " and this pairing expected " + expectedEdition);
        }
        // 4. the signed identity, checked against the key it carries
        // the identity travels as an object, so it is read as one and written back to the exact JSON BuildRecord reads
        Map<String, Object> recordMap = Json.obj(m, "record");
        String recordJson = recordMap.isEmpty() ? "" : Json.write(recordMap);
        BuildRecord record = BuildRecord.of(recordJson);
        if (!record.verified) return Result.refused("the AI app's build identity did not verify: " + record.problem);
        if (!record.edition.equalsIgnoreCase(edition)) {
            return Result.refused("the signed identity names " + record.edition + " and the hello named " + edition);
        }
        // 5. the jar hash: a 64-hex value, and the same one inside the signed identity
        String jarHash = Json.str(m, "build_sha256", "");
        if (!jarHash.matches("[0-9a-f]{64}")) return Result.refused("the hello carried no usable jar hash");
        if (!jarHash.equalsIgnoreCase(record.jarSha256)) {
            return Result.refused("the jar hash in the hello is not the one in the signed identity");
        }
        // 6. the key itself: the same one as last time, or the first one this desktop has seen
        String fingerprint = record.fingerprintSha256;
        if (fingerprint == null || !fingerprint.matches("[0-9a-f]{64}")) {
            return Result.refused("the signed identity carried no usable key");
        }
        String pinned = pinnedFingerprint();
        boolean pinnedNow = false;
        if (!pinned.isBlank() && !pinned.equals(fingerprint)) {
            return Result.refused("the AI app presented a different key from the one pinned here");
        }
        if (pinned.isBlank()) {
            pin(fingerprint);
            pinnedNow = true;
        }

        Result ok = new Result(true, "", product, edition, record.version, protocol, fingerprint, pinnedNow);
        // 7. the accept half: this desktop states its own identity, and the AI runs the same checks on it
        if (!accept(port, sessionToken)) return Result.refused("the AI app did not accept this desktop's identity");
        return ok;
    }

    private static boolean accept(int port, String sessionToken) {
        try {
            String recordJson = BuildRecord.forEdition("infinity", Path.of("build-record.json")) == null ? ""
                    : BuildRecord.forEdition("infinity", Path.of("build-record.json")).toSend();
            String body = "{\"protocol\":" + AiLink.quote(PROTOCOL) + ",\"product_id\":\"ryxo-desktop\""
                    + ",\"version\":" + AiLink.quote(com.dsx.ui.DsxApp.version())
                    + ",\"edition\":\"infinity\""
                    + (recordJson == null || recordJson.isBlank() ? "" : ",\"record\":" + recordJson) + "}";
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("http://127.0.0.1:" + port + "/integration/v1/accept"))
                    .timeout(Duration.ofSeconds(3))
                    .header("X-Ryxo-Session", sessionToken)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
            HttpResponse<String> answer = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return answer.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    private static String major(String protocol) {
        int dot = protocol.indexOf('.');
        return dot < 0 ? protocol : protocol.substring(0, dot);
    }

    /** Where the pinned key lives: beside the link files, owner-only. */
    public static Path pinFile() {
        return EcosystemLink.sharedFiles().resolve("ai-peer-key");
    }

    /** The pinned peer key, or "" when this desktop has not pinned one yet. */
    public static String pinnedFingerprint() {
        try {
            Path p = pinFile();
            if (!Files.isRegularFile(p)) return "";
            return Files.readString(p, StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            return "";
        }
    }

    /** Pins the peer's key. Written owner-only, because it is the value every later pairing is checked against. */
    static void pin(String fingerprint) {
        try {
            Path p = pinFile();
            Files.createDirectories(p.getParent());
            Files.writeString(p, fingerprint, StandardCharsets.UTF_8);
            try {
                Files.setPosixFilePermissions(p, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException notPosix) {
                // a filesystem without POSIX permissions keeps the file as it is
            }
        } catch (Exception e) {
            // a pin that could not be written leaves the next pairing to pin again, which is the safe direction
        }
    }
}
