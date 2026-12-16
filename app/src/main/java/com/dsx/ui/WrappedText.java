package com.dsx.ui;

import com.dsx.i18n.I18n;
import com.dsx.theme.SkinText;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

/**
 * A run of text that a card can hold in either reading direction.
 *
 * <p>In a mirrored (Arabic) interface a wrapped label is measured at its box's width but painted at the width of the
 * whole sentence: the skins page description was laid out 322 px wide and painted across 1563 px, over the capture
 * above it and past the card's edge, and the desktop page's explanation sat at 1712 px inside a 1280 px window. So in a
 * mirrored interface the lines are broken here before the text reaches the label, the way the Themes page has broken
 * its descriptions since the same defect was found there. Every other language gets the wrapping label it has always
 * had, so nothing about those pages changes.
 */
public final class WrappedText {

    private WrappedText() {
    }

    /**
     * The same rule for a label that is rewritten while the page runs, such as a reading that changes every second.
     * It stays a Label, because the page sets its text again; in a mirrored interface the text it is given is broken
     * first, so the label never has to paint more than its box holds.
     */
    public static void fitInto(Label label, String text, int perLine, int lines) {
        if (I18n.rtl()) {
            label.setWrapText(false);
            label.setTextAlignment(TextAlignment.RIGHT);
            label.setText(SkinText.fit(text, perLine, lines));
        } else {
            label.setWrapText(true);
            label.setText(text);
        }
    }

    /** The text as a node a card can hold: pre-broken in a mirrored interface, a wrapping label everywhere else. */
    public static Node of(String text, int perLine, int lines, String styleClass) {
        if (I18n.rtl()) {
            Text broken = new Text(SkinText.fit(text, perLine, lines));
            broken.getStyleClass().add(styleClass);
            broken.setTextAlignment(TextAlignment.RIGHT);
            return broken;
        }
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setWrapText(true);
        return label;
    }
}
