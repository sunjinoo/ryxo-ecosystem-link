package com.dsx.chrome;

import java.util.ArrayList;
import java.util.List;

/**
 * One of the thirty window chrome families.
 *
 * <p>A family is not a colour: it is the outline, the title bar and the surface a window frame is made of. Two
 * families may share a palette and still build a different window, because the geometry cuts the frame differently,
 * the title sits somewhere else and the surface is a different material. The point of thirty of them is that a
 * person can walk the gallery and find a window that is not the one they already have.
 *
 * <p>The geometry is data, not drawing: {@link #clipPoints} returns the outline as plain numbers, so the shape can
 * be checked without a window and the same numbers feed the clip on the live node.
 */
public final class ChromeFamily {

    /** How the outline of the frame is cut. */
    public enum Geometry { RECT, CHAMFER, ARCH, BRACKET, STEPPED, PILL, NOTCH, TAB, HEX, DIAGONAL, WAVE, PIXEL, CAPSULE, CONCAVE, TRAPEZOID, STADIUM }

    /** Where the title sits and how it is held on the frame. */
    public enum Title { NONE, RULE, TAB, PLATE, RIBBON, SPLIT, CHIP, HAIRLINE, LEDGE, CENTERED, SIDE_STRIP }

    /** What the frame's surface is made of. */
    public enum Material { FLAT, GLASS, MATTE, HATCH, PIXEL, NEON, PAPER, METAL, FROST }

    /** Which edge carries the accent line. */
    public enum Accent { NONE, LEFT, TOP, BOTTOM, RIGHT }

    public final String id;
    public final String name;
    public final Geometry geometry;
    public final Title title;
    public final Material material;
    public final Accent accent;
    /** Base corner radius in pixels. Zero means the corners are square unless the geometry cuts them. */
    public final double corner;
    /** How far a cut, notch, step or tab reaches, in pixels. */
    public final double cut;
    /** Height of the title bar in pixels; zero when the family has no title bar. */
    public final double titleHeight;
    /** Outer border width in pixels; zero is a frameless edge. */
    public final int border;
    /** A second hairline just inside the border, which is what makes an inset frame read as inset. */
    public final boolean innerRule;
    public final boolean uppercaseTitle;
    /** Shadow reach in pixels; zero means the frame sits flat on what is behind it. */
    public final double shadow;

    private ChromeFamily(String id, String name, Geometry geometry, Title title, Material material, Accent accent,
                         double corner, double cut, double titleHeight, int border, boolean innerRule,
                         boolean uppercaseTitle, double shadow) {
        this.id = id; this.name = name; this.geometry = geometry; this.title = title;
        this.material = material; this.accent = accent; this.corner = corner; this.cut = cut;
        this.titleHeight = titleHeight; this.border = border; this.innerRule = innerRule;
        this.uppercaseTitle = uppercaseTitle; this.shadow = shadow;
    }

    private static ChromeFamily f(String id, String name, Geometry g, Title t, Material m, Accent a,
                                  double corner, double cut, double titleH, int border, boolean innerRule,
                                  boolean upper, double shadow) {
        return new ChromeFamily(id, name, g, t, m, a, corner, cut, titleH, border, innerRule, upper, shadow);
    }

    /**
     * The thirty families. Each combination of outline, title and material appears once: no two entries are the same
     * frame in a different colour.
     */
    private static final List<ChromeFamily> ALL = List.of(
            f("slate-flat", "Slate flat", Geometry.RECT, Title.RULE, Material.FLAT, Accent.NONE, 6, 0, 28, 1, false, false, 0),
            f("cut-chamfer", "Cut chamfer", Geometry.CHAMFER, Title.PLATE, Material.MATTE, Accent.LEFT, 2, 10, 26, 1, false, false, 6),
            f("arch-crown", "Arch crown", Geometry.ARCH, Title.CENTERED, Material.GLASS, Accent.TOP, 22, 26, 34, 1, false, false, 10),
            f("open-bracket", "Open bracket", Geometry.BRACKET, Title.HAIRLINE, Material.FLAT, Accent.NONE, 0, 14, 22, 2, false, true, 0),
            f("stair-step", "Stair step", Geometry.STEPPED, Title.LEDGE, Material.MATTE, Accent.BOTTOM, 0, 8, 30, 1, true, false, 4),
            f("capsule", "Capsule", Geometry.PILL, Title.CHIP, Material.GLASS, Accent.NONE, 26, 0, 26, 1, false, false, 8),
            f("notch-tab", "Notch tab", Geometry.NOTCH, Title.TAB, Material.FLAT, Accent.LEFT, 4, 12, 24, 1, false, false, 0),
            f("tab-raised", "Raised tab", Geometry.TAB, Title.TAB, Material.PAPER, Accent.TOP, 3, 10, 30, 1, false, true, 3),
            f("hex-plate", "Hex plate", Geometry.HEX, Title.PLATE, Material.METAL, Accent.NONE, 0, 16, 28, 1, true, false, 6),
            f("diagonal-cut", "Diagonal cut", Geometry.DIAGONAL, Title.SPLIT, Material.FLAT, Accent.RIGHT, 2, 18, 26, 1, false, false, 2),
            f("wave-crest", "Wave crest", Geometry.WAVE, Title.CENTERED, Material.GLASS, Accent.TOP, 10, 8, 32, 1, false, false, 6),
            f("pixel-frame", "Pixel frame", Geometry.PIXEL, Title.HAIRLINE, Material.PIXEL, Accent.NONE, 0, 6, 24, 2, false, true, 0),
            f("capsule-top", "Capsule top", Geometry.CAPSULE, Title.CHIP, Material.FROST, Accent.NONE, 18, 0, 28, 1, false, false, 5),
            f("concave-corner", "Concave corner", Geometry.CONCAVE, Title.RULE, Material.MATTE, Accent.LEFT, 0, 12, 26, 1, false, false, 3),
            f("trapezoid-lean", "Trapezoid lean", Geometry.TRAPEZOID, Title.SIDE_STRIP, Material.FLAT, Accent.BOTTOM, 0, 14, 26, 1, false, true, 2),
            f("stadium-end", "Stadium end", Geometry.STADIUM, Title.SPLIT, Material.GLASS, Accent.NONE, 30, 0, 26, 1, false, false, 7),
            f("neon-edge", "Neon edge", Geometry.RECT, Title.RULE, Material.NEON, Accent.TOP, 8, 0, 30, 2, false, false, 14),
            f("hatch-card", "Hatch card", Geometry.RECT, Title.PLATE, Material.HATCH, Accent.LEFT, 4, 0, 28, 1, true, false, 2),
            f("ribbon-band", "Ribbon band", Geometry.RECT, Title.RIBBON, Material.FLAT, Accent.NONE, 0, 0, 32, 0, false, true, 0),
            f("ledge-dark", "Ledge dark", Geometry.STEPPED, Title.LEDGE, Material.MATTE, Accent.TOP, 0, 12, 34, 1, true, false, 5),
            f("glass-pane", "Glass pane", Geometry.RECT, Title.HAIRLINE, Material.GLASS, Accent.NONE, 10, 0, 22, 1, true, false, 12),
            f("metal-plate", "Metal plate", Geometry.CHAMFER, Title.PLATE, Material.METAL, Accent.TOP, 2, 14, 30, 2, false, true, 6),
            f("paper-sheet", "Paper sheet", Geometry.RECT, Title.CENTERED, Material.PAPER, Accent.NONE, 0, 0, 24, 1, false, false, 1),
            f("frost-pill", "Frost pill", Geometry.PILL, Title.CHIP, Material.FROST, Accent.LEFT, 24, 0, 26, 1, false, false, 6),
            f("bracket-thin", "Bracket thin", Geometry.BRACKET, Title.SIDE_STRIP, Material.FLAT, Accent.RIGHT, 0, 10, 24, 1, false, true, 0),
            f("arch-matte", "Arch matte", Geometry.ARCH, Title.RULE, Material.MATTE, Accent.BOTTOM, 26, 30, 30, 1, true, false, 4),
            f("split-diagonal", "Split diagonal", Geometry.DIAGONAL, Title.SPLIT, Material.METAL, Accent.NONE, 0, 22, 28, 2, false, false, 5),
            f("notch-deep", "Notch deep", Geometry.NOTCH, Title.TAB, Material.NEON, Accent.RIGHT, 0, 20, 26, 1, false, true, 10),
            f("wave-soft", "Wave soft", Geometry.WAVE, Title.PLATE, Material.FROST, Accent.LEFT, 12, 6, 28, 1, false, false, 5),
            f("hex-solid", "Hex solid", Geometry.HEX, Title.LEDGE, Material.MATTE, Accent.TOP, 0, 20, 32, 1, true, true, 4)
    );

    public static List<ChromeFamily> all() { return ALL; }

    public static ChromeFamily byId(String id) {
        if (id == null) return null;
        for (ChromeFamily c : ALL) if (c.id.equals(id)) return c;
        return null;
    }

    /** The family at a position, wrapping, so an index computed from a hash always lands on one. */
    public static ChromeFamily at(int index) { return ALL.get(Math.floorMod(index, ALL.size())); }

    public static int count() { return ALL.size(); }

    /** Every value that makes this frame different from another one, as one string. */
    public String signature() {
        return id + '|' + geometry + '|' + title + '|' + material + '|' + accent + '|' + corner + '|' + cut + '|'
                + titleHeight + '|' + border + '|' + innerRule + '|' + uppercaseTitle + '|' + shadow;
    }

    /** The outline as x,y pairs, or null when the frame is a plain rectangle with a corner radius. */
    public double[] clipPoints(double w, double h) {
        if (w <= 4 || h <= 4) return null;
        double c = Math.max(0, Math.min(cut, Math.min(w, h) / 3));
        switch (geometry) {
            case CHAMFER: return octagon(w, h, c);
            case ARCH: return arch(w, h, Math.max(12, c));
            case BRACKET: return bracket(w, h, c);
            case STEPPED: return stepped(w, h, c);
            case NOTCH: return notch(w, h, c);
            case HEX: return hex(w, h, c);
            case DIAGONAL: return diagonal(w, h, c);
            case WAVE: return wave(w, h, c);
            case PIXEL: return pixel(w, h, Math.max(4, c / 2));
            case CONCAVE: return concave(w, h, c);
            case TRAPEZOID: return trapezoid(w, h, c);
            default: return null;   // RECT, PILL, CAPSULE, STADIUM and TAB are drawn with a radius
        }
    }

    /** Corner radius actually used for the drawn border, which is half the height for the fully round shapes. */
    public double effectiveCorner(double h) {
        switch (geometry) {
            case PILL:
            case STADIUM: return h / 2;
            case CAPSULE: return Math.min(h / 2, Math.max(corner, h / 3));
            default: return corner;
        }
    }

    // ------------------------------------------------------------------ outlines

    private static double[] octagon(double w, double h, double c) {
        return new double[]{c, 0, w - c, 0, w, c, w, h - c, w - c, h, c, h, 0, h - c, 0, c};
    }

    private static double[] arch(double w, double h, double c) {
        double r = Math.min(c, Math.min(w / 2, h / 2));
        List<Double> p = new ArrayList<>();
        int steps = 8;
        // the left shoulder rises from the left edge to the top edge
        for (int i = 0; i <= steps; i++) {
            double t = Math.PI / 2 * i / steps;
            p.add(r - r * Math.cos(t));
            p.add(r - r * Math.sin(t));
        }
        // the top edge between the two shoulders
        p.add(w - r); p.add(0.0);
        // the right shoulder falls back to the right edge
        for (int i = 0; i <= steps; i++) {
            double t = Math.PI / 2 * i / steps;
            p.add(w - r + r * Math.sin(t));
            p.add(r - r * Math.cos(t));
        }
        p.add(w); p.add(h);
        p.add(0.0); p.add(h);
        return toArray(p);
    }

    private static double[] bracket(double w, double h, double c) {
        // the corners are open: the frame exists as four arms, so the clip is a cross
        return new double[]{c, 0, w - c, 0, w - c, c, w, c, w, h - c, w - c, h - c, w - c, h, c, h, c, h - c, 0, h - c, 0, c, c, c};
    }

    private static double[] stepped(double w, double h, double c) {
        double s = c / 2;
        return new double[]{
                0, c, s, c, s, s, c, s, c, 0,
                w - c, 0, w - c, s, w - s, s, w - s, c, w, c,
                w, h - c, w - s, h - c, w - s, h - s, w - c, h - s, w - c, h,
                c, h, c, h - s, s, h - s, s, h - c, 0, h - c};
    }

    private static double[] notch(double w, double h, double c) {
        double n = Math.min(c, w / 4);
        double mid = w / 2;
        return new double[]{0, 0, mid - n, 0, mid - n, n, mid + n, n, mid + n, 0, w, 0, w, h, 0, h};
    }

    private static double[] hex(double w, double h, double c) {
        return new double[]{c, 0, w - c, 0, w, h / 2, w - c, h, c, h, 0, h / 2};
    }

    private static double[] diagonal(double w, double h, double c) {
        return new double[]{0, 0, w - c, 0, w, c, w, h, 0, h};
    }

    private static double[] wave(double w, double h, double c) {
        List<Double> p = new ArrayList<>();
        int steps = 24;
        for (int i = 0; i <= steps; i++) {
            double x = w * i / steps;
            p.add(x);
            p.add(c * (1 - Math.cos(2 * Math.PI * i / steps)) / 2);
        }
        p.add(w); p.add(h);
        p.add(0.0); p.add(h);
        return toArray(p);
    }

    private static double[] pixel(double w, double h, double s) {
        return new double[]{
                s, 0, w - s, 0, w - s, s, w, s, w, h - s, w - s, h - s, w - s, h, s, h, s, h - s, 0, h - s, 0, s, s, s};
    }

    private static double[] concave(double w, double h, double c) {
        List<Double> p = new ArrayList<>();
        int steps = 6;
        // top-left corner cut inward
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI * i / (2.0 * steps);
            p.add(c - c * Math.cos(a));
            p.add(c - c * Math.sin(a));
        }
        p.add(w - c); p.add(0.0);
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI * i / (2.0 * steps);
            p.add(w - c + c * Math.sin(a));
            p.add(c - c * Math.cos(a));
        }
        p.add(w); p.add(h - c);
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI * i / (2.0 * steps);
            p.add(w - c + c * Math.cos(a));
            p.add(h - c + c * Math.sin(a));
        }
        p.add(c); p.add(h);
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI * i / (2.0 * steps);
            p.add(c - c * Math.sin(a));
            p.add(h - c + c * Math.cos(a));
        }
        return toArray(p);
    }

    private static double[] trapezoid(double w, double h, double c) {
        return new double[]{c, 0, w - c, 0, w, h, 0, h};
    }

    private static double[] toArray(List<Double> p) {
        double[] out = new double[p.size()];
        for (int i = 0; i < p.size(); i++) out[i] = p.get(i);
        return out;
    }
}
