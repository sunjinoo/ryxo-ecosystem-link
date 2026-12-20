package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.automation.Rule;
import com.dsx.theme.Themes;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;

/** Automation: built-in profiles, and rules that say in words exactly what they will change. */
public final class AutomationView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox rulesBox = new VBox(6);
    private boolean built;

    /** Trigger ids the engine reads, and the words the editor shows for them, in the same order. */
    private static final String[] TRIGGER_IDS = {"TIME_OF_DAY", "APP_LAUNCHED", "GAME_DETECTED", "FULLSCREEN"};
    private static final String[] TRIGGER_KEYS = {"Time of day", "Application launched", "Game detected", "Fullscreen"};
    private static final String[] EFFECT_KEYS = {"leave effects alone", "reduce effects", "turn effects on"};
    private static final String[] WIDGET_KEYS = {"leave widgets alone", "hide widgets", "show widgets"};

    private static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(value)) return i;
        return 0;
    }

    private static final String[][] PROFILES = {
            // Keys, not text: the name and the description are resolved through the table where the card is drawn,
            // so a Portuguese page does not show "Battery Saving" above a button that says Aplicar.
            {"Gaming", "Reduced effects, quiet notifications"},
            {"Work", "Stealth theme, effects on"},
            {"Study", "Minimal theme, quiet notifications"},
            {"Night", "Midnight theme, reduced effects"},
            {"Performance", "Effects off, minimal animation"},
            {"Battery Saving", "Effects off, fewer widgets"},
            {"Custom", "Whatever you configure"}
    };

    public AutomationView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "automation"; }
    @Override public String title() { return "Automation"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshRules();
    }

    @Override
    public void onLanguage() {
        // This page builds its labels once, so a language change has to throw them away and build them again.
        if (!built) return;
        content.getChildren().clear();
        built = false;
        build();
    }

    private void build() {
        built = true;
        VBox titles = new VBox(2);
        Label t = new Label(T.t("Automation and profiles"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Rules run every 15 seconds while the application is open. Each rule says in words what it changes before you save it."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);
        content.getChildren().addAll(titles, profilesCard(), rulesCard(), triggerCard());
    }

    private Card profilesCard() {
        Card c = new Card(T.t("BUILT-IN PROFILES")).withAccentBar();
        FlowPane pane = new FlowPane(10, 10);
        for (String[] p : PROFILES) {
            VBox box = new VBox(4);
            Label name = new Label(T.t(p[0]));
            name.getStyleClass().add("metric-small");
            Label desc = new Label(T.t(p[1]));
            desc.getStyleClass().add("metric-note");
            desc.setWrapText(true);
            desc.setMaxWidth(210);
            Button use = new Button(T.t("Apply"));
            use.getStyleClass().add("ghost-button");
            use.setDisable("Custom".equals(p[0]));
            use.setOnAction(e -> applyProfile(p[0]));
            box.getChildren().addAll(name, desc, use);
            box.getStyleClass().add("hero");
            box.setPadding(new Insets(12));
            box.setPrefWidth(240);
            pane.getChildren().add(box);
        }
        c.setBody(pane);
        return c;
    }

    private void applyProfile(String name) {
        switch (name) {
            case "Gaming": if (!ctx.themeEngine.apply("gaming-red")) themeMissing(); setEffects(true); break;
            case "Work": if (!ctx.themeEngine.apply("stealth-black")) themeMissing(); setEffects(false); break;
            case "Study": if (!ctx.themeEngine.apply("minimal-professional")) themeMissing(); break;
            case "Night": if (!ctx.themeEngine.apply("midnight-purple")) themeMissing(); setEffects(true); break;
            case "Performance": setEffects(true); break;
            case "Battery Saving": setEffects(true); break;
            default: break;
        }
        ctx.settings.set("ui.theme", ctx.themeEngine.current().id);
        ctx.settings.save();
        shell.refreshThemeChips(ctx.themeEngine.current());
        ctx.notifications.success("Profile applied", name + " profile is active.");
    }

    /** A built-in profile whose theme is not in this build says so instead of silently doing nothing. */
    private void themeMissing() {
        ctx.notifications.warn("Theme not in this build", String.join(" ", ctx.themeEngine.lastNotes()));
    }

    private void setEffects(boolean reduce) {
        ctx.themeEngine.setReduceEffects(reduce);
        ctx.settings.set("ui.reduceEffects", reduce);
    }

    private Card rulesCard() {
        Card c = new Card(T.t("RULES")).withAccentBar();
        Button add = new Button(T.t("New rule"));
        add.getStyleClass().add("primary-button");
        add.setOnAction(e -> openEditor(null));
        c.headerRight(add);
        rulesBox.setFillWidth(true);
        c.setBody(rulesBox);
        return c;
    }

    private void refreshRules() {
        rulesBox.getChildren().clear();
        List<Rule> rules = ctx.automation.rules();
        if (rules.isEmpty()) {
            Label l = new Label(T.t("No rules yet. A rule is a trigger plus the settings it changes."));
            l.getStyleClass().add("metric-note");
            rulesBox.getChildren().add(l);
            return;
        }
        for (Rule r : rules) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            CheckBox on = new CheckBox();
            on.setSelected(r.enabled);
            on.setOnAction(e -> { r.enabled = on.isSelected(); ctx.automation.save(); });
            VBox text = new VBox(2);
            Label name = new Label(r.name);
            name.getStyleClass().add("metric-small");
            name.setStyle("-fx-font-size:12.5px;");
            Label explain = new Label(r.explain());
            explain.getStyleClass().add("metric-note");
            explain.setWrapText(true);
            text.getChildren().addAll(name, explain);
            HBox.setHgrow(text, Priority.ALWAYS);
            Button edit = new Button(T.t("Edit"));
            edit.getStyleClass().add("ghost-button");
            edit.setOnAction(e -> openEditor(r));
            Button del = new Button(T.t("Delete"));
            del.getStyleClass().addAll("ghost-button", "danger-button");
            del.setOnAction(e -> { ctx.automation.remove(r); refreshRules(); });
            row.getChildren().addAll(on, text, edit, del);
            rulesBox.getChildren().add(row);
        }
    }

    private void openEditor(Rule existing) {
        Rule r = existing == null ? new Rule() : existing;
        Dialog<Boolean> d = new Dialog<>();
        d.setTitle(existing == null ? T.t("New automation rule") : T.t("Edit rule"));
        d.initOwner(shell.stage());

        TextField name = new TextField(r.name);
        ComboBox<String> trigger = new ComboBox<>();
        // The combo shows the translated name of each trigger and the rule still stores the id the engine reads, so
        // translating the list cannot change what a saved rule does. Matching by index keeps the pair together even
        // when two triggers read the same in one language.
        for (String key : TRIGGER_KEYS) trigger.getItems().add(T.t(key));
        trigger.getSelectionModel().select(indexOf(TRIGGER_IDS, r.trigger));
        TextField time = new TextField(r.triggerValue);
        time.setPromptText(T.t("HH:mm, e.g. 20:30"));
        TextField process = new TextField(r.triggerProcess);
        process.setPromptText(T.t("process name, e.g. chrome"));

        ComboBox<String> theme = new ComboBox<>();
        theme.getItems().add("");
        for (com.dsx.theme.Theme t : Themes.all()) theme.getItems().add(t.id);
        theme.setValue(r.actionTheme.isEmpty() ? "" : r.actionTheme);

        ComboBox<String> effects = new ComboBox<>();
        for (String key : EFFECT_KEYS) effects.getItems().add(T.t(key));
        effects.getSelectionModel().select(r.actionReduceEffects == null ? 0 : (r.actionReduceEffects ? 1 : 2));

        ComboBox<String> widgets = new ComboBox<>();
        for (String key : WIDGET_KEYS) widgets.getItems().add(T.t(key));
        widgets.getSelectionModel().select(r.actionHideWidgets == null ? 0 : (r.actionHideWidgets ? 1 : 2));

        Label preview = new Label();
        preview.getStyleClass().add("metric-note");
        preview.setWrapText(true);

        Runnable update = () -> {
            r.name = name.getText().isBlank() ? "Untitled rule" : name.getText();
            r.trigger = TRIGGER_IDS[Math.max(0, trigger.getSelectionModel().getSelectedIndex())];
            r.triggerValue = time.getText().trim();
            r.triggerProcess = process.getText().trim();
            r.actionTheme = theme.getValue() == null ? "" : theme.getValue();
            int ei = Math.max(0, effects.getSelectionModel().getSelectedIndex());
            r.actionReduceEffects = ei == 0 ? null : ei == 1;
            int wi = Math.max(0, widgets.getSelectionModel().getSelectedIndex());
            r.actionHideWidgets = wi == 0 ? null : wi == 1;
            preview.setText(T.t("This rule will: ") + r.explain());
        };
        name.textProperty().addListener((o, a, b) -> update.run());
        trigger.setOnAction(e -> update.run());
        time.textProperty().addListener((o, a, b) -> update.run());
        process.textProperty().addListener((o, a, b) -> update.run());
        theme.setOnAction(e -> update.run());
        effects.setOnAction(e -> update.run());
        widgets.setOnAction(e -> update.run());
        update.run();

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(16));
        int row = 0;
        grid.add(new Label(T.t("Name")), 0, row); grid.add(name, 1, row++);
        grid.add(new Label(T.t("Trigger")), 0, row); grid.add(trigger, 1, row++);
        grid.add(new Label(T.t("Time (HH:mm)")), 0, row); grid.add(time, 1, row++);
        grid.add(new Label(T.t("Process")), 0, row); grid.add(process, 1, row++);
        grid.add(new Label(T.t("Theme")), 0, row); grid.add(theme, 1, row++);
        grid.add(new Label(T.t("Effects")), 0, row); grid.add(effects, 1, row++);
        grid.add(new Label(T.t("Widgets")), 0, row); grid.add(widgets, 1, row++);
        grid.add(preview, 0, row, 2, 1);

        d.getDialogPane().setContent(grid);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        if (root.getScene() != null) d.getDialogPane().getStylesheets().addAll(root.getScene().getStylesheets());
        d.setResultConverter(bt -> bt == ButtonType.OK);
        d.showAndWait().ifPresent(ok -> {
            if (!ok) return;
            if (existing == null) ctx.automation.add(r);
            else ctx.automation.save();
            refreshRules();
            ctx.notifications.info("Rule saved", r.explain());
        });
    }

    private Card triggerCard() {
        Card c = new Card(T.t("TRIGGERS THIS BUILD SUPPORTS")).withAccentBar();
        VBox box = new VBox(5);
        // The pointer to the other page is only true where that page exists. Lite has no Gaming page - the capability
        // is what the sidebar and the router both go by - so a Lite user was told to go and look at a page the
        // edition does not have. The sentence loses the pointer there and keeps everything else: detection still
        // depends on gaming mode, which is the part that is true in every edition.
        String gameNote = com.dsx.components.Editions.has("gaming")
                ? T.t("depends on gaming mode detection, see that page")
                : T.t("depends on gaming mode detection");
        String[][] rows = {
                {"Time of day", T.t("fully supported - checked every 15 seconds")},
                {"Application launched", T.t("supported where the OS reports a foreground process")},
                {"Game detected", gameNote},
                {"Fullscreen application", T.t("Windows")}
        };
        for (String[] r : rows) {
            Label l = new Label(T.t(r[0]) + " - " + r[1]);
            l.getStyleClass().add("metric-note");
            l.setWrapText(true);
            box.getChildren().add(l);
        }
        c.setBody(box);
        return c;
    }
}
