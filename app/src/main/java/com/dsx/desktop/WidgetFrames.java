package com.dsx.desktop;

/**
 * The shape a desktop widget's card takes, chosen per theme.
 *
 * <p>Every theme used to draw the same rounded rectangle, so three hundred themes read as one product with a different
 * photograph behind it. The frame is now one of a set of families, picked from the theme itself - its category first, so
 * a cyberpunk theme and a minimal one do not look alike, and then its number, so two themes in the same category do not
 * look alike either. A family changes the corner radius, the border, the padding, the card's width and the accent the
 * card carries; the ink contrast work stays where it was, so a different shape never costs readability.
 */
public final class WidgetFrames {

    /** One family of card shapes. The names are the shapes, not the themes. */
    public enum Frame {
        /** A soft floating card with a hairline edge. */
        GLASS,
        /** Square corners, a solid surface: a panel rather than a card. */
        SLAB,
        /** No fill at all: a hairline outline on the wallpaper, the numbers on the artwork itself. */
        OUTLINE,
        /** A capsule, fully rounded, for short figures. */
        CAPSULE,
        /** A poster: a wide card with a heavy rule under the caption and a much larger figure. */
        POSTER,
        /** A terminal block: square, monospaced, a bracket of accent down the leading edge. */
        TERMINAL,
        /** A tile: square, dense, no border, an accent band across the top. */
        TILE,
        /** A rail: narrow, tall corners cut hard, the accent as a strip along one side. */
        RAIL,
        /** A framed sheet: double edge, generous padding, small caps. */
        SHEET
    }

    private WidgetFrames() {
    }

    /** The family this theme draws its widget cards in. */
    public static Frame of(DesktopThemeSpec spec) {
        if (spec == null) return Frame.GLASS;
        Frame[] all = Frame.values();
        int base = switch (spec.category) {
            case CYBERPUNK -> 5;   // TERMINAL
            case GAMING -> 6;      // TILE
            case MINIMAL, PRODUCTIVITY -> 1; // SLAB
            case NATURE -> 2;      // OUTLINE
            case SCI_FI -> 0;      // GLASS
            case ARCHITECTURE -> 8; // SHEET
            case GLASS -> 0;
            case TECHNICAL -> 5;
            case ANIME -> 3;       // CAPSULE
            default -> 4;          // POSTER
        };
        // two themes of one category still differ: the number walks the rest of the families
        int step = Math.floorMod(spec.number * 3 + spec.nameEn.length(), all.length);
        return all[(base + step) % all.length];
    }

    /** Corner radius for a family, in pixels. */
    public static double radius(Frame f) {
        return switch (f) {
            case GLASS -> 14;
            case SLAB -> 2;
            case OUTLINE -> 6;
            case CAPSULE -> 999;
            case POSTER -> 4;
            case TERMINAL -> 0;
            case TILE -> 0;
            case RAIL -> 3;
            case SHEET -> 8;
        };
    }

    /** How wide the card is, so a family reads as a different shape and not only as a different corner. */
    public static double width(Frame f) {
        return switch (f) {
            case POSTER -> 330;
            case RAIL -> 210;
            case TILE -> 236;
            case TERMINAL -> 244;
            case CAPSULE -> 268;
            default -> 252;
        };
    }

    /** Padding inside the card. */
    public static javafx.geometry.Insets padding(Frame f) {
        return switch (f) {
            case SHEET -> new javafx.geometry.Insets(18, 20, 18, 20);
            case TILE -> new javafx.geometry.Insets(10, 12, 12, 12);
            case POSTER -> new javafx.geometry.Insets(14, 18, 16, 18);
            case CAPSULE -> new javafx.geometry.Insets(10, 18, 10, 18);
            default -> new javafx.geometry.Insets(12, 14, 12, 14);
        };
    }

    /** The figure's size, so a poster shouts and a tile stays dense. */
    public static double valueSize(Frame f) {
        return switch (f) {
            case POSTER -> 30;
            case RAIL -> 18;
            case TILE -> 16;
            case TERMINAL -> 15;
            default -> 17;
        };
    }

    /** True for the families drawn in a monospaced face. */
    public static boolean monospaced(Frame f) {
        return f == Frame.TERMINAL;
    }

    /**
     * The card's own style: fill, corner, border and the accent the family carries. The fill is passed in because it is
     * fitted to the wallpaper for readable ink, and a shape never overrides that.
     */
    public static String style(Frame f, DesktopThemeSpec spec, boolean light, String fillColour, String accent) {
        double r = radius(f);
        String edge;
        String extra = "";
        switch (f) {
            case OUTLINE -> {
                return "-fx-background-color: " + rgba(light ? "#FFFFFF" : spec.panel, light ? 0.10 : 0.16) + ";"
                        + "-fx-background-radius: " + r + ";"
                        + "-fx-border-color: " + accent + ";"
                        + "-fx-border-width: 1.4;"
                        + "-fx-border-radius: " + r + ";";
            }
            case TERMINAL -> {
                edge = "-fx-border-color: " + accent + " transparent transparent " + accent + ";"
                        + "-fx-border-width: 0 0 0 4;";
                extra = edge;
            }
            case TILE -> extra = "-fx-border-color: transparent transparent " + rgba(accent, 0.75) + " transparent;"
                    + "-fx-border-width: 0 0 3 0;";
            case RAIL -> extra = "-fx-border-color: transparent " + rgba(accent, 0.85) + " transparent transparent;"
                    + "-fx-border-width: 0 4 0 0;";
            case SHEET -> extra = "-fx-border-color: " + rgba(accent, 0.55) + ";"
                    + "-fx-border-width: 1;"
                    + "-fx-border-insets: 4;";
            case POSTER -> extra = "-fx-border-color: transparent transparent " + rgba(accent, 0.90) + " transparent;"
                    + "-fx-border-width: 0 0 2 0;";
            case SLAB -> extra = "-fx-border-color: " + rgba(accent, 0.35) + "; -fx-border-width: 1;";
            default -> extra = "-fx-border-color: " + rgba(accent, 0.20) + "; -fx-border-width: 1;";
        }
        return "-fx-background-color: " + fillColour + ";"
                + "-fx-background-radius: " + r + ";"
                + extra
                + "-fx-border-radius: " + r + ";";
    }

    private static String rgba(String hex, double alpha) {
        javafx.scene.paint.Color c = javafx.scene.paint.Color.web(hex);
        return String.format(java.util.Locale.ROOT, "rgba(%d,%d,%d,%.2f)",
                Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255), alpha);
    }
}
