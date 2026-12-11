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
        /** The file could not be read at all, so the signature was never checked. */
        public boolean recordUnreadable;
        public String fingerprint = "";
        public boolean keyReadable;
        public boolean trusted;
        public final List<String> problems = new ArrayList<>();

        public boolean chosen;
        public final List<String> rejected = new ArrayList<>();

        public boolean accepted() { return present && chosen && problems.isEmpty(); }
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
     * Walks the record's own candidate list, the way {@link BuildRecord#forEdition} walks it, and states what it found.
     *
     * <p>This used to stop at the first file that existed. The pairing path does not: it takes the first candidate
     * that verifies, because a stale or corrupt file beside the jar must not hide a good record in the app's own
     * folder. So a corrupt build-record.json next to the jar made this line print a refusal for a file the app never
     * sends, while the app paired happily with the record it did find - evidence about the wrong file, which is the
     * worst kind of evidence to hand someone on a Windows machine. The two now walk the same list in the same order,
     * the first candidate that verifies for this edition is the one the line describes, and every candidate passed
     * over is printed with the reason it was passed over.
     */
    public static Facts gather(Path[] candidates, String runningEdition, String diskJarSha256) {
        Facts f = new Facts();
        f.runningEdition = runningEdition == null ? "" : runningEdition;
        f.diskJar = diskJarSha256 == null ? "" : diskJarSha256;
        List<Candidate> seen = new ArrayList<>();
        for (Path p : candidates) {
            if (p == null) continue;
            f.searched.add(p.toString());
            if (!Files.isRegularFile(p)) continue;
            f.present = true;
            seen.add(read(p));
        }
        if (!f.present) {
            f.problems.add("no build record was found, so this build cannot state its identity");
            return f;
        }
        // The record the app would send: the first that verifies and is for this edition. Same rule, same order.
        Candidate chosen = null;
        for (Candidate c : seen) {
            boolean rightProduct = c.product.isBlank() || BuildRecord.PRODUCT.equalsIgnoreCase(c.product);
            if (c.verified && rightProduct && c.edition.equalsIgnoreCase(f.runningEdition)) { chosen = c; break; }
            f.rejected.add(c.path + ": " + c.whyNotSent(f.runningEdition));
        }
        Candidate shown = chosen != null ? chosen : seen.get(0);
        f.path = shown.path.toString();
        f.chosen = chosen != null;
        f.recordEdition = shown.edition;
        f.recordVersion = shown.version;
        f.recordCommit = shown.commit;
        f.recordJar = shown.jar;
        f.signatureVerified = shown.verified;
        f.recordUnreadable = shown.unreadable;
        f.keyReadable = shown.keyReadable;
        f.trusted = shown.trusted;
        f.fingerprint = shown.fingerprint;
        if (chosen == null) {
            f.problems.add(seen.size() == 1
                    ? "the record is not one this build may send: " + seen.get(0).whyNotSent(f.runningEdition)
                    : "none of the " + seen.size() + " records found is one this build may send");
        } else {
            f.problems.addAll(chosen.problems(f.runningEdition));
        }
        // The comparison against the running jar must not drop out silently: an unreadable jar is a check that did not
        // happen, and "accepted" may only rest on checks that did.
        if (f.diskJar.isBlank()) {
            f.problems.add("the jar on this disk could not be read, so the record was not compared against it");
        } else if (f.recordUnreadable) {
            // An unreadable file has no jar field to compare: the reason already says it could not be read, and a
            // comparison against a field that was never read would read as a mismatch.
        } else if (f.recordJar.isBlank()) {
            f.problems.add("the record names no jar, so it cannot be compared with the one on this disk");
        } else if (!f.recordJar.equalsIgnoreCase(f.diskJar)) {
            f.problems.add("the record names jar " + f.recordJar + " and the jar on this disk is " + f.diskJar);
        }
        return f;
    }

    /** One candidate file, read and judged on its own. Never throws: an unreadable file is a candidate with a reason. */
    private static final class Candidate {
        final Path path;
        String product = "", edition = "", version = "", commit = "", jar = "", fingerprint = "", problem = "";
        boolean verified, keyReadable, trusted, unreadable;

        Candidate(Path path) { this.path = path; }

        /** The one reason this record may not be sent for this edition, in the order the checks run. */
        String whyNotSent(String runningEdition) {
            // A file that could not be read is not a signature failure: reporting a permission or lock problem as
            // "the signature did not verify" sends the reader looking for the wrong fault.
            if (unreadable) return "the file could not be read: " + problem;
            if (!product.isBlank() && !BuildRecord.PRODUCT.equalsIgnoreCase(product)) {
                return "the record is for " + product + ", not " + BuildRecord.PRODUCT;
            }
            if (!verified) return "the signature did not verify: " + (problem.isBlank()
                    ? "the record carries no signature this build can check" : problem);
            if (!problem.isBlank()) return problem;
            if (!edition.equalsIgnoreCase(runningEdition)) {
                return "the record is for " + edition + ", and this is " + runningEdition;
            }
            return "it was not used";
        }

        /** Everything wrong with it, once it is the record this build would send. */
        List<String> problems(String runningEdition) {
            List<String> out = new ArrayList<>();
            // An unreadable file is reported as an unreadable file: a lock or a permission problem is not a signature
            // that failed, and saying it is sends the reader to the wrong place.
            if (unreadable) {
                out.add("the file could not be read: " + problem);
                return out;
            }
            if (!verified) out.add("the signature did not verify: " + (problem.isBlank()
                    ? "the record carries no signature this build can check" : problem));
            if (!product.isBlank() && !BuildRecord.PRODUCT.equalsIgnoreCase(product)) {
                out.add("the record is for " + product + ", not " + BuildRecord.PRODUCT);
            }
            if (!edition.isBlank() && !edition.equalsIgnoreCase(runningEdition)) {
                out.add("the record is for " + edition + ", and this is " + runningEdition);
            }
            if (!keyReadable) out.add("the record does not carry a key this build can read");
            else if (!trusted) out.add("the record is signed by a key this build does not publish");
            return out;
        }
    }

    private static Candidate read(Path path) {
        Candidate c = new Candidate(path);
        String text;
        try {
            text = Files.readString(path, StandardCharsets.UTF_8).trim();
        } catch (Exception cannotRead) {
            c.unreadable = true;
            c.problem = cannotRead.getMessage() == null ? cannotRead.toString() : cannotRead.getMessage();
            return c;
        }
        BuildRecord r = BuildRecord.of(text);
        // What the file claims, read straight from its own JSON: a signature the verifier cannot parse leaves
        // BuildRecord's fields blank, and a line that blanked them could not name the jar the record is about.
        c.product = firstNonBlank(r.product, claim(text, "product"));
        c.edition = firstNonBlank(r.edition, claim(text, "edition"));
        c.version = firstNonBlank(r.version, claim(text, "version"));
        c.commit = firstNonBlank(r.sourceCommit, claim(text, "source_commit"));
        c.jar = firstNonBlank(r.jarSha256, claim(text, "jar_sha256"));
        c.verified = r.verified;
        if (!r.verified) {
            c.problem = r.problem == null || r.problem.isBlank()
                    ? "the record carries no signature this build can check" : r.problem;
        }
        byte[] der = null;
        try {
            String pub = claim(text, "publicKey");
            if (!pub.isBlank()) der = Base64.getDecoder().decode(pub);
        } catch (Exception notBase64) {
            der = null;
        }
        if (der != null) {
            try {
                c.keyReadable = true;
                c.fingerprint = r.fingerprintSha256 == null || r.fingerprintSha256.isBlank()
                        ? BuildRecord.sha256(der) : r.fingerprintSha256;
                c.trusted = PublisherKeys.trustsKey(BuildRecord.publicKeyOf(der).getEncoded());
            } catch (Exception notAKey) {
                c.keyReadable = false;
                c.problem = c.problem.isBlank()
                        ? "the key in the record could not be read: " + notAKey.getMessage() : c.problem;
            }
        }
        return c;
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
        // Where it looked, on every reading: a refusal that does not say where it looked cannot be acted on.
        b.append(" searched=[").append(String.join(" | ", f.searched)).append("]");
        if (f.present) {
            b.append(" path=[").append(f.path).append("]");
            // "would_send", not "sent": this is written at startup, before anything is sent, and "sent=[yes]" on a
            // Windows machine reads as "the record was transmitted".
            b.append(" would_send=[").append(f.chosen ? "yes" : "no").append("]");
            b.append(" edition=[").append(f.recordEdition).append("]");
            b.append(" running_edition=[").append(f.runningEdition).append("]");
            b.append(" version=[").append(f.recordVersion).append("]");
            b.append(" commit=[").append(f.recordCommit).append("]");
            b.append(" record_jar=[").append(f.recordJar).append("]");
            b.append(" disk_jar=[").append(f.diskJar).append("]");
            // "not read" is its own answer: an unreadable file was never checked, and "failed" would say it was.
            b.append(" signature=[").append(f.recordUnreadable ? "not read"
                    : f.signatureVerified ? "verified" : "failed").append("]");
            b.append(" key=[").append(f.fingerprint).append("]");
            b.append(" trusted=[").append(f.keyReadable ? String.valueOf(f.trusted) : "unknown").append("]");
        }
        b.append(" outcome=[").append(f.accepted() ? "accepted" : "refused").append("]");
        if (!f.accepted()) {
            b.append(" reason=[").append(String.join("; ", f.problems)).append("]");
        }
        if (!f.rejected.isEmpty()) {
            b.append(" rejected=[").append(String.join(" | ", f.rejected)).append("]");
        }
        return b.toString();
    }
}
