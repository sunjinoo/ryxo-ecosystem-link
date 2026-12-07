package com.dsx.ui;

import com.dsx.core.Log;
import javafx.application.Platform;

/** Catches anything that escapes, writes a crash report and keeps the window alive where it can. */
public final class CrashGuard {
    private CrashGuard() { }

    public static void install() {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            Log.crash("uncaught exception on thread " + t.getName(), e);
            try {
                Platform.runLater(() -> {
                    AppContext ctx = AppContext.get();
                    if (ctx != null) ctx.notifications.error("Something failed", Log.describe(e) + " - details saved in the crash report folder");
                });
            } catch (Exception ignored) { }
        });
    }
}
