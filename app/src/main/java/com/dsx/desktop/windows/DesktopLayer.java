package com.dsx.desktop.windows;

import com.dsx.core.Log;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;

/**
 * Puts a RYXO window on the Windows desktop itself, behind the icons, instead of over it.
 *
 * <p>The desktop in Windows is a window: Explorer's {@code Progman} owns it, and when a program asks it to spawn the
 * background layer, Explorer creates a {@code WorkerW} window that sits behind the icons and holds the wallpaper. A
 * window reparented into that {@code WorkerW} becomes part of the desktop: icons stay clickable and in front, the
 * taskbar and Start menu are untouched, and the layer is not an always-on-top window pretending to be the desktop.
 *
 * <p>Every call here is Windows-only and is guarded by {@link #available()}. It has been written against the documented
 * behaviour of these calls and compiled here, but it has never run on a Windows machine: until a capture from Windows
 * shows the layer behind the icons with the RYXO window closed, this class is untested and must be reported that way.
 */
public final class DesktopLayer {

    private static final int WM_SPAWN_WORKER = 0x052C;
    private static final int SMTO_NORMAL = 0x0000;
    private static final int GWL_STYLE = -16;
    private static final int WS_CHILD = 0x40000000L > 0 ? 0x40000000 : 0x40000000;
    private static final int WS_POPUP = 0x80000000;

    private DesktopLayer() {
    }

    /** True when this code can run at all: the layer is a Windows desktop mechanism and nothing else. */
    public static boolean available() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        return os.contains("win");
    }

    /** The outcome of one attach attempt, with the reason kept for the register and the report. */
    public static final class Result {
        public final boolean ok;
        public final String message;
        public final long workerw;

        Result(boolean ok, String message, long workerw) {
            this.ok = ok;
            this.message = message;
            this.workerw = workerw;
        }
    }

    /**
     * Asks Explorer for the desktop's background layer and returns its handle, or 0 when Explorer does not provide one.
     * The request is what makes Explorer create the layer on a session where it does not exist yet.
     */
    public static long findBackgroundLayer() {
        if (!available()) return 0;
        HWND progman = User32.INSTANCE.FindWindow("Progman", null);
        if (progman == null) return 0;
        com.sun.jna.platform.win32.WinDef.DWORDByReference unused = new com.sun.jna.platform.win32.WinDef.DWORDByReference();
        User32.INSTANCE.SendMessageTimeout(progman, WM_SPAWN_WORKER, new com.sun.jna.platform.win32.WinDef.WPARAM(0),
                new com.sun.jna.platform.win32.WinDef.LPARAM(0), SMTO_NORMAL, 1000, unused);
        final long[] found = {0};
        User32.INSTANCE.EnumWindows((hwnd, data) -> {
            char[] name = new char[64];
            User32.INSTANCE.GetClassName(hwnd, name, 64);
            if (!new String(name).trim().equals("WorkerW")) return true;
            // the layer that matters is the one carrying the shell view; the other WorkerW is an empty sibling
            HWND shell = User32.INSTANCE.FindWindowEx(hwnd, null, "SHELLDLL_DefView", null);
            if (shell != null) {
                found[0] = Pointer.nativeValue(hwnd.getPointer());
                return false;
            }
            return true;
        }, null);
        return found[0];
    }

    /** Reparents a window into the desktop's background layer so it draws behind the icons. */
    public static Result attach(long hwnd) {
        if (!available()) return new Result(false, "the desktop layer is a Windows mechanism; this build is not on Windows", 0);
        if (hwnd == 0) return new Result(false, "no window handle was given", 0);
        long layer = findBackgroundLayer();
        if (layer == 0) return new Result(false, "Explorer did not provide a background layer (Progman or WorkerW)", 0);
        HWND child = new HWND(new Pointer(hwnd));
        HWND parent = new HWND(new Pointer(layer));
        // A child window is drawn inside its parent; a popup window would float above the desktop instead.
        int style = User32.INSTANCE.GetWindowLong(child, GWL_STYLE);
        User32.INSTANCE.SetWindowLong(child, GWL_STYLE, (style & ~WS_POPUP) | WS_CHILD);
        HWND previous = User32.INSTANCE.SetParent(child, parent);
        if (previous == null) {
            int err = Native.getLastError();
            return new Result(false, "SetParent into the background layer failed, error " + err, layer);
        }
        Log.info("desktop layer: window attached to WorkerW 0x" + Long.toHexString(layer));
        return new Result(true, "attached to the desktop background layer", layer);
    }

    /**
     * True while the window is still parented to the desktop's background layer. Explorer restarting takes the layer
     * away with it, so this is how the layer notices and re-attaches instead of quietly disappearing.
     */
    public static boolean isAttached(long hwnd) {
        if (!available() || hwnd == 0) return false;
        HWND parent = User32.INSTANCE.GetParent(new HWND(new Pointer(hwnd)));
        if (parent == null) return false;
        char[] name = new char[64];
        User32.INSTANCE.GetClassName(parent, name, 64);
        String cls = new String(name).trim();
        return cls.equals("WorkerW") || cls.equals("Progman");
    }

    /** Takes the window back out of the desktop layer, so closing or disabling RYXO leaves the desktop as it was. */
    public static Result detach(long hwnd) {
        if (!available() || hwnd == 0) return new Result(false, "nothing to detach", 0);
        HWND child = new HWND(new Pointer(hwnd));
        HWND previous = User32.INSTANCE.SetParent(child, User32.INSTANCE.GetDesktopWindow());
        if (previous == null) {
            return new Result(false, "SetParent back to the desktop failed, error " + Native.getLastError(), 0);
        }
        int style = User32.INSTANCE.GetWindowLong(child, GWL_STYLE);
        User32.INSTANCE.SetWindowLong(child, GWL_STYLE, (style & ~WS_CHILD) | WS_POPUP);
        return new Result(true, "detached from the desktop background layer", 0);
    }
}
