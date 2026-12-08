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
    private final Region spacer = new Region();

    public Card(String titleText) {
        getStyleClass().add("dsx-card");
        setSpacing(10);
        // padding comes from the skin stylesheet so density can change per theme

        title.setText(titleText);
        title.getStyleClass().add("card-title");
        title.setWrapText(true);
        subtitle.getStyleClass().add("card-subtitle");
        subtitle.setVisible(false);
        subtitle.setManaged(false);

        VBox titles = new VBox(2, title, subtitle);
        HBox.setHgrow(spacer, Priority.ALWAYS);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getChildren().addAll(titles, spacer);

        accentBar.getStyleClass().add("dsx-accent-bar");
        accentBar.setMaxWidth(Double.MAX_VALUE);

        body.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().addAll(header, body);
        applyForm();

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

    /**
     * Card geometry comes from the skin's card form, so two skins are not the same rectangle in different
     * colours. Colour stays in the skin stylesheet; this only sets shape, header treatment and density.
     */
    private void applyForm() {
        com.dsx.appskin.AppSkin s = com.dsx.appskin.AppSkinEngine.activeSkin();
        if (s == null || s.cardForm == null) return;
        switch (s.cardForm) {
            case ROUNDED -> { }
            case PILL -> {
                setStyle("-fx-background-radius: 26; -fx-border-radius: 26;");
                setPadding(new Insets(13, 20, 15, 20));
                header.setAlignment(Pos.CENTER);
                spacer.setManaged(false); spacer.setVisible(false);
            }
            case CIRCLE_CLUSTER -> {
                setStyle("-fx-background-radius: 40; -fx-border-radius: 40;");
                setPadding(new Insets(16, 20, 16, 20));
                setSpacing(6);
                header.setAlignment(Pos.CENTER);
                body.setAlignment(Pos.CENTER);
                spacer.setManaged(false); spacer.setVisible(false);
            }
            case FRAMED -> {
                setStyle("-fx-background-radius: 4; -fx-border-radius: 4;");
                setPadding(new Insets(0, 0, 12, 0));
                setSpacing(8);
                header.setStyle("-fx-background-color: -dsx-surface-alt; -fx-background-radius: 4 4 0 0;"
                        + " -fx-padding: 8 12 8 12; -fx-border-color: transparent transparent -dsx-border transparent;"
                        + " -fx-border-width: 0 0 1 0;");
                body.setPadding(new Insets(0, 12, 0, 12));
            }
            case SHEET -> {
                setStyle("-fx-background-color: transparent; -fx-background-radius: 0; -fx-border-radius: 0;"
                        + " -fx-border-color: transparent transparent -dsx-border transparent; -fx-border-width: 0 0 1 0;");
                setPadding(new Insets(4, 2, 14, 2));
                setSpacing(6);
            }
        }
    }

    public Card withAccentBar() {
        getChildren().add(0, accentBar);
        VBox.setMargin(accentBar, new Insets(0, 0, 8, 0));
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
