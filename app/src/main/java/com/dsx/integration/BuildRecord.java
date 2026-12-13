package com.dsx.integration;

import com.dsx.core.Json;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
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

    private BuildRecord(String json, String product, String edition, String version, String sourceCommit,
                        String jarSha256, String fingerprintSha256, boolean verified, String problem) {
        this.json = json;
        this.product = product;
        this.edition = edition;
        this.version = version;
        this.sourceCommit = sourceCommit;
        this.jarSha256 = jarSha256;
        this.fingerprintSha256 = fingerprintSha256;
        this.verified = verified;
        this.problem = problem;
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
            if (pub.isBlank() || sig.isBlank()) {
                return new BuildRecord(json, product, edition, version, commit, jarSha, "", false, "record is not signed");
            }
            byte[] der = Base64.getDecoder().decode(pub);
            byte[] signature = Base64.getDecoder().decode(sig);
            String fingerprint = sha256(der);
            X509Certificate cert = (X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(der));
            PublicKey key = cert.getPublicKey();
            Signature v = Signature.getInstance("SHA256withRSA");
            v.initVerify(key);
            v.update(signedBody(product, edition, version, commit, jarSha).getBytes(StandardCharsets.UTF_8));
            boolean ok = v.verify(signature);
            return new BuildRecord(json, product, edition, version, commit, jarSha, fingerprint, ok,
                    ok ? "" : "the signature does not match the fields");
        } catch (Exception e) {
            return new BuildRecord(json, "", "", "", "", "", "", false, "record could not be read: " + e.getMessage());
        }
    }

    /** The record that may be sent for this running edition, or null when there is nothing honest to send. */
    public static BuildRecord forEdition(String runningEdition, Path... candidates) {
        for (Path p : candidates) {
            if (p == null) continue;
            try {
                if (!Files.isRegularFile(p)) continue;
                BuildRecord r = of(Files.readString(p, StandardCharsets.UTF_8).trim());
                if (!r.verified) return r;                     // reported, never sent
                if (!r.edition.equalsIgnoreCase(runningEdition)) {
                    return new BuildRecord(r.json, r.product, r.edition, r.version, r.sourceCommit, r.jarSha256,
                            r.fingerprintSha256, false,
                            "the record is for " + r.edition + ", and this is " + runningEdition);
                }
                return r;
            } catch (Exception ignored) {
                // try the next place
            }
        }
        return null;
    }

    /**
     * The record that may be sent for the edition that is running, looked for beside the jar this class came from and
     * in the working folder. This is the one place that knows where a record lives, so the pages that send one cannot
     * drift apart: the Integration Manager and the assistant both ask here.
     */
    public static BuildRecord besideJar(String runningEdition) {
        Path jarDir = null;
        try {
            java.net.URL loc = BuildRecord.class.getProtectionDomain().getCodeSource().getLocation();
            if (loc != null) {
                Path p = Paths.get(loc.toURI());
                jarDir = Files.isDirectory(p) ? p : p.getParent();
            }
        } catch (Exception ignored) {
            // no code source: the working folder is still tried
        }
        return forEdition(runningEdition,
                Paths.get("build-record.json"),
                jarDir == null ? null : jarDir.resolve("build-record.json"),
                jarDir == null || jarDir.getParent() == null ? null : jarDir.getParent().resolve("build-record.json"));
    }

    /** The record JSON to send, or null when nothing may be sent. */
    public String toSend() {
        return verified ? json : null;
    }

    static String sha256(byte[] bytes) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder b = new StringBuilder();
        for (byte x : d) b.append(String.format("%02x", x));
        return b.toString();
    }
}
