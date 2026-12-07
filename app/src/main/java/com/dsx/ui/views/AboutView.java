package com.dsx.ui.views;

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

    private void build() {
        HBox hero = new HBox(16);
        hero.getStyleClass().add("hero");
        hero.setPadding(new Insets(20));
        VBox left = new VBox(3);
        Label name = new Label("DESKTOP STUDIO X");
        name.getStyleClass().add("section-title");
        Label edition = new Label("INFINITY EDITION");
        edition.getStyleClass().add("brand-sub");
        Label ver = new Label("Version " + com.dsx.ui.DsxApp.version() + " (build " + com.dsx.ui.DsxApp.build() + ")");
        ver.getStyleClass().add("metric-note");
        left.getChildren().addAll(name, edition, ver);
        hero.getChildren().add(left);
        content.getChildren().add(hero);

        Card info = new Card("BUILD INFORMATION").withAccentBar();
        VBox box = new VBox(4);
        row(box, "Version", com.dsx.ui.DsxApp.version());
        row(box, "Build", com.dsx.ui.DsxApp.build());
        row(box, "Runtime", "Java " + PlatformInfo.JAVA_VERSION + " (" + PlatformInfo.JAVA_VENDOR + ")");
        row(box, "Platform", PlatformInfo.describe());
        row(box, "Application type", "Java desktop application (JavaFX). Not a native Windows binary; see the compatibility matrix.");
        row(box, "Data folder", AppPaths.root().toString());
        row(box, "Publisher", "Not configured - set it in the project file before publishing");
        info.setBody(box);
        content.getChildren().add(info);

        Card legal = new Card("THIRD-PARTY NOTICES").withAccentBar();
        VBox lbox = new VBox(4);
        row(lbox, "JavaFX 17", "Copyright Oracle and contributors, GPL v2 with Classpath Exception");
        row(lbox, "OSHI", "Copyright Daniel Widdis and contributors, Apache License 2.0");
        row(lbox, "JNA", "Copyright Timothy Wall and contributors, Apache License 2.0 / LGPL 2.1");
        row(lbox, "sqlite-jdbc", "Copyright Xerial, Apache License 2.0");
        row(lbox, "SQLite", "Public domain");
        row(lbox, "Copyright", "Copyright 2026 - publisher name not configured yet");
        legal.setBody(lbox);
        content.getChildren().add(legal);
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
