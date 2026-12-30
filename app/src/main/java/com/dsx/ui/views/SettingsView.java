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
    /**
     * What the reduce-effects switch changes and what it was measured to save.
     *
     * <p>The two figures come from timing this build: the dashboard, sampled over a minute with effects on and with
     * them reduced, and the skin library, whose heap was read before and after. They are stated with the page each was
     * measured on so nobody reads them as a promise about their own machine.
     */
    static final String EFFECTS_NOTE = "Turns off the glow, the heavy shadows and the animations. Measured on this "
            + "build: about 11 percentage points of CPU on the dashboard, and about 90 MB less memory in the skin "
            + "library. Off by default.";

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox restoreList = new VBox(6);
    private boolean built;
    private com.dsx.ai.EngineRouter settingsRouter;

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

    @Override
    public void onLanguage() {
        // This page builds once and keeps its labels, so a language change has to throw them away: the buyer
        // changes the language on this very page, and it was the only part of the window that stayed behind.
        content.getChildren().clear();
        restoreList.getChildren().clear();
        built = false;
        build();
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

        content.getChildren().addAll(titles, languageCard());
        if (shell.pageIds().contains("assistant")) content.getChildren().add(assistantCard());
        content.getChildren().addAll(startupCard(), performanceCard(), resourceLimitsCard(), windowEffectsCard());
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
        // Found by name rather than by whichever language it happens to show, so a screen reader or an automated
        // run can reach the picker on this page.
        box.setAccessibleText(I18n.tr("settings.language"));
        javafx.scene.control.Label hint = new javafx.scene.control.Label(I18n.tr("settings.language.hint"));
        hint.getStyleClass().add("metric-note");
        hint.setWrapText(true);
        box.setOnAction(e -> {
            I18n.Lang sel = box.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            I18n.set(sel.code);
            ctx.settings.set("ui.language", sel.code);
            ctx.settings.save();
        });
        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10, box);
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
                "Rounded corners, shadow and window opacity are drawn by the app itself and applied to every window it opens."));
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
        // Every fragment is a row: this sentence used to be assembled in English, so an Arabic Settings page carried
        // "[On - corners 16 px - shadow 26 px at 45% - window opacity 99% - background blur: unavailable]" in the
        // middle of his language. The numbers stay digits; the words and the units come from the table.
        return T.t(fx.enabled ? "On" : "Off")
                + "  -  " + T.fmt("corners {0} px", Math.round(fx.cornerRadius))
                + "  -  " + T.fmt("shadow {0} px at {1}%", Math.round(fx.shadowRadius), Math.round(fx.shadowOpacity * 100))
                + "  -  " + T.fmt("window opacity {0}%", Math.round(fx.windowOpacity * 100))
                + "  -  " + T.fmt("background blur: {0}", T.t(fx.backgroundBlur));
    }

    private void applyWindowEffects(com.dsx.desktop.WindowEffects fx) {
        if (root.getScene() == null || !(root.getScene().getWindow() instanceof javafx.stage.Stage stage)) return;
        // Reloading the file while the window is maximised must not bring the rounded corners back onto a window that
        // fills the screen, so this asks the same question the startup path asks.
        fx.applyForWindowState(stage, root.getScene().getRoot(), stage.isMaximized() || stage.isFullScreen(),
                ctx.themeEngine.reduceEffects());
    }

    /** Tray, close-to-tray and start with the system. Every control writes through and reports what it observed. */
    private Card startupCard() {
        Card c = new Card(T.t("STARTUP AND TRAY")).withAccentBar();

        // By name, so a copy of this build without the notification-area class still opens this page and says so.
        boolean trayHere = com.dsx.core.TrayLink.availableHere();
        CheckBox closeToTray = new CheckBox(trayHere
                ? T.t("Closing the window keeps Ryxo running in the notification area")
                : T.t("Closing the window ends Ryxo: this desktop has no notification area"));
        // a tick means "this is on"; where the mechanism does not exist it must not be ticked
        closeToTray.setSelected(trayHere && ctx.settings.getBool("ui.closeToTray", true));
        Label trayStatus = new Label();
        trayStatus.getStyleClass().add("metric-note");
        trayStatus.setWrapText(true);
        trayStatus.setText(T.t("Close-to-tray takes effect from the next window close."));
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
        entry.setText(com.dsx.core.Autostart.describe());
        autostart.setOnAction(e -> {
            com.dsx.core.Autostart.Result r = autostart.isSelected()
                    ? com.dsx.core.Autostart.enable(
                            com.dsx.ui.DsxApp.desktopLayerEnabled(ctx.settings, com.dsx.core.PlatformInfo.WINDOWS)
                                    ? "--desktop-layer" : "")
                    : com.dsx.core.Autostart.disable();
            autostart.setSelected(com.dsx.core.Autostart.enabled());
            autostartNote.setText(r.message);
            entry.setText(com.dsx.core.Autostart.describe());
            if (r.ok) ctx.notifications.success("Start with system updated", r.message);
            else ctx.notifications.warn("Start with system not changed", r.message);
        });
        autostartNote.setText(T.t("Mechanism on this system: ") + com.dsx.core.Autostart.method() + ".");

        CheckBox layer = new CheckBox(T.t("Show the Ryxo desktop layer (the themed desktop behind your icons)"));
        layer.setSelected(com.dsx.ui.DsxApp.desktopLayerEnabled(ctx.settings, com.dsx.core.PlatformInfo.WINDOWS));
        Label layerNote = new Label();
        layerNote.getStyleClass().add("metric-note");
        layerNote.setWrapText(true);
        layerNote.setText(T.t("On Windows this puts the theme's own background on your desktop, behind your icons, and it starts with the app and with Windows at sign-in. While it is on, RYXO is showing its own background instead of yours; turning it off gives yours back."));
        layer.setOnAction(e -> {
            ctx.settings.set("ui.desktopLayer", layer.isSelected());
            ctx.settings.save();
            com.dsx.ui.DsxApp.applyDesktopLayer(layer.isSelected());
            // Off means the buyer's own wallpaper comes back: RYXO was showing its own while this was on.
            if (!layer.isSelected()) com.dsx.desktop.WallpaperService.restorePrevious();
            // the login command carries the flag, so the desktop is themed before anyone opens the app
            if (com.dsx.core.Autostart.enabled()) {
                com.dsx.core.Autostart.enable(layer.isSelected() ? "--desktop-layer" : "");
                entry.setText(com.dsx.core.Autostart.describe());
            }
            ctx.notifications.success("Desktop layer updated", layer.isSelected()
                    ? "The layer is on. It starts with the app and with Windows."
                    : "The layer is off and has been closed.");
        });

        CheckBox taskbar = new CheckBox(T.t("Hide the Windows taskbar while Ryxo is running"));
        taskbar.setSelected(ctx.settings.getBool("ui.hideTaskbar", false));
        Label taskbarNote = new Label();
        taskbarNote.getStyleClass().add("metric-note");
        taskbarNote.setWrapText(true);
        taskbarNote.setText(T.t("Windows only, off by default. Ryxo hides the real taskbar and a separate watchdog process "
                + "puts it back when Ryxo closes, stops answering, or you sign in again. If the watchdog cannot start, "
                + "the taskbar is not hidden at all. The Windows Start menu, the shell and the notification area are "
                + "not changed."));
        final boolean taskbarHere = taskbarAvailable();
        taskbar.setDisable(!taskbarHere);
        if (!taskbarHere) taskbarNote.setText(T.t("The taskbar feature is not in this copy of the build, so the "
                + "taskbar is not touched. Every other setting on this page works normally."));
        taskbar.setOnAction(e -> {
            ctx.settings.set("ui.hideTaskbar", taskbar.isSelected());
            ctx.settings.save();
            // The facade answers with a reason rather than throwing, so a damaged copy cannot take the page down.
            String problem;
            try {
                problem = taskbar.isSelected()
                        ? com.dsx.desktop.taskbar.TaskbarFeature.enable()
                        : com.dsx.desktop.taskbar.TaskbarFeature.disable();
            } catch (Throwable t) {
                problem = "The taskbar feature is not usable in this copy of the build.";
            }
            if (problem.isEmpty()) {
                ctx.notifications.success("Taskbar", taskbar.isSelected()
                        ? "The taskbar is hidden. A separate watchdog process puts it back if Ryxo stops or stops answering."
                        : "The Windows taskbar is showing.");
            } else {
                // Nothing was hidden, so the switch must not claim it was.
                boolean hidden;
                try {
                    hidden = com.dsx.desktop.taskbar.TaskbarFeature.isHidden();
                } catch (Throwable t) {
                    hidden = false;
                }
                taskbar.setSelected(hidden);
                ctx.settings.set("ui.hideTaskbar", hidden);
                ctx.settings.save();
                ctx.notifications.error("Taskbar", problem);
            }
        });

        // Only mechanisms this system actually has appear here. Where there is no notification area or no start-with-
        // the-system entry, the row is absent rather than shown with a disclaimer beside it.
        VBox body = new VBox(8);
        if (trayHere) body.getChildren().addAll(closeToTray, trayStatus);
        String startMethod = com.dsx.core.Autostart.method();
        if (startMethod != null && !startMethod.isBlank()) {
            if (trayHere) body.getChildren().add(new Separator());
            body.getChildren().addAll(autostart, autostartNote, entry);
        }
        body.getChildren().addAll(layer, layerNote);
        if (com.dsx.core.PlatformInfo.WINDOWS) body.getChildren().addAll(taskbar, taskbarNote);
        c.setBody(body);
        return c;
    }

    /** Whether this copy carries the taskbar classes. Never throws, whatever is missing. */
    private static boolean taskbarAvailable() {
        try {
            return com.dsx.desktop.taskbar.TaskbarFeature.available();
        } catch (Throwable t) {
            return false;
        }
    }


    /**
     * The assistant's engine, in the place the person looks for a setting.
     *
     * <p>Four things and nothing else: which engine is chosen, whether RYXO AI is connected, the disconnect that is
     * the person's to press, and the engine that would answer the next question. It writes through the same settings
     * key the assistant page reads, so the two surfaces cannot disagree.
     */
    private Card assistantCard() {
        Card c = new Card(T.t("ASSISTANT")).withAccentBar();
        Label hint = new Label(T.t("This chat answers on this machine. RYXO AI answers too when it is linked, and the built-in engines take over whenever it is closed, disconnected or unavailable."));
        hint.setWrapText(true);
        hint.getStyleClass().add("metric-note");

        Label choiceLabel = new Label(T.t("Engine choice"));
        choiceLabel.getStyleClass().add("metric-note");
        ToggleGroup modes = new ToggleGroup();
        RadioButton builtin = new RadioButton(T.t("Built-in (this machine)"));
        RadioButton linked = new RadioButton(T.t("RYXO AI (when linked)"));
        builtin.setToggleGroup(modes);
        linked.setToggleGroup(modes);
        HBox choices = new HBox(16, builtin, linked);
        choices.setAlignment(Pos.CENTER_LEFT);

        Label status = new Label();
        status.setWrapText(true);
        Label answering = new Label();
        answering.setWrapText(true);

        Button disconnect = new Button(T.t("Disconnect"));
        disconnect.getStyleClass().add("ghost-button");
        Button connect = new Button(T.t("Connect"));
        connect.getStyleClass().add("ghost-button");
        Button open = new Button(T.t("Open the assistant"));
        open.getStyleClass().add("ghost-button");
        HBox buttons = new HBox(10, disconnect, connect, open);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Runnable refresh = () -> {
            com.dsx.ai.EngineRouter r = settingsRouter();
            boolean rxyo = com.dsx.ai.AiEngine.RYXO_AI.equals(r.mode());
            if (rxyo) linked.setSelected(true); else builtin.setSelected(true);
            String link = r.linkState();
            if (link.isEmpty()) {
                status.setText(com.dsx.ai.EngineText.fmt("RYXO AI: connected ({0}).", "RYXO AI: connected ({0}).",
                        com.dsx.components.Editions.activeId()));
            } else if ("disconnected".equals(link)) {
                status.setText(T.t("RYXO AI: disconnected by you. Connect it again to use its engine here."));
            } else if ("link-unavailable".equals(link)) {
                status.setText(T.t("RYXO AI: the link is not part of this edition."));
            } else if ("not-linked".equals(link)) {
                status.setText(T.t("RYXO AI: not linked. Link it in the Integration Manager to use its engine here."));
            } else {
                status.setText(T.t("RYXO AI: the link is there but not usable right now."));
            }
            answering.setText(T.t("Answering now") + ": " + engineName(r.nextEngine()));
            disconnect.setVisible(link.isEmpty());
            disconnect.setManaged(link.isEmpty());
            connect.setVisible("disconnected".equals(link));
            connect.setManaged("disconnected".equals(link));
        };

        modes.selectedToggleProperty().addListener((obs, was, now) -> {
            if (now == null) {
                modes.selectToggle(was);
                return;
            }
            settingsRouter().setMode(now == linked ? com.dsx.ai.AiEngine.RYXO_AI : com.dsx.ai.EngineRouter.MODE_BUILTIN);
            refresh.run();
        });
        disconnect.setOnAction(e -> {
            settingsRouter().setLinkAllowed(false);
            refresh.run();
        });
        connect.setOnAction(e -> {
            settingsRouter().setLinkAllowed(true);
            refresh.run();
        });
        open.setOnAction(e -> shell.show("assistant"));

        VBox box = new VBox(8, hint, choiceLabel, choices, status, answering, buttons);
        c.setBody(box);
        refresh.run();
        return c;
    }

    private com.dsx.ai.EngineRouter settingsRouter() {
        if (settingsRouter == null) {
            settingsRouter = new com.dsx.ai.EngineRouter(ctx.settings,
                    new com.dsx.ai.DesktopActionsImpl(ctx, shell), "desktop",
                    com.dsx.components.Editions.activeId(), com.dsx.ui.DsxApp.version());
        }
        return settingsRouter;
    }

    private static String engineName(String engineId) {
        if (com.dsx.ai.AiEngine.RYXO_AI.equals(engineId)) return T.t("RYXO AI");
        if (com.dsx.ai.AiEngine.BUILTIN_MODEL.equals(engineId)) return T.t("Built-in model");
        return T.t("Built-in command engine");
    }

    /**
     * Whether effects are reduced, from the two switches that can ask for it.
     *
     * <p>Safe mode reduces effects the same way the crash path does. It used to write only ui.safeMode, so a person who
     * ticked it got the warning at startup and nothing else.
     */
    public static boolean reduceEffectsFor(boolean safeModeOn, boolean reduceBoxOn) {
        return safeModeOn || reduceBoxOn;
    }

    /**
     * Writes the flags a change of either switch produces. The source is marked "person" so a later clean run never
     * clears a switch the person set themselves - only a crash-set safe mode is cleared.
     */
    public static void writeEffectsFlags(com.dsx.core.Settings settings, boolean safeModeOn, boolean reduce) {
        settings.set("ui.reduceEffects", reduce);
        settings.set("ui.safeModeSource", safeModeOn ? "person" : "");
        // Each switch records its own source. Marking only the safe-mode one left a person who ticked "Reduce visual
        // effects" alone with nothing recorded, so the next crash claimed their choice and the clean run cleared it.
        settings.set("ui.reduceEffectsSource", reduce ? "person" : "");
    }

    private Card performanceCard() {
        Card c = new Card(T.t("PERFORMANCE AND APPEARANCE")).withAccentBar();

        CheckBox effects = new CheckBox(T.t("Reduce visual effects (disables glow and heavy shadows)"));
        effects.setSelected(ctx.themeEngine.reduceEffects());

        // Beside the switch, what turning it on actually changes and what it was measured to save. The numbers are the
        // ones this build was timed at (dashboard, skin library), not a general claim: a machine that is not this one
        // will save a different amount, and the sentence says where each figure came from.
        Label effectsNote = new Label(T.t(EFFECTS_NOTE));
        effectsNote.setWrapText(true);
        effectsNote.getStyleClass().add("metric-note");
        effectsNote.setMaxWidth(980);
        effectsNote.setPadding(new javafx.geometry.Insets(0, 0, 0, 26));

        CheckBox safe = new CheckBox(T.t("Safe mode (shows a warning at startup)"));
        safe.setSelected(ctx.settings.getBool("ui.safeMode", false));

        Runnable applyEffects = () -> {
            boolean reduce = reduceEffectsFor(safe.isSelected(), effects.isSelected());
            ctx.themeEngine.setReduceEffects(reduce);
            ctx.settings.set("ui.safeMode", safe.isSelected());
            writeEffectsFlags(ctx.settings, safe.isSelected(), reduce);
            ctx.settings.save();
            shell.refreshThemeChips(ctx.themeEngine.current());
        };
        effects.setOnAction(e -> applyEffects.run());
        safe.setOnAction(e -> {
            applyEffects.run();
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
                setText(empty || s == null ? null : s.name + " - " + T.t(s.description));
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
        intervalLabel.setText(T.t("Sampling interval: ") + ctx.settings.getInt("metrics.intervalMs", 1000) + T.t(" ms"));
        interval.valueProperty().addListener((o, a, b) -> {
            int ms = (int) Math.round(b.doubleValue() / 100.0) * 100;
            intervalLabel.setText(T.t("Sampling interval: ") + ms + T.t(" ms"));
            ctx.settings.set("metrics.intervalMs", ms);
            ctx.settings.save();
            ctx.metrics.start(ms);
        });

        // The pages that change how the product looks, and the one that connects it to RYXO AI, live here rather than
        // in the rail. They are appearance and connection settings, not places a person goes every day, and the rail
        // had grown to the point where its last entries were being pushed off the bottom of a 1080p window. The pages
        // themselves are unchanged and still reachable by name through the search box.
        javafx.scene.layout.FlowPane places = new javafx.scene.layout.FlowPane(8, 8);
        for (String id : new String[]{"themes", "themestudio", "skins", "integration", "modforge"}) {
            if (!shell.pageIds().contains(id)) continue;
            Button open = new Button(com.dsx.i18n.I18n.tr("nav." + id));
            open.getStyleClass().add("ghost-button");
            open.setId("settings-open-" + id);
            open.setOnAction(e -> shell.show(id));
            places.getChildren().add(open);
        }

        VBox box = new VBox(10, effects, effectsNote, safe, new Separator(), skinLabel, skins, intervalLabel, interval,
                new Separator(), places);
        c.setBody(box);
        return c;
    }

    /**
     * The three resource limits, set here and obeyed by the parts that spend them.
     *
     * <p>The keys are the ones the limits have always used, so a value saved before this card existed is read back
     * into the control rather than reset: the memory, download and thread limits are the same settings, moved to the
     * page a person looks at. A saved value that is not one of the offered steps is added to the list rather than
     * quietly snapped to the nearest one.
     */
    private Card resourceLimitsCard() {
        Card c = new Card(T.t("RESOURCE LIMITS")).withAccentBar();
        com.dsx.system.ResourceLimits limits = new com.dsx.system.ResourceLimits(ctx.settings);

        Label note = new Label(T.t("Two of these are obeyed: the number of threads the model runs on, and, on Linux, "
                + "the memory its process is held to. The download limit is recorded here and nothing in this build "
                + "obeys it. Each one is shown beside what this machine actually gives."));
        note.setWrapText(true);
        note.getStyleClass().add("metric-note");
        note.setMaxWidth(980);

        ComboBox<Integer> memory = new ComboBox<>();
        memory.setId("limit-memory");
        memory.getItems().addAll(0, 2048, 4096, 6144, 8192, 12288, 16384, 32768);
        // A saved number under the floor is raised once, in the file as well as on the page, so nothing keeps a value
        // that could only make the model fail to load.
        if (ctx.settings.getInt(com.dsx.system.ResourceLimits.MEMORY, 0) != limits.memoryMb()) {
            limits.setMemoryMb(limits.memoryMb());
        }
        keepSavedValue(memory, limits.memoryMb());
        memory.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Integer mb) {
                if (mb == null) return "";
                if (mb == 0) return T.t("No limit");
                return mb % 1024 == 0 ? (mb / 1024) + " GB" : mb + " MB";
            }
            @Override public Integer fromString(String s) { return 0; }
        });
        memory.setValue(limits.memoryMb());
        memory.setMaxWidth(Double.MAX_VALUE);
        memory.setOnAction(e -> {
            Integer chosen = memory.getValue();
            if (chosen != null) limits.setMemoryMb(chosen);
        });

        ComboBox<Integer> downloads = new ComboBox<>();
        downloads.setId("limit-downloads");
        downloads.getItems().addAll(1, 2, 3, 4, 5, 6, 7, 8);
        keepSavedValue(downloads, limits.downloads());
        downloads.setValue(limits.downloads());
        downloads.setMaxWidth(Double.MAX_VALUE);
        downloads.setOnAction(e -> {
            Integer chosen = downloads.getValue();
            if (chosen != null) limits.setDownloads(chosen);
        });

        ComboBox<Integer> threads = new ComboBox<>();
        threads.setId("limit-threads");
        threads.getItems().addAll(0, 2, 4, 6, 8, 12, 16, 32);
        keepSavedValue(threads, limits.threads());
        threads.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Integer n) { return n == null ? "" : (n == 0 ? T.t("Every processor") : String.valueOf(n)); }
            @Override public Integer fromString(String s) { return 0; }
        });
        threads.setValue(limits.threads());
        threads.setMaxWidth(Double.MAX_VALUE);
        threads.setOnAction(e -> {
            Integer chosen = threads.getValue();
            if (chosen != null) limits.setThreads(chosen);
        });

        // The floor, in words a person can act on: the model cannot load under it, so the control cannot hold it.
        Label floor = new Label(T.fmt("A limit under {0} MB cannot work: the model file alone is {1} MB and the program "
                + "needs room beside it. A smaller number is raised to {0} MB.",
                com.dsx.system.ResourceLimits.MEMORY_FLOOR_MB,
                (int) (com.dsx.ai.LocalModelEngine.MODEL_BYTES / (1024L * 1024L))));
        floor.setId("limit-memory-floor");
        floor.getStyleClass().add("metric-note");
        floor.setWrapText(true);
        // A wrapping label still asks for its whole sentence's width, and in Arabic that is wider than the card:
        // bounded here so it wraps inside the card instead of pushing the card past the page.
        floor.setMaxWidth(980);

        // Where the cap is real and where it is not. The limit is a Linux mechanism; the Windows equivalent is not
        // wired, and an unflattering true sentence beats a flattering one this build cannot back.
        Label platform = new Label(T.t("This limit is applied to the model's own process on Linux; on Windows the "
                + "model runs without it."));
        platform.setId("limit-memory-platform");
        platform.getStyleClass().add("metric-note");
        platform.setWrapText(true);
        platform.setMaxWidth(980);

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(8);
        Label mLabel = new Label(T.t("Memory for a model"));
        Label dLabel = new Label(T.t("Downloads at once"));
        Label tLabel = new Label(T.t("Threads for a model"));
        for (Label l : new Label[] {mLabel, dLabel, tLabel}) l.getStyleClass().add("metric-note");
        grid.add(mLabel, 0, 0);
        grid.add(memory, 1, 0);
        grid.add(dLabel, 0, 1);
        grid.add(downloads, 1, 1);
        grid.add(tLabel, 0, 2);
        grid.add(threads, 1, 2);
        GridPane.setHgrow(memory, Priority.ALWAYS);
        GridPane.setHgrow(downloads, Priority.ALWAYS);
        GridPane.setHgrow(threads, Priority.ALWAYS);

        c.setBody(new VBox(10, note, grid, floor, platform, new Separator(), LimitsTable.of(limits)));
        return c;
    }

    /** A saved value that is not one of the offered steps is offered as it is, so nothing resets on being opened. */
    private static void keepSavedValue(ComboBox<Integer> box, int saved) {
        if (!box.getItems().contains(saved)) {
            box.getItems().add(saved);
            box.getItems().sort(java.util.Comparator.naturalOrder());
        }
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
            a.setHeaderText(com.dsx.i18n.T.t("Reset settings"));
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
            com.dsx.core.FileOpener.open(p);
        } catch (Exception e) {
            ctx.notifications.warn("Cannot open folder", p.toString());
        }
    }

}
