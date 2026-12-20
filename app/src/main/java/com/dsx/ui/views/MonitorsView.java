package com.dsx.ui.views;

import com.dsx.core.AppPaths;
import com.dsx.core.PlatformInfo;
import com.dsx.display.MonitorUniverse;
import com.dsx.display.MonitorUniverse.Monitor;
import com.dsx.display.MonitorUniverse.Reconciliation;
import com.dsx.i18n.T;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Screen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Screens: every display the machine reports, each with its own wallpaper, layout and theme.
 *
 * <p>The screens come from the toolkit, not from a list typed into this page. Settings are written to
 * {@code monitors.conf} in the app's data folder and keyed by a stable screen id, so unplugging a monitor and
 * plugging it back in restores what it had. A screen that has never been seen is shown as unconfigured rather than
 * given a silent default, and the page says plainly that it changes Ryxo's own desktop and not the operating
 * system's wallpaper.
 */
public final class MonitorsView implements View {

    private static final String[] LAYOUTS = {"grid", "stack", "focus", "canvas"};

    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final Label summary = new Label();
    private final Label report = new Label();
    private final MonitorUniverse universe;
    private final Path store;
    private boolean built;

    public MonitorsView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.universe = new MonitorUniverse(com.dsx.display.ScreenTheme::toolkitScreens);
        this.store = AppPaths.root().resolve("monitors.conf");
        try {
            universe.load(store);
        } catch (Exception e) {
            report.setText(T.t("Saved screen settings could not be read: ") + e.getMessage());
        }
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "monitors"; }
    @Override public String title() { return "Screens"; }
    @Override public Node node() { return root; }

    @Override public void onShow() {
        // re-look on every visit: a monitor may have been plugged in since the page was last opened
        Reconciliation r = universe.reconcile();
        build(r);
    }

    /** What the toolkit says the screens are, in a stable order so a screen keeps its id across restarts. */
    private static List<Monitor> platformScreens() {
        List<Monitor> out = new ArrayList<>();
        try {
            List<Screen> screens = new ArrayList<>(Screen.getScreens());
            screens.sort(Comparator.comparingDouble((Screen s) -> s.getBounds().getMinX())
                    .thenComparingDouble(s -> s.getBounds().getMinY()));
            Screen primary = Screen.getPrimary();
            int i = 0;
            for (Screen s : screens) {
                Rectangle2D b = s.getBounds();
                out.add(new Monitor("display-" + i, com.dsx.i18n.T.fmt("Display {0}", i + 1),
                        (int) Math.round(b.getMinX()), (int) Math.round(b.getMinY()),
                        (int) Math.round(b.getWidth()), (int) Math.round(b.getHeight()),
                        s.getOutputScaleX(), s.equals(primary)));
                i++;
            }
        } catch (Throwable ignored) {
            // no toolkit (headless): an empty list is the honest answer, and the page says so
        }
        return out;
    }

    private void build(Reconciliation r) {
        content.getChildren().clear();
        built = true;

        Label title = new Label(T.t("Screens"));
        title.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Each screen keeps its own wallpaper, layout and theme."));
        sub.getStyleClass().add("metric-note");
        VBox head = new VBox(4, title, sub);
        head.setPadding(new Insets(2, 0, 4, 0));

        summary.setText(r.count() == 0
                ? T.t("No screen reported by this machine.")
                : r.count() + " " + T.t(r.count() == 1 ? "screen" : "screens")
                  + (r.unconfigured.isEmpty() ? "" : " · " + r.unconfigured.size() + " " + T.t("not set up yet"))
                  + (r.detached.isEmpty() ? "" : " · " + r.detached.size() + " " + T.t("unplugged")));
        summary.getStyleClass().add("metric-value");

        Button look = new Button(T.t("Look again"));
        look.setOnAction(e -> {
            Reconciliation again = universe.reconcile();
            build(again);
            report.setText(again.summary());
        });
        Button all = new Button(T.t("Apply the first screen's setup to all"));
        all.setDisable(r.count() < 2);
        all.setOnAction(e -> {
            if (r.active.isEmpty()) return;
            Monitor first = r.active.get(0);
            int n = universe.applyToAll(first.wallpaper, first.layout, first.theme);
            persist();
            build(universe.last());
            report.setText(T.t("Applied to ") + n + " " + T.t("screens") + ".");
        });
        HBox actions = new HBox(10, look, all);
        actions.setAlignment(Pos.CENTER_LEFT);

        report.getStyleClass().add("metric-note");

        content.getChildren().addAll(head, summary, actions, report);

        Card statement = new Card(T.t("What this page does and does not change")).withAccentBar();
        Label words = new Label();
        words.getStyleClass().add("metric-note");
        String sentence = MonitorUniverse.wallpaperStatement(PlatformInfo.describe());
        if (com.dsx.i18n.I18n.rtl()) {
            com.dsx.ui.WrappedText.fitInto(words, sentence, 95, 3);
            words.setLineSpacing(4);
        } else {
            words.setText(sentence);
            words.setWrapText(true);
        }
        statement.setBody(words);
        content.getChildren().add(statement);

        if (r.active.isEmpty()) {
            Card none = new Card(T.t("No screens"));
            Label why = new Label(T.t("This machine did not report any display, so there is nothing to set up here."));
            why.setWrapText(true);
            why.getStyleClass().add("metric-note");
            none.setBody(why);
            content.getChildren().add(none);
        }

        for (Monitor m : r.active) content.getChildren().add(screenCard(m, r));

        List<Monitor> offline = universe.offline();
        if (!offline.isEmpty()) {
            Card parked = new Card(T.t("Unplugged screens")).withAccentBar();
            VBox box = new VBox(6);
            for (Monitor m : offline) {
                Label l = new Label(m.describe() + " · " + T.t("settings kept")
                        + (m.wallpaper.isEmpty() ? "" : " · " + fileName(m.wallpaper))
                        + (m.theme.isEmpty() ? "" : " · " + m.theme));
                l.getStyleClass().add("metric-note");
                box.getChildren().add(l);
            }
            parked.setBody(box);
            content.getChildren().add(parked);
        }
    }

    private Card screenCard(Monitor m, Reconciliation r) {
        Card card = new Card(m.label).withAccentBar();
        Label badge = new Label(m.configured() ? T.t("set up") : T.t("not set up yet"));
        badge.getStyleClass().add("metric-note");
        card.headerRight(badge);
        card.subtitle(m.describe());

        VBox box = new VBox(10);

        HBox wallpaper = new HBox(10);
        wallpaper.setAlignment(Pos.CENTER_LEFT);
        Label wp = new Label(m.wallpaper.isEmpty() ? T.t("No wallpaper chosen") : fileName(m.wallpaper));
        wp.getStyleClass().add("metric-note");
        HBox.setHgrow(wp, Priority.ALWAYS);
        Button choose = new Button(T.t("Choose wallpaper"));
        choose.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle(T.t("Choose a wallpaper for this screen"));
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    T.t("Images"), "*.png", "*.jpg", "*.jpeg", "*.webp"));
            java.io.File f = fc.showOpenDialog(null);
            if (f == null) return;
            universe.setWallpaper(m.id, f.getAbsolutePath());
            persist();
            build(universe.last());
        });
        Button clear = new Button(T.t("Clear"));
        clear.setOnAction(e -> {
            universe.setWallpaper(m.id, "");
            persist();
            build(universe.last());
        });
        wallpaper.getChildren().addAll(new Label(T.t("Wallpaper")), wp, choose, clear);

        HBox layout = new HBox(10);
        layout.setAlignment(Pos.CENTER_LEFT);
        ComboBox<String> layoutBox = new ComboBox<>();
        layoutBox.getItems().addAll(LAYOUTS);
        layoutBox.setValue(m.layout);
        layoutBox.setOnAction(e -> {
            String v = layoutBox.getValue();
            if (v == null || v.equals(m.layout)) return;
            universe.setLayout(m.id, v);
            persist();
        });
        layout.getChildren().addAll(new Label(T.t("Icon layout")), layoutBox);

        HBox theme = new HBox(10);
        theme.setAlignment(Pos.CENTER_LEFT);
        TextField themeField = new TextField(m.theme);
        themeField.setPromptText(T.t("theme id, blank for the desktop theme"));
        themeField.setPrefColumnCount(18);
        Button saveTheme = new Button(T.t("Save theme"));
        saveTheme.setOnAction(e -> {
            universe.setTheme(m.id, themeField.getText() == null ? "" : themeField.getText().trim());
            persist();
            build(universe.last());
        });
        theme.getChildren().addAll(new Label(T.t("Theme")), themeField, saveTheme);

        box.getChildren().addAll(wallpaper, layout, theme);
        card.setBody(box);
        return card;
    }

    private void persist() {
        try {
            universe.save(store);
        } catch (Exception e) {
            report.setText(T.t("Screen settings could not be saved: ") + e.getMessage());
        }
    }

    private static String fileName(String path) {
        if (path == null || path.isEmpty()) return "";
        try {
            Path p = Path.of(path);
            Path name = p.getFileName();
            return name == null ? path : name.toString();
        } catch (Exception e) {
            return path;
        }
    }
}
