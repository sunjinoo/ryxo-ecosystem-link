package com.dsx.tools;

import com.dsx.voice.RecognitionEngine;
import com.dsx.voice.WakeWord;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The speech path, proved with real files: a recogniser, a model, a recording, and the wake word over the text. */
public final class SpeechTest {

    private static int checks;
    private static int failed;

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL  " + what); }
        else System.out.println("PASS  " + what);
    }

    public static void main(String[] args) throws Exception {
        String bin = System.getenv().getOrDefault("RYXO_WHISPER_BIN",
                System.getProperty("user.home") + "/../downloads/whisper-src/build/bin/whisper-cli");
        Path cli = Path.of("/downloads/whisper-src/build/bin/whisper-cli");
        Path model = Path.of("/downloads/models/ggml-tiny.bin");
        Path wav = Path.of("/downloads/whisper-src/samples/jfk.wav");
        if (!Files.isExecutable(cli)) cli = Path.of(bin);

        // 1. the wake word, which needs no audio at all
        List<String> phrases = List.of("Lisa", "Alex", "Admin", "hey lisa");
        WakeWord.Hit hit = WakeWord.match("Hey Lisa, open settings.", phrases);
        check("a wake word is heard and the command after it is kept",
                hit != null && hit.command.equals("open settings"));
        check("the earliest phrase wins over a later one",
                WakeWord.match("hey lisa, alex said hello", phrases) != null
                        && WakeWord.match("hey lisa, alex said hello", phrases).phrase.equals("hey lisa"));
        check("a phrase inside another word is not a wake word",
                WakeWord.match("polisa is not a name", phrases) == null);
        check("no wake word in ordinary speech",
                WakeWord.match("what is a desktop theme", phrases) == null);
        WakeWord.Hit arabic = WakeWord.match("يا ليزا افتح الإعدادات", List.of("ليزا", "اليكس"));
        check("the Arabic wake word is heard", arabic != null && !arabic.command.isBlank());
        check("a wake word with nothing after it is still a wake word",
                WakeWord.match("hey lisa", phrases) != null && WakeWord.match("hey lisa", phrases).command.isEmpty());

        // 2. the recogniser itself, on a real recording
        if (!Files.isExecutable(cli) || !Files.isRegularFile(model) || !Files.isRegularFile(wav)) {
            System.out.println("SKIP  no recogniser, model or recording on this machine, so transcription was not run");
        } else {
            RecognitionEngine rec = RecognitionEngine.forFiles(cli.toString(), model.toString());
            check("a recogniser with a model can transcribe", rec.canTranscribe());
            long t0 = System.nanoTime();
            String text = rec.transcribeFile(wav);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            System.out.println("      transcript (" + ms + " ms): " + text);
            check("the transcript is the words in the recording",
                    text.toLowerCase().contains("country") && text.toLowerCase().contains("ask not"));
            WakeWord.Hit fromAudio = WakeWord.match(text, phrases);
            check("a recording with no wake word does not wake her", fromAudio == null);
            RecognitionEngine withoutModel = RecognitionEngine.forFiles(cli.toString(), null);
            boolean refused = false;
            try { withoutModel.transcribeFile(wav); } catch (IllegalStateException e) { refused = true; }
            check("a recogniser with no model refuses instead of guessing",
                    !withoutModel.canTranscribe() && refused);
        }

        System.out.println("SpeechTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
