package com.dsx.tools;

import com.dsx.integration.AiAction;

import java.lang.reflect.Method;

/**
 * Proves the audit tag names a real build, and that a program is found on PATH the way the platform writes it.
 * The tag used to fall back to the word "unknown" whenever the version property was unset, which is every run that
 * starts from the launcher, so a line in the AI's audit could not be matched to a build at all.
 */
public final class BuildTagTest {
    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        String version = AiAction.appVersion();
        check("the build carries a version constant: " + version, true, !version.isBlank() && !"unknown".equals(version));

        System.clearProperty("dsx.version");
        String tag = AiAction.buildTag();
        System.out.println("tag with no property: " + tag);
        check("the tag ends with the build's own version, not unknown: " + tag, true,
                tag.endsWith("/" + version) && !tag.contains("unknown"));

        // A launch flag must not be able to name another build in an audit line.
        System.setProperty("dsx.version", "9.9.9");
        String stated = AiAction.buildTag();
        check("a stated version does not override the build's own: " + stated, true,
                stated.endsWith("/" + version) && !stated.contains("9.9.9"));
        System.clearProperty("dsx.version");

        // Two spellings of the same folder are the same root, and two folders are not.
        java.nio.file.Path root = java.nio.file.Paths.get("/tmp/proof");
        String a = com.dsx.integration.AiLink.rootHash(root);
        String b = com.dsx.integration.AiLink.rootHash(java.nio.file.Paths.get("/tmp/proof/../proof"));
        String c = com.dsx.integration.AiLink.rootHash(java.nio.file.Paths.get("/tmp/other"));
        check("the same folder spelled two ways hashes the same", true, !a.isBlank() && a.equals(b));
        check("a different folder hashes differently", true, !a.equals(c));
        check("and the hash is not the path", true, !a.contains("tmp"));
        // A symlinked route to the same folder is the same folder: lexical normalize() said otherwise, and a person
        // whose home is a symlink was told their profiles were in different folders when they were in one.
        java.nio.file.Path real = java.nio.file.Files.createTempDirectory("ryxo-real-root");
        java.nio.file.Path link = java.nio.file.Files.createSymbolicLink(
                real.getParent().resolve(real.getFileName() + "-link"), real);
        check("a folder reached through a symlink hashes as the folder itself", true,
                com.dsx.integration.AiLink.rootHash(link).equals(com.dsx.integration.AiLink.rootHash(real)));

        // The pair line states the root the pair record is written under, not the --data folder as typed and not
        // nothing at all: a desktop on its default root and an AI app started with a profile directory could not be
        // told apart while the field was omitted on the default root.
        String line = com.dsx.integration.AiLink.pairRequest("max", null, "control", "tok", 1);
        String rootField = field(line, "root_hash");
        check("the pair line states the data root the pair record lives in", true,
                !rootField.isBlank()
                        && rootField.equals(com.dsx.integration.AiLink.rootHash(com.dsx.core.AppPaths.rootPath())));
        java.nio.file.Path portable = java.nio.file.Files.createTempDirectory("ryxo-root-a");
        java.nio.file.Path other = java.nio.file.Files.createTempDirectory("ryxo-root-b");
        com.dsx.core.AppPaths.setPortableRoot(portable);
        String moved = field(com.dsx.integration.AiLink.pairRequest("max", null, "control", "tok", 1), "root_hash");
        com.dsx.core.AppPaths.setPortableRoot(other);
        String elsewhere = field(com.dsx.integration.AiLink.pairRequest("max", null, "control", "tok", 1), "root_hash");
        com.dsx.core.AppPaths.setPortableRoot(null);
        check("and it follows the root the process was started on", true,
                !moved.isBlank() && !elsewhere.isBlank() && !moved.equals(elsewhere));

        Method has = AiAction.class.getDeclaredMethod("has", String.class);
        has.setAccessible(true);
        check("a program that is on PATH is found: sh", true, has.invoke(null, "sh"));
        check("a program that is not on PATH is not found", false, has.invoke(null, "ryxo-not-a-program-9f3a"));
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (os.contains("win")) {
            // the name is written without its extension on that platform, which is the case that used to fail
            check("a Windows program is found by its bare name: cmd", true, has.invoke(null, "cmd"));
        } else {
            System.out.println("SKIP the Windows extension case: this is " + os);
        }

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** The string field {@code name} in a one-line JSON object, or "" when it is not there. */
    private static String field(String line, String name) {
        int at = line.indexOf("\"" + name + "\":\"");
        if (at < 0) return "";
        int from = at + name.length() + 4;
        int to = line.indexOf('"', from);
        return to < 0 ? "" : line.substring(from, to);
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : " (want " + want + ", got " + got + ")"));
    }
}
