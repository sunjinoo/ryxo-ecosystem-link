package com.dsx.gaming;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import oshi.SystemInfo;
import oshi.software.os.OSProcess;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects a running game. On Windows it asks the foreground window and compares its rect with the screen size.
 * On other platforms fullscreen detection is not implemented, so it matches known game process names and says so.
 */
public final class GameDetector {
    private final SystemInfo si = new SystemInfo();

    public static final class Detection {
        public final boolean fullscreen;
        public final String process;
        public final String note;
        public Detection(boolean fullscreen, String process, String note) {
            this.fullscreen = fullscreen; this.process = process; this.note = note;
        }
    }

    private interface WinUser32 extends Library {
        WinUser32 INSTANCE = Native.load("user32", WinUser32.class);
        Pointer GetForegroundWindow();
        boolean GetWindowRect(Pointer hWnd, int[] rect);
        int GetWindowThreadProcessId(Pointer hWnd, int[] pid);
        int GetSystemMetrics(int index);
    }

    private static final int SM_CXSCREEN = 0;
    private static final int SM_CYSCREEN = 1;

    public Detection detect() {
        if (PlatformInfo.WINDOWS) {
            try {
                Pointer hwnd = WinUser32.INSTANCE.GetForegroundWindow();
                if (hwnd == null) return new Detection(false, "", "no foreground window");
                int[] pid = new int[1];
                WinUser32.INSTANCE.GetWindowThreadProcessId(hwnd, pid);
                String name = processName(pid[0]);
                int[] rect = new int[4];
                boolean ok = WinUser32.INSTANCE.GetWindowRect(hwnd, rect);
                int w = rect[2] - rect[0];
                int h = rect[3] - rect[1];
                int sw = WinUser32.INSTANCE.GetSystemMetrics(SM_CXSCREEN);
                int sh = WinUser32.INSTANCE.GetSystemMetrics(SM_CYSCREEN);
                boolean full = ok && w >= sw - 2 && h >= sh - 2;
                return new Detection(full, name, full ? T.t("foreground window covers the screen") : T.t("foreground window is windowed"));
            } catch (Throwable t) {
                Log.warn("fullscreen probe failed: " + Log.describe(t));
                return new Detection(false, "", T.t("fullscreen probe failed"));
            }
        }
        String best = guessFromProcesses();
        return new Detection(false, best, PlatformInfo.LINUX
                ? T.t("matching by process name on this platform")
                : T.t("fullscreen detection needs a desktop that reports window state, and this one does not"));
    }

    public String foregroundProcess() {
        if (!PlatformInfo.WINDOWS) return "";
        try {
            Pointer hwnd = WinUser32.INSTANCE.GetForegroundWindow();
            if (hwnd == null) return "";
            int[] pid = new int[1];
            WinUser32.INSTANCE.GetWindowThreadProcessId(hwnd, pid);
            return processName(pid[0]);
        } catch (Throwable t) {
            return "";
        }
    }

    private String processName(int pid) {
        try {
            OSProcess p = si.getOperatingSystem().getProcess(pid);
            if (p == null) return "";
            String name = p.getName();
            return name == null ? "" : name.replace(".exe", "");
        } catch (Exception e) {
            return "";
        }
    }

    private String guessFromProcesses() {
        List<String> names = new ArrayList<>();
        try {
            for (OSProcess p : si.getOperatingSystem().getProcesses()) {
                String n = p.getName();
                if (n != null) names.add(n.toLowerCase());
            }
        } catch (Exception ignored) { }
        for (String guess : new String[]{"steam", "wine", "proton", "lutris", "minecraft", "cs2", "dota2"}) {
            for (String n : names) if (n.contains(guess)) return guess;
        }
        return "";
    }
}
