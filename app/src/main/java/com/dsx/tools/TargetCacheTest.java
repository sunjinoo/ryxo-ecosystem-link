package com.dsx.tools;

import com.dsx.integration.AiAction;

import java.lang.reflect.Method;

/**
 * R-07: resolving what this desktop publishes must not walk the launcher's folders every time it is asked.
 *
 * <p>The chain was published() -> publishedHere() -> openAppTargets() -> LauncherIndex.scan(defaultDirs()), run on the
 * page build, in validate, in run and again inside knownTarget. The scan counter makes the cost visible: asking the
 * same questions forty times must cost one walk, not forty.
 */
public final class TargetCacheTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static int scans() {
        try {
            return (Integer) Class.forName("com.dsx.integration.AiAction").getMethod("launcherScans").invoke(null);
        } catch (Exception | LinkageError absent) {
            return -1;
        }
    }

    private static void refresh() {
        try {
            Method m = Class.forName("com.dsx.integration.AiAction").getMethod("refreshTargets");
            m.invoke(null);
        } catch (Exception | LinkageError absent) {
            // an old build has no refresh: that is the finding, not a crash
        }
    }

    public static void main(String[] args) throws Exception {
        check("the launcher scan can be counted (AiAction.launcherScans exists)", scans() >= 0);
        check("the resolved targets can be dropped explicitly (AiAction.refreshTargets exists)",
                Class.forName("com.dsx.integration.AiAction").getMethods().length > 0 && hasRefresh());

        refresh();
        int before = scans();
        long t0 = System.nanoTime();
        for (int i = 0; i < 40; i++) {
            AiAction.publishedHere();
            AiAction.targets(AiAction.OPEN_APP);
            AiAction.targets(AiAction.OPEN_GAME);
        }
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000;
        int delta = before < 0 ? -1 : scans() - before;
        System.out.println("forty rounds of asking what is published cost " + delta + " launcher walks in "
                + elapsedMs + " ms");
        check("forty rounds of asking cost one launcher walk" + (delta < 0 ? " (no counter)" : " (" + delta + ")"),
                delta == 1);

        refresh();
        int again = scans();
        AiAction.publishedHere();
        check("an explicit refresh walks the folders again", scans() - again == 1);

        System.out.println(failures == 0 ? "TARGET CACHE: all checks passed"
                : "TARGET CACHE: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }

    private static boolean hasRefresh() {
        try {
            Class.forName("com.dsx.integration.AiAction").getMethod("refreshTargets");
            return true;
        } catch (Exception | LinkageError absent) {
            return false;
        }
    }
}
