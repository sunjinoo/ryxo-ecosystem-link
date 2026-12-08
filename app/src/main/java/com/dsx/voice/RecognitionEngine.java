package com.dsx.voice;

import com.dsx.core.Log;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Speech recognition through a recogniser that is already installed on this machine.
 *
 * This build ships no acoustic model. It looks for a local recogniser (whisper.cpp's command line, vosk-transcriber
 * or pocketsphinx) and a way to capture audio (arecord or sox on Linux), and when either is missing it says so and
 * keeps the microphone off. Nothing is uploaded: the audio goes to a temporary file that is deleted immediately
 * after the recogniser has read it.
 */
public final class RecognitionEngine {

    private final String recogniser;
    private final String capture;
    private final String reason;
    /** The acoustic model whisper.cpp needs on its command line. Null for recognisers that carry their own. */
    private final String model;

    private RecognitionEngine(String recogniser, String capture, String reason) {
        this(recogniser, capture, reason, null);
    }

    private RecognitionEngine(String recogniser, String capture, String reason, String model) {
        this.recogniser = recogniser;
        this.capture = capture;
        this.reason = reason;
        this.model = model;
    }

    /** whisper.cpp needs a model file; everything else here carries its own. */
    private boolean needsModel() {
        if (recogniser == null) return false;
        String name = new File(recogniser).getName();
        return name.startsWith("whisper");
    }

    private static String whisperModel() {
        String fromEnv = System.getenv("RYXO_WHISPER_MODEL");
        if (fromEnv != null && !fromEnv.isBlank()) return fromEnv;
        Path inApp = com.dsx.core.AppPaths.root().resolve("voice").resolve("ggml-tiny.bin");
        return Files.isRegularFile(inApp) ? inApp.toString() : null;
    }

    public static RecognitionEngine detect() {
        // The app's own voice folder first: a recogniser installed for RYXO alone does not need to be on PATH.
        String whisper = firstInAppVoiceFolder("whisper-cli", "whisper-cpp");
        if (whisper == null) whisper = firstOnPath("whisper-cli", "whisper-cpp", "main", "whisper");
        String vosk = firstOnPath("vosk-transcriber");
        String pocketsphinx = firstOnPath("pocketsphinx_continuous");
        String rec = whisper != null ? whisper : vosk != null ? vosk : pocketsphinx;
        // A capture program with no audio device behind it cannot record either, so the device is what decides.
        String external = firstOnPath("arecord", "rec", "sox");
        String capture = Microphone.available() ? "jdk" : null;
        if (rec == null) {
            return new RecognitionEngine(null, capture,
                    "No local speech recogniser is installed, so the microphone stays off. Install whisper.cpp"
                            + " (whisper-cli), vosk-transcriber or pocketsphinx to enable spoken commands.");
        }
        String model = whisper != null ? whisperModel() : null;
        if (whisper != null && model == null) {
            return new RecognitionEngine(rec, capture,
                    "whisper.cpp is installed but no acoustic model was found, so nothing can be transcribed.", null);
        }
        if (capture == null) {
            return new RecognitionEngine(rec, null, Microphone.reason()
                    + (external == null ? "" : " " + new File(external).getName()
                            + " is installed but it needs an audio device too."), model);
        }
        return new RecognitionEngine(rec, capture, "", model);
    }

    private static String firstInAppVoiceFolder(String... names) {
        Path folder = com.dsx.core.AppPaths.root().resolve("voice");
        for (String name : names) {
            Path f = folder.resolve(name);
            if (Files.isRegularFile(f) && Files.isExecutable(f)) return f.toString();
        }
        return null;
    }

    private static String firstOnPath(String... names) {
        String path = System.getenv("PATH");
        if (path == null) return null;
        for (String name : names) {
            for (String dir : path.split(File.pathSeparator)) {
                File f = new File(dir, name);
                if (f.isFile() && f.canExecute()) return f.getAbsolutePath();
            }
        }
        return null;
    }

    /** A recogniser that is deliberately not available, used where the caller must supply one. */
    public static RecognitionEngine unavailable(String reason) {
        return new RecognitionEngine(null, null, reason);
    }

    /** A recogniser built for one test: the binary and model are given, no microphone is involved. */
    public static RecognitionEngine forFiles(String recogniser, String model) {
        return new RecognitionEngine(recogniser, null, "", model);
    }

    /** True when a recording can be transcribed, whether or not this machine can record one. */
    public boolean canTranscribe() { return recogniser != null && (!needsModel() || model != null); }

    /**
     * Transcribes an existing recording. This is the same command the microphone path uses once the clip exists, so
     * a test with a known file proves the recogniser half of the pipeline without a microphone on the machine.
     */
    public String transcribeFile(Path wav) throws Exception {
        if (!canTranscribe()) throw new IllegalStateException(reason);
        return transcribe(wav.toString());
    }

    public boolean available() { return recogniser != null && capture != null; }

    public String mechanism() {
        if (!available()) return "no recogniser";
        String base = new File(recogniser).getName() + " with " + new File(capture).getName();
        return needsModel() && model != null ? base + ", model " + new File(model).getName() : base;
    }

    public String reason() { return reason; }

    /**
     * Records a short clip and returns what was said. Returns an empty string when nothing was recognised, which
     * the caller must treat as "no speech", not as a command.
     */
    public String listenOnce(int seconds) throws Exception {
        if (!available()) throw new IllegalStateException(reason);
        Path wav = Files.createTempFile("ryxo-listen-", ".wav");
        try {
            List<String> captureCmd = new ArrayList<>();
            String captureName = capture.equals("jdk") ? "jdk" : new File(capture).getName();
            if (captureName.equals("jdk")) {
                Microphone.record(wav, seconds);
                return transcribe(wav.toString());
            }
            if (captureName.equals("arecord")) {
                captureCmd.add(capture);
                captureCmd.add("-q");
                captureCmd.add("-d"); captureCmd.add(String.valueOf(seconds));
                captureCmd.add("-f"); captureCmd.add("S16_LE");
                captureCmd.add("-r"); captureCmd.add("16000");
                captureCmd.add("-c"); captureCmd.add("1");
                captureCmd.add(wav.toString());
            } else {
                captureCmd.add(capture);
                captureCmd.add("-q");
                captureCmd.add("-r"); captureCmd.add("16000");
                captureCmd.add("-c"); captureCmd.add("1");
                captureCmd.add("-d"); captureCmd.add(String.valueOf(seconds));
                captureCmd.add(wav.toString());
            }
            Run captured = run(captureCmd, seconds + 10);
            if (captured.code != 0) {
                throw new IllegalStateException("the microphone command failed: " + captured.why());
            }

            return transcribe(wav.toString());
        } finally {
            try { Files.deleteIfExists(wav); } catch (Exception ignored) { }
        }
    }

    private String transcribe(String wavPath) throws Exception {
        List<String> recognise = new ArrayList<>();
        String recName = new File(recogniser).getName();
        recognise.add(recogniser);
        if (recName.equals("vosk-transcriber")) {
            recognise.add("-i"); recognise.add(wavPath);
        } else if (recName.equals("pocketsphinx_continuous")) {
            recognise.add("-infile"); recognise.add(wavPath);
        } else {
            if (model != null) { recognise.add("-m"); recognise.add(model); }
            recognise.add("-f"); recognise.add(wavPath);
            recognise.add("-nt");
        }
        Run result = run(recognise, 60);
        if (result.code != 0) {
            throw new IllegalStateException("the recogniser could not read the recording: " + result.why());
        }
        String out = result.out;
        if (out == null) return "";
        StringBuilder text = new StringBuilder();
        for (String line : out.split("\\R")) {
            String clean = line.trim();
            if (clean.isEmpty() || clean.startsWith("whisper_") || clean.startsWith("main:")
                    || clean.startsWith("system_info") || clean.startsWith("ggml")
                    || clean.contains("read_audio_data") || clean.contains("trying to decode")) continue;
            if (text.length() > 0) text.append(' ');
            text.append(clean);
        }
        return text.toString().trim();
    }

    /** What a recogniser command actually did: its exit status, what it printed, and why it failed if it did. */
    private static final class Run {
        final int code;
        final String out;
        final String err;
        final boolean timedOut;
        Run(int code, String out, String err, boolean timedOut) {
            this.code = code; this.out = out; this.err = err; this.timedOut = timedOut;
        }
        /** The first line of the error stream that says something, for a message a person can act on. */
        String why() {
            if (timedOut) return "the recogniser did not finish in time";
            if (err != null) {
                for (String line : err.split("\\R")) {
                    String t = line.trim();
                    if (t.isEmpty()) continue;
                    if (t.startsWith("whisper_") || t.startsWith("ggml_") || t.startsWith("system_info")
                            || t.startsWith("main:") || t.contains("trying to decode")) continue;
                    return t;
                }
            }
            return "the recogniser exited with status " + code;
        }
    }

    private static Run run(List<String> cmd, int timeoutSeconds) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        // stdout carries the transcript; stderr carries the recogniser's own narration and its errors, which are kept
        // so a failure can be explained instead of being reported as silence.
        pb.redirectErrorStream(false);
        Process p = pb.start();
        String out;
        String err;
        try (var in = p.getInputStream(); var es = p.getErrorStream()) {
            out = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            err = new String(es.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            Log.warn("speech command timed out: " + cmd.get(0));
            return new Run(-1, out, err, true);
        }
        return new Run(p.exitValue(), out, err, false);
    }
}
