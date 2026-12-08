package com.dsx.voice.tts;

import com.dsx.voice.SpeechEngine;
import com.dsx.voice.VoiceProfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Lisa speaking through NAMAA-Egyptian-TTS, locally.
 *
 * <p>This is an adapter, not the engine: it starts a Python worker that holds the model, asks it for one piece of
 * text at a time, and plays the WAV it returns. Nothing here knows how Chatterbox works, so a different engine can
 * take its place behind the same {@link SpeechEngine} interface without the chat page changing.
 *
 * <p>Every failure is reported as a failure with its reason - no model, no Python, a worker that exits with an
 * error - and never as silence that looks like success.
 */
public final class NamaaSpeechEngine implements SpeechEngine {

    private final NamaaModelManager manager;
    private final String pythonOverride;
    private volatile Process worker;
    private volatile Process player;
    private volatile boolean speaking;
    private volatile String lastError = "";
    private volatile String lastMechanism = "";

    public NamaaSpeechEngine(NamaaModelManager manager) {
        this(manager, System.getenv("DSX_PYTHON"));
    }

    public NamaaSpeechEngine(NamaaModelManager manager, String pythonOverride) {
        this.manager = manager;
        this.pythonOverride = pythonOverride;
    }

    public NamaaModelManager manager() {
        return manager;
    }

    /**
     * The interpreter that ships inside the application, if there is one. A user who installs RYXO must never be
     * told to install Python, so the bundled interpreter is tried before anything the machine happens to have.
     */
    public static Path bundledPython() {
        String home = System.getProperty("ryxo.home", "");
        java.util.List<Path> homes = new java.util.ArrayList<>();
        if (!home.isBlank()) homes.add(Path.of(home));
        try {
            java.net.URL url = NamaaSpeechEngine.class.getProtectionDomain().getCodeSource().getLocation();
            Path jar = Path.of(url.toURI());
            // <app>/lib/ryxo.jar -> <app>, and <app>/classes -> <app>
            Path base = Files.isDirectory(jar) ? jar : jar.getParent();
            if (base != null && base.getParent() != null) homes.add(base.getParent());
        } catch (Exception ignored) {
            // no code source: the property or nothing
        }
        for (Path h : homes) {
            for (String rel : new String[]{"python/python.exe", "python/bin/python3", "python/bin/python",
                                           "runtime-python/python.exe", "runtime-python/bin/python3"}) {
                Path candidate = h.resolve(rel);
                if (Files.isExecutable(candidate)) return candidate;
            }
        }
        return null;
    }

    /** The Python this engine will use, or null when none was found. */
    public Path python() {
        if (pythonOverride != null && !pythonOverride.isBlank()) {
            Path p = Path.of(pythonOverride);
            if (Files.isExecutable(p)) return p;
        }
        Path bundled = bundledPython();
        if (bundled != null) return bundled;
        Path venv = manager.folder().resolve("venv").resolve("bin").resolve("python");
        if (Files.isExecutable(venv)) return venv;
        Path venvWin = manager.folder().resolve("venv").resolve("Scripts").resolve("python.exe");
        if (Files.isExecutable(venvWin)) return venvWin;
        for (String name : new String[]{"python3", "python"}) {
            Path found = which(name);
            if (found != null) return found;
        }
        return null;
    }

    @Override
    public boolean available() {
        return manager.installed() && python() != null;
    }

    @Override
    public String mechanism() {
        if (!lastMechanism.isEmpty()) return lastMechanism;
        Path py = python();
        return "NAMAA-Egyptian-TTS, locally" + (py == null ? "" : " (" + py.getFileName() + ")");
    }

    @Override
    public String reason() {
        if (!lastError.isEmpty()) return lastError;
        List<String> problems = manager.verify();
        if (!problems.isEmpty()) return String.join("; ", problems);
        if (python() == null) {
            return "The interpreter that ships with RYXO was not found, so the NAMAA engine cannot start. "
                    + "Reinstall RYXO, or point DSX_PYTHON at a Python 3.10 or newer.";
        }
        return "";
    }

    @Override
    public void speak(String text, VoiceProfile profile, String languageCode) throws Exception {
        if (!available()) throw new IOException(reason());
        List<String> parts = ArabicTextNormalizer.chunks(text, 220);
        if (parts.isEmpty()) return;
        lastError = "";
        speaking = true;
        Thread t = new Thread(() -> run(parts), "ryxo-namaa-speech");
        t.setDaemon(true);
        t.start();
    }

    private void run(List<String> parts) {
        Path script;
        try {
            script = workerScript();
        } catch (IOException e) {
            lastError = "the NAMAA worker script could not be written: " + e.getMessage();
            speaking = false;
            return;
        }
        for (String part : parts) {
            if (!speaking) break;
            Path wav;
            try {
                wav = synthesize(script, part);
            } catch (Exception e) {
                lastError = "NAMAA could not generate speech: " + e.getMessage();
                speaking = false;
                return;
            }
            try {
                play(wav);
            } catch (Exception e) {
                lastError = "the generated audio could not be played: " + e.getMessage();
                speaking = false;
                return;
            }
        }
        speaking = false;
    }

    private Path synthesize(Path script, String text) throws Exception {
        Path out = Files.createTempFile("ryxo-namaa-", ".wav");
        Files.deleteIfExists(out);
        Path py = python();
        if (py == null) throw new IOException("Python was not found");
        List<String> cmd = new ArrayList<>();
        cmd.add(py.toString());
        cmd.add(script.toString());
        cmd.add("--model");
        cmd.add(manager.folder().toString());
        cmd.add("--out");
        cmd.add(out.toString());
        cmd.add("--text");
        cmd.add(text);
        ProcessBuilder pb = new ProcessBuilder(cmd);
        // the model is local: nothing here may reach the network
        pb.environment().put("HF_HUB_OFFLINE", "1");
        pb.environment().put("TRANSFORMERS_OFFLINE", "1");
        pb.redirectErrorStream(true);
        Process p = pb.start();
        worker = p;
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        boolean done = p.waitFor(10, TimeUnit.MINUTES);
        if (!done) {
            p.destroyForcibly();
            throw new IOException("the worker did not finish within ten minutes");
        }
        if (p.exitValue() != 0) {
            String line = output.strip();
            throw new IOException(line.isEmpty() ? "the worker exited with " + p.exitValue() : line);
        }
        if (!Files.isRegularFile(out) || Files.size(out) < 1000) {
            throw new IOException("the worker returned no audio");
        }
        lastMechanism = "NAMAA-Egyptian-TTS, locally (" + output.strip().split("\n")[0] + ")";
        return out;
    }

    private void play(Path wav) throws Exception {
        List<String> cmd = playerCommand(wav);
        if (cmd == null) throw new IOException("no audio player was found on this machine");
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        player = p;
        p.getInputStream().readAllBytes();
        p.waitFor(5, TimeUnit.MINUTES);
    }

    private static List<String> playerCommand(Path wav) {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("mac")) {
            Path afplay = which("afplay");
            if (afplay != null) return List.of(afplay.toString(), wav.toString());
        } else if (os.contains("win")) {
            return List.of("powershell", "-NoProfile", "-Command",
                    "(New-Object Media.SoundPlayer '" + wav.toString().replace("'", "''") + "').PlaySync();");
        }
        for (String name : new String[]{"paplay", "aplay", "ffplay", "play"}) {
            Path p = which(name);
            if (p == null) continue;
            if (name.equals("ffplay")) return List.of(p.toString(), "-nodisp", "-autoexit", "-loglevel", "quiet", wav.toString());
            return List.of(p.toString(), wav.toString());
        }
        return null;
    }

    @Override
    public void stop() {
        speaking = false;
        Process w = worker;
        if (w != null) w.destroyForcibly();
        Process p = player;
        if (p != null) p.destroyForcibly();
        worker = null;
        player = null;
    }

    @Override
    public boolean speaking() {
        return speaking;
    }

    /** The last thing that went wrong, in plain words. */
    public String lastError() {
        return lastError;
    }

    /** Writes the Python worker next to the model and returns it. */
    public Path workerScript() throws IOException {
        Path dir = manager.folder();
        Files.createDirectories(dir);
        Path script = dir.resolve("namaa_worker.py");
        String body = WORKER;
        if (!Files.isRegularFile(script) || !Files.readString(script, StandardCharsets.UTF_8).equals(body)) {
            Files.writeString(script, body, StandardCharsets.UTF_8);
        }
        return script;
    }

    /** The worker itself. It holds the model, generates one piece of text, and reports what it did as JSON. */
    static final String WORKER = """
            import argparse, json, sys, time
            import numpy as np

            def main():
                ap = argparse.ArgumentParser()
                ap.add_argument("--model", required=True)
                ap.add_argument("--out", required=True)
                ap.add_argument("--text", required=True)
                ap.add_argument("--ref")
                a = ap.parse_args()
                started = time.time()
                try:
                    import torchaudio as ta
                    from chatterbox import mtl_tts
                except Exception as e:
                    print(json.dumps({"ok": False, "error": "the chatterbox runtime is not importable: %s" % e}))
                    return 1
                try:
                    # the folder already holds the Egyptian transformer under the multilingual default name,
                    # so this loads the fine-tune from disk with no network fetch
                    model = mtl_tts.ChatterboxMultilingualTTS.from_local(a.model, device="cpu")
                except Exception as e:
                    print(json.dumps({"ok": False, "error": "the model could not be loaded: %s" % e}))
                    return 1
                try:
                    kwargs = {"language_id": "ar"}
                    if a.ref:
                        kwargs["audio_prompt_path"] = a.ref
                    wav = model.generate(a.text, **kwargs)
                    ta.save(a.out, wav, model.sr)
                except Exception as e:
                    print(json.dumps({"ok": False, "error": "generation failed: %s" % e}))
                    return 1
                print(json.dumps({"ok": True, "sampleRate": int(model.sr),
                                  "seconds": round(time.time() - started, 2)}))
                return 0

            if __name__ == "__main__":
                sys.exit(main())
            """;

    static Path which(String command) {
        String path = System.getenv("PATH");
        if (path == null) return null;
        String exe = System.getProperty("os.name", "").toLowerCase().contains("win") ? command + ".exe" : command;
        for (String dir : path.split(java.io.File.pathSeparator)) {
            if (dir.isBlank()) continue;
            Path p = Path.of(dir, exe);
            if (Files.isExecutable(p)) return p;
        }
        return null;
    }
}
