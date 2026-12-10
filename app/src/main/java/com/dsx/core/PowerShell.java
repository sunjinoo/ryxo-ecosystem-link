package com.dsx.core;

import java.io.File;
import java.util.function.Predicate;

/**
 * Where powershell.exe actually is.
 *
 * <p>The media widget asked for a binary called {@code powershell} on PATH, with no extension and no system path,
 * so on Windows it never found the one PowerShell that ships with the system and said "PowerShell is not
 * available" on a machine that has it. The system path is tried first, then PATH, and the file must be named
 * {@code powershell.exe}.
 */
public final class PowerShell {
    private PowerShell() { }

    /** Names the tool that PATH resolution could not find, so a reader can tell it from a refusal. */
    private static void missing(String tool) {
        com.dsx.core.Log.info("powershell: " + tool + " is not on PATH, so PATH resolution did not find it");
    }

    /** The full path to powershell.exe, or null when this system has none. */
    public static String exe() {
        String found = resolve(System.getenv("SystemRoot"), System.getenv("PATH"), f -> f.isFile() && f.canExecute());
        if (found == null || found.isBlank()) missing("powershell.exe");
        return found;
    }

    /** The same rule, with the environment passed in so it can be held to a test. */
    public static String resolve(String systemRoot, String path, Predicate<File> usable) {
        if (systemRoot != null && !systemRoot.isBlank()) {
            File f = new File(new File(new File(new File(systemRoot), "System32"), "WindowsPowerShell"),
                    "v1.0").toPath().resolve("powershell.exe").toFile();
            if (usable.test(f)) return f.getAbsolutePath();
        }
        if (path != null) {
            for (String dir : path.split(File.pathSeparator)) {
                if (dir.isBlank()) continue;
                File f = new File(dir, "powershell.exe");
                if (usable.test(f)) return f.getAbsolutePath();
            }
        }
        return null;
    }
}
