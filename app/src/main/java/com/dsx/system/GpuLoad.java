package com.dsx.system;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * GPU utilisation, read from whichever route the machine actually offers.
 *
 * <p>Three routes, tried in order: NVIDIA's own query tool, the driver's own counter in sysfs (amdgpu and the newer
 * i915 kernels publish one), and Windows' GPU Engine performance counters. When none of them is present the answer is
 * -1 and the caller shows no load figure at all, rather than a card explaining that it cannot.
 */
public final class GpuLoad {

    private GpuLoad() {
    }

    /** Percent in use, or -1 when this machine exposes no route to it. */
    public static double read() {
        Double nv = nvidia();
        if (nv != null) return nv;
        Double sys = sysfs();
        if (sys != null) return sys;
        Double win = windowsCounters();
        if (win != null) return win;
        return -1;
    }

    /** The route that answered, for the System page. Empty when none did. */
    public static String route() {
        if (nvidia() != null) return "nvidia-smi";
        if (sysfs() != null) return com.dsx.i18n.T.t("the driver's own counter in /sys/class/drm");
        if (windowsCounters() != null) return com.dsx.i18n.T.t("Windows GPU Engine performance counters");
        return "";
    }

    private static Double nvidia() {
        try {
            List<String> cmd = List.of("nvidia-smi", "--query-gpu=utilization.gpu", "--format=csv,noheader,nounits");
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!p.waitFor(4, TimeUnit.SECONDS)) { p.destroyForcibly(); return null; }
            if (p.exitValue() != 0) return null;
            String first = out.strip().split("\\R")[0].trim();
            double v = Double.parseDouble(first);
            return clamp(v);
        } catch (Exception e) {
            return null;
        }
    }

    private static Double sysfs() {
        try (DirectoryStream<Path> cards = Files.newDirectoryStream(Path.of("/sys/class/drm"), "card[0-9]*")) {
            for (Path card : cards) {
                Path busy = card.resolve("device/gpu_busy_percent");
                if (Files.isReadable(busy)) {
                    String v = Files.readString(busy).trim();
                    return clamp(Double.parseDouble(v));
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static Double windowsCounters() {
        if (!System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) return null;
        try {
            // One sample of the per-engine counters; the busiest engine is what a person means by "GPU in use".
            List<String> cmd = List.of("typeperf", "\\GPU Engine(*)\\Utilization Percentage", "-sc", "1");
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!p.waitFor(8, TimeUnit.SECONDS)) { p.destroyForcibly(); return null; }
            if (p.exitValue() != 0) return null;
            double best = -1;
            for (String line : out.split("\\R")) {
                if (!line.startsWith("\"")) continue;
                String[] parts = line.split("\",\"");
                if (parts.length < 2) continue;
                String value = parts[parts.length - 1].replace("\"", "").trim();
                try {
                    best = Math.max(best, Double.parseDouble(value));
                } catch (NumberFormatException ignored) {
                }
            }
            return best < 0 ? null : clamp(best);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return null;
        }
    }

    private static double clamp(double v) {
        if (Double.isNaN(v) || v < 0) return -1;
        return Math.min(100.0, v);
    }
}
