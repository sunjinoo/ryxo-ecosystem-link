package com.dsx.voice;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Recording through the JDK's own audio input, so no external capture program is needed.
 *
 * <p>Whisper wants 16 kHz mono 16-bit, so that is what is asked for. When no capture device exists the reason names
 * what was actually found, and recording throws instead of returning a silent file that would look like "no speech".
 */
public final class Microphone {

    private Microphone() { }

    /** Every capture device the runtime can see, by name. Empty means this machine cannot record. */
    public static List<String> devices() {
        List<String> out = new ArrayList<>();
        AudioFormat format = format();
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
            Mixer mixer = AudioSystem.getMixer(mi);
            if (mixer.isLineSupported(info)) out.add(mi.getName());
        }
        return out;
    }

    public static boolean available() { return !devices().isEmpty(); }

    /** The reason no recording can be made, naming what the runtime reported. Empty when a device exists. */
    public static String reason() {
        List<String> found = devices();
        if (!found.isEmpty()) return "";
        int mixers = AudioSystem.getMixerInfo().length;
        return "No microphone is available to this program: the runtime reports " + mixers
                + " audio mixer(s) and none of them offers a 16 kHz mono capture line."
                + (mixers == 0 ? " This machine has no audio device at all." : "");
    }

    public static AudioFormat format() {
        return new AudioFormat(16000f, 16, 1, true, false);
    }

    /**
     * Records up to {@code seconds} of audio and stops early once speech has been heard and then gone quiet.
     * Returns the WAV file; the caller deletes it.
     */
    public static Path record(Path wav, int seconds) throws Exception {
        if (!available()) throw new IllegalStateException(reason());
        AudioFormat format = format();
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        TargetDataLine line = (TargetDataLine) AudioSystem.getLine(info);
        line.open(format);
        line.start();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[3200];   // 100 ms at 16 kHz mono 16-bit
        long deadline = System.currentTimeMillis() + seconds * 1000L;
        boolean heardSpeech = false;
        long quietSince = 0;
        try {
            while (System.currentTimeMillis() < deadline) {
                int n = line.read(chunk, 0, chunk.length);
                if (n <= 0) break;
                buffer.write(chunk, 0, n);
                boolean loud = loudEnough(chunk, n);
                if (loud) { heardSpeech = true; quietSince = 0; }
                else if (heardSpeech) {
                    if (quietSince == 0) quietSince = System.currentTimeMillis();
                    else if (System.currentTimeMillis() - quietSince > 700) break;
                }
            }
        } finally {
            line.stop();
            line.close();
        }
        byte[] pcm = buffer.toByteArray();
        AudioInputStream ais = new AudioInputStream(new ByteArrayInputStream(pcm), format, pcm.length / format.getFrameSize());
        File f = wav.toFile();
        AudioSystem.write(ais, AudioFileFormat.Type.WAVE, f);
        return wav;
    }

    private static boolean loudEnough(byte[] chunk, int n) {
        double sum = 0;
        int samples = 0;
        for (int i = 0; i + 1 < n; i += 2) {
            int s = (short) ((chunk[i] & 0xff) | (chunk[i + 1] << 8));
            sum += (double) s * s;
            samples++;
        }
        if (samples == 0) return false;
        return Math.sqrt(sum / samples) > 300;
    }
}
