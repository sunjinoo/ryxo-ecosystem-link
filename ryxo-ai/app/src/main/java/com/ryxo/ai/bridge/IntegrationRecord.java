package com.ryxo.ai.bridge;

import com.ryxo.ai.core.Json;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * The Desktop's signed build record, checked against the keys this AI build was built to expect
 * (docs/integration-contract.md, section 6a).
 *
 * <p>What a pass proves: the record was signed by the holder of a key this build carries a fingerprint for. What it
 * does not prove: that the Desktop binary on this machine is that build. It stops a program announcing itself as
 * Desktop Infinity; it is not a boundary against the machine's own user, and it is not meant to be one.
 */
public final class IntegrationRecord {

    public enum Verdict {
        MISSING("record-missing"),
        UNSIGNED("unsigned-record"),
        NO_PINNED_KEY("no-pinned-key"),
        FINGERPRINT_NOT_PINNED("fingerprint-not-pinned"),
        SIGNATURE_INVALID("signature-invalid"),
        INCOMPLETE("record-incomplete"),
        RECORD_MISMATCH("record-mismatch"),
        VERIFIED("both-infinity");

        public final String reason;

        Verdict(String reason) { this.reason = reason; }
    }

    private IntegrationRecord() { }

    /**
     * @param node            the record object the Desktop sent, or null
     * @param claimedProduct  the product the request claimed
     * @param claimedEdition  the edition the request claimed
     * @param pinnedKeys      lowercase hex SHA-256 fingerprints of DER public keys this build expects
     */
    public static Verdict verify(Object node, String claimedProduct, String claimedEdition, List<String> pinnedKeys) {
        if (!(node instanceof Map<?, ?> m)) return Verdict.MISSING;
        // The canonical contract (docs/integration-contract-2026-12-09.md) carries the five fields flat in the record,
        // with the signature over them; an earlier draft wrapped them in a "body" string. Both shapes are read, so a
        // Desktop built to either one can pair.
        if (!m.containsKey("body") && m.containsKey("version")) {
            return verifyFlat(m, claimedProduct, claimedEdition, pinnedKeys);
        }
        String body = Json.str(m.get("body"), "");
        // The field is documented as "key"; the desktop side sends "publicKey". Both name the same thing, and a pair
        // must not answer record-missing because the two sides used different words for it.
        String key = Json.str(m.get("key"), Json.str(m.get("publicKey"), ""));
        String signature = Json.str(m.get("signature"), "");
        if (body.isEmpty()) return Verdict.MISSING;
        // A record with fields but no signature is the honest state of a Desktop that has no key yet: name it, do not
        // call it missing.
        if (key.isEmpty() || signature.isEmpty()) return Verdict.UNSIGNED;
        if (pinnedKeys == null || pinnedKeys.isEmpty()) return Verdict.NO_PINNED_KEY;
        byte[] der;
        try {
            der = Base64.getDecoder().decode(key);
        } catch (IllegalArgumentException e) {
            return Verdict.FINGERPRINT_NOT_PINNED;
        }
        // The record may carry the public key on its own (SubjectPublicKeyInfo) or inside a certificate, which is how
        // a release key is usually published. Either way the fingerprint that must be pinned is the one of the bytes
        // the Desktop sent, and the key used to check the signature is the key those bytes carry.
        PublicKey carried = publicKeyOf(der);
        boolean pinned = pinnedKeys.contains(sha256Hex(der))
                || (carried != null && pinnedKeys.contains(sha256Hex(carried.getEncoded())));
        if (!pinned) return Verdict.FINGERPRINT_NOT_PINNED;
        try {
            PublicKey publicKey = carried != null ? carried
                    : KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(body.getBytes(StandardCharsets.UTF_8));
            if (!verifier.verify(Base64.getDecoder().decode(signature))) return Verdict.SIGNATURE_INVALID;
        } catch (Exception e) {
            return Verdict.SIGNATURE_INVALID;
        }
        Map<String, Object> parsed;
        try {
            parsed = Json.parseObject(body);
        } catch (Exception e) {
            return Verdict.INCOMPLETE;
        }
        if (parsed == null) return Verdict.INCOMPLETE;
        String product = Json.str(parsed.get("product"), "");
        String edition = Json.str(parsed.get("edition"), "");
        String version = Json.str(parsed.get("version"), "");
        String commit = Json.str(parsed.get("source_commit"), "");
        String jar = Json.str(parsed.get("jar_sha256"), "");
        if (version.isEmpty() || commit.isEmpty() || !jar.matches("(?i)[0-9a-f]{64}")) return Verdict.INCOMPLETE;
        if (!product.equals(claimedProduct) || !edition.equalsIgnoreCase(claimedEdition)) return Verdict.RECORD_MISMATCH;
        return Verdict.VERIFIED;
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /** The Desktop release key as the SHA-256 of the DER certificate, the whole certificate. */
    public static final String DESKTOP_KEY_DER_CERT = "f8491a6971740b0b42aae3a9ec76357ed8dc7b6e80b45db3f9876d88da2aaaf5";
    /** The same key as the SHA-256 of the SubjectPublicKeyInfo, the key bytes alone. */
    public static final String DESKTOP_KEY_SPKI = "e832d23316b03536d0b6bd69b6a95b57ad31edb2d1713435d6e814750bc83f3c";

    /** Which of the two pinned forms a fingerprint is, or null when it is neither. */
    public static String keyForm(String fingerprint) {
        if (fingerprint == null || fingerprint.isEmpty()) return null;
        String f = fingerprint.toLowerCase(java.util.Locale.ROOT);
        if (DESKTOP_KEY_DER_CERT.equals(f)) return "der-cert";
        if (DESKTOP_KEY_SPKI.equals(f)) return "spki";
        return null;
    }

    /** The pins file: one lowercase hex fingerprint per line, '#' starts a comment, blank lines ignored. */
    public static List<String> parsePins(String text) {
        List<String> out = new java.util.ArrayList<String>();
        for (String line : text.split("\\R")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            out.add(t.replace(":", "").toLowerCase(java.util.Locale.ROOT));
        }
        return out;
    }

    /**
     * The build the record names, for the audit line: {@code commit/jar12/version}. Empty unless the record carries
     * readable fields, so a line never claims a build it could not read.
     */
    public static String buildRef(Object node) {
        if (!(node instanceof Map<?, ?> m)) return "";
        try {
            // The canonical record carries its five fields flat; an earlier draft wrapped them in a body string. Read
            // whichever shape arrived, so the audit line names the build in both.
            Map<String, Object> parsed = m.containsKey("source_commit") ? cast(m)
                    : Json.parseObject(Json.str(m.get("body"), ""));
            if (parsed == null) return "";
            String commit = Json.str(parsed.get("source_commit"), "");
            String jar = Json.str(parsed.get("jar_sha256"), "");
            String version = Json.str(parsed.get("version"), "");
            if (commit.isEmpty() || jar.length() < 12) return "";
            return commit + "/" + jar.substring(0, 12) + "/" + version;
        } catch (Exception e) {
            return "";
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Map<?, ?> m) { return (Map<String, Object>) m; }

    /** The five fields the canonical contract names, in its order, as one line of JSON: what the signature covers. */
    private static String canonical(Map<?, ?> m) {
        return "{\"product\":\"" + Json.str(m.get("product"), "")
                + "\",\"edition\":\"" + Json.str(m.get("edition"), "")
                + "\",\"version\":\"" + Json.str(m.get("version"), "")
                + "\",\"source_commit\":\"" + Json.str(m.get("source_commit"), "")
                + "\",\"jar_sha256\":\"" + Json.str(m.get("jar_sha256"), "") + "\"}";
    }

    private static Verdict verifyFlat(Map<?, ?> m, String claimedProduct, String claimedEdition,
                                      List<String> pinnedKeys) {
        String product = Json.str(m.get("product"), "");
        String edition = Json.str(m.get("edition"), "");
        String version = Json.str(m.get("version"), "");
        String commit = Json.str(m.get("source_commit"), "");
        String jar = Json.str(m.get("jar_sha256"), "");
        String key = Json.str(m.get("publicKey"), Json.str(m.get("key"), ""));
        String signature = Json.str(m.get("signature"), "");
        if (key.isEmpty() || signature.isEmpty()) return Verdict.UNSIGNED;
        if (pinnedKeys == null || pinnedKeys.isEmpty()) return Verdict.NO_PINNED_KEY;
        byte[] der;
        try {
            der = Base64.getDecoder().decode(key);
        } catch (IllegalArgumentException e) {
            return Verdict.FINGERPRINT_NOT_PINNED;
        }
        PublicKey carried = publicKeyOf(der);
        boolean pinned = pinnedKeys.contains(sha256Hex(der))
                || (carried != null && pinnedKeys.contains(sha256Hex(carried.getEncoded())));
        if (!pinned) return Verdict.FINGERPRINT_NOT_PINNED;
        try {
            PublicKey publicKey = carried != null ? carried
                    : KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(canonical(m).getBytes(StandardCharsets.UTF_8));
            if (!verifier.verify(Base64.getDecoder().decode(signature))) return Verdict.SIGNATURE_INVALID;
        } catch (Exception e) {
            return Verdict.SIGNATURE_INVALID;
        }
        if (version.isEmpty() || commit.isEmpty() || !jar.matches("(?i)[0-9a-f]{64}")) return Verdict.INCOMPLETE;
        if (!product.equals(claimedProduct) || !edition.equalsIgnoreCase(claimedEdition)) return Verdict.RECORD_MISMATCH;
        return Verdict.VERIFIED;
    }

    /** The key the record carries: a bare public key, or the public key inside a certificate. Null if neither. */
    private static PublicKey publicKeyOf(byte[] der) {
        try {
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception ignored) { }
        try {
            java.security.cert.Certificate cert = java.security.cert.CertificateFactory
                    .getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(der));
            return cert.getPublicKey();
        } catch (Exception ignored) { }
        return null;
    }

    /** The pins this build carries: integration-pins.txt beside the jar, empty when there is none. */
    public static List<String> pinnedKeys(java.nio.file.Path installDir) {
        List<String> out = new java.util.ArrayList<String>();
        if (installDir != null) {
            java.nio.file.Path file = installDir.resolve("integration-pins.txt");
            if (java.nio.file.Files.isRegularFile(file)) {
                try {
                    out.addAll(parsePins(java.nio.file.Files.readString(file, StandardCharsets.UTF_8)));
                } catch (Exception e) {
                    // A pin file that cannot be read is no pin at all; the shipped pins below still stand.
                }
            }
        }
        // The pins this build carries. They ship inside the jar, so a build is never without the Desktop key it expects,
        // and an install-dir file can only add to them.
        java.io.InputStream shipped = IntegrationRecord.class.getResourceAsStream("/integration-pins.txt");
        if (shipped != null) {
            try (java.io.InputStream in = shipped) {
                out.addAll(parsePins(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            } catch (Exception e) {
                // Nothing to add.
            }
        }
        return out;
    }
}
