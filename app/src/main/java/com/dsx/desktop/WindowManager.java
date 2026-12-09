package com.dsx.desktop;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * The window side of the app: which windows exist, and the three things a user asks of them - bring one to the
 * front, minimise it, close it gracefully. On Windows this uses the window API directly. On Linux it uses the
 * window tool that is installed (wmctrl), because X11 and Wayland give an ordinary application no portable way
 * to enumerate windows; when no tool is installed the answer says so instead of showing an empty list.
 */
public final class WindowManager {

    private static final int WM_CLOSE = 0x0010;
    private static final int SW_MINIMIZE = 6;

    private interface User32 extends Library {
        User32 INSTANCE = Native.load("user32", User32.class);
        boolean EnumWindows(EnumProc cb, Pointer lparam);
        boolean IsWindowVisible(Pointer hwnd);
        int GetWindowTextLengthW(Pointer hwnd);
        int GetWindowTextW(Pointer hwnd, char[] text, int max);
        int GetWindowThreadProcessId(Pointer hwnd, IntByReference pid);
        boolean SetForegroundWindow(Pointer hwnd);
        boolean ShowWindow(Pointer hwnd, int cmd);
        boolean PostMessageW(Pointer hwnd, int msg, Pointer w, Pointer l);
    }

    private interface EnumProc extends com.sun.jna.win32.StdCallLibrary.StdCallCallback {
        boolean invoke(Pointer hwnd, Pointer lparam);
    }

    /** One top-level window. */
    public static final class Win {
        public final String id;      // window handle as text: 0x... on Linux, the pointer value on Windows
        public final String title;
        public final int pid;

        public Win(String id, String title, int pid) {
            this.id = id; this.title = title; this.pid = pid;
        }

        public String line() { return title + "  (pid " + pid + ")"; }
    }

    private static String cachedOutput = "";
    private static String cachedReason = null;
    private static long cachedAt;

    /** Whether this platform and this machine can list windows at all, and why not when it cannot. */
    public static String unavailableReason() {
        if (PlatformInfo.WINDOWS) return "";
        long now = System.currentTimeMillis();
        if (cachedReason != null && now - cachedAt < 4000) return cachedReason;
        cachedAt = now;
        if (!hasWmctrl()) {
            cachedReason = "No window tool is installed. On Linux an ordinary application cannot enumerate windows by itself; "
                    + "installing wmctrl (or xdotool) lets this page list, raise, minimise and close them.";
            cachedOutput = "";
            return cachedReason;
        }
        try {
            Process p = new ProcessBuilder("wmctrl", "-l", "-p").redirectErrorStream(true).start();
            String text = read(p, 4);
            if (p.exitValue() != 0) {
                String msg = text.trim();
                cachedReason = "wmctrl is installed but it could not reach a window manager"
                        + (msg.isEmpty() ? "" : ": " + msg)
                        + " - a bare display without a window manager has no window list to show.";
                cachedOutput = "";
                return cachedReason;
            }
            cachedOutput = text;
            cachedReason = "";
            return "";
        } catch (Exception e) {
            cachedReason = "The window tool could not be run: " + Log.describe(e);
            cachedOutput = "";
            return cachedReason;
        }
    }

    public static boolean available() { return unavailableReason().isEmpty(); }

    public static List<Win> list() {
        if (PlatformInfo.WINDOWS) return listWindows();
        if (!available()) return new ArrayList<>();
        return parseWmctrl(cachedOutput);
    }

    /** Parses `wmctrl -l -p` output. Kept separate so it can be tested without a window server. */
    public static List<Win> parseWmctrl(String output) {
        List<Win> out = new ArrayList<>();
        if (output == null) return out;
        for (String line : output.split("\n")) {
            if (line.isBlank()) continue;
            String[] parts = line.trim().split("\\s+", 5);
            if (parts.length < 5) continue;
            int pid;
            try { pid = Integer.parseInt(parts[2]); } catch (Exception e) { continue; }
            out.add(new Win(parts[0], parts[4], pid));
        }
        return out;
    }

    private static boolean hasWmctrl() {
        try {
            Process p = new ProcessBuilder("which", "wmctrl").redirectErrorStream(true).start();
            String out = read(p, 3);
            return p.exitValue() == 0 && !out.isBlank();
        } catch (Exception e) {
            return false;
        }
    }

    private static List<Win> listWindows() {
        List<Win> out = new ArrayList<>();
        try {
            User32 u = User32.INSTANCE;
            u.EnumWindows((hwnd, lparam) -> {
                try {
                    if (!u.IsWindowVisible(hwnd)) return true;
                    int len = u.GetWindowTextLengthW(hwnd);
                    if (len <= 0) return true;
                    char[] buf = new char[len + 1];
                    u.GetWindowTextW(hwnd, buf, buf.length);
                    String title = new String(buf).trim();
                    if (title.isEmpty()) return true;
                    IntByReference pid = new IntByReference();
                    u.GetWindowThreadProcessId(hwnd, pid);
                    out.add(new Win(String.valueOf(Pointer.nativeValue(hwnd)), title, pid.getValue()));
                } catch (Throwable ignored) { }
                return true;
            }, Pointer.NULL);
        } catch (Throwable t) {
            Log.warn("window enumeration failed: " + Log.describe(t));
        }
        return out;
    }

    public static String focus(Win w) {
        if (PlatformInfo.WINDOWS) {
            try {
                Pointer h = new Pointer(Long.parseLong(w.id));
                return User32.INSTANCE.SetForegroundWindow(h) ? "Brought to the front: " + w.title : "Windows refused to bring that window forward.";
            } catch (Throwable t) { return "Could not raise the window: " + Log.describe(t); }
        }
        return runWmctrl("-i", "-a", w.id, "Brought to the front: " + w.title);
    }

    public static String minimize(Win w) {
        if (PlatformInfo.WINDOWS) {
            try {
                Pointer h = new Pointer(Long.parseLong(w.id));
                return User32.INSTANCE.ShowWindow(h, SW_MINIMIZE) ? "Minimised: " + w.title : "Windows refused to minimise that window.";
            } catch (Throwable t) { return "Could not minimise the window: " + Log.describe(t); }
        }
        return runWmctrl("-i", "-r", w.id, "-b", "add,hidden", "Minimised: " + w.title);
    }

    /** A close request, never a kill: the application decides how to shut down. */
    public static String close(Win w) {
        if (PlatformInfo.WINDOWS) {
            try {
                Pointer h = new Pointer(Long.parseLong(w.id));
                return User32.INSTANCE.PostMessageW(h, WM_CLOSE, Pointer.NULL, Pointer.NULL)
                        ? "Asked to close: " + w.title : "Windows refused the close request for that window.";
            } catch (Throwable t) { return "Could not ask the window to close: " + Log.describe(t); }
        }
        return runWmctrl("-i", "-c", w.id, "Asked to close: " + w.title);
    }

    private static String runWmctrl(String... args) {
        String last = args[args.length - 1];
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add("wmctrl");
            for (int i = 0; i < args.length - 1; i++) cmd.add(args[i]);
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = read(p, 5);
            return p.exitValue() == 0 ? last : "wmctrl refused: " + out.trim();
        } catch (Exception e) {
            return "Could not reach the window tool: " + Log.describe(e);
        }
    }

    private static String read(Process p, int seconds) throws Exception {
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
        }
        if (!p.waitFor(seconds, TimeUnit.SECONDS)) p.destroyForcibly();
        return b.toString();
    }
}
