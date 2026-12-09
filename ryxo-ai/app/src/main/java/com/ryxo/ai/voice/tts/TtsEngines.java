package com.ryxo.ai.voice.tts;

import com.ryxo.ai.voice.SpeechEngine;

import java.nio.file.Path;

/**
 * Chooses Lisa's voice. The Egyptian model is an option, not a requirement: a person who chose the machine's own voice
 * keeps it even when the Egyptian model is installed, and a person who chose the Egyptian voice gets it when it can
 * start. Only when nobody chose anything does the Egyptian model win, and then only if it can speak.
 */
public final class TtsEngines {

    private TtsEngines() {}

    public static NamaaSpeechEngine namaa(Path modelsRoot) {
        return new NamaaSpeechEngine(new NamaaModelManager(TtsModelManifest.namaa(), modelsRoot));
    }

    public static final String AUTO = "auto";
    public static final String EGYPTIAN = "egyptian";
    public static final String SYSTEM = "system";

    public static SpeechEngine detect(Path modelsRoot) {
        return detect(modelsRoot, AUTO);
    }

    public static SpeechEngine detect(Path modelsRoot, String choice) {
        return choose(choice, namaa(modelsRoot), CommandSpeechEngine.detect());
    }

    /** The rule, kept apart from the two engines so a test can hold it without a machine that has either. */
    public static SpeechEngine choose(String choice, SpeechEngine egyptian, SpeechEngine system) {
        String wanted = choice == null ? AUTO : choice.trim().toLowerCase(java.util.Locale.ROOT);
        if (SYSTEM.equals(wanted)) return system;                 // the person's own answer wins, installed or not
        if (EGYPTIAN.equals(wanted)) return egyptian.available() ? egyptian : system;
        return egyptian != null && egyptian.available() ? egyptian : system;
    }
}
