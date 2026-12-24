package com.dsx.desktop;

/**
 * Which of the eight clock faces each theme draws, and why.
 *
 * <p>The clock used to fall back to one ring for most of the catalogue: 23 of the 40 styles were the same face in
 * another colour. This assigns a face by what the theme is, not by its position in the list, so a geometric theme gets
 * a frame, a soft natural theme a horizon, a data theme the timeline bar, and the editorial themes the two-column
 * faces. The ring is kept for the themes that are genuinely circular, and it is no longer where everything lands.
 */
public final class ClockOutlines {

    /** The eight faces the renderer can draw. Two of them share the ring outline but are not the same clock. */
    public enum Face {
        RING_DIGITAL("ring, digital readout"),
        RING_ANALOG("ring, hands only"),
        SQUARE("square frame"),
        HEX("hexagon"),
        ARC("horizon arc"),
        COLON("two columns, colon"),
        STACKED("two columns, stacked"),
        BAR("two columns, day bar");

        /**
         * The English name of the face.
         *
         * <p>No page draws it: the picker shows the theme's name, and the face is chosen from the theme. Two developer
         * tools do print it - the contact sheet and the contrast report - so it stays English on purpose and is on the
         * census's list of strings no page shows.
         */
        public final String label;

        Face(String label) { this.label = label; }
    }

    private ClockOutlines() { }

    /** The face this theme should draw, from its category and, inside OTHER, a fixed three-way split by number. */
    public static Face faceFor(DesktopThemeSpec theme) {
        return switch (theme.category) {
            case NATURE, GLASS -> Face.ARC;
            case ARCHITECTURE, MINIMAL -> Face.SQUARE;
            case SCI_FI, CYBERPUNK -> Face.HEX;
            case TECHNICAL, PRODUCTIVITY -> Face.BAR;
            case GAMING, ANIME -> Face.COLON;
            default -> switch (Math.floorMod(theme.number, 3)) {
                case 0 -> Face.STACKED;
                case 1 -> Face.RING_ANALOG;
                default -> Face.RING_DIGITAL;
            };
        };
    }

    /** The style that draws a face. */
    public static DesktopThemeSpec.ClockStyle styleFor(Face face) {
        return switch (face) {
            case RING_DIGITAL -> DesktopThemeSpec.ClockStyle.RING_ASTRONOMICAL;
            case RING_ANALOG -> DesktopThemeSpec.ClockStyle.ANALOG_SERIF;
            case SQUARE -> DesktopThemeSpec.ClockStyle.GRID_STRICT;
            case HEX -> DesktopThemeSpec.ClockStyle.NATURAL_GEOMETRIC;
            case ARC -> DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC;
            case COLON -> DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL;
            case STACKED -> DesktopThemeSpec.ClockStyle.TYPO_PRECISE;
            case BAR -> DesktopThemeSpec.ClockStyle.TIMELINE_DUAL;
        };
    }

    /**
     * The face a style draws, read from the style itself. Kept free of JavaFX on purpose: the theme catalogue is
     * built by headless tests that have no toolkit, and loading ClockFace from here would need one.
     */
    public static Face faceOf(DesktopThemeSpec.ClockStyle style) {
        return switch (style) {
            case GRID_STRICT, GLASS_LAYERED, ARCHIVE_PLAIN, NORDIC_SIMPLE, MONO_MINIMAL -> Face.SQUARE;
            case NATURAL_GEOMETRIC, PRISM_SPLIT, SPHERE_HOLO -> Face.HEX;
            case THIN_ATMOSPHERIC, PHANTOM_THIN, SUNLIT_TYPO, PEARL_SOFT -> Face.ARC;
            case BILLBOARD_VERTICAL, VERTICAL_BAND -> Face.COLON;
            case TYPO_DELICATE, TYPO_PRECISE -> Face.STACKED;
            case TIMELINE_DUAL -> Face.BAR;
            case ANALOG_BOTANICAL, ANALOG_WOODEN, ANALOG_SERIF, ANTIQUE_SERIF, TRADITIONAL_BOLD -> Face.RING_ANALOG;
            default -> Face.RING_DIGITAL;
        };
    }

    /** The face a theme actually draws today, read back from its style. */
    public static Face faceOf(DesktopThemeSpec theme) {
        return faceOf(theme.clock);
    }

    /** The theme with the clock this theme should carry. A theme already on the right face is returned unchanged. */
    public static DesktopThemeSpec fit(DesktopThemeSpec theme) {
        Face wanted = faceFor(theme);
        if (faceOf(theme) == wanted) return theme;
        return theme.withClock(styleFor(wanted), theme.clockFormat);
    }
}
