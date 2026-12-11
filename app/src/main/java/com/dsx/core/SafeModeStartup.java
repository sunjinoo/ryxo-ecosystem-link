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
            boolean personReduce = reduceIsTheirs(settings, reduceSource, safeSource);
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
            // The same test as the crash path, on the same pair of values: a build that had no per-switch source
            // recorded the crash in safeModeSource only, and the reduction it turned on has to be cleared with it.
            if ("crash".equals(reduceSource) || (reduceSource.isBlank() && "crash".equals(safeSource)
                    && settings.getBool("ui.reduceEffects", false))) {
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
     * <p>Where the reduction has no source of its own it was set by a build that had only one source, and that build
     * wrote a crash into {@code ui.safeModeSource}. So the safe-mode source decides: a crash there means the reduction
     * came with the crash, and anything else means it is somebody's own choice. Reading the reduction as the person's
     * whenever it is on and unmarked adopts a crash-set reduction permanently - every later crash would leave it and
     * every clean run would leave it, and the only switch that could clear it is one the person never touched.
     */
    private static boolean reduceIsTheirs(Settings settings, String reduceSource, String safeSource) {
        if ("person".equals(reduceSource)) return true;
        if (!reduceSource.isBlank()) return false;                 // marked by a crash
        return !"crash".equals(safeSource) && settings.getBool("ui.reduceEffects", false);
    }
}
