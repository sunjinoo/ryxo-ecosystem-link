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

    private RecognitionEngine(String recogniser, String capture, String reason) {
        this.recogniser = recogniser;
        this.capture = capture;
        this.reason = reason;
    }

    public static RecognitionEngine detect() {
        String whisper = firstOnPath("whisper-cli", "whisper-cpp", "main", "whisper");
        String vosk = firstOnPath("vosk-transcriber");
        String pocketsphinx = firstOnPath("pocketsphinx_continuous");
        String rec = whisper != null ? whisper : vosk != null ? vosk : pocketsphinx;
        String capture = firstOnPath("arecord", "rec", "sox");
        if (rec == null) {
            return new RecognitionEngine(null, capture,
                    "No local speech recogniser is installed, so the microphone stays off. Install whisper.cpp"
                            + " (whisper-cli), vosk-transcriber or pocketsphinx to enable spoken commands.");
        }
        if (capture == null) {
            return new RecognitionEngine(rec, null,
                    "A recogniser was found but nothing on this machine can capture audio (arecord, rec or sox),"
                            + " so the microphone stays off.");
        }
        return new RecognitionEngine(rec, capture, "");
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

    public boolean available() { return recogniser != null && capture != null; }

    public String mechanism() {
        return available() ? new File(recogniser).getName() + " with " + new File(capture).getName() : "no recogniser";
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
            String captureName = new File(capture).getName();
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
            run(captureCmd, seconds + 10);

            List<String> recognise = new ArrayList<>();
            String recName = new File(recogniser).getName();
            recognise.add(recogniser);
            if (recName.equals("vosk-transcriber")) {
                recognise.add("-i"); recognise.add(wav.toString());
            } else if (recName.equals("pocketsphinx_continuous")) {
                recognise.add("-infile"); recognise.add(wav.toString());
            } else {
                recognise.add("-f"); recognise.add(wav.toString());
                recognise.add("-nt");
            }
            String out = run(recognise, 60);
            return out == null ? "" : out.trim();
        } finally {
            try { Files.deleteIfExists(wav); } catch (Exception ignored) { }
        }
    }

    private static String run(List<String> cmd, int timeoutSeconds) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String out;
        try (var in = p.getInputStream()) {
            out = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            Log.warn("speech command timed out: " + cmd.get(0));
            return "";
        }
        return out;
    }
}
