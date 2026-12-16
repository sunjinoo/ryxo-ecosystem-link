package com.dsx.desktop;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Real playback spectrum for the audio visualizer.
 *
 * It records a very short burst of what the machine is actually playing, through the system's own monitor source
 * (the loopback of the output device), runs an FFT over it and returns band magnitudes. Nothing is written to disk,
 * nothing is uploaded, and no music file is opened or altered.
 *
 * When the platform cannot supply playback data the class says so, and the visualizer draws a flat line with that
 * reason instead of animating something that only looks like it reacts to music.
 */
public final class AudioSpectrum {

    public static final int BANDS = 24;
    private static final int SAMPLES = 2048;
    private static final int RATE = 16000;

    private final String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
    private volatile String failure = "";
    private volatile boolean probed;

    public String mechanism() {
        if (os.contains("linux")) return "PulseAudio/PipeWire";
        return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NOTHING_RUNNING,
                "no playback capture on this system");
    }

    /** Empty when playback data can be read on this machine. */
    public String reason() {
        if (os.contains("win")) {
            return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NOT_IN_VERSION,
                    "Reading the playback stream needs a Windows audio capture interface this build does not include.");
        }
        if (os.contains("mac")) {
            return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NOT_IN_VERSION,
                    "Reading the playback stream needs a loopback device this build does not include.");
        }
        if (!os.contains("linux")) return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.UNKNOWN,
                "This system cannot supply playback data to the visualizer.");
        if (!has("parec")) return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.TOOL_MISSING,
                "parec is not installed, so the visualizer has no playback data to read.");
        if (!probed) read();
        return failure;
    }

    public boolean available() { return reason().isEmpty(); }

    /**
     * One short burst of the current playback, as {@link #BANDS} magnitudes between 0 and 1. Returns null when no
     * playback data is available, and sets {@link #reason()}.
     */
    public double[] read() {
        if (!os.contains("linux")) { probed = true; failure = reason(); return null; }
        if (!has("parec")) { probed = true; failure = "parec is not installed, so the visualizer has no playback data to read."; return null; }
        for (String device : new String[]{"@DEFAULT_MONITOR@", null}) {
            double[] bands = capture(device);
            if (bands != null) {
                probed = true;
                failure = "";
                return bands;
            }
        }
        probed = true;
        if (failure.isEmpty()) {
            failure = "Nothing is playing right now, so the visualizer has no data to draw.";
        }
        return null;
    }

    private double[] capture(String device) {
        List<String> cmd = new ArrayList<>(List.of("parec", "--format=s16le", "--rate=" + RATE, "--channels=1",
                "--latency-msec=30", "--raw"));
        if (device != null) cmd.add("-d");
        if (device != null) cmd.add(device);
        Process p = null;
        try {
            p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            InputStream in = p.getInputStream();
            byte[] buf = new byte[SAMPLES * 2];
            int read = 0;
            long deadline = System.currentTimeMillis() + 1500;
            while (read < buf.length && System.currentTimeMillis() < deadline) {
                int n = in.read(buf, read, buf.length - read);
                if (n < 0) break;
                read += n;
            }
            if (read < buf.length / 2) {
                failure = "No playback was captured from the system output.";
                return null;
            }
            return bands(buf, read);
        } catch (Exception e) {
            failure = "Playback capture failed: " + e.getMessage();
            return null;
        } finally {
            if (p != null) {
                p.destroyForcibly();
                try { p.waitFor(500, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }
        }
    }

    /** Hann window, FFT, then log-spaced bands. Silence returns all zeros, which the caller draws as a flat line. */
    static double[] bands(byte[] pcm, int bytes) {
        int n = SAMPLES;
        double[] re = new double[n];
        double[] im = new double[n];
        int usable = Math.min(bytes / 2, n);
        for (int i = 0; i < usable; i++) {
            int lo = pcm[i * 2] & 0xff;
            int hi = pcm[i * 2 + 1];
            short s = (short) ((hi << 8) | lo);
            double w = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (usable - 1.0));
            re[i] = s / 32768.0 * w;
        }
        fft(re, im);
        double[] mag = new double[n / 2];
        for (int i = 1; i < n / 2; i++) mag[i] = Math.sqrt(re[i] * re[i] + im[i] * im[i]);
        double[] out = new double[BANDS];
        double minHz = 40;
        double maxHz = Math.min(8000, RATE / 2.0);
        for (int b = 0; b < BANDS; b++) {
            double f0 = minHz * Math.pow(maxHz / minHz, b / (double) BANDS);
            double f1 = minHz * Math.pow(maxHz / minHz, (b + 1) / (double) BANDS);
            int i0 = Math.max(1, (int) (f0 / (RATE / (double) n)));
            int i1 = Math.min(mag.length - 1, Math.max(i0, (int) (f1 / (RATE / (double) n))));
            double sum = 0;
            for (int i = i0; i <= i1; i++) sum += mag[i];
            double avg = sum / Math.max(1, i1 - i0 + 1);
            double db = 20 * Math.log10(avg + 1e-9);
            double norm = (db + 70) / 70.0;
            out[b] = Math.max(0, Math.min(1, norm));
        }
        return out;
    }

    /** In-place iterative radix-2 FFT. */
    static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2 * Math.PI / len;
            double wr = Math.cos(ang);
            double wi = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double cr = 1, ci = 0;
                for (int k = 0; k < len / 2; k++) {
                    double ur = re[i + k], ui = im[i + k];
                    double vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci;
                    double vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr;
                    re[i + k] = ur + vr;
                    im[i + k] = ui + vi;
                    re[i + k + len / 2] = ur - vr;
                    im[i + k + len / 2] = ui - vi;
                    double ncr = cr * wr - ci * wi;
                    ci = cr * wi + ci * wr;
                    cr = ncr;
                }
            }
        }
    }

    private static boolean has(String binary) {
        String path = System.getenv("PATH");
        if (path == null) return false;
        for (String dir : path.split(File.pathSeparator)) {
            File f = new File(dir, binary);
            if (f.isFile() && f.canExecute()) return true;
        }
        return false;
    }
}
