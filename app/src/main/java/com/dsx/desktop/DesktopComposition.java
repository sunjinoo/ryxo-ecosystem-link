package com.dsx.desktop;

import javafx.scene.Node;
import javafx.scene.layout.Pane;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the things on a desktop sit, when the theme is drawn as a composition rather than as a grid of cards.
 *
 * <p>A layout container distributes space and stretches what it holds, which is why a shaped element came back as a
 * rectangle the first two times this was tried: the shape had a size of its own and the container overruled it. A
 * composition does the opposite. Every element keeps the size it asks for, and this pane decides only where its corner
 * goes, as a fraction of the surface, so the arrangement follows the window and the elements never follow the window's
 * width.
 *
 * <p>The fractions are what makes a theme read as one thing instead of a set of equal boxes: one element is the hero,
 * the rest are small and quiet, and where the hero sits is the composition's whole character.
 */
public final class DesktopComposition extends Pane {

    /** Which corner of an element a fraction refers to. */
    public enum Anchor { TOP_LEFT, TOP_CENTRE, CENTRE, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    /** One element, where its anchor goes, and how it is anchored. */
    private record Slot(Node node, double x, double y, Anchor anchor) {
    }

    private final List<Slot> slots = new ArrayList<>();
    private final String name;

    public DesktopComposition(String name) {
        this.name = name;
        getStyleClass().add("desktop-composition");
        setMinSize(0, 0);
    }

    public String compositionName() {
        return name;
    }

    /** Puts an element so that its anchor lands at a fraction of the surface. */
    public DesktopComposition place(Node node, double x, double y, Anchor anchor) {
        if (node == null) return this;
        slots.add(new Slot(node, x, y, anchor));
        getChildren().add(node);
        return this;
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth(), h = getHeight();
        for (Slot s : slots) {
            Node n = s.node();
            if (n == null || !n.isVisible()) continue;
            double nw = n.prefWidth(-1) > 0 ? n.prefWidth(-1) : n.getBoundsInLocal().getWidth();
            double nh = n.prefHeight(-1) > 0 ? n.prefHeight(-1) : n.getBoundsInLocal().getHeight();
            if (n instanceof javafx.scene.layout.Region r) {
                nw = r.prefWidth(-1);
                nh = r.prefHeight(-1);
            }
            // what the element draws can be wider than what it asks for, and the clamp has to use the larger of the two
            nw = Math.max(nw, n.getLayoutBounds().getWidth());
            nh = Math.max(nh, n.getLayoutBounds().getHeight());
            n.resize(nw, nh);
            double x = s.x() * w, y = s.y() * h;
            switch (s.anchor()) {
                case TOP_LEFT -> { }
                case TOP_CENTRE -> x -= nw / 2;
                case CENTRE -> { x -= nw / 2; y -= nh / 2; }
                case TOP_RIGHT -> x -= nw;
                case BOTTOM_LEFT -> y -= nh;
                case BOTTOM_RIGHT -> { x -= nw; y -= nh; }
            }
            // Nothing leaves the surface: an element that would be clipped is pulled back inside it, because a shape
            // half outside the window reads as a mistake, not as an arrangement.
            x = Math.max(6, Math.min(x, w - nw - 6));
            y = Math.max(6, Math.min(y, h - nh - 6));
            n.relocate(Math.round(x), Math.round(y));
        }
    }

    /**
     * The composition a theme is drawn in. Six arrangements, assigned from the theme's number and category so two themes
     * of one category are not the same picture.
     */
    public static String forTheme(int number, int category) {
        String[] names = {"hero-left", "hero-centre", "corner-cluster", "arc", "hud-rows", "bare-type"};
        return names[Math.floorMod(number * 5 + category * 3, names.length)];
    }
}
