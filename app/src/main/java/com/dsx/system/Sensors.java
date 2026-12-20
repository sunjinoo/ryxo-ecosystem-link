package com.dsx.system;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Hardware sensors that the machine actually exposes, read where the operating system publishes them.
 * On Linux that is /sys/class/hwmon (temperatures, fans, voltages, power, PWM), plus the vendor graphics
 * interfaces where a driver provides them. On Windows the same values come from the vendor's own tool
 * (nvidia-smi for NVIDIA cards) and from the OS for what it publishes; anything not exposed is reported as
 * unavailable with the reason, never filled in.
 */
public final class Sensors {
    private static boolean nvidiaAbsent;

    /** One sensor reading as the driver published it. */
    public static final class Reading {
        public final String chip;      // hwmon device name, e.g. coretemp, amdgpu, nvme
        public final String kind;      // temperature, fan, voltage, power, pwm
        public final String label;     // the driver's own label when it has one
        public final double value;     // in the unit below
        public final String unit;      // C, RPM, V, W, %
        public final String path;      // where it was read from, so the user can check it

        public Reading(String chip, String kind, String label, double value, String unit, String path) {
            this.chip = chip; this.kind = kind; this.label = label;
            this.value = value; this.unit = unit; this.path = path;
        }

        public String line() {
            return label + ": " + format(value) + " " + unit;
        }

        private static String format(double v) {
            if (Math.abs(v - Math.rint(v)) < 0.05) return String.valueOf((long) Math.rint(v));
            return String.format("%.1f", v);
        }
    }

    public final String source;
    public final String unavailableReason;
    public final List<Reading> readings;
    public final List<String> gpuClocks;

    private Sensors(String source, String reason, List<Reading> readings, List<String> gpuClocks) {
        this.source = source;
        this.unavailableReason = reason == null ? "" : reason;
        this.readings = readings;
        this.gpuClocks = gpuClocks;
    }

    public boolean available() { return !readings.isEmpty() || !gpuClocks.isEmpty(); }

    public List<Reading> of(String kind) {
        List<Reading> out = new ArrayList<>();
        for (Reading r : readings) if (r.kind.equals(kind)) out.add(r);
        return out;
    }

    /** Reads this machine's sensors. Never throws: a failure becomes a stated reason. */
    public static Sensors read() {
        // The hwmon tree is a Linux interface. Asking for it on Windows produced a reason about a path that machine
        // does not have - "this system does not publish sensor values under /sys/class/hwmon" - which is a fact about
        // Linux printed on Windows. Where the tree cannot exist, the reason says what is true there instead.
        if (PlatformInfo.WINDOWS) {
            return new Sensors("none", T.t("This system does not publish sensor values to the app; the readings come from the vendor tool below."),
                    List.of(), readNvidiaClocks());
        }
        return readFrom(Path.of("/sys/class/hwmon"));
    }

    /** Reads sensors under a given hwmon root. Tests point this at a fixture tree. */
    public static Sensors readFrom(Path root) {
        List<Reading> readings = new ArrayList<>();
        String reason = "";
        if (!Files.isDirectory(root)) {
            reason = PlatformInfo.WINDOWS
                    ? T.t("This system does not publish sensor values to the app; the readings come from the vendor tool below.")
                    : T.fmt("{0} does not exist on this system, so no temperatures, fan speeds or voltages are exposed to the app.", root.toString());
        } else {
            try (DirectoryStream<Path> chips = Files.newDirectoryStream(root, "hwmon*")) {
                List<Path> sorted = new ArrayList<>();
                for (Path p : chips) sorted.add(p);
                sorted.sort(Comparator.comparing(Path::toString));
                for (Path chip : sorted) readings.addAll(readChip(chip));
            } catch (Exception e) {
                reason = T.fmt("Sensor directory could not be read: {0}", Log.describe(e));
            }
            if (readings.isEmpty()) {
                reason = T.t("The sensor directories exist but expose no temperature, fan, voltage, power or PWM inputs on this machine.");
            }
        }
        List<String> clocks = readNvidiaClocks();
        return new Sensors(Files.isDirectory(root) ? "linux-hwmon" : "none", reason, readings, clocks);
    }

    private static List<Reading> readChip(Path chip) {
        List<Reading> out = new ArrayList<>();
        String name = readText(chip.resolve("name"));
        if (name.isBlank()) name = chip.getFileName().toString();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(chip)) {
            List<Path> sorted = new ArrayList<>();
            for (Path p : files) sorted.add(p);
            sorted.sort(Comparator.comparing(Path::toString));
            for (Path f : sorted) {
                String fn = f.getFileName().toString();
                boolean isPwm = fn.matches("pwm[0-9]+");
                if (!fn.endsWith("_input") && !isPwm) continue;
                String stem = isPwm ? fn : fn.substring(0, fn.length() - "_input".length());
                String kind = kindOf(stem);
                if (kind == null) continue;
                double raw;
                try {
                    raw = Double.parseDouble(readText(f));
                } catch (Exception e) {
                    continue;
                }
                String label = readText(chip.resolve(stem + "_label"));
                if (label.isBlank()) label = stem;
                double value = raw;
                String unit = "";
                switch (kind) {
                    case "temperature" -> { value = raw / 1000.0; unit = "C"; }
                    case "fan" -> { value = raw; unit = "RPM"; }
                    case "voltage" -> { value = raw / 1000.0; unit = "V"; }
                    case "power" -> { value = raw / 1000000.0; unit = "W"; }
                    case "pwm" -> { value = raw / 255.0 * 100.0; unit = "%"; }
                    default -> { }
                }
                out.add(new Reading(name, kind, label, value, unit, f.toString()));
            }
        } catch (Exception e) {
            Log.warn("sensor chip unreadable at " + chip + ": " + Log.describe(e));
        }
        return out;
    }

    private static String kindOf(String stem) {
        String s = stem.replaceAll("[0-9]+$", "");
        switch (s) {
            case "temp": return "temperature";
            case "fan": return "fan";
            case "in": return "voltage";
            case "power": return "power";
            case "pwm": return "pwm";
            default: return null;
        }
    }

    private static String readText(Path p) {
        try {
            if (!Files.isReadable(p)) return "";
            String s = Files.readString(p, StandardCharsets.UTF_8).trim();
            return s;
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * GPU clocks, temperature, fan and utilisation through the vendor's own interface. nvidia-smi exists on
     * both Linux and Windows, so the same call answers on either. If it is not installed the answer is a
     * reason, not a zero.
     */
    public static List<String> readNvidiaClocks() {
        List<String> out = new ArrayList<>();
        try {
            ProcessBuilder pb = new ProcessBuilder("nvidia-smi",
                    "--query-gpu=name,clocks.sm,clocks.mem,temperature.gpu,fan.speed,utilization.gpu,memory.used,memory.total",
                    "--format=csv,noheader,nounits");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder b = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) b.append(line).append('\n');
            }
            boolean done = p.waitFor(3, TimeUnit.SECONDS);
            if (!done) { p.destroyForcibly(); return out; }
            for (String line : b.toString().split("\n")) {
                if (line.isBlank() || line.toLowerCase().contains("not supported")) continue;
                String[] f = line.split(",");
                if (f.length < 8) continue;
                out.add(trim(f[0]) + ": " + trim(f[1]) + " MHz core, " + trim(f[2]) + " MHz memory, "
                        + trim(f[3]) + " C, fan " + trim(f[4]) + "%, " + trim(f[5]) + "% utilisation, "
                        + trim(f[6]) + " of " + trim(f[7]) + " MB memory");
            }
        } catch (Exception e) {
            if (!nvidiaAbsent) {
                nvidiaAbsent = true;
                Log.info("nvidia-smi did not answer, so graphics readings come from what the operating system publishes");
            }
        }
        return out;
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }

    /** Why there is no vendor graphics reading, phrased for the page. */
    public static String graphicsReason() {
        if (!readNvidiaClocks().isEmpty()) return "";
        return com.dsx.i18n.T.t("This build reads graphics clocks, fan and utilisation through nvidia-smi, the tool the graphics driver installs, and it did not answer. The operating system does not publish those figures on its own.");
    }
}
