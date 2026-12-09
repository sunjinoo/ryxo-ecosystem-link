package com.ryxo.ai.test;

import com.ryxo.ai.voice.tts.NamaaModelManager;
import com.ryxo.ai.voice.tts.NamaaSpeechEngine;
import com.ryxo.ai.voice.tts.TtsEngines;
import com.ryxo.ai.voice.tts.TtsModelManifest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Makes one spoken sample of the Egyptian voice through the app's own path, so a person can hear it instead of reading
 * about it. Runs anywhere with enough memory: the model files are downloaded and verified by the same code the app uses,
 * and the sentence goes through the same engine the app speaks with.
 *
 * <p>Arguments: models folder, output folder, the sentence. Writes one WAV and prints its path. It refuses, with the
 * engine's own reason, when the machine cannot run the voice.
 */
public final class VoiceSample {

    private VoiceSample() { }

    public static void main(String[] args) throws Exception {
        Path models = Paths.get(args.length > 0 && !args[0].isEmpty() ? args[0] : "voice-models");
        Path out = Paths.get(args.length > 1 && !args[1].isEmpty() ? args[1] : "voice-samples");
        String sentence = args.length > 2 && !args[2].isEmpty()
                ? args[2] : "أهلاً بيك، أنا ليزا. أقدر أساعدك في أي حاجة على الجهاز ده، من غير إنترنت.";
        Files.createDirectories(out);

        NamaaModelManager manager = new NamaaModelManager(TtsModelManifest.namaa(), models);
        if (!manager.installed()) {
            System.out.println("downloading the Egyptian voice files");
            boolean ok = manager.download((name, done, total, speed) -> {
                if (total > 0 && done == total) System.out.println("  " + name + " complete");
            });
            System.out.println("download finished: " + ok);
        }
        System.out.println("files verified: " + (manager.installed() ? "yes" : "no, " + manager.verify()));

        NamaaSpeechEngine engine = TtsEngines.namaa(models);
        System.out.println("engine: " + engine.mechanism());
        if (!engine.available()) {
            System.out.println("this machine cannot speak with the Egyptian voice: " + engine.reason());
            return;
        }
        byte[] wav = engine.wav(sentence, null, "ar");
        Path file = out.resolve("egyptian-voice.wav");
        Files.write(file, wav);
        System.out.println("wrote " + file.toAbsolutePath() + " (" + wav.length + " bytes)");
    }
}
