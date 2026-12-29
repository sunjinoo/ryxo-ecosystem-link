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
    /** The head of the library, kept so a detail page can put it back without rebuilding the cards. */
    private HBox libraryHead;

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
        libraryHead = head;

        content.getChildren().setAll(head, previewNote, grid);
        for (AppSkin s : AppSkins.all()) grid.getChildren().add(card(s));
    }

    private void refresh() {
        AppSkin current = ctx.appSkins.current();
        String saved = SkinMigration.skinFor(SkinMigration.flat(ctx.settings), AppSkins.defaultSkin().id);
        // A skin wearing a part of another skin has an id that names the pair. The library's question is which
        // catalogue entry is chosen, so it is asked of the base id: a composed skin is not a preview and must never
        // be reported as one, and the card that is chosen is the base skin's card.
        String baseId = current.id.contains("+") ? current.id.substring(0, current.id.indexOf('+')) : current.id;
        boolean previewing = !saved.equals(baseId);
        previewNote.setVisible(previewing);
        previewNote.setManaged(previewing);
        if (previewing) previewNote.setText(T.fmt("Previewing {0} - not saved", current.name));
        // What a composed interface is wearing, said where the library already speaks: the chosen skin, and the part
        // it borrowed. Nothing is claimed about the rest of the skin, because nothing else moved.
        String part = ctx.settings.getString("ui.skinPart", "");
        String from = ctx.settings.getString("ui.skinPartFrom", "");
        AppSkin source = from.isBlank() ? null : AppSkins.byId(from);
        boolean composed = !previewing && source != null && !part.isBlank() && current.id.contains("+");
        Label wearing = new Label(composed
                ? T.fmt("Wearing {0} from {1}", T.t(AppSkin.Part.valueOf(part).label), source.name)
                : "");
        wearing.getStyleClass().add("metric-note");
        wearing.setVisible(composed);
        wearing.setManaged(composed);
        if (content.getChildren().size() > 1 && content.getChildren().get(1) == previewNote
                && !content.getChildren().contains(wearing)) {
            content.getChildren().add(1, wearing);
        } else if (content.getChildren().contains(wearing)) {
            wearing.setVisible(composed);
        }
        for (Node n : grid.getChildren()) {
            if (n instanceof VBox box && box.getProperties().get("skin") instanceof AppSkin s) {
                box.setStyle(s.id.equals(baseId) ? "-fx-border-color: -dsx-accent; -fx-border-width: 1;" : "");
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

        Button details = new Button(T.t("Details"));
        details.getStyleClass().add("ghost-button");
        details.setId("skin-details-" + s.number);
        details.setOnAction(e -> showDetail(s));

        Button apply = new Button(T.t("Apply"));
        apply.getStyleClass().add("primary-button");
        apply.setOnAction(e -> { applyAndSave(s); refresh(); });

        // Wearing a skin is one press, and putting the previous one back is one press. Preview, Keep this skin,
        // Revert and Apply all existed to spell out a difference between "worn" and "saved" that only lives in this
        // code. The skin that was worn is written down when a new one is applied, and Undo puts it back.
        Button undo = new Button(T.t("Undo"));
        undo.getStyleClass().add("ghost-button");
        undo.setId("skin-undo-" + s.number);
        // Never disabled: an undo that is born disabled is a trap - the person sees the control, presses it, and
        // nothing happens. With nothing to go back to, the press returns to the default skin, which is the one place
        // a person can always land.
        undo.setOnAction(e -> { undoApply(); refresh(); });

        // A row that wraps rather than squeezes. The card is narrow in some skins, and an HBox with no minimums gave
        // the buttons less width than their labels need: Midnight Terminal drew "A..." and "Pre..." - a button whose
        // own name cannot be read. A minimum at each button's preferred width plus a wrapping container means the row
        // moves to a second line instead of eliding, whatever the skin and whatever the language.
        FlowPane actions = new FlowPane(6, 6, details, apply, undo);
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
        Node shot = com.dsx.ui.components.SkinCapture.builtIn(s.id, "dashboard", 330, 206);

        box.getChildren().addAll(titleRow);
        // The card that is on the screen says so, in the same place on every card, so "which one am I wearing" is
        // answered without comparing a border colour across twenty cards.
        String chosenId = SkinMigration.skinFor(SkinMigration.flat(ctx.settings), AppSkins.defaultSkin().id);
        if (chosenId.equals(s.id)) box.getChildren().add(chip(T.t("Applied"), true));
        box.getChildren().add(tagline);
        if (shot != null) box.getChildren().add(shot);
        box.getChildren().addAll(description, meta);
        if (showStatus) box.getChildren().add(status);
        box.getChildren().addAll(preview, actions);
        return box;
    }

    // ------------------------------------------------------------------ the page for one skin

    private void showDetail(AppSkin s) {
        content.getChildren().setAll(detailPage(s));
    }

    private void showLibrary() {
        content.getChildren().setAll(libraryHead, previewNote, grid);
        refresh();
    }

    /**
     * Everything one skin is, on its own page, with the three parts it can lend.
     *
     * <p>The card shows a skin; this page says what it is made of - its two palettes with the values it actually
     * paints, its typography, its geometry and motion, its structure, and its catalogue entry. Each part can be
     * applied on its own, and applying a part takes it from this skin onto the skin that is on screen now, so
     * nothing else about the interface changes.
     */
    private VBox detailPage(AppSkin s) {
        Button back = new Button(T.t("Back to the library"));
        back.getStyleClass().add("ghost-button");
        back.setMinWidth(Region.USE_PREF_SIZE);
        back.setId("skin-detail-back");
        back.setOnAction(e -> showLibrary());

        Label number = new Label(String.format("%02d", s.number));
        number.getStyleClass().add("eyebrow");
        Label name = new Label(s.name);
        name.getStyleClass().add("section-title");
        Label arabic = new Label(s.nameAr);
        arabic.getStyleClass().add("metric-note");
        HBox titleRow = com.dsx.i18n.I18n.rtl()
                ? new HBox(8, number, name, spacer(), arabic)
                : new HBox(8, number, name);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label tagline = new Label(T.t(s.tagline));
        tagline.getStyleClass().add("section-sub");
        tagline.setWrapText(true);
        Label description = new Label(T.t(s.description));
        description.getStyleClass().add("card-desc");
        description.setWrapText(true);

        VBox palette = new VBox(6,
                rowNode(T.t("Dark"), swatches(s.dark)));
        if (s.hasVariant()) palette.getChildren().add(rowNode(T.t("Light"), swatches(s.light)));

        VBox type = new VBox(3,
                row(T.t("Body font"), s.fontStack),
                row(T.t("Heading font"), s.headingStack),
                row(T.t("Mono font"), s.monoStack),
                row(T.t("Sizes"), T.fmt("{0} px body, {1} px title", num0(s.fontSize), num0(s.titleSize))));

        VBox shape = new VBox(3,
                row(T.t("Corner radius"), T.fmt("{0} px", num0(s.radius))),
                row(T.t("Padding"), T.fmt("{0} px", num0(s.pad))),
                row(T.t("Glow"), T.fmt("{0} of the accent", num2(s.glow))),
                row(T.t("Motion"), s.motionMs == 0 ? T.t("None") : T.fmt("{0} ms", String.valueOf(s.motionMs))));

        VBox catalogue = new VBox(3,
                row(T.t("Visual identity"), T.t(s.visualIdentity)),
                row(T.t("Appearance modes"), T.t(s.appearanceModes)),
                row(T.t("Required assets"), T.t(s.requiredAssets)),
                row(T.t("Dependencies"), T.t(s.dependencies)),
                row(T.t("Compatibility"), T.t(s.compatibility)),
                row(T.t("Install note"), T.t(s.installNote)));

        Button whole = new Button(T.t("Apply the whole skin"));
        whole.getStyleClass().add("primary-button");
        whole.setId("skin-apply-whole");
        whole.setMinWidth(Region.USE_PREF_SIZE);
        whole.setOnAction(e -> { applyAndSave(s); showLibrary(); });

        Button colours = partButton(s, AppSkin.Part.COLOURS, "skin-apply-colours");
        Button typeOnly = partButton(s, AppSkin.Part.TYPE, "skin-apply-type");
        Button shapeOnly = partButton(s, AppSkin.Part.SHAPE, "skin-apply-shape");
        FlowPane actions = new FlowPane(6, 6, whole, colours, typeOnly, shapeOnly);
        for (Node n : actions.getChildren()) {
            if (n instanceof javafx.scene.control.ButtonBase bb) bb.setMinWidth(Region.USE_PREF_SIZE);
        }

        Label partNote = new Label(T.t("A part is taken from this skin onto the skin you are wearing now. "
                + "Nothing else about the interface changes."));
        partNote.getStyleClass().add("metric-note");
        partNote.setWrapText(true);
        partNote.setMaxWidth(900);

        return new VBox(12, back, titleRow, tagline, description,
                card(T.t("Palette"), palette),
                card(T.t("Typography"), type),
                card(T.t("Shape and density"), shape),
                card(T.t("Catalogue"), catalogue),
                card(T.t("Apply"), new VBox(8, actions, partNote)));
    }

    private Button partButton(AppSkin s, AppSkin.Part part, String id) {
        Button b = new Button(T.fmt("Apply {0} only", T.t(part.label)));
        b.getStyleClass().add("ghost-button");
        b.setId(id);
        b.setOnAction(e -> applyPart(s, part));
        return b;
    }

    /** A section on the detail page: a title and a body, in the same card the rest of the application uses. */
    private VBox card(String title, Node body) {
        Label t = new Label(title);
        t.getStyleClass().add("card-title");
        VBox box = new VBox(6, t, body);
        box.getStyleClass().add("dsx-card");
        box.setPadding(new Insets(12, 14, 12, 14));
        return box;
    }

    /** The colours a skin paints with, shown as the values themselves so the page states what it will apply. */
    private Node swatches(AppSkin.Palette p) {
        FlowPane f = new FlowPane(10, 6);
        if (p == null) return f;
        String[][] pairs = {
                {"Background", p.bg}, {"Surface", p.surface}, {"Text", p.text}, {"Dimmed", p.textDim},
                {"Accent", p.accent}, {"Accent 2", p.accent2}, {"Success", p.success}, {"Danger", p.danger}};
        for (String[] pair : pairs) {
            pair[0] = T.t(pair[0]);
            Region chip = new Region();
            chip.setMinSize(14, 14);
            chip.setPrefSize(14, 14);
            chip.setMaxSize(14, 14);
            chip.setStyle("-fx-background-color: " + pair[1] + "; -fx-background-radius: 3; "
                    + "-fx-border-color: -dsx-border; -fx-border-radius: 3;");
            Label value = new Label(pair[0] + " " + pair[1]);
            value.getStyleClass().add("metric-note");
            HBox item = new HBox(5, chip, value);
            item.setAlignment(Pos.CENTER_LEFT);
            f.getChildren().add(item);
        }
        return f;
    }

    private static String num0(double v) { return String.valueOf(Math.round(v)); }

    private static String num2(double v) { return String.format(java.util.Locale.ROOT, "%.2f", v); }

    /**
     * Applies one part of {@code s} onto the skin that is on screen now, and records the pair.
     *
     * <p>What is written is the base skin's own id, the part, and where it came from, so a restart composes the same
     * interface instead of silently going back to a whole skin. The catalogue entry is never rewritten: the library
     * still shows which skin is chosen and which part it is wearing.
     */
    private void applyPart(AppSkin s, AppSkin.Part part) {
        AppSkin base = ctx.appSkins.current();
        AppSkin composed = base.wearing(part, s);
        if (!ctx.appSkins.apply(composed, ctx.appSkins.darkMode())) return;
        skinChosen();
        ctx.settings.set(SkinMigration.KEY_SKIN, base.id);
        ctx.settings.set("ui.skinPart", part.name());
        ctx.settings.set("ui.skinPartFrom", s.id);
        ctx.settings.save();
        ctx.notifications.info(T.t("Part of a skin applied"),
                T.fmt("Applied {0} from {1} onto {2}", T.t(part.label), s.name, base.name));
    }

    private void applyMode(AppSkin s, boolean dark) {
        String before = SkinMigration.skinFor(SkinMigration.flat(ctx.settings), AppSkins.defaultSkin().id);
        if (!ctx.appSkins.apply(s, dark)) return;
        if (!before.equals(s.id)) ctx.settings.set("ui.skinPrev", before);
        skinChosen();
        ctx.settings.set("ui.skinPart", "");
        ctx.settings.set("ui.skinPartFrom", "");
        ctx.settings.set(SkinMigration.KEY_SKIN, s.id);
        ctx.settings.set("ui.skinMode", dark ? "dark" : "light");
        ctx.settings.set("ui.skinMode." + s.id, dark ? "dark" : "light");
        ctx.settings.save();
        ctx.notifications.info(T.t("Application skin changed"), s.name);
    }

    private void applyAndSave(AppSkin s) {
        String before = SkinMigration.skinFor(SkinMigration.flat(ctx.settings), AppSkins.defaultSkin().id);
        if (!ctx.appSkins.apply(s)) return;
        if (!before.equals(s.id)) ctx.settings.set("ui.skinPrev", before);
        skinChosen();
        // a whole skin is whole: a part borrowed from another skin is not carried into it
        ctx.settings.set("ui.skinPart", "");
        ctx.settings.set("ui.skinPartFrom", "");
        ctx.settings.set(SkinMigration.KEY_SKIN, s.id);
        ctx.settings.set("ui.skinMode", s.darkByDefault ? "dark" : "light");
        ctx.settings.set("ui.skinMode." + s.id, s.darkByDefault ? "dark" : "light");
        ctx.settings.save();
        ctx.notifications.info(T.t("Application skin changed"), s.name);
    }

    /** Puts back the skin that was worn before the last Apply, and forgets it so Undo cannot ping-pong. */
    private void undoApply() {
        String previous = ctx.settings.getString("ui.skinPrev", "");
        AppSkin back = previous.isBlank() ? AppSkins.defaultSkin() : AppSkins.byId(previous);
        if (back == null) back = AppSkins.defaultSkin();
        if (com.dsx.core.BuildFlags.TEST_BUILD) {
            System.out.println("[skin-undo] previous='" + previous + "' back=" + back.id);
        }
        if (!ctx.appSkins.apply(back)) return;
        skinChosen();
        ctx.settings.set(SkinMigration.KEY_SKIN, back.id);
        ctx.settings.set("ui.skinPrev", "");
        ctx.settings.save();
        ctx.notifications.info(T.t("Application skin changed"), back.name);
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

    /** A labelled row whose value is a node, for the palette swatches. */
    private HBox rowNode(String key, Node value) {
        Label k = new Label(key);
        k.getStyleClass().add("metric-note");
        k.setMinWidth(130);
        HBox h = new HBox(8, k, value);
        h.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(value, Priority.ALWAYS);
        return h;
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
