package com.dsx.desktop;

/**
 * The two axes the dwarf theme carries inside itself: how the dwarfs are made, and the place they are in.
 *
 * <p>These are the publisher's own request of 2026-12-08: the dwarfs' look and their environment are chosen inside
 * the theme's options, not by picking another theme. Four appearances by four environments gives sixteen combinations,
 * and the pair is remembered per theme rather than globally, so another theme is never affected by it.
 */
public final class DwarfOptions {

    /** How the dwarfs are made. Index order is the order the picker shows. */
    public static final String[] APPEARANCES = {"Carved stone", "Forged iron", "Painted wood", "Cut crystal"};
    /** Where they are. */
    public static final String[] ENVIRONMENTS = {"Cavern hall", "Mountain forge", "Night market", "Snowfield"};

    private static int appearance = -1;
    private static int environment = -1;

    private DwarfOptions() { }

    public static int appearance() { return appearance < 0 ? 0 : appearance; }

    public static int environment() { return environment < 0 ? 0 : environment; }

    public static void set(int newAppearance, int newEnvironment) {
        appearance = Math.max(0, Math.min(APPEARANCES.length - 1, newAppearance));
        environment = Math.max(0, Math.min(ENVIRONMENTS.length - 1, newEnvironment));
    }

    public static String appearanceName() { return APPEARANCES[appearance()]; }

    public static String environmentName() { return ENVIRONMENTS[environment()]; }
}
