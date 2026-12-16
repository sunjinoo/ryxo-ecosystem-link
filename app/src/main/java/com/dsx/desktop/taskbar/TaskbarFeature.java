package com.dsx.desktop.taskbar;

import com.dsx.core.Log;

/**
 * The one door the rest of the application uses to reach the taskbar feature, and it opens by name.
 *
 * <p>Nothing outside this package may name {@link TaskbarGuard} or {@link TaskbarWatchdog} as a type. A copy of the
 * build with a class missing - a damaged download, a half-applied update, an antivirus that quarantined one file - must
 * still start and run every other page. A static reference from the window code turns that missing file into
 * {@code NoClassDefFoundError} at the first instruction that touches it, which is a dead application, not a dead
 * feature. So the call goes through {@code Class.forName} here, every failure of any kind is caught, and the answer is
 * a plain string: empty when the taskbar was hidden or restored, and the reason when it was not.
 *
 * <p>This class deliberately names no type from the feature either, so it loads on its own.
 */
public final class TaskbarFeature {

    /** By name, so this class does not link the feature it is asking about. */
    private static final String GUARD = "com.dsx.desktop.taskbar.TaskbarGuard";
    private static final String WATCHDOG = "com.dsx.desktop.taskbar.TaskbarWatchdog";

    private TaskbarFeature() { }

    /** Whether this copy of the build carries the taskbar classes at all. Never throws. */
    public static boolean available() {
        try {
            ClassLoader cl = TaskbarFeature.class.getClassLoader();
            Class.forName(GUARD, false, cl);
            Class.forName(WATCHDOG, false, cl);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Hides the taskbar. Returns "" when it is hidden, or the reason it was not. Never throws. */
    public static String enable() { return call("enable"); }

    /** Puts the taskbar back. Returns "" when it is showing, or the reason it is not. Never throws. */
    public static String disable() { return call("disable"); }

    /** Whether the taskbar is hidden right now. False when the feature is not there or cannot answer. */
    public static boolean isHidden() {
        try {
            Object r = invoke("isHidden");
            return r instanceof Boolean && (Boolean) r;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String call(String method) {
        try {
            Object r = invoke(method);
            if (r == null) return com.dsx.i18n.T.t("The taskbar feature did not answer.");
            // The guard answers with its own Result; read it by name so this class stays free of the type.
            Object ok = r.getClass().getField("ok").get(r);
            Object msg = r.getClass().getField("message").get(r);
            String message = msg == null ? "" : String.valueOf(msg);
            if (ok instanceof Boolean && (Boolean) ok) {
                Log.info("taskbar: " + message);
                return "";
            }
            Log.warn("taskbar: " + message);
            return message;
        } catch (Throwable t) {
            // A missing class, a missing method, a JNA failure, a SecurityException: all the same to the caller.
            String why = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
            Log.warn("taskbar: the feature could not be used in this copy of the build (" + why + ")");
            return "The taskbar feature is not usable in this copy of the build (" + why + ").";
        }
    }

    private static Object invoke(String method) throws Exception {
        Class<?> c = Class.forName(GUARD);
        return c.getMethod(method).invoke(null);
    }
}
