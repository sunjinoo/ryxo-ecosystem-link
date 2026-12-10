package com.dsx.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * What {@code --self-check} answers, and in which code, on builds that differ only in what they carry.
 *
 * <p>The cases are the ones a runner meets: a jar stamped one edition that still carries the checker, a build cut
 * without it, and a build that carries it and cannot run it. Each is a real process started on a real class tree, so
 * the answer is the one a proof runner would read.
 */
public final class SelfCheckGateTest {
    private static int failures = 0;
    private static Path classes;

    public static void main(String[] args) throws Exception {
        classes = Path.of(args.length > 0 ? args[0] : "build/classes").toAbsolutePath();
        if (!Files.isDirectory(classes)) throw new IllegalStateException("no class tree at " + classes);

        // 1. stamped lite, and the checker is in the tree: the checker must run. The stamp is a claim, the class is the
        //    capability, and a build that carries the check may not answer that it has nothing to check.
        Path lite = tree("lite-stamp", true);
        Files.writeString(lite.resolve("edition.txt"), "lite");
        Run liteRun = run(lite, null);
        System.out.println("lite stamp + checker -> exit " + liteRun.code + ": " + first(liteRun.out));
        check("a build stamped lite that carries the checker still runs it", true,
                liteRun.out.contains("ryxo-check: record present"));
        check("and does not answer that it has no trust chain", false,
                liteRun.out.contains("carries no trust chain"));

        // 2. the same tree with the checker cut away: its own code, so a runner cannot read it as "no record found"
        Path cut = tree("cut", false);
        Run cutRun = run(cut, null);
        System.out.println("checker cut -> exit " + cutRun.code + ": " + first(cutRun.out));
        check("a build cut without the checker says so", true, cutRun.out.contains("carries no trust chain"));
        check("and leaves through its own code, not the no-record code", 3, cutRun.code);

        // 3. a checker that is there and cannot run: a broken build, which must not share a code with either of those
        Path stub = stubChecker();
        Run brokenRun = run(cut, stub);
        System.out.println("broken checker -> exit " + brokenRun.code + ": " + first(brokenRun.out));
        check("a checker that cannot run has its own code", 4, brokenRun.code);
        check("and says it could not run", true, brokenRun.out.contains("could not"));

        System.out.println(failures == 0 ? "SELF-CHECK GATE: all checks passed"
                : "SELF-CHECK GATE: " + failures + " check(s) failed");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static String first(String out) {
        for (String line : out.split("\n")) if (line.startsWith("ryxo-check:")) return line.trim();
        return out.isBlank() ? "(no output)" : out.split("\n")[0].trim();
    }

    /** A copy of the class tree, with the integration classes kept or cut, as an edition's cut does. */
    private static Path tree(String name, boolean keepChecker) throws IOException {
        Path out = Files.createTempDirectory("ryxo-selfcheck-" + name);
        try (Stream<Path> walk = Files.walk(classes)) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                Path target = out.resolve(classes.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(target);
                    continue;
                }
                if (!keepChecker && cutClass(p.getFileName().toString())) continue;
                Files.copy(p, target);
            }
        }
        // a record beside the tree would answer for the build; the cases are about the branch, not the record
        Files.deleteIfExists(out.resolve("build-record.json"));
        return out;
    }

    /**
     * Whether a class file is one the real Lite cut removes: the ecosystem-link and record-check capabilities from
     * app/resources/editions.json, and nothing else. The checker is its own capability, so a cut of ecosystem-link
     * alone leaves SelfCheck in the tree and models no edition that exists. Cutting the whole package would remove
     * EditionMatrix and LinkStatus, which every edition keeps, and a tree no edition produces is not a case.
     */
    private static boolean cutClass(String fileName) {
        if (cut == null) {
            cut = new java.util.HashSet<>();
            try {
                Object root = com.dsx.core.Json.parseObject(
                        Files.readString(Path.of("app/resources/editions.json"), StandardCharsets.UTF_8));
                Object classes = ((java.util.Map<?, ?>) root).get("capability_classes");
                if (classes instanceof java.util.Map<?, ?> m) {
                    for (String capability : new String[] { "ecosystem-link", "record-check" }) {
                        if (m.get(capability) instanceof java.util.List<?> names) {
                            for (Object name : names) cut.add(String.valueOf(name) + ".class");
                        }
                    }
                }
            } catch (Exception unreadable) {
                throw new IllegalStateException("the edition manifest could not be read", unreadable);
            }
            if (cut.isEmpty()) throw new IllegalStateException("the manifest cut no ecosystem-link or record-check class");
        }
        for (String name : cut) {
            // the manifest names classes, and a class with nested types ships its own files beside them
            if (fileName.equals(name) || fileName.startsWith(name.substring(0, name.length() - 6) + "$")) return true;
        }
        return false;
    }

    private static java.util.Set<String> cut;

    /** A SelfCheck that exists and fails, so the "it could not run" arm is reached for real. */
    private static Path stubChecker() throws Exception {
        Path dir = Files.createTempDirectory("ryxo-selfcheck-stub");
        Path src = dir.resolve("com/dsx/integration/SelfCheck.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, "package com.dsx.integration;\n"
                + "public final class SelfCheck {\n"
                + "  public static int run(java.io.PrintStream out) {\n"
                + "    throw new LinkageError(\"this checker is a stub\");\n"
                + "  }\n"
                + "}\n");
        Path out = dir.resolve("classes");
        Files.createDirectories(out);
        int code = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-d", out.toString(), src.toString());
        if (code != 0) throw new IllegalStateException("the stub checker did not compile");
        return out;
    }

    /** One real process: {@code java -cp <tree>[:<stub>] com.dsx.ui.Main --self-check}. */
    private static Run run(Path tree, Path before) throws Exception {
        Path cwd = Files.createTempDirectory("ryxo-selfcheck-cwd");
        String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> command = new ArrayList<>();
        command.add(javaBin);
        command.add("-cp");
        command.add(before == null ? tree.toString() : before + java.io.File.pathSeparator + tree);
        command.add("com.dsx.ui.Main");
        command.add("--self-check");
        ProcessBuilder builder = new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true);
        Process process = builder.start();
        String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!process.waitFor(60, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("the self-check did not finish");
        }
        return new Run(process.exitValue(), out);
    }

    private record Run(int code, String out) { }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : " (want " + want + ", got " + got + ")"));
    }
}
