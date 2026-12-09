package com.dsx.desktop.taskbar;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * The process that puts the taskbar back when the app cannot.
 *
 * <p>Started detached from the packaged javaw and the same jar, so it shares the JRE and JNA that already ship and needs
 * nothing installed. It has two jobs, and they are the same code path:
 *
 * <ul>
 *   <li>{@code --watch <pid>}: while the state file says the taskbar is hidden, restore it when that pid is gone, or
 *       when the app's heartbeat in the file is older than {@link TaskbarGuard#STALE_MS}. The second case is why this
 *       is not a plain pid watch: an app that hangs is still alive, and a hung app cannot put its own taskbar back.</li>
 *   <li>{@code --restore-if-hidden}: the sign-in restore. If the state file says the taskbar was hidden, restore it now
 *       and clear the file, whatever the pid says, because a machine that restarted with the taskbar hidden must come
 *       back with it showing.</li>
 * </ul>
 *
 * <p>It never kills anything, never hides anything, and exits as soon as the state file is gone or says the taskbar is
 * showing, so it does not outlive the condition it was started for.
 */
public final class TaskbarWatchdog {

    /** How often the state file is read. Faster than the heartbeat, so one missed write is never mistaken for a hang. */
    private static final int POLL_MS = 1000;

    private TaskbarWatchdog() { }

    public static void main(String[] args) {
        try {
            if (args.length >= 1 && "--restore-if-hidden".equals(args[0])) {
                restoreIfHidden();
                return;
            }
            if (args.length >= 2 && "--watch".equals(args[0])) {
                watch(Long.parseLong(args[1]));
                return;
            }
            Log.warn("taskbar watchdog: started with no job to do, args=" + String.join(" ", args));
        } catch (Throwable t) {
            // A watchdog that dies silently is the failure it exists to prevent, so it puts the taskbar back on its way out.
            Log.error("taskbar watchdog failed, restoring the taskbar", t);
            TaskbarGuard.restoreFromOutside();
        }
    }

    private static void restoreIfHidden() {
        Path f = TaskbarGuard.stateFile();
        if (!Files.isRegularFile(f)) return;
        Map<String, Object> state = read(f);
        if (!isHiddenFlag(state)) {
            deleteQuietly(f);
            return;
        }
        TaskbarGuard.restoreFromOutside();
        Log.info("taskbar watchdog: restored at sign-in from " + f);
    }

    private static void watch(long pid) {
        Path f = TaskbarGuard.stateFile();
        Log.info("taskbar watchdog: watching pid " + pid + " through " + f);
        while (true) {
            if (!Files.isRegularFile(f)) return;                       // nothing is hidden any more
            Map<String, Object> state = read(f);
            if (!isHiddenFlag(state)) return;

            String why = null;
            ProcessHandle h = ProcessHandle.of(pid).orElse(null);
            if (h == null || !h.isAlive()) {
                why = "the app (pid " + pid + ") is gone";
            } else {
                long beat = number(state.get("heartbeat"));
                long age = System.currentTimeMillis() - beat;
                if (beat > 0 && age > TaskbarGuard.STALE_MS) {
                    why = "the app has not answered for " + (age / 1000) + "s, so it is hung";
                }
            }
            if (why != null) {
                TaskbarGuard.restoreFromOutside();
                Log.info("taskbar watchdog: restored because " + why);
                return;
            }
            try {
                Thread.sleep(POLL_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static boolean isHiddenFlag(Map<String, Object> state) {
        Object v = state.get("hidden");
        return v instanceof Boolean ? (Boolean) v : "true".equals(String.valueOf(v));
    }

    private static long number(Object o) {
        return o instanceof Number ? ((Number) o).longValue() : 0L;
    }

    private static Map<String, Object> read(Path f) {
        try {
            return Json.parseObject(new String(Files.readAllBytes(f), StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.warn("taskbar watchdog: state file unreadable, treating it as hidden: " + e.getMessage());
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("hidden", true);
            return m;
        }
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (Exception e) {
            Log.warn("taskbar watchdog: could not delete " + p + ": " + e.getMessage());
        }
    }
}
