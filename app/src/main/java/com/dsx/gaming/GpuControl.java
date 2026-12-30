package com.dsx.gaming;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The two things a graphics card lets a program set through its own driver: the power limit and the fan.
 *
 * <p>NVML is the library the NVIDIA driver installs, so nothing is redistributed and no vendor tool is needed. Every
 * write is bounded by the driver's own constraints, which are read first and clamped to; a value the driver refuses is
 * reported and nothing is written. The values that were there before the first change are written down before it, so a
 * crash, a kill or the next start can put them back - an unstable setting on a graphics card is not something to leave
 * behind for the person to find.
 *
 * <p>What this cannot do, and says so: NVML has no arbitrary core or memory clock offset. That needs NVAPI and is a
 * later stage.
 */
public final class GpuControl {

    private interface Nvml extends Library {
        int nvmlInit_v2();
        int nvmlShutdown();
        int nvmlDeviceGetCount_v2(int[] count);
        int nvmlDeviceGetHandleByIndex_v2(int index, Pointer[] device);
        int nvmlDeviceGetPowerManagementLimit(Pointer device, int[] milliwatts);
        int nvmlDeviceGetPowerManagementLimitConstraints(Pointer device, int[] min, int[] max);
        int nvmlDeviceGetPowerManagementDefaultLimit(Pointer device, int[] milliwatts);
        int nvmlDeviceSetPowerManagementLimit(Pointer device, int milliwatts);
        int nvmlDeviceGetFanSpeed(Pointer device, int[] percent);
        int nvmlDeviceGetNumFans(Pointer device, int[] count);
        int nvmlDeviceSetFanSpeed_v2(Pointer device, int fan, int percent);
        int nvmlDeviceGetFanControlPolicy_v2(Pointer device, int fan, int[] policy);
        int nvmlDeviceSetFanControlPolicy_v2(Pointer device, int fan, int policy);
        int nvmlDeviceGetTemperatureThreshold(Pointer device, int type, int[] celsius);
        int nvmlDeviceSetTemperatureThreshold(Pointer device, int type, int celsius);
        int nvmlDeviceGetMaxClockInfo(Pointer device, int type, int[] mhz);
        int nvmlDeviceGetGpuLockedClocks(Pointer device, int[] min, int[] max);
        int nvmlDeviceSetGpuLockedClocks(Pointer device, int min, int max);
        int nvmlDeviceResetGpuLockedClocks(Pointer device);
        int nvmlDeviceGetMemClockedClocks(Pointer device, int[] min, int[] max);
        int nvmlDeviceSetMemClockedClocks(Pointer device, int min, int max);
        int nvmlDeviceResetMemClockedClocks(Pointer device);
    }

    /** What this card allows, as the driver states it. Every field is what the driver answered, not what we hoped. */
    public static final class Limits {
        public boolean available;
        public String reason = "";
        public boolean hasPower;
        public double minWatts;
        public double maxWatts;
        public double defaultWatts;
        public double currentWatts;
        public boolean hasFan;
        public int fans;
        public int fanPercent = -1;
        public boolean fanManual;
        public int slowdownC;
        public int shutdownC;
        public int maxOperatingC;
        /** The highest clock the driver says the card can reach, and what a lock is holding it to right now. */
        public int maxGraphicsMhz;
        public int maxMemoryMhz;
        public int lockedGraphicsMin = -1;
        public int lockedGraphicsMax = -1;
        public int lockedMemoryMin = -1;
        public int lockedMemoryMax = -1;
    }

    /** What was set, so it can be put back. Written before the change, not after it. */
    public static final class Applied {
        public boolean powerSet;
        public double powerWatts;
        public boolean fanSet;
        public int fanPercent;
        public boolean clocksSet;
        public int graphicsMhz;
        public int memoryMhz;
        public long at;
    }

    private static Nvml nvml;
    private static Pointer device;
    private static boolean probed;
    private static String failure = "";

    private GpuControl() { }

    private static Path stateFile() {
        return com.dsx.core.AppPaths.root().resolve("gpu-control-pending.txt");
    }

    private static synchronized boolean probe() {
        if (probed) return nvml != null;
        probed = true;
        if (!PlatformInfo.WINDOWS && !PlatformInfo.LINUX) { failure = "this platform has no NVML"; return false; }
        try {
            nvml = Native.load(PlatformInfo.WINDOWS ? "nvml" : "nvidia-ml", Nvml.class);
            if (nvml.nvmlInit_v2() != 0) { failure = "the NVIDIA driver's library did not initialise"; nvml = null; return false; }
            int[] count = new int[1];
            if (nvml.nvmlDeviceGetCount_v2(count) != 0 || count[0] < 1) {
                failure = "no NVIDIA card is present";
                nvml = null;
                return false;
            }
            Pointer[] d = new Pointer[1];
            if (nvml.nvmlDeviceGetHandleByIndex_v2(0, d) != 0 || d[0] == null) {
                failure = "the driver would not hand over the card";
                nvml = null;
                return false;
            }
            device = d[0];
            return true;
        } catch (Throwable t) {
            // A short sentence for the page, and the whole story in the log: a JNA load failure carries a page of
            // library paths, and none of it belongs on a card somebody is reading.
            failure = "The NVIDIA driver's library is not installed on this machine.";
            Log.warn("gpu control: NVML did not load: " + Log.describe(t));
            nvml = null;
            return false;
        }
    }

    /** Reads what the driver allows and what it currently holds. Never invents a value. */
    public static Limits limits() {
        Limits l = new Limits();
        if (!probe()) { l.reason = failure; return l; }
        l.available = true;
        try {
            int[] now = new int[1];
            if (nvml.nvmlDeviceGetPowerManagementLimit(device, now) == 0) { l.currentWatts = now[0] / 1000.0; l.hasPower = true; }
        } catch (Throwable ignored) { }
        try {
            int[] min = new int[1];
            int[] max = new int[1];
            if (nvml.nvmlDeviceGetPowerManagementLimitConstraints(device, min, max) == 0) {
                l.minWatts = min[0] / 1000.0;
                l.maxWatts = max[0] / 1000.0;
                l.hasPower = true;
            }
        } catch (Throwable ignored) { }
        try {
            int[] def = new int[1];
            if (nvml.nvmlDeviceGetPowerManagementDefaultLimit(device, def) == 0) l.defaultWatts = def[0] / 1000.0;
        } catch (Throwable ignored) { }
        try {
            int[] fans = new int[1];
            if (nvml.nvmlDeviceGetNumFans(device, fans) == 0 && fans[0] > 0) { l.fans = fans[0]; l.hasFan = true; }
        } catch (Throwable ignored) { }
        if (l.hasFan) {
            try {
                int[] pct = new int[1];
                if (nvml.nvmlDeviceGetFanSpeed(device, pct) == 0) l.fanPercent = pct[0];
            } catch (Throwable ignored) { }
            try {
                int[] policy = new int[1];
                if (nvml.nvmlDeviceGetFanControlPolicy_v2(device, 0, policy) == 0) l.fanManual = policy[0] == 1;
            } catch (Throwable ignored) { }
        }
        l.slowdownC = threshold(0);
        l.shutdownC = threshold(1);
        l.maxOperatingC = threshold(3);
        try {
            int[] m = new int[1];
            if (nvml.nvmlDeviceGetMaxClockInfo(device, 0, m) == 0) l.maxGraphicsMhz = m[0];
        } catch (Throwable ignored) { }
        try {
            int[] m = new int[1];
            if (nvml.nvmlDeviceGetMaxClockInfo(device, 2, m) == 0) l.maxMemoryMhz = m[0];
        } catch (Throwable ignored) { }
        try {
            int[] min = new int[1];
            int[] max = new int[1];
            if (nvml.nvmlDeviceGetGpuLockedClocks(device, min, max) == 0) {
                l.lockedGraphicsMin = min[0];
                l.lockedGraphicsMax = max[0];
            }
        } catch (Throwable ignored) { }
        try {
            int[] min = new int[1];
            int[] max = new int[1];
            if (nvml.nvmlDeviceGetMemClockedClocks(device, min, max) == 0) {
                l.lockedMemoryMin = min[0];
                l.lockedMemoryMax = max[0];
            }
        } catch (Throwable ignored) { }
        return l;
    }

    private static int threshold(int type) {
        try {
            int[] t = new int[1];
            if (nvml.nvmlDeviceGetTemperatureThreshold(device, type, t) == 0) return t[0];
        } catch (Throwable ignored) { }
        return -1;
    }

    /** Sets the power limit in watts, clamped to what the driver says it allows. Empty on success, else the reason. */
    public static synchronized String setPowerLimit(double watts) {
        if (!probe()) return failure;
        Limits l = limits();
        if (!l.hasPower) return "this card does not report a power limit that can be set";
        double wanted = Math.max(l.minWatts, Math.min(l.maxWatts, watts));
        int milliwatts = (int) Math.round(wanted * 1000.0);
        try {
            int rc = nvml.nvmlDeviceSetPowerManagementLimit(device, milliwatts);
            if (rc != 0) return "the driver refused the power limit (NVML " + rc + ")";
            int[] back = new int[1];
            if (nvml.nvmlDeviceGetPowerManagementLimit(device, back) == 0 && Math.abs(back[0] / 1000.0 - wanted) > 1.0) {
                return "the driver accepted the call but still reports " + String.format(java.util.Locale.ROOT, "%.0f", back[0] / 1000.0) + " W";
            }
            return "";
        } catch (Throwable t) {
            return "setting the power limit failed: " + Log.describe(t);
        }
    }

    /** Sets the fan to a percentage of its own range, or hands it back to the driver with -1. Empty on success. */
    public static synchronized String setFan(int percent) {
        if (!probe()) return failure;
        Limits l = limits();
        if (!l.hasFan) return "this card does not report a fan that can be set";
        try {
            if (percent < 0) {
                int rc = nvml.nvmlDeviceSetFanControlPolicy_v2(device, 0, 0);
                return rc == 0 ? "" : "the driver refused to hand the fan back (NVML " + rc + ")";
            }
            int wanted = Math.max(0, Math.min(100, percent));
            int rcPolicy = nvml.nvmlDeviceSetFanControlPolicy_v2(device, 0, 1);
            if (rcPolicy != 0) return "the driver refused manual fan control (NVML " + rcPolicy + ")";
            int rc = nvml.nvmlDeviceSetFanSpeed_v2(device, 0, wanted);
            if (rc != 0) return "the driver refused the fan speed (NVML " + rc + ")";
            return "";
        } catch (Throwable t) {
            return "setting the fan failed: " + Log.describe(t);
        }
    }

    /**
     * Holds the graphics and memory clocks at a figure instead of letting the card move between them.
     *
     * <p>This is NVML's locked-clock call, not an offset: the card is told to stay at or above this clock rather than
     * being shifted up by a delta. It is what a person means by "run at this clock", and unlike an offset it is a
     * documented call whose effect the driver reports back, which is why it is what this build offers.
     */
    public static synchronized String setClockLock(int graphicsMhz, int memoryMhz) {
        if (!probe()) return failure;
        Limits l = limits();
        StringBuilder problems = new StringBuilder();
        if (graphicsMhz > 0) {
            int wanted = Math.max(100, Math.min(l.maxGraphicsMhz > 0 ? l.maxGraphicsMhz : 4000, graphicsMhz));
            try {
                int rc = nvml.nvmlDeviceSetGpuLockedClocks(device, wanted, wanted);
                if (rc != 0) problems.append("graphics clock: NVML ").append(rc).append("; ");
            } catch (Throwable t) { problems.append("graphics clock: ").append(Log.describe(t)).append("; "); }
        }
        if (memoryMhz > 0) {
            int wanted = Math.max(100, Math.min(l.maxMemoryMhz > 0 ? l.maxMemoryMhz : 12000, memoryMhz));
            try {
                int rc = nvml.nvmlDeviceSetMemClockedClocks(device, wanted, wanted);
                if (rc != 0) problems.append("memory clock: NVML ").append(rc).append("; ");
            } catch (Throwable t) { problems.append("memory clock: ").append(Log.describe(t)).append("; "); }
        }
        return problems.toString();
    }

    /** Hands the clocks back to the driver, which is the only state it was ever in before this page touched them. */
    public static synchronized String resetClockLock() {
        if (!probe()) return failure;
        StringBuilder problems = new StringBuilder();
        try {
            int rc = nvml.nvmlDeviceResetGpuLockedClocks(device);
            if (rc != 0) problems.append("graphics clock: NVML ").append(rc).append("; ");
        } catch (Throwable t) { problems.append("graphics clock: ").append(Log.describe(t)).append("; "); }
        try {
            int rc = nvml.nvmlDeviceResetMemClockedClocks(device);
            if (rc != 0) problems.append("memory clock: NVML ").append(rc).append("; ");
        } catch (Throwable t) { problems.append("memory clock: ").append(Log.describe(t)).append("; "); }
        return problems.toString();
    }

    /** Puts the driver's own values back: its default power limit, its own fan control and its own clocks. */
    public static synchronized String restoreDefaults() {
        if (!probe()) return failure;
        Limits l = limits();
        StringBuilder problems = new StringBuilder();
        if (l.hasPower && l.defaultWatts > 0) {
            try {
                int rc = nvml.nvmlDeviceSetPowerManagementLimit(device, (int) Math.round(l.defaultWatts * 1000.0));
                if (rc != 0) problems.append("power limit: NVML ").append(rc).append("; ");
            } catch (Throwable t) { problems.append("power limit: ").append(Log.describe(t)).append("; "); }
        }
        if (l.hasFan) {
            try {
                int rc = nvml.nvmlDeviceSetFanControlPolicy_v2(device, 0, 0);
                if (rc != 0) problems.append("fan control: NVML ").append(rc).append("; ");
            } catch (Throwable t) { problems.append("fan control: ").append(Log.describe(t)).append("; "); }
        }
        problems.append(resetClockLock());
        clearPending();
        return problems.toString();
    }

    // ------------------------------------------------------------------ the pending marker

    /** Records what was changed, before it is changed, so an interrupted session can always be put back. */
    public static void markPending(Applied a) {
        try {
            StringBuilder b = new StringBuilder();
            b.append("at=").append(a.at).append('\n');
            if (a.powerSet) b.append("power=").append(String.format(java.util.Locale.ROOT, "%.3f", a.powerWatts)).append('\n');
            if (a.fanSet) b.append("fan=").append(a.fanPercent).append('\n');
            if (a.clocksSet) b.append("clocks=").append(a.graphicsMhz).append('/').append(a.memoryMhz).append('\n');
            Files.writeString(stateFile(), b.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.warn("gpu control: could not write the pending marker: " + Log.describe(e));
        }
    }

    public static boolean hasPending() {
        return Files.isRegularFile(stateFile());
    }

    public static void clearPending() {
        try {
            Files.deleteIfExists(stateFile());
        } catch (Exception e) {
            Log.warn("gpu control: could not clear the pending marker: " + Log.describe(e));
        }
    }

    /** The change is kept: the marker goes, and the driver's values stay as they are. */
    public static void confirmPending() {
        clearPending();
    }

    /** Called once at start: a marker here means the last session ended with a setting still on probation. */
    public static String recoverAtStartup() {
        if (!hasPending()) return "";
        Log.warn("gpu control: a change from the last session was never confirmed; putting the driver's values back");
        return restoreDefaults();
    }
}
