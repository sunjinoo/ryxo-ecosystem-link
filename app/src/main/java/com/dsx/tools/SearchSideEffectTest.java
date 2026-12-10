package com.dsx.tools;

import com.dsx.integration.BuildRecord;
import com.dsx.integration.SelfCheck;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Two small rules about looking: a search must not create anything, and a record with nothing to say about the jar is
 * no evidence that it is the jar.
 *
 * <p>Runs in its own process because the data root is read once; -Ddsx.home points it at a folder that does not exist.
 */
public final class SearchSideEffectTest {
    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path home = Path.of(args.length > 0 ? args[0] : "/tmp/ryxo-side-effect-home");
        Path data = home.resolve("data");
        System.out.println("data root before any search exists: " + Files.exists(data));

        BuildRecord.defaultCandidates();

        check("looking for a build record does not create the data folder", false, Files.exists(data));
        check("and the root it names is the one it would use", true,
                com.dsx.core.AppPaths.rootPath().equals(data.toAbsolutePath()));

        Method matches = SelfCheck.class.getDeclaredMethod("engineMatches", String.class, String.class);
        matches.setAccessible(true);
        String hash = "a".repeat(64);
        check("a blank expected hash is not a match", false, matches.invoke(null, "", hash));
        check("nor is a null one", false, matches.invoke(null, (Object) null, hash));
        check("the same hash is a match", true, matches.invoke(null, hash, hash));
        check("a different hash is not", false, matches.invoke(null, hash, "b".repeat(64)));

        System.out.println(failures == 0 ? "SEARCH SIDE EFFECTS: all checks passed"
                : "SEARCH SIDE EFFECTS: " + failures + " check(s) failed");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : " (want " + want + ", got " + got + ")"));
    }
}
