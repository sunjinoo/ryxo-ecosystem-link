package com.dsx.selftest;

import com.dsx.core.AppPaths;
import com.dsx.core.Profile;
import com.dsx.core.Settings;
import com.dsx.profiles.ProfileEngine;
import com.dsx.profiles.ProfileStore;
import com.dsx.ui.AppContext;
import javafx.application.Platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/**
 * Applies real profiles to a real application context and checks what actually changed.
 *
 * This needs the interface toolkit (the widget host opens windows), so it runs under a display, not in
 * a terminal alone: see profiletest.sh. It is the check the plain self-test cannot make - that switching
 * a profile changes the theme, the widgets and the saved settings, and that the result survives a
 * settings reload.
 */
public final class ProfileApplyTest {

    private static final List<String> failures = new ArrayList<>();
    private static int passed;

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("ryxo-apply-test");
        System.setProperty("dsx.home", home.toString());
        System.out.println("data folder for this run: " + home);

        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                run();
            } catch (Throwable t) {
                failures.add("run threw " + t);
                t.printStackTrace();
            } finally {
                done.countDown();
            }
        });
        done.await();
        Platform.exit();

        System.out.println();
        System.out.println("passed: " + passed + "   failed: " + failures.size());
        for (String f : failures) System.out.println("FAIL " + f);
        System.exit(failures.isEmpty() ? 0 : 1);
    }

    private static void run() throws Exception {
        Settings settings = new Settings(AppPaths.settingsFile());
        settings.load();
        AppContext ctx = new AppContext(settings);
        String startTheme = ctx.themeEngine.current() == null ? "" : ctx.themeEngine.current().id;
        int startWidgets = ctx.widgets.widgets().size();
        System.out.println("starting theme: " + startTheme + ", widgets: " + startWidgets);

        Profile gaming = ProfileEngine.presets().stream().filter(p -> p.name.equals("Gaming")).findFirst().orElseThrow();
        ProfileEngine.Applied a1 = ProfileEngine.apply(ctx, gaming);
        check("applying Gaming sets its theme", "gaming-red".equals(ctx.themeEngine.current().id));
        check("applying Gaming creates its three widgets", ctx.widgets.widgets().size() == 3);
        check("applying Gaming records it as the active profile",
                gaming.id.equals(settings.getString("profiles.active", "")));
        check("applying Gaming saves the theme into settings", "gaming-red".equals(settings.getString("ui.theme", "")));
        check("applying Gaming reports what it changed", !a1.done.isEmpty());
        System.out.println("  report: " + a1.summary());

        Profile minimal = ProfileEngine.presets().stream().filter(p -> p.name.equals("Minimal")).findFirst().orElseThrow();
        ProfileEngine.Applied a2 = ProfileEngine.apply(ctx, minimal);
        check("switching to Minimal changes the theme", "obsidian-flat".equals(ctx.themeEngine.current().id));
        check("switching to Minimal leaves one widget", ctx.widgets.widgets().size() == 1);
        check("switching to Minimal switches the effect setting", ctx.themeEngine.reduceEffects());
        System.out.println("  report: " + a2.summary());

        // persistence: a fresh read of the settings file, as the next start of the application does
        Settings reloaded = new Settings(AppPaths.settingsFile());
        reloaded.load();
        check("the applied theme survives a settings reload", "obsidian-flat".equals(reloaded.getString("ui.theme", "")));
        check("the active profile survives a settings reload",
                minimal.id.equals(reloaded.getString("profiles.active", "")));
        check("the widget list survives a settings reload", reloaded.getList("desktop.widgets").size() == 1);

        check("each switch kept a previous state", ProfileStore.history().size() >= 2);

        // the engine itself must refuse an id it does not have, and keep the current theme
        String before = ctx.themeEngine.current().id;
        boolean refused = !ctx.themeEngine.apply("theme-that-does-not-exist");
        check("the theme engine refuses an id it does not have", refused);
        check("a refused apply leaves the current theme in place", before.equals(ctx.themeEngine.current().id));
        check("a refused apply explains itself", !ctx.themeEngine.lastNotes().isEmpty());
        System.out.println("  note: " + ctx.themeEngine.lastNotes());

        // a composition standing on a theme that is gone must report it, not stand on something else
        int fallbacksBefore = com.dsx.theme.Themes.fallbackCount();
        com.dsx.theme.Theme comp = new com.dsx.theme.Theme();
        comp.id = "composite-selftest";
        comp.name = "Self test composite";
        comp.scope = "composite";
        comp.baseId = "theme-that-does-not-exist";
        String themeBeforeComp = ctx.themeEngine.current().id;
        int parts = ctx.themeEngine.applyComposite(comp);
        check("a composition over a missing theme says so", !ctx.themeEngine.lastNotes().isEmpty());
        check("a composition over a missing theme applies nothing", parts == 0);
        check("a composition over a missing theme leaves the theme in place",
                themeBeforeComp.equals(ctx.themeEngine.current().id));
        check("no path resolved the missing theme to a default",
                com.dsx.theme.Themes.fallbackCount() == fallbacksBefore);
        System.out.println("  note: " + ctx.themeEngine.lastNotes());

        // a profile that points at a theme which is not in the build must say so, not apply something else
        Profile broken = new Profile();
        broken.name = "Broken reference";
        broken.themeId = "theme-that-does-not-exist";
        ProfileEngine.Applied a3 = ProfileEngine.apply(ctx, broken);
        check("a missing theme is reported instead of substituted",
                a3.failed.stream().anyMatch(s -> s.contains("theme-that-does-not-exist")));
        System.out.println("  report: " + a3.summary());
    }

    private static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("ok   " + what); }
        else { failures.add(what); System.out.println("FAIL " + what); }
    }
}
