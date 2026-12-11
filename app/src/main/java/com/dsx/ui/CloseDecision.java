package com.dsx.ui;

/**
 * What closing the window does, decided from five facts and nothing else.
 *
 * <p>The close path was a chain of conditions inside the app object, reading settings, the notification area's state and
 * the desktop layer's window, so nothing could check it without a live tray. The conditions are here instead, as a pure
 * function with no side effects; the app switches on the answer and keeps the bodies it always had. Nothing about what a
 * close does has changed - this is the same three outcomes from the same five inputs.
 *
 * <p>What each outcome means:
 * <ul>
 *   <li>{@link Outcome#HIDE} - the window hides and the app keeps running in the notification area.</li>
 *   <li>{@link Outcome#REFUSE_LAYER_NO_TRAY} - the desktop layer is up and there is no notification area to reopen the
 *       window from, so the close is refused and the person is told why. Quitting here would take the themed desktop with
 *       it, and a desktop with no layer is worse than a window that stays open.</li>
 *   <li>{@link Outcome#EXIT} - the app quits.</li>
 * </ul>
 */
public final class CloseDecision {

    public enum Outcome { HIDE, REFUSE_LAYER_NO_TRAY, EXIT }

    /**
     * @param closeToTrayOn  the ui.closeToTray setting
     * @param captureSession true when this process is a capture run, which must exit rather than hide
     * @param trayActive     true when the notification area icon is up right now
     * @param trayState      the tray installer's state; "installing" counts as a place to hide to
     * @param layerShowing   true when the desktop layer's window is on screen
     */
    public static Outcome decide(boolean closeToTrayOn, boolean captureSession, boolean trayActive,
                                 String trayState, boolean layerShowing) {
        boolean wantKeep = !captureSession && closeToTrayOn;
        boolean trayComing = trayActive || "installing".equals(trayState);
        if (wantKeep && trayComing) return Outcome.HIDE;
        if (layerShowing && closeToTrayOn && !trayActive) return Outcome.REFUSE_LAYER_NO_TRAY;
        return Outcome.EXIT;
    }

    private CloseDecision() { }
}
