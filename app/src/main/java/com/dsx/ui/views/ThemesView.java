package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.Log;
import com.dsx.theme.SkinText;
import com.dsx.theme.Theme;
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
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Consumer;

/** Theme engine: fourteen built-in themes, the 416-skin library, a live editor, import and export. */
public final class ThemesView implements View {
    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final HBox body = new HBox(16);
    private final FlowPane gallery = new FlowPane(12, 12);
    private final VBox editor = new VBox(10);
    private Theme draft = new Theme();
    private boolean built;
    private final ComboBox<String> scopeBox = new ComboBox<>();
    private final ComboBox<String> targetBox = new ComboBox<>();
    private final TextField search = new TextField();
    private final Label countLabel = new Label();
    private int limit = 48;

    public ThemesView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    }

    @Override public String id() { return "themes"; }
    @Override public String title() { return "Theme Engine"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() {
        if (!built) build();
        refreshGallery();
        String want = System.getProperty("dsx.detail", "");
        if (!want.isEmpty()) {
            for (Theme th : Themes.all()) if (th.id.equals(want)) {
                try { openDetail(th); } catch (RuntimeException ex) { Log.error("detail page failed", ex); }
                break;
            }
        }
    }

    private void build() {
        built = true;
        VBox content = new VBox(14);
        content.setPadding(new Insets(18, 20, 26, 20));

        VBox titles = new VBox(2);
        Label t = new Label(T.t("Theme engine"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Every colour, font and corner radius is applied to the whole application instantly. Nothing needs a restart."));
        sub.getStyleClass().add("section-sub");
        titles.getChildren().addAll(t, sub);

        HBox perf = new HBox(10);
        perf.setAlignment(Pos.CENTER_LEFT);
        CheckBox reduce = new CheckBox(T.t("Performance mode: reduce visual effects and glow"));
        reduce.setSelected(ctx.themeEngine.reduceEffects());
        reduce.setOnAction(e -> {
            ctx.themeEngine.setReduceEffects(reduce.isSelected());
            ctx.settings.set("ui.reduceEffects", reduce.isSelected());
            ctx.settings.save();
            shell.refreshThemeChips(ctx.themeEngine.current());
        });
        perf.getChildren().add(reduce);

        scopeBox.getItems().addAll(T.t("All skins"), T.t("Comprehensive"), T.t("Component"));
        scopeBox.getSelectionModel().selectFirst();
        targetBox.getItems().addAll(T.t("Every element"), T.t("taskbar"), T.t("files"), T.t("clock"), T.t("window-frame"), T.t("open-apps"), T.t("lock-screen"));
        targetBox.getSelectionModel().selectFirst();
        search.setPromptText(T.t("Search by name or identity"));
        search.setPrefWidth(240);
        search.setMinWidth(160);
        scopeBox.setPrefWidth(150);
        targetBox.setPrefWidth(170);
        scopeBox.setOnAction(e -> { limit = 48; refreshGallery(); });
        targetBox.setOnAction(e -> { limit = 48; refreshGallery(); });
        search.textProperty().addListener((o, a, b) -> { limit = 48; refreshGallery(); });
        countLabel.getStyleClass().add("metric-note");
        Button more = new Button(T.t("Show more"));
        more.getStyleClass().add("ghost-button");
        more.setOnAction(e -> { limit += 48; refreshGallery(); });
        HBox filterRow = new HBox(8, scopeBox, targetBox, search);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        HBox filterRow2 = new HBox(10, countLabel, more);
        filterRow2.setAlignment(Pos.CENTER_LEFT);
        VBox filters = new VBox(6, filterRow, filterRow2);

        VBox left = new VBox(12);
        Label galleryTitle = new Label(T.t("THEME LIBRARY"));
        galleryTitle.getStyleClass().add("card-title");
        left.getChildren().addAll(galleryTitle, filters, gallery);
        HBox.setHgrow(left, Priority.ALWAYS);

        Card editorCard = new Card(T.t("THEME EDITOR")).withAccentBar();
        editorCard.setPrefWidth(400);
        editorCard.setMinWidth(400);
        editorCard.setBody(editor);
        buildEditor();

        body.getChildren().addAll(left, editorCard);
        content.getChildren().addAll(titles, perf, body);
        root.setContent(content);
    }

    private void refreshGallery() {
        gallery.getChildren().clear();
        String scope = T.en(scopeBox.getValue());
        String target = T.en(targetBox.getValue());
        String q = search.getText() == null ? "" : search.getText().trim().toLowerCase();
        List<Theme> matching = new java.util.ArrayList<>();
        for (Theme th : Themes.all()) {
            if ("Comprehensive".equals(scope) && !"comprehensive".equals(th.scope)) continue;
            if ("Component".equals(scope) && !"component".equals(th.scope)) continue;
            if (target != null && !"Every element".equals(target) && !target.equals(th.target)) continue;
            if (!q.isEmpty() && !(th.name.toLowerCase().contains(q) || th.description.toLowerCase().contains(q)
                    || th.id.contains(q))) continue;
            matching.add(th);
        }
        int shown = Math.min(limit, matching.size());
        long t0 = System.nanoTime();
        for (int i = 0; i < shown; i++) gallery.getChildren().add(themeCard(matching.get(i)));
        Log.info("theme grid: " + shown + " cards in " + (System.nanoTime() - t0) / 1_000_000.0 + " ms ("
                + (com.dsx.ui.components.ThemePreview.CHIPS ? "chips" : "preview") + ")");
        countLabel.setText(T.fmt("showing {0} of {1} matching skins, {2} in the library", shown, matching.size(), Themes.all().size()));
    }

    /**
     * One entry's own page, shown inside the application rather than in a dialog window: the skin applied at
     * size, every value it sets, and the description generated from those values. Back returns to the grid.
     */
    void openDetail(Theme th) {
        com.dsx.ui.components.ThemePreview big = new com.dsx.ui.components.ThemePreview(th, 940, 340);
        big.drawOnce();

        Label name = new Label(th.name);
        name.getStyleClass().add("page-title");
        Label kind = new Label(T.t(Themes.isBuiltIn(th.id) ? "BUILT-IN"
                : ("component".equals(th.scope) ? "PARTIAL" : "CUSTOM")));
        kind.getStyleClass().addAll("badge", "badge-info");
        kind.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox head = new HBox(10, name, kind);
        head.setAlignment(Pos.CENTER_LEFT);

        javafx.scene.text.Text body = new javafx.scene.text.Text(SkinText.describe(th));
        body.getStyleClass().add("card-desc");
        body.setWrappingWidth(900);
        body.setTextAlignment(com.dsx.i18n.I18n.rtl()
                ? javafx.scene.text.TextAlignment.RIGHT : javafx.scene.text.TextAlignment.LEFT);

        GridPane facts = new GridPane();
        facts.setHgap(26);
        facts.setVgap(7);
        String[][] values = {
                {"Background", th.bg}, {"Surface", th.surface},
                {"Border", th.border + " at " + trim(th.borderWidth) + " px"},
                {"Text", th.text + " / " + th.textDim}, {"Accent", th.accent}, {"Second accent", th.accent2},
                {"Corners", trim(th.radius) + " px"}, {"Shadow", trim(th.shadowBlur) + " px"},
                {"Type", (th.headingFont == null || th.headingFont.isEmpty() ? th.fontFamily : th.headingFont)
                        + " / " + trim(th.fontSize) + " px"},
                {"Chips", th.chipRadius >= 100 ? "pill" : trim(th.chipRadius) + " px"},
                {"Background style", th.bgStyle},
                {"Changes", "component".equals(th.scope)
                        ? ("only " + th.target + "; the rest keeps the current skin") : "the whole interface"},
        };
        int r = 0;
        for (String[] v : values) {
            Label k = new Label(T.t(v[0]));
            k.getStyleClass().add("metric-note");
            facts.add(k, 0, r);
            facts.add(new Label(v[1]), 1, r);
            r++;
        }

        Button apply = new Button(T.t("Apply"));
        apply.getStyleClass().add("primary-button");
        apply.setOnAction(e -> { applyTheme(th); back(); });
        Button edit = new Button(T.t("Edit"));
        edit.getStyleClass().add("ghost-button");
        edit.setOnAction(e -> { draft = th.copy(); draft.id = th.id + "-copy"; draft.name = th.name + " copy"; buildEditor(); back(); });
        Button close = new Button(T.t("Back"));
        close.getStyleClass().add("ghost-button");
        close.setOnAction(e -> back());

        Card card = new Card(th.name.toUpperCase()).withAccentBar();
        VBox pane = new VBox(14, head, big, body, facts, new HBox(8, apply, edit, close));
        card.setBody(pane);

        previousContent = root.getContent();
        root.setContent(card);
    }

    private Node previousContent;

    private void back() {
        root.setContent(previousContent == null ? new VBox() : previousContent);
        refreshGallery();
    }

    /** Applies a theme or a component skin and records the choice, the same way a card's Apply does. */
    private void applyTheme(Theme th) {
        if ("component".equals(th.scope)) {
            if (ctx.themeEngine.applyComponent(th)) {
                ctx.settings.set("ui.theme", th.id);
                ctx.settings.set("ui.themeBase", ctx.themeEngine.base().id);
                ctx.settings.save();
                ctx.notifications.success("Component skin applied", th.name + " - " + th.effectSummary());
            } else {
                ctx.notifications.warn("Not applied", th.effectSummary());
            }
        } else {
            ctx.themeEngine.apply(th);
            ctx.settings.set("ui.theme", th.id);
            ctx.settings.set("ui.themeBase", th.id);
            ctx.settings.save();
            ctx.notifications.success("Skin applied", th.name + " - " + th.effectSummary());
        }
        shell.refreshThemeChips(ctx.themeEngine.current());
        draft = th.copy();
        buildEditor();
        refreshGallery();
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    /** The old swatch row, kept behind the switch so the two can be measured against each other. */
    private Node chips(Theme th) {
        HBox sw = new HBox(4);
        for (String hex : new String[]{th.bg, th.surface, th.accent, th.accent2, th.text}) {
            Region r = new Region();
            r.getStyleClass().add("swatch");
            r.setPrefSize(30, 20);
            r.setStyle("-fx-background-color: " + hex + ";");
            sw.getChildren().add(r);
        }
        return sw;
    }

    private Node themeCard(Theme th) {
        Card c = new Card(th.name.toUpperCase());
        c.setPrefWidth(268);
        c.setPrefHeight(com.dsx.ui.components.ThemePreview.CHIPS ? 206 : 292);
        // the description is a wrapped Text node, not a label: in a mirrored (Arabic) card a wrapped label
        // measures its lines against the wrong edge and spills out of the card
        javafx.scene.text.Text desc = new javafx.scene.text.Text(SkinText.fit(SkinText.describe(th), 34, 3));
        desc.getStyleClass().add("card-desc");
        // one left edge per description: the text follows the reading direction of the interface,
        // so an English card is flush left and an Arabic card is flush right
        desc.setTextAlignment(com.dsx.i18n.I18n.rtl()
                ? javafx.scene.text.TextAlignment.RIGHT : javafx.scene.text.TextAlignment.LEFT);

        // the card previews the theme as a miniature window drawn with that theme's own values, not as chips
        Node preview = com.dsx.ui.components.ThemePreview.CHIPS ? chips(th) : new com.dsx.ui.components.ThemePreview(th, 244, 104);
        if (!com.dsx.ui.components.ThemePreview.CHIPS) {
            preview.getStyleClass().add("theme-preview");
            preview.setCursor(javafx.scene.Cursor.HAND);
            preview.setOnMouseClicked(e -> openDetail(th));
        }

        boolean active = th.id.equals(ctx.themeEngine.current().id);
        Label badge = new Label(T.t(active ? "ACTIVE" : (Themes.isBuiltIn(th.id) ? "BUILT-IN" : "CUSTOM")));
        badge.getStyleClass().addAll("badge", active ? "badge-ok" : "badge-info");
        badge.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

        Button apply = new Button(T.t(active ? "Applied" : "Apply"));
        apply.getStyleClass().add(active ? "ghost-button" : "primary-button");
        apply.setDisable(active);
        apply.setOnAction(e -> {
            if ("component".equals(th.scope)) {
                boolean ok = ctx.themeEngine.applyComponent(th);
                if (ok) {
                    ctx.settings.set("ui.theme", th.id);
                    ctx.settings.set("ui.themeBase", ctx.themeEngine.base().id);
                    ctx.settings.save();
                    ctx.notifications.success("Component skin applied", th.name + " - " + th.effectSummary());
                } else {
                    ctx.notifications.warn("Not applied", th.effectSummary());
                }
            } else {
                ctx.themeEngine.apply(th);
                ctx.settings.set("ui.theme", th.id);
                ctx.settings.set("ui.themeBase", th.id);
                ctx.settings.save();
                ctx.notifications.success("Skin applied", th.name + " - " + th.effectSummary());
            }
            shell.refreshThemeChips(ctx.themeEngine.current());
            draft = th.copy();
            buildEditor();
            refreshGallery();
        });

        Button edit = new Button(T.t("Edit"));
        edit.getStyleClass().add("ghost-button");
        edit.setOnAction(e -> { draft = th.copy(); draft.id = th.id + "-copy"; draft.name = th.name + " copy"; buildEditor(); });

        javafx.scene.layout.FlowPane actions = new javafx.scene.layout.FlowPane(6, 6, apply, edit);
        VBox box = new VBox(8, desc, preview, actions);
        box.setAlignment(Pos.TOP_LEFT);
        c.setBody(box);
        c.headerRight(badge);
        return c;
    }

    private ColorPicker picker(String label, String value, Consumer<String> setter) {
        ColorPicker p = new ColorPicker(Color.web(value));
        p.setPrefWidth(186);
        p.setMinWidth(186);
        p.setStyle("-fx-color-label-visible: true;");
        p.setOnAction(e -> {
            String hex = toHex(p.getValue());
            setter.accept(hex);
            applyDraft();
        });
        return p;
    }

    private void buildEditor() {
        editor.getChildren().clear();
        if (draft == null || draft.name == null) draft = ctx.themeEngine.current().copy();

        TextField name = new TextField(draft.name);
        name.textProperty().addListener((o, a, b) -> { draft.name = b; });
        VBox nameBox = new VBox(3, small("NAME"), name);

        GridPane colors = new GridPane();
        colors.setHgap(10);
        colors.setVgap(8);
        int row = 0;
        colors.add(small("BACKGROUND"), 0, row);
        colors.add(small("SURFACE"), 1, row);
        row++;
        colors.add(picker("bg", draft.bg, v -> draft.bg = v), 0, row);
        colors.add(picker("surface", draft.surface, v -> draft.surface = v), 1, row);
        row++;
        colors.add(small("ACCENT"), 0, row);
        colors.add(small("SECOND ACCENT"), 1, row);
        row++;
        colors.add(picker("accent", draft.accent, v -> draft.accent = v), 0, row);
        colors.add(picker("accent2", draft.accent2, v -> draft.accent2 = v), 1, row);
        row++;
        colors.add(small("TEXT"), 0, row);
        colors.add(small("BORDER"), 1, row);
        row++;
        colors.add(picker("text", draft.text, v -> draft.text = v), 0, row);
        colors.add(picker("border", draft.border, v -> draft.border = v), 1, row);

        ComboBox<String> fonts = new ComboBox<>();
        fonts.getItems().addAll(Font.getFamilies());
        fonts.setValue(draft.fontFamily);
        fonts.setPrefWidth(200);
        fonts.setOnAction(e -> { draft.fontFamily = fonts.getValue(); applyDraft(); });

        Slider size = new Slider(10, 18, draft.fontSize);
        size.setShowTickLabels(true);
        size.setMajorTickUnit(2);
        size.valueProperty().addListener((o, a, b) -> { draft.fontSize = b.doubleValue(); applyDraft(); });

        Slider radius = new Slider(0, 26, draft.radius);
        radius.valueProperty().addListener((o, a, b) -> { draft.radius = b.doubleValue(); applyDraft(); });

        Slider glow = new Slider(0, 1, draft.glow);
        glow.valueProperty().addListener((o, a, b) -> { draft.glow = b.doubleValue(); applyDraft(); });

        Button applyNow = new Button(T.t("Apply to application"));
        applyNow.getStyleClass().add("primary-button");
        applyNow.setOnAction(e -> {
            ctx.themeEngine.apply(draft);
            shell.refreshThemeChips(draft);
            ctx.notifications.info("Theme applied", draft.name + " is now live across the whole application.");
        });

        Button save = new Button(T.t("Save as theme"));
        save.getStyleClass().add("ghost-button");
        save.setOnAction(e -> {
            if (draft.name == null || draft.name.isBlank()) draft.name = "My theme";
            String base = draft.name.toLowerCase().replaceAll("[^a-z0-9]+", "-");
            if (base.isBlank()) base = "theme";
            draft.id = base + "-" + (System.currentTimeMillis() % 10000);
            Themes.save(draft);
            ctx.settings.set("ui.theme", draft.id);
            ctx.settings.save();
            ctx.themeEngine.apply(draft);
            shell.refreshThemeChips(draft);
            refreshGallery();
            ctx.notifications.success("Theme saved", draft.name + " saved to your theme library.");
        });

        Button export = new Button(T.t("Export"));
        export.getStyleClass().add("ghost-button");
        export.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Export theme");
            fc.setInitialFileName((draft.id == null ? "theme" : draft.id) + ".json");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Theme JSON", "*.json"));
            File f = fc.showSaveDialog(shell.stage());
            if (f == null) return;
            try {
                Files.write(f.toPath(), Themes.exportJson(draft).getBytes(StandardCharsets.UTF_8));
                ctx.notifications.success("Theme exported", f.getAbsolutePath());
            } catch (Exception ex) {
                Log.error("theme export failed", ex);
                ctx.notifications.error("Export failed", Log.describe(ex));
            }
        });

        Button importBtn = new Button(T.t("Import"));
        importBtn.getStyleClass().add("ghost-button");
        importBtn.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Import theme");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Theme JSON", "*.json"));
            File f = fc.showOpenDialog(shell.stage());
            if (f == null) return;
            try {
                Theme t = Themes.importFile(f.toPath());
                draft = t.copy();
                buildEditor();
                refreshGallery();
                ctx.notifications.success("Theme imported", t.name);
            } catch (Exception ex) {
                Log.error("theme import failed", ex);
                ctx.notifications.error("Import failed", Log.describe(ex));
            }
        });

        Button delete = new Button(T.t("Delete"));
        delete.getStyleClass().addAll("ghost-button", "danger-button");
        delete.setOnAction(e -> {
            if (Themes.isBuiltIn(draft.id)) {
                ctx.notifications.warn("Built-in theme", "Built-in themes cannot be deleted.");
                return;
            }
            Themes.delete(draft.id);
            refreshGallery();
            ctx.notifications.info("Theme deleted", draft.name);
        });

        HBox actions = new HBox(6, applyNow, save);
        HBox actions2 = new HBox(6, export, importBtn, delete);
        VBox sliders = new VBox(6, small("FONT FAMILY"), fonts, small("FONT SIZE"), size, small("CORNER RADIUS"), radius, small("GLOW STRENGTH"), glow);

        editor.getChildren().addAll(nameBox, colors, sliders, actions, actions2);
    }

    private void applyDraft() {
        ctx.themeEngine.apply(draft);
        shell.refreshThemeChips(draft);
    }

    private static Label small(String s) {
        Label l = new Label(T.t(s));
        l.getStyleClass().add("card-title");
        return l;
    }

    private static String toHex(Color c) {
        return String.format("#%02X%02X%02X", (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
    }
}
