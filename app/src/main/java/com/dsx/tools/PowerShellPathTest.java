package com.dsx.tools;

import com.dsx.core.PowerShell;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/** The media widget said PowerShell was missing on a machine that ships it. This holds the lookup to account. */
public final class PowerShellPathTest {
    public static void main(String[] a) throws Exception {
        int failures = 0;
        Path root = Files.createTempDirectory("ps-root-");
        Path sys = root.resolve("System32").resolve("WindowsPowerShell").resolve("v1.0");
        Files.createDirectories(sys);
        Files.writeString(sys.resolve("powershell.exe"), "");
        Path onPath = Files.createTempDirectory("ps-path-");
        Files.writeString(onPath.resolve("powershell.exe"), "");
        Path bare = Files.createTempDirectory("ps-bare-");
        Files.writeString(bare.resolve("powershell"), "");

        String system = PowerShell.resolve(root.toString(), bare.toString(), File::isFile);
        failures += check("the system path wins over a bare name on PATH",
                system != null && system.endsWith("powershell.exe") && system.contains("WindowsPowerShell"));

        String fromPath = PowerShell.resolve("/nonexistent-root", onPath.toString(), File::isFile);
        failures += check("PATH is used when the system path has none",
                fromPath != null && fromPath.equals(onPath.resolve("powershell.exe").toString()));

        String none = PowerShell.resolve("/nonexistent-root", bare.toString(), File::isFile);
        failures += check("a file named powershell without .exe is not PowerShell", none == null);

        // A PATH entry wrapped in double quotes, which is how an installer writes a folder with a space in its name,
        // and an entry with a trailing space from a hand-edited PATH: both are the folder, not a different one.
        String quoted = PowerShell.resolve("/nonexistent-root", "\"" + onPath + "\"", File::isFile);
        failures += check("a quoted PATH entry is the folder it names",
                quoted != null && quoted.equals(onPath.resolve("powershell.exe").toString()));
        String spaced = PowerShell.resolve("/nonexistent-root", onPath + " ", File::isFile);
        failures += check("a PATH entry with a trailing space still resolves",
                spaced != null && spaced.equals(onPath.resolve("powershell.exe").toString()));

        String nothing = PowerShell.resolve(null, null, File::isFile);
        failures += check("no system root and no PATH means none", nothing == null);

        System.out.println(failures == 0 ? "PowerShellPathTest: all checks passed" : "PowerShellPathTest: " + failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
