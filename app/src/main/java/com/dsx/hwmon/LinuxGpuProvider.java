package com.dsx.hwmon;

import com.dsx.core.PlatformInfo;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorProvider;

import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The graphics card as the Linux kernel describes it, for the drivers that publish a counter of their own.
 *
 * <p>amdgpu publishes the percentage of time the GPU was busy, the video memory in use, and the clock table it is
 * currently running from; i915 and xe publish the current frequency. These are the driver's own numbers, read from
 * the files the driver creates for exactly this purpose, so nothing here is inferred from another figure.
 *
 * <p>A card whose driver publishes none of it contributes nothing, and the metric is then reported by whichever other
 * source can answer it or as NOT SUPPORTED with the driver's name in the reason.
 */
public final class LinuxGpuProvider implements SensorProvider {

    private static final Path DRM = Path.of("/sys/class/drm");

    @Override public String id() { return "linux-drm"; }

    @Override public String describe() {
        return "kernel graphics counters";
    }

    /** This source is a Linux interface: on any other platform it was never an option, so it is not asked. */
    @Override public boolean applies() { return PlatformInfo.LINUX; }

    @Override public boolean available() {
        return PlatformInfo.LINUX && Files.isDirectory(DRM);
    }

    @Override public String unavailableReason() {
        if (!PlatformInfo.LINUX) return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NO_SENSOR,
                "the kernel graphics counters are not present on this system");
        return com.dsx.i18n.T.fmt("{0} does not exist on this system", DRM);
    }

    @Override
    public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (!available()) return out;
        for (Path card : cards()) {
            Path device = card.resolve("device");
            Double busy = number(device.resolve("gpu_busy_percent"));
            if (busy != null) out.add(Reading.measured("gpu.load", busy, "%", "sysfs " + device.resolve("gpu_busy_percent")));

            Double vramUsed = number(device.resolve("mem_info_vram_used"));
            Double vramTotal = number(device.resolve("mem_info_vram_total"));
            if (vramUsed != null) out.add(Reading.measured("gpu.mem.used", vramUsed, "B", "sysfs " + device.resolve("mem_info_vram_used")));
            if (vramTotal != null) out.add(Reading.measured("gpu.mem.total", vramTotal, "B", "sysfs " + device.resolve("mem_info_vram_total")));

            Double clock = currentClock(device.resolve("pp_dpm_sclk"));
            if (clock == null) clock = number(card.resolve("gt_cur_freq_mhz"));
            if (clock != null) out.add(Reading.measured("gpu.clock", clock, "MHz", "sysfs clock table of " + card.getFileName()));

            Double memClock = currentClock(device.resolve("pp_dpm_mclk"));
            if (memClock != null) out.add(Reading.measured("gpu.mem.clock", memClock, "MHz", "sysfs memory clock table of " + card.getFileName()));

            Double fan = fanRpm(device);
            if (fan != null) out.add(Reading.measured("gpu.fan.rpm", fan, "RPM", "sysfs fan1_input of " + card.getFileName()));
        }
        return out;
    }

    private static List<Path> cards() {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> s = Files.newDirectoryStream(DRM, "card[0-9]*")) {
            for (Path p : s) {
                // card0-DP-1 and friends are connectors, not cards
                if (p.getFileName().toString().matches("card[0-9]+")) out.add(p);
            }
        } catch (Exception ignored) {
            // an unreadable directory is an empty list of cards, which is the honest answer
        }
        out.sort(Comparator.comparing(Path::toString));
        return out;
    }

    /** The clock marked active in a pp_dpm table, e.g. "3: 1200Mhz *". */
    static Double currentClock(Path table) {
        try {
            if (!Files.isReadable(table)) return null;
            for (String line : Files.readAllLines(table, StandardCharsets.UTF_8)) {
                if (!line.trim().endsWith("*")) continue;
                int mhz = line.toLowerCase(java.util.Locale.ROOT).indexOf("mhz");
                if (mhz < 0) continue;
                String head = line.substring(0, mhz).trim();
                int space = head.lastIndexOf(' ');
                String digits = space < 0 ? head : head.substring(space + 1);
                return Double.parseDouble(digits);
            }
        } catch (Exception ignored) {
            // no clock table, or one this parser does not recognise: no figure rather than a wrong one
        }
        return null;
    }

    private static Double fanRpm(Path device) {
        Path hwmon;
        try (DirectoryStream<Path> s = Files.newDirectoryStream(device.resolve("hwmon"), "hwmon*")) {
            for (Path p : s) {
                hwmon = p;
                Double v = number(hwmon.resolve("fan1_input"));
                if (v != null) return v;
            }
        } catch (Exception ignored) {
            // no hwmon under the card: the fan is reported by the hwmon provider or not at all
        }
        return null;
    }

    private static Double number(Path p) {
        try {
            if (!Files.isReadable(p)) return null;
            String s = Files.readString(p, StandardCharsets.UTF_8).trim();
            return s.isEmpty() ? null : Double.parseDouble(s);
        } catch (Exception e) {
            return null;
        }
    }
}
