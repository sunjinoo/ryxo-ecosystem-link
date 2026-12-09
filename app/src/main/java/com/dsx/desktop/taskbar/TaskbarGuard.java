package com.dsx.desktop.taskbar;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hiding and restoring the real Windows taskbar, with the guarantee made structural rather than hopeful.
 *
 * <p>The taskbar is hidden with the same call Windows itself uses, ShowWindow on the Shell_TrayWnd window and on every
 * Shell_SecondaryTrayWnd a multi-monitor machine has, not by drawing over it. Before the first call, a state file is
 * written that says the taskbar is hidden, which process hid it, and when that process last answered. A second process
 * of the packaged runtime, started detached from the same javaw and jar, watches that file: it restores the taskbar
 * when the pid is gone, when the heartbeat in the file has gone stale because the app stopped answering, or at sign-in.
 *
 * <p>Every failure path leaves the taskbar alone. If the state file cannot be written, if the watchdog cannot be
 * started, or if the hide itself does not take effect, the taskbar is not hidden, the file is removed and the reason is
 * returned rather than logged and forgotten. A hidden taskbar with nothing left to restore it is the one outcome this
 * class refuses to produce.
 */
public final class TaskbarGuard {

    /** Written before the taskbar is touched, read by the watchdog and by the sign-in restore. */
    public static final String STATE_NAME = "taskbar-hidden.json";
    /** How often the app writes that it is still alive while the taskbar is hidden. */
    public static final int HEARTBEAT_MS = 2000;
    /** How stale that heartbeat may get before the watchdog treats the app as hung and restores the taskbar. */
    public static final int STALE_MS = 15000;
    /** The Run value the sign-in restore is written to. */
    public static final String RUN_VALUE = "RyxoTaskbarRestore";
    /**
     * The watchdog, by name. It is never named as a type here: a copy of the build with that one file missing would
     * otherwise throw NoClassDefFoundError out of enable() instead of returning the reason it cannot hide anything.
     */
    public static final String WATCHDOG_CLASS = "com.dsx.desktop.taskbar.TaskbarWatchdog";

    private static final int SW_HIDE = 0;
    private static final int SW_SHOW = 5;

    private static Thread heartbeat;
    private static volatile boolean hidden;
    private static volatile String lastProblem = "";

    private TaskbarGuard() { }

    public static final class Result {
        public final boolean ok;
        public final String message;
        Result(boolean ok, String message) { this.ok = ok; this.message = message; }
        public static Result ok(String m) { return new Result(true, m); }
        public static Result no(String m) { return new Result(false, m); }
    }

    public static Path stateFile() { return AppPaths.root().resolve(STATE_NAME); }

    public static boolean isHidden() { return hidden || Files.isRegularFile(stateFile()); }

    public static String lastProblem() { return lastProblem; }

    /** The windows Windows itself uses for the taskbar: the primary one and every secondary on a multi-monitor machine. */
    private static List<HWND> trayWindows() {
        List<HWND> found = new ArrayList<>();
        HWND primary = User32.INSTANCE.FindWindow("Shell_TrayWnd", null);
        if (primary != null) found.add(primary);
        User32.INSTANCE.EnumWindows((hwnd, data) -> {
            char[] name = new char[256];
            User32.INSTANCE.GetClassName(hwnd, name, name.length);
            if (new String(name).trim().startsWith("Shell_SecondaryTrayWnd")) found.add(hwnd);
            return true;
        }, null);
        return found;
    }

    private static int visibleCount() {
        int n = 0;
        for (HWND h : trayWindows()) if (User32.INSTANCE.IsWindowVisible(h)) n++;
        return n;
    }

    /**
     * Hides the taskbar, or leaves it alone and says why. The order is the guarantee: the state file first, then the
     * watchdog, and only then the window call.
     */
    public static synchronized Result enable() {
        if (!PlatformInfo.WINDOWS) return Result.no("The Windows taskbar only exists on Windows.");
        if (isHidden()) return Result.ok("The taskbar is already hidden.");
        if (trayWindows().isEmpty()) return Result.no("Windows did not report a taskbar window, so nothing was hidden.");
        if (!watchdogPresent()) {
            lastProblem = "The watchdog program is missing from this copy of the build, so the taskbar was not hidden.";
            return Result.no(lastProblem);
        }

        long pid = ProcessHandle.current().pid();
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("hidden", true);
        state.put("pid", pid);
        state.put("visibleBefore", visibleCount());
        state.put("hidAt", System.currentTimeMillis());
        state.put("heartbeat", System.currentTimeMillis());
        try {
            Files.createDirectories(stateFile().getParent());
            Files.write(stateFile(), Json.write(state).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.error("taskbar: the state file could not be written, so the taskbar was not hidden", e);
            lastProblem = "The state file could not be written, so the taskbar was not hidden: " + e.getMessage();
            return Result.no(lastProblem);
        }

        if (!startWatchdog(pid)) {
            deleteQuietly(stateFile());
            lastProblem = "The watchdog process could not be started, so the taskbar was not hidden.";
            return Result.no(lastProblem);
        }
        writeRunEntry();

        for (HWND h : trayWindows()) User32.INSTANCE.ShowWindow(h, SW_HIDE);
        if (visibleCount() > 0) {
            for (HWND h : trayWindows()) User32.INSTANCE.ShowWindow(h, SW_SHOW);
            stopWatchdogByState();
            deleteQuietly(stateFile());
            lastProblem = "Windows did not hide the taskbar, so it was left as it was.";
            return Result.no(lastProblem);
        }
        hidden = true;
        startHeartbeat(pid);
        Log.info("taskbar: hidden by pid " + pid + ", watchdog started, state at " + stateFile());
        return Result.ok("The taskbar is hidden. A separate watchdog process puts it back if Ryxo stops or stops answering.");
    }

    /** Puts the taskbar back and clears everything that could restore it again. Safe to call when it is not hidden. */
    public static synchronized Result disable() {
        restoreWindows();
        hidden = false;
        stopHeartbeat();
        deleteQuietly(stateFile());
        deleteRunEntry();
        return Result.ok("The Windows taskbar is showing.");
    }

    /** The watchdog's and the sign-in path's restore: the window call plus the file, never the app's own shutdown. */
    static synchronized void restoreFromOutside() {
        restoreWindows();
        deleteQuietly(stateFile());
    }

    private static void restoreWindows() {
        for (HWND h : trayWindows()) User32.INSTANCE.ShowWindow(h, SW_SHOW);
    }

    private static void startHeartbeat(long pid) {
        stopHeartbeat();
        Thread t = new Thread(() -> {
            while (hidden && !Thread.currentThread().isInterrupted()) {
                try {
                    Map<String, Object> state = new LinkedHashMap<>();
                    state.put("hidden", true);
                    state.put("pid", pid);
                    state.put("heartbeat", System.currentTimeMillis());
                    Files.write(stateFile(), Json.write(state).getBytes(StandardCharsets.UTF_8));
                } catch (Exception e) {
                    Log.warn("taskbar: heartbeat write failed: " + e.getMessage());
                }
                try {
                    Thread.sleep(HEARTBEAT_MS);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "taskbar-heartbeat");
        t.setDaemon(true);
        heartbeat = t;
        t.start();
    }

    private static void stopHeartbeat() {
        if (heartbeat != null) {
            heartbeat.interrupt();
            heartbeat = null;
        }
    }

    /** Whether the watchdog class is in this copy of the build. Asked by name, so asking cannot fail the class. */
    private static boolean watchdogPresent() {
        try {
            Class.forName(WATCHDOG_CLASS, false, TaskbarGuard.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            Log.warn("taskbar: the watchdog class is not present (" + t.getClass().getSimpleName() + ")");
            return false;
        }
    }

    /** The packaged runtime's own windowless launcher, so the watchdog is the same JRE the app is running on. */
    private static String javawPath() {
        String sep = java.io.File.separator;
        String exe = PlatformInfo.WINDOWS ? "javaw.exe" : "java";
        return System.getProperty("java.home") + sep + "bin" + sep + exe;
    }

    private static String watchdogCommand(boolean restoreOnly) {
        String javaw = javawPath();
        String cp = System.getProperty("java.class.path", "");
        StringBuilder sb = new StringBuilder();
        sb.append('"').append(javaw).append("\" -cp \"").append(cp).append("\" ")
          .append(WATCHDOG_CLASS);
        if (restoreOnly) sb.append(" --restore-if-hidden");
        else sb.append(" --watch ").append(ProcessHandle.current().pid());
        return sb.toString();
    }

    /** Starts the watchdog and waits long enough to know it is alive rather than assuming a process started. */
    private static boolean startWatchdog(long pid) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    javawPath(),
                    "-cp", System.getProperty("java.class.path", ""),
                    WATCHDOG_CLASS, "--watch", String.valueOf(pid));
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            Process p = pb.start();
            Thread.sleep(400);
            if (!p.isAlive()) {
                Log.warn("taskbar: the watchdog exited immediately, code " + p.exitValue());
                return false;
            }
            return true;
        } catch (Exception e) {
            Log.error("taskbar: the watchdog could not be started", e);
            return false;
        }
    }

    private static void stopWatchdogByState() {
        // The watchdog sees the state file go and exits on its own; nothing is killed here.
        deleteQuietly(stateFile());
    }

    /** The sign-in restore, so a machine that restarted with the taskbar hidden gets it back before anything else. */
    private static void writeRunEntry() {
        try {
            new ProcessBuilder("reg", "add", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run",
                    "/v", RUN_VALUE, "/t", "REG_SZ", "/d", watchdogCommand(true), "/f")
                    .redirectErrorStream(true).start().waitFor();
        } catch (Exception e) {
            Log.warn("taskbar: the sign-in restore entry could not be written: " + e.getMessage());
        }
    }

    private static void deleteRunEntry() {
        try {
            new ProcessBuilder("reg", "delete", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run",
                    "/v", RUN_VALUE, "/f").redirectErrorStream(true).start().waitFor();
        } catch (Exception e) {
            Log.warn("taskbar: the sign-in restore entry could not be removed: " + e.getMessage());
        }
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (Exception e) {
            Log.warn("taskbar: could not delete " + p + ": " + e.getMessage());
        }
    }
}
