package com.dsx.ui.components;

import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import javafx.util.Duration;

/** The shared surface: rounded, bordered, subtle gradient, optional accent bar. */
public class Card extends VBox {
    private final Label title = new Label();
    private final Label subtitle = new Label();
    private final HBox header = new HBox(8);
    private final StackPane body = new StackPane();
    private final Region accentBar = new Region();

    public Card(String titleText) {
        getStyleClass().add("dsx-card");
        setSpacing(10);
        setPadding(new Insets(14, 16, 16, 16));

        title.setText(titleText);
        title.getStyleClass().add("card-title");
        title.setWrapText(true);
        subtitle.getStyleClass().add("card-subtitle");
        subtitle.setVisible(false);
        subtitle.setManaged(false);

        VBox titles = new VBox(2, title, subtitle);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(titles, spacer);

        accentBar.getStyleClass().add("dsx-accent-bar");
        accentBar.setPrefHeight(3);
        accentBar.setMaxWidth(Double.MAX_VALUE);

        body.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().addAll(header, body);

        // interactive card: lifts and glows on hover unless the user asked for fewer effects
        setOnMouseEntered(e -> {
            if (!animated()) return;
            TranslateTransition up = new TranslateTransition(Duration.millis(140), this);
            up.setToY(-3);
            up.play();
        });
        setOnMouseExited(e -> {
            if (!animated()) return;
            TranslateTransition down = new TranslateTransition(Duration.millis(160), this);
            down.setToY(0);
            down.play();
        });
    }

    public Card withAccentBar() {
        getChildren().add(0, accentBar);
        VBox.setMargin(accentBar, new Insets(-14, -16, 8, -16));
        return this;
    }

    public Card headerRight(Node n) { header.getChildren().add(n); return this; }

    public Card setBody(Node n) { body.getChildren().setAll(n); return this; }

    public Card subtitle(String s) {
        subtitle.setText(s);
        subtitle.setVisible(s != null && !s.isEmpty());
        subtitle.setManaged(subtitle.isVisible());
        return this;
    }

    public void setTitleText(String s) { title.setText(s); }

    private boolean animated() {
        try {
            com.dsx.ui.AppContext ctx = com.dsx.ui.AppContext.get();
            return ctx == null || !ctx.themeEngine.reduceEffects();
        } catch (Exception e) {
            return true;
        }
    }

    public StackPane bodyPane() { return body; }

    public HBox headerBox() { return header; }
}
