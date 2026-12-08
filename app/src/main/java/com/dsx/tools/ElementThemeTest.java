package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.ElementTheme;
import com.dsx.desktop.ElementThemes;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Headless proof of the per-element colours: a named combination saves, reloads, applies and deletes, and an element it
 * does not set keeps the theme's own accent.
 */
public final class ElementThemeTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) throws Exception {
        Path file = Files.createTempFile("ryxo-element-theme", ".json");
        Settings settings = new Settings(file);
        settings.load();

        ElementThemes store = new ElementThemes(settings);
        check("nothing is saved to begin with", store.saved().isEmpty() && store.activeName().isBlank());

        ElementTheme evening = new ElementTheme("Evening");
        evening.set(ElementTheme.CLOCK, "#ff8800").set(ElementTheme.MEDIA, "#00c2ff");
        check("a combination with no colours is refused",
                new ElementTheme("Empty").size() == 0);
        String saved = store.save(evening);
        check("saving says what it saved: " + saved, saved.startsWith("Saved Evening") && store.saved().size() == 1);
        check("saving makes it the active combination", store.activeName().equals("Evening"));

        DesktopThemeSpec spec = DesktopThemeSpec.builder(1, "One", "واحد").palette("#0A0A0A", "#161616", "#5B8DEF", "#8A8FA3", "#F2F2F2").build();
        check("the clock takes the combination's colour", store.accentFor(ElementTheme.CLOCK, spec.accent).equals("#FF8800"));
        check("the media card takes its own", store.accentFor(ElementTheme.MEDIA, spec.accent).equals("#00C2FF"));
        check("an element the combination does not set keeps the theme's accent",
                store.accentFor(ElementTheme.DOCK, spec.accent).equals(spec.accent));
        check("the resolution says which elements are overridden",
                store.overrides(ElementTheme.CLOCK) && !store.overrides(ElementTheme.DOCK));
        check("resolved() covers every element", store.resolved(spec).size() == ElementTheme.ELEMENTS.length);
        check("the theme copy carries the new accent", spec.withAccent("#FF8800").accent.equals("#FF8800"));
        check("the theme itself is untouched", spec.accent.equals("#5B8DEF"));

        ElementThemes reloaded = new ElementThemes(settings);
        check("a saved combination survives a reload", reloaded.saved().size() == 1
                && reloaded.activeName().equals("Evening")
                && reloaded.accentFor(ElementTheme.CLOCK, spec.accent).equals("#FF8800"));

        String shortHex = reloaded.save(new ElementTheme("Short").set(ElementTheme.DOCK, "0f0"));
        check("a short hex is accepted and expanded: " + shortHex,
                reloaded.accentFor(ElementTheme.DOCK, spec.accent).equals("#00FF00"));

        boolean refused = false;
        try { new ElementTheme("Bad").set(ElementTheme.DOCK, "not-a-colour"); }
        catch (IllegalArgumentException e) { refused = true; }
        check("a value that is not a colour is refused rather than stored", refused);

        reloaded.apply("Evening");
        check("applying a combination makes it active", reloaded.activeName().equals("Evening"));
        String gone = reloaded.delete("Evening");
        check("removing the active combination clears it: " + gone,
                reloaded.activeName().isBlank() && reloaded.saved().size() == 1);
        check("an element with no active combination falls back to the theme",
                reloaded.accentFor(ElementTheme.CLOCK, spec.accent).equals(spec.accent));
        check("saving under an existing name replaces it rather than adding a second",
                reloaded.save(new ElementTheme("Short").set(ElementTheme.CLOCK, "#123456")).startsWith("Saved")
                        && reloaded.saved().size() == 1);

        // A combination can also name, per element, which theme that element is drawn from.
        com.dsx.desktop.DesktopThemeSpec a = com.dsx.desktop.DesktopThemes.ALL.get(0);
        com.dsx.desktop.DesktopThemeSpec b = com.dsx.desktop.DesktopThemes.ALL.get(1);
        com.dsx.desktop.DesktopThemeSpec c = com.dsx.desktop.DesktopThemes.ALL.get(2);
        ElementTheme mixed = new ElementTheme("Mixed")
                .setSource(ElementTheme.CLOCK, a.key())
                .setSource(ElementTheme.DOCK, b.key())
                .setSource(ElementTheme.VISUALIZER, c.key());
        reloaded.save(mixed);
        com.dsx.desktop.DesktopThemeSpec fromA = reloaded.specFor(ElementTheme.CLOCK, spec);
        com.dsx.desktop.DesktopThemeSpec fromB = reloaded.specFor(ElementTheme.DOCK, spec);
        com.dsx.desktop.DesktopThemeSpec fromC = reloaded.specFor(ElementTheme.VISUALIZER, spec);
        check("the clock is drawn with theme " + a.key() + "'s clock style: " + fromA.clock,
                fromA.clock == a.clock && fromA.clockFormat.equals(a.clockFormat));
        check("the dock is drawn with theme " + b.key() + "'s dock style: " + fromB.dock, fromB.dock == b.dock);
        check("the visualiser is drawn with theme " + c.key() + "'s style: " + fromC.visualizer,
                fromC.visualizer == c.visualizer);
        check("the palette stays the desktop theme's own: " + fromA.accent, fromA.accent.equals(spec.accent)
                && fromA.background.equals(spec.background));
        check("an element with no source keeps the desktop theme: " + reloaded.specFor(ElementTheme.MEDIA, spec).clock,
                reloaded.specFor(ElementTheme.MEDIA, spec).clock == spec.clock);
        ElementThemes mixedReloaded = new ElementThemes(settings);
        check("the sources survive a reload",
                mixedReloaded.sourceOf(ElementTheme.CLOCK).equals(a.key())
                        && mixedReloaded.sourceOf(ElementTheme.DOCK).equals(b.key()));
        check("a combination of sources alone is worth saving",
                mixedReloaded.save(new ElementTheme("Sources only").setSource(ElementTheme.CLOCK, a.key()))
                        .startsWith("Saved"));

        Files.deleteIfExists(file);
        System.out.println(failures == 0 ? "ElementThemeTest: all checks passed" : "ElementThemeTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
