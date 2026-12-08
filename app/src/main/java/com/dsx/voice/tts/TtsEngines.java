package com.dsx.voice.tts;

import com.dsx.voice.CommandSpeechEngine;
import com.dsx.voice.SpeechEngine;

/** Chooses Lisa's speaking engine: NAMAA when it is installed and can start, the operating system voice otherwise. */
public final class TtsEngines {

    private TtsEngines() {
    }

    public static NamaaSpeechEngine namaa() {
        return new NamaaSpeechEngine(new NamaaModelManager(TtsModelManifest.namaa()));
    }

    public static SpeechEngine detect() {
        NamaaSpeechEngine namaa = namaa();
        if (namaa.available()) return namaa;
        return CommandSpeechEngine.detect();
    }
}
