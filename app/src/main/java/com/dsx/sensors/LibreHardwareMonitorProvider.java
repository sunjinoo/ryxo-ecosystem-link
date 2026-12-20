package com.dsx.sensors;

import com.dsx.i18n.T;

import com.dsx.core.PlatformInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Windows only: temperatures, fans, clocks and power that LibreHardwareMonitor publishes through its own WMI
 * namespace, when the user has it running. RYXO does not ship it, install it or bundle it: it is detected, and its
 * absence is reported with the namespace that was looked for.
 *
 * <p>Status: implemented, not verified. It has never run on a Windows machine with LibreHardwareMonitor present.
 * What has been checked is that on a machine without it the provider says exactly that and reads nothing.
 */
public final class LibreHardwareMonitorProvider implements SensorProvider {

    private static final String NAMESPACE = "root/LibreHardwareMonitor";

    private volatile String failure = "";
    private volatile long lastProbe;
    private volatile boolean present;

    @Override public String id() { return "librehardwaremonitor"; }

    @Override public String describe() {
        return "LibreHardwareMonitor";
    }

    private static boolean onWindows() {
        return PlatformInfo.WINDOWS;
    }

    /** This source is a Windows interface: on any other platform it was never an option, so it is not asked. */
    @Override public boolean applies() { return PlatformInfo.WINDOWS; }

    @Override public boolean available() {
        // What was observed, not which system this is: a reason that names another platform is a claim about the
        // machine it is printed on, and it is wrong on whichever machine genuinely has nothing to report.
        if (!onWindows()) { failure = Cause.of(Cause.NO_SENSOR, "this system has no LibreHardwareMonitor interface"); return false; }
        probe();
        return present;
    }

    @Override public String unavailableReason() {
        if (!onWindows()) return Cause.of(Cause.NO_SENSOR, "this system has no LibreHardwareMonitor interface");
        probe();
        return failure;
    }

    private synchronized void probe() {
        long now = System.currentTimeMillis();
        if (now - lastProbe < 10_000 && lastProbe > 0) return;
        lastProbe = now;
        List<String> lines = run("Get-CimInstance -Namespace " + NAMESPACE + " -ClassName Sensor | "
                + "ForEach-Object { $_.SensorType + '|' + $_.Name + '|' + $_.Value }", 6000);
        if (lines == null) {
            present = false;
            failure = T.fmt("LibreHardwareMonitor is not running, so the WMI namespace {0} does not exist", NAMESPACE);
            return;
        }
        present = true;
        failure = "";
    }

    private static List<String> run(String command, long timeoutMs) {
        try {
            String ps = com.dsx.core.PowerShell.exe();
            if (ps == null) return null;
            ProcessBuilder pb = new ProcessBuilder(ps, "-NoProfile", "-NonInteractive", "-Command", command);
            pb.redirectErrorStream(false);
            Process p = pb.start();
            List<String> out = new ArrayList<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) out.add(line);
            }
            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                return null;
            }
            return p.exitValue() == 0 ? out : null;
        } catch (Exception e) {
            return null;
        }
    }

    @Override public List<Reading> read() {
        List<Reading> out = new ArrayList<>();
        if (!available()) return out;
        List<String> lines = run("Get-CimInstance -Namespace " + NAMESPACE + " -ClassName Sensor | "
                + "ForEach-Object { $_.SensorType + '|' + $_.Name + '|' + $_.Value }", 6000);
        if (lines == null) return out;
        boolean cpuTemp = false, gpuTemp = false, cpuFan = false, gpuFan = false, cpuPower = false, gpuPower = false;
        for (String line : lines) {
            String[] parts = line.split("\\|", 3);
            if (parts.length < 3) continue;
            String type = parts[0].trim().toLowerCase(Locale.ROOT);
            String name = parts[1].trim();
            double value;
            try {
                value = Double.parseDouble(parts[2].trim());
            } catch (NumberFormatException e) {
                continue;
            }
            String where = name.toLowerCase(Locale.ROOT);
            boolean gpu = where.contains("gpu");
            boolean cpu = where.contains("cpu");
            String src = "librehardwaremonitor " + name;
            if (type.equals("temperature")) {
                if (cpu && !cpuTemp) { out.add(Reading.measured("cpu.temp", value, "C", src)); cpuTemp = true; }
                else if (gpu && !gpuTemp) { out.add(Reading.measured("gpu.temp", value, "C", src)); gpuTemp = true; }
            } else if (type.equals("fan")) {
                if (cpu && !cpuFan) { out.add(Reading.measured("cpu.fan", value, "RPM", src)); cpuFan = true; }
                else if (gpu && !gpuFan) { out.add(Reading.measured("gpu.fan", value, "%", src)); gpuFan = true; }
            } else if (type.equals("power")) {
                if (cpu && !cpuPower) { out.add(Reading.measured("cpu.power", value, "W", src)); cpuPower = true; }
                else if (gpu && !gpuPower) { out.add(Reading.measured("gpu.power", value, "W", src)); gpuPower = true; }
            } else if (type.equals("clock")) {
                if (cpu) out.add(Reading.measured("cpu.clock", value, "MHz", src));
                else if (gpu) out.add(Reading.measured("gpu.clock", value, "MHz", src));
            } else if (type.equals("load")) {
                if (gpu) out.add(Reading.measured("gpu.load", value, "%", src));
            }
        }
        return out;
    }
}
