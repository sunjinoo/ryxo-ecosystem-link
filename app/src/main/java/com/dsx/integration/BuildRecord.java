package com.dsx.integration;

import com.dsx.core.Json;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Map;

/**
 * The signed build record: proof of which build of this desktop is asking, made checkable without a certificate
 * authority.
 *
 * <p>It is one line of JSON over exactly five fields - product, edition, version, source_commit, jar_sha256 - signed
 * SHA256withRSA, carrying the public certificate and the signature. The AI side checks the signature against the key
 * inside the record and then compares that key's SHA-256 fingerprint with the one pinned in its own build. Nothing
 * here claims public trust: the trust is the pin, and a record whose key is not pinned is worth no more than an
 * unsigned one.
 *
 * <p>A record is only ever sent when it verifies here first and names the edition that is actually running. A record
 * for another edition, or one whose signature does not check out, is treated as no record at all rather than being
 * passed on to be refused on the other side.
 */
public final class BuildRecord {

    public final String json;
    public final String product;
    public final String edition;
    public final String version;
    public final String sourceCommit;
    public final String jarSha256;
    public final String fingerprintSha256;
    public final boolean verified;
    public final String problem;
    public final String signatureAlgorithm;

    private BuildRecord(String json, String product, String edition, String version, String sourceCommit,
                        String jarSha256, String fingerprintSha256, boolean verified, String problem) {
        this(json, product, edition, version, sourceCommit, jarSha256, fingerprintSha256, verified, problem, "");
    }

    private BuildRecord(String json, String product, String edition, String version, String sourceCommit,
                        String jarSha256, String fingerprintSha256, boolean verified, String problem,
                        String signatureAlgorithm) {
        this.json = json;
        this.product = product;
        this.edition = edition;
        this.version = version;
        this.sourceCommit = sourceCommit;
        this.jarSha256 = jarSha256;
        this.fingerprintSha256 = fingerprintSha256;
        this.verified = verified;
        this.problem = problem;
        this.signatureAlgorithm = signatureAlgorithm;
    }

    /** The bytes that were signed: the five fields, in this order, with no whitespace. */
    public static String signedBody(String product, String edition, String version, String commit, String jarSha) {
        return "{\"product\":" + Json.quote(product)
                + ",\"edition\":" + Json.quote(edition)
                + ",\"version\":" + Json.quote(version)
                + ",\"source_commit\":" + Json.quote(commit)
                + ",\"jar_sha256\":" + Json.quote(jarSha) + "}";
    }

    /** Reads a record and checks it against the key it carries. Never throws: a broken record comes back unverified. */
    public static BuildRecord of(String json) {
        if (json == null || json.isBlank()) return new BuildRecord("", "", "", "", "", "", "", false, "no record");
        try {
            Map<String, Object> m = Json.parseObject(json);
            String product = Json.str(m, "product", "");
            String edition = Json.str(m, "edition", "");
            String version = Json.str(m, "version", "");
            String commit = Json.str(m, "source_commit", "");
            String jarSha = Json.str(m, "jar_sha256", "");
            String pub = Json.str(m, "publicKey", "");
            String sig = Json.str(m, "signature", "");
            if (product.isBlank() || edition.isBlank() || version.isBlank() || jarSha.isBlank()) {
                return new BuildRecord(json, product, edition, version, commit, jarSha, "", false, "record is missing a field");
            }
            // The writer refuses anything but the full sha; the reader is as strict, so a short or made-up commit is a
            // broken record here rather than a value that only looks like provenance.
            if (!commit.matches("[0-9a-f]{40}")) {
                return new BuildRecord(json, product, edition, version, commit, jarSha, "", false,
                        "the record's source_commit is not a full 40-hex sha: " + commit);
            }
            if (pub.isBlank() || sig.isBlank()) {
                return new BuildRecord(json, product, edition, version, commit, jarSha, "", false, "record is not signed");
            }
            byte[] der = Base64.getDecoder().decode(pub);
            byte[] signature = Base64.getDecoder().decode(sig);
            String fingerprint = sha256(der);
            PublicKey key;
            try {
                key = publicKeyOf(der);
            } catch (Exception notAKey) {
                return new BuildRecord(json, product, edition, version, commit, jarSha, fingerprint, false,
                        "the record's key is not an Ed25519 public key this build can read: " + notAKey.getMessage(), "");
            }
            // The algorithm follows the key, and only one algorithm is accepted. A record signed by the Ed25519
            // publisher key used to be checked with SHA256withRSA, which no Ed25519 key can satisfy, so every record a
            // build could actually sign came back unverified. RSA is a documented fallback in the design, not a live
            // path: a record carrying an RSA key is refused by name rather than verified with the other algorithm.
            String algorithm = signatureAlgorithm(key);
            if (algorithm.isEmpty()) {
                // RSA is a documented fallback in the design, not a live path. A record that carries an RSA key is
                // refused by name rather than verified with the other algorithm, whatever else it says correctly.
                return new BuildRecord(json, product, edition, version, commit, jarSha, fingerprint, false,
                        "the record's key is " + key.getAlgorithm() + ", and only an Ed25519 key is accepted", "");
            }
            Signature v = Signature.getInstance(algorithm);
            v.initVerify(key);
            v.update(signedBody(product, edition, version, commit, jarSha).getBytes(StandardCharsets.UTF_8));
            boolean ok = v.verify(signature);
            return new BuildRecord(json, product, edition, version, commit, jarSha, fingerprint, ok,
                    ok ? "" : "the signature does not match the fields", algorithm);
        } catch (Exception e) {
            return new BuildRecord(json, "", "", "", "", "", "", false, "record could not be read: " + e.getMessage());
        }
    }

    /**
     * The key a record carries: a certificate, or a bare SubjectPublicKeyInfo of the kind the packaged publisher keys
     * are. Both name one key; the fingerprint is over whichever bytes the record carried.
     */
    public static PublicKey publicKeyOf(byte[] der) throws Exception {
        try {
            return ((X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(der))).getPublicKey();
        } catch (Exception notACertificate) {
            return com.dsx.pkg.RyxoPackage.publicKey(der);
        }
    }

    /** The signature algorithm this key uses. An Ed25519 key cannot be checked with SHA256withRSA, and vice versa. */
    public static String signatureAlgorithm(PublicKey key) {
        String name = key.getAlgorithm();
        if ("Ed25519".equalsIgnoreCase(name) || "EdDSA".equalsIgnoreCase(name)) return "Ed25519";
        return "";
    }

    /** The product a record must name to be this application's. */
    public static final String PRODUCT = "RYXO Desktop";

    /**
     * The record that may be sent for this running edition, or null when there is nothing honest to send.
     *
     * <p>A record that may not be sent is a problem to report, not the end of the search: this used to return the first
     * candidate that parsed, so a stale, other-edition or unverified file in one place hid a good record in the next
     * and turned the trust chain off for that launch. Every candidate is tried, the first one that verifies for this
     * edition is the answer, and the first problem is returned only when nothing verifies.
     */
    public static BuildRecord forEdition(String runningEdition, Path... candidates) {
        BuildRecord problem = null;
        for (Path p : candidates) {
            if (p == null) continue;
            try {
                if (!Files.isRegularFile(p)) continue;
                BuildRecord r = of(Files.readString(p, StandardCharsets.UTF_8).trim());
                if (!r.verified) {
                    if (problem == null) problem = r;           // reported, never sent
                    continue;
                }
                // A record that verifies is not yet this application's record: the product is the one field that says
                // whose identity it is, and without this a correctly signed record for another product would be sent.
                if (!r.product.isBlank() && !PRODUCT.equalsIgnoreCase(r.product)) {
                    if (problem == null) {
                        problem = new BuildRecord(r.json, r.product, r.edition, r.version, r.sourceCommit,
                                r.jarSha256, r.fingerprintSha256, false,
                                "the record is for " + r.product + ", not " + PRODUCT);
                    }
                    continue;
                }
                if (!r.edition.equalsIgnoreCase(runningEdition)) {
                    if (problem == null) {
                        problem = new BuildRecord(r.json, r.product, r.edition, r.version, r.sourceCommit,
                                r.jarSha256, r.fingerprintSha256, false,
                                "the record is for " + r.edition + ", and this is " + runningEdition);
                    }
                    continue;
                }
                return r;
            } catch (Exception ignored) {
                // try the next place
            }
        }
        return problem;
    }

    /**
     * The places a record is read from, in the one order that decides what this build may claim about itself.
     *
     * <p>Beside the jar first, this app's own settings folder second, and the working directory last and only when a
     * test build was told to look there. It used to be the other way round in three separate copies of the list, so a
     * build-record.json in whatever folder a process happened to start from outranked the one shipped with the build,
     * and a stale, other-edition or corrupt-but-parseable file there was enough to turn the trust chain off.
     */
    public static Path[] defaultCandidates() {
        java.util.List<Path> out = new java.util.ArrayList<>();
        Path jarDir = ownJarDir();
        if (jarDir != null) {
            out.add(jarDir.resolve("build-record.json"));
            if (jarDir.getParent() != null) out.add(jarDir.getParent().resolve("build-record.json"));
        }
        // rootPath, not root: looking for a record must not create a data folder as a side effect
        out.add(com.dsx.core.AppPaths.rootPath().resolve("build-record.json"));
        String cwdAllowed = com.dsx.core.BuildFlags.testProperty("dsx.recordCwd", "");
        if ("1".equals(cwdAllowed.trim())) {
            Path cwd = Path.of("").toAbsolutePath();
            out.add(cwd.resolve("build-record.json"));
            out.add(cwd.resolve("lib").resolve("build-record.json"));
        }
        return out.toArray(new Path[0]);
    }

    /** The folder the running class came from: the jar's own folder, or the class tree's when run from classes. */
    public static Path ownJarDir() {
        try {
            java.net.URL loc = BuildRecord.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc == null) return null;
            Path p = Path.of(loc.toURI());
            return Files.isDirectory(p) ? p : p.getParent();
        } catch (Exception noCodeSource) {
            return null;
        }
    }

    /** The record JSON to send, or null when nothing may be sent. */
    public String toSend() {
        return verified ? json : null;
    }

    public static String sha256(byte[] bytes) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder b = new StringBuilder();
        for (byte x : d) b.append(String.format("%02x", x));
        return b.toString();
    }
}
