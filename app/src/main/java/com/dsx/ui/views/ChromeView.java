package com.dsx.ui.views;

import com.dsx.chrome.ChromeFamilies;
import com.dsx.chrome.ChromeFamily;
import com.dsx.chrome.ChromeFrame;
import com.dsx.i18n.T;
import com.dsx.theme.Theme;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Window chrome: the thirty frame families, and which one the running theme wears.
 *
 * <p>What the page changes is the frame RYXO draws around its own windows - the dock on the desktop, the Start menu,
 * the panels this application opens. It is not a claim about other programs' windows: those belong to the system and
 * to their own applications.
 */
public final class ChromeView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final VBox inUseBox = new VBox(10);
    private final FlowPane gallery = new FlowPane(12, 12);
    private boolean built;

    public ChromeView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        // The column fills the viewport (fitToWidth), so its own minimum only needs to be its padding. Left at its
        // computed minimum it is wider than the viewport whenever the window is narrow, and a ScrollPane places its
        // content against the viewport's leading edge: the surplus ran off the right in English, inside the clip, and
        // off the LEFT in Arabic, where the column is the leftmost thing in the window. Measured on the dashboard,
        // which carried the same shape: at a 700-wide window its hero sat at x=-5 in Arabic and x=249 in English.
        content.setMinWidth(0);
        root.setContent(content);
    }

    @Override public String id() { return "chrome"; }
    @Override public String title() { return "Window chrome"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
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
        VBox titles = new VBox(2);
        Label t = new Label(T.t("Window chrome"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("The frame, the title bar and the corner geometry RYXO draws around its own windows. Every theme wears one; pick another and it applies to the theme that is running. Other applications keep their own frames: this applies to Ryxo's windows only."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);
        titles.getChildren().addAll(t, sub);

        Card inUse = new Card(T.t("IN USE")).withAccentBar();
        inUse.setBody(inUseBox);

        Card all = new Card(T.t("FAMILIES")).withAccentBar();
        all.setBody(gallery);

        content.getChildren().addAll(titles, inUse, all);
        // a theme change repaints every preview in the new colours, because the frames are drawn from the theme
        ctx.themeEngine.addListener(th -> javafx.application.Platform.runLater(this::refresh));
    }

    private void refresh() {
        if (!built) return;
        Theme theme = ctx.themeEngine.paint();
        String themeId = theme == null ? "" : theme.id;
        ChromeFamily current = ChromeFamilies.forTheme(ctx.settings, themeId);

        inUseBox.getChildren().clear();
        StackPane sample = ChromeFrame.wrap(desk(theme), T.t("Window chrome"), current, theme, true);
        sample.setPrefSize(560, 210);
        sample.setMinSize(560, 210);
        sample.setMaxSize(560, 210);
        Label name = new Label(current.name);
        name.getStyleClass().add("metric-small");
        Label note = new Label(T.fmt("This theme uses {0}.", current.name));
        note.getStyleClass().add("metric-note");
        note.setWrapText(true);
        VBox text = new VBox(4, name, note);
        if (ChromeFamilies.isChosen(ctx.settings, themeId)) {
            Button back = new Button(T.t("Back to this theme's own frame"));
            back.getStyleClass().add("ghost-button");
            back.setOnAction(e -> {
                ChromeFamilies.clear(ctx.settings, themeId);
                refresh();
            });
            text.getChildren().add(back);
        }
        HBox row = new HBox(16, sample, text);
        row.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(text, Priority.ALWAYS);
        inUseBox.getChildren().add(row);

        gallery.getChildren().clear();
        for (ChromeFamily f : ChromeFamily.all()) gallery.getChildren().add(tile(f, current, theme, themeId));
    }

    private Node tile(ChromeFamily f, ChromeFamily current, Theme theme, String themeId) {
        VBox box = new VBox(6);
        box.setPrefWidth(236);
        StackPane preview = ChromeFrame.sample(f, theme, 236, 132);
        Label name = new Label(f.name);
        name.getStyleClass().add("metric-small");
        HBox foot = new HBox(8);
        foot.setAlignment(Pos.CENTER_LEFT);
        if (f.id.equals(current.id)) {
            Label badge = new Label(T.t("In use"));
            badge.getStyleClass().add("chip");
            foot.getChildren().addAll(name, badge);
        } else {
            Button use = new Button(T.t("Use for this theme"));
            use.getStyleClass().add("ghost-button");
            use.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            use.setOnAction(e -> {
                if (ChromeFamilies.assign(ctx.settings, themeId, f.id)) refresh();
            });
            foot.getChildren().addAll(name, use);
        }
        box.getChildren().addAll(preview, foot);
        return box;
    }

    /** What sits inside the frame in the preview: a real panel body, drawn in the running theme's colours. */
    private Node desk(Theme theme) {
        VBox body = new VBox(8);
        body.setPadding(new Insets(14));
        for (int i = 0; i < 3; i++) {
            javafx.scene.layout.Region line = new javafx.scene.layout.Region();
            line.setPrefHeight(10);
            line.setMaxWidth(i == 2 ? 220 : Double.MAX_VALUE);
            line.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                    ChromeFrame.withAlpha(ChromeFrame.colour(theme.text), 0.16),
                    new javafx.scene.layout.CornerRadii(4), Insets.EMPTY)));
            body.getChildren().add(line);
        }
        Label caption = new Label(T.t("Window chrome"));
        caption.setTextFill(ChromeFrame.colour(theme.textDim));
        body.getChildren().add(caption);
        return body;
    }
}
