package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.dsx.desktop.WallpaperService;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Desktop customisation. Wallpaper works through the real OS mechanism; everything else says what it cannot do. */
public final class DesktopView implements View {
    /** The answers the architect switches on, and the words the Desktop Architect card offers for them. */
    private static final String[] PURPOSE_IDS = {"Work", "Gaming", "Studio", "Media"};
    private static final String[] DENSITY_IDS = {"Calm", "Balanced", "Busy"};
    private static final String[] PALETTE_IDS = {"Warm", "Cool", "Neutral"};
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final Label currentWallpaper = new Label(T.t("-"));
    private final Label resultLabel = new Label(T.t(""));
    private final ComboBox<String> fit = new ComboBox<>();
    private Path selected;
    private Timeline rotation;
    private boolean built;
    private com.dsx.desktop.DesktopThemeSpec selectedTheme;
    /** The live desktop experience, so a colour change can be shown at once instead of after a restart. */
    private com.dsx.desktop.DesktopExperience experience;

    public DesktopView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "desktop"; }
    @Override public String title() { return "Desktop"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshCurrent();
    }

    @Override
    public void onHide() { if (rotation != null) { rotation.stop(); rotation = null; } }

    private void rebuild() {
        content.getChildren().clear();
        build();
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
        Label t = new Label(T.t("Desktop customisation"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Wallpaper changes go through the operating system's own API. Nothing here touches protected system files."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);
                // The page is the list, not a pile with a list in it. A person opens this page to change one of four things, so
        // those four are what the page is, in the order they are most often wanted: what is drawn on the desktop, which
        // theme, the taskbar, the wallpaper. Everything else lives inside the section it belongs to.
        content.getChildren().addAll(titles,
                skinsCard(),
                elementThemeCard(),
                taskbarCard(),
                wallpaperCard(),
                surfaceCard(),
                widgetsCard(),
                foldersCard(),
                rotationCard(),
                experienceCard(),
                architectCard());
    }

    /**
     * The skins, as one list. Every skin this build carries is a row: its name, and one switch that decides whether it
     * is on the desktop. One button imports another one. Nothing else lives here - a person should be able to look at
     * this list and see what they have, without opening anything.
     */
    private Card skinsCard() {
        Card c = new Card(T.t("SKINS")).withAccentBar();
        VBox box = new VBox(8);
        Label note = new Label(T.t("Each skin is a text file on this machine. Switch one on or off here; open its file in "
                + "Notepad to change what it shows."));
        note.setWrapText(true);
        note.getStyleClass().add("section-sub");

        Button importOne = new Button(T.t("Add a Rainmeter skin..."));
        importOne.getStyleClass().add("ghost-button");
        // What an import had to say, and nothing at all until there is something to say. It used to be an empty
        // Label carrying the file-picker's field style, which drew an empty bordered box under the Add button: a
        // control-shaped rectangle that looked like a control and did nothing, because there was nothing in it.
        Label report = new Label("");
        report.setWrapText(true);
        report.getStyleClass().add("metric-note");
        report.setVisible(false);
        report.setManaged(false);

        VBox rows = new VBox(4);
        java.util.List<String> shipped = java.util.List.of("clock", "system", "disks", "nowplaying",
                "minimal", "hud", "glass", "retro", "typo");
        for (String name : shipped) {
            rows.getChildren().add(skinRow(name, com.dsx.skins.DesktopSkin.tidyName(name), name));
        }
        java.nio.file.Path imported = com.dsx.core.AppPaths.root().resolve("skins").resolve("desktop").resolve("imported");
        if (java.nio.file.Files.isDirectory(imported)) {
            try (java.util.stream.Stream<java.nio.file.Path> dirs = java.nio.file.Files.list(imported)) {
                for (java.nio.file.Path dir : dirs.sorted().toList()) {
                    if (java.nio.file.Files.isRegularFile(dir.resolve("skin.ryxskin"))) {
                        rows.getChildren().add(skinRow(dir.getFileName().toString(),
                                dir.getFileName().toString(), "imported/" + dir.getFileName()));
                    }
                }
            } catch (Exception ignored) { }
        }

        importOne.setOnAction(e -> {
            javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
            fc.setTitle(T.t("A Rainmeter skin"));
            fc.getExtensionFilters().addAll(
                    new javafx.stage.FileChooser.ExtensionFilter("Rainmeter skins", "*.rmskin", "*.ini"),
                    new javafx.stage.FileChooser.ExtensionFilter(T.t("Everything"), "*.*"));
            File f = fc.showOpenDialog(shell.stage());
            if (f == null) return;
            com.dsx.skins.SkinImporter.Report r = com.dsx.skins.SkinImporter.importFile(
                    f.toPath(), com.dsx.core.AppPaths.root().resolve("skins").resolve("desktop"));
            StringBuilder text = new StringBuilder(r.summary());
            for (String w : r.written) text.append("\n").append(T.t("Imported: ")).append(w);
            for (String x : r.refused) text.append("\n").append(T.t("Not supported: ")).append(x);
            report.setText(text.toString());
            report.setVisible(true);
            report.setManaged(true);
            if (!r.written.isEmpty()) com.dsx.ui.DsxApp.refreshDesktop();
        });

        box.getChildren().addAll(note, rows, importOne, report);
        c.setBody(box);
        return c;
    }

    /** One skin as one row: its name and the switch that puts it on the desktop. */
    private Node skinRow(String key, String label, String settingName) {
        Label name = new Label(label);
        name.getStyleClass().add("folder-name");
        CheckBox on = new CheckBox("");
        on.setSelected(ctx.settings.getBool("desktop.skin." + settingName + ".on", true));
        on.selectedProperty().addListener((o, was, now) -> {
            ctx.settings.set("desktop.skin." + settingName + ".on", now);
            ctx.settings.save();
            com.dsx.ui.DsxApp.refreshDesktop();
        });
        javafx.scene.layout.Region gap = new javafx.scene.layout.Region();
        javafx.scene.layout.HBox.setHgrow(gap, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10, name, gap, on);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("skin-row");
        return row;
    }

    /**
     * The taskbar switch. Two separate switches, because they are separate things: the clock's format, and the look
     * Windows lets a program set. Each is written into the user's own profile through the keys Windows itself uses,
     * announced the way Settings announces it, and undone exactly when it is switched off - and the card says plainly
     * where that stops, because a taskbar that Windows does not offer is a taskbar this does not draw.
     *
     * <p>Every change is on probation. It is applied, then a ten-second countdown runs with a button to keep it; if
     * the person does not press it, the values that were there before that change go back by themselves. A crash in
     * the middle of the countdown is covered too: the marker that says a change is waiting is written before anything
     * changes, so the next start puts the old look back.
     */
    private Card taskbarCard() {
        Card c = new Card(T.t("TASKBAR")).withAccentBar();
        VBox box = new VBox(10);

        Label note = new Label(T.t("Two switches, both reversible. They change settings Windows already has: the clock's "
                + "format, and the taskbar's transparency, size, alignment and light or dark colour. What they cannot do: "
                + "repaint single buttons or give the taskbar a shape Windows does not offer - that needs a program that "
                + "injects code into Explorer, which this is not. Every change asks you to keep it: ten seconds after it "
                + "is applied it goes back on its own unless you press the button."));
        note.setWrapText(true);
        note.getStyleClass().add("section-sub");

        Label report = new Label("");
        report.setWrapText(true);
        report.getStyleClass().add("picker-value");
        // The same leftover as the skins card had: a status line styled as a field, drawn as an empty bordered box at
        // the end of the card while there was nothing to report. It appears when there is something to say and takes
        // no room before that.
        report.setVisible(false);
        report.setManaged(false);
        report.textProperty().addListener((o, was, now) -> {
            boolean has = now != null && !now.isBlank();
            report.setVisible(has);
            report.setManaged(has);
        });

        boolean canDo = com.dsx.win.WindowsTuning.available();

        // ---- the countdown that every change runs under
        Label countdown = new Label("");
        countdown.getStyleClass().add("picker-value");
        Button keep = new Button(T.t("Keep it as it is"));
        keep.getStyleClass().add("ghost-button");
        HBox keepBar = new HBox(12, countdown, keep);
        keepBar.setAlignment(Pos.CENTER_LEFT);
        keepBar.setVisible(false);
        keepBar.setManaged(false);
        final int[] left = {0};
        final Timeline[] tick = new Timeline[1];

        // ---- the clock's format
        Label clockHead = new Label(T.t("The Windows clock"));
        clockHead.getStyleClass().add("section-title");
        CheckBox clockOn = new CheckBox(T.t("Format the Windows clock"));
        clockOn.setSelected(ctx.settings.getBool("windows.taskbar.clock.enabled", false));
        clockOn.setDisable(!canDo);
        ComboBox<String> format = new ComboBox<>();
        String[][] formats = com.dsx.win.WindowsTuning.clockFormats();
        for (String[] f : formats) format.getItems().add(f[0] + "   " + f[1]);
        String current = ctx.settings.getString("windows.taskbar.clock.format", formats[0][0]);
        for (int i = 0; i < formats.length; i++) if (formats[i][0].equals(current)) format.getSelectionModel().select(i);
        if (format.getSelectionModel().isEmpty()) format.getSelectionModel().select(0);
        format.setPrefWidth(280);
        format.setDisable(!canDo);
        Label clockNow = new Label(T.t("Windows shows the clock as: {0}")
                .replace("{0}", canDo ? com.dsx.win.WindowsTuning.clockFormat() : "-"));
        clockNow.getStyleClass().add("picker-value");

        // ---- the taskbar's look
        Label lookHead = new Label(T.t("The taskbar itself"));
        lookHead.getStyleClass().add("section-title");
        CheckBox lookOn = new CheckBox(T.t("Apply these taskbar settings"));
        lookOn.setSelected(ctx.settings.getBool("windows.taskbar.look.enabled", false));
        lookOn.setDisable(!canDo);
        CheckBox transparency = new CheckBox(T.t("Translucent taskbar"));
        transparency.setSelected(ctx.settings.getBool("windows.taskbar.look.transparency", true));
        CheckBox dark = new CheckBox(T.t("Dark taskbar"));
        dark.setSelected(ctx.settings.getBool("windows.taskbar.look.dark", true));
        ComboBox<String> size = new ComboBox<>();
        size.getItems().addAll(T.t("Small"), T.t("Medium"), T.t("Large"));
        size.getSelectionModel().select(Math.max(0, Math.min(2, ctx.settings.getInt("windows.taskbar.look.size", 1))));
        size.setPrefWidth(140);
        ComboBox<String> align = new ComboBox<>();
        align.getItems().addAll(T.t("Center"), T.t("Left"));
        align.getSelectionModel().select("left".equals(ctx.settings.getString("windows.taskbar.look.alignment", "center")) ? 1 : 0);
        align.setPrefWidth(140);
        for (Node n : new Node[]{transparency, dark, size, align}) n.setDisable(!canDo);

        // Undoing everything this change did, and putting the switches back where they now really are.
        Runnable undo = () -> {
            com.dsx.win.WindowsTuning.revertPending();
            clockOn.setSelected(false);
            lookOn.setSelected(false);
            ctx.settings.set("windows.taskbar.clock.enabled", false);
            ctx.settings.set("windows.taskbar.look.enabled", false);
            ctx.settings.save();
            report.setText(T.t("Nothing was kept, so the previous look is back."));
            clockNow.setText(T.t("Windows shows the clock as: {0}").replace("{0}",
                    canDo ? com.dsx.win.WindowsTuning.clockFormat() : "-"));
        };

        Runnable stopCountdown = () -> {
            if (tick[0] != null) tick[0].stop();
            keepBar.setVisible(false);
            keepBar.setManaged(false);
        };

        Runnable startCountdown = () -> {
            stopCountdown.run();
            left[0] = 10;
            countdown.setText(T.t("Going back to the previous look in {0} seconds unless you keep this.")
                    .replace("{0}", String.valueOf(left[0])));
            keepBar.setVisible(true);
            keepBar.setManaged(true);
            tick[0] = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
                left[0]--;
                if (left[0] <= 0) {
                    stopCountdown.run();
                    undo.run();
                } else {
                    countdown.setText(T.t("Going back to the previous look in {0} seconds unless you keep this.")
                            .replace("{0}", String.valueOf(left[0])));
                }
            }));
            tick[0].setCycleCount(Timeline.INDEFINITE);
            tick[0].play();
            ctx.notifications.add(com.dsx.core.Notifications.Kind.WARN, T.t("Keep this change?"),
                    T.t("Going back to the previous look in {0} seconds unless you keep this.").replace("{0}", "10"),
                    () -> left[0] > 0
                            ? T.t("Going back to the previous look in {0} seconds unless you keep this.")
                                    .replace("{0}", String.valueOf(left[0]))
                            : T.t("The previous look is back."));
        };

        keep.setOnAction(e -> {
            com.dsx.win.WindowsTuning.confirm();
            stopCountdown.run();
            report.setText(T.t("Kept. This is the look now."));
        });

        Runnable applyClock = () -> {
            int i = format.getSelectionModel().getSelectedIndex();
            String pattern = formats[Math.max(0, Math.min(formats.length - 1, i))][0];
            ctx.settings.set("windows.taskbar.clock.format", pattern);
            ctx.settings.save();
            if (clockOn.isSelected()) {
                String problem = com.dsx.win.WindowsTuning.setClockFormat(pattern);
                if (problem.isEmpty()) {
                    report.setText(T.t("The clock now uses {0}. Windows redraws it within a second; if it does not, "
                            + "signing out and back in makes it read the new format.").replace("{0}", pattern));
                    clockNow.setText(T.t("Windows shows the clock as: {0}").replace("{0}", pattern));
                    startCountdown.run();
                } else {
                    clockOn.setSelected(false);
                    ctx.settings.set("windows.taskbar.clock.enabled", false);
                    ctx.settings.save();
                    report.setText(T.t("Windows did not accept the clock format: {0}").replace("{0}", problem));
                }
            } else {
                stopCountdown.run();
                com.dsx.win.WindowsTuning.clearClockFormat();
                report.setText(T.t("The clock is back to its own format."));
                clockNow.setText(T.t("Windows shows the clock as: {0}").replace("{0}",
                        canDo ? com.dsx.win.WindowsTuning.clockFormat() : "-"));
            }
        };
        clockOn.setOnAction(e -> {
            ctx.settings.set("windows.taskbar.clock.enabled", clockOn.isSelected());
            ctx.settings.save();
            applyClock.run();
        });
        format.setOnAction(e -> applyClock.run());

        Runnable applyLook = () -> {
            ctx.settings.set("windows.taskbar.look.transparency", transparency.isSelected());
            ctx.settings.set("windows.taskbar.look.dark", dark.isSelected());
            ctx.settings.set("windows.taskbar.look.size", size.getSelectionModel().getSelectedIndex());
            ctx.settings.set("windows.taskbar.look.alignment",
                    align.getSelectionModel().getSelectedIndex() == 1 ? "left" : "center");
            ctx.settings.save();
            if (lookOn.isSelected()) {
                String problem = com.dsx.win.WindowsTuning.setTaskbar(transparency.isSelected(),
                        size.getSelectionModel().getSelectedIndex(),
                        align.getSelectionModel().getSelectedIndex() == 1 ? "left" : "center", dark.isSelected());
                if (problem.isEmpty()) {
                    report.setText(T.t("The taskbar settings are applied. Windows may take a moment, and a sign-out "
                            + "guarantees it."));
                    startCountdown.run();
                } else {
                    lookOn.setSelected(false);
                    ctx.settings.set("windows.taskbar.look.enabled", false);
                    ctx.settings.save();
                    report.setText(T.t("Windows did not accept the taskbar settings: {0}").replace("{0}", problem));
                }
            } else {
                stopCountdown.run();
                com.dsx.win.WindowsTuning.clearTaskbar();
                report.setText(T.t("Every taskbar value is back to what it was before."));
            }
        };
        lookOn.setOnAction(e -> {
            ctx.settings.set("windows.taskbar.look.enabled", lookOn.isSelected());
            ctx.settings.save();
            applyLook.run();
        });
        transparency.setOnAction(e -> applyLook.run());
        dark.setOnAction(e -> applyLook.run());
        size.setOnAction(e -> applyLook.run());
        align.setOnAction(e -> applyLook.run());

        FlowPane lookRow = new FlowPane(12, 8, transparency, dark, size, align);
        box.getChildren().addAll(note, keepBar, clockHead, clockOn, format, clockNow,
                new Separator(), lookHead, lookOn, lookRow, report);
        if (!canDo) {
            Label off = new Label(T.t("These are Windows settings, so on this machine the switch stays off."));
            off.getStyleClass().add("picker-value");
            box.getChildren().add(off);
        }
        c.setBody(box);
        return c;
    }

    /**
     * The folders this machine actually has, drawn as tiles a skin can restyle. Only folders that exist are
     * listed: nothing is invented to fill the row, and a machine with none says so.
     */
    private Card foldersCard() {
        Card c = new Card(T.t("FOLDERS")).withAccentBar();
        FlowPane row = new FlowPane(10, 10);
        String home = System.getProperty("user.home", "");
        java.util.List<java.nio.file.Path> dirs = new java.util.ArrayList<>();
        String[] standard = {"Desktop", "Documents", "Downloads", "Pictures", "Music", "Videos"};
        for (String name : standard) {
            java.nio.file.Path p = java.nio.file.Paths.get(home, name);
            if (java.nio.file.Files.isDirectory(p)) dirs.add(p);
        }
        // then whatever folders this machine actually has, so the row is never empty on a home without the
        // standard set; nothing is invented and only real directories are listed
        try (java.nio.file.DirectoryStream<java.nio.file.Path> ds = java.nio.file.Files.newDirectoryStream(
                java.nio.file.Paths.get(home), p -> java.nio.file.Files.isDirectory(p)
                        && !p.getFileName().toString().startsWith("."))) {
            java.util.List<java.nio.file.Path> rest = new java.util.ArrayList<>();
            for (java.nio.file.Path p : ds) if (!dirs.contains(p)) rest.add(p);
            rest.sort(java.util.Comparator.comparing(p -> p.getFileName().toString()));
            for (java.nio.file.Path p : rest) {
                if (dirs.size() >= 6) break;
                dirs.add(p);
            }
        } catch (Exception ignored) { }
        int found = 0;
        for (java.nio.file.Path p : dirs) {
            found++;
            Label glyph = new Label("\u25A0");
            glyph.getStyleClass().add("folder-glyph");
            Label name = new Label(p.getFileName().toString());
            name.getStyleClass().add("folder-name");
            Label where = new Label(p.toString());
            where.getStyleClass().add("folder-path");
            where.setMaxWidth(150);
            VBox tile = new VBox(3, glyph, name, where);
            tile.getStyleClass().add("folder-tile");
            tile.setPrefWidth(150);
            tile.setPadding(new Insets(10));
            final java.nio.file.Path target = p;
            tile.setOnMouseClicked(e -> {
                try {
                    com.dsx.core.FileOpener.open(target);
                    ctx.notifications.info(T.t("Folder opened"), target.toString());
                } catch (Exception ex) {
                    ctx.notifications.warn(T.t("Could not open the folder"), target + " - " + com.dsx.core.Log.describe(ex));
                }
            });
            row.getChildren().add(tile);
        }
        if (found == 0) {
            Label none = new Label(T.t("No standard folders were found in your home directory."));
            none.getStyleClass().add("metric-note");
            row.getChildren().add(none);
        }
        c.setBody(row);
        return c;
    }


    /**
     * The desktop experience layer: one theme built for real, with its own wallpaper, clock, widgets, dock, media
     * player and visualizer. Everything on it is live, and anything the machine cannot supply says so.
     */

    /**
     * The architect: a few answers in, a composed desktop out, with the reason behind each part.
     *
     * <p>The rules live in {@link com.dsx.desktop.DesktopArchitect} and are checked headlessly. This card says in its
     * own words that it is rules and not a model, because a desktop that arrived from nowhere would be a claim nobody
     * could check.
     */

    /** Writes a node to a PNG after layout, without needing the JavaFX Swing bridge. */
    private void captureNodeLater(javafx.scene.Node node, String path) {
        captureNodeLater(() -> node, path);
    }

    /**
     * Resolves the node when the capture fires rather than when it is scheduled. A card rebuilt after a theme change is
     * a different node, and capturing the one from before the change wrote an empty card.
     */
    private void captureNodeLater(java.util.function.Supplier<javafx.scene.Node> source, String path) {
        // the widgets show live readings: give the sampler a few seconds so the capture carries real numbers
        javafx.animation.PauseTransition wait = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(4));
        wait.setOnFinished(t -> javafx.application.Platform.runLater(() -> {
            javafx.scene.Node node = source.get();
            if (node == null) {
                com.dsx.core.Log.warn("desktop capture skipped, no node: " + path);
                return;
            }
            try {
                // the elements are drawn for a dark desktop: give the capture the desktop's own fill, not transparency
                javafx.scene.SnapshotParameters params = new javafx.scene.SnapshotParameters();
                String fill = com.dsx.core.BuildFlags.testProperty("dsx.captureFill", "#0B1220");
                try {
                    params.setFill(javafx.scene.paint.Color.web(fill));
                } catch (Exception ignored) {
                    params.setFill(javafx.scene.paint.Color.web("#0B1220"));
                }
                // -Ddsx.captureScale=2 renders the element again at twice its size, so the site shows crisp text
                // rather than a small bitmap stretched by the browser.
                double scale = 1;
                try { scale = Double.parseDouble(com.dsx.core.BuildFlags.testProperty("dsx.captureScale", "1")); } catch (Exception ignored) { }
                if (scale > 1) params.setTransform(new javafx.scene.transform.Scale(scale, scale));
                javafx.scene.image.WritableImage img = node.snapshot(params, null);
                int w = (int) Math.round(img.getWidth());
                int h = (int) Math.round(img.getHeight());
                java.awt.image.BufferedImage out =
                        new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                javafx.scene.image.PixelReader reader = img.getPixelReader();
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) out.setRGB(x, y, reader.getArgb(x, y));
                }
                javax.imageio.ImageIO.write(out, "png", new java.io.File(path));
                com.dsx.core.Log.info("desktop capture written: " + path + " " + w + "x" + h);
            } catch (Exception e) {
                com.dsx.core.Log.warn("desktop capture failed: " + e.getMessage());
            }
        }));
        wait.play();
    }

    private Card architectCard() {
        Card card = new Card(T.t("Desktop Architect")).withAccentBar();
        Label statement = new Label(T.t(com.dsx.desktop.DesktopArchitect.statement()));
        statement.setWrapText(true);
        statement.getStyleClass().add("metric-note");

        javafx.scene.control.ComboBox<String> purpose = new javafx.scene.control.ComboBox<>();
        // The three lists show translated words and the plan still reads the English answer, by position: the answer
        // is what the architect switches on, so a translated label must never reach it.
        for (String id : PURPOSE_IDS) purpose.getItems().add(T.t(id));
        purpose.getSelectionModel().select(0);
        javafx.scene.control.ComboBox<String> density = new javafx.scene.control.ComboBox<>();
        for (String id : DENSITY_IDS) density.getItems().add(T.t(id));
        density.getSelectionModel().select(1);
        javafx.scene.control.ComboBox<String> palette = new javafx.scene.control.ComboBox<>();
        for (String id : PALETTE_IDS) palette.getItems().add(T.t(id));
        palette.getSelectionModel().select(2);
        javafx.scene.control.CheckBox night = new javafx.scene.control.CheckBox(T.t("Mostly used at night"));
        night.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(10,
                new Label(T.t("Mostly for")), purpose,
                new Label(T.t("Screen")), density,
                new Label(T.t("Light")), palette,
                night);
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Label result = new Label(T.t("Nothing designed yet."));
        result.setWrapText(true);
        result.getStyleClass().add("metric-note");
        VBox reasons = new VBox(3);
        final com.dsx.desktop.DesktopArchitect.Plan[] plan = {null};

        javafx.scene.control.Button apply = new javafx.scene.control.Button(T.t("Apply this theme"));
        // Nothing to apply until the questions above have been answered, so the button says so by being unavailable:
        // it used to be pressable from the first moment, and pressing it before "Design my desktop" wrote nothing and
        // changed nothing - a control that looks live and is not.
        apply.setDisable(true);
        javafx.scene.control.Button design = new javafx.scene.control.Button(T.t("Design my desktop"));
        design.setOnAction(e -> {
            com.dsx.desktop.DesktopArchitect.Answers a = new com.dsx.desktop.DesktopArchitect.Answers(
                    com.dsx.desktop.DesktopArchitect.Purpose.valueOf(PURPOSE_IDS[Math.max(0, purpose.getSelectionModel().getSelectedIndex())].toUpperCase(java.util.Locale.ROOT)),
                    com.dsx.desktop.DesktopArchitect.Density.valueOf(DENSITY_IDS[Math.max(0, density.getSelectionModel().getSelectedIndex())].toUpperCase(java.util.Locale.ROOT)),
                    com.dsx.desktop.DesktopArchitect.Palette.valueOf(PALETTE_IDS[Math.max(0, palette.getSelectionModel().getSelectedIndex())].toUpperCase(java.util.Locale.ROOT)),
                    night.isSelected());
            plan[0] = com.dsx.desktop.DesktopArchitect.design(a);
            apply.setDisable(plan[0] == null);
            result.setText(plan[0].summary);
            reasons.getChildren().clear();
            for (String r : plan[0].reasons) {
                Label l = new Label("· " + T.t(r));
                l.setWrapText(true);
                l.getStyleClass().add("metric-note");
                reasons.getChildren().add(l);
            }
        });

        apply.setOnAction(e -> {
            if (plan[0] == null) {
                result.setText(T.t("Design the desktop first, so you can see what would be applied."));
                return;
            }
            ctx.settings.set("desktop.experience.theme", plan[0].themeKey);
            ctx.settings.set("desktop.iconLayout", plan[0].layout);
            ctx.settings.save();
            rebuild();
            com.dsx.ui.DsxApp.applyDesktopTheme(plan[0].themeKey);
        });

        javafx.scene.layout.HBox actions = new javafx.scene.layout.HBox(8, design, apply);
        actions.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        card.setBody(new VBox(10, statement, row, actions, result, reasons));

        // capture hook: -Ddsx.architect=purpose,density,palette,night designs once so a snapshot shows a real plan
        String auto = com.dsx.core.BuildFlags.testProperty("dsx.architect", "");
        if (!auto.isBlank()) {
            String[] f = auto.split(",");
            if (f.length >= 3) {
                purpose.setValue(f[0]);
                density.setValue(f[1]);
                palette.setValue(f[2]);
                night.setSelected(f.length > 3 && "night".equalsIgnoreCase(f[3].trim()));
                design.fire();
            }
        }
        return card;
    }

    /**
     * A theme's name in the script of the interface, never both at once.
     *
     * <p>The list used to read "01 - Neon Horizon / ألف المساء" on an English page. Those are not one name in two
     * scripts, they are two different names, so a reader on an English page was shown a name the theme is not called
     * in their language at all. An Arabic page reads the Arabic name; every other page reads its own.
     */
    private static String themeName(com.dsx.desktop.DesktopThemeSpec t) {
        boolean arabic = com.dsx.i18n.I18n.rtl() && t.nameAr != null && !t.nameAr.isBlank();
        // The name alone, no catalogue number. The number and its dash are a left-to-right run in a line that may run
        // the other way, and on the Arabic page the row rendered as "01أفق النيون -": the digits glued to the name and
        // the dash stranded at the far side. An isolate character kept the order and drew a box in this font. The
        // number is a catalogue index, nothing reads it back - the selection is by position - and the Themes page
        // still numbers every theme where a number is what a person is looking at. Measured on the rendered page,
        // both directions, rather than reasoned about.
        return arabic ? t.nameAr : t.nameEn;
    }

    private Card experienceCard() {
        Card card = new Card(T.t("DESKTOP EXPERIENCE")).withAccentBar();
        java.util.List<com.dsx.desktop.DesktopThemeSpec> themes = com.dsx.desktop.DesktopThemes.ALL;
        if (themes.isEmpty()) {
            card.setBody(new Label(T.t("No desktop theme is implemented in this build.")));
            return card;
        }
        experience = new com.dsx.desktop.DesktopExperience(ctx, shell);
        javafx.scene.layout.StackPane holder = new javafx.scene.layout.StackPane(experience);
        // capture hook: -Ddsx.captureExperience=<file.png> writes this desktop node as it is rendered
        String capturePath = com.dsx.core.BuildFlags.testProperty("dsx.captureExperience", "");
        if (!capturePath.isBlank()) captureNodeLater(holder, capturePath);
        // -Ddsx.captureElements=<dir> writes the real elements the site gallery shows, each named for the page
        String elementDir = com.dsx.core.BuildFlags.testProperty("dsx.captureElements", "");
        if (!elementDir.isBlank()) {
            captureNodeLater(experience.dockNode(), elementDir + "/desk-dock.png");
            captureNodeLater(experience.clockNode(), elementDir + "/desk-clock.png");
            captureNodeLater(() -> experience.mediaNode(), elementDir + "/desk-media-card.png");
        }
        holder.setPrefHeight(660);
        holder.setMinHeight(620);
        holder.setMaxWidth(Double.MAX_VALUE);
        // The experience sizes itself from its wallpaper image unless the holder owns its size, and at the image's
        // native 2560x1440 it laid out far outside the card: the visible pane was a translated slice of it and the
        // wallpaper's own bottom edge showed below the frame. The holder's width and height are the truth now.
        experience.setMinSize(0, 0);
        experience.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        experience.prefWidthProperty().bind(holder.widthProperty());
        experience.prefHeightProperty().bind(holder.heightProperty());
        // The experience layer may not paint outside this holder. It did not fix the block reported under theme
        // 287 (that one survived this clip), so it stays as hardening and not as the fix.
        javafx.scene.shape.Rectangle holderClip = new javafx.scene.shape.Rectangle();
        holderClip.widthProperty().bind(holder.widthProperty());
        holderClip.heightProperty().bind(holder.heightProperty());
        holder.setClip(holderClip);

        // A developer switch for captures, read only in a test build: a stray -D must not replace the theme the person
        // chose, which is the same silent replacement the migration work removed from the other path.
        String wanted = com.dsx.core.BuildFlags.ownProperty("dsx.deskTheme",
                ctx.settings.getString("desktop.experience.theme", ""));
        int index = 0;
        for (int i = 0; i < themes.size(); i++) if (themes.get(i).key().equals(wanted) || String.valueOf(themes.get(i).number).equals(wanted)) index = i;
        // a theme chosen for this screen on the Screens page wins over the desktop-wide setting
        java.util.List<String> themeKeys = new java.util.ArrayList<>();
        java.util.List<Integer> themeNumbers = new java.util.ArrayList<>();
        for (com.dsx.desktop.DesktopThemeSpec t : themes) { themeKeys.add(t.key()); themeNumbers.add(t.number); }
        int fromScreen = com.dsx.display.ScreenTheme.indexFor(
                com.dsx.display.ScreenTheme.savedThemeFor(com.dsx.core.AppPaths.root().resolve("monitors.conf"),
                        0, 0, com.dsx.display.ScreenTheme::toolkitScreens),
                themeKeys, themeNumbers);
        if (fromScreen >= 0) index = fromScreen;
        selectedTheme = themes.get(index);
        experience.setTheme(themes.get(index));

        // The dwarf theme carries two axes inside itself: how the dwarfs are made and the place they are in. They are
        // shown only while that theme is the one on the desktop, because the publisher asked for the control to live
        // in this theme's options rather than be spread across the other 299.
        javafx.scene.control.ComboBox<String> look = new javafx.scene.control.ComboBox<>();
        look.getItems().addAll(com.dsx.desktop.DwarfOptions.APPEARANCES);
        javafx.scene.control.ComboBox<String> place = new javafx.scene.control.ComboBox<>();
        place.getItems().addAll(com.dsx.desktop.DwarfOptions.ENVIRONMENTS);
        look.getSelectionModel().select(Math.max(0, Math.min(com.dsx.desktop.DwarfOptions.APPEARANCES.length - 1,
                ctx.settings.getInt("desktop.dwarf.appearance", 0))));
        place.getSelectionModel().select(Math.max(0, Math.min(com.dsx.desktop.DwarfOptions.ENVIRONMENTS.length - 1,
                ctx.settings.getInt("desktop.dwarf.environment", 0))));
        com.dsx.desktop.DwarfOptions.set(look.getSelectionModel().getSelectedIndex(),
                place.getSelectionModel().getSelectedIndex());
        javafx.scene.control.Label lookLabel = new javafx.scene.control.Label(T.t("Dwarfs"));
        javafx.scene.control.Label placeLabel = new javafx.scene.control.Label(T.t("Place"));
        javafx.scene.layout.HBox dwarfRow = new javafx.scene.layout.HBox(10, lookLabel, look, placeLabel, place);
        dwarfRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        dwarfRow.getStyleClass().add("metric-note");
        java.util.function.IntConsumer showDwarfOptions = themeNumber -> {
            boolean isDwarfs = themeNumber == 290;
            dwarfRow.setVisible(isDwarfs);
            dwarfRow.setManaged(isDwarfs);
        };
        showDwarfOptions.accept(themes.get(index).number);

        // ---- this theme's own picture as the Windows wallpaper: optional, and on probation like the taskbar switches.
        // The theme already carries a picture of its own, so this needs no photographs from anywhere else: the switch
        // puts that picture on the real desktop, and the person's own wallpaper is written down first and handed back
        // in one press - or by itself, ten seconds later, if the change is not kept.
        CheckBox perTheme = new CheckBox(T.t("Also put this theme's picture on the Windows wallpaper"));
        perTheme.setSelected(ctx.settings.getBool("desktop.wallpaper.perTheme", false));
        boolean wallOk = com.dsx.desktop.WallpaperService.supported();
        perTheme.setDisable(!wallOk);
        Button putBack = new Button(T.t("Put my wallpaper back"));
        putBack.getStyleClass().add("ghost-button");
        putBack.setMinWidth(Region.USE_PREF_SIZE);
        putBack.setDisable(!com.dsx.desktop.WallpaperService.owed());
        Label wallReport = new Label("");
        wallReport.setWrapText(true);
        wallReport.getStyleClass().add("metric-note");
        wallReport.setVisible(false);
        wallReport.setManaged(false);
        Label wallCountdown = new Label("");
        wallCountdown.getStyleClass().add("picker-value");
        Button wallKeep = new Button(T.t("Keep this wallpaper"));
        wallKeep.getStyleClass().add("ghost-button");
        HBox wallKeepBar = new HBox(12, wallCountdown, wallKeep);
        wallKeepBar.setAlignment(Pos.CENTER_LEFT);
        wallKeepBar.setVisible(false);
        wallKeepBar.setManaged(false);
        HBox wallRow = new HBox(12, perTheme, putBack);
        wallRow.setAlignment(Pos.CENTER_LEFT);
        java.util.function.Consumer<String> wallSay = text -> {
            wallReport.setText(text);
            boolean has = text != null && !text.isBlank();
            wallReport.setVisible(has);
            wallReport.setManaged(has);
        };
        final int[] wallLeft = {0};
        final Timeline[] wallTick = new Timeline[1];
        Runnable stopWallCountdown = () -> {
            if (wallTick[0] != null) wallTick[0].stop();
            wallKeepBar.setVisible(false);
            wallKeepBar.setManaged(false);
        };
        Runnable wallUndo = () -> {
            com.dsx.desktop.WallpaperService.revertPending();
            stopWallCountdown.run();
            putBack.setDisable(!com.dsx.desktop.WallpaperService.owed());
            wallSay.accept(T.t("Your own wallpaper is back."));
        };
        wallKeep.setOnAction(e -> {
            com.dsx.desktop.WallpaperService.confirmPending();
            stopWallCountdown.run();
            putBack.setDisable(false);
            wallSay.accept(T.t("Kept. The wallpaper stays this theme's picture until you put yours back."));
        });
        putBack.setOnAction(e -> {
            com.dsx.desktop.WallpaperService.Result r = com.dsx.desktop.WallpaperService.restorePrevious();
            stopWallCountdown.run();
            putBack.setDisable(!com.dsx.desktop.WallpaperService.owed());
            wallSay.accept(r.message);
        });
        Runnable wallStart = () -> {
            stopWallCountdown.run();
            wallLeft[0] = 10;
            wallCountdown.setText(T.t("Going back to your own wallpaper in {0} seconds unless you keep this.")
                    .replace("{0}", String.valueOf(wallLeft[0])));
            wallKeepBar.setVisible(true);
            wallKeepBar.setManaged(true);
            wallTick[0] = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
                wallLeft[0]--;
                if (wallLeft[0] <= 0) {
                    wallUndo.run();
                } else {
                    wallCountdown.setText(T.t("Going back to your own wallpaper in {0} seconds unless you keep this.")
                            .replace("{0}", String.valueOf(wallLeft[0])));
                }
            }));
            wallTick[0].setCycleCount(Timeline.INDEFINITE);
            wallTick[0].play();
        };
        java.util.function.Consumer<com.dsx.desktop.DesktopThemeSpec> onTheme = t -> {
            ctx.settings.set("desktop.wallpaper.perTheme", perTheme.isSelected());
            ctx.settings.save();
            if (!perTheme.isSelected() || !wallOk) return;
            java.nio.file.Path picture = com.dsx.desktop.WallpaperService.themeBackground(t.key());
            if (picture == null || !java.nio.file.Files.isRegularFile(picture)) {
                wallSay.accept(T.t("This theme carries no picture of its own, so the wallpaper was left alone."));
                return;
            }
            // The marker is written before the change, so a session that ends in the middle of the countdown still
            // puts the person's own wallpaper back on the next start.
            com.dsx.desktop.WallpaperService.markPending();
            com.dsx.desktop.WallpaperService.Result r = com.dsx.desktop.WallpaperService.takeOwnership(
                    picture, ctx.settings.getString("desktop.wallpaper.fit", "fill"));
            if (!r.ok) {
                com.dsx.desktop.WallpaperService.confirmPending();
                wallSay.accept(r.message);
                return;
            }
            putBack.setDisable(false);
            wallSay.accept(T.t("The wallpaper now shows this theme's picture."));
            wallStart.run();
        };

        // The themes, as one list: one row per theme with one action on it, the same shape the skins have above. A
        // dropdown holding three hundred names is a list nobody can read through; a row each is a list a person can
        // read down, and the row that is already on the desktop says so instead of offering to do it again.
        final int[] appliedIndex = {index};
        javafx.scene.control.ListView<com.dsx.desktop.DesktopThemeSpec> themeList = new javafx.scene.control.ListView<>();
        themeList.getStyleClass().add("theme-list");
        themeList.setAccessibleText(T.t("Desktop theme"));
        themeList.getItems().setAll(themes);
        themeList.setFixedCellSize(34);
        themeList.setPrefHeight(340);
        themeList.setMinHeight(240);
        themeList.setCellFactory(v -> themeRow(themeList, appliedIndex, showDwarfOptions, onTheme));
        themeList.getSelectionModel().select(index);
        themeList.scrollTo(index);

        Runnable refreshAfterDwarf = () -> {
            boolean chosen = com.dsx.desktop.DwarfOptions.appearance() != ctx.settings.getInt("desktop.dwarf.appearance", -1)
                    || com.dsx.desktop.DwarfOptions.environment() != ctx.settings.getInt("desktop.dwarf.environment", -1);
            ctx.settings.set("desktop.dwarf.appearance", com.dsx.desktop.DwarfOptions.appearance());
            ctx.settings.set("desktop.dwarf.environment", com.dsx.desktop.DwarfOptions.environment());
            ctx.settings.save();
            if (appliedIndex[0] >= 0 && appliedIndex[0] < themes.size()) {
                selectedTheme = themes.get(appliedIndex[0]);
                experience.setTheme(selectedTheme);
            }
            if (chosen) com.dsx.ui.DsxApp.refreshDesktop();
        };
        look.setOnAction(e -> {
            com.dsx.desktop.DwarfOptions.set(look.getSelectionModel().getSelectedIndex(),
                    place.getSelectionModel().getSelectedIndex());
            refreshAfterDwarf.run();
        });
        place.setOnAction(e -> {
            com.dsx.desktop.DwarfOptions.set(look.getSelectionModel().getSelectedIndex(),
                    place.getSelectionModel().getSelectedIndex());
            refreshAfterDwarf.run();
        });

        javafx.scene.Node note = com.dsx.ui.WrappedText.of(T.t(
                "This is the desktop theme itself, not the application skin: its wallpaper, clock, widgets, dock and "
                + "media player. The clock reads the system time, the calendar real dates, the meters the same sampler "
                + "as the dashboard, the player the media session this machine exposes, and the visualizer a real "
                + "recording of the output."), 60, 5, "section-sub");
        javafx.scene.layout.VBox body = new javafx.scene.layout.VBox(10, holder, dwarfRow, wallRow, wallKeepBar, wallReport, themeList, note);
        card.setBody(body);
        return card;
    }

    /**
     * One desktop theme as one row: its name, and the one action that puts it on the desktop. The row already on the
     * desktop says so in words rather than offering the same action again, so the list always shows which one it is.
     */
    private javafx.scene.control.ListCell<com.dsx.desktop.DesktopThemeSpec> themeRow(
            javafx.scene.control.ListView<com.dsx.desktop.DesktopThemeSpec> list,
            int[] appliedIndex,
            java.util.function.IntConsumer onApplied,
            java.util.function.Consumer<com.dsx.desktop.DesktopThemeSpec> onTheme) {
        return new javafx.scene.control.ListCell<>() {
            private final Label name = new Label();
            private final Label chip = new Label(T.t("Applied"));
            private final Button apply = new Button(T.t("Apply"));
            // Two ways to put a theme on: the one that changes every part, and the one that leaves a part the owner
            // has pointed at another theme alone. The second is what made an applied theme look like it had parts
            // stacked on it: the clock from one theme, the dock from another, over the new theme's artwork.
            private final Button applyAll = new Button(T.t("Apply all"));
            private final Region gap = new Region();
            private final HBox row = new HBox(10, name, gap, chip, apply, applyAll);
            {
                HBox.setHgrow(gap, Priority.ALWAYS);
                row.setAlignment(Pos.CENTER_LEFT);
                row.getStyleClass().add("skin-row");
                name.getStyleClass().add("folder-name");
                chip.getStyleClass().addAll("badge", "badge-ok");
                chip.setMinWidth(Region.USE_PREF_SIZE);
                apply.getStyleClass().add("ghost-button");
                apply.setMinWidth(Region.USE_PREF_SIZE);
                apply.setOnAction(e -> {
                    int i = getIndex();
                    if (i < 0 || i >= list.getItems().size()) return;
                    com.dsx.desktop.DesktopThemeSpec t = list.getItems().get(i);
                    appliedIndex[0] = i;
                    applyThemeSpec(t);
                    onApplied.accept(t.number);
                    onTheme.accept(t);
                    list.refresh();
                });
                applyAll.getStyleClass().add("primary-button");
                applyAll.setMinWidth(Region.USE_PREF_SIZE);
                applyAll.setOnAction(e -> {
                    int i = getIndex();
                    if (i < 0 || i >= list.getItems().size()) return;
                    com.dsx.desktop.DesktopThemeSpec t = list.getItems().get(i);
                    // every part comes from this theme: a saved per-element combination is switched off first, so
                    // nothing from the previous theme stays on the desktop beside the new one
                    com.dsx.desktop.ElementThemes elements = new com.dsx.desktop.ElementThemes(ctx.settings);
                    elements.clearActive();
                    appliedIndex[0] = i;
                    applyThemeSpec(t);
                    onApplied.accept(t.number);
                    onTheme.accept(t);
                    list.refresh();
                    ctx.notifications.success(T.t("Applied"),
                            T.t("Every part of this theme is on the desktop now, and no part is left from another theme."));
                });
            }

            @Override protected void updateItem(com.dsx.desktop.DesktopThemeSpec t, boolean empty) {
                super.updateItem(t, empty);
                if (empty || t == null) { setGraphic(null); setText(null); return; }
                name.setText(themeName(t));
                boolean applied = getIndex() == appliedIndex[0];
                chip.setVisible(applied);
                chip.setManaged(applied);
                apply.setVisible(!applied);
                apply.setManaged(!applied);
                applyAll.setVisible(!applied);
                applyAll.setManaged(!applied);
                setText(null);
                setGraphic(row);
            }
        };
    }

    /** Puts one desktop theme on the desktop and records it: the one path the list and the dwarf options both use. */
    private void applyThemeSpec(com.dsx.desktop.DesktopThemeSpec t) {
        selectedTheme = t;
        if (experience != null) experience.setTheme(t);
        ctx.settings.set("desktop.experience.theme", t.key());
        ctx.settings.save();
        com.dsx.ui.DsxApp.applyDesktopTheme(t.key());
    }

    /** The desktop itself: wallpaper layer, icon column, live widgets, taskbar and lock screen. */
    /**
     * Per-element colours, saved as one named combination. Each element can be given its own accent; saving the set
     * under a name and choosing that name puts every element back at once.
     */
    private Card elementThemeCard() {
        Card card = new Card(T.t("ELEMENT COLOURS")).withAccentBar();
        Label note = new Label(T.t("Each element can carry a colour of its own instead of the theme's accent. Save the set under a name and choosing that name puts every element back at once."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        com.dsx.desktop.ElementThemes store = new com.dsx.desktop.ElementThemes(ctx.settings);
        java.util.Map<String, TextField> fields = new java.util.LinkedHashMap<>();
        VBox rows = new VBox(6);
        java.util.Map<String, javafx.scene.control.ComboBox<String>> sources = new java.util.LinkedHashMap<>();
        java.util.List<com.dsx.desktop.DesktopThemeSpec> catalogue = com.dsx.desktop.DesktopThemes.ALL;
        for (String element : com.dsx.desktop.ElementTheme.ELEMENTS) {
            // The element id is an English word ("CLOCK"), and it was drawn as a literal, so an Arabic page carried
            // five Latin captions beside Arabic ones. The id stays the id - it is the key the saved set is stored
            // under - and the words come from the table, in the same English wording as before.
            Label name = new Label(T.t(element));
            name.setMinWidth(110);
            // Which theme this element is drawn from: the clock from one theme, the dock from another.
            javafx.scene.control.ComboBox<String> source = new javafx.scene.control.ComboBox<>();
            source.getItems().add(T.t("(this theme)"));
            for (com.dsx.desktop.DesktopThemeSpec t : catalogue) source.getItems().add(t.key() + " - " + t.nameEn);
            String current = store.sourceOf(element);
            if (current.isBlank()) source.setValue(T.t("(this theme)"));
            else {
                for (String item : source.getItems()) if (item.startsWith(current + " - ")) source.setValue(item);
            }
            source.setPrefWidth(260);
            sources.put(element, source);
            TextField field = new TextField();
            field.setId("a11y-colour-" + element.toLowerCase(java.util.Locale.ROOT));
            String set = store.active() == null ? "" : store.active().accent(element);
            field.setText(set);
            String fallback = selectedTheme == null ? "" : store.accentFor(element, selectedTheme.accent);
            field.setPromptText(fallback.isBlank() ? "#RRGGBB" : fallback);
            field.setPrefWidth(120);
            fields.put(element, field);
            HBox row = new HBox(8, name, source, field);
            row.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(row);
        }

        TextField comboName = new TextField();
        comboName.setPromptText(T.t("Name this combination"));
        comboName.setPrefWidth(220);
        Label report = new Label();
        report.getStyleClass().add("metric-note");
        report.setWrapText(true);

        Runnable redraw = () -> {
            com.dsx.desktop.ElementThemes latest = new com.dsx.desktop.ElementThemes(ctx.settings);
            report.setText(latest.summary());
            if (selectedTheme != null) experience.setTheme(selectedTheme);
        };

        Button save = new Button(T.t("Save combination"));
        save.getStyleClass().add("primary-button");
        save.setOnAction(e -> {
            com.dsx.desktop.ElementTheme theme = new com.dsx.desktop.ElementTheme(comboName.getText());
            for (java.util.Map.Entry<String, javafx.scene.control.ComboBox<String>> en : sources.entrySet()) {
                String chosen = en.getValue().getValue();
                if (chosen == null || chosen.equals(T.t("(this theme)"))) continue;
                theme.setSource(en.getKey(), chosen.contains(" - ") ? chosen.substring(0, chosen.indexOf(" - ")) : chosen);
            }
            for (java.util.Map.Entry<String, TextField> en : fields.entrySet()) {
                String colour = en.getValue().getText() == null ? "" : en.getValue().getText().trim();
                if (colour.isEmpty()) continue;
                try {
                    theme.set(en.getKey(), colour);
                } catch (IllegalArgumentException bad) {
                    report.setText(T.t("Not a colour") + ": " + en.getKey() + " " + colour);
                    return;
                }
            }
            report.setText(new com.dsx.desktop.ElementThemes(ctx.settings).save(theme));
            redraw.run();
        });

        javafx.scene.control.ComboBox<String> pick = new javafx.scene.control.ComboBox<>();
        for (com.dsx.desktop.ElementTheme t : store.saved()) pick.getItems().add(t.name);
        // The card calls these the person's own saved colour sets, so the name is the card's word for them: there is
        // no visible label here and this one is set by hand rather than read off the page.
        pick.setAccessibleText(T.t("Saved colour set"));
        pick.setPrefWidth(220);
        if (!store.activeName().isBlank()) pick.setValue(store.activeName());
        Button apply = new Button(T.t("Apply"));
        apply.getStyleClass().add("ghost-button");
        apply.setOnAction(e -> {
            if (pick.getValue() == null) { report.setText(T.t("Choose a combination first.")); return; }
            report.setText(new com.dsx.desktop.ElementThemes(ctx.settings).apply(pick.getValue()));
            redraw.run();
            com.dsx.ui.DsxApp.refreshDesktop();
        });
        Button drop = new Button(T.t("Remove"));
        drop.getStyleClass().add("ghost-button");
        drop.setOnAction(e -> {
            if (pick.getValue() == null) { report.setText(T.t("Choose a combination first.")); return; }
            report.setText(new com.dsx.desktop.ElementThemes(ctx.settings).delete(pick.getValue()));
            pick.getItems().remove(pick.getValue());
            pick.setValue(null);
            redraw.run();
            com.dsx.ui.DsxApp.refreshDesktop();
        });

        HBox saveRow = new HBox(8, comboName, save);
        saveRow.setAlignment(Pos.CENTER_LEFT);
        HBox applyRow = new HBox(8, pick, apply, drop);
        applyRow.setAlignment(Pos.CENTER_LEFT);
        redraw.run();
        card.setBody(new VBox(10, note, rows, saveRow, applyRow, report));
        return card;
    }

    private Card surfaceCard() {
        Card card = new Card(T.t("DESKTOP SURFACE")).withAccentBar();
        com.dsx.desktop.DesktopSurface surface = new com.dsx.desktop.DesktopSurface(ctx, shell);
        // the wallpaper this screen carries, when the Screens page set one
        com.dsx.display.MonitorUniverse.Monitor screenHere = com.dsx.display.ScreenTheme.monitorFor(
                com.dsx.core.AppPaths.root().resolve("monitors.conf"), 0, 0,
                com.dsx.display.ScreenTheme::toolkitScreens);
        String elementDir2 = com.dsx.core.BuildFlags.testProperty("dsx.captureElements", "");
        if (!elementDir2.isBlank()) {
            captureNodeLater(surface.taskbarNode(), elementDir2 + "/desk-taskbar.png");
            captureNodeLater(surface, elementDir2 + "/desk-desktop-surface.png");
        }
        if (screenHere != null) {
            surface.setScreenWallpaper(screenHere.wallpaper);
            // the screen's own layout wins; otherwise the layout the architect last applied
            surface.setIconLayout(screenHere.layout == null || screenHere.layout.isBlank()
                    ? ctx.settings.getString("desktop.iconLayout", "stack") : screenHere.layout);
        } else {
            surface.setIconLayout(ctx.settings.getString("desktop.iconLayout", "stack"));
        }
        javafx.scene.layout.StackPane holder = new javafx.scene.layout.StackPane(surface);
        holder.setPrefHeight(500);
        holder.setMaxWidth(Double.MAX_VALUE);
        surface.setMinSize(0, 0);
        surface.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        surface.prefWidthProperty().bind(holder.widthProperty());
        surface.prefHeightProperty().bind(holder.heightProperty());
        holder.setMinHeight(440);
        javafx.scene.control.Button lock = new javafx.scene.control.Button(T.t("Lock"));
        lock.getStyleClass().add("ghost-button");
        lock.setOnAction(e -> surface.lock());
        javafx.scene.control.Button unlock = new javafx.scene.control.Button(T.t("Unlock"));
        unlock.getStyleClass().add("ghost-button");
        unlock.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        unlock.setOnAction(e -> surface.unlock());
        javafx.scene.control.Label note = new javafx.scene.control.Label(T.t(
                "The wallpaper, icons, widgets, taskbar and lock screen above are the desktop surface. "
                + "Desktop themes restyle it; every number on it is read from this machine."));
        note.getStyleClass().add("section-sub");
        note.setWrapText(true);
        lock.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        javafx.scene.layout.FlowPane actions = new javafx.scene.layout.FlowPane(8, 8, lock, unlock);
        javafx.scene.layout.VBox body = new javafx.scene.layout.VBox(10, holder, note, actions);
        card.setBody(body);
        return card;
    }

    private Card wallpaperCard() {
        Card c = new Card(T.t("WALLPAPER")).withAccentBar();
        PlatformInfo.Support support = PlatformInfo.capability("wallpaper.set");
        Label badge = new Label(PlatformInfo.label(support));
        badge.getStyleClass().addAll("badge", support == PlatformInfo.Support.FULLY_SUPPORTED ? "badge-ok"
                : support == PlatformInfo.Support.PARTIALLY_SUPPORTED ? "badge-warn" : "badge-bad");
        badge.setMinWidth(Region.USE_PREF_SIZE);
        c.headerRight(badge);

        currentWallpaper.getStyleClass().add("metric-note");
        currentWallpaper.setWrapText(true);

        Button refresh = new Button(T.t("Refresh"));
        refresh.getStyleClass().add("ghost-button");
        refresh.setOnAction(e -> refreshCurrent());

        Button choose = new Button(T.t("Choose image..."));
        choose.getStyleClass().add("ghost-button");
        // A ghost button beside a bare dim label reads as an unstyled file input. The value gets a field: it fills
        // the row, ellipsises a long path instead of pushing the row wide, and keeps the muted tone until there is
        // something in it.
        Label chosen = new Label(T.t("No file chosen"));
        // A fixed width, not a growing one: a child allowed to grow to any width inside this card made the page
        // relayout over and over (519 passes in one snapshot), which is a layout loop, not a slow render.
        chosen.getStyleClass().add("picker-value");
        chosen.setPrefWidth(360);
        chosen.setMinWidth(0);
        chosen.setTextOverrun(javafx.scene.control.OverrunStyle.CENTER_ELLIPSIS);
        choose.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Choose a wallpaper"));
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif"));
            File f = fc.showOpenDialog(shell.stage());
            if (f == null) return;
            selected = f.toPath();
            chosen.setText(selected.toString());
        });

        fit.getItems().addAll("fill", "fit", "stretch", "center", "tile");
        fit.setValue(ctx.settings.getString("desktop.wallpaper.fit", "fill"));

        Button apply = new Button(T.t("Apply wallpaper"));
        apply.getStyleClass().add("primary-button");
        apply.setDisable(!WallpaperService.supported());
        apply.setOnAction(e -> {
            if (selected == null) {
                resultLabel.setText(T.t("Choose an image first."));
                return;
            }
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "This changes your desktop wallpaper to:\n" + selected + "\n\nYour current wallpaper is replaced. "
                            + "Ryxo does not back up the previous image; the OS keeps its own history.",
                    ButtonType.CANCEL, ButtonType.OK);
            confirm.initOwner(shell.stage());
            confirm.setHeaderText(com.dsx.i18n.T.t("Change desktop wallpaper"));
            confirm.showAndWait().ifPresent(bt -> {
                if (bt != ButtonType.OK) return;
                WallpaperService.Result r = WallpaperService.apply(selected, fit.getValue());
                ctx.settings.set("desktop.wallpaper.lastPath", selected.toString());
                ctx.settings.set("desktop.wallpaper.fit", fit.getValue());
                com.dsx.ui.DsxApp.refreshDesktop();
                ctx.settings.save();
                resultLabel.setText(r.message);
                if (r.ok) {
                    ctx.notifications.success("Wallpaper changed", r.message);
                } else {
                    ctx.notifications.error("Wallpaper not changed", r.message);
                }
                refreshCurrent();
            });
        });

        resultLabel.getStyleClass().add("metric-note");
        resultLabel.setWrapText(true);

        VBox box = new VBox(8);
        // the wallpaper path is this machine's state, not the product: kept out of captures
        if (!com.dsx.core.PlatformInfo.CAPTURE) box.getChildren().add(row(new Label(T.t("Current wallpaper")), currentWallpaper));
        box.getChildren().addAll(
                row(new Label(T.t("Support")), new Label(PlatformInfo.note("wallpaper.set"))),
                row(choose, chosen),
                row(new Label(T.t("Fit")), fit),
                new HBox(8, apply, refresh),
                resultLabel);
        c.setBody(box);
        return c;
    }

    private Card rotationCard() {
        Card c = new Card(T.t("AUTOMATIC ROTATION")).withAccentBar();
        Label note = new Label(T.t("Rotates through every image in a folder you pick, on a timer while the application is open."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        // A spinner's text attribute is its value, and the Windows accessibility bridge reads a control's name off
        // that attribute for every role except a text field, a text area and a combo box. So this control was
        // announced as "30" - a number with no name. Returning the accessible name for that one attribute fixes the
        // name and leaves everything else alone: the role stays SPINNER, the editor keeps its own name, and the
        // number is still readable as the editor's value attribute (and as getValue() in code).
        Spinner<Integer> minutes = new Spinner<>(1, 1440, ctx.settings.getInt("desktop.wallpaper.rotation.minutes", 30)) {
            @Override public Object queryAccessibleAttribute(javafx.scene.AccessibleAttribute attribute, Object... parameters) {
                if (attribute == javafx.scene.AccessibleAttribute.TEXT) return getAccessibleText();
                return super.queryAccessibleAttribute(attribute, parameters);
            }
        };
        minutes.setPrefWidth(110);
        CheckBox on = new CheckBox(T.t("Rotate wallpapers"));
        on.setSelected(ctx.settings.getBool("desktop.wallpaper.rotation.enabled", false));

        Button pickFolder = new Button(T.t("Choose folder..."));
        pickFolder.getStyleClass().add("ghost-button");
        Label folderLabel = new Label(T.t(ctx.settings.getString("desktop.wallpaper.rotation.folder", "No folder chosen")));
        folderLabel.getStyleClass().add("picker-value");
        folderLabel.setPrefWidth(360);
        folderLabel.setMinWidth(0);
        folderLabel.setTextOverrun(javafx.scene.control.OverrunStyle.CENTER_ELLIPSIS);
        pickFolder.setOnAction(e -> {
            javafx.stage.DirectoryChooser dc = new javafx.stage.DirectoryChooser();
            dc.setTitle(T.t("Folder of wallpapers"));
            File f = dc.showDialog(shell.stage());
            if (f == null) return;
            ctx.settings.set("desktop.wallpaper.rotation.folder", f.getAbsolutePath());
            ctx.settings.save();
            folderLabel.setText(f.getAbsolutePath());
            if (on.isSelected()) startRotation(f.toPath(), minutes.getValue());
        });

        on.setOnAction(e -> {
            ctx.settings.set("desktop.wallpaper.rotation.enabled", on.isSelected());
            ctx.settings.set("desktop.wallpaper.rotation.minutes", minutes.getValue());
            ctx.settings.save();
            if (on.isSelected()) {
                String folder = ctx.settings.getString("desktop.wallpaper.rotation.folder", "");
                if (folder.isBlank()) {
                    on.setSelected(false);
                    ctx.notifications.warn("No folder", "Choose a folder of wallpapers first.");
                    return;
                }
                startRotation(Paths.get(folder), minutes.getValue());
            } else if (rotation != null) {
                rotation.stop();
                rotation = null;
                ctx.notifications.info("Rotation stopped", "Automatic wallpaper rotation is off.");
            }
        });

        VBox box = new VBox(8, note, on, row(new Label(T.t("Every")), minutes), row(pickFolder, folderLabel));
        c.setBody(box);
        return c;
    }

    private void startRotation(Path folder, int minutes) {
        if (rotation != null) rotation.stop();
        List<Path> images = new ArrayList<>();
        try (Stream<Path> s = Files.list(folder)) {
            s.filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase();
                        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".bmp");
                    })
                    .sorted()
                    .forEach(images::add);
        } catch (Exception e) {
            ctx.notifications.error("Cannot read folder", Log.describe(e));
            return;
        }
        if (images.isEmpty()) {
            ctx.notifications.warn("No images", "That folder has no images the wallpaper API can use.");
            return;
        }
        int[] index = {0};
        rotation = new Timeline(new KeyFrame(Duration.minutes(minutes), e -> {
            Path next = images.get(index[0] % images.size());
            index[0]++;
            WallpaperService.Result r = WallpaperService.apply(next, ctx.settings.getString("desktop.wallpaper.fit", "fill"));
            Log.info("rotation applied " + next.getFileName() + ": " + r.message);
            refreshCurrent();
        }));
        rotation.setCycleCount(Timeline.INDEFINITE);
        rotation.play();
        ctx.notifications.info("Rotation started", images.size() + " wallpapers, every " + minutes + " minutes.");
    }

    private Card widgetsCard() {
        Card c = new Card(T.t("DESKTOP WIDGETS")).withAccentBar();
        Label note = new Label(T.t("Widgets open as small always-on-top windows over your desktop. Drag them anywhere; positions are saved. "
                + "They read the same live counters as the dashboard."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        FlowPane adders = new FlowPane(8, 8);
        for (WidgetKind kind : WidgetKind.values()) {
            Button b = new Button("+ " + T.t(kind.label));
            b.getStyleClass().add("ghost-button");
            b.setTooltip(new Tooltip(T.t(kind.description)));
            if (!kind.functional) b.setDisable(true);
            b.setOnAction(e -> {
                ctx.widgets.add(kind);
                ctx.notifications.success(T.fmt("{0} added", T.t(kind.label)), T.t("A widget window opened. Drag it where you want it."));
                refreshWidgets();
            });
            adders.getChildren().add(b);
        }

        VBox list = new VBox(6);
        refreshWidgetList(list);

        Label unavailable = new Label(T.t("Now playing and the audio visualiser read the media session your desktop exposes. "
                + "This desktop exposes none, so they stay quiet rather than showing invented track data."));
        unavailable.getStyleClass().add("metric-note");
        unavailable.setWrapText(true);

        VBox box = new VBox(10, note, adders, list, unavailable);
        c.setBody(box);
        return c;
    }

    private VBox widgetListRef;

    private void refreshWidgetList(VBox list) {
        widgetListRef = list;
        list.getChildren().clear();
        if (ctx.widgets.widgets().isEmpty()) {
            Label l = new Label(T.t("No widgets yet."));
            l.getStyleClass().add("metric-note");
            list.getChildren().add(l);
            return;
        }
        for (Widget w : new ArrayList<>(ctx.widgets.widgets())) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(T.t(w.kind.label) + "  (" + (int) w.x + ", " + (int) w.y + ")");
            name.getStyleClass().add("metric-note");
            name.setMinWidth(240);
            Button toggle = new Button(w.visible ? T.t("Hide") : T.t("Show"));
            toggle.getStyleClass().add("ghost-button");
            toggle.setOnAction(e -> { ctx.widgets.toggle(w); refreshWidgets(); com.dsx.ui.DsxApp.refreshDesktop(); });
            Button remove = new Button(T.t("Remove"));
            remove.getStyleClass().addAll("ghost-button", "danger-button");
            remove.setOnAction(e -> { ctx.widgets.remove(w); refreshWidgets(); });
            row.getChildren().addAll(name, toggle, remove);
            list.getChildren().add(row);
        }
    }

    private void refreshWidgets() {
        if (widgetListRef != null) refreshWidgetList(widgetListRef);
    }


    private HBox row(Node left, Node right) {
        HBox row = new HBox(10, left, right);
        row.setAlignment(Pos.CENTER_LEFT);
        if (left instanceof Label) {
            ((Label) left).getStyleClass().add("metric-note");
            ((Label) left).setMinWidth(150);
        }
        return row;
    }

    private void refreshCurrent() {
        currentWallpaper.setText(WallpaperService.supported() ? WallpaperService.current() : "");
    }
}
