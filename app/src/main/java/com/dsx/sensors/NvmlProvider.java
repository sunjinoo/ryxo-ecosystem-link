package com.dsx.sensors;

import com.dsx.i18n.T;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Graphics card numbers from NVML, the library the NVIDIA driver itself installs (nvml.dll on Windows,
 * libnvidia-ml.so on Linux). Nothing is redistributed: if the driver is not there the library does not load and
 * this provider says so.
 *
 * <p>Status: implemented, not verified. It has never been run against a machine with an NVIDIA card. What has been
 * checked is the honest half: on a machine with no driver the provider reports that, and no metric is invented.
 */
public final class NvmlProvider implements SensorProvider {

    private interface Nvml extends Library {
        int nvmlInit_v2();
        int nvmlShutdown();
        int nvmlDeviceGetCount_v2(int[] count);
        int nvmlDeviceGetHandleByIndex_v2(int index, Pointer[] device);
        int nvmlDeviceGetName(Pointer device, byte[] name, int length);
        int nvmlDeviceGetUtilizationRates(Pointer device, Utilization rates);
        int nvmlDeviceGetMemoryInfo(Pointer device, Memory memory);
        int nvmlDeviceGetTemperature(Pointer device, int sensorType, int[] celsius);
        int nvmlDeviceGetClockInfo(Pointer device, int clockType, int[] mhz);
        int nvmlDeviceGetPowerUsage(Pointer device, int[] milliwatts);
        int nvmlDeviceGetFanSpeed(Pointer device, int[] percent);
        int nvmlDeviceGetFanSpeedRPM(Pointer device, int[] rpm);
    }

    public static class Utilization extends Structure {
        public int gpu;
        public int memory;
        @Override protected List<String> getFieldOrder() { return Arrays.asList("gpu", "memory"); }
    }

    public static class Memory extends Structure {
        public long total;
        public long free;
        public long used;
        @Override protected List<String> getFieldOrder() { return Arrays.asList("total", "free", "used"); }
    }

    private Nvml nvml;
    private String loadFailure = "";
    private Pointer device;
    private boolean probed;

    @Override public String id() { return "nvml"; }

    @Override public String describe() { return "NVML"; }

    private synchronized void probe() {
        if (probed) return;
        probed = true;
        for (String name : new String[]{"nvml", "nvidia-ml"}) {
            try {
                Nvml lib = Native.load(name, Nvml.class);
                if (lib.nvmlInit_v2() != 0) {
                    loadFailure = "NVML loaded from " + name + " but refused to initialise, which usually means the driver version does not match";
                    continue;
                }
                int[] count = new int[1];
                if (lib.nvmlDeviceGetCount_v2(count) != 0 || count[0] <= 0) {
                    lib.nvmlShutdown();
                    loadFailure = "NVML initialised but reports no device on this machine";
                    continue;
                }
                Pointer[] dev = new Pointer[1];
                if (lib.nvmlDeviceGetHandleByIndex_v2(0, dev) != 0 || dev[0] == null) {
                    lib.nvmlShutdown();
                    loadFailure = T.t("NVML initialised but would not hand over the first device");
                    continue;
                }
                nvml = lib;
                device = dev[0];
                loadFailure = "";
                return;
            } catch (Throwable t) {
                loadFailure = T.t("this build reads the graphics card through NVML, the library the graphics driver installs, and it is not present here (looked for nvml.dll and libnvidia-ml.so)");
            }
        }
    }

    @Override public boolean available() {
        probe();
        return nvml != null;
    }

    @Override public String unavailableReason() {
        probe();
        return loadFailure.isEmpty() ? "NVML is not available on this machine" : loadFailure;
    }

    @Override public List<Reading> read() {
        probe();
        List<Reading> out = new ArrayList<>();
        if (nvml == null) return out;
        String src = "nvml ";

        try {
            byte[] name = new byte[96];
            if (nvml.nvmlDeviceGetName(device, name, name.length) == 0) {
                out.add(Reading.measuredText("gpu.name", new String(name, StandardCharsets.UTF_8).trim(), src));
            }
        } catch (Throwable ignored) { }

        try {
            Utilization u = new Utilization();
            if (nvml.nvmlDeviceGetUtilizationRates(device, u) == 0) {
                out.add(Reading.measured("gpu.load", u.gpu, "%", src));
            }
        } catch (Throwable ignored) { }

        try {
            Memory m = new Memory();
            if (nvml.nvmlDeviceGetMemoryInfo(device, m) == 0) {
                out.add(Reading.measured("gpu.mem.total", m.total, "B", src));
                out.add(Reading.measured("gpu.mem.used", m.used, "B", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] t = new int[1];
            if (nvml.nvmlDeviceGetTemperature(device, 0, t) == 0) {
                out.add(Reading.measured("gpu.temp", t[0], "C", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] c = new int[1];
            if (nvml.nvmlDeviceGetClockInfo(device, 0, c) == 0) {
                out.add(Reading.measured("gpu.clock", c[0], "MHz", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] w = new int[1];
            if (nvml.nvmlDeviceGetPowerUsage(device, w) == 0) {
                out.add(Reading.measured("gpu.power", w[0] / 1000.0, "W", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] c = new int[1];
            // NVML_CLOCK_MEM is the memory clock; the graphics clock above is NVML_CLOCK_GRAPHICS.
            if (nvml.nvmlDeviceGetClockInfo(device, 2, c) == 0) {
                out.add(Reading.measured("gpu.mem.clock", c[0], "MHz", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] f = new int[1];
            if (nvml.nvmlDeviceGetFanSpeed(device, f) == 0) {
                out.add(Reading.measured("gpu.fan", f[0], "%", src));
            }
        } catch (Throwable ignored) { }

        try {
            int[] rpm = new int[1];
            // The card's own tachometer, where the driver exposes one. A card that reports only a percentage leaves
            // this row unmeasured rather than turning 40% into a number of revolutions.
            if (nvml.nvmlDeviceGetFanSpeedRPM(device, rpm) == 0 && rpm[0] > 0) {
                out.add(Reading.measured("gpu.fan.rpm", rpm[0], "RPM", src));
            }
        } catch (Throwable ignored) { }

        return out;
    }
}
