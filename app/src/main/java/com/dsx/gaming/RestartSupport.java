package com.dsx.gaming;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.WString;

/**
 * What the Windows restart manager can and cannot do for this app.
 *
 * The restart manager registers the CALLING process, so this app can ask Windows to start RYXO again after a
 * reboot or a crash, and it does that on Windows. It cannot register, enumerate or restore another program's
 * windows: that is each application's own opt-in, and no external process can reach it. The page says exactly
 * that rather than implying a full session restore.
 */
public final class RestartSupport {

    private interface Kernel32 extends Library {
        Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class);
        int RegisterApplicationRestart(WString commandLine, int flags);
    }

    /** Result of asking the operating system to restart this app. */
    public static final class Self {
        public final boolean attempted;
        public final boolean registered;
        public final String report;
        Self(boolean attempted, boolean registered, String report) {
            this.attempted = attempted; this.registered = registered; this.report = report;
        }
    }

    public static Self registerSelf() {
        if (!PlatformInfo.WINDOWS) {
            return new Self(false, false, com.dsx.i18n.T.t(
                    "The restart manager is a Windows feature. On this system it does not apply, so RYXO does not register itself with it."));
        }
        try {
            int hr = Kernel32.INSTANCE.RegisterApplicationRestart(null, 0);
            boolean ok = hr == 0;
            Log.info("RegisterApplicationRestart -> 0x" + Integer.toHexString(hr));
            return new Self(true, ok, ok
                    ? com.dsx.i18n.T.t("RYXO is registered with the Windows restart manager: Windows will start it again after a reboot or a crash.")
                    : com.dsx.i18n.T.fmt("Windows refused to register RYXO with its restart manager (code 0x{0}).", Integer.toHexString(hr)));
        } catch (Throwable t) {
            return new Self(true, false, "The restart manager could not be reached: " + Log.describe(t));
        }
    }

    /** What the platform can restore for other applications, in the words the page uses. */
    public static String otherAppsLimits() {
        // Both sentences are rows now: they were assembled from two string literals each, which is why half of one
        // arrived in Arabic and half did not.
        return PlatformInfo.WINDOWS
                ? com.dsx.i18n.T.t("Windows' restart manager registers one process for itself. It cannot be used by another program to bring back other applications' windows, and no API lets this app read which of your applications opted in. Programs this app closed come back as programs, with the same executable and arguments, not with their windows and open documents.")
                : com.dsx.i18n.T.t("This platform has no session-restore service an external program can call. Programs this app closed come back as programs, with the same executable and arguments, not with their windows and open documents.");
    }
}
