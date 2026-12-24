package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.system.Sensors;
import com.dsx.core.PlatformInfo;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Linux only: temperatures, fans, voltages and power from the kernel's own hwmon tree, which is what the board and
 * the graphics driver expose. Nothing is derived: a chip that publishes no fan gets no fan reading.
 */
public final class HwmonProvider implements SensorProvider {

    private static final Path ROOT = Path.of("/sys/class/hwmon");

    @Override public String id() { return "hwmon"; }

    @Override public String describe() { return "hwmon"; }

    /** This source is a Linux interface: on any other platform it was never an option, so it is not asked. */
    @Override public boolean applies() { return PlatformInfo.LINUX; }

    @Override public boolean available() {
        return java.nio.file.Files.isDirectory(ROOT);
    }

    @Override public String unavailableReason() {
        if (!java.nio.file.Files.exists(ROOT)) return T.fmt("{0} does not exist on this system", ROOT);
        return T.t("the kernel exposes no hwmon tree here");
    }

    @Override public List<Reading> read() {
        Sensors s = Sensors.readFrom(ROOT);
        List<Reading> out = new ArrayList<>();
        boolean cpuTemp = false, gpuTemp = false, cpuFan = false, gpuPower = false;
        for (Sensors.Reading r : s.readings) {
            String chip = r.chip == null ? "" : r.chip.toLowerCase(Locale.ROOT);
            String kind = r.kind == null ? "" : r.kind.toLowerCase(Locale.ROOT);
            boolean graphics = chip.contains("amdgpu") || chip.contains("nouveau") || chip.contains("nvidia") || chip.contains("radeon");
            boolean processor = chip.contains("coretemp") || chip.contains("k10temp") || chip.contains("zenpower") || chip.contains("cpu");
            if (kind.equals("temperature") && processor && !cpuTemp) {
                out.add(Reading.measured("cpu.temp", r.value, "C", "hwmon " + r.path));
                cpuTemp = true;
            } else if (kind.equals("temperature") && graphics && !gpuTemp) {
                out.add(Reading.measured("gpu.temp", r.value, "C", "hwmon " + r.path));
                gpuTemp = true;
            } else if (kind.equals("fan") && processor && !cpuFan) {
                out.add(Reading.measured("cpu.fan", r.value, "RPM", "hwmon " + r.path));
                cpuFan = true;
            } else if (kind.equals("power") && graphics && !gpuPower) {
                out.add(Reading.measured("gpu.power", r.value, "W", "hwmon " + r.path));
                gpuPower = true;
            }
        }
        if (!s.gpuClocks.isEmpty()) {
            try {
                out.add(Reading.measured("gpu.clock", Double.parseDouble(s.gpuClocks.get(0)), "MHz", com.dsx.i18n.T.t("the graphics clock the kernel reports")));
            } catch (NumberFormatException ignored) {
                // a clock line that is not a number is not a reading
            }
        }
        return out;
    }
}
