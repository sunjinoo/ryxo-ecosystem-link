package com.dsx.voice;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Voice activity detection: where speech starts and stops in a 16-bit mono recording.
 *
 * <p>Energy over short frames, with a noise floor taken from the quietest frames of the clip itself. It reports
 * segments; it never guesses words, and a clip with no speech above the floor reports no segments rather than one
 * long one.
 */
public final class Vad {

    public static final class Segment {
        public final double startSeconds;
        public final double endSeconds;

        Segment(double startSeconds, double endSeconds) {
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
        }

        public double length() { return endSeconds - startSeconds; }

        @Override public String toString() {
            return String.format(java.util.Locale.ROOT, "%.2f-%.2f", startSeconds, endSeconds);
        }
    }

    private static final int FRAME_MS = 20;
    private static final double MIN_SEGMENT_SECONDS = 0.15;
    private static final double HANG_SECONDS = 0.25;

    private Vad() { }

    /** Reads a PCM WAV file and returns the stretches that carry speech. */
    public static List<Segment> segments(Path wav) throws IOException {
        byte[] bytes = Files.readAllBytes(wav);
        if (bytes.length < 44) throw new IOException("the file is too short to be a WAV recording");
        ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int channels = 1;
        int rate = 16000;
        int bits = 16;
        int dataAt = -1;
        int dataLen = 0;
        int at = 12;
        while (at + 8 <= bytes.length) {
            String id = new String(bytes, at, 4, java.nio.charset.StandardCharsets.US_ASCII);
            int size = b.getInt(at + 4);
            if (id.equals("fmt ")) {
                channels = b.getShort(at + 10);
                rate = b.getInt(at + 12);
                bits = b.getShort(at + 22);
            } else if (id.equals("data")) {
                dataAt = at + 8;
                dataLen = Math.min(size, bytes.length - dataAt);
                break;
            }
            at += 8 + size + (size % 2);
        }
        if (dataAt < 0) throw new IOException("the file has no audio data in it");
        if (bits != 16) throw new IOException("only 16-bit recordings are read; this one is " + bits + "-bit");
        int frameSamples = Math.max(1, rate * FRAME_MS / 1000);
        int bytesPerSample = 2 * channels;
        int frames = dataLen / (frameSamples * bytesPerSample);
        double[] energy = new double[frames];
        for (int f = 0; f < frames; f++) {
            double sum = 0;
            int base = dataAt + f * frameSamples * bytesPerSample;
            for (int i = 0; i < frameSamples; i++) {
                int s = b.getShort(base + i * bytesPerSample);
                sum += (double) s * s;
            }
            energy[f] = Math.sqrt(sum / frameSamples);
        }
        if (frames == 0) return List.of();
        double[] sorted = energy.clone();
        java.util.Arrays.sort(sorted);
        double floor = sorted[Math.max(0, (int) (sorted.length * 0.1))];
        double peak = sorted[sorted.length - 1];
        // A clip with no energy at all is silence, not one long segment: 40 is well below quiet speech.
        if (peak < 40) return List.of();
        double threshold = Math.max(floor * 3.0, peak * 0.08);

        List<Segment> out = new ArrayList<>();
        int runStart = -1;
        int lastLoud = -1;
        for (int f = 0; f < frames; f++) {
            if (energy[f] >= threshold) {
                if (runStart < 0) runStart = f;
                lastLoud = f;
            } else if (runStart >= 0 && (f - lastLoud) * FRAME_MS / 1000.0 > HANG_SECONDS) {
                add(out, runStart, lastLoud, rate, frameSamples);
                runStart = -1;
            }
        }
        if (runStart >= 0) add(out, runStart, lastLoud, rate, frameSamples);
        return out;
    }

    private static void add(List<Segment> out, int startFrame, int endFrame, int rate, int frameSamples) {
        double start = (double) startFrame * frameSamples / rate;
        double end = (double) (endFrame + 1) * frameSamples / rate;
        if (end - start >= MIN_SEGMENT_SECONDS) out.add(new Segment(start, end));
    }
}
