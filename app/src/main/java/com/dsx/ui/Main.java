package com.dsx.ui;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/** Plain launcher: keeps JavaFX off the module path requirement so a fat jar or a classpath runtime works. */
public final class Main {

    /**
     * A first-frame failure used to be invisible on Windows: the launcher runs javaw with no console, so an exception
     * during startup left no window, no process and no trace anywhere. This writes the failure to a fixed path that
     * does not depend on the application's own logging having started, then lets the process fail as it would have.
     */
    public static void main(String[] args) {
        for (String arg : args) {
            if ("--self-check".equals(arg)) {
                // No window, no properties: the trust chain printed one fact per line and an exit code.
                System.exit(com.dsx.integration.SelfCheck.run(System.out));
            }
        }
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> writeStartupFailure("uncaught in thread " + t.getName(), e));
        try {
            DsxApp.main(args);
        } catch (Throwable e) {
            writeStartupFailure("startup", e);
            throw e;
        }
    }

    private static void writeStartupFailure(String where, Throwable e) {
        try {
            String appData = System.getenv("APPDATA");
            Path dir = appData == null
                    ? Paths.get(System.getProperty("user.home"), ".ryxo", "logs")
                    : Paths.get(appData, "Ryxo", "logs");
            Files.createDirectories(dir);
            StringWriter sw = new StringWriter();
            sw.write(LocalDateTime.now() + "  " + where + "  version " + DsxApp.version()
                    + "  os " + com.dsx.core.PlatformInfo.osDisplay()
                    + "  java " + System.getProperty("java.version") + System.lineSeparator());
            e.printStackTrace(new PrintWriter(sw));
            sw.write(System.lineSeparator());
            Files.write(dir.resolve("startup-failure.log"), sw.toString().getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            // Nothing useful can be done if even this fails; the process is already failing.
        }
    }
}
