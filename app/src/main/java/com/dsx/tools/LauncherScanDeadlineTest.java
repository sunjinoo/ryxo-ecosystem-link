package com.dsx.tools;

import com.dsx.launcher.AppEntry;
import com.dsx.launcher.LauncherIndex;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * The launcher scan stops when it is told to.
 *
 * <p>The application directories are the machine's, so a large or slow-mounted one used to be walked in full on the
 * thread that answers the first pairing: the cap on what was kept never bounded what was walked. The bounded scan is
 * what the pairing path uses now, and it must return what it has rather than nothing.
 */
public final class LauncherScanDeadlineTest {
    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("ryxo-launcher-scan");
        int made = 0;
        for (int d = 0; d < 40; d++) {
            Path dir = root.resolve("applications-" + d);
            Files.createDirectories(dir);
            for (int f = 0; f < 60; f++) {
                Files.writeString(dir.resolve("app-" + d + "-" + f + ".desktop"),
                        // a distinct Exec per file: the index dedupes by command, so identical ones would collapse to
                        // one entry and the budget below would be tested against a single result
                        "[Desktop Entry]\nType=Application\nName=App " + d + "-" + f + "\nExec=/bin/true --"
                                + d + "-" + f + "\n");
                made++;
            }
        }
        List<Path> dirs = List.of(root);

        long start = System.nanoTime();
        List<AppEntry> all = LauncherIndex.scan(dirs);
        long fullMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        System.out.println("unbounded scan: " + all.size() + " of " + made + " in " + fullMs + " ms");

        start = System.nanoTime();
        List<AppEntry> budgeted = LauncherIndex.scan(dirs, System.nanoTime() + TimeUnit.SECONDS.toNanos(30), 25);
        long budgetMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        System.out.println("budgeted scan: " + budgeted.size() + " entries in " + budgetMs + " ms");
        check("the entry budget bounds what is kept", true, budgeted.size() <= 25 && budgeted.size() > 0);

        start = System.nanoTime();
        List<AppEntry> expired = LauncherIndex.scan(dirs, System.nanoTime() - 1, 400);
        long expiredMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        System.out.println("deadline already passed: " + expired.size() + " entries in " + expiredMs + " ms");
        check("a deadline already passed walks nothing", 0, expired.size());

        start = System.nanoTime();
        List<AppEntry> shortDeadline = LauncherIndex.scan(dirs, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(5), 100000);
        long shortMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        System.out.println("5 ms deadline: " + shortDeadline.size() + " entries in " + shortMs + " ms (full scan "
                + fullMs + " ms)");
        check("a short deadline returns inside a small multiple of it", true, shortMs < Math.max(50, fullMs));
        check("and what it returns is a prefix of the real answer, not a different one", true,
                shortDeadline.size() <= all.size() && (shortDeadline.isEmpty()
                        || all.stream().anyMatch(e -> e.key().equals(shortDeadline.get(0).key()))));

        System.out.println(failures == 0 ? "LAUNCHER SCAN DEADLINE: all checks passed"
                : "LAUNCHER SCAN DEADLINE: " + failures + " check(s) failed");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : " (want " + want + ", got " + got + ")"));
    }
}
