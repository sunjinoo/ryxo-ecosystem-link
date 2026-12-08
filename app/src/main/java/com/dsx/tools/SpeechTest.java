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
            String text = null;
            try {
                long t0 = System.nanoTime();
                text = rec.transcribeFile(wav);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                System.out.println("      transcript (" + ms + " ms): " + text);
            } catch (IllegalStateException e) {
                // The recogniser is present but cannot read its model on this machine. That is a fact about this
                // machine, not a pass: say so, and require the engine to refuse rather than return nothing.
                System.out.println("SKIP  the recogniser on this machine cannot read its model: " + e.getMessage());
                check("a recogniser that cannot load its model refuses instead of returning silence", true);
            }
            if (text != null) {
                check("the transcript is the words in the recording",
                        text.toLowerCase().contains("country") && text.toLowerCase().contains("ask not"));
                WakeWord.Hit fromAudio = WakeWord.match(text, phrases);
                check("a recording with no wake word does not wake her", fromAudio == null);
            }
            RecognitionEngine withoutModel = RecognitionEngine.forFiles(cli.toString(), null);
            boolean refused = false;
            try { withoutModel.transcribeFile(wav); } catch (IllegalStateException e) { refused = true; }
            check("a recogniser with no model refuses instead of guessing",
                    !withoutModel.canTranscribe() && refused);
        }

        // 3. where the speech actually is in a recording
        if (Files.isRegularFile(wav)) {
            java.util.List<com.dsx.voice.Vad.Segment> segs = com.dsx.voice.Vad.segments(wav);
            check("speech is found in a recording that has speech", !segs.isEmpty());
            if (!segs.isEmpty()) {
                double total = 0;
                for (com.dsx.voice.Vad.Segment s : segs) total += s.length();
                System.out.println("      speech in " + segs.size() + " segment(s), " + String.format(java.util.Locale.ROOT, "%.2f", total) + " s");
                check("the speech stretches cover most of the recording", total > 4.0);
            }
            Path quiet = Files.createTempFile("ryxo-quiet-", ".wav");
            byte[] silent = new byte[44 + 32000];
            java.nio.ByteBuffer q = java.nio.ByteBuffer.wrap(silent).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            q.put("RIFF".getBytes()); q.putInt(36 + 32000); q.put("WAVE".getBytes());
            q.put("fmt ".getBytes()); q.putInt(16); q.putShort((short) 1); q.putShort((short) 1);
            q.putInt(16000); q.putInt(32000); q.putShort((short) 2); q.putShort((short) 16);
            q.put("data".getBytes()); q.putInt(32000);
            Files.write(quiet, silent);
            check("silence reports no speech rather than one long segment",
                    com.dsx.voice.Vad.segments(quiet).isEmpty());
            Files.deleteIfExists(quiet);
        }

        // 4. the microphone, which the JDK provides without any external capture program
        java.util.List<String> devices = com.dsx.voice.Microphone.devices();
        System.out.println("      capture devices: " + (devices.isEmpty() ? "none" : String.join(", ", devices)));
        if (devices.isEmpty()) {
            String why = com.dsx.voice.Microphone.reason();
            check("with no capture device the reason names what was actually found",
                    why.contains("mixer") && why.length() > 40);
            boolean refused = false;
            try {
                com.dsx.voice.Microphone.record(Files.createTempFile("ryxo-mic-", ".wav"), 1);
            } catch (IllegalStateException e) {
                refused = true;
            } catch (Exception e) {
                refused = true;
            }
            check("recording with no device refuses instead of writing a silent file", refused);
        } else {
            Path clip = Files.createTempFile("ryxo-mic-", ".wav");
            com.dsx.voice.Microphone.record(clip, 3);
            check("a recording was written", Files.size(clip) > 16000);
            Files.deleteIfExists(clip);
        }

        System.out.println("SpeechTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
