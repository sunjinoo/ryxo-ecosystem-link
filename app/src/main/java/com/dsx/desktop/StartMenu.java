package com.dsx.desktop;

import com.dsx.chrome.ChromeFamilies;
import com.dsx.chrome.ChromeFamily;
import com.dsx.chrome.ChromeFrame;
import com.dsx.i18n.T;
import com.dsx.launcher.AppEntry;
import com.dsx.launcher.LauncherIndex;
import com.dsx.startx.StartMenuModel;
import com.dsx.startx.StartX;
import com.dsx.theme.Theme;
import com.dsx.ui.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Start menu, opened from this application's own taskbar.
 *
 * <p>It is a window RYXO owns: the frame around it is the running theme's chrome family, and what it lists is what the
 * machine actually has, read from the system's own shortcuts. Nothing is invented to fill it: an empty machine gives
 * an empty list with the reason, and a launch that fails says why.
 */
public final class StartMenu {

    private final AppContext ctx;
    private final StartMenuModel model = new StartMenuModel();
    private final StartX state;
    private final Popup popup = new Popup();
    private final VBox rowsBox = new VBox(2);
    private final TextField search = new TextField();
    private final Label status = new Label();
    private final Consumer<String> navigate;
    private final Runnable lockAction;
    private List<AppEntry> apps = new ArrayList<>();
    private boolean scanned;
    private Node root;

    public StartMenu(AppContext ctx, Consumer<String> navigate, Runnable lockAction) {
        this.ctx = ctx;
        this.state = new StartX(ctx.settings);
        this.navigate = navigate == null ? v -> { } : navigate;
        this.lockAction = lockAction == null ? () -> { } : lockAction;
        // a capture run keeps the menu open: with no window manager under Xvfb the popup loses focus at once
        popup.setAutoHide(com.dsx.core.BuildFlags.testProperty("dsx.startMenuCapture", null) == null);
        popup.setHideOnEscape(true);
        popup.setAutoFix(true);
    }

    public boolean isShowing() { return popup.isShowing(); }

    /** Opens the menu above the control that asked for it, or closes it when it is already open. */
    public void toggle(Node anchor) {
        if (popup.isShowing()) { popup.hide(); return; }
        show(anchor);
    }

    public void show(Node anchor) {
        if (anchor == null || anchor.getScene() == null) return;
        if (!scanned) {
            apps = LauncherIndex.scan(LauncherIndex.defaultDirs());
            scanned = true;
        }
        Theme theme = ctx.themeEngine.paint();
        ChromeFamily family = ChromeFamilies.forTheme(ctx.settings, theme == null ? "" : theme.id);
        model.update(apps, pinKeys(), state.recents(), state.groups());
        model.setQuery("");
        search.setText("");

        Node content = body(theme);
        root = ChromeFrame.wrap(content, T.t("Start"), family, theme, false);
        root.setStyle("-fx-font-family: \"" + (theme == null ? "System" : theme.fontFamily) + "\";");
        ((Region) root).setPrefWidth(430);
        ((Region) root).setMaxHeight(Math.min(600, Screen.getPrimary().getVisualBounds().getHeight() * 0.78));
        popup.getContent().setAll(root);
        // the popup is its own window, so it carries the same stylesheets as the window that opened it
        javafx.geometry.Bounds at = anchor.localToScreen(anchor.getBoundsInLocal());
        double x = at == null ? 0 : at.getMinX();
        double y = at == null ? 0 : at.getMinY();
        popup.show(anchor, x, y);
        // the menu sits above the control that opened it, which is only knowable once its height is measured
        javafx.application.Platform.runLater(() -> {
            if (popup.isShowing()) popup.setY(Math.max(0, y - popup.getHeight() - 6));
        });
        if (popup.getScene() != null) {
            popup.getScene().getStylesheets().setAll(anchor.getScene().getStylesheets());
        }
        refreshRows(theme);
        javafx.application.Platform.runLater(search::requestFocus);
    }

    public void hide() { popup.hide(); }

    /**
     * Writes the menu as it looks right now to a PNG. The menu is its own window, so a snapshot of the main window
     * can never contain it; this is how a capture run proves what the menu actually draws.
     */
    public boolean captureTo(java.nio.file.Path out) {
        if (root == null) return false;
        try {
            javafx.scene.image.WritableImage img = root.snapshot(null, null);
            int w = (int) img.getWidth();
            int h = (int) img.getHeight();
            java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(w, h,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
            javafx.scene.image.PixelReader pr = img.getPixelReader();
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) bi.setRGB(x, y, pr.getArgb(x, y));
            javax.imageio.ImageIO.write(bi, "png", out.toFile());
            return true;
        } catch (Exception e) {
            com.dsx.core.Log.warn("start menu capture failed: " + com.dsx.core.Log.describe(e));
            return false;
        }
    }

    // ------------------------------------------------------------------ building

    private Node body(Theme theme) {
        VBox column = new VBox(8);
        column.setPadding(new Insets(12));

        search.setPromptText(T.t("Search applications"));
        search.getStyleClass().add("search-field");
        search.textProperty().addListener((o, a, b) -> {
            model.setQuery(b);
            refreshRows(theme);
        });
        search.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN) { model.move(1); refreshRows(theme); e.consume(); }
            else if (e.getCode() == KeyCode.UP) { model.move(-1); refreshRows(theme); e.consume(); }
            else if (e.getCode() == KeyCode.ENTER) { launchSelected(); e.consume(); }
            else if (e.getCode() == KeyCode.ESCAPE) { hide(); e.consume(); }
        });

        ScrollPane scroll = new ScrollPane(rowsBox);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(400);
        scroll.setMinHeight(140);
        scroll.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        status.getStyleClass().add("metric-note");
        status.setWrapText(true);

        Button lock = new Button(T.t("Lock"));
        lock.getStyleClass().add("ghost-button");
        lock.setOnAction(e -> { hide(); lockAction.run(); });
        Button settings = new Button(T.t("Settings"));
        settings.getStyleClass().add("ghost-button");
        settings.setOnAction(e -> { hide(); navigate.accept("settings"); });
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox footer = new HBox(8, lock, settings, grow);
        footer.setAlignment(Pos.CENTER_LEFT);

        column.getChildren().addAll(search, scroll, status, footer);
        return column;
    }

    private void refreshRows(Theme theme) {
        rowsBox.getChildren().clear();
        List<StartMenuModel.Row> rows = model.rows();
        if (apps.isEmpty()) {
            status.setText(T.t("No applications were found on this machine."));
        } else if (rows.isEmpty()) {
            status.setText(T.t("No application matches that search."));
        } else {
            status.setText(T.fmt("{0} applications, {1} shown", String.valueOf(apps.size()), String.valueOf(rows.size())));
        }
        int selected = model.selection();
        for (int i = 0; i < rows.size(); i++) {
            StartMenuModel.Row row = rows.get(i);
            if (!row.section.isEmpty()) rowsBox.getChildren().add(sectionLabel(row.section, theme));
            rowsBox.getChildren().add(rowNode(row, i == selected, theme));
        }
    }

    private Label sectionLabel(String text, Theme theme) {
        Label l = new Label(T.t(text).toUpperCase(java.util.Locale.ROOT));
        l.getStyleClass().add("nav-section");
        l.setPadding(new Insets(8, 4, 2, 4));
        return l;
    }

    private Node rowNode(StartMenuModel.Row row, boolean selected, Theme theme) {
        HBox box = new HBox(8);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(6, 8, 6, 8));
        boolean pinned = state.isPinned(row.entry.key());
        String background = selected
                ? ChromeFrame.css(ChromeFrame.withAlpha(ChromeFrame.colour(theme == null ? "#ffffff" : theme.accent), 0.24))
                : "transparent";
        box.setStyle("-fx-background-color: " + background + "; -fx-background-radius: 6;");

        VBox text = new VBox(1);
        Label name = new Label(row.name());
        name.getStyleClass().add("metric-small");
        Label detail = new Label(row.detail());
        detail.getStyleClass().add("metric-note");
        text.getChildren().addAll(name, detail);
        HBox.setHgrow(text, Priority.ALWAYS);

        Button pin = new Button(pinned ? "\u2605" : "\u2606");
        pin.getStyleClass().add("ghost-button");
        pin.setOnAction(e -> {
            if (state.isPinned(row.entry.key())) state.unpin(row.entry.key());
            else state.pin(row.entry);
            model.update(apps, pinKeys(), state.recents(), state.groups());
            refreshRows(theme);
        });

        box.getChildren().addAll(text, pin);
        box.setOnMouseClicked(e -> launch(row.entry));
        return box;
    }

    private List<String> pinKeys() {
        List<String> out = new ArrayList<>();
        for (String[] p : state.pins()) out.add(p[0]);
        return out;
    }

    // ------------------------------------------------------------------ actions

    private void launchSelected() {
        StartMenuModel.Row row = model.selected();
        if (row != null) launch(row.entry);
    }

    private void launch(AppEntry entry) {
        if (entry == null) return;
        hide();
        String problem = LauncherIndex.launch(entry);
        if (problem != null) {
            ctx.notifications.warn(T.t("Launcher"), problem);
            return;
        }
        state.recordLaunch(entry.key());
    }
}
