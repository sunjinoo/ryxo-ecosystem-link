package com.dsx.voice;

import com.dsx.core.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Speech through a command line engine that is already installed: espeak-ng or espeak on Linux, say on macOS,
 * and the System.Speech synthesiser that ships with Windows through PowerShell.
 *
 * Nothing is downloaded and nothing is bundled. If the command is not on this machine the engine reports that
 * plainly, and the interface offers the install line instead of a silent failure.
 */
public final class CommandSpeechEngine implements SpeechEngine {

    private enum Kind { ESPEAK, SAY, WINDOWS, NONE }

    private final Kind kind;
    private final String command;
    private final String reason;
    private Process process;

    private CommandSpeechEngine(Kind kind, String command, String reason) {
        this.kind = kind;
        this.command = command;
        this.reason = reason;
    }

    /** Finds the best speech engine on this machine, or an unavailable engine that explains why. */
    public static SpeechEngine detect() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            // System.Speech ships with Windows itself; nothing to install
            return new CommandSpeechEngine(Kind.WINDOWS, "powershell", "");
        }
        if (os.contains("mac")) {
            String say = find("say");
            return say != null
                    ? new CommandSpeechEngine(Kind.SAY, say, "")
                    : new CommandSpeechEngine(Kind.NONE, null, "The macOS speech command (say) was not found.");
        }
        String espeak = find("espeak-ng");
        if (espeak == null) espeak = find("espeak");
        return espeak != null
                ? new CommandSpeechEngine(Kind.ESPEAK, espeak, "")
                : new CommandSpeechEngine(Kind.NONE, null,
                        "No speech engine is installed on this machine. Install espeak-ng (for example"
                                + " 'sudo apt install espeak-ng') and Lisa will be able to speak.");
    }

    private static String find(String name) {
        String path = System.getenv("PATH");
        if (path == null) return null;
        for (String dir : path.split(File.pathSeparator)) {
            File f = new File(dir, name);
            if (f.isFile() && f.canExecute()) return f.getAbsolutePath();
        }
        return null;
    }

    @Override public boolean available() { return kind != Kind.NONE; }

    @Override public String mechanism() {
        switch (kind) {
            case ESPEAK: return "espeak-ng / espeak (" + command + ")";
            case SAY: return "macOS say (" + command + ")";
            case WINDOWS: return "Windows System.Speech through PowerShell";
            default: return "no speech engine";
        }
    }

    @Override public String reason() { return reason; }

    @Override
    public void speak(String text, VoiceProfile profile, String languageCode) throws Exception {
        if (!available()) throw new IllegalStateException(reason);
        List<String> cmd = new ArrayList<>();
        switch (kind) {
            case ESPEAK:
                cmd.add(command);
                cmd.add("-s"); cmd.add(String.valueOf(profile.wordsPerMinute));
                cmd.add("-p"); cmd.add(String.valueOf(profile.pitch));
                cmd.add("-v"); cmd.add(languageCode != null && languageCode.startsWith("ar") ? "ar" : "en");
                cmd.add(text);
                break;
            case SAY:
                cmd.add(command);
                cmd.add("-r"); cmd.add(String.valueOf(profile.wordsPerMinute));
                cmd.add(text);
                break;
            case WINDOWS:
                // rate is -10..10 in System.Speech; map 120-200 wpm onto that scale
                int rate = Math.max(-10, Math.min(10, Math.round((profile.wordsPerMinute - 160) / 12f)));
                cmd.add(command);
                cmd.add("-NoProfile");
                cmd.add("-Command");
                cmd.add("Add-Type -AssemblyName System.Speech;"
                        + "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer;"
                        + "$s.Rate = " + rate + ";"
                        + "$s.Volume = 100;"
                        + "$s.Speak([Console]::In.ReadToEnd())");
                break;
            default:
                throw new IllegalStateException(reason);
        }
        stop();
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        process = pb.start();
        if (kind == Kind.WINDOWS) {
            try (var in = process.getOutputStream()) {
                in.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        Log.info("speaking through " + mechanism() + " with voice " + profile.id);
    }

    @Override
    public void stop() {
        if (process != null && process.isAlive()) {
            process.destroy();
        }
        process = null;
    }

    @Override
    public boolean speaking() { return process != null && process.isAlive(); }
}
