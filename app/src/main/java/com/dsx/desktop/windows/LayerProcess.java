package com.dsx.desktop.windows;

/**
 * The single-instance rule for the desktop layer, kept away from the window code so it can be checked without a
 * toolkit: whether the process named in the layer's pid file is still a running copy of this app.
 */
public final class LayerProcess {

    private LayerProcess() { }

    /**
     * Whether the process named in the single-instance file is a running copy of this app.
     *
     * <p>Being in the process table is not enough. A layer that was killed can stay there as a zombie, which Java still
     * reports as alive while its command line is gone, and that left a file behind that stopped every later start from
     * opening the layer at all: the app said "already running" and showed nothing. An entry with no readable command
     * line is therefore treated as stale. A live process with a command line is only ours when it names our main class.
     */
    public static boolean running(long pid) {
        if (pid <= 0) return false;
        ProcessHandle handle = ProcessHandle.of(pid).orElse(null);
        if (handle == null || !handle.isAlive()) return false;
        String command = handle.info().commandLine().orElse("");
        if (command.isEmpty()) return false;
        // The class path contains the jar in every launch, so the jar name proves nothing; the entry point does.
        return command.contains("com.dsx.ui.Main");
    }
}
