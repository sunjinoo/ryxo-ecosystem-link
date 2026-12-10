package com.dsx.ui.views;

import com.dsx.i18n.T;

import com.dsx.core.AppPaths;
import com.dsx.core.PlatformInfo;
import com.dsx.ui.AppContext;
import com.dsx.ui.View;
import com.dsx.ui.components.Card;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

/** Product information, build identity and third-party notices. */
public final class AboutView implements View {
    private final AppContext ctx;
    private final ScrollPane root = new ScrollPane();
    private final VBox content = new VBox(14);
    private boolean built;

    public AboutView(AppContext ctx) {
        this.ctx = ctx;
        root.setFitToWidth(true);
        content.setPadding(new Insets(18, 20, 26, 20));
        root.setContent(content);
    }

    @Override public String id() { return "about"; }
    @Override public String title() { return "About"; }
    @Override public Node node() { return root; }

    @Override
    public void onShow() { if (!built) { built = true; build(); } }

    @Override
    public void onLanguage() {
        // This page builds its labels once, so a language change has to throw them away and build them again.
        if (!built) return;
        content.getChildren().clear();
        built = false;
        build();
    }

    private void build() {
        HBox hero = new HBox(16);
        hero.getStyleClass().add("hero");
        hero.setPadding(new Insets(20));
        VBox left = new VBox(3);
        Label name = new Label(T.t("Ryxo"));
        name.getStyleClass().add("section-title");
        Label edition = new Label(T.t("INFINITY EDITION"));
        edition.getStyleClass().add("brand-sub");
        Label ver = new Label(T.fmt("Version {0} (build {1})", com.dsx.ui.DsxApp.version(), com.dsx.ui.DsxApp.build()));
        ver.getStyleClass().add("metric-note");
        left.getChildren().addAll(name, edition, ver);
        hero.getChildren().add(left);
        content.getChildren().add(hero);

        Card info = new Card(T.t("BUILD INFORMATION")).withAccentBar();
        VBox box = new VBox(4);
        row(box, T.t("Version"), com.dsx.ui.DsxApp.version());
        row(box, T.t("Build"), com.dsx.ui.DsxApp.build());
        row(box, T.t("Runs on"), T.t("Its own bundled runtime - nothing to install separately"));
        row(box, T.t("Platform"), PlatformInfo.describe());
        row(box, T.t("Application type"), T.t("Desktop application that carries its own runtime; not a native system binary."));
        // the one place the app states its own size and licence now that the Components page is gone; both
        // values come from the same catalogue row that page read, so neither is retyped or approximated
        com.dsx.components.Component self = com.dsx.components.ComponentCatalogue.byId("core-app");
        row(box, T.t("Size and licence"), T.fmt("The RYXO application is {0}, licensed {1}.",
                self == null ? "" : self.humanSize(), self == null ? "" : self.license));
        // capture mode: the folder belongs to the machine that is running, not to the reader
        if (!com.dsx.core.PlatformInfo.CAPTURE) row(box, T.t("Data folder"), AppPaths.root().toString());
        row(box, T.t("Publisher"), com.dsx.core.Credits.NAME);
        info.setBody(box);
        content.getChildren().add(info);

        Card legal = new Card(T.t("THIRD-PARTY NOTICES")).withAccentBar();
        VBox lbox = new VBox(4);
        // the full attributions ship as THIRD-PARTY-NOTICES.txt in the installation folder: the licences
        // require the notices to travel with the binary, not that the product presents its components in the UI
        row(lbox, T.t("Open-source components"), T.t("The notices for every component are in THIRD-PARTY-NOTICES.txt in the installation folder."));
        row(lbox, T.t("Copyright"), com.dsx.core.Credits.rights());
        legal.setBody(lbox);
        content.getChildren().add(legal);

        // the same line the installer and the download page carry, from the same record
        Label footer = new Label(com.dsx.core.Credits.line());
        footer.getStyleClass().add("metric-note");
        footer.setPadding(new Insets(6, 2, 0, 2));
        content.getChildren().add(footer);
    }

    private void row(VBox box, String key, String value) {
        HBox row = new HBox(10);
        Label k = new Label(key);
        k.getStyleClass().add("metric-note");
        k.setMinWidth(170);
        k.setMaxWidth(170);
        Label v = new Label(value);
        v.getStyleClass().add("metric-note");
        v.setStyle("-fx-text-fill: -dsx-text;");
        v.setWrapText(true);
        HBox.setHgrow(v, Priority.ALWAYS);
        row.getChildren().addAll(k, v);
        box.getChildren().add(row);
    }
}
