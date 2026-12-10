package com.dsx.desktop.windows;

import com.dsx.core.Log;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.DWORDByReference;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinReg;

/**
 * Puts a RYXO window on the Windows desktop itself, behind the icons, instead of over it.
 *
 * <p>The desktop in Windows is a window: Explorer's {@code Progman} owns it. Asking Progman for the background layer
 * (message 0x052C) makes Explorer leave an empty {@code WorkerW} directly behind the {@code WorkerW} that carries the
 * desktop icons. A window reparented into that empty {@code WorkerW} becomes part of the desktop: icons stay clickable
 * and in front, the taskbar and Start menu are untouched, and the layer is not an always-on-top window pretending to
 * be the desktop.
 *
 * <p>The distinction that matters, and that this class keeps straight: the {@code WorkerW} holding
 * {@code SHELLDLL_DefView} is the icon host and must not be painted into, because the icon list view already owns that
 * window. The paint surface is its empty sibling. When no sibling exists the surface falls back to {@code Progman}
 * itself, and the log says which one was used so a Windows run never has to guess.
 *
 * <p>Nothing here changes a system setting. The wallpaper is only read, so disabling the layer needs no restore: the
 * desktop was never modified. Every call is guarded by {@link #available()}.
 */
public final class DesktopLayer {

    private static final int WM_SPAWN_WORKER = 0x052C;
    private static final int SMTO_NORMAL = 0x0000;
    private static final int GW_CHILD = 5;
    private static final int GW_HWNDNEXT = 2;
    private static final int GWL_STYLE = -16;
    private static final int GWL_EXSTYLE = -20;
    private static final long WS_CHILD = 0x40000000L;
    private static final long WS_POPUP = 0x80000000L;
    private static final long WS_EX_NOACTIVATE = 0x08000000L;
    private static final long WS_EX_TRANSPARENT = 0x00000020L;

    /** The styles the layer window had before it was reparented, so detaching puts them back exactly. */
    private static int originalStyle = Integer.MIN_VALUE;
    private static int originalExStyle = Integer.MIN_VALUE;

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

    private static HWND progman() {
        return User32.INSTANCE.FindWindow("Progman", null);
    }

    private static String className(HWND h) {
        if (h == null) return "";
        char[] name = new char[256];
        User32.INSTANCE.GetClassName(h, name, 256);
        return new String(name).trim();
    }

    /** The window's rectangle, or a zero rectangle when the handle is not a window. */
    private static RECT rect(HWND h) {
        RECT r = new RECT();
        if (h != null) User32.INSTANCE.GetWindowRect(h, r);
        return r;
    }

    private static int width(HWND h) { RECT r = rect(h); return r.right - r.left; }

    private static int height(HWND h) { RECT r = rect(h); return r.bottom - r.top; }

    /**
     * True when a window actually covers a screen. On a shell that has not been asked for a background layer, every
     * WorkerW is a small invisible stub, and attaching to one looks like a successful attach that draws nothing.
     */
    private static boolean coversScreen(HWND h) {
        if (h == null) return false;
        int w = User32.INSTANCE.GetSystemMetrics(0);
        int ht = User32.INSTANCE.GetSystemMetrics(1);
        return width(h) >= w - 8 && height(h) >= ht - 8;
    }

    private static long handleOf(HWND h) {
        return h == null ? 0 : Pointer.nativeValue(h.getPointer());
    }

    private static String hex(HWND h) {
        return h == null ? "none" : "0x" + Long.toHexString(handleOf(h));
    }

    /**
     * The window that carries the desktop icons, which is the one to stay out of. Two shells exist in the wild: the
     * one that leaves an empty WorkerW behind a WorkerW carrying {@code SHELLDLL_DefView}, and the one that hosts
     * {@code SHELLDLL_DefView} inside {@code Progman} itself and never spawns a second WorkerW at all. Both are
     * recognised here, so the second one is not mistaken for a session with no desktop.
     */
    private static HWND iconHost() {
        final HWND[] found = {null};
        HWND pm = progman();
        if (pm != null && User32.INSTANCE.FindWindowEx(pm, null, "SHELLDLL_DefView", null) != null) {
            return pm;
        }
        User32.INSTANCE.EnumWindows((hwnd, data) -> {
            if (!className(hwnd).equals("WorkerW")) return true;
            if (User32.INSTANCE.FindWindowEx(hwnd, null, "SHELLDLL_DefView", null) != null) {
                found[0] = hwnd;
                return false;
            }
            return true;
        }, null);
        return found[0];
    }

    private static HWND firstWorkerW() {
        final HWND[] found = {null};
        User32.INSTANCE.EnumWindows((hwnd, data) -> {
            if (!className(hwnd).equals("WorkerW")) return true;
            found[0] = hwnd;
            return false;
        }, null);
        return found[0];
    }

    /**
     * The window a RYXO surface may paint into, without asking Explorer to create anything. Returns 0 when this
     * session has no desktop shell to paint into at all.
     */
    public static long paintSurface() {
        if (!available()) return 0;
        HWND pm = progman();
        if (pm == null) return 0;
        HWND host = iconHost();
        // When the icon host is Progman itself this shell has no background WorkerW at all, and Progman paints the
        // wallpaper over every child it has: a layer parented to it renders and is never seen. This branch used to
        // return Progman here, before any of the code below could look for the window that actually paints it, which
        // is why the runner's log showed an attachment to Progman and no line about the icon view.
        if (host != null && handleOf(host) != handleOf(pm)) {
            // z-order: the paint surface Explorer leaves behind the icon host is the next WorkerW after it
            HWND sibling = User32.INSTANCE.FindWindowEx(null, host, "WorkerW", null);
            if (sibling != null && handleOf(sibling) != handleOf(host) && coversScreen(sibling)) {
                return handleOf(sibling);
            }
            if (coversScreen(host)) return handleOf(host);
        }
        // A shell that was never asked for a background layer leaves only small invisible stubs, and painting into one
        // draws nothing while looking like success. Only a window that covers a screen is accepted.
        final HWND[] full = {null};
        User32.INSTANCE.EnumWindows((hwnd, data) -> {
            if (!className(hwnd).equals("WorkerW")) return true;
            if (coversScreen(hwnd)) {
                full[0] = hwnd;
                return false;
            }
            return true;
        }, null);
        if (full[0] != null) return handleOf(full[0]);
        // The second shell shape: Progman holds the icons itself and there is no background WorkerW to find. Drawing
        // into Progman puts the layer behind its child icon view, which is where a wallpaper belongs.
        if (coversScreen(pm)) {
            // Progman on this shape paints the wallpaper itself, over every child it has, so a layer parented to
            // Progman renders and is never seen: the runner measured exactly that, a scene with a background and a
            // desktop showing the stock wallpaper. SHELLDLL_DefView is the window that paints it, and a child of
            // DefView draws above that painting and below the icon list, which is where a wallpaper belongs.
            long defView = defViewSurface(pm);
            if (defView != 0) return defView;
            Log.info("desktop layer: no screen-sized WorkerW in this session; Progman " + hex(pm) + " ("
                    + width(pm) + "x" + height(pm) + ") carries the desktop, drawing behind its icon view");
            return handleOf(pm);
        }
        Log.warn("desktop layer: no surface covers the screen. Progman " + hex(pm) + " is " + width(pm) + "x"
                + height(pm) + ", the screen is " + User32.INSTANCE.GetSystemMetrics(0) + "x"
                + User32.INSTANCE.GetSystemMetrics(1) + ", and every WorkerW is smaller than the screen");
        return 0;
    }

    /** Waits up to the given time for a surface to paint into, in short steps, and returns 0 if none appears. */
    private static long awaitSurface(int millis) {
        for (int waited = 0; waited < millis; waited += 100) {
            long surface = paintSurface();
            if (surface != 0) return surface;
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return 0;
            }
        }
        return 0;
    }

    /** Every WorkerW this session has, one line each, written to the log with the moment it was taken. */
    private static void logWorkers(String when) {
        final StringBuilder b = new StringBuilder();
        User32.INSTANCE.EnumWindows((hwnd, d) -> {
            if (!className(hwnd).equals("WorkerW")) return true;
            HWND defView = User32.INSTANCE.FindWindowEx(hwnd, null, "SHELLDLL_DefView", null);
            b.append("\n  WorkerW ").append(hex(hwnd)).append(' ').append(width(hwnd)).append('x').append(height(hwnd))
                    .append(User32.INSTANCE.IsWindowVisible(hwnd) ? " visible" : " hidden")
                    .append(defView == null ? "" : " holds SHELLDLL_DefView " + hex(defView));
            return true;
        }, null);
        Log.info("desktop layer: WorkerW windows " + when + (b.length() == 0 ? ": none" : ":" + b));
    }

    /**
     * The window inside Progman that paints the wallpaper, or 0 when there is none to paint into. It says which of the
     * two it found every time it is asked: a layer that renders and does not show is a question about where it ended
     * up, and a log that only speaks on success cannot answer it.
     */
    private static long defViewSurface(HWND pm) {
        HWND defView = User32.INSTANCE.FindWindowEx(pm, null, "SHELLDLL_DefView", null);
        if (defView == null) {
            Log.info("desktop layer: icon host is Progman " + hex(pm) + "; SHELLDLL_DefView not found under it");
            return 0;
        }
        boolean full = coversScreen(defView);
        Log.info("desktop layer: icon host is Progman " + hex(pm) + "; SHELLDLL_DefView " + hex(defView) + " is "
                + width(defView) + "x" + height(defView) + (full ? ", the window that paints the wallpaper"
                        : ", smaller than the screen, so it does not paint the wallpaper"));
        return full ? handleOf(defView) : 0;
    }

    /**
     * Asks Explorer for the desktop's background layer and returns the window to paint into, or 0 when this session
     * has no desktop shell. The request is what makes Explorer create the layer where it does not exist yet.
     */
    public static long findBackgroundLayer() {
        if (!available()) return 0;
        HWND pm = progman();
        if (pm == null) return 0;
        // What Explorer has before it is asked anything. A surface that does not appear is a question about what the
        // shell actually created, and this answers it from the windows rather than from a guess.
        logWorkers("before asking the shell for a background layer");
        DWORDByReference unused = new DWORDByReference();
        User32.INSTANCE.SendMessageTimeout(pm, WM_SPAWN_WORKER, new WPARAM(0), new LPARAM(0), SMTO_NORMAL, 1000, unused);
        // The shell creates the background layer on its own time, so it is asked and then waited for in short steps
        // instead of reading whatever stub happened to be there first.
        long surface = awaitSurface(2000);
        if (surface == 0) {
            // The other form of the same message, which some shells answer when the plain one does nothing.
            User32.INSTANCE.SendMessageTimeout(pm, WM_SPAWN_WORKER, new WPARAM(0x0D), new LPARAM(1), SMTO_NORMAL, 1000,
                    unused);
            surface = awaitSurface(2000);
        }
        logWorkers("after asking the shell for a background layer");
        if (surface != 0) {
            HWND found = new HWND(new Pointer(surface));
            Log.info("desktop layer: background layer ready: " + className(found) + " 0x" + Long.toHexString(surface)
                    + ", " + width(found) + "x" + height(found));
            return surface;
        }
        Log.warn("desktop layer: asked the shell for a background layer and none appeared; every WorkerW is a stub");
        return 0;
    }

    /** The desktop wallpaper path Windows currently has, read only. Used as evidence that the desktop came back. */
    public static String wallpaperPath() {
        if (!available()) return "(not Windows)";
        try {
            String w = Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, "Control Panel\\Desktop", "Wallpaper");
            return w == null || w.isBlank() ? "(none set)" : w;
        } catch (Throwable t) {
            return "(unreadable: " + t.getClass().getSimpleName() + ")";
        }
    }

    /**
     * Reparents a window into the desktop's background layer so it draws behind the icons. The window is made a child
     * with no activation and click-through, so the icons keep every click and RYXO never takes focus.
     */
    public static Result attach(long hwnd) {
        if (!available()) {
            return new Result(false, "the desktop layer is a Windows mechanism; this build is not on Windows", 0);
        }
        if (hwnd == 0) return new Result(false, "no window handle was given", 0);
        // Reparenting our window into Explorer is injection, which the product rules out, and on every shell measured
        // it did not show either: Progman paints its own wallpaper over every child it has, and where the icons live in
        // a child of Progman that child covers the rest. The theme's background is set through the documented wallpaper
        // API instead, so this refuses by design. attachIntoShell stays below for an animated background, which that
        // API cannot do, and it is the only caller of the surface search.
        // The result of the wallpaper call goes on the same line as the announcement that refers to it, so the two are
        // never read apart.
        Log.info("desktop layer: not reparenting into Explorer; the theme background is set as the desktop wallpaper."
                + " That call: " + com.dsx.desktop.WallpaperService.lastOutcome());
        return new Result(false, "the theme background is set as the desktop wallpaper, not a window inside Explorer", 0);
    }

    /**
     * The old attachment path: find a surface inside the shell and put the window in it. Kept for an animated
     * background, where a still image cannot do the job. Nothing in this build calls it.
     */
    static Result attachIntoShell(long hwnd) {
        if (progman() == null) {
            return new Result(false, "no Progman window in this session, so there is no interactive desktop to attach "
                    + "to (a service session, or a session with no signed-in user, has none)", 0);
        }
        long layer = findBackgroundLayer();
        if (layer == 0) return new Result(false, "Explorer answered but provided no background layer", 0);
        HWND child = new HWND(new Pointer(hwnd));
        HWND parent = new HWND(new Pointer(layer));
        if (originalStyle == Integer.MIN_VALUE) {
            originalStyle = User32.INSTANCE.GetWindowLong(child, GWL_STYLE);
            originalExStyle = User32.INSTANCE.GetWindowLong(child, GWL_EXSTYLE);
        }
        // A child window is drawn inside its parent; a popup window would float above the desktop instead.
        User32.INSTANCE.SetWindowLong(child, GWL_STYLE, (int) (((long) originalStyle & ~WS_POPUP) | WS_CHILD));
        User32.INSTANCE.SetWindowLong(child, GWL_EXSTYLE,
                (int) (((long) originalExStyle) | WS_EX_NOACTIVATE | WS_EX_TRANSPARENT));
        User32.INSTANCE.SetParent(child, parent);
        if (!isAttached(hwnd)) {
            int err = Native.getLastError();
            return new Result(false, "SetParent into " + className(parent) + " did not take, error " + err, layer);
        }
        // Inside the icon view the icons are that window's own children: the layer goes to the bottom of that z-order so
        // it sits behind them, and never above the icon view it was parented into.
        User32.INSTANCE.SetWindowPos(child, HWND_BOTTOM, 0, 0, 0, 0, SWP_NOSIZE | SWP_NOMOVE | SWP_NOACTIVATE);
        String where = className(parent) + " " + hex(parent);
        Log.info("desktop layer: attached to " + where + "; desktop wallpaper is " + wallpaperPath());
        // Where it actually ended up, in one line: a background that does not show is a question about the parent,
        // the rectangle and the visibility, and this answers all three without another build.
        RECT r = new RECT();
        boolean rect = User32.INSTANCE.GetWindowRect(child, r);
        Log.info("desktop layer: placement " + where
                + (rect ? ", layer " + (r.right - r.left) + "x" + (r.bottom - r.top) + " at " + r.left + "," + r.top
                        : ", layer rectangle unreadable")
                + (User32.INSTANCE.IsWindowVisible(child) ? ", visible" : ", hidden")
                + ", icon host 0x" + Long.toHexString(iconHostHandle())
                + ", progman 0x" + Long.toHexString(handleOf(progman())));
        logPlacement(child, parent);
        return new Result(true, "attached to the desktop background layer (" + where + ")", layer);
    }

    /**
     * The layer's own state inside the window it was parented into: its place in that window's z-order against the
     * icon list, its style, and both rectangles. A background that is attached and never seen is one of these three,
     * and the log answers all three without another build.
     */
    private static void logPlacement(HWND child, HWND parent) {
        StringBuilder order = new StringBuilder();
        HWND icons = User32.INSTANCE.FindWindowEx(parent, null, "SysListView32", null);
        int childAt = -1;
        int iconsAt = -1;
        int index = 0;
        for (HWND w = User32.INSTANCE.GetWindow(parent, new DWORD(GW_CHILD)); w != null && index < 64;
                w = User32.INSTANCE.GetWindow(w, new DWORD(GW_HWNDNEXT)), index++) {
            long h = handleOf(w);
            if (h == handleOf(child)) childAt = index;
            if (icons != null && h == handleOf(icons)) iconsAt = index;
            order.append(index == 0 ? "" : ", ").append(className(w)).append(" 0x").append(Long.toHexString(h));
        }
        Log.info("desktop layer: inside " + className(parent) + " " + hex(parent) + ", z-order from the top is ["
                + order + "]; the layer is " + (childAt < 0 ? "not in that list" : "at position " + childAt)
                + ", the icon list " + (icons == null ? "is not a child of that window"
                        : iconsAt < 0 ? "was not found in that list" : "is at position " + iconsAt)
                + (childAt >= 0 && iconsAt >= 0 && childAt > iconsAt ? ", so the layer is below the icons" : ""));
        Log.info("desktop layer: layer window style 0x"
                + Integer.toHexString(User32.INSTANCE.GetWindowLong(child, GWL_STYLE))
                + (User32.INSTANCE.IsWindowVisible(child) ? ", shown" : ", NOT shown")
                + ", layer rectangle " + rectOf(child) + ", parent rectangle " + rectOf(parent));
    }

    private static String rectOf(HWND w) {
        RECT r = new RECT();
        if (!User32.INSTANCE.GetWindowRect(w, r)) return "unreadable";
        return (r.right - r.left) + "x" + (r.bottom - r.top) + " at " + r.left + "," + r.top;
    }

    /**
     * True while the window is still parented to the desktop's background layer. Explorer restarting takes the layer
     * away with it, so this is how the layer notices and re-attaches instead of quietly disappearing.
     */
    public static boolean isAttached(long hwnd) {
        if (!available() || hwnd == 0) return false;
        HWND parent = User32.INSTANCE.GetParent(new HWND(new Pointer(hwnd)));
        if (parent == null) return false;
        String cls = className(parent);
        return cls.equals("WorkerW") || cls.equals("Progman") || cls.equals("SHELLDLL_DefView");
    }

    private static final HWND HWND_BOTTOM = new HWND(new Pointer(1));
    private static final HWND HWND_TOP = new HWND(new Pointer(0));
    private static final HWND HWND_TOPMOST = new HWND(new Pointer(-1));
    private static final int SWP_NOSIZE = 0x0001;
    private static final int SWP_NOMOVE = 0x0002;
    private static final int SWP_NOACTIVATE = 0x0010;

    /**
     * Sets where the dock and widget surface sits in the window order. Desktop level is the bottom of the ordinary
     * order: every other window covers it, and it still receives a click where it draws. topmost is the per-dock and
     * per-widget option for anyone who wants it above other windows. Neither touches the shell or another program.
     */
    /** The window that hosts the desktop icons: the one an overlay has to sit above to receive a click. */
    public static long iconHostHandle() {
        if (!available()) return 0;
        HWND host = iconHost();
        return host == null ? 0 : handleOf(host);
    }

    /**
     * Places one of our own surfaces - the dock or the widgets - where a click can reach it.
     *
     * <p>At desktop level the surface is inserted directly above the window that hosts the icons, which puts it above
     * the wallpaper and the icon host but below every ordinary window: visible on the desktop, never covering the
     * person's other programs. Asking for it above ordinary windows makes it topmost instead. The previous code sent
     * both surfaces to the bottom of the window order, which put them behind the icon host, where Windows delivers
     * no click at all - a real run measured 246 clicks that reached nothing.
     */
    public static void placeSurface(long hwnd, boolean aboveWindows) {
        if (!available() || hwnd == 0) return;
        HWND surface = new HWND(new Pointer(hwnd));
        if (aboveWindows) {
            User32.INSTANCE.SetWindowPos(surface, HWND_TOPMOST, 0, 0, 0, 0,
                    SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE);
            Log.info("desktop layer: surface 0x" + Long.toHexString(hwnd) + " placed above ordinary windows");
            return;
        }
        HWND host = iconHost();
        long aboveHost = 0;
        if (host != null) {
            HWND previous = User32.INSTANCE.GetWindow(host, new com.sun.jna.platform.win32.WinDef.DWORD(
                    com.sun.jna.platform.win32.WinUser.GW_HWNDPREV));
            if (previous != null) aboveHost = handleOf(previous);
        }
        HWND after = LayerPlacement.insertAtTop(aboveHost) ? HWND_TOP : new HWND(new Pointer(aboveHost));
        User32.INSTANCE.SetWindowPos(surface, after, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE);
        String where = aboveHost == 0 ? "(nothing sat above it, so the top of the ordinary order)"
                : "under 0x" + Long.toHexString(aboveHost);
        Log.info("desktop layer: surface 0x" + Long.toHexString(hwnd) + " placed directly above the icon host " + where);
    }

    /**
     * Puts one of our surfaces directly below another, so two surfaces of ours can never fight over the same click.
     * The dock is passed as {@code above}, which leaves it owning the dock band.
     */
    public static void orderBelow(long hwnd, long above) {
        if (!available() || hwnd == 0 || above == 0) return;
        User32.INSTANCE.SetWindowPos(new HWND(new Pointer(hwnd)), new HWND(new Pointer(above)), 0, 0, 0, 0,
                SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE);
        Log.info("desktop layer: surface 0x" + Long.toHexString(hwnd) + " ordered below 0x" + Long.toHexString(above));
    }

    /** dwmapi, declared here because the bundled JNA platform has no binding for it. */
    private interface DwmApi extends com.sun.jna.win32.StdCallLibrary {
        DwmApi INSTANCE = com.sun.jna.Native.load("dwmapi", DwmApi.class,
                com.sun.jna.win32.W32APIOptions.DEFAULT_OPTIONS);

        int DwmIsCompositionEnabled(com.sun.jna.ptr.IntByReference enabled);
    }

    /**
     * Whether this session composites windows, which is what per-pixel transparency of a TRANSPARENT stage needs. In a
     * session with composition off the stage draws its client area in the system window colour - a solid panel over the
     * desktop - and no amount of transparent scene fill changes that. The answer is logged so a run says which kind of
     * session it is instead of leaving a colour to be inferred from a screenshot.
     */
    public static boolean dwmComposition() {
        if (!available()) return false;
        try {
            com.sun.jna.ptr.IntByReference on = new com.sun.jna.ptr.IntByReference();
            return DwmApi.INSTANCE.DwmIsCompositionEnabled(on) == 0 && on.getValue() != 0;
        } catch (Throwable t) {
            Log.warn("desktop layer: the session could not be asked whether it composites: " + Log.describe(t));
            return false;
        }
    }

    /**
     * Makes one colour of a window see-through, which is how a surface stays transparent in a session that cannot do
     * per-pixel alpha. Everything drawn in that colour disappears and everything else stays as it is.
     */
    public static boolean keyOutColour(long hwnd, int rgb) {
        if (!available() || hwnd == 0) return false;
        try {
            HWND h = new HWND(new Pointer(hwnd));
            int ex = User32.INSTANCE.GetWindowLong(h, com.sun.jna.platform.win32.WinUser.GWL_EXSTYLE);
            User32.INSTANCE.SetWindowLong(h, com.sun.jna.platform.win32.WinUser.GWL_EXSTYLE,
                    ex | com.sun.jna.platform.win32.WinUser.WS_EX_LAYERED);
            boolean ok = User32.INSTANCE.SetLayeredWindowAttributes(h, rgb, (byte) 0,
                    com.sun.jna.platform.win32.WinUser.LWA_COLORKEY);
            Log.info("desktop layer: window 0x" + Long.toHexString(hwnd) + " made see-through at colour #"
                    + String.format("%06X", rgb & 0xFFFFFF) + ": " + (ok ? "the shell accepted it" : "the shell refused it"));
            return ok;
        } catch (Throwable t) {
            Log.warn("desktop layer: the window could not be made see-through by colour: " + Log.describe(t));
            return false;
        }
    }

    /**
     * A window's rectangle as the shell itself reports it: x, y, width, height. The toolkit's own idea of a stage's
     * geometry and what is on screen are two different numbers on Windows, and a log that quotes the first while the
     * second is what a person can see sends the next reader hunting in the wrong place. Null where it cannot be read.
     */
    public static int[] measure(long hwnd) {
        if (!available() || hwnd == 0) return null;
        try {
            com.sun.jna.platform.win32.WinDef.RECT r = new com.sun.jna.platform.win32.WinDef.RECT();
            if (!User32.INSTANCE.GetWindowRect(new HWND(new Pointer(hwnd)), r)) return null;
            return new int[]{r.left, r.top, r.right - r.left, r.bottom - r.top};
        } catch (Throwable t) {
            return null;
        }
    }

    /** Which of our two surfaces the window manager currently has on top, for a Windows run to quote. */
    public static String describeOrder(long dockHwnd, long widgetHwnd) {
        if (!available() || dockHwnd == 0 || widgetHwnd == 0) return "surfaces: order unknown";
        HWND widget = new HWND(new Pointer(widgetHwnd));
        HWND above = User32.INSTANCE.GetWindow(widget, new com.sun.jna.platform.win32.WinDef.DWORD(
                com.sun.jna.platform.win32.WinUser.GW_HWNDPREV));
        boolean dockAbove = above != null && handleOf(above) == dockHwnd;
        return "surfaces: " + (dockAbove ? "dock is above the widgets" : "dock is NOT above the widgets")
                + " (dock 0x" + Long.toHexString(dockHwnd) + ", widgets 0x" + Long.toHexString(widgetHwnd) + ")";
    }

    /**
     * Takes the window back out of the desktop layer and restores the styles it had, so closing or disabling RYXO
     * leaves the desktop exactly as it was. Nothing was written to the system, so there is nothing else to undo.
     */
    public static Result detach(long hwnd) {
        if (!available() || hwnd == 0) return new Result(false, "nothing to detach", 0);
        HWND child = new HWND(new Pointer(hwnd));
        User32.INSTANCE.SetParent(child, null);
        if (originalStyle != Integer.MIN_VALUE) {
            User32.INSTANCE.SetWindowLong(child, GWL_STYLE, originalStyle);
            User32.INSTANCE.SetWindowLong(child, GWL_EXSTYLE, originalExStyle);
        }
        Log.info("desktop layer: detached; desktop wallpaper is " + wallpaperPath());
        return new Result(true, "detached from the desktop background layer", 0);
    }

    /**
     * A written report of what this session actually has: Progman, every WorkerW and which one holds the icons, the
     * surface that would be painted into, the taskbar's rectangle and the current wallpaper. Sent to the log and
     * printed by the probe so a Windows run produces evidence instead of a claim.
     */
    public static String describe() {
        StringBuilder b = new StringBuilder("windows desktop layer probe\n");
        if (!available()) {
            b.append("  platform: not Windows, so there is no desktop layer here\n");
            return b.toString();
        }
        HWND pm = progman();
        b.append("  Progman: ").append(pm == null ? "ABSENT (no interactive desktop shell in this session)" : hex(pm)).append('\n');
        final int[] n = {0};
        final StringBuilder list = new StringBuilder();
        User32.INSTANCE.EnumWindows((hwnd, d) -> {
            if (!className(hwnd).equals("WorkerW")) return true;
            n[0]++;
            HWND shell = User32.INSTANCE.FindWindowEx(hwnd, null, "SHELLDLL_DefView", null);
            list.append("    WorkerW ").append(hex(hwnd))
                    .append("  ").append(width(hwnd)).append('x').append(height(hwnd))
                    .append(shell != null ? "  holds the icons (SHELLDLL_DefView)" : "  empty (paint surface)")
                    .append(User32.INSTANCE.IsWindowVisible(hwnd) ? "  visible" : "  hidden").append('\n');
            return true;
        }, null);
        b.append("  WorkerW windows: ").append(n[0]).append('\n').append(list);
        b.append("  icon host: ").append(hex(iconHost())).append('\n');
        long surface = paintSurface();
        b.append("  paint surface: ").append(surface == 0 ? "NONE" : "0x" + Long.toHexString(surface)).append('\n');
        HWND tray = User32.INSTANCE.FindWindow("Shell_TrayWnd", null);
        if (tray == null) {
            b.append("  taskbar: ABSENT\n");
        } else {
            RECT r = new RECT();
            User32.INSTANCE.GetWindowRect(tray, r);
            b.append("  taskbar: ").append(hex(tray)).append(" rect ").append(r.left).append(',').append(r.top)
                    .append(' ').append(r.right - r.left).append('x').append(r.bottom - r.top)
                    .append(User32.INSTANCE.IsWindowVisible(tray) ? "  visible" : "  hidden").append('\n');
        }
        b.append("  wallpaper: ").append(wallpaperPath()).append('\n');
        b.append(surface == 0 ? "  RESULT: no desktop shell in this session, nothing can attach\n"
                : "  RESULT: paint surface available\n");
        return b.toString();
    }
}
