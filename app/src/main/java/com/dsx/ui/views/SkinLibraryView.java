package com.dsx.ui.views;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.i18n.T;
import com.dsx.theme.SkinMigration;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Set;

/**
 * The application skin library: every skin with the metadata the specification asks for, the state it has really
 * reached, and apply, preview and default actions.
 *
 * The preview slot shows a capture only when one exists for that skin in this build. Until then it says so, in
 * the place a screenshot would be, rather than showing an invented image of a skin.
 */
public final class SkinLibraryView implements View {

    private final AppContext ctx;
    private final Shell shell;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private final FlowPane grid = new FlowPane(14, 14);
    private final Label previewNote = new Label();
    private boolean built;

    public SkinLibraryView(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        grid.setPrefWrapLength(1200);
        root.setContent(content);
    }

    @Override public String id() { return "skins"; }
    @Override public String title() { return "Skin Library"; }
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
        Label t = new Label(T.t("Application Skin Library"));
        t.getStyleClass().add("section-title");
        Label sub = new Label(T.t("Twenty complete interface identities. A skin changes how RYXO looks and never what it does, and it never touches your desktop theme."));
        sub.getStyleClass().add("section-sub");
        sub.setWrapText(true);

        previewNote.getStyleClass().add("metric-note");
        previewNote.setWrapText(true);
        previewNote.setVisible(false);
        previewNote.setManaged(false);

        Button reset = new Button(T.t("Reset to default"));
        reset.getStyleClass().add("ghost-button");
        reset.setMinWidth(Region.USE_PREF_SIZE);
        reset.setOnAction(e -> {
            AppSkin d = AppSkins.defaultSkin();
            applyAndSave(d);
            refresh();
        });

        HBox head = new HBox(12, new VBox(2, t, sub), spacer(), reset);
        head.setAlignment(Pos.CENTER_LEFT);

        content.getChildren().setAll(head, previewNote, grid);
        for (AppSkin s : AppSkins.all()) grid.getChildren().add(card(s));
    }

    private void refresh() {
        AppSkin current = ctx.appSkins.current();
        String saved = SkinMigration.skinFor(SkinMigration.flat(ctx.settings), AppSkins.defaultSkin().id);
        boolean previewing = !saved.equals(current.id);
        previewNote.setVisible(previewing);
        previewNote.setManaged(previewing);
        if (previewing) previewNote.setText(T.fmt("Previewing {0} - not saved", current.name));
        for (Node n : grid.getChildren()) {
            if (n instanceof VBox box && box.getProperties().get("skin") instanceof AppSkin s) {
                box.setStyle(s.id.equals(current.id) ? "-fx-border-color: -dsx-accent; -fx-border-width: 1;" : "");
            }
        }
    }


    private static String viewName(String id) {
        java.util.Map<String, String> table = com.dsx.i18n.I18n.active().strings;
        String name = table.get("nav." + id);
        if (name == null) name = table.get("page." + id + ".title");
        return name == null ? id : name;
    }

    private static final double CARD_TEXT_W = 322;

    private VBox card(AppSkin s) {
        VBox box = new VBox(8);
        box.getStyleClass().add("dsx-card");
        box.setPrefWidth(370);
        box.setMinWidth(330);
        box.getProperties().put("skin", s);

        Label number = new Label(String.format("%02d", s.number));
        number.getStyleClass().add("eyebrow");
        // The card's identity lives on the node that carries it, and it does not depend on the skin's paint: the id is
        // stable for a harness to find, and the accessible name says which card this is instead of leaving a screen
        // reader with the bare digits "01". Applying a skin only swaps the stylesheet, so the node and this name
        // survive it; anything that reads the accessibility tree finds the same card by the same name afterwards.
        number.setId("skin-card-number-" + s.number);
        number.setAccessibleRole(javafx.scene.AccessibleRole.TEXT);
        number.setAccessibleText(T.fmt("Card {0}: {1}", String.format("%02d", s.number), s.name));
        Label name = new Label(s.name);
        name.getStyleClass().add("card-title");
        name.setStyle("-fx-font-size: 15px;");
        // The Arabic name is the card's name in Arabic, so it belongs on an Arabic page and nowhere else: every other
        // string on this page follows the language it is showing, and Arabic script in the middle of a German card is
        // not a design, it is a field that was never asked about its language.
        Label arabic = new Label(s.nameAr);
        arabic.getStyleClass().add("metric-note");
        HBox titleRow = com.dsx.i18n.I18n.rtl()
                ? new HBox(8, number, name, spacer(), arabic)
                : new HBox(8, number, name);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        javafx.scene.Node tagline = com.dsx.ui.WrappedText.of(T.t(s.tagline), 44, 2, "metric-note");

        // The description sizes the card. It used to be cut at five lines, which was a budget measured in English:
        // English never reached it (zero of twenty cards truncated), while every Arabic card did (twelve of twenty
        // ended in an ellipsis), because Arabic needs more lines for the same content. The ceiling below is only a
        // guard against one runaway string producing a card taller than the window; it is not a fit.
        javafx.scene.Node description = com.dsx.ui.WrappedText.of(T.t(s.description), 44, 10, "card-desc");

        VBox meta = new VBox(3,
                row(T.t("Appearance modes"), T.t(s.appearanceModes)),
                row(T.t("Required assets"), T.t(s.requiredAssets)),
                row(T.t("Dependencies"), T.t(s.dependencies)),
                row(T.t("Compatibility"), T.t(s.compatibility)),
                row(T.t("Package size"), s.packageSize()));

        Set<String> captures = AppSkins.capturesFor(s.id);
        // Internal build and QA state - implemented, build verified, visually verified N/7, tested here, tested on
        // Windows - on a card in a page of the shipping app. A customer-facing application never shows that, so the
        // row is built only in a test build: nothing is deleted, the harness that reads it still finds it, and a
        // release build ends the card at its action buttons.
        final boolean showStatus = com.dsx.core.BuildFlags.TEST_BUILD;
        // a chip that cannot fit its own label is worse than one that wraps, so the row wraps and each chip
        // keeps the width its text needs
        javafx.scene.layout.FlowPane status = new javafx.scene.layout.FlowPane(6, 6,
                chip(T.t("Implemented"), true),
                chip(T.t("Build verified"), true),
                chip(T.t("Visually verified") + " " + captures.size() + "/7", !captures.isEmpty()),
                chip(T.t("Tested here"), !captures.isEmpty()),
                chip(T.t("Tested on Windows"), false));

        javafx.scene.Node preview = com.dsx.ui.WrappedText.of(captures.isEmpty()
                ? T.t("No capture from the running application yet")
                : T.t("Captured views") + ": " + captures.stream().map(SkinLibraryView::viewName)
                        .collect(java.util.stream.Collectors.joining(T.listSep())), 44, 3, "metric-note");

        Button apply = new Button(T.t("Apply"));
        apply.getStyleClass().add("primary-button");
        apply.setOnAction(e -> { applyAndSave(s); refresh(); });

        Button previewBtn = new Button(T.t("Preview"));
        previewBtn.getStyleClass().add("ghost-button");
        previewBtn.setOnAction(e -> {
            if (ctx.appSkins.apply(s)) {
                com.dsx.theme.SceneStyles.setThemeChosen(false);
                ctx.notifications.info(T.t("Previewing a skin"), T.fmt("Previewing {0} - not saved", s.name));
                refresh();
            }
        });

        Button keep = new Button(T.t("Keep this skin"));
        keep.getStyleClass().add("ghost-button");
        keep.setOnAction(e -> { applyAndSave(s); refresh(); });

        Button revert = new Button(T.t("Revert"));
        revert.getStyleClass().add("ghost-button");
        revert.setOnAction(e -> {
            String savedId = SkinMigration.skinFor(SkinMigration.flat(ctx.settings), AppSkins.defaultSkin().id);
            ctx.appSkins.apply(savedId);
            refresh();
        });

        // A row that wraps rather than squeezes. The card is narrow in some skins, and an HBox with no minimums gave
        // the buttons less width than their labels need: Midnight Terminal drew "A..." and "Pre..." - a button whose
        // own name cannot be read. A minimum at each button's preferred width plus a wrapping container means the row
        // moves to a second line instead of eliding, whatever the skin and whatever the language.
        FlowPane actions = new FlowPane(6, 6, apply, previewBtn, keep, revert);
        if (s.hasVariant()) {
            // the four skins that carry both palettes expose the choice here; a skin without a light palette
            // shows no control rather than a control that would do nothing
            Button lightMode = new Button(T.t("Light"));
            lightMode.getStyleClass().add("ghost-button");
            lightMode.setOnAction(e -> { applyMode(s, false); refresh(); });
            Button darkMode = new Button(T.t("Dark"));
            darkMode.getStyleClass().add("ghost-button");
            darkMode.setOnAction(e -> { applyMode(s, true); refresh(); });
            actions.getChildren().addAll(new Label(T.t("Variant")), lightMode, darkMode);
        }
        for (Node n : actions.getChildren()) {
            if (n instanceof javafx.scene.control.ButtonBase bb) bb.setMinWidth(Region.USE_PREF_SIZE);
        }
        actions.setAlignment(Pos.CENTER_LEFT);

        // the real application with this skin applied, taken from the dashboard view: the rail, the top bar, the widget
        // cards and the content area together, which is what shows a skin rather than a page. A card with no capture
        // adds no node, so nothing is drawn in its place.
        Node shot = com.dsx.ui.components.SkinCapture.builtIn(s.id, "dashboard", 340, 132);

        box.getChildren().addAll(titleRow, tagline);
        if (shot != null) box.getChildren().add(shot);
        box.getChildren().addAll(description, meta);
        if (showStatus) box.getChildren().add(status);
        box.getChildren().addAll(preview, actions);
        return box;
    }

    private void applyMode(AppSkin s, boolean dark) {
        if (!ctx.appSkins.apply(s, dark)) return;
        skinChosen();
        ctx.settings.set(SkinMigration.KEY_SKIN, s.id);
        ctx.settings.set("ui.skinMode", dark ? "dark" : "light");
        ctx.settings.set("ui.skinMode." + s.id, dark ? "dark" : "light");
        ctx.settings.save();
        ctx.notifications.info(T.t("Application skin changed"), s.name);
    }

    private void applyAndSave(AppSkin s) {
        if (!ctx.appSkins.apply(s)) return;
        skinChosen();
        ctx.settings.set(SkinMigration.KEY_SKIN, s.id);
        ctx.settings.set("ui.skinMode", s.darkByDefault ? "dark" : "light");
        ctx.settings.set("ui.skinMode." + s.id, s.darkByDefault ? "dark" : "light");
        ctx.settings.save();
        ctx.notifications.info(T.t("Application skin changed"), s.name);
    }

    /** A skin was chosen, so the skin owns the interface chrome again and the theme stops governing it. */
    private void skinChosen() {
        com.dsx.theme.SceneStyles.setThemeChosen(false);
        ctx.settings.set("ui.themeChosen", false);
        ctx.settings.save();
        javafx.scene.Node root = node() == null ? null : node().getScene() == null ? null : node().getScene().getRoot();
        if (root != null) {
            com.dsx.ui.SkinText.paint(root, ctx.appSkins.current(), ctx.appSkins.darkMode());
        }
    }

    private HBox row(String key, String value) {
        Label k = new Label(key);
        k.getStyleClass().add("metric-note");
        k.setMinWidth(130);
        Label v = new Label(value);
        v.getStyleClass().add("card-desc");
        v.setWrapText(true);
        HBox h = new HBox(8, k, v);
        h.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(v, Priority.ALWAYS);
        return h;
    }

    private Label chip(String text, boolean on) {
        Label l = new Label(text);
        l.setMinWidth(Region.USE_PREF_SIZE);
        l.getStyleClass().add("badge");
        l.getStyleClass().add(on ? "badge-ok" : "badge-info");
        return l;
    }

    private Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }
}
