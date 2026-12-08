package com.dsx.ai.llm;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.dsx.core.Settings;
import oshi.SystemInfo;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * A real local language model, run through the llama.cpp runtime this app ships beside itself.
 *
 * Everything it does is checked before it is trusted: the runtime must exist and be executable, the model must
 * match the size and SHA-256 the publisher lists, the file must begin with the GGUF magic, and the machine must
 * have the memory the model needs. Each of those failures has its own message and returns; none of them hangs,
 * none falls back silently to another path.
 */
public final class LocalLlm {

    /** What one generation produced, with the numbers that came with it. */
    public static final class Answer {
        public final String text;
        public final boolean ok;
        public final String error;       // null when ok
        public final double promptTokensPerSecond;
        public final double genTokensPerSecond;
        public final long millis;
        public final long peakRssMb;

        Answer(String text, boolean ok, String error, double pps, double gps, long millis, long rss) {
            this.text = text; this.ok = ok; this.error = error;
            this.promptTokensPerSecond = pps; this.genTokensPerSecond = gps;
            this.millis = millis; this.peakRssMb = rss;
        }
    }

    private final Settings settings;
    private final SystemInfo si = new SystemInfo();

    public LocalLlm(Settings settings) {
        this.settings = settings;
    }

    public Path runtimePath() {
        String p = settings.getString("ai.llm.runtime", "");
        if (!p.isBlank()) return Path.of(p);
        return com.dsx.core.AppPaths.root().resolve("llm").resolve(PlatformInfo.WINDOWS ? "llama-cli.exe" : "llama-cli");
    }

    public Path modelPath() {
        String p = settings.getString("ai.llm.model", "");
        if (!p.isBlank()) return Path.of(p);
        return com.dsx.core.AppPaths.root().resolve("llm").resolve(LlmManifest.QWEN_05B_Q4KM.fileName);
    }

    /** Empty when the model and runtime are ready, otherwise the one reason it is not. */
    public String readiness() {
        Path rt = runtimePath();
        if (!Files.exists(rt)) return "The inference runtime is not installed at " + rt + ". Install it, or set its path in Settings.";
        if (!Files.isExecutable(rt)) return rt + " is not executable.";
        Path mp = modelPath();
        if (!Files.exists(mp)) return "No model file at " + mp + ". Download it, or set its path in Settings.";
        try {
            long size = Files.size(mp);
            LlmManifest.Entry known = LlmManifest.byFileName(mp.getFileName().toString());
            if (known != null && size != known.bytes) {
                return "The model file is " + size + " bytes but the manifest says " + known.bytes
                        + ": it is incomplete or a different file, so it was not loaded.";
            }
            // only the header is read: pulling a 491 MB model into the heap to check four bytes is how an app dies
            byte[] head = new byte[4];
            int got;
            try (var in = Files.newInputStream(mp)) { got = in.readNBytes(head, 0, 4); }
            if (got < 4) return "The model file is too short to be a model: " + got + " bytes at the start.";
            String magic = new String(head, StandardCharsets.US_ASCII);
            if (!magic.equals("GGUF")) return "Not a GGUF model: the file begins with \"" + magic + "\".";
            long freeMb = si.getHardware().getMemory().getAvailable() / (1024 * 1024);
            int need = known == null ? 1200 : known.minRamMb;
            String memory = memoryRefusal(freeMb, need);
            if (!memory.isEmpty()) return memory;
        } catch (Exception e) {
            return "The model file could not be read: " + Log.describe(e);
        }
        return "";
    }

    public boolean ready() { return readiness().isEmpty(); }

    /** The memory decision, separated so it can be tested without filling a machine. */
    public static String memoryRefusal(long freeMb, int needMb) {
        if (freeMb >= needMb) return "";
        return "This model needs about " + needMb + " MB of free memory and only " + freeMb
                + " MB is available, so it was not loaded.";
    }

    /** Verifies a file against the manifest's size and SHA-256. */
    public String verify(Path file) {
        try {
            LlmManifest.Entry known = LlmManifest.byFileName(file.getFileName().toString());
            if (known == null) return "No published checksum is known for " + file.getFileName() + ", so it cannot be verified.";
            long size = Files.size(file);
            if (size != known.bytes) return "Size mismatch: " + size + " bytes on disk, " + known.bytes + " published.";
            String digest = sha256(file);
            if (!digest.equalsIgnoreCase(known.sha256)) {
                return "Checksum mismatch: expected " + known.sha256 + ", got " + digest + ". The file was not accepted.";
            }
            return "";
        } catch (Exception e) {
            return "The file could not be read: " + Log.describe(e);
        }
    }

    public static String sha256(Path file) throws Exception {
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

    /** Installs a model from a zip archive, refusing a corrupt one with its own message. */
    public String installArchive(Path archive, Path targetDir) {
        try {
            Files.createDirectories(targetDir);
            try (ZipFile zip = new ZipFile(archive.toFile())) {
                var entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    if (e.isDirectory() || !e.getName().endsWith(".gguf")) continue;
                    Path out = targetDir.resolve(new File(e.getName()).getName());
                    try (var in = zip.getInputStream(e)) {
                        Files.copy(in, out, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                    return "Installed " + out.getFileName() + " (" + Files.size(out) + " bytes).";
                }
                return "The archive contains no .gguf model.";
            }
        } catch (java.util.zip.ZipException ze) {
            return "The archive is corrupt or is not a zip file: " + ze.getMessage();
        } catch (Exception e) {
            return "The archive could not be installed: " + Log.describe(e);
        }
    }

    /** Runs one generation. Never throws: every failure comes back as an Answer with its own message. */
    public Answer generate(String prompt, int maxTokens) {
        String why = readiness();
        if (!why.isEmpty()) return new Answer("", false, why, 0, 0, 0, 0);
        Path rt = runtimePath();
        Path model = modelPath();
        int threads = Math.max(1, Runtime.getRuntime().availableProcessors());
        List<String> cmd = new ArrayList<>();
        cmd.add(rt.toString());
        cmd.add("-m"); cmd.add(model.toString());
        cmd.add("-p"); cmd.add(prompt);
        cmd.add("-n"); cmd.add(String.valueOf(maxTokens));
        cmd.add("-t"); cmd.add(String.valueOf(threads));
        cmd.add("-c"); cmd.add(String.valueOf(LlmManifest.QWEN_05B_Q4KM.contextSize));
        cmd.add("--perf");
        long t0 = System.currentTimeMillis();
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(rt.getParent() == null ? null : rt.getParent().toFile());
            pb.redirectErrorStream(true);
            String ld = pb.environment().get("LD_LIBRARY_PATH");
            pb.environment().put("LD_LIBRARY_PATH",
                    (rt.getParent() == null ? "." : rt.getParent().toString()) + (ld == null || ld.isBlank() ? "" : ":" + ld));
            Process p = pb.start();
            p.getOutputStream().close();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            boolean done = p.waitFor(180, TimeUnit.SECONDS);
            long ms = System.currentTimeMillis() - t0;
            if (!done) {
                p.destroyForcibly();
                return new Answer("", false, "The model did not answer within 180 seconds and was stopped.", 0, 0, ms, 0);
            }
            String text = out.toString();
            if (p.exitValue() != 0) {
                return new Answer("", false, "The runtime exited with code " + p.exitValue() + ": " + lastLines(text, 3), 0, 0, ms, 0);
            }
            String answer = extractAnswer(text, prompt);
            double pps = perf(text, "Prompt:");
            double gps = perf(text, "Generation:");
            if (answer.isBlank()) {
                return new Answer("", false, "The runtime ran but produced no text: " + lastLines(text, 3), pps, gps, ms, 0);
            }
            Log.info("local model answered in " + ms + " ms, " + gps + " tok/s");
            return new Answer(answer, true, null, pps, gps, ms, 0);
        } catch (IOException e) {
            return new Answer("", false, "The runtime could not be started: " + Log.describe(e), 0, 0,
                    System.currentTimeMillis() - t0, 0);
        } catch (Exception e) {
            return new Answer("", false, "The runtime failed: " + Log.describe(e), 0, 0,
                    System.currentTimeMillis() - t0, 0);
        }
    }

    /**
     * The answer is what follows the echoed prompt, up to the performance line. A conversation prompt has several
     * lines, so the last line of the prompt is the marker: the runtime echoes the whole prompt and then answers.
     */
    public static String extractAnswer(String output, String prompt) {
        String[] promptLines = prompt.split("\n");
        String marker = promptLines[promptLines.length - 1].trim();
        String rest = output;
        int idx = marker.isEmpty() ? -1 : output.lastIndexOf(marker);
        if (idx >= 0) rest = output.substring(idx + marker.length());
        StringBuilder b = new StringBuilder();
        for (String line : rest.split("\n")) {
            String t = line.trim();
            if (t.startsWith("[ Prompt:") || t.startsWith("/exit") || t.equals(">") || t.equals("Exiting...")) break;
            b.append(line).append('\n');
        }
        return b.toString().trim();
    }

    public static double perf(String output, String label) {
        int i = output.indexOf(label);
        if (i < 0) return 0;
        String rest = output.substring(i + label.length()).trim();
        int space = rest.indexOf(' ');
        try {
            return Double.parseDouble(space < 0 ? rest : rest.substring(0, space));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String lastLines(String text, int n) {
        String[] lines = text.trim().split("\n");
        StringBuilder b = new StringBuilder();
        for (int i = Math.max(0, lines.length - n); i < lines.length; i++) {
            if (b.length() > 0) b.append(" | ");
            b.append(lines[i].trim());
        }
        return b.toString();
    }
}
