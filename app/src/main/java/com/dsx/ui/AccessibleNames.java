package com.dsx.ui;

import com.dsx.i18n.T;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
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
 * <p>Two things carry a name on Windows, and they are not the same thing. The accessible text set here is what a
 * Linux screen reader reads, and what Windows reads for a button, a check box or a slider. For a text field, a text
 * area and a combo box the Windows bridge ignores the accessible text outright: it reads the name off the label node
 * that control points at, and if there is no such node the control is announced as an edit box or a combo box with
 * nothing to say. That is why the same code measured 0 unnamed on Linux and every combo box, text field and slider
 * unnamed on Windows (build 119, the Windows census). So a label that names a control is also told which control it
 * names, and a control whose name came from anywhere else gets a label node of its own to point at. Neither shows
 * anything on screen: one sets a property on a label that was already there, the other is a label that is never put
 * in a scene.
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
    private static final java.util.Map<String, String> DECIDED = java.util.Map.ofEntries(
            java.util.Map.entry("a11y-colour-clock", "Clock colour"),
            java.util.Map.entry("a11y-colour-dock", "Dock colour"),
            java.util.Map.entry("a11y-colour-widgets", "Widgets colour"),
            java.util.Map.entry("a11y-colour-media", "Media colour"),
            java.util.Map.entry("a11y-colour-visualizer", "Visualizer colour"),
            java.util.Map.entry("a11y-scope", "Entry type"),
            java.util.Map.entry("a11y-alert-direction", "Alert direction"),
            java.util.Map.entry("a11y-alert-threshold", "Alert threshold"),
            // Two fields whose only words on screen are a placeholder sentence: a screen reader read the example
            // path out as if it were the name of the field, and "Your name for it" as if it were a question.
            java.util.Map.entry("a11y-game-path", "Game executable path"),
            java.util.Map.entry("a11y-theme-name", "Theme name"),
            // The widget picker sits under a card heading that is a sentence in Arabic, so no caption rule can name
            // it there. It is named by decision instead, in every language, from the same table as the others.
            java.util.Map.entry("a11y-add-widget", "Widget to add"));

    /** The names this class sets by decision, for a test to assert one by one. */
    public static java.util.Map<String, String> decided() {
        return DECIDED;
    }

    private static final String HOOKED = "dsx.accessibleNamesHooked";
    private static final String EDITOR_HOOKED = "dsx.accessibleEditorHooked";
    /** The label node a control points at for the Windows bridge, when no label on the page could be its own. */
    private static final String WINDOWS_LABEL = "dsx.accessibleWindowsLabel";
    /** The name this class set last time, so a second pass can replace it instead of leaving it in the old language. */
    private static final String OURS = "dsx.accessibleNameSet";
    /** Marks a label this class made, as opposed to one the page already had. */
    private static final String MADE = "dsx.accessibleMadeLabel";

    private AccessibleNames() {
    }

    /** Name every unnamed input under this node, and leave the ones with nothing to read alone. */
    public static void name(Node root) {
        if (root == null) return;
        // A page that relabels instead of rebuilding keeps its nodes, and a name set on a node last time is a name in
        // the language of last time: measured on 122, fourteen controls in Arabic still announced their English
        // caption. So the names this class set are cleared first and derived again - a name the page set itself is
        // not touched, because it never carried this mark.
        forget(root);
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
        // Last, the Windows half: a text field, a text area and a combo box are named by a label node and by nothing
        // else there, so every one of them has to point at one.
        attachWindowsLabels(root);
    }

    /** Drop the names this class set on a previous pass, so the pass below derives them in the current language. */
    private static void forget(Node root) {
        if (root instanceof Control c && isInput(c)) {
            Object mine = c.getProperties().get(OURS);
            if (mine != null && mine.equals(c.getAccessibleText())) {
                c.setAccessibleText(null);
                c.getProperties().remove(OURS);
            }
        }
        if (root instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) forget(child);
    }

    private static void named(Control c, String name) {
        c.setAccessibleText(name);
        c.getProperties().put(OURS, name);
    }

    private static void nearestHeading(Node root, java.util.Set<String> used) {
        if (root instanceof Control c && isInput(c) && blank(c.getAccessibleText())) {
            Labeled heading = headingAbove(root, used, 5);
            if (heading != null) {
                named(c, heading.getText().trim());
                wire(heading, c);
                nameEditor(c, c.getAccessibleText());
            }
        }
        if (root instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) nearestHeading(child, used);
    }

    private static Labeled headingAbove(Node node, java.util.Set<String> used, int levels) {
        Node cur = node;
        for (int up = 0; up < levels && cur != null && cur.getParent() != null; up++) {
            Parent parent = cur.getParent();
            java.util.List<Labeled> before = new java.util.ArrayList<>();
            for (Node sibling : parent.getChildrenUnmodifiable()) {
                if (sibling == cur) break;
                collect(sibling, before, new java.util.ArrayList<>(), false);
            }
            java.util.List<Labeled> candidates = new java.util.ArrayList<>();
            for (Labeled label : before) {
                String usableText = usable(label);
                if (usableText != null && !used.contains(usableText)) candidates.add(label);
            }
            if (candidates.size() == 1) {
                Labeled only = candidates.get(0);
                used.add(only.getText().trim());
                return only;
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
                java.util.List<Labeled> cellLabels = new java.util.ArrayList<>();
                java.util.List<Control> cellInputs = new java.util.ArrayList<>();
                collect(cell, cellLabels, cellInputs, true);
                if (cellLabels.size() == 1 && cellInputs.size() == 1 && blank(cellInputs.get(0).getAccessibleText())) {
                    Labeled heading = cellLabels.get(0);
                    if (usable(heading) != null && names.add(heading.getText().trim())) {
                        named(cellInputs.get(0), heading.getText().trim());
                        wire(heading, cellInputs.get(0));
                        nameEditor(cellInputs.get(0), heading.getText().trim());
                    }
                }
            }
            // A caption above rather than beside: on the Mod Forge form the heading sits in the cell above the
            // field, in the same column, so the row pass below cannot see it and insertion order points at the wrong
            // neighbour. Pair a caption with the first input under it in its own column - but only when the caption's
            // row holds no input to its right, which is what tells a caption above apart from a label beside.
            java.util.Map<Integer, java.util.Map<Integer, Node>> cell = new java.util.TreeMap<>();
            for (Node ch : grid.getChildrenUnmodifiable()) {
                Integer c = javafx.scene.layout.GridPane.getColumnIndex(ch);
                Integer r = javafx.scene.layout.GridPane.getRowIndex(ch);
                cell.computeIfAbsent(c == null ? 0 : c, k -> new java.util.TreeMap<>())
                        .put(r == null ? 0 : r, ch);
            }
            for (var column : cell.entrySet()) {
                for (var entry : column.getValue().entrySet()) {
                    java.util.List<Labeled> labels = new java.util.ArrayList<>();
                    java.util.List<Control> inputs = new java.util.ArrayList<>();
                    collect(entry.getValue(), labels, inputs, false);
                    if (!inputs.isEmpty() || labels.size() != 1 || usable(labels.get(0)) == null) continue;
                    boolean besideSomething = false;
                    for (var right : cell.entrySet()) {
                        if (right.getKey() <= column.getKey()) continue;
                        Node sibling = right.getValue().get(entry.getKey());
                        if (sibling == null) continue;
                        java.util.List<Control> rightInputs = new java.util.ArrayList<>();
                        collect(sibling, new java.util.ArrayList<>(), rightInputs, false);
                        if (!rightInputs.isEmpty()) { besideSomething = true; break; }
                    }
                    if (besideSomething) continue;
                    Labeled caption = labels.get(0);
                    for (var below : column.getValue().entrySet()) {
                        if (below.getKey() <= entry.getKey()) continue;
                        java.util.List<Control> belowInputs = new java.util.ArrayList<>();
                        collect(below.getValue(), new java.util.ArrayList<>(), belowInputs, false);
                        if (belowInputs.size() != 1 || !blank(belowInputs.get(0).getAccessibleText())) break;
                        if (names.add(caption.getText().trim())) {
                            named(belowInputs.get(0), caption.getText().trim());
                            wire(caption, belowInputs.get(0));
                            nameEditor(belowInputs.get(0), caption.getText().trim());
                        }
                        break;
                    }
                }
            }
            for (java.util.List<Node> row : byRow.values()) {
                row.sort(java.util.Comparator.comparingInt(ch -> {
                    Integer col = javafx.scene.layout.GridPane.getColumnIndex(ch);
                    return col == null ? 0 : col;
                }));
                Labeled heading = null;
                for (Node ch : row) {
                    if (ch instanceof Labeled l && !blank(l.getText())) {
                        String text = l.getText().trim();
                        heading = (text.length() > 40 || text.endsWith(".")) ? null : l;
                    } else if (ch instanceof Control c && isInput(c)) {
                        if (heading != null && blank(c.getAccessibleText()) && names.add(heading.getText().trim())) {
                            named(c, heading.getText().trim());
                            wire(heading, c);
                            nameEditor(c, heading.getText().trim());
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
    private static void collect(Node node, java.util.List<Labeled> labels, java.util.List<Control> inputs, boolean skipSelf) {
        if (!skipSelf) {
            if (node instanceof Labeled l && !blank(l.getText())) labels.add(l);
            else if (node instanceof Control c && isInput(c)) inputs.add(c);
        }
        if (node instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) collect(child, labels, inputs, false);
    }

    /**
     * A heading that can name something: not a paragraph, not a sentence.
     *
     * <p>The length test alone was a rule written in English. "ADD A WIDGET" is a caption and its Arabic translation
     * is a whole sentence's worth of characters, so the same heading was usable in one language and too long in the
     * other and the widget picker lost its name in Arabic - measured on 122. The style class says what a label is for,
     * in every language, so it is asked first: a note or a subtitle is never a name, and an eyebrow, a card title or a
     * section title always is. The length test stays as the fallback for a label with no class of its own.
     */
    private static String usable(Labeled label) {
        if (label == null || blank(label.getText())) return null;
        String t = label.getText().trim();
        var classes = label.getStyleClass();
        if (classes.contains("metric-note") || classes.contains("card-desc") || classes.contains("section-sub")
                || classes.contains("card-subtitle")) return null;
        if (classes.contains("eyebrow") || classes.contains("card-title") || classes.contains("section-title")
                || classes.contains("metric-small")) return t;
        return (t.length() > 40 || t.endsWith(".")) ? null : t;
    }

    /**
     * The controls that carry a value a person types or picks.
     *
     * <p>A text area is one of them and was missing here, which is why the one on the Mod Forge page was the last
     * unnamed control in the whole application: not named, because this never looked at it, and not counted, because
     * the census asks this same question. Windows would not have named it either way - a text area is one of the three
     * roles whose name the bridge takes from a label node and from nothing else.
     */
    private static boolean isInput(Control c) {
        return c instanceof ComboBox || c instanceof TextField || c instanceof TextArea || c instanceof Slider
                || c instanceof Spinner || c instanceof ChoiceBox || c instanceof ColorPicker;
    }

    /** The walk: name what can be named from what is already on the page, and leave the rest alone. */
    private static void name(Node root, java.util.Set<String> taken) {
        if (root == null) return;
        if (root instanceof Control decided && decided.getId() != null && DECIDED.containsKey(decided.getId())) {
            String name = T.t(DECIDED.get(decided.getId()));
            named(decided, name);
            taken.add(name.trim());
            nameEditor(decided, name);
        }
        if (root instanceof Control c && isInput(c) && blank(c.getAccessibleText())
                && !(root.getParent() instanceof javafx.scene.layout.GridPane)) {
            // A grid's children are in insertion order, not visual order: the label immediately before a field in that
            // list can belong to the field beside it or above it, and on the Mod Forge form it named the template
            // picker "DESCRIPTION" while the description box got nothing. Grids are named from their coordinates, in
            // mapGrids, so nothing is read off the order here.
            Labeled label = labelBefore(root, 4, taken);
            if (label != null) {
                named(c, label.getText().trim());
                wire(label, c);
            } else {
                String prompt = promptOf(c);
                // A placeholder that is a value rather than a description - a colour, a number - is not a name.
                if (!blank(prompt) && prompt.trim().matches(".*[A-Za-z\\p{L}].*")
                        && !prompt.trim().matches("#[0-9A-Fa-f]{3,8}")) named(c, prompt.trim());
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
            if (child instanceof TextField tf && blank(tf.getAccessibleText())) {
                tf.setAccessibleText(name);
                // the editor is a control of its own in the accessibility tree, and on Windows a text field is named
                // by a label node, so it needs one like any other
                attachLabel(tf);
            }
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
    private static Labeled labelBefore(Node node, int levels, java.util.Set<String> taken) {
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
                if (taken.add(text)) return l;
                return null;
            }
            cur = parent;
        }
        return null;
    }

    private static String promptOf(Control c) {
        if (c instanceof TextField tf) return tf.getPromptText();
        if (c instanceof TextArea ta) return ta.getPromptText();
        if (c instanceof ComboBox<?> cb) return cb.getPromptText();
        return null;
    }

    /**
     * Tell the label which control it names.
     *
     * <p>A label is a node a control can point at, and that pointer is the only way the Windows bridge learns the name
     * of a text field, a text area or a combo box. It costs nothing on screen: the label was already there, and this
     * sets a property rather than moving anything.
     *
     * <p>Two cases are left alone. A label that already names another control keeps that control. And a label whose
     * text carries an underscore would start drawing a mnemonic the moment it points at something, which is a visible
     * change; the control is named through a label of its own instead.
     */
    private static void wire(Labeled label, Control control) {
        if (!(label instanceof Label l)) return;   // only a Label can point at a control
        if (l.getLabelFor() != null) return;
        if (l.getText() != null && l.getText().indexOf('_') >= 0) return;
        l.setLabelFor(control);
        control.getProperties().put(WINDOWS_LABEL, l);
    }

    /**
     * Give every named input a label node to point at.
     *
     * <p>Most of them already point at the label that named them, from the passes above. The rest were named from a
     * placeholder, from a decided name, or by the page itself, and have nothing to point at. For those a Label is made
     * that is never added to a scene: it exists only as the node the control points at, so a screen reader reads the
     * name the rest of the app already uses and nothing appears on screen.
     *
     * <p>The label is kept on the control, so a second pass over the same page - a language switch renames in place -
     * updates the words on the label it made last time rather than making another.
     */
    private static void attachWindowsLabels(Node root) {
        // Collected first, then attached: putting a label into the tree while walking it would change the list being
        // walked.
        java.util.List<Control> inputs = new java.util.ArrayList<>();
        collectInputs(root, inputs);
        for (Control c : inputs) attachLabel(c);
    }

    private static void collectInputs(Node node, java.util.List<Control> inputs) {
        if (node instanceof Control c && isInput(c)) inputs.add(c);
        if (node instanceof Parent p) for (Node child : p.getChildrenUnmodifiable()) collectInputs(child, inputs);
    }

    /** Make sure the control points at a label node carrying its name. Does nothing for a control with no name. */
    private static void attachLabel(Control c) {
        if (blank(c.getAccessibleText())) return;
        String name = c.getAccessibleText().trim();
        Label naming = namingLabel(c);
        if (naming == null) {
            naming = new Label(name);
            naming.setAccessibleText(name);
            // A label that is only a name is not something to read out: role NODE keeps it out of the accessible tree
            // while its words are still there for the control to point at.
            naming.setAccessibleRole(AccessibleRole.NODE);
            naming.setManaged(false);
            naming.setVisible(false);
            naming.setMouseTransparent(true);
            naming.setLabelFor(c);
            naming.getProperties().put(MADE, Boolean.TRUE);
            c.getProperties().put(WINDOWS_LABEL, naming);
        } else if (naming.getProperties().containsKey(MADE) && !name.equals(naming.getText())) {
            // a label made here, so its words are ours to update; a label on the page keeps its own text
            naming.setText(name);
            naming.setAccessibleText(name);
        }
        // A label made here has to be in the page to be readable at all, and a control whose skin built it late - the
        // editor inside a spinner or a combo box - is only reachable after the first pass, so this is tried again
        // every time.
        if (naming.getScene() == null) putInScene(c, naming);
    }

    /**
     * Put a made label in the scene without showing it.
     *
     * <p>This is not tidiness, it is the whole mechanism: an accessible object for a node asks its scene for the
     * context it may act in, and a node in no scene has none, so a label that only exists as an object names nothing
     * on Windows however correct its text is. Measured on build 120: every control whose only label was a made one
     * was still unnamed there - all seven edits and two of the eleven combo boxes on the Desktop page - while every
     * control with a label already on the page was named.
     *
     * <p>Unmanaged, invisible and mouse-transparent, so it takes no space, draws nothing and cannot be clicked.
     */
    private static void putInScene(Control c, Label holder) {
        javafx.scene.layout.Pane into = null;
        for (Node cur = c.getParent(); cur != null && into == null; cur = cur.getParent()) {
            if (cur instanceof javafx.scene.layout.Pane pane) into = pane;
        }
        if (into == null && c.getScene() != null && c.getScene().getRoot() instanceof javafx.scene.layout.Pane root) {
            into = root;
        }
        if (into != null) into.getChildren().add(holder);
    }

    /**
     * The label node that names this control, which is where the Windows bridge reads the name from.
     *
     * <p>Exposed for the census: a control with a name and no label behind it is silent on Windows however complete
     * the name looks on Linux, and that is the fault this whole class was extended for.
     */
    public static Label namingLabel(Control c) {
        Object held = c.getProperties().get(WINDOWS_LABEL);
        return held instanceof Label l && l.getLabelFor() == c ? l : null;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
