package com.dsx.tools;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Safe mode has to mean the same thing wherever it is turned on, and the window and the live sample have to obey it.
 *
 * <p>Every call is by name so this runs against a build that does not have the method yet: an absent method is a failed
 * check with a message, not a crash, which is what makes the before/after comparison readable.
 */
public final class SafeModeTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    /** A fresh Settings over the same file, loaded from disk: the file is what a restart reads, not this object. */
    private static com.dsx.core.Settings reload(Path file) {
        com.dsx.core.Settings s = new com.dsx.core.Settings(file);
        s.load();
        return s;
    }

    private static Method method(String owner, String name, Class<?>... types) {
        try {
            Method m = Class.forName(owner).getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m;
        } catch (Exception | LinkageError absent) {
            return null;
        }
    }

    public static void main(String[] args) throws Exception {
        // A crash after a person turned the reduction on must not overwrite their setting, and the clean run after it
        // must not clear it either. Only a reduction this code set by itself is cleared.
        java.nio.file.Path startupDir = java.nio.file.Files.createTempDirectory("safemode-startup");
        Class<?> startup = null;
        try {
            startup = Class.forName("com.dsx.core.SafeModeStartup");
        } catch (ClassNotFoundException absent) {
            // the check below reports it
        }
        check("the startup crash decision has a class of its own (SafeModeStartup)", startup != null);
        java.lang.reflect.Method apply = null;
        if (startup != null) {
            apply = startup.getMethod("apply", com.dsx.core.Settings.class, boolean.class);
            com.dsx.core.Settings mine = new com.dsx.core.Settings(startupDir.resolve("mine.json"));
            mine.set("ui.safeMode", true);
            mine.set("ui.reduceEffects", true);
            mine.set("ui.safeModeSource", "person");
            apply.invoke(null, mine, true);
            check("a crash leaves a person's source alone", "person".equals(mine.getString("ui.safeModeSource", "")));
            check("a crash leaves a person's reduction on", mine.getBool("ui.reduceEffects", false));
            apply.invoke(null, mine, false);
            check("a clean run does not clear a person's setting", mine.getBool("ui.reduceEffects", false));
            check("a clean run does not clear a person's source", "person".equals(mine.getString("ui.safeModeSource", "")));
            com.dsx.core.Settings auto = new com.dsx.core.Settings(startupDir.resolve("auto.json"));
            apply.invoke(null, auto, true);
            check("a crash sets the reduction when nobody set it",
                    auto.getBool("ui.reduceEffects", false) && "crash".equals(auto.getString("ui.safeModeSource", "")));
            apply.invoke(null, auto, false);
            check("a clean run clears an auto-set reduction",
                    !auto.getBool("ui.reduceEffects", true) && "".equals(auto.getString("ui.safeModeSource", "x")));
        }
        // 1. The manual switch reduces effects exactly the way the crash path does.
        Method forTwo = method("com.dsx.ui.views.SettingsView", "reduceEffectsFor", boolean.class, boolean.class);
        check("safe mode reduces effects like the crash path (SettingsView.reduceEffectsFor exists)", forTwo != null);
        if (forTwo != null) {
            check("safe mode on reduces effects", Boolean.TRUE.equals(forTwo.invoke(null, true, false)));
            check("the reduce-effects switch on its own reduces them", Boolean.TRUE.equals(forTwo.invoke(null, false, true)));
            check("both off reduces nothing", Boolean.FALSE.equals(forTwo.invoke(null, false, false)));
        }
        Method write = method("com.dsx.ui.views.SettingsView", "writeEffectsFlags",
                com.dsx.core.Settings.class, boolean.class, boolean.class);
        if (write == null) {
            check("the switch writes ui.reduceEffects, not only ui.safeMode", false);
        } else {
            Path dir = Files.createTempDirectory("safe-mode");
            com.dsx.core.Settings settings = new com.dsx.core.Settings(dir.resolve("settings.json"));
            write.invoke(null, settings, true, true);
            check("ticking safe mode writes ui.reduceEffects=true",
                    settings.getBool("ui.reduceEffects", false));
            check("and marks it as the person's, so a clean run never clears it",
                    "person".equals(settings.getString("ui.safeModeSource", "")));
            write.invoke(null, settings, false, false);
            check("unticking it turns the reduction off again", !settings.getBool("ui.reduceEffects", true));
            check("and leaves no source behind that would claim it later: ["
                    + settings.getString("ui.reduceEffectsSource", "x") + "]",
                    "".equals(settings.getString("ui.reduceEffectsSource", "x")));
        }

        // The other switch. A person who ticks only "Reduce visual effects" is in the same case the crash guard was
        // written for, and it was open: no source was recorded for that switch, so the next crash claimed it and the
        // clean run after it cleared their choice. Each step below saves and reloads through a fresh Settings, so what
        // is proved is the file and not the object in memory.
        if (write != null && apply != null) {
            Path path = Files.createTempDirectory("safe-mode-reduce-only").resolve("settings.json");
            com.dsx.core.Settings person = new com.dsx.core.Settings(path);
            write.invoke(null, person, false, true);       // the reduce switch alone, as a person would tick it
            person.save();
            com.dsx.core.Settings afterCrash = reload(path);
            apply.invoke(null, afterCrash, true);          // the run before this one crashed
            afterCrash.save();
            com.dsx.core.Settings readBack = reload(path);
            check("a reduce-only choice survives the crash: [" + readBack.getBool("ui.reduceEffects", false) + "]",
                    readBack.getBool("ui.reduceEffects", false));
            check("and the crash still turned safe mode on for that person: [safeMode="
                            + readBack.getBool("ui.safeMode", false) + " source="
                            + readBack.getString("ui.safeModeSource", "") + "]",
                    readBack.getBool("ui.safeMode", false) && "crash".equals(readBack.getString("ui.safeModeSource", "")));
            apply.invoke(null, readBack, false);           // the next run exits cleanly
            readBack.save();
            com.dsx.core.Settings afterClean = reload(path);
            check("a clean run does not clear a reduce-only choice: [" + afterClean.getBool("ui.reduceEffects", false) + "]",
                    afterClean.getBool("ui.reduceEffects", false));
            check("and does clear the safe mode the crash turned on: [safeMode="
                            + afterClean.getBool("ui.safeMode", true) + "]",
                    !afterClean.getBool("ui.safeMode", true));
        }

        // The upgrade path he will actually take: a settings file written by a build that had one source, so a
        // crash-set reduction carries no source of its own and the crash is recorded in safeModeSource. The clean run
        // after it has to clear the reduction, and a crash must not adopt it as the person's.
        if (apply != null) {
            Path legacyPath = Files.createTempDirectory("safe-mode-legacy").resolve("settings.json");
            com.dsx.core.Settings legacy = new com.dsx.core.Settings(legacyPath);
            legacy.set("ui.safeMode", true);
            legacy.set("ui.reduceEffects", true);
            legacy.set("ui.safeModeSource", "crash");
            legacy.save();
            String legacySource = reload(legacyPath).getString("ui.reduceEffectsSource", "");
            check("the old file carries no per-switch source at all: [" + legacySource + "]", legacySource.isBlank());
            com.dsx.core.Settings cleanAfterLegacy = reload(legacyPath);
            apply.invoke(null, cleanAfterLegacy, false);
            cleanAfterLegacy.save();
            com.dsx.core.Settings legacyClean = reload(legacyPath);
            check("a clean run clears a crash-set reduction written before the second source existed: [reduceEffects="
                            + legacyClean.getBool("ui.reduceEffects", true) + "]",
                    !legacyClean.getBool("ui.reduceEffects", true));
            check("and clears the safe mode that came with it: [safeMode="
                            + legacyClean.getBool("ui.safeMode", true) + "]",
                    !legacyClean.getBool("ui.safeMode", true));

            Path legacyCrashPath = Files.createTempDirectory("safe-mode-legacy-crash").resolve("settings.json");
            com.dsx.core.Settings legacyCrash = new com.dsx.core.Settings(legacyCrashPath);
            legacyCrash.set("ui.safeMode", true);
            legacyCrash.set("ui.reduceEffects", true);
            legacyCrash.set("ui.safeModeSource", "crash");
            legacyCrash.save();
            com.dsx.core.Settings crashAgain = reload(legacyCrashPath);
            apply.invoke(null, crashAgain, true);
            crashAgain.save();
            com.dsx.core.Settings afterSecondCrash = reload(legacyCrashPath);
            check("a second crash does not adopt the old crash's reduction as the person's: [source="
                            + afterSecondCrash.getString("ui.reduceEffectsSource", "<none>") + "]",
                    "crash".equals(afterSecondCrash.getString("ui.reduceEffectsSource", "")));
            check("and the evidence that it came from a crash is still there: [safeModeSource="
                            + afterSecondCrash.getString("ui.safeModeSource", "<none>") + "]",
                    "crash".equals(afterSecondCrash.getString("ui.safeModeSource", "")));
        }

        // 2. The window's own shadow and opacity come under the same reduction.
        Method shadows = method("com.dsx.desktop.WindowEffects", "shadowsAllowed", boolean.class, boolean.class);
        check("the window shadow and opacity are gated by the reduction (WindowEffects.shadowsAllowed exists)",
                shadows != null);
        if (shadows != null) {
            check("reduced effects means no shadow and no window opacity",
                    Boolean.FALSE.equals(shadows.invoke(null, true, true)));
            check("without a reduction the file's own values still apply",
                    Boolean.TRUE.equals(shadows.invoke(null, true, false)));
            check("a disabled effects file applies nothing either way",
                    Boolean.FALSE.equals(shadows.invoke(null, false, false)));
        }
        Path app = Path.of("app/src/main/java/com/dsx/ui/DsxApp.java");
        check("the window is applied with the reduction passed in",
                Files.isRegularFile(app) && Files.readString(app, StandardCharsets.UTF_8)
                        .contains("windowEffects.apply(stage, rootNode, ctx.themeEngine.reduceEffects())"));

        // 3. The media and spectrum sample drops to fifteen seconds under reduced effects.
        Method due = method("com.dsx.desktop.DesktopExperience", "sampleDue", boolean.class, long.class);
        check("the live sample obeys the reduction (DesktopExperience.sampleDue exists)", due != null);
        if (due != null) {
            long two = java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
            long fifteen = java.util.concurrent.TimeUnit.SECONDS.toNanos(15);
            check("normally every two seconds is due", Boolean.TRUE.equals(due.invoke(null, false, two)));
            check("under reduced effects two seconds is not due", Boolean.FALSE.equals(due.invoke(null, true, two)));
            check("and fifteen seconds is due", Boolean.TRUE.equals(due.invoke(null, true, fifteen)));
        }

        // 4. The guide says what the app does.
        Path guide = Path.of("docs/offline/user-guide.html");
        if (!Files.isRegularFile(guide)) {
            check("the user guide is here", false);
        } else {
            String text = Files.readString(guide, StandardCharsets.UTF_8);
            check("the guide does not say safe mode turns plugins off", !text.contains("plugins off"));
            check("the guide does not list a Plugins page", !text.contains("**Plugins**"));
            check("the guide does not say Gaming Mode reduces effects",
                    !text.contains("Gaming Mode** - reduced effects"));
        }

        System.out.println(failures == 0 ? "SAFE MODE: all checks passed"
                : "SAFE MODE: " + failures + " check(s) failed");
        if (failures > 0) System.exit(1);
    }
}
