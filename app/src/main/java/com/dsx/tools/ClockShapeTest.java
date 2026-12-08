package com.dsx.tools;

import com.dsx.desktop.ClockFace;
import com.dsx.desktop.ClockOutlines;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;

import java.util.EnumMap;
import java.util.Map;

/**
 * Headless proof that the 300 themes spread over the eight clock faces rather than falling back to one ring, and that
 * each theme draws the face its own category calls for. Also keeps the styles' outlines honest.
 */
public final class ClockShapeTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        int styles = 0;
        boolean allMapped = true;
        Map<ClockFace.Shape, Integer> perShape = new EnumMap<>(ClockFace.Shape.class);
        for (DesktopThemeSpec.ClockStyle style : DesktopThemeSpec.ClockStyle.values()) {
            styles++;
            ClockFace.Shape shape = ClockFace.shapeFor(style);
            if (shape == null) allMapped = false;
            else perShape.merge(shape, 1, Integer::sum);
        }
        check("every one of the " + styles + " clock styles draws on an outline", allMapped);
        // ClockOutlines maps styles to faces without JavaFX so headless tests can read the catalogue; this keeps that
        // map and the renderer's own shape map telling the same story.
        boolean consistent = true;
        for (DesktopThemeSpec.ClockStyle style : DesktopThemeSpec.ClockStyle.values()) {
            ClockOutlines.Face face = ClockOutlines.faceOf(style);
            ClockFace.Shape shape = ClockFace.shapeFor(style);
            boolean shapeAgrees = switch (face) {
                case SQUARE -> shape == ClockFace.Shape.SQUARE;
                case HEX -> shape == ClockFace.Shape.HEX;
                case ARC -> shape == ClockFace.Shape.ARC;
                case COLON, STACKED, BAR -> shape == ClockFace.Shape.COLUMNS;
                case RING_ANALOG -> shape == ClockFace.Shape.RING && !ClockFace.showsDigital(style);
                case RING_DIGITAL -> shape == ClockFace.Shape.RING && ClockFace.showsDigital(style);
            };
            if (!shapeAgrees) consistent = false;
        }
        check("the face map and the renderer's outline map agree on every style", consistent);
        check("the styles are spread over " + ClockFace.Shape.values().length + " outlines, not one: " + perShape,
                perShape.size() == ClockFace.Shape.values().length);

        Map<ClockOutlines.Face, Integer> perFace = new EnumMap<>(ClockOutlines.Face.class);
        int themes = 0;
        boolean suited = true;
        for (DesktopThemeSpec t : DesktopThemes.ALL) {
            themes++;
            ClockOutlines.Face drawn = ClockOutlines.faceOf(t);
            perFace.merge(drawn, 1, Integer::sum);
            if (drawn != ClockOutlines.faceFor(t)) suited = false;
        }
        check("the catalogue carries 300 themes: " + themes, themes == 300);
        check("every theme draws the face its category calls for", suited);
        check("all " + ClockOutlines.Face.values().length + " faces are carried: " + perFace,
                perFace.size() == ClockOutlines.Face.values().length);

        int floor = themes / 20;                     // no face below 5% of the set
        int ring = perFace.getOrDefault(ClockOutlines.Face.RING_DIGITAL, 0)
                + perFace.getOrDefault(ClockOutlines.Face.RING_ANALOG, 0);
        boolean everyFaceCarries = true;
        for (ClockOutlines.Face f : ClockOutlines.Face.values()) {
            if (perFace.getOrDefault(f, 0) < floor) everyFaceCarries = false;
        }
        check("no face carries fewer than " + floor + " of the " + themes + " themes", everyFaceCarries);
        check("the ring is not the default: " + ring + " of " + themes + " themes (" + (100 * ring / themes)
                + "%) are on it", ring <= themes / 5);

        System.out.println(failures == 0 ? "ClockShapeTest: all checks passed" : "ClockShapeTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }
}
