package com.dsx.integration;

import com.dsx.components.Editions;
import com.dsx.core.Json;
import com.dsx.pkg.PublisherKeys;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * One line at startup that says what this build can state about its own identity, and why.
 *
 * <p>The installer checks the signed record on the machine and says so; the application used to read the record only
 * when the Integration Manager page asked for it or when a pairing ran, so a log from a normal launch said nothing at
 * all about it. A check nobody can see is not evidence, and "verified" in a unit test is not evidence about a
 * package: this line is written on every start, after the record has been read, and it carries the values it read.
 *
 * <p>Every fact it observed is on the line, not just the first one that failed. A record whose jar_sha256 was edited
 * has a signature that no longer verifies, and that is a true statement about the file - but it is not the whole
 * story, because the record also names a jar that is not the jar on the disk. Both are printed, so the five cases the
 * acceptance run puts in front of this line read differently: absent, a changed jar, a broken signature, another
 * edition, and a record that verifies and is trusted.
 *
 * <p>Nothing here decides anything. A refusal is recorded and the application carries on exactly as it did: what to do
 * about a bad record is a product decision, and this class only makes the outcome visible.
 */
public final class BuildIdentity {

    private BuildIdentity() {
    }

    /** Every fact the line prints. Filled by {@link #gather}, so the line itself is a pure function of this. */
    public static final class Facts {
        public boolean present;
        public String path = "";
        public final List<String> searched = new ArrayList<>();
        public String recordEdition = "";
        public String recordVersion = "";
        public String recordCommit = "";
        public String recordJar = "";
        public String runningEdition = "";
        public String diskJar = "";
        public boolean signatureVerified;
        public String fingerprint = "";
        public boolean keyReadable;
        public boolean trusted;
        public final List<String> problems = new ArrayList<>();

        public boolean accepted() { return present && problems.isEmpty(); }
    }

    /** The line for this running build: the record beside the jar, this build's edition and the jar's own hash. */
    public static String startupLine() {
        String disk = "";
        try {
            Path jar = SelfCheck.runningJar();
            if (jar != null && Files.isRegularFile(jar)) disk = BuildRecord.sha256(Files.readAllBytes(jar));
        } catch (Exception noJar) {
            disk = "";
        }
        return line(gather(BuildRecord.defaultCandidates(), Editions.activeId(), disk));
    }

    /**
     * Reads the first record that is there and states everything it found. {@code diskJarSha256} is the hash of the
     * jar that is running, so the line can say whether the record names the file on this disk.
     */
    public static Facts gather(Path[] candidates, String runningEdition, String diskJarSha256) {
        Facts f = new Facts();
        f.runningEdition = runningEdition == null ? "" : runningEdition;
        f.diskJar = diskJarSha256 == null ? "" : diskJarSha256;
        Path found = null;
        for (Path p : candidates) {
            if (p == null) continue;
            f.searched.add(p.toString());
            if (found == null && Files.isRegularFile(p)) found = p;
        }
        f.present = found != null;
        if (!f.present) {
            f.problems.add("no build record was found, so this build cannot state its identity");
            return f;
        }
        f.path = found.toString();
        String text;
        try {
            text = Files.readString(found, StandardCharsets.UTF_8).trim();
        } catch (Exception unreadable) {
            f.problems.add("the record could not be read: " + unreadable.getMessage());
            return f;
        }
        BuildRecord r = BuildRecord.of(text);
        // What the file claims, read straight from its own JSON. A signature the verifier cannot even parse leaves
        // BuildRecord's fields blank, and a line that blanked them could not tell a broken signature from a missing
        // field, nor name the jar the record is about - and a reason that reads "the record is for , and this is max"
        // names nothing. These are the file's claims; signature= and trusted= beside them say what backs them.
        f.recordEdition = firstNonBlank(r.edition, claim(text, "edition"));
        f.recordVersion = firstNonBlank(r.version, claim(text, "version"));
        f.recordCommit = firstNonBlank(r.sourceCommit, claim(text, "source_commit"));
        f.recordJar = firstNonBlank(r.jarSha256, claim(text, "jar_sha256"));
        f.signatureVerified = r.verified;
        if (!r.verified) {
            f.problems.add("the signature did not verify: " + (r.problem == null || r.problem.isBlank()
                    ? "the record carries no signature this build can check" : r.problem));
        }
        // The key is its own fact: whether this build publishes it does not depend on whether the signature checked
        // out. Reading trust only after a good signature made a broken signature print trusted=[false], which says
        // the key is unpublished when the key is fine and the signature is not.
        byte[] der = null;
        try {
            String pub = claim(text, "publicKey");
            if (!pub.isBlank()) der = Base64.getDecoder().decode(pub);
        } catch (Exception notBase64) {
            der = null;
        }
        if (der == null) {
            f.problems.add("the record does not carry a key this build can read");
        } else {
            try {
                f.keyReadable = true;
                f.fingerprint = r.fingerprintSha256 == null || r.fingerprintSha256.isBlank()
                        ? BuildRecord.sha256(der) : r.fingerprintSha256;
                f.trusted = PublisherKeys.trustsKey(BuildRecord.publicKeyOf(der).getEncoded());
                if (!f.trusted) f.problems.add("the record is signed by a key this build does not publish");
            } catch (Exception notAKey) {
                f.problems.add("the key in the record could not be read: " + notAKey.getMessage());
            }
        }
        if (!f.recordEdition.isBlank() && !f.recordEdition.equalsIgnoreCase(f.runningEdition)) {
            f.problems.add("the record is for " + f.recordEdition + ", and this is " + f.runningEdition);
        }
        if (!f.diskJar.isBlank() && !f.recordJar.isBlank() && !f.recordJar.equalsIgnoreCase(f.diskJar)) {
            f.problems.add("the record names jar " + f.recordJar + " and the jar on this disk is " + f.diskJar);
        }
        return f;
    }

    private static String firstNonBlank(String a, String b) {
        return a == null || a.isBlank() ? (b == null ? "" : b) : a;
    }

    /** One field of the record as the file states it, or empty when the file does not state it. Never throws. */
    private static String claim(String text, String key) {
        try {
            return Json.str(Json.parseObject(text), key, "");
        } catch (Exception unparseable) {
            return "";
        }
    }

    /** The one line. Pure: every value comes from {@code f}, so a test can prove the readings differ. */
    public static String line(Facts f) {
        StringBuilder b = new StringBuilder("build record: ");
        b.append("present=").append(f.present);
        if (!f.present) {
            b.append(" searched=[").append(String.join(" | ", f.searched)).append("]");
        } else {
            b.append(" path=[").append(f.path).append("]");
            b.append(" edition=[").append(f.recordEdition).append("]");
            b.append(" running_edition=[").append(f.runningEdition).append("]");
            b.append(" version=[").append(f.recordVersion).append("]");
            b.append(" commit=[").append(f.recordCommit).append("]");
            b.append(" record_jar=[").append(f.recordJar).append("]");
            b.append(" disk_jar=[").append(f.diskJar).append("]");
            b.append(" signature=[").append(f.signatureVerified ? "verified" : "failed").append("]");
            b.append(" key=[").append(f.fingerprint).append("]");
            b.append(" trusted=[").append(f.trusted).append("]");
        }
        b.append(" outcome=[").append(f.accepted() ? "accepted" : "refused").append("]");
        if (!f.accepted()) {
            b.append(" reason=[").append(String.join("; ", f.problems)).append("]");
        }
        return b.toString();
    }
}
