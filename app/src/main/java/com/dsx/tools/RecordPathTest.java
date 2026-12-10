package com.dsx.tools;

import com.dsx.integration.BuildRecord;
import com.dsx.integration.SelfCheck;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Where a build record is read from, and which one wins.
 *
 * <p>Three places held their own copy of the list with the working directory first, so any build-record.json in the
 * folder a process started from outranked the one shipped beside the jar, and a stale, other-edition or
 * corrupt-but-parseable file there turned the trust chain off for that launch. The list is one list now, and a record
 * that may not be sent no longer ends the search.
 */
public final class RecordPathTest {
    private static int failures = 0;
    private static Path classes;

    public static void main(String[] args) throws Exception {
        classes = Path.of(args.length > 0 ? args[0] : "build/classes").toAbsolutePath();
        Path work = Files.createTempDirectory("ryxo-record-paths");
        jar = classes.getParent().resolve("ryxo.jar");
        if (!Files.isRegularFile(jar)) throw new IllegalStateException("no jar at " + jar);

        // a record signed by a key of its own, so "verified" and "another edition" can both be true at once
        KeyPair keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Path mine = work.resolve("mine.json");
        Files.writeString(mine, record(keys, "infinity", "2.0.0", "0".repeat(64)));
        Path otherEdition = work.resolve("other-edition.json");
        Files.writeString(otherEdition, record(keys, "max", "2.0.0", "0".repeat(64)));
        Path junk = work.resolve("junk.json");
        Files.writeString(junk, "{\"product\":\"RYXO Desktop\",\"edition\":\"infinity\"}");

        // 1. a candidate that may not be sent does not end the search
        BuildRecord found = BuildRecord.forEdition("infinity", junk, mine);
        System.out.println("past an unverified record -> " + (found == null ? "null"
                : found.edition + " verified=" + found.verified));
        check("a record that does not verify does not hide the one that does", true, found != null && found.verified);

        // 2. nor does a record for another edition
        BuildRecord right = BuildRecord.forEdition("infinity", otherEdition, mine);
        System.out.println("past another edition -> " + (right == null ? "null"
                : right.edition + " verified=" + right.verified));
        check("a record for another edition does not hide this edition's", true,
                right != null && right.verified && right.edition.equals("infinity"));

        // 3. and when nothing verifies, the problem is still reported rather than a silent null
        BuildRecord problem = BuildRecord.forEdition("infinity", junk);
        check("nothing to send is still a reason", true, problem != null && !problem.verified
                && !problem.problem.isBlank());

        // 4. the order: beside the jar, then this app's folder, and the working directory only when a test build asks.
        //    The old jar has no shared list at all - it keeps three copies - so this arm says so instead of dying.
        List<Path> without;
        try {
            without = List.of(BuildRecord.defaultCandidates());
        } catch (NoSuchMethodError noSharedList) {
            failures++;
            System.out.println("FAIL the jar keeps one shared list of places to read a record from ("
                    + noSharedList.getMessage() + ")");
            without = List.of();
        }
        if (!without.isEmpty()) {
        System.out.println("order -> " + without);
        Path appRootRecord = com.dsx.core.AppPaths.root().resolve("build-record.json").toAbsolutePath();
        check("three places are searched by default", 3, without.size());
        check("beside the jar comes first", true, without.get(0).toAbsolutePath().toString()
                .equals(BuildRecord.ownJarDir().resolve("build-record.json").toAbsolutePath().toString()));
        check("this app's folder comes last, after the jar", appRootRecord, without.get(2).toAbsolutePath());

        System.setProperty("dsx.recordCwd", "1");
        List<Path> with = List.of(BuildRecord.defaultCandidates());
        System.out.println("order with the test property -> " + with);
        check("a test build adds the working directory", 5, with.size());
        check("and adds it after this app's folder", appRootRecord, with.get(2).toAbsolutePath());
        check("with the working directory last", true,
                with.get(4).toAbsolutePath().toString().endsWith("lib/build-record.json"));
        System.clearProperty("dsx.recordCwd");

        // 5. the checker and the application read the same list
        check("the checker's list is the application's list", without, SelfCheck.candidates());
        }

        // 6. end to end: a stale record in the working directory must not decide what the build claims. The good record
        //    is in this app's folder and names the running jar, so the answer is trusted - if the checker reads it.
        Path home = Files.createTempDirectory("ryxo-record-home");
        Files.createDirectories(home.resolve("data"));
        String jarSha = BuildRecord.sha256(Files.readAllBytes(jar));
        Files.writeString(home.resolve("data").resolve("build-record.json"),
                record(keys, "infinity", "2.0.0", jarSha));
        Path cwd = Files.createTempDirectory("ryxo-record-cwd");
        Files.writeString(cwd.resolve("build-record.json"), "{\"product\":\"RYXO Desktop\",\"edition\":\"infinity\"}");
        Path trusted = Files.createTempFile("ryxo-record-keys", ".txt");
        Files.writeString(trusted, Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()) + "\n");

        Run run = selfCheck(cwd, home, trusted);
        System.out.println("self-check with a stale record in the working directory -> exit " + run.code);
        System.out.println(run.out.strip());
        check("a stale record in the working directory does not decide what the build claims", 0, run.code);
        check("and the record the checker read is this app's own", true,
                run.out.contains(home.resolve("data").resolve("build-record.json").toString()));
        check("and the running jar is the one the record names", true, run.out.contains("engine match true"));

        System.out.println(failures == 0 ? "RECORD PATHS: all checks passed"
                : "RECORD PATHS: " + failures + " check(s) failed");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int indexOfFirst(List<Path> paths, java.util.function.Predicate<Path> match) {
        for (int i = 0; i < paths.size(); i++) if (match.test(paths.get(i))) return i;
        return -1;
    }

    private record Run(int code, String out) { }

    /** One real process: the checker, from a working directory that holds a record of its own. */
    private static Path jar;

    private static Run selfCheck(Path cwd, Path home, Path trusted) throws Exception {
        String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> command = new ArrayList<>();
        command.add(javaBin);
        command.add("-Ddsx.home=" + home);
        command.add("-Ddsx.trustedKeysFile=" + trusted);
        command.add("-cp");
        command.add(jar.toString());
        command.add("com.dsx.ui.Main");
        command.add("--self-check");
        Process process = new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true).start();
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!process.waitFor(60, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("the self-check did not finish");
        }
        return new Run(process.exitValue(), out);
    }

    /** A record signed the way the writer signs one, from this document-free test key. */
    private static String record(KeyPair keys, String edition, String version, String jarSha) throws Exception {
        String commit = "f91ee7a4c1d2b3e4f5061728394a5b6c7d8e9f01";
        String body = BuildRecord.signedBody("RYXO Desktop", edition, version, commit, jarSha);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(keys.getPrivate());
        signer.update(body.getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getEncoder().encodeToString(signer.sign());
        return "{\"product\":\"RYXO Desktop\",\"edition\":\"" + edition + "\",\"version\":\"" + version
                + "\",\"source_commit\":\"" + commit + "\",\"jar_sha256\":\"" + jarSha
                + "\",\"publicKey\":\"" + Base64.getEncoder().encodeToString(keys.getPublic().getEncoded())
                + "\",\"signature\":\"" + signature + "\"}";
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : " (want " + want + ", got " + got + ")"));
    }
}
