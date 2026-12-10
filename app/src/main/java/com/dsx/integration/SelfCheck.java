package com.dsx.integration;

import com.dsx.pkg.PublisherKeys;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The trust chain stated from outside the application, with no window and no properties.
 *
 * <p>Every line starts with {@code ryxo-check:} so a proof runner can read it without guessing. Exit 0 when the record
 * is present, verified and trusted; 1 when it is present and refused; 2 when there is no record at all.
 */
public final class SelfCheck {

    public static final int TRUSTED = 0;
    public static final int REFUSED = 1;
    public static final int MISSING = 2;

    private SelfCheck() {
    }

    /**
     * The places a record is read from, in the order the application tries them: the same list the page and the engine
     * use, so the checker cannot pass on a file the application would never read.
     */
    public static List<Path> candidates() {
        return new ArrayList<>(java.util.Arrays.asList(BuildRecord.defaultCandidates()));
    }

    /**
     * Whether the running jar is the one the record names. A blank expected hash is no evidence, not a match: a record
     * that names no jar cannot say this is that jar, and reading an empty field as agreement turned a record with
     * nothing to say into a pass.
     */
    static boolean engineMatches(String expected, String actual) {
        return expected != null && !expected.isBlank() && actual != null && actual.equalsIgnoreCase(expected);
    }

    /** The jar this class is running from, or null when it is not in one. */
    public static Path runningJar() {
        try {
            return Path.of(SelfCheck.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (Exception notAJar) {
            return null;
        }
    }

    public static int run(PrintStream out) {
        Path found = null;
        for (Path p : candidates()) {
            if (p != null && Files.isRegularFile(p)) {
                found = p;
                break;
            }
        }
        out.println("ryxo-check: record present " + (found != null));
        if (found == null) {
            for (Path p : candidates()) out.println("ryxo-check: record searched " + p);
            out.println("ryxo-check: refusal no build record was found, so this build cannot state its identity");
            return MISSING;
        }
        out.println("ryxo-check: record path " + found);
        BuildRecord r;
        try {
            out.println("ryxo-check: record sha256 " + BuildRecord.sha256(Files.readAllBytes(found)));
            r = BuildRecord.of(Files.readString(found));
        } catch (Exception e) {
            out.println("ryxo-check: refusal the record could not be read: " + e.getMessage());
            return REFUSED;
        }
        out.println("ryxo-check: record build " + r.product + " " + r.edition + " " + r.version + " " + r.sourceCommit);
        out.println("ryxo-check: pinned key fingerprint " + PublisherKeys.pinnedFingerprint());
        out.println("ryxo-check: record key fingerprint " + r.fingerprintSha256);
        out.println("ryxo-check: signature algorithm " + r.signatureAlgorithm);
        out.println("ryxo-check: signature verified " + r.verified);
        if (!r.verified) {
            out.println("ryxo-check: refusal " + r.problem);
            return REFUSED;
        }
        boolean trusted = false;
        try {
            byte[] der = java.util.Base64.getDecoder().decode(com.dsx.core.Json.str(
                    com.dsx.core.Json.parseObject(r.json), "publicKey", ""));
            trusted = PublisherKeys.trustsKey(BuildRecord.publicKeyOf(der).getEncoded());
        } catch (Exception notAKey) {
            out.println("ryxo-check: record key unreadable: " + notAKey.getMessage());
        }
        out.println("ryxo-check: record trusted " + trusted);
        Path engine = runningJar();
        if (engine != null) {
            try {
                String actual = BuildRecord.sha256(Files.readAllBytes(engine));
                boolean match = engineMatches(r.jarSha256, actual);
                out.println("ryxo-check: engine file " + engine.getFileName());
                out.println("ryxo-check: engine sha256 " + actual);
                out.println("ryxo-check: engine expected " + r.jarSha256);
                out.println("ryxo-check: engine match " + match);
                if (!match) {
                    out.println("ryxo-check: refusal the running engine is not the one the record names");
                    return REFUSED;
                }
            } catch (Exception e) {
                out.println("ryxo-check: engine match unknown: " + e.getMessage());
            }
        }
        if (!trusted) {
            out.println("ryxo-check: refusal the record is signed by a key this build does not publish");
            return REFUSED;
        }
        return TRUSTED;
    }
}
