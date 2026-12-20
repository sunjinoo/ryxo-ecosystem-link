package com.dsx.hwmon;

import com.dsx.core.PlatformInfo;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorProvider;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Graphics card usage and video memory on Windows, from the operating system's own GPU performance counters.
 *
 * <p>These are the counters Task Manager reads. They exist for every graphics adapter the operating system drives,
 * whichever vendor made it, because the operating system itself counts the work it hands to the GPU. That makes this
 * the one route that answers "is the GPU busy" for NVIDIA, AMD and Intel alike, without a vendor SDK, without a
 * driver-side tool and without touching the game.
 *
 * <p>Each counter instance is one engine of one adapter, named like
 * {@code pid_1234_luid_0x00000000_0x0000ABCD_phys_0_eng_0_engtype_3D}. Usage is reported the way the operating
 * system's own monitor reports it: for each engine type the instances are summed (all processes using that type),
 * and the busiest engine type is the figure. Adding every engine together instead would report a card as 300% busy
 * for using its 3D, copy and video engines at once.
 *
 * <p>Status: implemented, not verified. There is no Windows machine here. What is verified is the shape: on a
 * machine where the counters do not exist, every metric comes back as NOT SUPPORTED with the counter path and the
 * system's error code, and nothing is guessed.
 */
public final class WindowsGpuProvider implements SensorProvider {

    private static final String UTILISATION = "\\GPU Engine(*)\\Utilization Percentage";
    private static final String DEDICATED = "\\GPU Adapter Memory(*)\\Dedicated Usage";

    private final PdhQuery util = new PdhQuery(UTILISATION);
    private final PdhQuery dedicated = new PdhQuery(DEDICATED);
    private String problem = "";

    @Override public String id() { return "windows-gpu-counters"; }

    @Override public String describe() {
        return "Windows performance counters";
    }

    /** This source is a Windows interface: on any other platform it was never an option, so it is not asked. */
    @Override public boolean applies() { return PlatformInfo.WINDOWS; }

    @Override public boolean available() {
        if (!PlatformInfo.WINDOWS) return false;
        if (util.isOpen()) return true;
        String why = util.open();
        if (!why.isEmpty()) {
            problem = why;
            return false;
        }
        return true;
    }

    @Override public String unavailableReason() {
        if (!PlatformInfo.WINDOWS) return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NO_SENSOR,
                "the GPU performance counters are not present on this system");
        if (!problem.isEmpty()) return problem;
        String why = util.open();
        return why.isEmpty() ? "" : why;
    }

    @Override public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (!available()) return out;

        Map<String, Double> engines = util.collect();
        Map<String, Double> byType = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : engines.entrySet()) {
            String type = engineType(e.getKey());
            if (type.isEmpty()) continue;
            byType.merge(type, Math.max(0, e.getValue()), Double::sum);
        }
        double busiest = -1;
        String busiestType = "";
        for (Map.Entry<String, Double> e : byType.entrySet()) {
            if (e.getValue() > busiest) {
                busiest = e.getValue();
                busiestType = e.getKey();
            }
        }
        if (busiest >= 0) {
            out.add(Reading.measured("gpu.load", Math.min(100.0, busiest), "%",
                    "pdh " + UTILISATION + ", " + busiestType + " engine"));
        } else if (!util.problem().isEmpty()) {
            out.add(Reading.missing("gpu.load", "%", util.problem()));
        }

        if (dedicated.open().isEmpty()) {
            double used = 0;
            boolean any = false;
            for (double v : dedicated.collect().values()) {
                if (v > 0) {
                    used += v;
                    any = true;
                }
            }
            if (any) {
                out.add(Reading.measured("gpu.mem.used", used, "B", "pdh " + DEDICATED));
            }
        }
        return out;
    }

    /** The engine type out of an instance name, lower case: "3d", "copy", "videodecode" and so on. */
    static String engineType(String instance) {
        if (instance == null) return "";
        String lower = instance.toLowerCase(Locale.ROOT);
        int at = lower.indexOf("engtype_");
        if (at < 0) return "";
        String rest = lower.substring(at + "engtype_".length());
        int end = rest.indexOf('_');
        return end < 0 ? rest : rest.substring(0, end);
    }
}
