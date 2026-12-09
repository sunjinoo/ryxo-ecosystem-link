package com.ryxo.ai.ui;

import com.ryxo.ai.core.I18n;
import com.ryxo.ai.net.InternetGate;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;

import java.util.function.Consumer;

/**
 * The one control at the composer: Fast or Thinking for this message, and whether this message may search.
 *
 * <p>Neither choice is a setting. Fast and Thinking belong to the message being written and are read again for the
 * next one; the choice is written beside the icon before anything is sent, so nobody has to remember what is armed.
 * Search is the same switch as the one in Settings, not a second one: turning it on here turns that one on and says
 * in plain words what will leave the machine, once, and turning it off here turns that one off. The two can never
 * disagree, and the audit line says which control moved it.
 */
public final class ComposerPicker extends HBox {

    /** Said once per run, not on every message: what search will actually do. */
    private static boolean searchExplained = false;

    private final InternetGate gate;
    private final Consumer<String> say;
    private final Label caption = new Label();
    private final Label dot = new Label("·");
    private final Label searching = new Label();
    private final HBox captionBox = new HBox(6);
    private final Button icon = new Button();
    private ContextMenu menu;
    private final Label targetLabel = new Label();
    private final Label dot2 = new Label("·");
    private String mode = "fast";
    /** Where a command runs: this machine, or the Desktop the person paired. Local is the default and stays it. */
    private String target = "local";
    private final com.ryxo.ai.core.Settings settings;

    public ComposerPicker(InternetGate gate, Consumer<String> say) {
        this(gate, null, say);
    }

    public ComposerPicker(InternetGate gate, com.ryxo.ai.core.Settings settings, Consumer<String> say) {
        super(6);
        this.gate = gate;
        this.settings = settings;
        if (settings != null) {
            target = "desktop".equals(settings.getString("commands.target", "local")) ? "desktop" : "local";
        }
        this.say = say;
        setAlignment(Pos.CENTER_LEFT);
        // The icon takes the theme's own colour from the primary style class, so it changes with the skin.
        icon.getStyleClass().add("primary");
        icon.setFocusTraversable(false);
        icon.setMinWidth(28);
        icon.setMaxWidth(28);
        icon.setMinHeight(28);
        icon.setMaxHeight(28);
        // A drawn spark, not a font character: the themes' fonts do not all carry the same glyphs.
        javafx.scene.shape.SVGPath spark = new javafx.scene.shape.SVGPath();
        spark.setContent("M12 2 L14.4 9.6 L22 12 L14.4 14.4 L12 22 L9.6 14.4 L2 12 L9.6 9.6 Z");
        spark.setFill(javafx.scene.paint.Color.WHITE);
        spark.setScaleX(0.5);
        spark.setScaleY(0.5);
        icon.setGraphic(spark);
        caption.getStyleClass().add("dim");
        // A fixed width: the composer must not reflow when the mode or the search state changes the label's length.
        captionBox.setMinWidth(196);
        captionBox.setPrefWidth(196);
        captionBox.setMaxWidth(196);
        captionBox.setAlignment(Pos.CENTER_LEFT);
        captionBox.setNodeOrientation(I18n.isRtl()
                ? javafx.geometry.NodeOrientation.RIGHT_TO_LEFT : javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        dot.getStyleClass().add("dim");
        searching.getStyleClass().add("dim");
        menu = new ContextMenu();
        ToggleGroup modes = new ToggleGroup();
        RadioMenuItem fast = new RadioMenuItem(I18n.t("composer.fast"));
        RadioMenuItem thinking = new RadioMenuItem(I18n.t("composer.thinking"));
        fast.setToggleGroup(modes);
        thinking.setToggleGroup(modes);
        fast.setSelected(true);
        fast.setOnAction(e -> { mode = "fast"; paint(); });
        thinking.setOnAction(e -> { mode = "thinking"; paint(); });
        CheckMenuItem search = new CheckMenuItem(I18n.t("composer.search"));
        search.setOnAction(e -> {
            boolean on = setSearch(gate, search.isSelected());
            search.setSelected(on);
            if (on && !searchExplained) {
                searchExplained = true;
                say.accept(I18n.t("composer.searchNote"));
            }
            paint();
        });
        ToggleGroup targets = new ToggleGroup();
        RadioMenuItem local = new RadioMenuItem(I18n.t("target.local"));
        RadioMenuItem desktop = new RadioMenuItem(I18n.t("target.desktop"));
        local.setToggleGroup(targets);
        desktop.setToggleGroup(targets);
        local.setOnAction(e -> chooseTarget("local"));
        desktop.setOnAction(e -> chooseTarget("desktop"));
        menu.getItems().addAll(fast, thinking, new SeparatorMenuItem(), search, new SeparatorMenuItem(),
                local, desktop);
        // A person clicks the words, not the little icon, so the words are a control of their own rather than a label
        // with a mouse handler: a menu opened from a mouse-click handler is closed again by the release of that same
        // click, which is why a click on the words did nothing at all.
        Button words = new Button();
        words.setGraphic(captionBox);
        words.setStyle("-fx-background-color:transparent;-fx-padding:0;-fx-cursor:hand;");
        words.setFocusTraversable(false);
        words.setOnAction(e -> openMenu());
        icon.setOnAction(e -> {
            // The menu shows what is true now, so the composer and Settings can never say different things.
            // The menu shows what is true now: the switch's real state, and the mode this message is set to.
            search.setSelected(gate != null && gate.on());
            fast.setSelected(!"thinking".equals(mode));
            thinking.setSelected("thinking".equals(mode));
            local.setSelected(!"desktop".equals(target));
            desktop.setSelected("desktop".equals(target));
            menu.show(icon, javafx.geometry.Side.TOP, 0, 0);
        });
        MenuItem unused = null; // keeps the import list honest for older JavaFX builds
        targetLabel.getStyleClass().add("dim");
        dot2.getStyleClass().add("dim");
        captionBox.getChildren().addAll(caption, dot, searching, dot2, targetLabel);
        getChildren().addAll(icon, words);
        paint();
    }

    /**
     * Where a command runs. Chosen here, in the composer, so the target is on screen before anything is sent: a person
     * who means the Desktop sees the Desktop before they press send, and a person who means this machine is never moved
     * off it by a default.
     */
    public void chooseTarget(String t) {
        target = "desktop".equals(t) ? "desktop" : "local";
        if (settings != null) settings.set("commands.target", target);
        if ("desktop".equals(target)) {
            say.accept(I18n.t("target.note"));
        }
        paint();
    }

    /** The target a command from this composer would run on. */
    public String target() { return target; }

    /** Chooses a mode as the menu does, for a capture or a test to show the state before a message is sent. */
    public void choose(String m) { mode = "thinking".equals(m) ? "thinking" : "fast"; paint(); }

    /** Turns search on or off as the menu does, through the one switch both controls share. */
    public void chooseSearch(boolean on) {
        boolean now = setSearch(gate, on);
        if (now && !searchExplained) {
            searchExplained = true;
            say.accept(I18n.t("composer.searchNote"));
        }
        paint();
    }

    /** Opens the menu the way a click on the control does, with the state it really has. */
    public void openMenu() {
        if (menu == null) return;
        for (javafx.scene.control.MenuItem item : menu.getItems()) {
            if (item instanceof CheckMenuItem check && check.getText().equals(I18n.t("composer.search"))) {
                check.setSelected(gate != null && gate.on());
            }
            if (item instanceof RadioMenuItem radio) {
                if (radio.getText().equals(I18n.t("composer.fast"))) radio.setSelected(!"thinking".equals(mode));
                if (radio.getText().equals(I18n.t("composer.thinking"))) radio.setSelected("thinking".equals(mode));
                if (radio.getText().equals(I18n.t("target.local"))) radio.setSelected(!"desktop".equals(target));
                if (radio.getText().equals(I18n.t("target.desktop"))) radio.setSelected("desktop".equals(target));
            }
        }
        menu.show(icon, javafx.geometry.Side.TOP, 0, 0);
    }

    /** The icon itself, for a capture that has to open the menu the way a person would. */
    public Button menuButton() { return icon; }

    /** The mode for the message being written. */
    public String mode() { return mode; }

    /** Whether this message may reach the network: the same answer as the Settings switch. */
    public boolean searchOn() { return gate != null && gate.on(); }

    /**
     * The single place search is turned on or off, whichever control asked. Returns what the switch now is, so the
     * control that asked can show the truth rather than what it hoped.
     */
    public static boolean setSearch(InternetGate gate, boolean on) {
        if (gate == null) return false;
        gate.set(on);
        gate.audit("search switched " + (on ? "on" : "off") + " from the composer");
        return gate.on();
    }

    private void paint() {
        // Two runs and a dot between them, never one string: a dot inside a line of Arabic loses its spaces and
        // comes out in the wrong order, which is exactly what a person notices first.
        boolean thinking = "thinking".equals(mode);
        caption.setText(I18n.t(thinking ? "composer.thinking" : "composer.fast"));
        searching.setText(searchOn() ? I18n.t("composer.searchOn") : "");
        dot.setVisible(searchOn());
        dot.setManaged(searchOn());
        searching.setVisible(searchOn());
        searching.setManaged(searchOn());
        boolean toDesktop = "desktop".equals(target);
        targetLabel.setText(I18n.t(toDesktop ? "target.desktop" : "target.local"));
        // The dot belongs between the two runs only when search is on; the target run stands on its own.
        dot2.setVisible(true);
        dot2.setManaged(true);
    }
}
