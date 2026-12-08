package com.dsx.desktop;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.Region;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.List;

/**
 * The chrome shapes a deep theme can impose on the desktop's own windows and cards.
 *
 * <p>These cut the geometry rather than paint over it: each shape is a clip on the node, so a chamfer is a missing
 * corner, an arch is a curved top, a bracket leaves the corners open. A theme that carries one of these is not a
 * palette with a name on it.
 */
public final class ChromeShape {

    private ChromeShape() { }

    /** Which geometry a deep theme imposes. */
    public enum Style { CHAMFER, ARCH, BRACKET, STEPPED, PILL }

    /**
     * Applies a shape to every window and card in a subtree. Nodes are recognised by their style class, so a card
     * added later is shaped the same way, and the clip follows the node when it is resized.
     */
    public static int apply(Parent root, Style style) {
        if (root == null || style == null) return 0;
        List<Node> targets = new ArrayList<>();
        collect(root, targets);
        for (Node n : targets) shape(n, style);
        return targets.size();
    }

    private static void collect(Node node, List<Node> out) {
        if (node == null) return;
        if (isChrome(node)) out.add(node);
        if (node instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collect(c, out);
    }

    /** A window, a card or a strip: the things whose edge a theme is allowed to reshape. */
    private static boolean isChrome(Node node) {
        for (String c : node.getStyleClass()) {
            if (c.equals("desktop-widget") || c.equals("taskbar") || c.equals("desktop-dock")
                    || c.equals("dock") || c.equals("card") || c.equals("dsx-card")
                    || c.equals("desktop-icon") || c.equals("desktop-clock")) return true;
        }
        return false;
    }

    private static void shape(Node node, Style style) {
        if (!(node instanceof Region region)) return;
        Runnable apply = () -> {
            double w = region.getWidth();
            double h = region.getHeight();
            if (w <= 2 || h <= 2) return;
            region.setClip(clipFor(style, w, h));
        };
        apply.run();
        region.widthProperty().addListener((o, a, b) -> apply.run());
        region.heightProperty().addListener((o, a, b) -> apply.run());
    }

    /** The outline for one shape, sized to the node. */
    static javafx.scene.shape.Shape clipFor(Style style, double w, double h) {
        double cut = Math.min(w, h) * 0.22;
        switch (style) {
            case CHAMFER: {
                Polygon p = new Polygon(
                        cut, 0, w - cut, 0, w, cut, w, h - cut, w - cut, h, cut, h, 0, h - cut, 0, cut);
                return p;
            }
            case ARCH: {
                // a straight bottom, a半 circle top: the arch of a doorway
                double r = Math.min(w / 2, h * 0.34);
                Polygon p = new Polygon(0, h, 0, r, r, 0, w - r, 0, w, r, w, h);
                p.getPoints().addAll(0.0, r);
                javafx.scene.shape.SVGPath arch = new javafx.scene.shape.SVGPath();
                arch.setContent("M0 " + h + " L0 " + r + " A" + r + " " + r + " 0 0 1 " + (r * 2) + " " + r
                        + " L" + (w - r) + " " + r + " A" + r + " " + r + " 0 0 1 " + w + " " + r + " L" + w + " " + h
                        + " Z");
                return arch;
            }
            case BRACKET: {
                // corners cut away in an L, leaving four brackets rather than a closed edge
                double b = Math.min(w, h) * 0.18;
                javafx.scene.shape.SVGPath path = new javafx.scene.shape.SVGPath();
                path.setContent(
                        "M0 0 L" + (b * 1.6) + " 0 L" + (b * 1.6) + " " + b + " L" + b + " " + b + " L" + b + " "
                                + (b * 1.6) + " L0 " + (b * 1.6) + " Z "
                                + "M" + (w - b * 1.6) + " 0 L" + w + " 0 L" + w + " " + (b * 1.6) + " L"
                                + (w - b) + " " + (b * 1.6) + " L" + (w - b) + " " + b + " L" + (w - b * 1.6) + " "
                                + b + " Z "
                                + "M0 " + (h - b * 1.6) + " L" + b + " " + (h - b * 1.6) + " L" + b + " " + (h - b)
                                + " L" + (b * 1.6) + " " + (h - b) + " L" + (b * 1.6) + " " + h + " L0 " + h + " Z "
                                + "M" + (w - b * 1.6) + " " + (h - b) + " L" + (w - b) + " " + (h - b) + " L"
                                + (w - b) + " " + (h - b * 1.6) + " L" + w + " " + (h - b * 1.6) + " L" + w + " " + h
                                + " L" + (w - b * 1.6) + " " + h + " Z");
                return path;
            }
            case STEPPED: {
                double s = Math.min(w, h) * 0.16;
                Polygon p = new Polygon(
                        0, s, s, s, s, 0, w - s, 0, w - s, s, w, s,
                        w, h - s, w - s, h - s, w - s, h, s, h, s, h - s, 0, h - s);
                return p;
            }
            case PILL:
            default: {
                double r = Math.min(w, h) / 2;
                return new Rectangle(w, h) {{
                    setArcWidth(r * 2);
                    setArcHeight(r * 2);
                }};
            }
        }
    }
}
