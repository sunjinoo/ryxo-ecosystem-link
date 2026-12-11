package com.dsx.tools;

import com.dsx.integration.BuildIdentity;
import com.dsx.integration.BuildRecord;
import com.dsx.pkg.PublisherKeys;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The startup line has to read differently for each way a build record can be wrong, or it proves nothing.
 *
 * <p>The installer states the record's outcome on the machine; the application said nothing at all in a normal launch,
 * because it only read the record when the Integration Manager page asked or a pairing ran. One line at startup fixes
 * that, and the acceptance run puts five cases in front of it: as shipped, record deleted, jar_sha256 changed,
 * one character of the signature changed, and a Lite record in a Max install. This test builds those records here -
 * signed with a key generated for this run, never a publisher key, and added to the trusted set through the test-only
 * property, so no release fixture is in the tree - and requires a different, readable line for each.
 *
 * <p>Every fact is on the line rather than only the first one that failed, which is what makes case 3 possible at all:
 * editing jar_sha256 breaks the signature, so a line that stopped at "signature failed" could not also say which jar
 * the record names. Here it says both, and the case that is only a broken signature reads differently from the case
 * that is a broken signature and a different jar.
 */
public final class BuildIdentityLineTest {

    private static int failures = 0;

    private static void check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what + (ok || detail == null ? "" : "  [" + detail + "]"));
        if (!ok) failures++;
    }

    private static final String JAR = "a".repeat(64);
    private static final String OTHER_JAR = "b".repeat(64);

    public static void main(String[] args) throws Exception {
        Path work = Files.createTempDirectory("ryxo-build-identity");
        KeyPair keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        KeyPair stranger = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();

        // The publisher keys plus this run's key: the extra file is honoured only in a test build, which is what this is.
        Path trusted = work.resolve("keys.txt");
        Files.writeString(trusted, Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()) + "\n");
        System.setProperty("dsx.trustedKeysFile", trusted.toString());
        PublisherKeys.reload();

        String good = record(keys, "max", "2.0.0", JAR);
        Path shipped = work.resolve("shipped.json");
        Files.writeString(shipped, good);

        Path changedJar = work.resolve("changed-jar.json");
        Files.writeString(changedJar, record(keys, "max", "2.0.0", OTHER_JAR));

        // one character of the signature changed, and nothing else
        Path brokenSignature = work.resolve("broken-signature.json");
        String sig = between(good, "\"signature\":\"", "\"");
        String flipped = (sig.charAt(0) == 'A' ? 'B' : 'A') + sig.substring(1);
        Files.writeString(brokenSignature, good.replace(sig, flipped));

        Path otherEdition = work.resolve("other-edition.json");
        Files.writeString(otherEdition, record(keys, "lite", "2.0.0", JAR));

        Path strangerRecord = work.resolve("stranger.json");
        Files.writeString(strangerRecord, record(stranger, "max", "2.0.0", JAR));

        Path empty = Files.createTempDirectory("ryxo-no-record");

        String absent = BuildIdentity.line(BuildIdentity.gather(new Path[]{empty.resolve("build-record.json")},
                "max", JAR));
        String accepted = BuildIdentity.line(BuildIdentity.gather(new Path[]{shipped}, "max", JAR));
        String jarChanged = BuildIdentity.line(BuildIdentity.gather(new Path[]{changedJar}, "max", JAR));
        String signatureBroken = BuildIdentity.line(BuildIdentity.gather(new Path[]{brokenSignature}, "max", JAR));
        String editionWrong = BuildIdentity.line(BuildIdentity.gather(new Path[]{otherEdition}, "max", JAR));
        String untrusted = BuildIdentity.line(BuildIdentity.gather(new Path[]{strangerRecord}, "max", JAR));
        // the acceptance run's case 3 as a person would actually produce it: the file edited, not re-signed
        Path edited = work.resolve("edited.json");
        Files.writeString(edited, good.replace(JAR, OTHER_JAR));
        String editedJar = BuildIdentity.line(BuildIdentity.gather(new Path[]{edited}, "max", JAR));

        for (String[] each : new String[][]{
                {"as shipped", accepted}, {"record deleted", absent}, {"jar changed and re-signed", jarChanged},
                {"signature broken", signatureBroken}, {"lite record in a max install", editionWrong},
                {"key not published", untrusted}, {"jar edited without re-signing", editedJar}}) {
            System.out.println("  " + each[0] + ": " + each[1]);
        }

        // 1. as shipped: accepted, with the values it read
        check("case 1 says the record was accepted", accepted.contains("outcome=[accepted]"), accepted);
        check("case 1 says the signature verified", accepted.contains("signature=[verified]"), accepted);
        check("case 1 says the key is trusted", accepted.contains("trusted=[true]"), accepted);
        check("case 1 names the edition the record carries", accepted.contains("edition=[max]"), accepted);
        check("case 1 names the version", accepted.contains("version=[2.0.0]"), accepted);
        check("case 1 names the source commit", accepted.contains("commit=[f91ee7a"), accepted);
        check("case 1 names the jar the record claims and the jar on the disk",
                accepted.contains("record_jar=[" + JAR + "]") && accepted.contains("disk_jar=[" + JAR + "]"),
                accepted);

        // 2. record deleted
        check("case 2 says the record is not there", absent.contains("present=false"), absent);
        check("case 2 names the places it looked",
                absent.contains("searched=[") && absent.contains("build-record.json"), absent);
        check("case 2 says what that means", absent.contains("no build record was found"), absent);
        check("case 2 is a refusal", absent.contains("outcome=[refused]"), absent);

        // 3. jar_sha256 changed
        check("case 3 names the jar the record claims", jarChanged.contains("record_jar=[" + OTHER_JAR + "]"),
                jarChanged);
        check("case 3 names the jar on the disk", jarChanged.contains("disk_jar=[" + JAR + "]"), jarChanged);
        check("case 3 says the two are different", jarChanged.contains("the record names jar"), jarChanged);
        check("case 3 is a refusal", jarChanged.contains("outcome=[refused]"), jarChanged);

        // 4. one character of the signature changed
        check("case 4 says the signature did not verify", signatureBroken.contains("signature=[failed]"),
                signatureBroken);
        check("case 4 gives the reason", signatureBroken.contains("the signature did not verify"), signatureBroken);
        check("case 4 names the jar the record claims, so a broken signature is not a blank line",
                signatureBroken.contains("record_jar=[" + JAR + "]"), signatureBroken);
        check("case 4 does not blame the jar, because the jar is right",
                !signatureBroken.contains("the record names jar"), signatureBroken);
        check("case 4 does not blame the key, because the key is published",
                signatureBroken.contains("trusted=[true]")
                        && !signatureBroken.contains("does not publish"), signatureBroken);
        check("case 4 names the edition and version the record claims",
                signatureBroken.contains("edition=[max]") && signatureBroken.contains("version=[2.0.0]"),
                signatureBroken);

        // 5. a Lite record in a Max install
        check("case 5 names the edition the record carries", editionWrong.contains("edition=[lite]"), editionWrong);
        check("case 5 names the edition that is running", editionWrong.contains("running_edition=[max]"),
                editionWrong);
        check("case 5 says both in the reason", editionWrong.contains("the record is for lite, and this is max"),
                editionWrong);

        // the extra readings: an unpublished key, and the edited-but-not-resigned shape
        check("an unpublished key is refused and named", untrusted.contains("trusted=[false]")
                && untrusted.contains("does not publish"), untrusted);
        check("an edited jar without re-signing says both things: the signature failed and the jar differs",
                editedJar.contains("signature=[failed]") && editedJar.contains("record_jar=[" + OTHER_JAR + "]")
                        && editedJar.contains("disk_jar=[" + JAR + "]"), editedJar);

        // A corrupt record beside the jar must not hide a good one in the app's folder: the pairing path scans past it,
        // so the line has to describe the record the app actually sends and name the one it passed over.
        Path beside = work.resolve("beside").resolve("build-record.json");
        Files.createDirectories(beside.getParent());
        Files.writeString(beside, "{ this is not a record");
        Path appFolder = work.resolve("app-folder").resolve("build-record.json");
        Files.createDirectories(appFolder.getParent());
        Files.writeString(appFolder, good);
        String twoPlaces = BuildIdentity.line(BuildIdentity.gather(new Path[]{beside, appFolder}, "max", JAR));
        System.out.println("  corrupt beside, good in the app folder: " + twoPlaces);
        check("a corrupt record beside the jar does not hide a good one in the app folder",
                twoPlaces.contains("outcome=[accepted]") && twoPlaces.contains("path=[" + appFolder + "]"),
                twoPlaces);
        check("and the line names the record it passed over, with its reason",
                twoPlaces.contains("rejected=[") && twoPlaces.contains(beside.toString()), twoPlaces);

        // The comparison against the running jar must not drop out silently: no jar read, no "accepted".
        String noJar = BuildIdentity.line(BuildIdentity.gather(new Path[]{shipped}, "max", ""));
        System.out.println("  running jar unreadable: " + noJar);
        check("an unreadable running jar is never accepted", !noJar.contains("outcome=[accepted]"), noJar);
        check("and the line says the comparison did not run",
                noJar.contains("could not be read, so the record was not compared"), noJar);
        check("a refusal names the places it searched",
                signatureBroken.contains("searched=[/") && absent.contains("searched=[/"), signatureBroken);
        check("and says whether this is the record the app would send",
                accepted.contains("would_send=[yes]") && signatureBroken.contains("would_send=[no]"), accepted);

        // A file that cannot be read is not a signature that failed: a lock, a permission or a replaced file sends the
        // reader to the wrong fault if the line says "the signature did not verify".
        Path locked = work.resolve("locked.json");
        Files.writeString(locked, good);
        Set<java.nio.file.attribute.PosixFilePermission> none = java.util.EnumSet.noneOf(
                java.nio.file.attribute.PosixFilePermission.class);
        Files.setPosixFilePermissions(locked, none);
        String cannotRead;
        try {
            cannotRead = BuildIdentity.line(BuildIdentity.gather(new Path[]{locked}, "max", JAR));
        } finally {
            Files.setPosixFilePermissions(locked, java.util.EnumSet.of(
                    java.nio.file.attribute.PosixFilePermission.OWNER_READ,
                    java.nio.file.attribute.PosixFilePermission.OWNER_WRITE));
        }
        System.out.println("  record file cannot be read: " + cannotRead);
        check("an unreadable record says the file could not be read",
                cannotRead.contains("the file could not be read"), cannotRead);
        check("and does not blame the signature for it",
                !cannotRead.contains("the signature did not verify"), cannotRead);
        check("and the signature field says it was not read, not that it failed",
                cannotRead.contains("signature=[not read]") && !cannotRead.contains("signature=[failed]"), cannotRead);
        check("and does not complain about a jar field it never got to",
                !cannotRead.contains("the record names jar"), cannotRead);

        // A correctly signed record that names another product is not this application's identity.
        Path foreignProduct = work.resolve("foreign-product.json");
        Files.writeString(foreignProduct, record(keys, "max", "2.0.0", JAR, "OtherApp"));
        String otherProduct = BuildIdentity.line(BuildIdentity.gather(new Path[]{foreignProduct}, "max", JAR));
        System.out.println("  a record for another product: " + otherProduct);
        check("a signed record for another product is refused",
                otherProduct.contains("outcome=[refused]"), otherProduct);
        check("and says whose record it is",
                otherProduct.contains("the record is for OtherApp, not RYXO Desktop"), otherProduct);
        check("and is not the record the app would send", otherProduct.contains("would_send=[no]"), otherProduct);

        // and the whole point: the readings are not the same line
        Set<String> distinct = new LinkedHashSet<>(List.of(absent, accepted, jarChanged, signatureBroken,
                editionWrong, untrusted, editedJar, cannotRead, otherProduct));
        check("nine states give nine different lines", distinct.size() == 9,
                distinct.size() + " distinct lines");
        boolean singleLine = true;
        for (String s : distinct) if (s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) singleLine = false;
        check("each reading is one line, so a log reader sees it whole", singleLine, "a reading has a newline in it");
        // A reason that names nothing is worse than no line: it reads as a mismatch and says which value is wrong by
        // saying nothing at all. Every reading has to name a value wherever it makes a claim.
        boolean namesEveryValue = true;
        for (String s0 : distinct) {
            if (s0.contains("for , and this is") || s0.contains("names jar  and") || s0.contains("verify: ]")) {
                namesEveryValue = false;
            }
        }
        check("no reading states a mismatch without naming both values", namesEveryValue, "a reason names nothing");
        check("every reading is on the same prefix, so it can be found without guessing",
                absent.startsWith("build record: ") && accepted.startsWith("build record: ")
                        && editionWrong.startsWith("build record: "), absent.substring(0, 20));

        System.clearProperty("dsx.trustedKeysFile");
        PublisherKeys.reload();

        System.out.println();
        if (failures > 0) {
            System.out.println("BUILD IDENTITY LINE: " + failures + " check(s) failed");
            System.exit(1);
        }
        System.out.println("BUILD IDENTITY LINE: each way a record can be wrong reads differently, and the shipped one reads as accepted");
    }

    private static String between(String text, String open, String close) {
        int at = text.indexOf(open);
        if (at < 0) throw new IllegalStateException("no " + open + " in " + text);
        int start = at + open.length();
        return text.substring(start, text.indexOf(close, start));
    }

    /** A record signed the way the writer signs one, with a key generated for this run. */
    private static String record(KeyPair keys, String edition, String version, String jarSha) throws Exception {
        return record(keys, edition, version, jarSha, "RYXO Desktop");
    }

    /** The same, for a product that is not this one: the signature is good, the identity is somebody else's. */
    private static String record(KeyPair keys, String edition, String version, String jarSha, String product)
            throws Exception {
        String commit = "f91ee7a4c1d2b3e4f5061728394a5b6c7d8e9f01";
        String body = BuildRecord.signedBody(product, edition, version, commit, jarSha);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(keys.getPrivate());
        signer.update(body.getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getEncoder().encodeToString(signer.sign());
        return "{\"product\":\"" + product + "\",\"edition\":\"" + edition + "\",\"version\":\"" + version
                + "\",\"source_commit\":\"" + commit + "\",\"jar_sha256\":\"" + jarSha
                + "\",\"publicKey\":\"" + Base64.getEncoder().encodeToString(keys.getPublic().getEncoded())
                + "\",\"signature\":\"" + signature + "\"}";
    }
}
