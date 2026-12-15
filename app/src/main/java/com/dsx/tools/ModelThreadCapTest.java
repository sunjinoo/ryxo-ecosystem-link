package com.dsx.tools;

import com.dsx.ai.EngineRouter;
import com.dsx.ai.LocalModelEngine;
import com.dsx.core.Settings;
import com.dsx.system.ResourceLimits;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * The thread cap is a number the model really runs on, not a number the app remembers.
 *
 * <p>The model is a child process (llama.cpp), and it is told how many threads to use on its own command line. This
 * checks the whole path: a value saved in the settings file reaches that command line, and a process started from that
 * exact command line really has that many threads - read from the operating system's own view of the process, not
 * from anything the app logs.
 *
 * <p>The model and its runtime are not in this build, so the child here is a stand-in that takes the same {@code -t}
 * argument and starts that many threads. The argument and the thread count are real; what is not tested is llama.cpp's
 * own use of the flag, which is its documented behaviour and cannot be exercised without the model.
 */
public final class ModelThreadCapTest {

    private static final List<String> lines = new ArrayList<>();
    private static int failures;

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("thread-cap");

        // The seam: the engine asks the setting, and clamps to the processors this machine has.
        int cores = Runtime.getRuntime().availableProcessors();
        LocalModelEngine unset = new LocalModelEngine(null, null);
        check("with no cap the engine falls back to its own guess",
                unset.threads() == Math.max(1, Math.min(4, cores - 1)));
        check("a cap of one is one thread", new LocalModelEngine(null, null).withThreadCap(() -> 1).threads() == 1);
        check("a cap of four is four threads, when the machine has four",
                cores < 4 || new LocalModelEngine(null, null).withThreadCap(() -> 4).threads() == 4);
        check("a cap larger than the machine clamps to the processors it has",
                new LocalModelEngine(null, null).withThreadCap(() -> 4096).threads() == Math.min(4096, cores));
        check("zero means automatic, not zero threads",
                new LocalModelEngine(null, null).withThreadCap(() -> 0).threads()
                        == Math.max(1, Math.min(4, cores - 1)));

        // The mapping itself, on machine shapes this box does not have: eight processors, one processor.
        check("a cap of two on eight processors is two", LocalModelEngine.threadsFor(2, 8) == 2);
        check("automatic on eight processors leaves one for everything else", LocalModelEngine.threadsFor(0, 8) == 4);
        check("a cap above the processor count clamps to it", LocalModelEngine.threadsFor(64, 8) == 8);
        check("a cap of four on one processor is one", LocalModelEngine.threadsFor(4, 1) == 1);
        check("automatic on one processor is still one, never zero", LocalModelEngine.threadsFor(0, 1) == 1);

        // The engine really asks the setting: a supplier that is never consulted leaves the count at zero.
        int[] asked = {0};
        new LocalModelEngine(null, null).withThreadCap(() -> {
            asked[0]++;
            return 2;
        }).threads();
        check("the engine asks the saved cap rather than working it out itself", asked[0] == 1);

        // The command line the app builds really produces a process with that many threads. Two numbers, so a run that
        // ignores the flag cannot pass by accident: the child's count is read from the kernel, not from the app.
        for (int threads : new int[] {1, 4}) {
            List<String> cmd = LocalModelEngine.command(standIn(tmp), tmp.resolve("model.gguf"), "hello", threads, false);
            check("the command line carries -t " + threads,
                    cmd.contains("-t") && String.valueOf(threads).equals(cmd.get(cmd.indexOf("-t") + 1)));
            int measured = threadsOfChild(cmd);
            check("a process started from that command line has " + threads + " threads, read from the operating system",
                    measured == threads);
        }

        // The whole path from a saved setting to the command line, and then to a process that really has that many
        // threads. This machine reports " + cores + " processors, so a saved cap above that clamps to it by design.
        for (int saved : new int[] {1, 4}) {
            Path file = tmp.resolve("settings-" + saved + ".json");
            Settings settings = new Settings(file);
            settings.load();
            settings.set(ResourceLimits.THREADS, saved);
            settings.save();

            Settings reread = new Settings(file);
            reread.load();
            ResourceLimits limits = new ResourceLimits(reread);
            LocalModelEngine engine = new LocalModelEngine(null, null)
                    .withThreadCap(limits::threadsForModel);
            int expected = Math.min(saved, cores);
            check("a saved cap of " + saved + " reaches the engine as " + expected, engine.threads() == expected);

            List<String> cmd = LocalModelEngine.command(standIn(tmp), tmp.resolve("model.gguf"), "hello",
                    engine.threads(), false);
            check("the command line carries -t " + expected + " for a saved cap of " + saved,
                    String.valueOf(expected).equals(cmd.get(cmd.indexOf("-t") + 1)));
            int measured = threadsOfChild(cmd);
            check("the process started from that command line has " + expected + " threads (saved cap " + saved
                    + "), read from the operating system", measured == expected);
        }

        // And the router, which is the thing the pages actually build, hands the saved cap to the engine it makes.
        Path routerFile = tmp.resolve("router.json");
        Settings routerSettings = new Settings(routerFile);
        routerSettings.load();
        routerSettings.set(ResourceLimits.THREADS, 2);
        routerSettings.save();
        EngineRouter router = new EngineRouter(routerSettings, null, "desk", "Infinity", "2.0.0");
        check("the router hands the saved cap to the model engine",
                router.builtinModel().threads() == Math.min(2, cores));

        for (String l : lines) System.out.println(l);
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** A stand-in for llama.cpp: takes -t N, starts N threads in all, and stays alive long enough to be measured. */
    private static Path standIn(Path dir) throws Exception {
        Path script = dir.resolve("standin.py");
        Files.writeString(script, """
                #!/usr/bin/env python3
                import sys, threading, time
                n = 4
                args = sys.argv[1:]
                for i, a in enumerate(args):
                    if a == "-t" and i + 1 < len(args):
                        n = int(args[i + 1])
                def idle():
                    time.sleep(5)
                threads = [threading.Thread(target=idle) for _ in range(max(0, n - 1))]
                for t in threads:
                    t.start()
                print("ready", flush=True)
                time.sleep(5)
                """);
        script.toFile().setExecutable(true);
        return script;
    }

    /** Starts the command and asks the operating system how many threads the child really has. */
    private static int threadsOfChild(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        try {
            // wait for the stand-in to say it has started its threads, then read the kernel's own count
            p.getInputStream().read();
            Thread.sleep(700);
            Path status = Path.of("/proc", String.valueOf(p.pid()), "status");
            if (!Files.exists(status)) {
                String said = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                lines.add("   the stand-in said: " + said.replace("\n", " | ") + " exit=" + p.exitValue());
                return -1;
            }
            for (String line : Files.readAllLines(status)) {
                if (line.startsWith("Threads:")) {
                    return Integer.parseInt(line.substring("Threads:".length()).trim());
                }
            }
            return -1;
        } finally {
            p.destroy();
            p.waitFor(5, TimeUnit.SECONDS);
        }
    }

    private static void check(String what, boolean ok) {
        lines.add((ok ? "PASS " : "FAIL ") + what);
        if (!ok) failures++;
    }
}
