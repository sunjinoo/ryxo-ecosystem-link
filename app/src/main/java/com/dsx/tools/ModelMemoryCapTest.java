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
 * The memory cap is a limit the operating system holds the model process to, and it cannot be set below the floor.
 *
 * <p>Two things are checked, both from outside the app's own opinion of itself. The child process is started from the
 * exact command line the app builds, and its address-space limit is read from the kernel's view of that process. And
 * the floor is checked from the settings file: a number under it comes back raised, whether it was just typed or was
 * sitting in a file written before the floor existed.
 *
 * <p>The model and its runtime are not in this build, so the child is a stand-in that starts, waits to be measured and
 * exits. The limit is real: it is the kernel's, on that process.
 */
public final class ModelMemoryCapTest {

    private static final List<String> lines = new ArrayList<>();
    private static int failures;

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("memory-cap");
        List<String> base = LocalModelEngine.command(standIn(tmp), tmp.resolve("model.gguf"), "hello", 1, false);

        // No cap means the command is untouched: nothing is wrapped for a person who chose no limit.
        check("no cap leaves the command exactly as it was",
                LocalModelEngine.withMemoryLimit(base, 0).equals(base));

        // A cap wraps the command so the kernel applies it before the model runs.
        List<String> capped = LocalModelEngine.withMemoryLimit(base, 2048);
        check("a cap starts the child through a limiter", capped.size() == base.size() + 3
                && capped.get(0).endsWith("prlimit"));
        check("the limiter carries the cap in bytes", capped.contains("--as=2147483648"));
        check("the original command follows the limiter unchanged",
                capped.subList(3, capped.size()).equals(base));

        // The limit is on the process, read from the kernel, at two different values.
        for (int mb : new int[] {512, 4096}) {
            long expected = mb * 1024L * 1024L;
            long measured = addressSpaceLimitMb(LocalModelEngine.withMemoryLimit(base, mb));
            check("a " + mb + " MB cap is in force on the child as " + expected + " bytes, read from the kernel",
                    measured == expected);
        }

        // The floor: a number under it cannot be held, whether it is typed now or was saved before the floor existed.
        Path file = tmp.resolve("settings.json");
        Settings settings = new Settings(file);
        settings.load();
        ResourceLimits limits = new ResourceLimits(settings);
        limits.setMemoryMb(256);
        Settings reread = new Settings(file);
        reread.load();
        check("a cap typed below the floor is stored raised to it",
                new ResourceLimits(reread).memoryMb() == ResourceLimits.MEMORY_FLOOR_MB);

        Path old = tmp.resolve("old.json");
        Files.writeString(old, "{\"limits.memoryMb\": 300}");
        Settings oldSettings = new Settings(old);
        oldSettings.load();
        check("a cap saved before the floor existed is raised when it is read",
                new ResourceLimits(oldSettings).memoryMb() == ResourceLimits.MEMORY_FLOOR_MB);

        Settings zero = new Settings(tmp.resolve("zero.json"));
        zero.load();
        ResourceLimits zeroLimits = new ResourceLimits(zero);
        zeroLimits.setMemoryMb(0);
        check("no limit is still allowed and stays zero", zeroLimits.memoryMb() == 0);
        zeroLimits.setMemoryMb(8192);
        check("a cap above the floor is kept as it is", zeroLimits.memoryMb() == 8192);

        // The floor is not below what the model needs: the model file has to fit inside it with room to work.
        long modelMb = LocalModelEngine.MODEL_BYTES / (1024L * 1024L);
        check("the floor leaves room for the model file and its work", ResourceLimits.MEMORY_FLOOR_MB > modelMb + 256);

        // The router, which is what the pages build, hands the saved cap to the engine.
        Settings routerSettings = new Settings(tmp.resolve("router.json"));
        routerSettings.load();
        routerSettings.set(ResourceLimits.MEMORY, 4096);
        routerSettings.save();
        EngineRouter router = new EngineRouter(routerSettings, null, "desk", "Infinity", "2.0.0");
        check("the router hands the saved memory cap to the model engine", router.builtinModel().memoryCapMb() == 4096);

        for (String l : lines) System.out.println(l);
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** A stand-in for llama.cpp: starts, waits long enough to be measured, and exits. */
    private static Path standIn(Path dir) throws Exception {
        Path script = dir.resolve("standin.py");
        Files.writeString(script, """
                #!/usr/bin/env python3
                import time
                print("ready", flush=True)
                time.sleep(5)
                """);
        script.toFile().setExecutable(true);
        return script;
    }

    /** Starts the command and reads the address-space limit the kernel has on that process, in bytes. */
    private static long addressSpaceLimitMb(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        try {
            p.getInputStream().read();
            Thread.sleep(500);
            Path limits = Path.of("/proc", String.valueOf(p.pid()), "limits");
            if (!Files.exists(limits)) {
                lines.add("   the child was gone before it could be measured; exit=" + p.exitValue());
                return -1;
            }
            for (String line : Files.readAllLines(limits)) {
                if (line.startsWith("Max address space")) {
                    String soft = line.substring("Max address space".length()).trim().split("\\s+")[0];
                    // "unlimited" is the kernel saying no cap was applied, which is a failure, not a number.
                    return "unlimited".equals(soft) ? -1 : Long.parseLong(soft);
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
