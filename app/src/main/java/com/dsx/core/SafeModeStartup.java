package com.dsx.core;

/**
 * What a start does about the run before it: the crash decision, in one place so it can be tested without a window.
 *
 * <p>The rule the person's own switch needs: a reduction somebody turned on themselves belongs to them. A crash does
 * not overwrite what turned it on, and the clean run after that crash does not clear it. Only a reduction this code
 * set by itself is cleared by a clean run.
 */
public final class SafeModeStartup {

    private SafeModeStartup() {
    }

    public static void apply(Settings settings, boolean crashedLastTime) {
        String source = settings.getString("ui.safeModeSource", "");
        if (crashedLastTime) {
            if ("person".equals(source)) {
                // Their setting stands as they left it. Saying nothing here would be a guess; saying it twice is noise.
                Log.info("safe mode: the previous run did not exit cleanly, and the reduction stays as the person set it");
                return;
            }
            Log.warn("previous run did not exit cleanly - starting in safe mode (effects reduced)");
            settings.set("ui.safeMode", true);
            settings.set("ui.reduceEffects", true);
            settings.set("ui.safeModeSource", "crash");
        } else if ("crash".equals(source)) {
            settings.set("ui.safeMode", false);
            settings.set("ui.reduceEffects", false);
            settings.set("ui.safeModeSource", "");
            Log.info("safe mode cleared: the run before this one exited cleanly, so the crash that turned it on is over");
        }
    }
}
