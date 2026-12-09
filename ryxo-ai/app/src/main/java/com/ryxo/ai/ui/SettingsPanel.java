package com.ryxo.ai.ui;

import com.ryxo.ai.core.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import java.io.File;

/** Settings as a side panel, so the conversation stays where it is while you change something. */
public final class SettingsPanel {

    private final Scene scene;
    private final Runnable onThemeChange;
    private final Runnable onLanguageChange;
    private final VBox box = new VBox(12);
    /** The panel is 320 wide with 14 of padding a side, so a paragraph may use this much of it. */
    private static final double CONTENT_WIDTH = 320 - 14 - 14;

    public SettingsPanel(Scene scene, Runnable onThemeChange, Runnable onLanguageChange) {
        this.scene = scene;
        this.onThemeChange = onThemeChange;
        this.onLanguageChange = onLanguageChange;
    }

    public Region build() {
        box.getStyleClass().add("panel");
        box.setPrefWidth(320);
        box.setPadding(new Insets(14));
        refresh();
        return box;
    }

    public void refresh() {
        box.getChildren().clear();
        Label title = new Label(I18n.t("Settings"));
        title.getStyleClass().add("brand");

        CheckBox dark = new CheckBox(I18n.t("Dark mode"));
        dark.setSelected(App.settings.getBool("appearance.dark", true));
        dark.setOnAction(e -> {
            App.settings.set("appearance.dark", dark.isSelected());
            App.settings.set("appearance.mode", dark.isSelected() ? "dark" : "light");
            // The switch still works: it moves to the default skin of the side it lands on, and keeps a skin that
            // already matches, so the two controls never disagree about what is on screen.
            Skins.Skin now = currentSkin();
            if (now.dark != dark.isSelected()) {
                Skins.Skin next = Skins.forMode(dark.isSelected());
                App.settings.set("appearance.skin", next.id);
                App.settings.set("appearance.accent", "");
            }
            onThemeChange.run();
            refresh();
        });

        // Five names in a row were cut to "Day...", "Midn...", "Obsi..." in the settings column, so each skin gets
        // its own line and its name in full.
        javafx.scene.layout.VBox skins = new javafx.scene.layout.VBox(4);
        Skins.Skin chosen = currentSkin();
        for (Skins.Skin k : Skins.ALL) {
            Button b = new Button(I18n.or("skin." + k.id, k.name));
            b.setMaxWidth(Double.MAX_VALUE);
            b.setAlignment(Pos.CENTER_LEFT);
            b.setStyle("-fx-background-color:" + k.card + ";-fx-text-fill:" + k.text + ";-fx-border-color:"
                    + (k.id.equals(chosen.id) ? k.accent : k.line) + ";-fx-border-radius:8;-fx-background-radius:8;");
            b.setOnAction(e -> {
                App.settings.set("appearance.skin", k.id);
                App.settings.set("appearance.dark", k.dark);
                App.settings.set("appearance.mode", k.dark ? "dark" : "light");
                // A skin carries its own accent; an older accent choice would otherwise repaint over it.
                App.settings.set("appearance.accent", "");
                onThemeChange.run();
                refresh();
            });
            skins.getChildren().add(b);
        }

        HBox accents = new HBox(6);
        accents.setAlignment(Pos.CENTER_LEFT);
        String current = Theme.accentHex(App.settings.getString("appearance.accent", Theme.ACCENT_BLUE));
        for (int i = 0; i < Theme.ACCENTS.length; i++) {
            final String hex = Theme.ACCENTS[i];
            Button b = new Button(Theme.ACCENT_NAMES[i]);
            b.setStyle("-fx-background-color:" + hex + ";-fx-text-fill:" + (i == 3 ? "#1a1205" : "white")
                    + ";-fx-background-radius:8;");
            if (hex.equalsIgnoreCase(current)) b.setStyle(b.getStyle() + "-fx-border-color:white;-fx-border-radius:8;");
            b.setOnAction(e -> {
                App.settings.set("appearance.accent", hex);
            App.settings.set("appearance.mode", App.settings.getBool("appearance.dark", true) ? "dark" : "light");
                onThemeChange.run();
                refresh();
            });
            accents.getChildren().add(b);
        }

        ComboBox<String> language = new ComboBox<String>();
        language.getItems().addAll(I18n.AVAILABLE);
        language.setValue(App.settings.getString("language.ui", "ar"));
        language.setOnAction(e -> {
            String lang = language.getValue();
            App.settings.set("language.ui", lang);
            I18n.load(lang);
            // Build the window again, so every label, button and page speaks the new language at once.
            javafx.application.Platform.runLater(onLanguageChange);
        });

        java.util.List<javafx.scene.Node> children = new java.util.ArrayList<javafx.scene.Node>();
        children.addAll(java.util.Arrays.<javafx.scene.Node>asList(title,
                section(I18n.t("settings.appearance")), skins, dark, accents,
                section(I18n.t("settings.language")), language,
                section(I18n.t("settings.personal")), personalBox(),
                section(I18n.t("settings.desktop")), connectBox(), linkBox()));
        // Internet access exists only where the edition includes it: in Lite the control is not built at all, so there
        // is nothing to switch on rather than a switch that refuses.
        // The ecosystem entry is written again when this view is opened, and the peers that open under the same
        // code are listed. With no code nothing is written and nothing is listed, which is the default state.
        if (App.editions != null && App.editions.active().has("ecosystem-link")) {
            com.ryxo.ai.link.EcosystemLink.write(com.ryxo.ai.link.EcosystemLink.SELF, App.editions.activeId());
            children.add(section(I18n.t("settings.ecosystem")));
            // One sentence per app, in the state it is actually in: linked, no file, a different code, an older format.
            // "no file" and "a different code" are different things to a person, and neither means "wrong edition".
            java.util.List<com.ryxo.ai.link.EcosystemLink.Peer> states = com.ryxo.ai.link.EcosystemLink.states();
            java.util.List<String> linked = new java.util.ArrayList<String>();
            for (com.ryxo.ai.link.EcosystemLink.Peer p : states) if (p.linked) linked.add(p.app);
            if (!linked.isEmpty()) {
                children.add(Paragraph.of(I18n.t("settings.ecosystem.linked",
                        "apps", String.join(", ", linked)), "dim", CONTENT_WIDTH));
            }
            if (com.ryxo.ai.link.EcosystemLink.code() == null) {
                children.add(Paragraph.of(I18n.t("settings.ecosystem.noCode"), "dim", CONTENT_WIDTH));
            } else {
                for (com.ryxo.ai.link.EcosystemLink.Peer p : states) {
                    if (p.linked) continue;
                    String key = "settings.ecosystem.state." + ("desktop".equals(p.app) ? "desktop." : "") + p.state;
                    children.add(Paragraph.of(I18n.t(key), "dim", CONTENT_WIDTH));
                }
            }
        }
        if (App.internet != null && App.internet.available()) {
            children.add(section(I18n.t("settings.internet")));
            children.add(internetBox());
        }
        children.addAll(java.util.Arrays.<javafx.scene.Node>asList(section(I18n.t("settings.about")), aboutBox()));
        box.getChildren().addAll(children);
    }

    /** The linked peers as a person reads them: "desktop", "desktop and player". */
    private static String peerNames(java.util.List<com.ryxo.ai.link.EcosystemLink.Peer> peers) {
        StringBuilder b = new StringBuilder();
        for (com.ryxo.ai.link.EcosystemLink.Peer p : peers) {
            if (b.length() > 0) b.append(", ");
            b.append(p.app);
        }
        return b.toString();
    }

    /** The skin on screen, read the same way the window reads it, so the highlighted chip is the real one. */
    private static Skins.Skin currentSkin() {
        String id = App.settings.getString("appearance.skin", "");
        if (!id.isEmpty()) return Skins.byId(id);
        String mode = App.settings.getString("appearance.mode", "");
        boolean dark = mode.isEmpty() ? App.settings.getBool("appearance.dark", true) : "dark".equalsIgnoreCase(mode);
        return Skins.forMode(dark);
    }

    private Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("dim");
        return l;
    }

    /**
     * The person's own instructions and the length they want answers at. What is saved here is exactly what reaches the
     * model, and one switch removes it.
     */
    private Region personalBox() {
        VBox v = new VBox(6);
        CheckBox use = new CheckBox(I18n.t("settings.personal.use"));
        use.setSelected(com.ryxo.ai.chat.Personalization.enabled);

        javafx.scene.control.TextArea text = new javafx.scene.control.TextArea(
                com.ryxo.ai.chat.Personalization.instructions);
        text.setPromptText(I18n.t("settings.personal.prompt"));
        text.setWrapText(true);
        text.setPrefRowCount(3);
        text.setMaxWidth(Double.MAX_VALUE);

        javafx.scene.control.ComboBox<String> length = new javafx.scene.control.ComboBox<String>();
        for (String id : new String[]{com.ryxo.ai.chat.Personalization.SHORT,
                com.ryxo.ai.chat.Personalization.BALANCED, com.ryxo.ai.chat.Personalization.DETAILED}) {
            length.getItems().add(I18n.t("settings.personal." + id));
        }
        length.setValue(I18n.t("settings.personal." + com.ryxo.ai.chat.Personalization.styleId()));
        length.setMaxWidth(Double.MAX_VALUE);

        Label saved = new Label();
        saved.getStyleClass().add("dim");
        Button save = new Button(I18n.t("settings.personal.save"));
        save.getStyleClass().add("button");
        save.setOnAction(e -> {
            String chosen = com.ryxo.ai.chat.Personalization.BALANCED;
            for (String id : new String[]{com.ryxo.ai.chat.Personalization.SHORT,
                    com.ryxo.ai.chat.Personalization.BALANCED, com.ryxo.ai.chat.Personalization.DETAILED}) {
                if (I18n.t("settings.personal." + id).equals(length.getValue())) chosen = id;
            }
            com.ryxo.ai.chat.Personalization.save(App.settings, use.isSelected(), text.getText(), chosen);
            saved.setText(I18n.t("settings.personal.saved"));
        });

        Label lengthLabel = new Label(I18n.t("settings.personal.length"));
        lengthLabel.getStyleClass().add("dim");
        v.getChildren().addAll(use, text,
                Paragraph.of(I18n.t("settings.personal.hint"), "dim"),
                Paragraph.of(I18n.t("settings.personal.hint2"), "dim"),
                lengthLabel, length, save, saved);
        return v;
    }

    /**
     * The switch for the desktop connection. It is a real control: turning it on opens the connection, turning it off
     * closes it at once, and when the connection cannot be opened the panel says so rather than showing it as on.
     */
    private Region connectBox() {
        VBox v = new VBox(6);
        boolean allowed = App.settings.getBool("integration.allowDesktop", false);
        CheckBox allow = new CheckBox(I18n.t("settings.connect.allow"));
        allow.setSelected(allowed);
        // The state line exists only when the connection is on: an empty label would leave a gap under the switch.
        Region state = allowed
                ? Paragraph.of(App.desktopBridge != null ? I18n.t("settings.connect.on")
                        : I18n.t("settings.connect.failed"), "dim", CONTENT_WIDTH)
                : new Region();
        allow.setOnAction(e -> {
            // What the person says here is final: turning it on clears the refusal a link must respect, turning it off
            // records it, so a later pairing cannot switch the allowance back on behind their back.
            App.settings.set("integration.allowOffByPerson", !allow.isSelected());
            boolean listening = App.applyDesktopBridge(allow.isSelected());
            if (allow.isSelected() && !listening) {
                // The switch must not sit on while nothing is listening: put it back and say why.
                App.settings.set("integration.allowDesktop", false);
                allow.setSelected(false);
            }
            refresh();
        });
        Region note = Paragraph.of(I18n.t("settings.connect.note"), "dim", CONTENT_WIDTH);
        // Said plainly when the link, not the person, is what turned it on, and that it stays off if they turn it off.
        if (allowed && App.settings.getBool("linking.linked", false)
                && !App.settings.getBool("integration.allowOffByPerson", false)) {
            v.getChildren().add(Paragraph.of(I18n.t("settings.connect.byLink"), "dim", CONTENT_WIDTH));
        }
        v.getChildren().addAll(allow);
        if (allowed) v.getChildren().add(state);
        v.getChildren().add(note);
        // Until this build carries a desktop key, a connection can never be full; say so before it is turned on, in
        // the person's words, not the protocol's.
        if (com.ryxo.ai.bridge.IntegrationRecord.pinnedKeys(
                com.ryxo.ai.core.PackagedEdition.installDir()).isEmpty()) {
            v.getChildren().add(Paragraph.of(I18n.t("settings.connect.noFull"), "dim", CONTENT_WIDTH));
        }
        return v;
    }

    /**
     * The internet switch and the search. Off until a person turns it on, off again after an update, and nothing is
     * sent until they press for it: the app proposes, the person acts.
     */
    private Region internetBox() {
        VBox v = new VBox(6);
        CheckBox allow = new CheckBox(I18n.t("settings.internet.allow"));
        allow.setSelected(App.internet != null && App.internet.on());
        // A Paragraph, not a Label: a Label in this column truncates with an ellipsis instead of wrapping.
        VBox state = new VBox();
        state.getChildren().add(Paragraph.of(allow.isSelected() ? I18n.t("settings.internet.on")
                : I18n.t("settings.internet.off"), "dim", CONTENT_WIDTH));
        Region note = Paragraph.of(I18n.t("settings.internet.note"), "dim", CONTENT_WIDTH);
        javafx.scene.control.TextField query = new javafx.scene.control.TextField();
        query.setPromptText(I18n.t("settings.search.prompt"));
        javafx.scene.control.TextField site = new javafx.scene.control.TextField();
        site.setPromptText(I18n.t("settings.search.site"));
        Button go = new Button(I18n.t("settings.search.go"));
        // A Paragraph, not a Label: a Label in this column cuts the line with an ellipsis instead of wrapping it.
        VBox answer = new VBox();
        java.util.function.Consumer<String> say = text -> {
            if (text.isEmpty()) {
                answer.getChildren().clear();
                return;
            }
            // One paragraph per line: a line that is only Latin names sits right-aligned in the Arabic column and
            // never shares a wrapped paragraph with Arabic words, which is what pushed it against the left edge.
            answer.getChildren().clear();
            for (String one : text.split("\n")) {
                if (one.isEmpty()) continue;
                Region line = Bidi.apply(Paragraph.of(one, "dim", CONTENT_WIDTH), one);
                line.setMaxWidth(CONTENT_WIDTH);
                line.setPrefWidth(CONTENT_WIDTH);
                answer.getChildren().add(line);
            }
        };
        // One flat button per result rather than a table: in this narrow column a table drew no rows at all, and a
        // button carries its own wrapping and its own click.
        // The written answer sits above the rows: what was found, how many, who answered, what the prices run from.
        VBox summary = new VBox(4);
        VBox results = new VBox(4);
        allow.setOnAction(e -> {
            if (App.internet == null) return;
            App.internet.set(allow.isSelected());
            allow.setSelected(App.internet.on());
            state.getChildren().setAll(Paragraph.of(allow.isSelected() ? I18n.t("settings.internet.on")
                    : I18n.t("settings.internet.off"), "dim", CONTENT_WIDTH));
            say.accept("");
            results.getChildren().clear();
        });
        go.setOnAction(e -> {
            // The press is the confirmation. Nothing is sent before it.
            com.ryxo.ai.net.Search.Answer found = new com.ryxo.ai.net.Search(App.internet)
                    .search(query.getText(), site.getText(), true);
            results.getChildren().clear();
            summary.getChildren().clear();
            if (!found.ok) {
                say.accept(found.reason);
                return;
            }
            // One run per line: the count, then the names, then the prices. A single line of mixed Arabic and Latin is
            // reordered by the text engine and comes out scrambled, so the runs are never joined into one label.
            java.util.List<javafx.scene.Node> runs = new java.util.ArrayList<javafx.scene.Node>();
            for (String part : SearchSummary.parts(found.results, found.used)) {
                Region line = Bidi.apply(Paragraph.of(part, "dim", CONTENT_WIDTH), part);
                line.setMaxWidth(CONTENT_WIDTH);
                runs.add(line);
            }
            summary.getChildren().setAll(runs);
            for (com.ryxo.ai.net.Search.Result r : found.results) {
                // The site is named on the row itself: a merged list is only honest if a person can see who said it.
                Button b = new Button(r.source.isEmpty() ? r.title : r.source + ": " + r.title);
                b.setMaxWidth(CONTENT_WIDTH);
                b.setWrapText(true);
                b.setStyle("-fx-font-size:11px;-fx-alignment:top-" + (com.ryxo.ai.core.I18n.isRtl() ? "right" : "left") + ";");
                b.setOnAction(ev -> {
                    // Picking a result is the second act: this is the page that is fetched.
                    com.ryxo.ai.net.InternetLookup.Result page =
                            new com.ryxo.ai.net.InternetLookup(App.internet).fetch(r.url, true);
                    if (!page.ok) {
                        say.accept(page.reason);
                        return;
                    }
                    String body = page.title.isEmpty() ? page.text : page.title + ": " + page.text;
                    say.accept(body.length() > 600 ? body.substring(0, 600) + " ..." : body);
                });
                results.getChildren().add(b);
            }
            say.accept("");
        });
        Button openWeb = new Button(I18n.t("settings.search.web"));
        openWeb.setMaxWidth(CONTENT_WIDTH);
        openWeb.setWrapText(true);
        openWeb.setOnAction(e -> {
            // A general query is the person's own browser doing the search: this app does not answer it and does not
            // read anyone's results feed.
            String q = query.getText() == null ? "" : query.getText().trim();
            if (q.isEmpty()) {
                say.accept(I18n.t("settings.search.prompt"));
                return;
            }
            boolean opened = new com.ryxo.ai.net.Search(App.internet).openInBrowser(
                    com.ryxo.ai.net.Search.browserUrl(q));
            say.accept(opened ? I18n.t("settings.search.webOpened") : I18n.t("settings.search.webFailed"));
        });
        Region webNote = Paragraph.of(I18n.t("settings.search.webNote"), "dim", CONTENT_WIDTH);
        v.getChildren().addAll(allow, state, note, query, site, go, summary, results, answer, openWeb, webNote);
        return v;
    }

    /** Finds the desktop app by itself, remembers the choice, and can be undone at any time. */
    private Region linkBox() {
        VBox v = new VBox(6);
        String saved = App.settings.getString("link.desktopPath", "");
        boolean found = !saved.isEmpty() && new File(saved).exists();
        Label state = new Label(found ? I18n.t("settings.linked", "path", saved) : I18n.t("settings.notFound"));
        state.getStyleClass().add("dim");
        state.setWrapText(true);
        Button choose = new Button(found ? I18n.t("settings.changeFolder") : I18n.t("Find it"));
        choose.getStyleClass().add("button");
        choose.setOnAction(e -> {
            DirectoryChooser dc = new DirectoryChooser();
            File f = dc.showDialog(scene.getWindow());
            if (f == null) return;
            App.settings.set("link.desktopPath", f.getAbsolutePath());
            refresh();
        });
        Button forget = new Button(I18n.t("Disconnect"));
        forget.getStyleClass().add("button");
        forget.setDisable(!found);
        forget.setOnAction(e -> {
            App.settings.set("link.desktopPath", "");
            refresh();
        });
        Region note = Paragraph.of(I18n.t("settings.note"), "dim", CONTENT_WIDTH);
        v.getChildren().addAll(state, choose, forget, note);
        return v;
    }

    private Region aboutBox() {
        VBox v = new VBox(4);
        Label version = new Label("RYXO AI " + App.VERSION);
        Label edition = new Label(com.ryxo.ai.core.I18n.t("shell.edition", "name", App.editions.active().name));
        Label maker = new Label(I18n.t("Mohamed.A.F"));
        for (Label l : new Label[]{version, edition, maker}) l.getStyleClass().add("dim");
        Region licence = Paragraph.of(I18n.t("settings.licence"), "dim", CONTENT_WIDTH);
        v.getChildren().addAll(version, edition, maker, licence);
        return v;
    }
}
