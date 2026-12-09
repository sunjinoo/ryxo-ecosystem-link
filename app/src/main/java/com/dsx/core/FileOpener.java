package com.dsx.core;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Opens a folder or file in the system's own handler on every platform RYXO runs on.
 *
 * <p>The AWT desktop API is not available on every Linux desktop and reports itself unsupported on some headless
 * configurations, so it is tried first and then the platform's own opener command is used. Nothing here reports a
 * missing capability to the user: either the folder opens, or the failure is a real one and says what it was.
 */
public final class FileOpener {

    private FileOpener() {
    }

    /** Opens the path and returns the route that worked, or throws with the reason it did not. */
    public static String open(Path path) throws IOException {
        if (path == null) throw new IOException("no path");
        if (!path.toFile().exists()) throw new IOException(path + " does not exist");

        if (Desktop.isDesktopSupported()) {
            Desktop d = Desktop.getDesktop();
            if (d.isSupported(Desktop.Action.OPEN)) {
                try {
                    d.open(path.toFile());
                    return "desktop";
                } catch (IOException | UnsupportedOperationException | SecurityException e) {
                    // fall through to the platform command
                }
            }
        }

        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        List<String> command;
        if (os.contains("win")) command = List.of("explorer.exe", path.toAbsolutePath().toString());
        else if (os.contains("mac")) command = List.of("open", path.toAbsolutePath().toString());
        else command = List.of("xdg-open", path.toAbsolutePath().toString());

        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
            // xdg-open returns quickly; give it a moment so a missing helper is caught here rather than silently.
            if (!p.waitFor(4, java.util.concurrent.TimeUnit.SECONDS)) return command.get(0);
            if (p.exitValue() == 0) return command.get(0);
            throw new IOException(command.get(0) + " exited with " + p.exitValue());
        } catch (IOException e) {
            throw new IOException("no handler for " + path.getFileName() + " (" + command.get(0) + ": " + e.getMessage() + ")", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted while opening " + path.getFileName(), e);
        }
    }
}
