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
     * The exit codes of {@code --self-check}. Each state a runner can meet has its own number, so a runner cannot record
     * a broken Infinity build as the expected answer from Lite: before this, "no record found", "this edition carries
     * no checker" and "the checker could not run" all left through 2.
     */
    public static final int CHECK_TRUSTED = 0;
    public static final int CHECK_REFUSED = 1;
    public static final int CHECK_NO_RECORD = 2;
    public static final int CHECK_NO_CHAIN = 3;
    public static final int CHECK_BROKEN = 4;

    /**
     * A first-frame failure used to be invisible on Windows: the launcher runs javaw with no console, so an exception
     * during startup left no window, no process and no trace anywhere. This writes the failure to a fixed path that
     * does not depend on the application's own logging having started, then lets the process fail as it would have.
     */
    private static void listPages() {
        javafx.application.Platform.startup(() -> {
            int code = 0;
            try {
                com.dsx.core.Settings settings = new com.dsx.core.Settings(com.dsx.core.AppPaths.root().resolve("settings.json"));
                Shell shell = new Shell(new AppContext(settings), new javafx.stage.Stage());
                for (String id : shell.pageIds()) System.out.println("page " + id);
            } catch (Throwable t) {
                System.out.println("ryxo-pages: could not build the shell: " + t);
                code = 1;
            }
            javafx.application.Platform.exit();
            System.exit(code);
        });
    }

    public static void main(String[] args) {
        for (String arg : args) {
            if ("--list-pages".equals(arg)) {
                // The page ids this build carries, one per line, in the order the shell registers them. A checker that
                // finds a page by its translated label breaks the day a label changes - and the labels changed today -
                // so the ids are printed here, where nothing is translated.
                listPages();
                return;
            }
            if ("--self-check".equals(arg)) {
                // No window, no properties: the trust chain printed one fact per line and an exit code.
                //
                // The capability is the class itself, never the edition stamp the jar carries. The stamp is a claim a
                // cut jar can lose or inherit: a jar stamped lite that still carries the checker used to answer "this
                // edition carries no trust chain" and exit without checking anything, and a cut jar whose stamp went
                // missing named itself infinity and took the real checker. The class is present or it is not, and that
                // is the only question the check that proves what a build is may ask about the build.
                Class<?> check;
                try {
                    check = Class.forName("com.dsx.integration.SelfCheck");
                } catch (ClassNotFoundException absent) {
                    System.out.println("ryxo-check: this build carries no trust chain to check");
                    System.exit(CHECK_NO_CHAIN);
                    return;
                } catch (LinkageError broken) {
                    // the class is in the package and something it needs is not: that is a broken build, not a Lite one
                    System.out.println("ryxo-check: the checker could not be loaded: " + broken);
                    System.exit(CHECK_BROKEN);
                    return;
                }
                try {
                    System.exit((Integer) check.getMethod("run", java.io.PrintStream.class).invoke(null, System.out));
                } catch (Exception | LinkageError e) {
                    System.out.println("ryxo-check: the checker could not run: " + e);
                    System.exit(CHECK_BROKEN);
                }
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
