package com.dsx.ui;

import java.util.List;

/**
 * One arrangement of the window.
 *
 * A layout is arrangement and nothing else: where the navigation sits, what the title bar carries, and what is on
 * screen beside the open page. It carries no colour, no font and no corner radius - those belong to the skin and to
 * the treatment, and they paint on top of whichever layout is chosen. Every page keeps working under every layout,
 * because the layout moves the page's own node; it never rebuilds a page.
 *
 * The first entry is the arrangement this build already shipped, so a person who never opens the Layout menu sees
 * exactly what they saw before, including the skins that ask for their navigation along an edge of their own.
 */
public record Layout(String id, String name, Nav nav, boolean icons, Chrome chrome, Panes panes,
                     String second, boolean narrow) {

    /** Where the navigation sits. SKIN keeps the shipped rule: the current skin or theme decides. */
    public enum Nav { SKIN, LEFT, RIGHT, TOP, BOTTOM, HIDDEN }

    /** What the title bar carries. FULL is the shipped bar; COMPACT keeps the title and the menus; NONE hides it. */
    public enum Chrome { FULL, COMPACT, NONE }

    /** What sits beside the open page. */
    public enum Panes { SINGLE, SIDE_SECOND, SIDE_SECOND_LEFT, SPLIT_SECOND, SHELF_SECOND, GRID_FOUR,
                        INSPECTOR_RIGHT, INSPECTOR_LEFT }

    /**
     * The pages a second pane may show, in the order it falls back when the open page is already one of them. A pane
     * never shows the page that is already open: the same node cannot be in two places, and two copies of one page
     * would be a trick rather than a layout.
     */
    public static final List<String> SECOND_PAGES = List.of("dashboard", "themes", "skins", "settings", "system", "files");

    public static final List<Layout> ALL = List.of(
            new Layout("rail-left", "Rail Left", Nav.SKIN, false, Chrome.FULL, Panes.SINGLE, null, false),
            new Layout("rail-right", "Rail Right", Nav.RIGHT, false, Chrome.FULL, Panes.SINGLE, null, false),
            new Layout("bar-top", "Bar Top", Nav.TOP, false, Chrome.FULL, Panes.SINGLE, null, false),
            new Layout("bar-bottom", "Bar Bottom", Nav.BOTTOM, false, Chrome.FULL, Panes.SINGLE, null, false),
            new Layout("icon-rail", "Icon Rail", Nav.LEFT, true, Chrome.FULL, Panes.SINGLE, null, false),
            new Layout("icon-rail-right", "Icon Rail Right", Nav.RIGHT, true, Chrome.FULL, Panes.SINGLE, null, false),
            new Layout("drawer", "Drawer", Nav.HIDDEN, false, Chrome.FULL, Panes.SINGLE, null, false),
            new Layout("floating-bar", "Floating Bar", Nav.TOP, false, Chrome.COMPACT, Panes.SINGLE, null, false),
            new Layout("workbench", "Workbench", Nav.LEFT, false, Chrome.FULL, Panes.INSPECTOR_RIGHT, null, false),
            new Layout("workbench-mirror", "Workbench Mirrored", Nav.RIGHT, false, Chrome.FULL, Panes.INSPECTOR_LEFT, null, false),
            new Layout("split-dashboard", "Split Dashboard", Nav.LEFT, false, Chrome.FULL, Panes.SIDE_SECOND, "dashboard", false),
            new Layout("split-assistant", "Split Assistant", Nav.RIGHT, false, Chrome.FULL, Panes.SIDE_SECOND_LEFT, "assistant", false),
            new Layout("quad", "Quad", Nav.TOP, false, Chrome.FULL, Panes.GRID_FOUR, null, false),
            new Layout("shelf", "Shelf", Nav.LEFT, false, Chrome.FULL, Panes.SHELF_SECOND, "dashboard", false),
            new Layout("centered", "Centered", Nav.LEFT, false, Chrome.FULL, Panes.SINGLE, null, true),
            new Layout("full-bleed", "Full Bleed", Nav.LEFT, true, Chrome.NONE, Panes.SINGLE, null, false),
            new Layout("magazine", "Magazine", Nav.TOP, false, Chrome.FULL, Panes.SIDE_SECOND, "themes", false),
            new Layout("focus", "Focus", Nav.HIDDEN, false, Chrome.NONE, Panes.SINGLE, null, false),
            new Layout("console", "Console", Nav.BOTTOM, false, Chrome.COMPACT, Panes.SPLIT_SECOND, "system", false),
            new Layout("split-vertical", "Split Vertical", Nav.LEFT, false, Chrome.FULL, Panes.SPLIT_SECOND, "themes", false));

    /** The layout this build shipped with, and the one a person gets when they have never chosen. */
    public static Layout standard() { return ALL.get(0); }

    /** A layout by id, or the standard one when the id is unknown - a saved id from another build must not empty the window. */
    public static Layout byId(String id) {
        for (Layout l : ALL) if (l.id.equals(id)) return l;
        return standard();
    }

    /**
     * Which page the second pane shows while {@code active} is open. The layout's own page when it is free, otherwise
     * the first page from the list that is not the open one. Null means the pane shows nothing.
     */
    public String secondFor(String active) {
        if (panes == Panes.SINGLE || panes == Panes.GRID_FOUR
                || panes == Panes.INSPECTOR_RIGHT || panes == Panes.INSPECTOR_LEFT) return null;
        if (second != null && !second.equals(active)) return second;
        for (String p : SECOND_PAGES) if (!p.equals(active)) return p;
        return null;
    }
}
