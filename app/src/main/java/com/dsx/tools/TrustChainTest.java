package com.dsx.tools;

import com.dsx.integration.BuildRecord;
import com.dsx.pkg.PublisherKeys;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The end-to-end trust chain, each half measured on its own: a record signed with an Ed25519 key verifies here, and
 * the key this build publishes is one it trusts. Both halves are needed for the accept half to pass in a shipped
 * package, and either one alone was enough to refuse every real pairing.
 */
public final class TrustChainTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        // 1. a record signed with an Ed25519 key, carrying the bare SubjectPublicKeyInfo the publisher keys use
        KeyPairGenerator g = KeyPairGenerator.getInstance("Ed25519");
        KeyPair pair = g.generateKeyPair();
        String body = BuildRecord.signedBody("RYXO", "Infinity", "70.0.0", "f91ee7a4c1d2b3e4f5061728394a5b6c7d8e9f01", "0123456789abcdef");
        Signature s = Signature.getInstance("Ed25519");
        s.initSign(pair.getPrivate());
        s.update(body.getBytes(StandardCharsets.UTF_8));
        String sig = Base64.getEncoder().encodeToString(s.sign());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("product", "RYXO");
        m.put("edition", "Infinity");
        m.put("version", "70.0.0");
        m.put("source_commit", "f91ee7a4c1d2b3e4f5061728394a5b6c7d8e9f01");
        m.put("jar_sha256", "0123456789abcdef");
        m.put("publicKey", Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
        m.put("signature", sig);
        String json = toJson(m);

        BuildRecord r = BuildRecord.of(json);
        check("a record signed with an Ed25519 key verifies here", r.verified);
        check("the algorithm follows the key, not a constant",
                "Ed25519".equals(BuildRecord.signatureAlgorithm(pair.getPublic())));
        check("a record signed with another key's signature does not verify",
                !BuildRecord.of(json.replace(sig.substring(0, 8), flip(sig.substring(0, 8)))).verified);

        // 2. the trust half: the key this build publishes is trusted, a key it does not publish is not
        check("this build publishes a key to trust", !PublisherKeys.trusted().isEmpty());
        check("the published key is trusted by its encoded bytes",
                PublisherKeys.trustsKey(PublisherKeys.trusted().get(0).getEncoded()));
        check("a key this build does not publish is not trusted",
                !PublisherKeys.trustsKey(pair.getPublic().getEncoded()));

        // 3. and the two halves joined: the record above verifies but its key is not published, so it is not trusted
        java.lang.reflect.Method pubTrusted = com.dsx.integration.PeerHandshake.class
                .getDeclaredMethod("publisherTrusted", Map.class);
        pubTrusted.setAccessible(true);
        check("a verified record from an unpublished key is not publisher-trusted",
                !((Boolean) pubTrusted.invoke(null, m)));

        // 4. an unknown field is ignored, not fatal: the algorithm is derived from the key, never read from the record
        String withAlgorithm = json.replace("{\"product\"", "{\"algorithm\":\"rsa-sha256\",\"product\"");
        BuildRecord extra = BuildRecord.of(withAlgorithm);
        check("a record carrying an algorithm field still verifies, as Ed25519",
                extra.verified && "Ed25519".equals(extra.signatureAlgorithm));

        // 5. an RSA key is refused by name, even with a correct RSA signature over the same body
        KeyPairGenerator rg = KeyPairGenerator.getInstance("RSA");
        rg.initialize(2048);
        KeyPair rsa = rg.generateKeyPair();
        Signature rs = Signature.getInstance("SHA256withRSA");
        rs.initSign(rsa.getPrivate());
        rs.update(body.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> rm = new LinkedHashMap<>(m);
        rm.put("publicKey", Base64.getEncoder().encodeToString(rsa.getPublic().getEncoded()));
        rm.put("signature", Base64.getEncoder().encodeToString(rs.sign()));
        BuildRecord refused = BuildRecord.of(toJson(rm));
        System.out.println("      refusal was: " + refused.problem);
        check("an RSA record with a correct signature is refused", !refused.verified);
        check("the refusal names Ed25519", refused.problem.toLowerCase().contains("ed25519"));

        // 6. the reader is as strict as the writer: a short source_commit is a broken record, not provenance
        Map<String, Object> shortCommit = new LinkedHashMap<>(m);
        shortCommit.put("source_commit", "f91ee7a");
        BuildRecord loose = BuildRecord.of(toJson(shortCommit));
        check("a record with a 7-hex source_commit is refused", !loose.verified);

        // 7. a record whose publicKey is a certificate, not a bare key: publicKeyOf takes the key out of it
        java.nio.file.Path certRecord = java.nio.file.Path.of("tools/fixtures/infinity-test-record-cert.json");
        if (java.nio.file.Files.isRegularFile(certRecord)) {
            String certJson = java.nio.file.Files.readString(certRecord).trim();
            BuildRecord withCert = BuildRecord.of(certJson);
            byte[] certDer = Base64.getDecoder().decode(
                    com.dsx.core.Json.str(com.dsx.core.Json.parseObject(certJson), "publicKey", ""));
            check("a record carrying a certificate verifies", withCert.verified);
            check("its fingerprint is the certificate's own DER", withCert.fingerprintSha256.equals(BuildRecord.sha256(certDer)));
            check("and a certificate this build does not publish is not trusted",
                    !PublisherKeys.trustsKey(BuildRecord.publicKeyOf(certDer).getEncoded()));
        } else {
            check("the certificate fixture is in the tree", false);
        }

        System.out.println(failures == 0 ? "TRUST CHAIN: all checks passed"
                : "TRUST CHAIN: " + failures + " check(s) failed");
        if (failures != 0) System.exit(1);
    }

    private static String flip(String hex) {
        return ("0".equals(hex.substring(0, 1)) ? "1" : "0") + hex.substring(1);
    }

    private static String toJson(Map<String, Object> m) {
        StringBuilder b = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> e : m.entrySet()) {
            if (!first) b.append(',');
            first = false;
            b.append('"').append(e.getKey()).append("\":\"").append(e.getValue()).append('"');
        }
        return b.append('}').toString();
    }
}
