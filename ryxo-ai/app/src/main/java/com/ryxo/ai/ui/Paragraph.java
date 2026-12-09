package com.ryxo.ai.ui;

import com.ryxo.ai.core.I18n;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;

/**
 * A paragraph of interface text.
 *
 * <p>The wrapping and the alignment belong to the container and the active language, never to the translated string: a
 * translated sentence is a plain sentence, and where its lines fall is decided here. A paragraph is a {@link TextFlow},
 * because that is the node that breaks lines at the width it is given in both directions; a wrapped {@link Label}
 * measures an Arabic sentence as one unbroken line and either widens the card or ends in an ellipsis.
 */
public final class Paragraph {

    /** The colour of dimmed text, set by {@link Theme} from the skin in use. */
    private static String dim = "#9a9aa8";

    /** The colour of ordinary paragraph text, set by {@link Theme} from the skin in use. */
    private static String text = "#e6e6f0";

    /** The size the theme draws paragraph text at, and the room left at the edge so a line never has to wrap. */
    private static final double SIZE = 13;
    private static final double MARGIN = 8;

    private Paragraph() { }

    /** Called by {@link Theme} when the skin changes. */
    static void setDim(String colour) {
        if (colour != null && !colour.isEmpty()) dim = colour;
    }

    /** Called by {@link Theme} when the skin changes. */
    static void setText(String colour) {
        if (colour != null && !colour.isEmpty()) text = colour;
    }

    public static Region of(String text, String styleClass) {
        return of(text, styleClass, -1);
    }

    /**
     * @param width the width the paragraph may use, or a negative number to take the container's width
     */
    public static Region of(String text, String styleClass, double width) {
        String t = text == null ? "" : text.replace("\\n", "\n");
        boolean rtl = I18n.isRtl();
        // Arabic is broken into lines here rather than left to JavaFX: this build's toolkit repeats the tail of a
        // wrapped Arabic line and draws it past the column edge. A line that already fits is never wrapped, so the
        // defect cannot appear. Latin text keeps the toolkit's own wrapping, which is correct.
        if (rtl && width > 0 && !t.contains("\n")) return wrapped(t, styleClass, width);
        if (t.contains("\n")) {
            // An authored break is a deliberate one (a list, a signature): each line keeps its own break.
            VBox box = new VBox(3);
            for (String line : t.split("\n")) box.getChildren().add(flow(line, styleClass, width, rtl));
            return box;
        }
        return flow(t, styleClass, width, rtl);
    }

    /** One line at a time, measured with the same font the theme draws with. */
    private static Region wrapped(String text, String styleClass, double width) {
        javafx.scene.text.Font font = javafx.scene.text.Font.font(Theme.uiFont(), SIZE);
        double limit = width - MARGIN;
        java.util.List<String> lines = new java.util.ArrayList<String>();
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split(" ")) {
            String trial = line.length() == 0 ? word : line + " " + word;
            javafx.scene.text.Text probe = new javafx.scene.text.Text(trial);
            probe.setFont(font);
            if (line.length() > 0 && probe.getLayoutBounds().getWidth() > limit) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(trial);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        if (lines.size() <= 1) return flow(text.trim(), styleClass, width, true);
        VBox box = new VBox(3);
        for (String l : lines) box.getChildren().add(flow(l, styleClass, width, true));
        return box;
    }

    private static TextFlow flow(String text, String styleClass, double width, boolean rtl) {
        Text node = new Text(text);
        // A paragraph's colour comes from the skin, never from the toolkit default: an unstyled Text node is black,
        // which is invisible on a dark page.
        node.setStyle("-fx-fill:" + ("dim".equals(styleClass) ? dim : text) + ";");
        TextFlow f = new TextFlow(node);
        f.setTextAlignment(rtl ? TextAlignment.RIGHT : TextAlignment.LEFT);
        f.setLineSpacing(2);
        if (width > 0) {
            f.setMinWidth(width);
            f.setPrefWidth(width);
            f.setMaxWidth(width);
        } else {
            f.setMaxWidth(Double.MAX_VALUE);
        }
        return f;
    }
}
