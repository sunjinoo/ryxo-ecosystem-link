package com.dsx.desktop.windows;

/**
 * Prints what the running Windows session actually has for the desktop layer and exits: Progman, every WorkerW and
 * which one holds the icons, the surface that would be painted into, the taskbar's rectangle and the wallpaper.
 *
 * <p>This exists so a Windows run can show evidence instead of a claim, and so the failure mode is readable: on a
 * session with no interactive desktop there is no Progman, the probe says so, and the exit code says so too.
 *
 * <p>Exit codes: 0 a paint surface is available, 2 no desktop shell in this session, 3 not Windows.
 */
public final class LayerProbe {

    private LayerProbe() {
    }

    public static void main(String[] args) {
        // Ask the shell for a background layer first, the same way the app does, so the probe reports the state that
        // matters: whether a real full-size surface can be had, not what stubs existed before anyone asked.
        long surface = DesktopLayer.findBackgroundLayer();
        String report = DesktopLayer.describe();
        report = report.replace("  RESULT:", "  paint surface after asking the shell: 0x" + Long.toHexString(surface) + "\n  RESULT:");
        System.out.print(report);
        System.out.flush();
        if (!DesktopLayer.available()) System.exit(3);
        System.exit(DesktopLayer.paintSurface() == 0 ? 2 : 0);
    }
}
