package com.dsx.gaming;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Raises a game's process priority and puts it back afterwards.
 *
 * On Linux the priority is the nice value: lowering it needs root or CAP_SYS_NICE, so when the app does not
 * have that privilege the change is refused and the report says exactly what would have to be granted. On
 * Windows it uses SetPriorityClass through the platform API, which an ordinary user can do for its own
 * processes. Nothing is ever reported as changed unless the operating system accepted the change.
 */
public final class ProcessPriority {

    /** HIGH_PRIORITY_CLASS and NORMAL_PRIORITY_CLASS from the Windows API. */
    private static final int HIGH_PRIORITY_CLASS = 0x00000080;
    private static final int NORMAL_PRIORITY_CLASS = 0x00000020;
    private static final int PROCESS_SET_INFORMATION = 0x0200;

    private interface Kernel32 extends Library {
        Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class);
        com.sun.jna.Pointer OpenProcess(int access, boolean inherit, int pid);
        boolean SetPriorityClass(com.sun.jna.Pointer handle, int cls);
        boolean CloseHandle(com.sun.jna.Pointer handle);
    }

    /** One priority change and what really happened. */
    public static final class Change {
        public final int pid;
        public final int before;
        public final int after;
        public final boolean applied;
        public final String report;

        Change(int pid, int before, int after, boolean applied, String report) {
            this.pid = pid; this.before = before; this.after = after;
            this.applied = applied; this.report = report;
        }
    }

    /** Nice value the process runs at now, or Integer.MIN_VALUE when it cannot be read. */
    public static int niceOf(int pid) {
        if (PlatformInfo.WINDOWS) return Integer.MIN_VALUE;
        try {
            String stat = Files.readString(Path.of("/proc/" + pid + "/stat"), StandardCharsets.UTF_8);
            int close = stat.lastIndexOf(')');
            if (close < 0) return Integer.MIN_VALUE;
            String[] rest = stat.substring(close + 2).trim().split("\\s+");
            // field 1 of the remainder is state (field 3 of the file); nice is field 19 of the file
            return Integer.parseInt(rest[16]);
        } catch (Exception e) {
            return Integer.MIN_VALUE;
        }
    }

    /** Above normal is -5, high is -10 on Linux; high priority class on Windows. */
    public static Change raise(int pid, boolean high) {
        if (pid <= 0) return new Change(pid, 0, 0, false, "No game process to raise.");
        if (PlatformInfo.WINDOWS) return raiseWindows(pid, high);
        int before = niceOf(pid);
        int target = high ? -10 : -5;
        if (before == Integer.MIN_VALUE) {
            return new Change(pid, 0, 0, false, "Could not read the priority of process " + pid + ", so nothing was changed.");
        }
        if (before <= target) {
            return new Change(pid, before, before, true, "Already at nice " + before + ", which is at or above the target.");
        }
        String err = renice(pid, target);
        int after = niceOf(pid);
        if (err == null && after == target) {
            Log.info("priority of " + pid + " raised from " + before + " to " + target);
            return new Change(pid, before, after, true, "Priority raised from nice " + before + " to " + target + ".");
        }
        String why = err == null || err.isBlank() ? "the kernel did not apply it" : err.trim();
        return new Change(pid, before, after, false,
                "Priority not raised (stays at nice " + before + "): " + why
                        + ". Lowering a process's nice value needs root or the CAP_SYS_NICE capability; "
                        + "grant the app that permission, or run it elevated, and it will apply.");
    }

    /** Puts the priority back where it was before the app touched it. */
    public static Change restore(int pid, int niceValue) {
        if (pid <= 0 || niceValue == Integer.MIN_VALUE) {
            return new Change(pid, niceValue, niceValue, false, "Nothing recorded to restore for this process.");
        }
        if (PlatformInfo.WINDOWS) {
            try {
                com.sun.jna.Pointer h = Kernel32.INSTANCE.OpenProcess(PROCESS_SET_INFORMATION, false, pid);
                if (h == null) return new Change(pid, 0, 0, false, "Could not open process " + pid + " to restore its priority.");
                boolean ok = Kernel32.INSTANCE.SetPriorityClass(h, NORMAL_PRIORITY_CLASS);
                Kernel32.INSTANCE.CloseHandle(h);
                return new Change(pid, 0, 0, ok, ok ? "Priority restored to normal." : "Priority could not be restored.");
            } catch (Throwable t) {
                return new Change(pid, 0, 0, false, "Priority could not be restored: " + Log.describe(t));
            }
        }
        int now = niceOf(pid);
        if (now == niceValue) return new Change(pid, now, now, true, "Priority was already back at nice " + now + ".");
        String err = renice(pid, niceValue);
        int after = niceOf(pid);
        boolean ok = err == null && after == niceValue;
        return new Change(pid, now, after, ok, ok
                ? "Priority restored to nice " + niceValue + "."
                : "Priority not restored (stays at " + now + "): " + (err == null ? "the process is gone" : err.trim()));
    }

    private static Change raiseWindows(int pid, boolean high) {
        try {
            com.sun.jna.Pointer h = Kernel32.INSTANCE.OpenProcess(PROCESS_SET_INFORMATION, false, pid);
            if (h == null) return new Change(pid, 0, 0, false, "Could not open process " + pid + " to raise its priority.");
            boolean ok = Kernel32.INSTANCE.SetPriorityClass(h, high ? HIGH_PRIORITY_CLASS : 0x00008000);
            Kernel32.INSTANCE.CloseHandle(h);
            return new Change(pid, 0, 0, ok, ok
                    ? "Priority set to " + (high ? "high" : "above normal") + " through the Windows API."
                    : "Windows refused the priority change for process " + pid + ".");
        } catch (Throwable t) {
            return new Change(pid, 0, 0, false, "Priority change failed: " + Log.describe(t));
        }
    }

    /** Runs renice; returns null on success, or the tool's complaint. */
    private static String renice(int pid, int value) {
        try {
            Process p = new ProcessBuilder("renice", "-n", String.valueOf(value), "-p", String.valueOf(pid))
                    .redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append(' ');
            }
            boolean done = p.waitFor(5, TimeUnit.SECONDS);
            if (!done) { p.destroyForcibly(); return "renice did not answer"; }
            return p.exitValue() == 0 ? null : out.toString().trim();
        } catch (Exception e) {
            return Log.describe(e);
        }
    }
}
