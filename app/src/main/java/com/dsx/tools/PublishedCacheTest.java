package com.dsx.tools;

import com.dsx.integration.AiAction;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The published set is answered from a cache, and the cache says when it was worked out.
 *
 * <p>Before this existed, the answer the inbound gate used was refreshed only when a pairing started, and nothing
 * recorded when it had been worked out: a stale answer read exactly like a fresh one. The background refresh keeps it
 * fresh off the request path, and the timestamp is what lets a reader state its age instead of assuming it.
 *
 * <p>The three methods are reached by name so this test also runs against a build that has none of them, and says so
 * instead of failing to compile: that is the case that fails before the change.
 */
public final class PublishedCacheTest {
    private static int failed;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failed++;
    }

    private static Method find(String name, Class<?>... sig) {
        try {
            return AiAction.class.getMethod(name, sig);
        } catch (NoSuchMethodException | LinkageError absent) {
            return null;
        }
    }

    public static void main(String[] a) throws Exception {
        // The two properties this test depends on are test-build doors: BuildFlags.testProperty returns its fallback
        // in a release build, so dsx.home would be ignored and the walk would run against the real data root and the
        // real launcher index. A test that can touch a user's own data because the flag is missing is a loaded gun in
        // a suite, so it refuses to run at all outside a test build, and says which sentence it needs.
        if (!com.dsx.core.BuildFlags.TEST_BUILD) {
            // Skipped, not failed: a release-candidate run of the suite reads this line as "not applicable", which is
            // what it is. The check is not weakened - there is nothing here that can run without the test flag.
            System.out.println("SKIP  PUBLISHED CACHE: not a test build, so dsx.home and dsx.cacheRefreshMs are not "
                    + "read and the walk would run against the real data root and the real launcher index. "
                    + "Nothing was walked.");
            return;
        }
        Path dir = Files.createTempDirectory("ryxo-cache");
        System.setProperty("dsx.home", dir.toString());

        Method cachedAt = find("publishedCachedAt");
        Method ageMs = find("publishedAgeMs");
        Method isStale = find("publishedIsStale", long.class);
        Method refreshAll = find("refreshAllPublished");
        Method startBackground = find("startBackgroundRefresh");
        check("the published set records when it was worked out", cachedAt != null);
        check("the published set can state its own age", ageMs != null);
        check("the published set can say it is too old to rely on", isStale != null);
        check("the published set can be re-walked from the filesystem, not only re-derived", refreshAll != null);
        check("the published set can refresh itself in the background", startBackground != null);
        if (failed > 0) {
            System.out.println("PUBLISHED CACHE: " + failed + " check(s) failed");
            System.exit(1);
        }

        // A refresh stamps the moment it happened, and a fresh answer is not called stale.
        AiAction.refreshPublished();
        long at = (Long) cachedAt.invoke(null);
        long age = (Long) ageMs.invoke(null);
        check("a refresh stamps the moment it happened", at > 0 && Math.abs(System.currentTimeMillis() - at) < 10_000);
        check("a fresh answer reports a small age, not -1: " + age, age >= 0 && age < 10_000);
        check("a fresh answer is not stale for a caller willing to rely on a minute",
                !((Boolean) isStale.invoke(null, 60_000L)));
        check("any answer is stale for a caller willing to rely on nothing",
                (Boolean) isStale.invoke(null, 0L));

        // The background refresh re-walks the filesystem on its own interval, with no pairing and no page build.
        System.setProperty("dsx.cacheRefreshMs", "150");
        int before = AiAction.publishedComputations();
        long stampBefore = (Long) cachedAt.invoke(null);
        startBackground.invoke(null);
        startBackground.invoke(null);   // starting it twice must not start a second walker
        Thread.sleep(900);
        int after = AiAction.publishedComputations();
        long stampAfter = (Long) cachedAt.invoke(null);
        check("the background refresh re-walked the published set without a pairing: " + before + " -> " + after,
                after - before >= 2);
        check("the background refresh moved the stamp forward", stampAfter > stampBefore);
        check("starting it twice starts one walker, not two: " + (after - before) + " walks in 900 ms at 150 ms",
                after - before <= 8);
        long ageAfter = (Long) ageMs.invoke(null);
        check("after the background refresh the answer is still young: " + ageAfter, ageAfter >= 0 && ageAfter < 2000);

        System.out.println(failed == 0 ? "PUBLISHED CACHE: all checks passed" : "PUBLISHED CACHE: " + failed + " check(s) failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
