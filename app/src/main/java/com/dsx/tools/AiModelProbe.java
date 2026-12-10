package com.dsx.tools;

import com.dsx.ai.AiEngine;
import com.dsx.ai.DesktopActions;
import com.dsx.ai.EngineRouter;
import com.dsx.ai.LocalModelEngine;
import com.dsx.core.Settings;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Measures the shipped model on the machine that runs it, and prints the numbers as key=value lines.
 *
 * <p>Everything here is measured, nothing is estimated: the load time and the eval rates are llama.cpp's own numbers
 * for that run, the first-token time is the wall clock from starting the process to the first line of the answer, and
 * the memory is the peak working set of the process that holds the weights. Run it on the machine being reported on;
 * a number from another machine is not a number about this one.
 *
 * <p>It also walks the tiers and the fallbacks, printing which engine answered and why it stepped down, so one run
 * proves the promise that the chat never dies: no runtime, no model, no link.
 *
 * Usage: AiModelProbe [installRoot]   (default: the working directory; it looks for ai/engine under it)
 */
public final class AiModelProbe {

    public static void main(String[] args) throws Exception {
        Path root = args.length > 0 && !args[0].isBlank() ? Path.of(args[0]) : Path.of("").toAbsolutePath();
        Path ai = root.resolve("ai");
        Path model = ai.resolve("engine").resolve(LocalModelEngine.MODEL_FILE);
        boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
        Path runtime = ai.resolve("engine").resolve("bin").resolve(win ? "llama-cli.exe" : "llama-cli");

        System.out.println("PROBE aiRoot=" + ai);
        System.out.println("MODEL path=" + model);
        System.out.println("MODEL exists=" + Files.isRegularFile(model));
        if (Files.isRegularFile(model)) {
            System.out.println("MODEL bytes=" + Files.size(model));
            System.out.println("MODEL sha256=" + sha256(model));
        }
        System.out.println("RUNTIME path=" + runtime);
        System.out.println("RUNTIME exists=" + Files.isRegularFile(runtime));
        long runtimeTotal = 0;
        Path bin = runtime.getParent();
        if (bin != null && Files.isDirectory(bin)) {
            try (var list = Files.list(bin)) {
                for (Path p : list.toList()) {
                    if (Files.isRegularFile(p)) {
                        runtimeTotal += Files.size(p);
                        System.out.println("RUNTIME file=" + p.getFileName() + " bytes=" + Files.size(p));
                    }
                }
            }
        }
        System.out.println("RUNTIME folder bytes=" + runtimeTotal);
        System.out.println("CORES=" + Runtime.getRuntime().availableProcessors());

        if (Files.isRegularFile(model) && Files.isRegularFile(runtime)) {
            measure(runtime, model);
        } else {
            System.out.println("MEASURE skipped: this installation does not carry both files");
        }
        fallbacks(model, runtime);
    }

    /** Two real turns: the first pays the load, the second shows a warm one. */
    private static void measure(Path runtime, Path model) throws Exception {
        String prompt = "<|im_start|>system\nYou are the assistant built into RYXO Desktop.<|im_end|>\n"
                + "<|im_start|>user\nName three primary colours.<|im_end|>\n<|im_start|>assistant\n";
        // Two real answers, then one token only: that third run's wall clock is the load plus almost nothing, which
        // is the number the load itself is reported as when the build prints no timings of its own.
        for (int run = 1; run <= 3; run++) {
            String label = run == 3 ? "LOAD" : "RUN " + run;
            String tokens = run == 3 ? "1" : "64";
            List<String> cmd = new ArrayList<>(List.of(
                    runtime.toString(), "-m", model.toString(), "-p", prompt, "-n", tokens, "-c", "2048",
                    "-t", String.valueOf(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 1))),
                    "--temp", "0.4", "-st", "--no-display-prompt", "--no-warmup", "-ngl", "0", "--perf"));
            long t0 = System.nanoTime();
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            if (!win(runtime) && runtime.getParent() != null) {
                pb.environment().put("LD_LIBRARY_PATH", runtime.getParent().toString());
            }
            Process p = pb.start();
            p.getOutputStream().close();
            List<String> lines = new ArrayList<>();
            List<Long> at = new ArrayList<>();
            long peakKb = 0;
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    lines.add(line);
                    at.add(System.nanoTime());
                    long rss = rssKb(p.pid());
                    if (rss > peakKb) peakKb = rss;
                }
            }
            p.waitFor(10, TimeUnit.SECONDS);
            long wall = (System.nanoTime() - t0) / 1_000_000L;

            int mark = -1;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).contains("<|im_start|>assistant")) mark = i;
            }
            StringBuilder said = new StringBuilder();
            long firstText = -1;
            for (int i = mark + 1; i < lines.size(); i++) {
                String t = lines.get(i).trim();
                if (t.isEmpty() || isLog(t) || t.startsWith("[ Prompt:") || t.startsWith("Exiting")) continue;
                if (firstText < 0) firstText = at.get(i);
                said.append(t).append(' ');
            }
            String load = "unreported";
            String rates = "unreported";
            for (String line : lines) {
                String t = line.trim();
                if (t.contains("load time")) load = String.valueOf(millis(t));
                if (t.contains("[ Prompt:") && t.contains("Generation:")) {
                    rates = t.replace("[", "").replace("]", "").trim();
                }
            }
            System.out.println(label + " answer=" + said.toString().trim());
            System.out.println(label + " firstTokenMs=" + (firstText < 0 ? "none" : (firstText - t0) / 1_000_000L));
            System.out.println(label + " loadMs=" + load);
            System.out.println(label + " rates=" + rates);
            System.out.println(label + " peakRssKb=" + (peakKb == 0 ? "unavailable" : peakKb));
            System.out.println(label + " exit=" + p.exitValue() + " wallMs=" + wall);
        }
    }

    /** Every tier and every fallback, each labelled with the engine that answered and the reason it stepped down. */
    private static void fallbacks(Path model, Path runtime) throws Exception {
        Path tmp = Files.createTempDirectory("ai-probe");
        Settings settings = new Settings(tmp.resolve("settings.json"));
        Fake actions = new Fake();
        Path noRuntime = tmp.resolve("no-runtime").resolve("llama-cli.exe");
        Path noModel = tmp.resolve("no-model.gguf");
        String freeForm = "Name three primary colours.";

        scenario("infinity-model", settings, actions, EngineRouter.MODE_BUILTIN, freeForm,
                new LocalModelEngine(model, runtime));
        scenario("infinity-command", settings, actions, EngineRouter.MODE_BUILTIN, "open dashboard",
                new LocalModelEngine(model, runtime));
        scenario("infinity-no-runtime", settings, actions, EngineRouter.MODE_BUILTIN, freeForm,
                new LocalModelEngine(model, noRuntime));
        scenario("lite-no-model", settings, actions, EngineRouter.MODE_BUILTIN, freeForm,
                new LocalModelEngine(noModel, runtime));
        scenario("ryxo-ai-absent", settings, actions, AiEngine.RYXO_AI, freeForm,
                new LocalModelEngine(model, runtime));
    }

    private static void scenario(String name, Settings settings, Fake actions, String mode, String question,
                                 LocalModelEngine model) {
        EngineRouter router = new EngineRouter(settings, actions, "desktop", "infinity", "2.0.0", model);
        router.setMode(mode);
        long t0 = System.nanoTime();
        AiEngine.Answer a = router.ask(null, question);
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        System.out.println("SCENARIO " + name + " mode=" + mode + " answeredBy=" + a.engineId
                + " reason=" + (a.fallbackReason == null ? "-" : a.fallbackReason)
                + " ms=" + ms + " ok=" + a.ok()
                + " text=" + (a.text == null ? "" : a.text.replace('\n', ' ')));
    }

    private static final class Fake implements DesktopActions {
        @Override public Set<String> pages() { return new LinkedHashSet<>(List.of("dashboard", "themes", "settings")); }
        @Override public boolean openPage(String pageId) { return pages().contains(pageId); }
        @Override public List<String> themes() { return List.of("night"); }
        @Override public boolean applyTheme(String themeId) { return "night".equals(themeId); }
        @Override public boolean media(String what) { return true; }
        @Override public String launchApp(String name) { return "no installed application matches that name"; }
    }

    private static boolean win(Path runtime) {
        return runtime.getFileName().toString().endsWith(".exe");
    }

    private static boolean isLog(String t) {
        String l = t.toLowerCase();
        return l.startsWith("llama_") || l.startsWith("ggml_") || l.startsWith("load_") || l.startsWith("print_info")
                || l.startsWith("system_info") || l.startsWith("sampler") || l.startsWith("generate:")
                || l.startsWith("encoding:") || l.startsWith("main:") || l.startsWith("build:")
                || l.startsWith("clip_") || l.startsWith("warning:") || l.startsWith("error:")
                || l.startsWith("<|im_") || l.startsWith("you are the assistant") || l.startsWith("loading model")
                || l.startsWith("available commands") || l.startsWith("/exit") || l.startsWith("/regen")
                || l.startsWith("/clear") || l.startsWith("/read") || l.startsWith("/glob")
                || l.startsWith("model      :") || l.startsWith("ftype      :") || l.startsWith("modalities :")
                || l.startsWith("build      :") || l.startsWith(">");
    }

    private static long millis(String line) {
        try {
            int eq = line.indexOf('=');
            int msAt = line.indexOf(" ms");
            if (eq < 0 || msAt < 0) return -1;
            return Math.round(Double.parseDouble(line.substring(eq + 1, msAt).trim()));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private static long rssKb(long pid) {
        try {
            for (String line : Files.readAllLines(Path.of("/proc/" + pid + "/status"))) {
                if (line.startsWith("VmHWM:")) return Long.parseLong(line.replaceAll("[^0-9]", ""));
            }
        } catch (Exception ignored) {
            // Windows and macOS have no /proc; the caller prints "unavailable"
        }
        return 0;
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (var in = Files.newInputStream(file)) {
            byte[] buf = new byte[1 << 20];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder b = new StringBuilder();
        for (byte x : md.digest()) b.append(String.format("%02x", x));
        return b.toString();
    }
}
