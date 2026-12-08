package com.dsx.tools;

import com.dsx.desktop.ClockFace;
import com.dsx.desktop.DesktopThemeSpec;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

/**
 * Headless proof that the clock styles are built on several outlines, not one ring recoloured: every style maps to a
 * shape, every shape carries more than one style, and no style is left without one.
 */
public final class ClockShapeTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        Map<ClockFace.Shape, Integer> perShape = new EnumMap<>(ClockFace.Shape.class);
        int styles = 0;
        boolean allMapped = true;
        for (DesktopThemeSpec.ClockStyle style : DesktopThemeSpec.ClockStyle.values()) {
            styles++;
            ClockFace.Shape shape = ClockFace.shapeFor(style);
            if (shape == null) allMapped = false;
            else perShape.merge(shape, 1, Integer::sum);
        }
        check("every one of the " + styles + " clock styles draws on an outline", allMapped);
        check("the styles are spread over " + ClockFace.Shape.values().length + " outlines, not one: " + perShape,
                perShape.size() == ClockFace.Shape.values().length);
        boolean shared = true;
        for (ClockFace.Shape shape : EnumSet.allOf(ClockFace.Shape.class)) {
            if (perShape.getOrDefault(shape, 0) < 2) shared = false;
        }
        check("no outline carries a single style", shared);
        System.out.println(failures == 0 ? "ClockShapeTest: all checks passed" : "ClockShapeTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
