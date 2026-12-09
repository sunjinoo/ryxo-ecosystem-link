package com.dsx.tools;

import com.dsx.chrome.ChromeFamilies;
import com.dsx.chrome.ChromeFamily;
import com.dsx.core.Settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks the thirty window chrome families: that there really are thirty different frames, that every outline is a
 * usable shape inside the window, and that a choice made for one theme is kept for that theme only.
 */
public final class ChromeFamilyTest {

    private static int failures;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] a) throws Exception {
        List<ChromeFamily> all = ChromeFamily.all();
        check("thirty families: " + all.size(), all.size() == 30);

        Set<String> ids = new HashSet<>();
        Set<String> signatures = new HashSet<>();
        for (ChromeFamily f : all) {
            ids.add(f.id);
            signatures.add(f.signature());
        }
        check("every family has its own id", ids.size() == all.size());
        check("no two families are the same frame: " + signatures.size() + " distinct", signatures.size() == all.size());

        Set<ChromeFamily.Geometry> geometries = new HashSet<>();
        Set<ChromeFamily.Title> titles = new HashSet<>();
        Set<ChromeFamily.Material> materials = new HashSet<>();
        Set<ChromeFamily.Accent> accents = new HashSet<>();
        for (ChromeFamily f : all) {
            geometries.add(f.geometry);
            titles.add(f.title);
            materials.add(f.material);
            accents.add(f.accent);
        }
        check("at least twelve different outlines: " + geometries.size(), geometries.size() >= 12);
        check("at least nine different title treatments: " + titles.size(), titles.size() >= 9);
        check("at least eight different materials: " + materials.size(), materials.size() >= 8);
        check("the accent edge is not always in the same place: " + accents.size(), accents.size() >= 4);

        // every outline has to be a real shape at the size the gallery draws it, and inside its own box
        int outlined = 0;
        boolean inside = true;
        StringBuilder bad = new StringBuilder();
        for (ChromeFamily f : all) {
            double[] pts = f.clipPoints(236, 132);
            if (pts == null) continue;
            outlined++;
            if (pts.length < 6 || pts.length % 2 != 0) { inside = false; bad.append(f.id).append(" "); continue; }
            for (int i = 0; i < pts.length; i += 2) {
                if (pts[i] < -1 || pts[i] > 237 || pts[i + 1] < -1 || pts[i + 1] > 133) {
                    inside = false;
                    bad.append(f.id).append(' ');
                    break;
                }
            }
        }
        check("at least twelve families cut the outline rather than only rounding it: " + outlined, outlined >= 12);
        check("every outline stays inside the frame" + (bad.length() == 0 ? "" : " (outside: " + bad + ")"), inside);

        boolean heights = true;
        for (ChromeFamily f : all) {
            if (f.title != ChromeFamily.Title.NONE && f.titleHeight <= 0) heights = false;
        }
        check("every family with a title bar gives it a height", heights);
        check("no family has a negative border", all.stream().allMatch(f -> f.border >= 0));

        ChromeFamily pill = ChromeFamily.byId("capsule");
        check("the fully round family rounds by half the height", pill != null && Math.abs(pill.effectiveCorner(200) - 100) < 0.01);
        ChromeFamily rect = ChromeFamily.byId("slate-flat");
        check("a plain frame draws with a radius and no clip", rect != null && rect.clipPoints(200, 100) == null);
        check("an unknown id resolves to nothing rather than to a substitute", ChromeFamily.byId("no-such-family") == null);
        check("an index outside the list still lands on a family", ChromeFamily.at(-1) != null && ChromeFamily.at(37) != null);
        check("index 30 wraps to the first family", ChromeFamily.at(30).id.equals(ChromeFamily.at(0).id));

        // the derived family is stable and inside the list
        ChromeFamily a1 = ChromeFamilies.defaultFor("stealth-black");
        ChromeFamily a2 = ChromeFamilies.defaultFor("stealth-black");
        check("the same theme derives the same family every time", a1.id.equals(a2.id));
        ChromeFamily b1 = ChromeFamilies.defaultFor("neon-district");
        check("a different theme derives a family too", b1 != null && b1.id.equals(ChromeFamilies.defaultFor("neon-district").id));

        // a choice belongs to its theme and survives a reload of the settings file
        Path dir = Files.createTempDirectory("chrome-test");
        Path file = dir.resolve("settings.json");
        Settings s = new Settings(file);
        s.load();
        check("nothing is chosen to begin with", !ChromeFamilies.isChosen(s, "stealth-black"));
        check("an unchosen theme wears its derived family",
                ChromeFamilies.forTheme(s, "stealth-black").id.equals(ChromeFamilies.defaultFor("stealth-black").id));
        String chosen = "hex-solid";
        check("a choice is stored", ChromeFamilies.assign(s, "stealth-black", chosen));
        check("the theme wears the chosen family", ChromeFamilies.forTheme(s, "stealth-black").id.equals(chosen));
        check("another theme keeps its own", ChromeFamilies.forTheme(s, "neon-district").id
                .equals(ChromeFamilies.defaultFor("neon-district").id));
        check("an invented family id is refused", !ChromeFamilies.assign(s, "stealth-black", "no-such-family"));
        check("the refusal did not replace the choice", ChromeFamilies.forTheme(s, "stealth-black").id.equals(chosen));

        Settings reloaded = new Settings(file);
        reloaded.load();
        check("the choice survives a restart", ChromeFamilies.forTheme(reloaded, "stealth-black").id.equals(chosen));

        ChromeFamilies.clear(reloaded, "stealth-black");
        check("clearing goes back to the derived family", !ChromeFamilies.isChosen(reloaded, "stealth-black"));
        check("clearing leaves the other themes alone", ChromeFamilies.forTheme(reloaded, "neon-district").id
                .equals(ChromeFamilies.defaultFor("neon-district").id));

        System.out.println(failures == 0 ? "ChromeFamilyTest: all checks passed" : "ChromeFamilyTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
