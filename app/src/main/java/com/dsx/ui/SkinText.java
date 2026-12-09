package com.dsx.ui;

import com.dsx.appskin.AppSkin;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;

/**
 * Paints the skin's accent and dim text onto the nodes that carry it.
 *
 * The stylesheet asks for these colours already, but a property set on a node at build time loses to the sheet
 * on the next pulse and the sheet's generic label rule outranks the skin's specific ones, so the interface paints
 * these two colours from the same palette the sheet uses. One palette, two delivery routes, never two colours.
 */
public final class SkinText {

    public static void paint(Node root, AppSkin skin, boolean darkMode) {
        if (root == null || skin == null) return;
        paint(root, skin.palette(darkMode));
    }

    private static void paint(Node n, AppSkin.Palette p) {
        if (n instanceof Labeled l) {
            var c = l.getStyleClass();
            if (c.contains("metric-value") || c.contains("eyebrow") || c.contains("nav-icon")) {
                l.setStyle("-fx-text-fill: " + p.accent + ";");
            } else if (c.contains("metric-note") || c.contains("section-sub") || c.contains("card-subtitle")
                    || c.contains("card-desc") || c.contains("nav-section") || c.contains("brand-sub")) {
                l.setStyle("-fx-text-fill: " + p.textDim + ";");
            }
        }
        if (n instanceof Parent par) {
            for (Node ch : par.getChildrenUnmodifiable()) paint(ch, p);
        }
    }

    private SkinText() { }
}
