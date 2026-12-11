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
        String safeSource = settings.getString("ui.safeModeSource", "");
        String reduceSource = settings.getString("ui.reduceEffectsSource", "");
        // Two switches, so two sources. Marking only the safe-mode switch left the other one open: a person who ticked
        // "Reduce visual effects" alone had no source at all, and the next crash claimed their choice and the clean run
        // after it cleared it. Each source now says who set its own switch.
        if (crashedLastTime) {
            boolean personSafeMode = "person".equals(safeSource);
            boolean personReduce = reduceIsTheirs(settings, reduceSource);
            if (personSafeMode && personReduce) {
                // Their setting stands as they left it. Saying nothing here would be a guess; saying it twice is noise.
                Log.info("safe mode: the previous run did not exit cleanly, and the reduction stays as the person set it");
                return;
            }
            Log.warn("previous run did not exit cleanly - starting in safe mode"
                    + (personReduce ? ", with the effects reduction left as the person set it" : " (effects reduced)"));
            if (!personSafeMode) {
                settings.set("ui.safeMode", true);
                settings.set("ui.safeModeSource", "crash");
            }
            if (!personReduce) {
                settings.set("ui.reduceEffects", true);
                settings.set("ui.reduceEffectsSource", "crash");
            }
        } else {
            boolean cleared = false;
            if ("crash".equals(safeSource)) {
                settings.set("ui.safeMode", false);
                settings.set("ui.safeModeSource", "");
                cleared = true;
            }
            if ("crash".equals(reduceSource)) {
                settings.set("ui.reduceEffects", false);
                settings.set("ui.reduceEffectsSource", "");
                cleared = true;
            }
            if (cleared) {
                Log.info("safe mode cleared: the run before this one exited cleanly, so the crash that turned it on is over");
            }
        }
    }

    /**
     * Whether the effects reduction belongs to the person rather than to a crash.
     *
     * <p>A crash always marks what it set, so a reduction that is on with no source was set before this source existed
     * or by a switch that did not record one. Either way it is somebody's choice, not a crash's, and the next crash
     * must not claim it and the next clean run must not clear it.
     */
    private static boolean reduceIsTheirs(Settings settings, String reduceSource) {
        if ("person".equals(reduceSource)) return true;
        return reduceSource.isBlank() && settings.getBool("ui.reduceEffects", false);
    }
}
