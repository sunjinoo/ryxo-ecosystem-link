package com.dsx.chrome;

import com.dsx.theme.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.StrokeType;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.transform.Rotate;

/**
 * Draws a {@link ChromeFamily} around a window.
 *
 * <p>The frame is a real node, not a picture: the outline is a clip built from the family's own numbers, the title
 * bar is a row of real controls and the surface is a fill. What a family covers is exactly what RYXO draws itself -
 * the windows this application opens (its panels, the desktop dock, the Start menu, its dialogs). It never claims a
 * third-party window: framing those would need injection, which the recorded decision forbids.
 */
public final class ChromeFrame {

    private ChromeFrame() { }

    /** Wraps content in a frame of this family. {@code controls} draws the three window dots. */
    public static StackPane wrap(Node content, String title, ChromeFamily f, Theme theme, boolean controls) {
        StackPane frame = new StackPane();
        frame.getStyleClass().addAll("chrome-frame", "chrome-" + f.id);
        frame.setPadding(new Insets(Math.max(1, f.border)));

        VBox column = new VBox(0);
        Node bar = titleBar(f, title, theme, controls);
        if (bar != null) column.getChildren().add(bar);
        if (f.innerRule) column.getChildren().add(rule(theme, 0.45));
        if (content != null) {
            column.getChildren().add(content);
            VBox.setVgrow(content, Priority.ALWAYS);
        }
        frame.getChildren().add(column);

        paint(frame, f, theme);
        Node accent = accentEdge(f, theme);
        if (accent != null) {
            StackPane.setAlignment(accent, accentAlignment(f));
            frame.getChildren().add(accent);
        }
        clipTo(frame, f);
        return frame;
    }

    /** A small window of this family, used in the gallery: a title, a toolbar and two lines of content. */
    public static StackPane sample(ChromeFamily f, Theme theme, double width, double height) {
        VBox body = new VBox(6);
        body.setPadding(new Insets(8, 10, 10, 10));
        HBox toolbar = new HBox(6);
        for (int i = 0; i < 3; i++) {
            Region chip = new Region();
            chip.setPrefSize(26, 8);
            chip.setMinHeight(8);
            chip.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                    mix(colour(theme.text), colour(theme.surface), 0.72), new CornerRadii(3), Insets.EMPTY)));
            toolbar.getChildren().add(chip);
        }
        body.getChildren().add(toolbar);
        for (int i = 0; i < 2; i++) {
            Region line = new Region();
            line.setPrefHeight(7);
            line.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                    mix(colour(theme.text), colour(theme.surface), 0.84), new CornerRadii(3), Insets.EMPTY)));
            body.getChildren().add(line);
        }
        StackPane frame = wrap(body, f.name, f, theme, true);
        frame.setPrefSize(width, height);
        frame.setMinSize(width, height);
        frame.setMaxSize(width, height);
        return frame;
    }

    /** Restyles a frame node that is already on screen, which is what a theme change does. */
    public static void applyTo(StackPane frame, ChromeFamily f, Theme theme) {
        if (frame == null || f == null) return;
        frame.getStyleClass().removeIf(c -> c.startsWith("chrome-"));
        frame.getStyleClass().add("chrome-" + f.id);
        frame.setPadding(new Insets(Math.max(1, f.border)));
        paint(frame, f, theme);
        clipTo(frame, f);
    }

    // ------------------------------------------------------------------ paint

    private static void paint(Region frame, ChromeFamily f, Theme theme) {
        Color surface = colour(theme.surface);
        Color alt = colour(theme.surfaceAlt);
        Color bg = colour(theme.bg);
        Color accent = colour(theme.accent);
        Color border = f.material == ChromeFamily.Material.NEON ? accent : colour(theme.border);
        javafx.scene.paint.Paint fill;
        switch (f.material) {
            case GLASS -> fill = new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, withAlpha(alt, 0.88)), new Stop(1, withAlpha(surface, 0.66)));
            case FROST -> fill = new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, withAlpha(mix(surface, Color.WHITE, 0.30), 0.90)),
                    new Stop(1, withAlpha(mix(surface, Color.WHITE, 0.10), 0.80)));
            case MATTE -> fill = mix(surface, bg, 0.35);
            case PAPER -> fill = mix(surface, Color.WHITE, 0.82);
            case METAL -> fill = new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, mix(surface, Color.WHITE, 0.16)), new Stop(0.5, mix(surface, bg, 0.25)),
                    new Stop(1, mix(surface, Color.BLACK, 0.10)));
            case HATCH -> fill = new LinearGradient(0, 0, 1, 1, true, CycleMethod.REPEAT,
                    new Stop(0, surface), new Stop(0.49, surface), new Stop(0.5, mix(surface, alt, 0.55)),
                    new Stop(1, mix(surface, alt, 0.55)));
            case NEON -> fill = mix(bg, Color.BLACK, 0.45);
            case PIXEL -> fill = mix(surface, alt, 0.30);
            default -> fill = surface;
        }
        frame.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                fill, new CornerRadii(f.effectiveCorner(frame.getHeight() <= 0 ? 120 : frame.getHeight())), Insets.EMPTY)));
        double w = Math.max(1, f.border);
        frame.setBorder(new Border(new BorderStroke(border, BorderStrokeStyle.SOLID, new CornerRadii(radiusFor(f, frame)),
                new BorderWidths(w))));
        if (f.shadow > 0) {
            DropShadow ds = new DropShadow();
            ds.setRadius(f.shadow);
            ds.setOffsetY(Math.max(1, f.shadow / 3));
            ds.setColor(Color.rgb(0, 0, 0, 0.42));
            frame.setEffect(ds);
        } else {
            frame.setEffect(null);
        }
    }

    private static double radiusFor(ChromeFamily f, Region frame) {
        double h = frame.getHeight();
        return f.effectiveCorner(h <= 0 ? 120 : h);
    }

    private static void clipTo(Region frame, ChromeFamily f) {
        Runnable apply = () -> {
            double w = frame.getWidth();
            double h = frame.getHeight();
            if (w <= 4 || h <= 4) return;
            double[] pts = f.clipPoints(w, h);
            if (pts == null) {
                frame.setClip(null);
                return;
            }
            Polygon poly = new Polygon(pts);
            frame.setClip(poly);
        };
        apply.run();
        frame.widthProperty().addListener((o, a, b) -> apply.run());
        frame.heightProperty().addListener((o, a, b) -> apply.run());
    }

    // ------------------------------------------------------------------ title bar

    private static Node titleBar(ChromeFamily f, String title, Theme theme, boolean controls) {
        if (f.title == ChromeFamily.Title.NONE || f.titleHeight <= 0) return null;
        String text = title == null ? "" : title;
        if (f.uppercaseTitle) text = text.toUpperCase(java.util.Locale.ROOT);
        boolean lightSurface = f.material == ChromeFamily.Material.PAPER
                || (f.material == ChromeFamily.Material.FROST && !theme.dark);
        Color textColour = lightSurface ? mix(colour(theme.surface), Color.BLACK, 0.86) : colour(theme.text);
        Color dim = lightSurface ? mix(colour(theme.surface), Color.BLACK, 0.55) : colour(theme.textDim);
        Color accent = colour(theme.accent);
        Color border = colour(theme.border);
        Color surface = colour(theme.surface);

        Label label = new Label(text);
        label.setTextFill(textColour);
        label.setStyle("-fx-font-size: " + (f.title == ChromeFamily.Title.HAIRLINE ? 10.5 : 12) + "px;");
        if (f.title == ChromeFamily.Title.HAIRLINE) label.setTextFill(dim);

        Insets inset = titleInset(f);
        HBox bar = new HBox(8);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setMinHeight(f.titleHeight);
        bar.setPrefHeight(f.titleHeight);
        bar.setPadding(inset);

        Node dotBlock = controls ? dots(textColour, accent) : null;

        switch (f.title) {
            case CENTERED -> {
                Region l = new Region(); HBox.setHgrow(l, Priority.ALWAYS);
                Region r = new Region(); HBox.setHgrow(r, Priority.ALWAYS);
                bar.getChildren().addAll(l, label, r);
                if (dotBlock != null) bar.getChildren().add(dotBlock);
            }
            case SPLIT -> {
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                bar.getChildren().addAll(label, grow);
                if (dotBlock != null) {
                    StackPane block = new StackPane(dotBlock);
                    block.setPadding(new Insets(0, 0, 0, 10));
                    bar.getChildren().add(block);
                }
            }
            case SIDE_STRIP -> {
                label.getTransforms().add(new Rotate(-90));
                StackPane strip = new StackPane(label);
                strip.setMinWidth(f.titleHeight);
                strip.setPrefWidth(f.titleHeight);
                strip.setAlignment(Pos.CENTER);
                HBox wrap = new HBox(6);
                wrap.setMinHeight(f.titleHeight);
                wrap.setPadding(new Insets(2, 10, 2, 2));
                wrap.getChildren().add(strip);
                if (dotBlock != null) wrap.getChildren().add(dotBlock);
                wrap.setAlignment(Pos.CENTER_LEFT);
                return wrap;
            }
            case CHIP -> {
                StackPane chip = new StackPane(label);
                chip.setPadding(new Insets(3, 12, 3, 12));
                chip.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                        withAlpha(accent, 0.20), new CornerRadii(f.titleHeight / 2), Insets.EMPTY)));
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                bar.getChildren().addAll(chip, grow);
                if (dotBlock != null) bar.getChildren().add(dotBlock);
            }
            case PLATE -> {
                StackPane plate = new StackPane(label);
                plate.setPadding(new Insets(3, 10, 3, 10));
                plate.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                        withAlpha(surface, 0.92), new CornerRadii(Math.max(2, f.corner)), Insets.EMPTY)));
                plate.setBorder(new Border(new BorderStroke(border, BorderStrokeStyle.SOLID,
                        new CornerRadii(Math.max(2, f.corner)), new BorderWidths(1))));
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                bar.getChildren().addAll(plate, grow);
                if (dotBlock != null) bar.getChildren().add(dotBlock);
            }
            case RIBBON -> {
                bar.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                        withAlpha(accent, 0.24), CornerRadii.EMPTY, Insets.EMPTY)));
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                bar.getChildren().addAll(label, grow);
                if (dotBlock != null) bar.getChildren().add(dotBlock);
            }
            case TAB -> {
                StackPane tab = new StackPane(label);
                tab.setPadding(new Insets(2, 14, 2, 14));
                tab.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                        withAlpha(accent, 0.16), new CornerRadii(Math.max(2, f.corner), Math.max(2, f.corner), 0, 0, false),
                        Insets.EMPTY)));
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                bar.getChildren().addAll(tab, grow);
                if (dotBlock != null) bar.getChildren().add(dotBlock);
            }
            case LEDGE -> {
                VBox stack = new VBox(0);
                HBox line = new HBox(8);
                line.setAlignment(Pos.CENTER_LEFT);
                line.setPadding(new Insets(0, 10, 2, 10));
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                line.getChildren().addAll(label, grow);
                if (dotBlock != null) line.getChildren().add(dotBlock);
                Region ledge = new Region();
                ledge.setPrefHeight(3);
                ledge.setMinHeight(3);
                ledge.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                        withAlpha(accent, 0.75), CornerRadii.EMPTY, Insets.EMPTY)));
                stack.getChildren().addAll(line, ledge);
                return stack;
            }
            case HAIRLINE -> {
                VBox stack = new VBox(0);
                HBox line = new HBox(8);
                line.setAlignment(Pos.CENTER_LEFT);
                line.setPadding(new Insets(0, 10, 0, 10));
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                line.getChildren().addAll(label, grow);
                if (dotBlock != null) line.getChildren().add(dotBlock);
                stack.getChildren().addAll(line, rule(theme, 0.55));
                return stack;
            }
            default -> {   // RULE and anything else: label left, controls right, hairline under
                VBox stack = new VBox(0);
                Region grow = new Region(); HBox.setHgrow(grow, Priority.ALWAYS);
                bar.getChildren().addAll(label, grow);
                if (dotBlock != null) bar.getChildren().add(dotBlock);
                stack.getChildren().addAll(bar, rule(theme, 0.35));
                return stack;
            }
        }
        return bar;
    }

    private static Node dots(Color textColour, Color accent) {
        HBox dots = new HBox(5);
        dots.setAlignment(Pos.CENTER_RIGHT);
        for (int i = 0; i < 3; i++) {
            Circle c = new Circle(3.5);
            c.setFill(Color.TRANSPARENT);
            c.setStroke(i == 2 ? accent : mix(textColour, Color.TRANSPARENT, 0.35));
            c.setStrokeWidth(1.2);
            dots.getChildren().add(c);
        }
        return dots;
    }

    /**
     * How far the title bar has to move in from the edges so the family's own outline does not cut it. An arch takes
     * the top corners, a notch takes the middle of the top edge, a wave dips the whole top edge, and a rounded end
     * eats into the first few pixels of the bar.
     */
    public static Insets titleInset(ChromeFamily f) {
        double left = 10, top = 0, right = 10, bottom = 0;
        switch (f.geometry) {
            case ARCH -> { left += f.cut * 0.45; right += f.cut * 0.45; top += f.cut * 0.18; }
            case NOTCH -> top += f.cut * 0.75;
            case WAVE -> top += f.cut;
            case PILL, CAPSULE, STADIUM -> { left += f.effectiveCorner(f.titleHeight) * 0.55; right += f.effectiveCorner(f.titleHeight) * 0.55; }
            case HEX, TRAPEZOID, DIAGONAL -> { left += f.cut * 0.5; right += f.cut * 0.5; }
            case CONCAVE -> { left += f.cut; right += f.cut; }
            case CHAMFER -> { left += f.cut * 0.3; right += f.cut * 0.3; }
            default -> { }
        }
        return new Insets(top, right, bottom, left);
    }

    /** The colour a panel inside this family should write in: dark ink on a light frame, the theme's text otherwise. */
    public static Color inkFor(ChromeFamily f, Theme theme) {
        boolean lightSurface = f.material == ChromeFamily.Material.PAPER
                || (f.material == ChromeFamily.Material.FROST && !theme.dark);
        return lightSurface ? mix(colour(theme.surface), Color.BLACK, 0.86) : colour(theme.text);
    }

    private static Region rule(Theme theme, double alpha) {
        Region r = new Region();
        r.setMinHeight(1);
        r.setPrefHeight(1);
        r.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                withAlpha(colour(theme.border), alpha), CornerRadii.EMPTY, Insets.EMPTY)));
        return r;
    }

    // ------------------------------------------------------------------ accent edge

    private static Node accentEdge(ChromeFamily f, Theme theme) {
        if (f.accent == ChromeFamily.Accent.NONE) return null;
        Region edge = new Region();
        Color accent = colour(theme.accent);
        edge.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                withAlpha(accent, 0.85), CornerRadii.EMPTY, Insets.EMPTY)));
        switch (f.accent) {
            case LEFT, RIGHT -> { edge.setMinWidth(2); edge.setPrefWidth(2); edge.setMaxWidth(2); edge.setMaxHeight(Double.MAX_VALUE); }
            default -> { edge.setMinHeight(2); edge.setPrefHeight(2); edge.setMaxHeight(2); edge.setMaxWidth(Double.MAX_VALUE); }
        }
        return edge;
    }

    private static Pos accentAlignment(ChromeFamily f) {
        return switch (f.accent) {
            case LEFT -> Pos.CENTER_LEFT;
            case RIGHT -> Pos.CENTER_RIGHT;
            case BOTTOM -> Pos.BOTTOM_CENTER;
            default -> Pos.TOP_CENTER;
        };
    }

    // ------------------------------------------------------------------ colour helpers

    public static Color colour(String hex) {
        try {
            return Color.web(hex == null || hex.isBlank() ? "#202020" : hex);
        } catch (Exception e) {
            return Color.web("#202020");
        }
    }

    public static Color withAlpha(Color c, double a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(1, a)));
    }

    /** A JavaFX colour as a CSS value, for the places that style a node inline rather than with a stylesheet. */
    public static String css(Color c) {
        return String.format(java.util.Locale.ROOT, "rgba(%d,%d,%d,%.2f)",
                (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255), c.getOpacity());
    }

    public static Color mix(Color a, Color b, double t) {
        double k = Math.max(0, Math.min(1, t));
        return new Color(a.getRed() + (b.getRed() - a.getRed()) * k,
                a.getGreen() + (b.getGreen() - a.getGreen()) * k,
                a.getBlue() + (b.getBlue() - a.getBlue()) * k, 1);
    }
}
