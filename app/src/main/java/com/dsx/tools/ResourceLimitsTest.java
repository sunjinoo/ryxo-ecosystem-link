package com.dsx.tools;

import com.dsx.ai.llm.EngineManifest;
import com.dsx.core.Settings;
import com.dsx.system.ResourceLimits;

import java.nio.file.Files;

/** Checks that a limit is stored, applied where the cost is paid, and explained when it refuses. */
public final class ResourceLimitsTest {
    private static int checks;
    private static int failed;

    public static void main(String[] a) throws Exception {
        Settings s = new Settings(Files.createTempDirectory("limits").resolve("s.json"));
        s.load();
        ResourceLimits l = new ResourceLimits(s);

        check("no memory limit by default", l.memoryMb() == 0);
        check("two downloads at once by default", l.downloads() == 2);
        check("no thread limit by default", l.threads() == 0);
        check("no limit uses every processor", l.threadsForModel() == Runtime.getRuntime().availableProcessors());

        l.setMemoryMb(2048);
        check("the memory limit is stored", l.memoryMb() == 2048);
        check("the large engine is refused under a 2 GB limit",
                l.refusal(EngineManifest.LARGE, -1).contains("limit set on this machine is 2048"));
        check("the small engine is allowed under a 2 GB limit", l.refusal(EngineManifest.SMALL, -1).isEmpty());

        l.setMemoryMb(0);
        check("a free-memory refusal names the free figure",
                l.refusal(EngineManifest.LARGE, 512).contains("only 512"));
        check("nothing is refused when the machine has room", l.refusal(EngineManifest.LARGE, 16000).isEmpty());

        l.setThreads(3);
        check("the thread limit is stored", l.threads() == 3);
        check("a model may not use more threads than the limit",
                l.threadsForModel() == Math.min(3, Runtime.getRuntime().availableProcessors()));

        l.setDownloads(1);
        check("the download limit is stored", l.downloads() == 1);
        check("the download limit is enforced", l.downloadsAllowed(4) == 1);
        l.setDownloads(99);
        check("the download limit is capped at eight", l.downloads() == 8);
        check("a limit never drops below one", l.downloadsAllowed(0) == 1);

        Settings again = new Settings(s.file());
        again.load();
        check("limits survive a restart", new ResourceLimits(again).downloads() == 8);

        System.out.println("ResourceLimitsTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL " + what); }
    }
}
