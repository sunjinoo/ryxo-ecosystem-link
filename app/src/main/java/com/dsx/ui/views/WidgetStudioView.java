package com.dsx.ui.views;

import com.dsx.i18n.T;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import com.dsx.widgets.Widget;
import com.dsx.widgets.WidgetKind;
import com.dsx.widgets.WidgetStudio;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;

import java.util.List;
import java.util.Locale;

/**
 * Widget Studio: compose what sits on the desktop, at what size and in what arrangement.
 *
 * <p>Every control here writes to the same widget records the desktop draws, so the studio is not a preview of a
 * feature: changing a size here resizes the widget that is actually on screen. The rules (what a size may be, how
 * tidying places things, what a duplicate looks like) live in {@link WidgetStudio} and are checked headlessly.
 */
public final class WidgetStudioView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox rows = new VBox(8);
    private final Label summary = new Label();
    private final Label report = new Label();
    private final WidgetStudio studio;
    private boolean built;

    public WidgetStudioView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        this.studio = new WidgetStudio(
                new WidgetStudio.Store() {
                    @Override public List<Widget> widgets() { return ctx.widgets.widgets(); }
                    @Override public void save() { ctx.widgets.save(); }
                },
                new WidgetStudio.Screen() {
                    @Override public double x() { return bounds().getMinX(); }
                    @Override public double y() { return bounds().getMinY(); }
                    @Override public double width() { return bounds().getWidth(); }
                    @Override public double height() { return bounds().getHeight(); }
                });
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
        // a widget added, resized or removed anywhere re-reads this page, so it never lists a stale desktop
        ctx.widgets.addListener(() -> javafx.application.Platform.runLater(() -> {
            if (built) refresh();
        }));
    }

    private static Rectangle2D bounds() {
        try {
            Screen s = Screen.getPrimary();
            if (s != null) return s.getVisualBounds();
        } catch (Exception ignored) {
            // a headless run has no screens: the studio then reports bounds of nothing rather than inventing some
        }
        return new Rectangle2D(0, 0, 0, 0);
    }

    @Override public String id() { return "widgetstudio"; }
    @Override public String title() { return "Widget Studio"; }
    @Override public Node node() { return root; }

    @Override public void onShow() {
        if (!built) build();
        refresh();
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
        summary.getStyleClass().add("metric-note");
        summary.setWrapText(true);
        report.getStyleClass().add("metric-note");
        report.setWrapText(true);
        content.getChildren().addAll(headerCard(), widgetsCard(), addCard());
    }

    private Card headerCard() {
        Card c = new Card(T.t("WIDGET STUDIO")).withAccentBar();
        c.subtitle(T.t("Compose what sits on the desktop: which widgets are there, how big they are and where they sit. Every change here is a change to the widget itself, not to a copy."));
        Button tidy = new Button(T.t("Line them up on the right"));
        tidy.getStyleClass().add("primary-button");
        tidy.setOnAction(e -> {
            say(studio.tidy());
            refresh();
            ctx.widgets.reconcile();
        });
        Button showAll = new Button(T.t("Show them"));
        showAll.getStyleClass().add("ghost-button");
        showAll.setOnAction(e -> {
            ctx.widgets.reconcile();
            say(T.t("Asked the desktop to show every widget."));
            refresh();
        });
        // The way back for a themed widget: hiding one from its own menu takes the card and the only control that
        // could bring it back, so the nearest place to it is this header. It reads the same rule the desktop's menu
        // writes, for the theme the desktop is actually on.
        com.dsx.desktop.DesktopThemeSpec theme = com.dsx.desktop.DesktopThemes.specFor(
                ctx.settings.getString("desktop.experience.theme", ""));
        int hiddenThemeWidgets = com.dsx.widgets.ThemeWidgets.count(ctx.settings, theme);
        Button bringBack = new Button(hiddenThemeWidgets == 0
                ? T.t("No theme widget is hidden")
                : hiddenThemeWidgets == 1
                        ? T.t("Bring back the hidden theme widget")
                        : T.fmt("Bring back the {0} hidden theme widgets", hiddenThemeWidgets));
        bringBack.getStyleClass().add("ghost-button");
        bringBack.setDisable(hiddenThemeWidgets == 0);
        bringBack.setOnAction(e -> {
            say(com.dsx.widgets.ThemeWidgets.restoreAll(ctx.settings, theme));
            com.dsx.ui.DsxApp.refreshDesktopLayer();
            refresh();
        });
        HBox actions = new HBox(8, tidy, showAll, bringBack);
        actions.setAlignment(Pos.CENTER_LEFT);
        c.setBody(new VBox(10, summary, actions, report));
        return c;
    }

    private Card widgetsCard() {
        Card c = new Card(T.t("ON THE DESKTOP"));
        c.setBody(rows);
        return c;
    }

    private Card addCard() {
        Card c = new Card(T.t("ADD A WIDGET"));
        Label note = new Label(T.t("Every widget here reads the same counters as the dashboard."));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);

        ComboBox<WidgetKind> pick = new ComboBox<>();
        // The card's heading is a sentence in some languages, and a sentence is refused as a caption by design, so this
        // control is named by decision like the other ten - the same words a person reads on the card, in their own
        // language, rather than a heading that only happens to be short in English.
        pick.setId("a11y-add-widget");
        for (WidgetKind k : WidgetKind.values()) if (k.functional) pick.getItems().add(k);
        pick.setCellFactory(v -> new ListCell<>() {
            @Override protected void updateItem(WidgetKind k, boolean empty) {
                super.updateItem(k, empty);
                setText(empty || k == null ? "" : T.t(k.label) + "  -  " + T.t(k.description));
            }
        });
        pick.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(WidgetKind k, boolean empty) {
                super.updateItem(k, empty);
                setText(empty || k == null ? "" : T.t(k.label));
            }
        });
        // The value goes in after the button cell is set, or the box shows the last kind it built a cell for.
        pick.setValue(WidgetKind.CLOCK);
        Button add = new Button(T.t("Add"));
        add.getStyleClass().add("primary-button");
        add.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        add.setOnAction(e -> {
            say(studio.add(pick.getValue()));
            refresh();
            ctx.widgets.reconcile();
        });

        HBox row = new HBox(8, pick, add);
        row.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(pick, Priority.ALWAYS);
        c.setBody(new VBox(10, note, row));
        return c;
    }

    private void refresh() {
        summary.setText(studio.summary());
        rows.getChildren().clear();
        List<Widget> all = studio.widgets();
        if (all.isEmpty()) {
            Label empty = new Label(T.t("Nothing on the desktop yet. Add a widget below and it appears there at once."));
            empty.getStyleClass().add("metric-note");
            empty.setWrapText(true);
            rows.getChildren().add(empty);
            return;
        }
        for (Widget w : all) rows.getChildren().add(row(w));
    }

    private Node row(Widget w) {
        Label name = new Label(T.t(w.kind.label));
        name.getStyleClass().add("card-title");
        Label where = new Label(T.fmt("at {0},{1}", num(w.x), num(w.y)));
        where.getStyleClass().add("metric-note");

        Spinner<Integer> width = new Spinner<>((int) WidgetStudio.MIN_W, (int) WidgetStudio.MAX_W, (int) Math.round(w.w), 10);
        Spinner<Integer> height = new Spinner<>((int) WidgetStudio.MIN_H, (int) WidgetStudio.MAX_H, (int) Math.round(w.h), 10);
        width.setEditable(true);
        height.setEditable(true);
        width.setPrefWidth(96);
        height.setPrefWidth(96);
        Button apply = new Button(T.t("Resize"));
        apply.getStyleClass().add("ghost-button");
        apply.setOnAction(e -> {
            say(studio.resize(w, width.getValue(), height.getValue()));
            refresh();
            ctx.widgets.reconcile();
        });

        CheckBox shown = new CheckBox(T.t("Showing"));
        shown.setSelected(w.visible);
        shown.setOnAction(e -> {
            say(studio.setVisible(w, shown.isSelected()));
            refresh();
            ctx.widgets.reconcile();
        });

        Button copy = new Button(T.t("Duplicate"));
        copy.getStyleClass().add("ghost-button");
        copy.setOnAction(e -> {
            say(studio.duplicate(w));
            refresh();
            ctx.widgets.reconcile();
        });

        Button remove = new Button(T.t("Remove"));
        remove.getStyleClass().add("ghost-button");
        remove.setOnAction(e -> {
            say(studio.remove(w));
            refresh();
            ctx.widgets.reconcile();
        });

        // Pin and pass-through live here as well as on the widget's own menu: a widget that ignores the mouse cannot
        // be right-clicked, so this page is where its settings stay reachable.
        CheckBox pinned = new CheckBox(T.t("Pin on top"));
        pinned.setSelected(w.pinned);
        pinned.setOnAction(e -> {
            say(ctx.widgets.setPinned(w, pinned.isSelected()));
            refresh();
        });
        CheckBox through = new CheckBox(T.t("Pass clicks through"));
        through.setSelected(w.passThrough);
        if (!ctx.widgets.canPassThrough()) {
            through.setDisable(true);
            javafx.scene.control.Tooltip tip = new javafx.scene.control.Tooltip(ctx.widgets.passThroughWhy());
            javafx.scene.control.Tooltip.install(through, tip);
        }
        through.setOnAction(e -> {
            say(ctx.widgets.setPassThrough(w, through.isSelected()));
            refresh();
        });

        VBox left = new VBox(2, name, where);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox row = new HBox(10, left, width, height, apply, shown, pinned, through, copy, remove);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("library-row");
        row.setPadding(new Insets(8, 10, 8, 10));
        return row;
    }

    private void say(String message) {
        report.setText(message);
    }

    private static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.0f", v);
    }
}
