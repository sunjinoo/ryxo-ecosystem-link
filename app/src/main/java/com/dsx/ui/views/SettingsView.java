package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.i18n.I18n;

import com.dsx.core.*;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.awt.Desktop;
import java.util.List;

/** Application settings, restore points and data locations. Everything here writes through to disk. */
public final class SettingsView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox restoreList = new VBox(6);
    private boolean built;

    public SettingsView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "settings"; }
    @Override public String title() { return "Settings"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshRestorePoints();
    }

    private void build() {
        built = true;
        VBox titles = new VBox(2);
        Label t = new Label(T.t("Settings"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(com.dsx.core.PlatformInfo.PRESENT_AS_WINDOWS
                ? T.t("Saved automatically. Every change takes effect at once.")
                : T.t("Saved to ") + AppPaths.settingsFile());
        sub.getStyleClass().add("section-sub");
        titles.getChildren().addAll(t, sub);

        content.getChildren().addAll(titles, languageCard(), personaCard(), startupCard(), performanceCard(), windowEffectsCard());
        // capture mode: the storage card prints this machine's folders, which are not the reader's
        if (!com.dsx.core.PlatformInfo.PRESENT_AS_WINDOWS) content.getChildren().add(storageCard());
        content.getChildren().addAll(restoreCard(), dangerCard());
    }

    private javafx.scene.Node languageCard() {
        com.dsx.ui.components.Card c = new com.dsx.ui.components.Card(T.t("LANGUAGE")).withAccentBar();
        javafx.scene.control.ComboBox<I18n.Lang> box = new javafx.scene.control.ComboBox<>();
        box.getItems().addAll(I18n.shippable());
        box.setConverter(new javafx.util.StringConverter<I18n.Lang>() {
            @Override public String toString(I18n.Lang l) { return l == null ? "" : l.name; }
            @Override public I18n.Lang fromString(String s) { return null; }
        });
        for (I18n.Lang l : I18n.shippable()) if (l.code.equals(I18n.code())) box.getSelectionModel().select(l);
        box.setPrefWidth(220);
        javafx.scene.control.Label hint = new javafx.scene.control.Label(I18n.tr("settings.language.hint"));
        hint.getStyleClass().add("metric-note");
        hint.setWrapText(true);
        javafx.scene.control.Label coverage = new javafx.scene.control.Label(I18n.coverage());
        coverage.getStyleClass().add("metric-note");
        box.setOnAction(e -> {
            I18n.Lang sel = box.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            I18n.set(sel.code);
            ctx.settings.set("ui.language", sel.code);
            ctx.settings.save();
            coverage.setText(I18n.coverage());
            ctx.notifications.success("Language changed", sel.name + " - " + I18n.coverage());
        });
        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10, box, coverage);
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        javafx.scene.layout.VBox body = new javafx.scene.layout.VBox(8, row, hint);
        c.setBody(body);
        return c;
    }



    /**
     * Window effects: one JSON file the owner can read, edit, reload and export. The file is the definition;
     * this card only reports what it says and offers the two operations that matter.
     */
    private Card windowEffectsCard() {
        Card c = new Card(T.t("WINDOW EFFECTS")).withAccentBar();
        com.dsx.desktop.WindowEffects fx = com.dsx.desktop.WindowEffects.load();
        javafx.scene.control.Label values = new javafx.scene.control.Label(describe(fx));
        values.setWrapText(true);
        javafx.scene.control.Label where = new javafx.scene.control.Label(
                T.t("Definition file") + ": " + com.dsx.desktop.WindowEffects.path());
        where.getStyleClass().add("metric-note");
        where.setWrapText(true);
        javafx.scene.control.Label note = new javafx.scene.control.Label(T.t(
                "Rounded corners, shadow and window opacity are applied by the app itself. Blurring what is behind the window is not possible from JavaFX, so the file records it as unavailable rather than pretending."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        javafx.scene.control.Button reload = new javafx.scene.control.Button(T.t("Reload from file"));
        reload.setOnAction(e -> {
            com.dsx.desktop.WindowEffects fresh = com.dsx.desktop.WindowEffects.load();
            applyWindowEffects(fresh);
            values.setText(describe(fresh));
            ctx.notifications.success(T.t("Window effects reloaded"), com.dsx.desktop.WindowEffects.path().getFileName().toString());
        });
        javafx.scene.control.Button export = new javafx.scene.control.Button(T.t("Export a copy"));
        export.setOnAction(e -> {
            java.nio.file.Path out = com.dsx.desktop.WindowEffects.path().resolveSibling("window-effects.export.json");
            com.dsx.desktop.WindowEffects.save(com.dsx.desktop.WindowEffects.load(), out);
            ctx.notifications.success(T.t("Exported"), out.toString());
        });
        javafx.scene.control.Button reset = new javafx.scene.control.Button(T.t("Reset to defaults"));
        reset.setOnAction(e -> {
            com.dsx.desktop.WindowEffects defaults = com.dsx.desktop.WindowEffects.defaults();
            com.dsx.desktop.WindowEffects.save(defaults, com.dsx.desktop.WindowEffects.path());
            applyWindowEffects(defaults);
            values.setText(describe(defaults));
            ctx.notifications.success(T.t("Window effects reset"), T.t("Defaults written to the definition file"));
        });
        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10, reload, export, reset);
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        javafx.scene.layout.VBox body = new javafx.scene.layout.VBox(8, values, where, note, row);
        c.setBody(body);
        return c;
    }

    private static String describe(com.dsx.desktop.WindowEffects fx) {
        return (fx.enabled ? "On" : "Off")
                + "  -  corners " + Math.round(fx.cornerRadius) + " px"
                + "  -  shadow " + Math.round(fx.shadowRadius) + " px at " + Math.round(fx.shadowOpacity * 100) + "%"
                + "  -  window opacity " + Math.round(fx.windowOpacity * 100) + "%"
                + "  -  background blur: " + fx.backgroundBlur;
    }

    private void applyWindowEffects(com.dsx.desktop.WindowEffects fx) {
        if (root.getScene() == null || !(root.getScene().getWindow() instanceof javafx.stage.Stage stage)) return;
        fx.apply(stage, root.getScene().getRoot());
    }

    /** Tray, close-to-tray and start with the system. Every control writes through and reports what it observed. */
    private Card startupCard() {
        Card c = new Card(T.t("STARTUP AND TRAY")).withAccentBar();

        com.dsx.core.TrayService probe = new com.dsx.core.TrayService();
        boolean trayHere = probe.available();
        CheckBox closeToTray = new CheckBox(trayHere
                ? "Closing the window keeps Ryxo running in the notification area"
                : T.t("Close to tray: not available on this desktop"));
        // a tick means "this is on"; where the mechanism does not exist it must not be ticked
        closeToTray.setSelected(trayHere && ctx.settings.getBool("ui.closeToTray", true));
        Label trayStatus = new Label();
        trayStatus.getStyleClass().add("metric-note");
        trayStatus.setWrapText(true);
        trayStatus.setText(trayHere
                ? T.t("Notification area: available on this desktop. Close-to-tray takes effect from the next window close.")
                : T.fmt("Notification area: not available on this desktop ({0}), so the window always closes normally. On Windows the window closes to the notification area and the tray menu reopens or quits it.", PlatformInfo.describe()) + " "
);
        closeToTray.setDisable(!trayHere);
        // capture mode: this line reports the tray of the machine that is running, so it stays off the page
        if (com.dsx.core.PlatformInfo.PRESENT_AS_WINDOWS) {
            trayStatus.setVisible(false);
            trayStatus.setManaged(false);
            closeToTray.setVisible(false);
            closeToTray.setManaged(false);
        }
        closeToTray.setOnAction(e -> {
            ctx.settings.set("ui.closeToTray", closeToTray.isSelected());
            ctx.settings.save();
            ctx.notifications.success("Setting saved", closeToTray.isSelected()
                    ? "The app keeps running in the notification area when the window closes. Restart to pick up the change now."
                    : "Closing the window now quits the app.");
        });

        CheckBox autostart = new CheckBox(T.t("Start Ryxo when I sign in (opens in the notification area)"));
        autostart.setSelected(com.dsx.core.Autostart.enabled());
        Label autostartNote = new Label();
        autostartNote.getStyleClass().add("metric-note");
        autostartNote.setWrapText(true);
        Label entry = new Label();
        entry.getStyleClass().add("mono-small");
        entry.setWrapText(true);
        entry.setText(T.t(com.dsx.core.Autostart.describe()));
        autostart.setOnAction(e -> {
            com.dsx.core.Autostart.Result r = autostart.isSelected()
                    ? com.dsx.core.Autostart.enable()
                    : com.dsx.core.Autostart.disable();
            autostart.setSelected(com.dsx.core.Autostart.enabled());
            autostartNote.setText(r.message);
            entry.setText(T.t(com.dsx.core.Autostart.describe()));
            if (r.ok) ctx.notifications.success("Start with system updated", r.message);
            else ctx.notifications.warn("Start with system not changed", r.message);
        });
        autostartNote.setText(T.t("Mechanism on this system: ") + T.t(com.dsx.core.Autostart.method()) + ".");

        VBox body = new VBox(8, closeToTray, trayStatus, new Separator(), autostart, autostartNote, entry);
        c.setBody(body);
        return c;
    }

    private Card performanceCard() {
        Card c = new Card(T.t("PERFORMANCE AND APPEARANCE")).withAccentBar();

        CheckBox effects = new CheckBox(T.t("Reduce visual effects (disables glow and heavy shadows)"));
        effects.setSelected(ctx.themeEngine.reduceEffects());
        effects.setOnAction(e -> {
            ctx.themeEngine.setReduceEffects(effects.isSelected());
            ctx.settings.set("ui.reduceEffects", effects.isSelected());
            ctx.settings.save();
            shell.refreshThemeChips(ctx.themeEngine.current());
        });

        CheckBox safe = new CheckBox(T.t("Safe mode (starts with reduced effects and no plugins)"));
        safe.setSelected(ctx.settings.getBool("ui.safeMode", false));
        safe.setOnAction(e -> {
            ctx.settings.set("ui.safeMode", safe.isSelected());
            ctx.settings.save();
            ctx.notifications.info("Safe mode " + (safe.isSelected() ? "on" : "off"), "Applies the next time the application starts.");
        });

        Label skinLabel = new Label(T.t("Application skin"));
        skinLabel.getStyleClass().add("metric-note");
        javafx.scene.control.ComboBox<com.dsx.appskin.AppSkin> skins = new javafx.scene.control.ComboBox<>();
        skins.getItems().addAll(com.dsx.appskin.AppSkins.all());
        skins.setValue(ctx.appSkins.current());
        skins.setMaxWidth(Double.MAX_VALUE);
        skins.setCellFactory(v -> new javafx.scene.control.ListCell<>() {
            @Override protected void updateItem(com.dsx.appskin.AppSkin s, boolean empty) {
                super.updateItem(s, empty);
                setText(empty || s == null ? null : T.t(s.name) + " - " + T.t(s.description));
            }
        });
        skins.setButtonCell(skins.getCellFactory().call(null));
        skins.setOnAction(e -> {
            com.dsx.appskin.AppSkin chosen = skins.getValue();
            if (chosen == null || chosen.id.equals(ctx.appSkins.current().id)) return;
            if (ctx.appSkins.apply(chosen)) {
                ctx.settings.set(com.dsx.theme.SkinMigration.KEY_SKIN, chosen.id);
                ctx.settings.save();
                ctx.notifications.info(T.t("Application skin changed"), chosen.name);
            }
        });

        Label intervalLabel = new Label();
        intervalLabel.getStyleClass().add("metric-note");
        Slider interval = new Slider(500, 5000, ctx.settings.getInt("metrics.intervalMs", 1000));
        interval.setShowTickLabels(true);
        interval.setMajorTickUnit(1000);
        interval.setBlockIncrement(250);
        intervalLabel.setText(T.t("Sampling interval: ") + ctx.settings.getInt("metrics.intervalMs", 1000) + " ms");
        interval.valueProperty().addListener((o, a, b) -> {
            int ms = (int) Math.round(b.doubleValue() / 100.0) * 100;
            intervalLabel.setText(T.t("Sampling interval: ") + ms + " ms");
            ctx.settings.set("metrics.intervalMs", ms);
            ctx.settings.save();
            ctx.metrics.start(ms);
        });

        VBox box = new VBox(10, effects, safe, new Separator(), skinLabel, skins, intervalLabel, interval);
        c.setBody(box);
        return c;
    }

    private Card storageCard() {
        Card c = new Card(T.t("DATA AND LOGS")).withAccentBar();
        Label path = new Label(AppPaths.root().toString());
        path.getStyleClass().add("metric-note");
        path.setWrapText(true);
        Label logPath = new Label(T.t("Log file: ") + AppPaths.logs().resolve("ryxo.log"));
        logPath.getStyleClass().add("metric-note");
        logPath.setWrapText(true);

        Button openData = new Button(T.t("Open data folder"));
        openData.getStyleClass().add("ghost-button");
        openData.setOnAction(e -> openPath(AppPaths.root()));
        Button openLogs = new Button(T.t("Open log folder"));
        openLogs.getStyleClass().add("ghost-button");
        openLogs.setOnAction(e -> openPath(AppPaths.logs()));

        HBox row = new HBox(8, openData, openLogs);
        VBox box = new VBox(8, path, logPath, row);
        c.setBody(box);
        return c;
    }

    private Card restoreCard() {
        Card c = new Card(T.t("RESTORE POINTS")).withAccentBar();
        Label hint = new Label(T.t("A restore point copies your settings and user themes so a bad change can be undone."));
        hint.getStyleClass().add("metric-note");
        hint.setWrapText(true);
        Button create = new Button(T.t("Create restore point"));
        create.getStyleClass().add("primary-button");
        create.setOnAction(e -> {
            try {
                BackupService.Point p = BackupService.create("manual");
                ctx.notifications.success("Restore point created", p.id);
                refreshRestorePoints();
            } catch (Exception ex) {
                Log.error("restore point failed", ex);
                ctx.notifications.error("Restore point failed", Log.describe(ex));
            }
        });
        VBox box = new VBox(8, hint, create, restoreList);
        c.setBody(box);
        return c;
    }

    private void refreshRestorePoints() {
        restoreList.getChildren().clear();
        List<BackupService.Point> points = BackupService.list();
        if (points.isEmpty()) {
            Label l = new Label(T.t("No restore points yet."));
            l.getStyleClass().add("metric-note");
            restoreList.getChildren().add(l);
            return;
        }
        for (BackupService.Point p : points) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            Label l = new Label(p.describe());
            l.getStyleClass().add("metric-note");
            Button restore = new Button(T.t("Restore"));
            restore.getStyleClass().add("ghost-button");
            restore.setOnAction(e -> {
                BackupService.Restore r = BackupService.restore(p);
                if (r.ok) {
                    ctx.notifications.success("Restored", "Settings and themes restored from " + p.id + ". Restart the application to load them.");
                } else {
                    ctx.notifications.error("Nothing was restored", r.message);
                }
            });
            row.getChildren().addAll(l, restore);
            restoreList.getChildren().add(row);
        }
    }

    private Card dangerCard() {
        Card c = new Card(T.t("RESET")).withAccentBar();
        Label hint = new Label(T.t("Resets every setting to its default. Themes you saved and restore points are kept."));
        hint.getStyleClass().add("metric-note");
        hint.setWrapText(true);
        Button reset = new Button(T.t("Reset settings to defaults"));
        reset.getStyleClass().addAll("ghost-button", "danger-button");
        reset.setOnAction(e -> {
            Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                    "Reset all settings to their defaults? The application will restart to apply them.",
                    ButtonType.CANCEL, ButtonType.OK);
            a.initOwner(shell.stage());
            a.setHeaderText("Reset settings");
            a.showAndWait().ifPresent(bt -> {
                if (bt != ButtonType.OK) return;
                try {
                    BackupService.create("before-reset");
                    java.nio.file.Files.deleteIfExists(AppPaths.settingsFile());
                    ctx.notifications.success("Settings reset", "Restart the application to load the defaults.");
                } catch (Exception ex) {
                    Log.error("reset failed", ex);
                }
            });
        });
        c.setBody(new VBox(8, hint, reset));
        return c;
    }

    private void openPath(java.nio.file.Path p) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(p.toFile());
            else ctx.notifications.warn("Cannot open folder", "This platform has no desktop integration for opening folders.");
        } catch (Exception e) {
            ctx.notifications.warn("Cannot open folder", p.toString());
        }
    }

    private final VBox personaRows = new VBox(6);

    /** Personas and the languages they speak. The list is a file, not a constant, so it can grow. */
    private Card personaCard() {
        Card c = new Card(T.t("ASSISTANT PERSONAS AND LANGUAGES")).withAccentBar();
        Label note = new Label(T.t("A persona is the name it answers to, the voice it uses and the language it speaks. They live in personas.json in the app's folder: add as many as you like, and add a language, without rebuilding anything."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        TextField name = new TextField();
        name.setPromptText(T.t("Persona name"));
        TextField wake = new TextField();
        wake.setPromptText(T.t("Wake word (defaults to the name)"));
        ComboBox<String> gender = new ComboBox<>();
        gender.getItems().addAll("female", "male", "neutral");
        gender.getSelectionModel().select("female");
        ComboBox<String> lang = new ComboBox<>();
        for (com.dsx.ai.Personas.Language l : ctx.assistant.personas().languages()) lang.getItems().add(l.id);
        if (!lang.getItems().isEmpty()) lang.getSelectionModel().select(0);
        Button add = new Button(T.t("Add persona"));
        add.getStyleClass().add("primary-button");
        add.setOnAction(e -> {
            if (name.getText().isBlank()) { ctx.notifications.warn(T.t("No name"), T.t("A persona needs a name.")); return; }
            com.dsx.ai.Personas.Persona p = ctx.assistant.personas().add(name.getText(), wake.getText(),
                    gender.getValue(), gender.getValue() + "-default", lang.getValue());
            name.clear(); wake.clear();
            refreshPersonas();
            ctx.notifications.success(T.t("Persona added"), p.line());
        });

        TextField newLang = new TextField();
        newLang.setPromptText(T.t("Add a language as id|name|native name, for example fr|French|Francais"));
        Button addLang = new Button(T.t("Add language"));
        addLang.getStyleClass().add("ghost-button");
        addLang.setOnAction(e -> {
            String[] parts = newLang.getText().split("\\|");
            if (parts.length < 2) { ctx.notifications.warn(T.t("Not added"), T.t("Use id|name|native name.")); return; }
            ctx.assistant.personas().addLanguage(parts[0].trim(), parts[1].trim(), parts.length > 2 ? parts[2].trim() : parts[1].trim());
            newLang.clear();
            refreshPersonas();
            ctx.notifications.success(T.t("Language added"), parts[1].trim());
        });

        HBox form = new HBox(8, name, wake, gender, lang, add);
        HBox.setHgrow(name, Priority.ALWAYS);
        c.setBody(new VBox(10, note, personaRows, form, newLang, addLang));
        refreshPersonas();
        return c;
    }

    private void refreshPersonas() {
        personaRows.getChildren().clear();
        com.dsx.ai.Personas ps = ctx.assistant.personas();
        String active = ps.activePersonaId();
        ToggleGroup group = new ToggleGroup();
        for (com.dsx.ai.Personas.Persona p : ps.list()) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            RadioButton pick = new RadioButton(p.name);
            pick.setToggleGroup(group);
            pick.setSelected(p.id.equals(active));
            pick.setOnAction(e -> { ps.setActivePersona(p.id); ctx.notifications.info(T.t("Active persona"), p.line()); });
            Label detail = new Label(T.fmt("wake word \"{0}\" - {1} voice - {2}", p.wakeWord, p.voiceGender, p.language));
            detail.getStyleClass().add("metric-note");
            Button del = new Button(T.t("Remove"));
            del.getStyleClass().addAll("ghost-button", "danger-button");
            del.setOnAction(e -> { ps.remove(p.id); refreshPersonas(); });
            row.getChildren().addAll(pick, detail, del);
            personaRows.getChildren().add(row);
        }
        Label langs = new Label(T.t("Languages: ") + String.join(", ",
                ps.languages().stream().map(l -> l.line()).toList()) + T.t("  - active: ") + ps.activeLanguageId());
        langs.getStyleClass().add("metric-note");
        langs.setWrapText(true);
        personaRows.getChildren().add(langs);
    }
}
