package com.dsx.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The dock band as a click region that belongs to the dock, whatever else is on screen.
 *
 * <p>Two surfaces of ours can sit at different levels: the person may lift the widgets above ordinary windows and leave
 * the dock at desktop level, or the other way round. In that arrangement the widget surface is above the dock, so a
 * widget card dragged over the dock band would take a click that belongs to the dock. Moving the dock up would undo a
 * choice the person made, and hiding part of a card would change how it looks, so neither happens: the band is
 * registered here instead, and a widget that sees a press inside it hands the click to the dock and starts nothing.
 *
 * <p>The band is read from the live nodes when it is asked for, because the surface window moves with the display.
 */
public final class DockBand {

    /** One dock item's rectangle in screen coordinates, and the page it opens. */
    public static final class Item {
        public final String view;
        public final double x, y, width, height;

        public Item(String view, double x, double y, double width, double height) {
            this.view = view;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    private final double x, y, width, height;
    private final List<Item> items;

    public DockBand(double x, double y, double width, double height, List<Item> items) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.items = items == null ? new ArrayList<>() : items;
    }

    public boolean contains(double px, double py) {
        return px >= x && px <= x + width && py >= y && py <= y + height;
    }

    /** The page the item under this point opens, or null when the point is in the band but on no item. */
    public String viewAt(double px, double py) {
        for (Item i : items) {
            if (px >= i.x && px <= i.x + i.width && py >= i.y && py <= i.y + i.height) return i.view;
        }
        return null;
    }

    // ---------------------------------------------------------------- the installed band

    private static Supplier<DockBand> source;
    private static Consumer<String> action;

    /** Registers the dock that owns its band, with what a click on an item should do. */
    public static void install(Supplier<DockBand> band, Consumer<String> onItem) {
        source = band;
        action = onItem;
    }

    /** Forgets the band, for when the dock surface goes away. */
    public static void clear() {
        source = null;
        action = null;
    }

    private static DockBand current() {
        Supplier<DockBand> s = source;
        if (s == null) return null;
        try {
            return s.get();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Whether this point belongs to the dock band. */
    public static boolean owns(double px, double py) {
        DockBand band = current();
        return band != null && band.contains(px, py);
    }

    /**
     * Hands a click in the band to the dock. Returns true whenever the band owned the point, including the gaps between
     * items: the band is the dock's, so nothing underneath it gets that click either way.
     */
    public static boolean clickAt(double px, double py) {
        DockBand band = current();
        if (band == null || !band.contains(px, py)) return false;
        String view = band.viewAt(px, py);
        Consumer<String> a = action;
        if (view != null && a != null) a.accept(view);
        return true;
    }
}
