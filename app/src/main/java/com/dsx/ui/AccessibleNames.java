package com.dsx.ui;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Labeled;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;

/**
 * The name a screen reader reads out for an input.
 *
 * <p>A button without a label shows the gap: the label is missing on screen and somebody notices. An input without a
 * name looks finished and says nothing, which is how a Windows run found every combo box, text field and slider in
 * the app nameless while every button was named.
 *
 * <p>The words are already on the page. Most inputs here sit under a label built beside them, and the rest carry a
 * placeholder that says what the field is for. So this attaches what is there rather than writing anything new: the
 * nearest label before the control, and failing that its own prompt text. An input with neither is left alone on
 * purpose - a name invented for a control nobody described is worse than a control with no name, because a
 * screen-reader user acts on it.
 *
 * <p>Called for every page as it is shown, and again after a language switch rebuilds the page, so the names follow
 * the interface language the same way the page's own labels do.
 */
public final class AccessibleNames {

    private static final String HOOKED = "dsx.accessibleNamesHooked";

    private AccessibleNames() {
    }

    /** Name every unnamed input under this node, and leave the ones with nothing to read alone. */
    public static void name(Node root) {
        if (root == null) return;
        if (root instanceof Control c && isInput(c) && blank(c.getAccessibleText())) {
            String label = labelBefore(root, 4);
            if (!blank(label)) c.setAccessibleText(label);
            else {
                String prompt = promptOf(c);
                if (!blank(prompt)) c.setAccessibleText(prompt);
            }
        }
        if (root instanceof javafx.scene.control.ScrollPane pane && !pane.getProperties().containsKey(HOOKED)) {
            // a scroll pane builds its content in its own skin, so the fields inside are not in the tree until it is
            // laid out. Name them the moment that happens, not before.
            pane.getProperties().put(HOOKED, Boolean.TRUE);
            pane.skinProperty().addListener((o, was, is) -> name(pane));
        }
        if (root instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) name(child);
    }

    private static boolean isInput(Control c) {
        return c instanceof ComboBox || c instanceof TextField || c instanceof Slider
                || c instanceof Spinner || c instanceof ChoiceBox || c instanceof ColorPicker;
    }

    /**
     * The nearest label that comes before this node, looking in its own row and then up to {@code levels} rows above
     * it. Four rows is what it takes to reach the label of an editable combo box from the text field inside it. A label that follows the control is not its label: in a row that reads value-then-name, the name belongs to
     * the next control, and taking it here would put one control's words on another.
     */
    private static String labelBefore(Node node, int levels) {
        Node cur = node;
        for (int up = 0; up < levels && cur != null && cur.getParent() != null; up++) {
            Parent parent = cur.getParent();
            // Only the sibling immediately before it. A row that reads label, control, label, control would otherwise
            // give the second control the first control's label - which is worse than no name at all, because a
            // screen-reader user acts on what it hears. The cost is that a control with something else in front of it
            // stays unnamed until it is named deliberately, and that is the trade this takes.
            Node before = null;
            for (Node sibling : parent.getChildrenUnmodifiable()) {
                if (sibling == cur) break;
                before = sibling;
            }
            if (before instanceof Labeled l && !blank(l.getText())) return l.getText();
            cur = parent;
        }
        return null;
    }

    private static String promptOf(Control c) {
        if (c instanceof TextField tf) return tf.getPromptText();
        if (c instanceof ComboBox<?> cb) return cb.getPromptText();
        return null;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
