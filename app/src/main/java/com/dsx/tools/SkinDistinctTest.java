package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Headless proof that the twenty application skins are twenty designs, not twenty recolours: every skin carries all
 * five structural axes, no two skins share the same structure and shape, and no two share the same full signature.
 * This does not look at them; it stops the catalogue from collapsing into duplicates before anyone renders it.
 */
public final class SkinDistinctTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static String structure(AppSkin s) {
        return s.cardForm + "/" + s.metricForm + "/" + s.controlForm + "/" + s.typeForm + "/" + s.layoutForm;
    }

    private static String signature(AppSkin s) {
        return structure(s) + "/" + s.radius + "/" + s.pad + "/" + s.glow + "/" + s.fontSize + "/" + s.titleSize
                + "/" + s.dark.bg + "/" + s.dark.accent + "/" + s.cardStyle + "/" + s.navStyle
                + "/" + s.headerStyle + "/" + s.heroStyle;
    }

    public static void main(String[] args) {
        List<AppSkin> skins = AppSkins.all();
        check("the catalogue carries twenty skins: " + skins.size(), skins.size() == 20);

        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        Set<String> structures = new HashSet<>();
        Set<String> signatures = new HashSet<>();
        boolean allDescribed = true;
        boolean allAxes = true;
        for (AppSkin s : skins) {
            ids.add(s.id);
            names.add(s.name);
            structures.add(structure(s));
            signatures.add(signature(s));
            if (s.tagline == null || s.tagline.isBlank() || s.description == null || s.description.isBlank()) {
                allDescribed = false;
                System.out.println("      " + s.id + ": no tagline or description");
            }
            if (s.cardForm == null || s.metricForm == null || s.controlForm == null || s.typeForm == null
                    || s.layoutForm == null) {
                allAxes = false;
                System.out.println("      " + s.id + ": missing a structural axis");
            }
        }
        check("every skin has its own id: " + ids.size(), ids.size() == skins.size());
        check("every skin has its own name: " + names.size(), names.size() == skins.size());
        check("every skin carries all five structural axes", allAxes);
        check("every skin says what it is (tagline and description)", allDescribed);
        check("no two skins share the same structure and shape: " + structures.size() + " distinct structures",
                structures.size() == skins.size());
        check("no two skins share a full signature (forms, shape, type, palette, card and nav treatment): "
                + signatures.size(), signatures.size() == skins.size());

        System.out.println(failures == 0 ? "SkinDistinctTest: all checks passed" : "SkinDistinctTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
