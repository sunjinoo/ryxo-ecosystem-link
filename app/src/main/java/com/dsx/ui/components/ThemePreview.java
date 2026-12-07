package com.dsx.ui.components;

import com.dsx.theme.Theme;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

/**
 * A theme drawn as a miniature of the application window instead of a row of colour chips.
 *
 * <p>Everything a skin changes is visible in it: the backdrop and its treatment, the surface and its lift, the
 * border weight, the corner radius, the chip shape, the accent and the second accent, and the type colours as
 * text bars. One canvas per card, drawn once when the card is built: no scene, no stylesheet pass, no layout
 * work beyond the canvas itself, which is what keeps a grid of four hundred of them cheap.
 */
public final class ThemePreview extends Canvas {

    /** Chip rendering stays available behind a switch so the cost of the two can be measured side by side. */
    public static final boolean CHIPS = "chips".equalsIgnoreCase(System.getProperty("dsx.preview", ""));

    private static final double DESIGN_W = 244;
    private static final double DESIGN_H = 104;

    private final Theme theme;

    private boolean drawn;

    public ThemePreview(Theme th, double width, double height) {
        super(width, height);
        this.theme = th;
        setMouseTransparent(true);
        // lazy: the card is drawn when it is actually mounted, so a grid of four hundred entries only pays
        // for the rows the user can see
        if (getScene() != null) {
            drawOnce();
        } else {
            sceneProperty().addListener((o, was, now) -> {
                if (now != null) javafx.application.Platform.runLater(this::drawOnce);
            });
        }
    }

    /** Draws once, on first mount. Safe to call from the scene graph and from the capture path. */
    public void drawOnce() {
        if (drawn) return;
        drawn = true;
        draw();
    }

    public Theme theme() { return theme; }

    private void draw() {
        GraphicsContext g = getGraphicsContext2D();
        double canvasW = getWidth();
        double canvasH = getHeight();
        g.clearRect(0, 0, canvasW, canvasH);
        // drawn in one design space and scaled as a whole, so a card preview and a full-page preview are the
        // same picture at two sizes instead of a stretched one
        double k = Math.min(canvasW / DESIGN_W, canvasH / DESIGN_H);
        g.save();
        g.translate((canvasW - DESIGN_W * k) / 2.0, (canvasH - DESIGN_H * k) / 2.0);
        g.scale(k, k);
        double w = DESIGN_W;
        double h = DESIGN_H;

        double r = clamp(theme.radius * 0.65, 3, 18);
        double bw = Math.max(0.6, Math.min(2.0, theme.borderWidth));
        double chip = clamp(theme.chipRadius, 2, 12);
        Color bg = web(theme.bg, Color.web("#0b0c10"));
        Color bgAlt = web(theme.bgAlt, bg);
        Color surface = web(theme.surface, bgAlt);
        Color surfaceAlt = web(theme.surfaceAlt, surface);
        Color border = web(theme.border, surface);
        Color text = web(theme.text, Color.WHITE);
        Color dim = web(theme.textDim, text);
        Color accent = web(theme.accent, text);
        Color accent2 = web(theme.accent2, accent);

        // the desktop behind the window: solid, gradient, radial or mesh all read differently at this size
        g.setFill(backdrop(bg, bgAlt));
        g.fillRoundRect(0, 0, w, h, r, r);

        // window shadow first, so the panel sits on it
        if (theme.shadowBlur > 0.5) {
            g.setEffect(new DropShadow(clamp(theme.shadowBlur * 0.35, 2, 14), 0, 2,
                    Color.rgb(0, 0, 0, 0.55)));
        }

        double railW = Math.round(w * 0.19);
        double pad = 6;
        double winX = pad + railW + 6;
        double winY = pad;
        double winW = w - winX - pad;
        double winH = h - pad * 2;

        // side rail
        g.setFill(surfaceAlt);
        g.fillRoundRect(pad, winY, railW, winH, r, r);
        g.setEffect(null);
        g.setStroke(border);
        g.setLineWidth(bw);
        g.strokeRoundRect(pad, winY, railW, winH, r, r);

        // the window
        g.setEffect(theme.shadowBlur > 0.5
                ? new DropShadow(clamp(theme.shadowBlur * 0.4, 3, 16), 0, 3, Color.rgb(0, 0, 0, 0.6)) : null);
        g.setFill(surface);
        g.fillRoundRect(winX, winY, winW, winH, r, r);
        g.setEffect(null);
        g.setStroke(border);
        g.setLineWidth(bw);
        g.strokeRoundRect(winX, winY, winW, winH, r, r);

        // title strip with the product mark as an accent dot
        double stripH = Math.max(12, winH * 0.17);
        g.setFill(surfaceAlt);
        g.fillRoundRect(winX + bw, winY + bw, winW - bw * 2, stripH, Math.max(0, r - bw), Math.max(0, r - bw));
        g.setFill(accent);
        g.fillOval(winX + 8, winY + stripH / 2 - 2.5 + bw, 5, 5);
        g.setFill(dim);
        g.fillRoundRect(winX + 18, winY + stripH / 2 - 1.5 + bw, Math.min(46, winW * 0.3), 3, 2, 2);

        // content: a heading bar, two dim lines, an accent button, a second-accent chip and a small card
        double cx = winX + 10;
        double cy = winY + stripH + 8;
        double cw = winW - 20;
        g.setFill(text);
        g.fillRoundRect(cx, cy, Math.min(cw * 0.62, 96), 6, 2, 2);
        g.setFill(dim.deriveColor(0, 1, 1, 0.85));
        g.fillRoundRect(cx, cy + 11, cw * 0.78, 3.5, 2, 2);
        g.fillRoundRect(cx, cy + 18, cw * 0.55, 3.5, 2, 2);

        double btnY = Math.max(cy + 30, winY + winH - 26);
        g.setFill(accent);
        g.fillRoundRect(cx, btnY, Math.min(44, cw * 0.4), 13, chip, chip);
        g.setFill(accent2);
        g.fillRoundRect(cx + Math.min(44, cw * 0.4) + 6, btnY, 13, 13, chip, chip);

        // a card of its own on the right, so surface and border weight are visible as a panel
        double cardW = Math.min(cw * 0.3, 46);
        double cardX = winX + winW - cardW - 8;
        double cardY = cy - 2;
        double cardH = Math.min(winH - stripH - 16, 46);
        g.setFill(surfaceAlt);
        g.fillRoundRect(cardX, cardY, cardW, cardH, r * 0.8, r * 0.8);
        g.setStroke(border);
        g.setLineWidth(bw);
        g.strokeRoundRect(cardX, cardY, cardW, cardH, r * 0.8, r * 0.8);
        g.setFill(dim.deriveColor(0, 1, 1, 0.8));
        g.fillRoundRect(cardX + 6, cardY + 8, cardW - 12, 3, 2, 2);
        g.fillRoundRect(cardX + 6, cardY + 14, cardW - 20, 3, 2, 2);
        g.setFill(accent2);
        g.fillRoundRect(cardX + 6, cardY + 22, Math.min(16, cardW - 12), 8, chip, chip);
        g.restore();
    }

    private LinearGradient backdrop(Color bg, Color bgAlt) {
        boolean gradient = "gradient".equals(theme.bgStyle) || "radial".equals(theme.bgStyle)
                || "mesh".equals(theme.bgStyle);
        if (!gradient) return new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, bg), new Stop(1, bg));
        double angle = Math.toRadians(theme.gradientAngle);
        double dx = Math.cos(angle), dy = Math.sin(angle);
        return new LinearGradient(0.5 - dx * 0.5, 0.5 - dy * 0.5, 0.5 + dx * 0.5, 0.5 + dy * 0.5, true,
                CycleMethod.NO_CYCLE, new Stop(0, bg), new Stop(1, bgAlt));
    }

    private static Color web(String hex, Color fallback) {
        try {
            return Color.web(hex);
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }
}
