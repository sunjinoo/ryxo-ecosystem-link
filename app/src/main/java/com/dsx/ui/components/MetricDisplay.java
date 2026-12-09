package com.dsx.ui.components;

import com.dsx.i18n.T;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkinEngine;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * One metric, drawn in the form its skin asks for.
 *
 * <p>The number is the number the sampler produced: this class never computes a metric. When a form needs a
 * fraction it uses the card's own series, and when the series has no sample yet it draws the frame and fills
 * nothing, so an empty gauge means "no reading", not "zero".
 */
public final class MetricDisplay extends VBox {

    private final AppSkin.MetricForm form;
    private final Label value;
    private final Sparkline spark;
    private final Canvas canvas = new Canvas();
    private final Label delta = new Label();
    private double drawnFraction = Double.NaN;
    private String previous = "";

    public MetricDisplay(AppSkin.MetricForm form, Label value, Sparkline spark) {
        this.form = form == null ? AppSkin.MetricForm.BAR : form;
        this.value = value;
        this.spark = spark;
        setSpacing(6);
        setAlignment(Pos.CENTER_LEFT);
        if (!value.getStyleClass().contains("metric-value")) value.getStyleClass().add("metric-value");
        delta.getStyleClass().add("metric-note");
        build();
        value.textProperty().addListener((o, a, b) -> redraw());
        Timeline t = new Timeline(new KeyFrame(Duration.seconds(1), e -> redraw()));
        t.setCycleCount(Animation.INDEFINITE);
        t.play();
        redraw();
    }

    private void build() {
        getChildren().clear();
        switch (form) {
            case BAR -> {
                canvas.setWidth(180);
                canvas.setHeight(8);
                getChildren().addAll(value, canvas);
            }
            case RING -> {
                canvas.setWidth(64);
                canvas.setHeight(64);
                HBox row = new HBox(10, canvas, value);
                row.setAlignment(Pos.CENTER_LEFT);
                getChildren().add(row);
            }
            case RADIAL_GAUGE -> {
                canvas.setWidth(132);
                canvas.setHeight(66);
                StackPane sp = new StackPane(canvas, value);
                StackPane.setAlignment(value, Pos.BOTTOM_CENTER);
                sp.setAlignment(Pos.CENTER_LEFT);
                getChildren().add(sp);
            }
            case DOT_MATRIX -> {
                canvas.setWidth(78);
                canvas.setHeight(26);
                HBox row = new HBox(12, canvas, value);
                row.setAlignment(Pos.CENTER_LEFT);
                getChildren().add(row);
            }
            case TICKER -> {
                canvas.setWidth(96);
                canvas.setHeight(18);
                HBox row = new HBox(10, value, canvas);
                row.setAlignment(Pos.BASELINE_LEFT);
                getChildren().add(row);
            }
            case FIGURE_DELTA -> {
                HBox row = new HBox(10, value, delta);
                row.setAlignment(Pos.BASELINE_LEFT);
                getChildren().add(row);
            }
        }
    }

    private double fraction() {
        if (spark == null) return Double.NaN;
        return spark.fraction();
    }

    private void redraw() {
        double f = fraction();
        if (form == AppSkin.MetricForm.FIGURE_DELTA) updateDelta();
        if (Math.abs(f - drawnFraction) < 0.0005 && !Double.isNaN(f)) return;
        drawnFraction = f;
        GraphicsContext g = canvas.getGraphicsContext2D();
        double w = canvas.getWidth(), h = canvas.getHeight();
        g.clearRect(0, 0, w, h);
        Color accent = safeColor(AppSkinEngine.accentInk(), Color.web("#6c7bff"));
        Color track = safeColor(AppSkinEngine.borderInk(), Color.web("#26344a"));
        Color ink = safeColor(AppSkinEngine.textInk(), Color.web("#e8eefb"));
        boolean has = !Double.isNaN(f);
        switch (form) {
            case BAR -> {
                g.setFill(track);
                g.fillRoundRect(0, 1, w, h - 2, 6, 6);
                if (has) {
                    g.setFill(accent);
                    g.fillRoundRect(0, 1, Math.max(4, w * f), h - 2, 6, 6);
                }
            }
            case RING -> {
                double d = Math.min(w, h) - 6, cx = w / 2, cy = h / 2;
                g.setStroke(track);
                g.setLineWidth(6);
                g.strokeOval(cx - d / 2, cy - d / 2, d, d);
                if (has) {
                    g.setStroke(accent);
                    g.strokeArc(cx - d / 2, cy - d / 2, d, d, 90, -360 * f, javafx.scene.shape.ArcType.OPEN);
                }
            }
            case RADIAL_GAUGE -> {
                double d = Math.min(w - 8, (h - 10) * 2), cx = w / 2, cy = h - 8;
                g.setStroke(track);
                g.setLineWidth(7);
                g.strokeArc(cx - d / 2, cy - d / 2, d, d, 0, 180, javafx.scene.shape.ArcType.OPEN);
                if (has) {
                    g.setStroke(accent);
                    g.strokeArc(cx - d / 2, cy - d / 2, d, d, 180, -180 * f, javafx.scene.shape.ArcType.OPEN);
                }
            }
            case DOT_MATRIX -> {
                int cols = 6, rows = 2, total = cols * rows;
                int lit = has ? (int) Math.round(total * f) : 0;
                double r = 3.2;
                for (int i = 0; i < total; i++) {
                    int cxi = i % cols, ryi = i / cols;
                    double x = 6 + cxi * (w - 12) / (cols - 1.0);
                    double y = 6 + ryi * (h - 12) / Math.max(1, rows - 1.0);
                    g.setFill(i < lit ? accent : track);
                    g.fillOval(x - r, y - r, r * 2, r * 2);
                }
            }
            case TICKER -> {
                g.setFill(track);
                g.fillRect(0, h / 2 - 1, w, 2);
                if (has) {
                    double x = w * f;
                    g.setFill(accent);
                    g.fillRect(Math.max(0, x - 1.5), 1, 3, h - 2);
                }
                g.setFill(ink);
                g.setFont(Font.font("Monospace", FontWeight.NORMAL, 9));
                g.setTextAlign(TextAlignment.LEFT);
                g.fillText(has ? Math.round(f * 100) + "%" : "-", 2, 9);
            }
            default -> { }
        }
    }

    private void updateDelta() {
        String now = value.getText() == null ? "" : value.getText();
        if (previous.isEmpty()) {
            previous = now;
            delta.setText("");
            return;
        }
        if (now.equals(previous)) {
            delta.setText("");
            return;
        }
        delta.setText(T.t("was ") + previous);
        previous = now;
    }

    private static Color safeColor(String web, Color fallback) {
        try {
            return Color.web(web);
        } catch (Exception e) {
            return fallback;
        }
    }
}
