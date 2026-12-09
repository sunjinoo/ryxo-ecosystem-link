package com.dsx.tools;

import com.dsx.system.Sensors;

import java.nio.file.Files;
import java.nio.file.Path;

/** Headless proof of the sensor reader against a fixture tree that looks like /sys/class/hwmon. */
public final class SensorsTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("ryxo-hwmon");

        Path core = Files.createDirectories(root.resolve("hwmon0"));
        Files.writeString(core.resolve("name"), "coretemp\n");
        Files.writeString(core.resolve("temp1_input"), "45000\n");
        Files.writeString(core.resolve("temp1_label"), "Package id 0\n");
        Files.writeString(core.resolve("temp2_input"), "41000\n");
        Files.writeString(core.resolve("temp2_label"), "Core 0\n");

        Path gpu = Files.createDirectories(root.resolve("hwmon1"));
        Files.writeString(gpu.resolve("name"), "amdgpu\n");
        Files.writeString(gpu.resolve("fan1_input"), "1200\n");
        Files.writeString(gpu.resolve("fan1_label"), "fan1\n");
        Files.writeString(gpu.resolve("pwm1"), "128\n");
        Files.writeString(gpu.resolve("power1_input"), "45000000\n");
        Files.writeString(gpu.resolve("temp1_input"), "56000\n");

        Path nvme = Files.createDirectories(root.resolve("hwmon2"));
        Files.writeString(nvme.resolve("name"), "nvme\n");
        Files.writeString(nvme.resolve("temp1_input"), "38000\n");

        Path empty = Files.createDirectories(root.resolve("hwmon3"));
        Files.writeString(empty.resolve("name"), "acpitz\n");

        Sensors s = Sensors.readFrom(root);
        failures += check("the reader finds every chip", s.readings.size() == 7);
        failures += check("temperatures are converted from millidegrees",
                s.of("temperature").get(0).value == 45.0);
        failures += check("a driver label is kept", s.of("temperature").get(0).label.equals("Package id 0"));
        failures += check("an unlabelled sensor falls back to its own name",
                s.of("temperature").stream().anyMatch(r -> r.label.equals("temp1") && r.chip.equals("amdgpu")));
        failures += check("fan speed is read in RPM",
                s.of("fan").size() == 1 && s.of("fan").get(0).value == 1200.0);
        failures += check("PWM is converted to a percentage",
                s.of("pwm").size() == 1 && Math.abs(s.of("pwm").get(0).value - 50.2) < 0.2);
        failures += check("power is converted to watts",
                s.of("power").size() == 1 && s.of("power").get(0).value == 45.0);
        failures += check("the chip name is carried on each reading",
                s.of("temperature").stream().anyMatch(r -> r.chip.equals("coretemp")));
        failures += check("the path each reading came from is recorded",
                s.of("fan").get(0).path.endsWith("fan1_input"));
        failures += check("a chip with no sensors adds nothing", s.readings.size() == 7);
        failures += check("a reading renders as one line with its unit",
                s.of("fan").get(0).line().endsWith("RPM"));

        Sensors none = Sensors.readFrom(root.resolve("does-not-exist"));
        failures += check("a missing sensor root is unavailable, not empty", !none.available());
        // On Windows the reason is deliberately a fixed sentence about /sys/class/hwmon and the vendor tool, and it
        // does not quote a path: asserting the path there failed the Windows run for a message that is correct.
        failures += check("the reason is stated, and names the path where the platform uses one",
                !none.unavailableReason.isBlank()
                        && (com.dsx.core.PlatformInfo.WINDOWS
                            || none.unavailableReason.contains("does-not-exist")));

        Path bare = Files.createTempDirectory("ryxo-hwmon-bare");
        Files.createDirectories(bare.resolve("hwmon0"));
        Sensors empty2 = Sensors.readFrom(bare);
        failures += check("chips that expose nothing are reported as a stated reason", !empty2.available());

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }

    private static int check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        return ok ? 0 : 1;
    }
}
