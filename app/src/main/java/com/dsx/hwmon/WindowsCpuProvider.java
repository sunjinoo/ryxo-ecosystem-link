package com.dsx.hwmon;

import com.dsx.core.PlatformInfo;
import com.dsx.sensors.Reading;
import com.dsx.sensors.SensorProvider;
import oshi.SystemInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The two processor numbers the operating system publishes on Windows and OSHI does not report: the clock the cores
 * are actually running at, and the temperature of the thermal zone the firmware exposes.
 *
 * <p>The clock comes from the processor performance counter, which is the ratio between the frequency in use and the
 * nominal frequency, multiplied by the nominal frequency the processor reports. That is how the operating system
 * itself derives the figure, and it moves with turbo the way a person expects a clock to move. A processor whose
 * nominal frequency the firmware does not report gets no clock figure rather than a made-up one.
 *
 * <p>The temperature comes from the ACPI thermal zone counter, which the firmware fills in. Many desktop boards do
 * not fill it at all: on those machines the metric is NOT SUPPORTED with the reason, because the value genuinely is
 * not there, and pretending it is a missing driver would send the user looking for something that does not exist.
 *
 * <p>Status: implemented, not verified on Windows hardware.
 */
public final class WindowsCpuProvider implements SensorProvider {

    private static final String PERFORMANCE = "\\Processor Information(_Total)\\% Processor Performance";
    private static final String THERMAL = "\\Thermal Zone Information(*)\\Temperature";

    private final PdhQuery performance = new PdhQuery(PERFORMANCE);
    private final PdhQuery thermal = new PdhQuery(THERMAL);
    private String problem = "";
    private double nominalMhz = -1;

    @Override public String id() { return "windows-cpu-counters"; }

    @Override public String describe() {
        return "Windows performance counters";
    }

    /** This source is a Windows interface: on any other platform it was never an option, so it is not asked. */
    @Override public boolean applies() { return PlatformInfo.WINDOWS; }

    @Override public boolean available() {
        if (!PlatformInfo.WINDOWS) return false;
        if (!problem.isEmpty()) return false;
        String why = performance.open();
        if (!why.isEmpty()) {
            problem = why;
            return false;
        }
        return true;
    }

    @Override public String unavailableReason() {
        // What was observed, not which system this is: a cause chosen from the platform is wrong on whichever machine
        // the counter is genuinely absent from, and in a log it reads as a claim about the reader's machine. The
        // platform fact is the detail, and the detail goes to the log.
        if (!PlatformInfo.WINDOWS) return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NO_SENSOR,
                "the processor performance counters are not present on this system");
        if (!problem.isEmpty()) return problem;
        String why = performance.open();
        return why.isEmpty() ? "" : why;
    }

    private double nominalMhz() {
        if (nominalMhz > 0) return nominalMhz;
        try {
            oshi.hardware.CentralProcessor cpu = new SystemInfo().getHardware().getProcessor();
            long hz = cpu.getProcessorIdentifier().getVendorFreq();
            if (hz <= 0) hz = cpu.getMaxFreq();
            if (hz > 0) nominalMhz = hz / 1_000_000.0;
        } catch (Throwable ignored) {
            // no nominal frequency: the clock metric is then not reported, which the reason below says
        }
        return nominalMhz;
    }

    @Override
    public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (!available()) return out;

        double nominal = nominalMhz();
        Map<String, Double> perf = performance.collect();
        Double ratio = perf.get("_Total");
        if (ratio == null && !perf.isEmpty()) ratio = perf.values().iterator().next();
        if (ratio != null && nominal > 0) {
            out.add(Reading.measured("cpu.clock", nominal * ratio / 100.0, "MHz",
                    "pdh " + PERFORMANCE + " times the " + Math.round(nominal) + " MHz nominal frequency"));
        } else if (ratio == null && !performance.problem().isEmpty()) {
            out.add(Reading.missing("cpu.clock", "MHz", performance.problem()));
        }

        String why = thermal.open();
        if (why.isEmpty()) {
            double hottest = -1;
            for (double kelvin : thermal.collect().values()) {
                double celsius = kelvin - 273.15;
                if (celsius > 1 && celsius < 150) hottest = Math.max(hottest, celsius);
            }
            if (hottest > 0) {
                out.add(Reading.measured("cpu.temp", hottest, "C", "pdh " + THERMAL + ", firmware thermal zone"));
            } else {
                out.add(Reading.unsupported("cpu.temp", "C",
                        "the firmware on this machine publishes no ACPI thermal zone temperature, so the operating "
                        + "system has none to read; a board that does publish one answers here"));
            }
        } else {
            out.add(Reading.unsupported("cpu.temp", "C", why));
        }
        return out;
    }
}
