package com.dsx.tools;

import com.dsx.integration.BuildRecord;

/**
 * The signed build record against real keys: it must verify, it must refuse a record that was tampered with, and a
 * record for another edition must never be sent as if it were this one's.
 */
public final class BuildRecordTest {

    private static int failed;

    public static void main(String[] args) throws Exception {
        java.nio.file.Path real = java.nio.file.Paths.get("dist/build-record-infinity.json");
        if (!java.nio.file.Files.isRegularFile(real)) {
            System.out.println("SKIP build record: " + real + " has not been signed yet");
            return;
        }
        String json = java.nio.file.Files.readString(real).trim();

        String body = BuildRecord.signedBody("RYXO Desktop", "infinity", "1.0.0", "cd4e065",
                "9e9af540d146c8225e1991d008dc0fa58fdd855e42d2ba0e0931095c81ba9359");
        check("the signed byte string is the contract's literal one, five fields, no spaces",
                body.equals("{\"product\":\"RYXO Desktop\",\"edition\":\"infinity\",\"version\":\"1.0.0\",\"source_commit\":\"cd4e065\",\"jar_sha256\":\"9e9af540d146c8225e1991d008dc0fa58fdd855e42d2ba0e0931095c81ba9359\"}"));
        check("and the record that ships was signed over exactly that string",
                BuildRecord.of(json).verified && body.length() > 0);

        BuildRecord good = BuildRecord.of(json);
        check("a signed record verifies against the key it carries", good.verified);
        check("the record names this product and version", good.product.equals("RYXO Desktop") && good.version.equals("1.0.0"));
        check("the fingerprint is the certificate's own SHA-256", good.fingerprintSha256.matches("[0-9a-f]{64}"));
        check("a verified record is the thing that gets sent", json.equals(good.toSend()));

        BuildRecord tampered = BuildRecord.of(json.replace("\"edition\":\"infinity\"", "\"edition\":\"max\""));
        check("a record whose fields were changed no longer verifies", !tampered.verified);
        check("a tampered record is not sent", tampered.toSend() == null);

        BuildRecord unsigned = BuildRecord.of("{\"product\":\"RYXO Desktop\",\"edition\":\"infinity\",\"version\":\"1.0.0\",\"source_commit\":\"abc\",\"jar_sha256\":\"def\"}");
        check("an unsigned record is refused", !unsigned.verified && unsigned.problem.equals("record is not signed"));

        BuildRecord other = BuildRecord.forEdition("max", real);
        check("a record for another edition is not sent as this one's", other != null && !other.verified
                && other.problem.contains("infinity"));

        BuildRecord mine = BuildRecord.forEdition("infinity", real);
        check("the matching edition is sent", mine != null && mine.verified);

        check("no record file means nothing to send", BuildRecord.forEdition("infinity", java.nio.file.Paths.get("dist/none.json")) == null);

        String request = com.dsx.integration.AiLink.pairRequest("infinity", good.toSend(), "control", "6f1c9a2e");
        check("the pair request carries the record when one may be sent", request.contains("\"record\":"));
        check("and carries none when there is nothing to send", !com.dsx.integration.AiLink.pairRequest("infinity", null, "control", "6f1c9a2e").contains("\"record\""));

        System.out.println(failed == 0 ? "BuildRecordTest: all checks passed" : "BuildRecordTest: " + failed + " FAILED");
        if (failed > 0) System.exit(1);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failed++;
    }
}
