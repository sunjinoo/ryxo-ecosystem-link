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

    /** The least space left between two elements that would otherwise touch. */
    private static final double GAP = 14;

    private final List<Slot> slots = new ArrayList<>();
    /** Regions of the surface a theme's own artwork owns, as fractions. Nothing is placed inside one. */
    private final List<double[]> reserved = new ArrayList<>();
    /** The dock's footprint in pixels, and the edge it takes, read at layout time because it is sized by the frame. */
    private java.util.function.DoubleSupplier dockSize = () -> 0;
    private String dockEdge = "bottom";
    private final String name;

    public DesktopComposition(String name) {
        this.name = name;
        getStyleClass().add("desktop-composition");
        setMinSize(0, 0);
    }

    public String compositionName() {
        return name;
    }

    /** Where the first element placed - the hero - sits across the surface, as a fraction. */
    public double heroX() {
        return slots.isEmpty() ? 0.5 : slots.get(0).x();
    }

    /** Puts an element so that its anchor lands at a fraction of the surface. */
    public DesktopComposition place(Node node, double x, double y, Anchor anchor) {
        if (node == null) return this;
        slots.add(new Slot(node, x, y, anchor));
        getChildren().add(node);
        return this;
    }

    /**
     * Declares a region of the surface that the theme's own artwork owns, as fractions of the window.
     *
     * <p>The composition does not place a reading inside one. A skyline owns the ground it is drawn on and a black hole
     * owns the middle of the frame; a dial over either reads as a mistake, so the region is treated exactly like
     * another element already standing there - an occupied box the next one has to clear.
     */
    public DesktopComposition reserve(double x0, double y0, double x1, double y1) {
        if (x1 > x0 && y1 > y0) reserved.add(new double[] {x0, y0, x1, y1});
        return this;
    }

    /**
     * The dock's footprint, as pixels read at layout time and the edge it sits on.
     *
     * <p>The dock is part of the surface the composition may not use, the same as the frame edges: an element that
     * reaches under it is hidden by it on one theme and clear on another, which is how theme 286 lost a reading.
     */
    public DesktopComposition dockFootprint(java.util.function.DoubleSupplier size, String edge) {
        this.dockSize = size == null ? () -> 0 : size;
        this.dockEdge = edge == null ? "bottom" : edge;
        return this;
    }

    private Runnable afterLayout;
    private boolean settling;

    /**
     * Runs once the children have been laid out, on every pass.
     *
     * <p>This is the post-layout signal a reading's ink and ground are decided on: by the time it runs the element
     * boxes are the boxes the words are drawn in. It is guarded so a decision that repaints a reading cannot ask for
     * another layout and come back here for ever.
     */
    public DesktopComposition afterLayout(Runnable hook) {
        this.afterLayout = hook;
        return this;
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth(), h = getHeight();
        List<Node> nodes = new ArrayList<>();
        List<double[]> boxes = new ArrayList<>();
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
            // A card's children can draw past the box the card asks for - an Arabic theme sets type large enough that a
            // row list runs out of its own bottom edge. The box is measured from what is actually drawn, not from what
            // the card claims, or the last row lands under the dock.
            n.applyCss();
            nh = Math.max(nh, drawnHeight(n));
            nw = Math.max(nw, drawnWidth(n));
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
            // half outside the window reads as a mistake, not as an arrangement. The dock is part of that edge.
            double dock = Math.max(0, dockSize.getAsDouble());
            double leftEdge = 6 + ("left".equals(dockEdge) ? dock : 0);
            double rightEdge = 6 + ("right".equals(dockEdge) ? dock : 0);
            double topEdge = 6 + ("top".equals(dockEdge) ? dock : 0);
            double bottomEdge = 6 + ("bottom".equals(dockEdge) ? dock : 0);
            x = Math.max(leftEdge, Math.min(x, w - nw - rightEdge));
            y = Math.max(topEdge, Math.min(y, h - nh - bottomEdge));
            double[] box = new double[] { x, y, nw, nh };
            // The hero is the one thing every reading keeps clear of, the same as the artwork: a reading laid over the
            // clock is the one overlap that never reads as an arrangement.
            if (!boxes.isEmpty()) {
                box = clearOf(box, boxes.get(0), leftEdge, rightEdge, topEdge, bottomEdge, w, h);
            }
            // The theme's artwork is occupied surface: a reading that lands on it is moved to the nearest side of it
            // that has room, which for a skyline means up and for a horizon means whichever side is closer.
            for (double[] a : reserved) {
                double[] r = new double[] { a[0] * w, a[1] * h, (a[2] - a[0]) * w, (a[3] - a[1]) * h };
                box = clearOf(box, r, leftEdge, rightEdge, topEdge, bottomEdge, w, h);
            }
            nodes.add(n);
            boxes.add(box);
        }
        // Two elements never sit on top of each other. A slot is a fraction of the surface, so two slots that look far
        // apart on paper can still meet once the elements take their real sizes - the media strip landed across the
        // memory ring that way. The lower element gives way, by exactly what it overlaps plus the gap, and the whole
        // column keeps its order.
        Integer[] sorted = new Integer[boxes.size()];
        for (int i = 0; i < sorted.length; i++) sorted[i] = i;
        java.util.Arrays.sort(sorted, (a, b) -> Double.compare(boxes.get(a)[1], boxes.get(b)[1]));
        for (int ii = 0; ii < sorted.length; ii++) {
            int i = sorted[ii];
            double[] bi = boxes.get(i);
            for (int jj = 0; jj < ii; jj++) {
                double[] bj = boxes.get(sorted[jj]);
                boolean apartX = bi[0] + bi[2] + GAP <= bj[0] || bj[0] + bj[2] + GAP <= bi[0];
                if (apartX) continue;
                boolean apartY = bi[1] + bi[3] + GAP <= bj[1] || bj[1] + bj[3] + GAP <= bi[1];
                if (apartY) continue;
                // overlapping: this one moves down until it clears the one already placed
                double want = bj[1] + bj[3] + GAP;
                bi[1] = Math.max(bi[1], want);
                bi[1] = Math.max(6, Math.min(bi[1], h - bi[3] - 6));
            }
        }
        // A column that does not fit must not stack. When the pushed-down boxes run past the floor they all clamp to
        // the same place and land on each other, which is what theme 16 did with six readings down its right edge: the
        // column is spread evenly over the height instead, so every element keeps its own space.
        double floorY = h - 6 - ("bottom".equals(dockEdge) ? Math.max(0, dockSize.getAsDouble()) : 0);
        double topY = 6 + ("top".equals(dockEdge) ? Math.max(0, dockSize.getAsDouble()) : 0);
        boolean overflow = false;
        for (double[] b : boxes) if (b[1] + b[3] > floorY + 0.5) overflow = true;
        if (overflow && boxes.size() > 1) {
            // A column that does not fit must not stack - but spreading every box evenly over the height, whatever
            // column it is in, is not a fix either: it put the date's card back under the panel of the element below it
            // and the two were drawn on top of each other. Each column is stacked in its own order, its own heights
            // kept, and only the column that runs past the floor is lifted back up by what it overflows.
            Integer[] byY = new Integer[boxes.size()];
            for (int i = 0; i < byY.length; i++) byY[i] = i;
            java.util.Arrays.sort(byY, (a, b) -> Double.compare(boxes.get(a)[1], boxes.get(b)[1]));
            java.util.List<java.util.List<Integer>> columns = new java.util.ArrayList<>();
            for (int idx : byY) {
                double[] b = boxes.get(idx);
                java.util.List<Integer> into = null;
                for (java.util.List<Integer> col : columns) {
                    double[] first = boxes.get(col.get(0));
                    boolean apartX = b[0] + b[2] + GAP <= first[0] || first[0] + first[2] + GAP <= b[0];
                    if (!apartX) { into = col; break; }
                }
                if (into == null) { into = new java.util.ArrayList<>(); columns.add(into); }
                into.add(idx);
            }
            for (java.util.List<Integer> col : columns) {
                col.sort((a, b) -> Double.compare(boxes.get(a)[1], boxes.get(b)[1]));
                double cursor = topY;
                for (int idx : col) {
                    double[] b = boxes.get(idx);
                    b[1] = Math.max(b[1], cursor);
                    cursor = b[1] + b[3] + GAP;
                }
                double last = boxes.get(col.get(col.size() - 1))[1] + boxes.get(col.get(col.size() - 1))[3];
                double over = last - floorY;
                if (over > 0) {
                    double lift = Math.min(over, Math.max(0, boxes.get(col.get(0))[1] - topY));
                    for (int idx : col) boxes.get(idx)[1] -= lift;
                }
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            double[] b = boxes.get(i);
            nodes.get(i).relocate(Math.round(b[0]), Math.round(b[1]));
        }
        if (afterLayout != null && !settling) {
            settling = true;
            try { afterLayout.run(); } finally { settling = false; }
        }
    }

    /** How far down an element actually draws, counting children that run past their parent's own box. */
    private static double drawnHeight(Node n) {
        if (!(n instanceof javafx.scene.Parent p)) return 0;
        double low = 0;
        for (Node c : p.getChildrenUnmodifiable()) {
            javafx.geometry.Bounds b = c.getBoundsInParent();
            if (b != null) low = Math.max(low, b.getMaxY());
            low = Math.max(low, drawnHeight(c) + (b == null ? 0 : b.getMinY()));
        }
        return low;
    }

    /** How far across an element actually draws, counting children that run past their parent's own box. */
    private static double drawnWidth(Node n) {
        if (!(n instanceof javafx.scene.Parent p)) return 0;
        double wide = 0;
        for (Node c : p.getChildrenUnmodifiable()) {
            javafx.geometry.Bounds b = c.getBoundsInParent();
            if (b != null) wide = Math.max(wide, b.getMaxX());
        }
        return wide;
    }

    /** Moves a box the shortest way that takes it off an occupied region, keeping it on the surface. */
    private static double[] clearOf(double[] b, double[] r, double leftEdge, double rightEdge,
                                    double topEdge, double bottomEdge, double w, double h) {
        boolean apartX = b[0] + b[2] + GAP <= r[0] || r[0] + r[2] + GAP <= b[0];
        boolean apartY = b[1] + b[3] + GAP <= r[1] || r[1] + r[3] + GAP <= b[1];
        if (apartX || apartY) return b;
        double up = b[1] + b[3] + GAP - r[1];                       // distance to put the box above the region
        double down = r[1] + r[3] + GAP - b[1];                     // distance to put it below
        double left = b[0] + b[2] + GAP - r[0];
        double right = r[0] + r[2] + GAP - b[0];
        double[] best = null;
        double bestCost = Double.MAX_VALUE;
        double[][] moves = {
                {0, -up}, {0, down}, {-left, 0}, {right, 0},
        };
        for (double[] m : moves) {
            double nx = Math.max(leftEdge, Math.min(b[0] + m[0], w - b[2] - rightEdge));
            double ny = Math.max(topEdge, Math.min(b[1] + m[1], h - b[3] - bottomEdge));
            double cost = Math.abs(nx - b[0]) + Math.abs(ny - b[1]);
            boolean moved = cost > 0.5;
            boolean clearX = nx + b[2] + GAP <= r[0] || r[0] + r[2] + GAP <= nx;
            boolean clearY = ny + b[3] + GAP <= r[1] || r[1] + r[3] + GAP <= ny;
            if (moved && (clearX || clearY) && cost < bestCost) {
                bestCost = cost;
                best = new double[] { nx, ny, b[2], b[3] };
            }
        }
        return best == null ? b : best;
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
