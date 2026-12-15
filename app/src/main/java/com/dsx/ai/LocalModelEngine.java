package com.dsx.ai;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * The small language model this build carries, run by the llama.cpp program shipped beside it.
 *
 * <p>Infinity is the only edition that carries the model, so in Lite and Max this engine reports why it cannot
 * answer and the command engine takes the turn. Nothing is downloaded and nothing is asked of the network: the
 * weights and the program are both files in the installation, and the program is started as a child process, so a
 * crash in it is a failed turn and never a dead window.
 *
 * <p>It is deliberately conservative about being slow: a turn that has not finished inside {@link #TIMEOUT_SECONDS}
 * is abandoned, the process is killed, and this engine stays out of the way for the rest of the session so the
 * person keeps getting answers from the command engine.
 */
public class LocalModelEngine implements AiEngine {

    /** The file the Infinity package ships in {@code ai/engine}. */
    public static final String MODEL_FILE = "qwen2.5-0.5b-instruct-q5_k_m.gguf";
    /** Its size in bytes, so a truncated copy is reported as a missing model instead of a crash. */
    public static final long MODEL_BYTES = 522_186_592L;
    /** A turn that takes longer than this is abandoned and the command engine answers. */
    public static final int TIMEOUT_SECONDS = 60;
    /** How many earlier turns are carried into the prompt. */
    private static final int HISTORY_TURNS = 6;

    private final Path model;
    private final Path runtime;
    /** Where the thread cap comes from: the person's setting when there is one, the built-in guess otherwise. */
    private java.util.function.IntSupplier threadCap;
    /** Where the memory cap comes from, in MB: 0 means the operating system decides, as it did before. */
    private java.util.function.IntSupplier memoryCapMb;
    private volatile String degraded;   // null while healthy: "slow", "load-failed"

    public LocalModelEngine() {
        this(AiPaths.engine() == null ? null : AiPaths.engine().resolve(MODEL_FILE),
                AiPaths.runtimeProgram());
    }

    public LocalModelEngine(Path model, Path runtime) {
        this.model = model;
        this.runtime = runtime;
    }

    /**
     * Takes the thread cap from the settings page rather than from this class's own guess, so the number the person
     * set is the number the model runs on. Returns this, so the router can read as one line.
     */
    public LocalModelEngine withThreadCap(java.util.function.IntSupplier cap) {
        this.threadCap = cap;
        return this;
    }

    /** The memory cap this engine will start the model under, in MB, or -1 when none was handed in. */
    public int memoryCapMb() {
        return memoryCapMb == null ? -1 : memoryCapMb.getAsInt();
    }

    /** Runs the model under the saved memory cap, in MB. Zero leaves the operating system to decide. */
    public LocalModelEngine withMemoryCap(java.util.function.IntSupplier mb) {
        this.memoryCapMb = mb;
        return this;
    }

    @Override
    public String id() {
        return BUILTIN_MODEL;
    }

    public Path modelPath() {
        return model;
    }

    public Path runtimePath() {
        return runtime;
    }

    /** The model file is there and whole. Says nothing about whether a turn will be fast. */
    public boolean present() {
        try {
            return model != null && Files.isRegularFile(model) && Files.size(model) == MODEL_BYTES;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public String readiness() {
        // No model at all is the ordinary state of Lite and Max, and it is what the page says there. A model with no
        // program to run it is a broken Infinity cut, and it says that instead. A missing CPU kernel variant inside
        // the program's folder is neither: llama.cpp picks a slower kernel and still answers, so it is not checked.
        if (!present()) return "model-missing";
        if (runtime == null || !Files.isRegularFile(runtime)) return "runtime-missing";
        if (degraded != null) return degraded;
        return "";
    }

    /** Called by the page when the person asks the model to be tried again after a failure. */
    public void reset() {
        degraded = null;
    }

    @Override
    public Answer ask(List<Turn> history, String question) {
        String why = readiness();
        if (!why.isEmpty()) return new Answer(null, BUILTIN_MODEL, why, false);
        String prompt = prompt(history, question);
        long started = System.nanoTime();
        Run full = run(prompt, true);
        if (!full.ok && full.argumentError) {
            // A different llama.cpp release without the optional flags: one more try, core arguments only.
            full = run(prompt, false);
        }
        long ms = (System.nanoTime() - started) / 1_000_000L;
        if (!full.ok) {
            degraded = full.timedOut ? "slow" : "load-failed";
            Log.warn("the built-in model produced nothing in " + ms + "ms (" + full.reason
                    + "); the command engine answers from now on");
            return new Answer(null, BUILTIN_MODEL, degraded, false);
        }
        Log.info("built-in model answered in " + ms + "ms");
        return Answer.of(full.text, BUILTIN_MODEL, false);
    }

    /** One attempt at one turn. */
    private static final class Run {
        boolean ok;
        boolean timedOut;
        boolean argumentError;
        String text = "";
        String reason = "";
    }

    /**
     * The exact command line the model is started with. Extracted so a test can run the same line against a stand-in
     * runtime and read the child's own thread count from the operating system, which is evidence, where a log line
     * that says "-t 4" is only a record of intent.
     */
    /**
     * The same command, started under a hard address-space limit when one is set.
     *
     * <p>On Linux the child is started through {@code prlimit}, so the kernel refuses the allocation rather than the
     * app asking politely: the limit is a property of the process, visible in {@code /proc/<pid>/limits}, not a number
     * this app keeps. On Windows a job object is the equivalent and is not wired yet, so the cap is not applied there
     * and the page says so.
     */
    public static List<String> withMemoryLimit(List<String> cmd, int memoryMb) {
        if (memoryMb <= 0 || PlatformInfo.WINDOWS) return cmd;
        Path prlimit = Path.of("/usr/bin/prlimit");
        if (!Files.isExecutable(prlimit)) prlimit = Path.of("/bin/prlimit");
        if (!Files.isExecutable(prlimit)) {
            // A cap that cannot be applied must not look applied: say so where the log is read.
            Log.warn("the memory cap is set but no limiter was found, so the model runs without it");
            return cmd;
        }
        List<String> out = new ArrayList<>();
        out.add(prlimit.toString());
        out.add("--as=" + (memoryMb * 1024L * 1024L));
        out.add("--");
        out.addAll(cmd);
        return out;
    }

    public static List<String> command(Path runtime, Path model, String prompt, int threads, boolean optionalFlags) {
        List<String> cmd = new ArrayList<>();
        cmd.add(runtime.toString());
        cmd.add("-m");
        cmd.add(model.toString());
        cmd.add("-p");
        cmd.add(prompt);
        cmd.add("-n");
        cmd.add("220");
        cmd.add("-c");
        cmd.add("2048");
        cmd.add("-t");
        cmd.add(String.valueOf(threads));
        cmd.add("--temp");
        cmd.add("0.4");
        if (optionalFlags) {
            cmd.add("-st");
            cmd.add("--no-display-prompt");
            cmd.add("--no-warmup");
            cmd.add("-ngl");
            cmd.add("0");
        }
        return cmd;
    }

    private Run run(String prompt, boolean optionalFlags) {
        Process process = null;
        try {
            List<String> startLine = command(runtime, model, prompt, threads(), optionalFlags);
            ProcessBuilder pb = new ProcessBuilder(withMemoryLimit(startLine, memoryCapMb == null ? 0 : memoryCapMb.getAsInt()));
            pb.redirectErrorStream(true);
            if (!PlatformInfo.WINDOWS && runtime.getParent() != null) {
                pb.environment().put("LD_LIBRARY_PATH", runtime.getParent().toString());
            }
            process = pb.start();
            process.getOutputStream().close();

            StringBuilder out = new StringBuilder();
            Run r = new Run();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
                String line;
                while ((line = reader.readLine()) != null) {
                    if (System.nanoTime() > deadline) {
                        r.timedOut = true;
                        break;
                    }
                    if (isTimingLine(line)) break;
                    out.append(line).append('\n');
                }
            }
            if (r.timedOut) {
                kill(process);
                r.reason = "timed out";
                return r;
            }
            process.waitFor(5, TimeUnit.SECONDS);
            String raw = out.toString();
            r.argumentError = raw.contains("invalid argument") || raw.contains("unknown argument")
                    || raw.contains("error: invalid") || raw.contains("unrecognised option")
                    || raw.contains("unrecognized option");
            r.text = clean(raw);
            r.ok = !r.text.isEmpty();
            if (!r.ok) r.reason = r.argumentError ? "rejected the arguments" : "no text";
            return r;
        } catch (Exception e) {
            kill(process);
            Run r = new Run();
            r.reason = Log.describe(e);
            return r;
        } finally {
            kill(process);
        }
    }

    private static void kill(Process p) {
        if (p == null) return;
        try {
            if (p.isAlive()) {
                p.destroy();
                if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly();
            }
        } catch (Exception ignored) {
            // a process that is already gone needs nothing
        }
    }

    /** llama.cpp writes its own timings after the answer; that line is where the answer stops. */
    private static boolean isTimingLine(String line) {
        String s = line.trim();
        return s.startsWith("llama_perf") || s.startsWith("llama_print_timings")
                || s.startsWith("load time") || s.startsWith("[ Prompt:") || s.startsWith("llama_context");
    }

    private static final String ASSISTANT_MARK = "<|im_start|>assistant";

    private static String clean(String raw) {
        String s = raw == null ? "" : raw.replace("\r", "");
        int mark = s.lastIndexOf(ASSISTANT_MARK);
        if (mark >= 0) s = s.substring(mark + ASSISTANT_MARK.length());
        int cut = s.indexOf("<|im_end|>");
        if (cut >= 0) s = s.substring(0, cut);
        cut = s.indexOf("[end of text]");
        if (cut >= 0) s = s.substring(0, cut);
        StringBuilder kept = new StringBuilder();
        for (String line : s.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) {
                if (kept.length() > 0 && kept.charAt(kept.length() - 1) != '\n') kept.append('\n');
                continue;
            }
            if (isLogLine(t)) continue;
            kept.append(t).append('\n');
        }
        return kept.toString().trim();
    }

    /** llama.cpp prints its own progress on the same stream as the answer. */
    private static boolean isLogLine(String t) {
        String lower = t.toLowerCase();
        return lower.startsWith("llama_") || lower.startsWith("ggml_") || lower.startsWith("load_")
                || lower.startsWith("print_info") || lower.startsWith("system_info")
                || lower.startsWith("sampler") || lower.startsWith("generate:")
                || lower.startsWith("encoding:") || lower.startsWith("main:") || lower.startsWith("build:")
                || lower.startsWith("clip_") || lower.startsWith("warning:") || lower.startsWith("error:")
                || lower.startsWith("llama-cli") || lower.startsWith("available commands");
    }

    /** The Qwen chat template, with the small amount of history the page keeps. */
    public static String prompt(List<Turn> history, String question) {
        StringBuilder b = new StringBuilder();
        b.append("<|im_start|>system\n");
        b.append("You are the assistant built into RYXO Desktop. You run on this machine with no network. ");
        b.append("Answer in the language the question is written in, briefly and plainly. ");
        b.append("If you do not know, say so instead of inventing an answer.");
        b.append("<|im_end|>\n");
        if (history != null) {
            int from = Math.max(0, history.size() - HISTORY_TURNS);
            for (Turn t : history.subList(from, history.size())) {
                b.append("<|im_start|>").append("assistant".equals(t.role) ? "assistant" : "user").append('\n');
                b.append(t.text).append("<|im_end|>\n");
            }
        }
        b.append("<|im_start|>user\n").append(question == null ? "" : question.trim()).append("<|im_end|>\n");
        b.append("<|im_start|>assistant\n");
        return b.toString();
    }

    /**
     * The threads the model is told to use: the saved cap when one is set, and the built-in guess when the setting is
     * automatic. Never more than the processors this machine has, because asking for more only queues the work.
     */
    public int threads() {
        int wanted = threadCap == null ? 0 : threadCap.getAsInt();
        return threadsFor(wanted, Runtime.getRuntime().availableProcessors());
    }

    /**
     * The threads to ask the model for, from the saved cap and the processors this machine has. Zero means automatic:
     * the app's own conservative guess, which leaves a processor for everything else. Never more than the processors
     * the machine has, because asking for more only queues the work.
     */
    public static int threadsFor(int wanted, int cores) {
        if (wanted <= 0) return Math.max(1, Math.min(4, cores - 1));
        return Math.max(1, Math.min(wanted, cores));
    }
}
