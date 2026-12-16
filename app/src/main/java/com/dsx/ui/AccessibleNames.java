package com.dsx.ui;

import com.dsx.i18n.T;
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

    /**
     * Names that cannot be read off the layout, decided one at a time and set through this class so the census sees
     * them like any other: the control's id is the hook, and the string is the English source the tables translate.
     *
     * <p>The five colour fields carry the element and the word colour, because the row already says the element: a
     * field called "Clock" tells a person nothing about what it does. The other three say what they set. The threshold
     * carries no unit on purpose: it is whatever the chosen metric measures, so a name saying percent would lie on
     * every metric but one.
     */
    private static final java.util.Map<String, String> DECIDED = java.util.Map.of(
            "a11y-colour-clock", "Clock colour",
            "a11y-colour-dock", "Dock colour",
            "a11y-colour-widgets", "Widgets colour",
            "a11y-colour-media", "Media colour",
            "a11y-colour-visualizer", "Visualizer colour",
            "a11y-scope", "Entry type",
            "a11y-alert-direction", "Alert direction",
            "a11y-alert-threshold", "Alert threshold");

    /** The names this class sets by decision, for a test to assert one by one. */
    public static java.util.Map<String, String> decided() {
        return DECIDED;
    }

    private static final String HOOKED = "dsx.accessibleNamesHooked";
    private static final String EDITOR_HOOKED = "dsx.accessibleEditorHooked";

    private AccessibleNames() {
    }

    /** Name every unnamed input under this node, and leave the ones with nothing to read alone. */
    public static void name(Node root) {
        if (root == null) return;
        java.util.Set<String> taken = new java.util.HashSet<>();
        name(root, taken);
        // Second pass, for grids: pair a heading with the input in the same row and the next column, using the grid's
        // own coordinates. Counting labels against inputs is not enough - a GridPane's children are in insertion
        // order, not visual order, so mapping by position gave two controls the same name. Coordinates are the
        // layout's own answer to "which cell is this".
        java.util.Set<String> gridNames = new java.util.HashSet<>();
        collectNames(root, gridNames);
        mapGrids(root, gridNames);
        // Third pass, for the controls a card puts in a wrapper rather than beside a heading: climb, and at each level
        // ask whether exactly one unused heading sits above this control in that subtree. One candidate is a lookup;
        // two is a judgement, so it climbs instead of guessing, and stops at the top with the control unnamed.
        java.util.Set<String> spoken = new java.util.HashSet<>();
        collectNames(root, spoken);   // names already in place: a heading that named one control cannot name a second
        nearestHeading(root, spoken);
    }

    private static void nearestHeading(Node root, java.util.Set<String> used) {
        if (root instanceof Control c && isInput(c) && blank(c.getAccessibleText())) {
            String heading = headingAbove(root, used, 5);
            if (heading != null) {
                c.setAccessibleText(heading);
                nameEditor(c, heading);
            }
        }
        if (root instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) nearestHeading(child, used);
    }

    private static String headingAbove(Node node, java.util.Set<String> used, int levels) {
        Node cur = node;
        for (int up = 0; up < levels && cur != null && cur.getParent() != null; up++) {
            Parent parent = cur.getParent();
            java.util.List<String> before = new java.util.ArrayList<>();
            for (Node sibling : parent.getChildrenUnmodifiable()) {
                if (sibling == cur) break;
                collect(sibling, before, new java.util.ArrayList<>(), false);
            }
            java.util.List<String> candidates = new java.util.ArrayList<>();
            for (String text : before) {
                String usableText = usable(text);
                if (usableText != null && !used.contains(usableText)) candidates.add(usableText);
            }
            if (candidates.size() == 1) {
                used.add(candidates.get(0));
                return candidates.get(0);
            }
            if (candidates.size() > 1) return null;   // more than one heading above it: a judgement, not a lookup
            cur = parent;
        }
        return null;
    }

    private static void mapGrids(Node root, java.util.Set<String> names) {
        if (root instanceof javafx.scene.layout.GridPane grid) {
            java.util.Map<Integer, java.util.List<Node>> byRow = new java.util.TreeMap<>();
            for (Node ch : grid.getChildrenUnmodifiable()) {
                Integer row = javafx.scene.layout.GridPane.getRowIndex(ch);
                byRow.computeIfAbsent(row == null ? 0 : row, k -> new java.util.ArrayList<>()).add(ch);
            }
            // A cell may hold a wrapper with the heading and the input inside it: pair those first, because the
            // heading is in the same cell rather than in the cell beside it.
            for (Node cell : grid.getChildrenUnmodifiable()) {
                java.util.List<String> cellLabels = new java.util.ArrayList<>();
                java.util.List<Control> cellInputs = new java.util.ArrayList<>();
                collect(cell, cellLabels, cellInputs, true);
                if (cellLabels.size() == 1 && cellInputs.size() == 1 && blank(cellInputs.get(0).getAccessibleText())) {
                    String heading = usable(cellLabels.get(0));
                    if (heading != null && names.add(heading)) {
                        cellInputs.get(0).setAccessibleText(heading);
                        nameEditor(cellInputs.get(0), heading);
                    }
                }
            }
            for (java.util.List<Node> row : byRow.values()) {
                row.sort(java.util.Comparator.comparingInt(ch -> {
                    Integer col = javafx.scene.layout.GridPane.getColumnIndex(ch);
                    return col == null ? 0 : col;
                }));
                String heading = null;
                for (Node ch : row) {
                    if (ch instanceof Labeled l && !blank(l.getText())) {
                        String text = l.getText().trim();
                        heading = (text.length() > 40 || text.endsWith(".")) ? null : text;
                    } else if (ch instanceof Control c && isInput(c)) {
                        if (heading != null && blank(c.getAccessibleText()) && names.add(heading)) {
                            c.setAccessibleText(heading);
                            nameEditor(c, heading);
                        }
                        heading = null;   // one heading names one input, the next in the row
                    }
                }
            }
        }
        if (root instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) mapGrids(child, names);
    }

    /** Every accessible name already on the page, so a later pass cannot hand the same words to a second control. */
    private static void collectNames(Node node, java.util.Set<String> names) {
        if (node instanceof Control c && !blank(c.getAccessibleText())) names.add(c.getAccessibleText().trim());
        if (node instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) collectNames(child, names);
    }

    /** Labels and inputs anywhere under this node, in document order. */
    private static void collect(Node node, java.util.List<String> labels, java.util.List<Control> inputs, boolean skipSelf) {
        if (!skipSelf) {
            if (node instanceof Labeled l && !blank(l.getText())) labels.add(l.getText().trim());
            else if (node instanceof Control c && isInput(c)) inputs.add(c);
        }
        if (node instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) collect(child, labels, inputs, false);
    }

    /** A heading that can name something: not a paragraph, not a sentence. */
    private static String usable(String text) {
        if (blank(text)) return null;
        String t = text.trim();
        return (t.length() > 40 || t.endsWith(".")) ? null : t;
    }

    private static boolean isInput(Control c) {
        return c instanceof ComboBox || c instanceof TextField || c instanceof Slider
                || c instanceof Spinner || c instanceof ChoiceBox || c instanceof ColorPicker;
    }

    /** The walk: name what can be named from what is already on the page, and leave the rest alone. */
    private static void name(Node root, java.util.Set<String> taken) {
        if (root == null) return;
        if (root instanceof Control decided && decided.getId() != null && DECIDED.containsKey(decided.getId())) {
            String name = T.t(DECIDED.get(decided.getId()));
            decided.setAccessibleText(name);
            taken.add(name.trim());
            nameEditor(decided, name);
        }
        if (root instanceof Control c && isInput(c) && blank(c.getAccessibleText())) {
            String label = labelBefore(root, 4, taken);
            if (!blank(label)) c.setAccessibleText(label);
            else {
                String prompt = promptOf(c);
                // A placeholder that is a value rather than a description - a colour, a number - is not a name.
                if (!blank(prompt) && prompt.trim().matches(".*[A-Za-z\\p{L}].*")
                        && !prompt.trim().matches("#[0-9A-Fa-f]{3,8}")) c.setAccessibleText(prompt.trim());
            }
        }
        // An editable combo box or a spinner holds a text field of its own. It is one control, so the field inside
        // takes the name of the control around it: a screen reader should hear the control, not a control and an
        // orphan beside it.
        if (root instanceof Control c && !blank(c.getAccessibleText())) nameEditor(root, c.getAccessibleText());
        if (root instanceof javafx.scene.control.ScrollPane pane && !pane.getProperties().containsKey(HOOKED)) {
            // a scroll pane builds its content in its own skin, so the fields inside are not in the tree until it is
            // laid out. Name them the moment that happens, not before.
            pane.getProperties().put(HOOKED, Boolean.TRUE);
            pane.skinProperty().addListener((o, was, is) -> name(pane));
        }
        if (root instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) name(child, taken);
    }

    private static void nameEditor(Node control, String name) {
        if (!(control instanceof ComboBox<?>) && !(control instanceof Spinner)) return;
        if (!(control instanceof Parent p)) return;
        for (Node child : p.getChildrenUnmodifiable()) {
            if (child instanceof TextField tf && blank(tf.getAccessibleText())) tf.setAccessibleText(name);
        }
        // The editor is built by the control's own skin, so it may not exist yet. Name it when the skin lands, once.
        if (control instanceof Control c && !c.getProperties().containsKey(EDITOR_HOOKED)) {
            c.getProperties().put(EDITOR_HOOKED, Boolean.TRUE);
            c.skinProperty().addListener((o, was, is) -> nameEditor(control, name));
        }
    }

    /**
     * The nearest label that comes before this node, looking in its own row and then up to {@code levels} rows above
     * it. Four rows is what it takes to reach the label of an editable combo box from the text field inside it. A label that follows the control is not its label: in a row that reads value-then-name, the name belongs to
     * the next control, and taking it here would put one control's words on another.
     */
    private static String labelBefore(Node node, int levels, java.util.Set<String> taken) {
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
            if (before instanceof Labeled l && !blank(l.getText())) {
                String text = l.getText().trim();
                // A paragraph is not a label: a card's note sits in the same column as the controls and would become
                // their name, which is a sentence read out before every field.
                if (text.length() > 40 || text.endsWith(".")) return null;
                // One label names one control, on the whole page: a row that repeats a heading for two controls would
                // otherwise give both the same name, which the duplicate check catches but should never see.
                if (taken.add(text)) return text;
                return null;
            }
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
