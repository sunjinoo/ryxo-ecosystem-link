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
 * <p>The checks run in the document's order and stop at the first failure: session token echoed, nonce echoed, loopback
 * only, protocol major, product id, edition, identity signature, jar hash, pinned key. Nothing is pinned and nothing is
 * written until they have all passed <em>and</em> the peer has accepted this desktop's own identity.
 *
 * <p>What this proves, and what it does not. A record's signature is checked against the key the record carries, so it
 * proves the record is consistent with that key: it does not prove who holds the key. On the first pairing there is no
 * pin yet, so the first process to answer with a well-formed record is the one pinned. That is trust on first use, and
 * it is why {@link Result#trusted} exists: when the identity is signed by a key in {@code PublisherKeys.trusted()} the
 * page may say the peer is a published RYXO build, and when it is not, the page says the identity was pinned on first
 * contact instead. The pin file lives in this app's own settings folder, not the shared folder the peer apps write, and
 * it is owner-only; neither stops a process running as the same user, which is why the action gate asks the person
 * before it launches anything.
 */
public final class PeerHandshake {

    /** The protocol this build speaks. A different major is a refusal, not a negotiation. */
    public static final String PROTOCOL = "1.0";
    private static final SecureRandom NONCE = new SecureRandom();

    /**
     * The sessions this process has proved, token to the key that proved it. The action gate asks this before it runs
     * anything: a session that only knows the token is a session that was never proved, and the token itself is handed
     * to whoever answers on the port first.
     */
    private static final java.util.Map<String, String> PROVEN = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, String> eldest) {
                    return size() > 8;
                }
            });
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
        /** True when the identity is signed by a key this build ships as a publisher key, not merely self-consistent. */
        public final boolean trusted;

        Result(boolean ok, String reason, String product, String edition, String version, String protocol,
               String fingerprint, boolean pinnedNow, boolean trusted) {
            this.ok = ok;
            this.reason = reason;
            this.product = product;
            this.edition = edition;
            this.version = version;
            this.protocol = protocol;
            this.fingerprint = fingerprint;
            this.pinnedNow = pinnedNow;
            this.trusted = trusted;
        }

        static Result refused(String reason) {
            return new Result(false, reason, "", "", "", "", "", false, false);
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
        // 6b. R-03: whose key is it? A record checked against the key it carries proves only that the record is
        // consistent with that key. On the first pairing there is no pin, so without this check the first process to
        // answer would be pinned and then look proved for ever. The identity therefore has to be signed by a key this
        // build publishes: an impostor's own key cannot be, so it never reaches the pin.
        boolean trusted = publisherTrusted(recordMap);
        if (!trusted) {
            return Result.refused("the AI app's identity is signed by a key this build does not publish, so this"
                    + " pairing stays a session; a key it signs itself would only prove the record agrees with itself");
        }
        String pinned = pinnedFingerprint();
        if (!pinned.isBlank() && !pinned.equals(fingerprint)) {
            // R-03: no key material in the sentence. The page and the audit line say that the key differs and what to
            // do about it; the values themselves are only in the pin file.
            return Result.refused("the AI app presented a different key from the one pinned here;"
                    + " clear the pinned key on this page if the AI app was reinstalled");
        }
        boolean pinnedNow = pinned.isBlank();

        // 7. the accept half first: this desktop states its own identity and the AI runs the same checks on it. The pin
        // is written only after that, so a peer that proves a key and then fails accept is not left pinned here.
        if (!accept(port, sessionToken, expectedEdition)) {
            return Result.refused("the AI app did not accept this desktop's identity");
        }
        if (pinnedNow) pin(fingerprint);
        PROVEN.put(sessionToken, fingerprint);
        IDENTITY.put(fingerprint, new boolean[]{true, pinnedNow});
        return new Result(true, "", product, edition, record.version, protocol, fingerprint, pinnedNow, trusted);
    }

    /**
     * Whether the identity is signed by a key this build ships, rather than by whatever key it carried.
     *
     * <p>The record carries an X.509 certificate; the trusted list holds public keys. The comparison is therefore
     * between the certificate's own public key encoding and the trusted keys' encodings, which is the same value on
     * both sides.
     */
    private static boolean publisherTrusted(Map<String, Object> recordMap) {
        try {
            byte[] der = java.util.Base64.getDecoder().decode(Json.str(recordMap, "publicKey", ""));
            java.security.cert.X509Certificate cert = (java.security.cert.X509Certificate)
                    java.security.cert.CertificateFactory.getInstance("X.509")
                            .generateCertificate(new java.io.ByteArrayInputStream(der));
            byte[] keyBytes = cert.getPublicKey().getEncoded();
            for (java.security.PublicKey k : com.dsx.pkg.PublisherKeys.trusted()) {
                if (java.util.Arrays.equals(k.getEncoded(), keyBytes)) return true;
            }
            // or the certificate itself is one this build was told to trust, by fingerprint
            String fingerprint = BuildRecord.sha256(der);
            for (String trusted : com.dsx.pkg.PublisherKeys.trustedFingerprints()) {
                if (trusted.equalsIgnoreCase(fingerprint)) return true;
            }
        } catch (Exception ignored) {
            // an identity this build cannot compare is not one it can call published
        }
        return false;
    }

    /**
     * The key the given session proved, or "" when this process has not seen that session proved. The action gate asks
     * this: a session that never proved anything may carry a token, but it may not launch anything.
     */
    public static String provenFingerprint(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) return "";
        String f = PROVEN.get(sessionToken);
        return f == null ? "" : f;
    }

    /**
     * Records a proof. Package-private on purpose: the only thing that may record one is {@link #run}, which has done
     * the exchange. A public method here would be the bypass the action gate exists to close.
     */
    static void markProven(String sessionToken, String fingerprint) {
        if (sessionToken == null || sessionToken.isBlank()) return;
        if (fingerprint == null || !fingerprint.matches("[0-9a-f]{64}")) return;
        PROVEN.put(sessionToken, fingerprint);
    }

    /** The identity facts for one proved key, kept so the dialog and the pin row can name the requester. */
    private static final java.util.Map<String, boolean[]> IDENTITY = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(java.util.Map.Entry<String, boolean[]> eldest) {
                    return size() > 8;
                }
            });

    /** True when the key with this fingerprint was proved by a published RYXO build. */
    public static boolean identityTrusted(String fingerprint) {
        boolean[] facts = fingerprint == null ? null : IDENTITY.get(fingerprint);
        return facts != null && facts[0];
    }

    /** True when this desktop had never seen that key before the pairing that proved it. */
    public static boolean wasPinnedOnFirstContact(String fingerprint) {
        boolean[] facts = fingerprint == null ? null : IDENTITY.get(fingerprint);
        return facts != null && facts[1];
    }

    /** Forgets one session's proof, so closing a pairing closes what it was allowed to do. */
    public static void forget(String sessionToken) {
        if (sessionToken != null) PROVEN.remove(sessionToken);
    }

    /**
     * The desktop's own identity for the accept half, for the edition that is actually running.
     *
     * <p>It used to be hardcoded to Infinity and to read {@code build-record.json} from the working directory, so a
     * normal install, started from anywhere else, sent no identity at all and the exchange ended in a refusal nobody
     * could fix. The places are the same ones the page uses: the working folder, this app's settings folder, and beside
     * the jar.
     */
    static BuildRecord ownRecord(String edition) {
        java.nio.file.Path jarDir = null;
        try {
            java.net.URL loc = PeerHandshake.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc != null) {
                java.nio.file.Path p = java.nio.file.Paths.get(loc.toURI());
                jarDir = Files.isDirectory(p) ? p : p.getParent();
            }
        } catch (Exception ignored) {
            // no code source: the other places are still tried
        }
        return BuildRecord.forEdition(edition,
                java.nio.file.Paths.get("build-record.json"),
                com.dsx.core.AppPaths.root().resolve("build-record.json"),
                jarDir == null ? null : jarDir.resolve("build-record.json"),
                jarDir == null || jarDir.getParent() == null ? null : jarDir.getParent().resolve("build-record.json"));
    }

    private static boolean accept(int port, String sessionToken, String edition) {
        try {
            BuildRecord mine = ownRecord(edition);
            String recordJson = mine == null ? "" : mine.toSend();
            String body = "{\"protocol\":" + AiLink.quote(PROTOCOL) + ",\"product_id\":\"ryxo-desktop\""
                    + ",\"version\":" + AiLink.quote(com.dsx.ui.DsxApp.version())
                    + ",\"edition\":" + AiLink.quote(edition)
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

    /**
     * Where the pinned key lives: this app's own settings folder, owner-only.
     *
     * <p>It used to sit in the shared folder every peer app writes to. That folder is still the same user, so this does
     * not stop a process running as that user; what it does is keep the value this desktop checks against out of the
     * folder the peer apps are invited to write.
     */
    public static Path pinFile() {
        return com.dsx.core.AppPaths.root().resolve("link").resolve("ai-peer-key");
    }

    /**
     * Forgets the pinned key, so the next pairing pins the key it finds.
     *
     * <p>Without this, a reinstalled AI app with a new key, or one wrong pin, refused every later pairing with no way
     * out inside the app.
     */
    public static boolean clearPin() {
        try {
            boolean gone = Files.deleteIfExists(pinFile());
            PROVEN.clear();
            return gone;
        } catch (Exception e) {
            return false;
        }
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
