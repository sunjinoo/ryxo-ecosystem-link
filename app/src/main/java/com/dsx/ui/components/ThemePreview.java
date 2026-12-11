package com.dsx.ui.components;

import com.dsx.theme.Theme;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

/**
 * A skin drawn as a miniature desktop with the skin applied, not as colour chips and not as one template
 * recoloured.
 *
 * <p>Each entry is drawn from a composition archetype: where the taskbar sits, whether the start menu is open,
 * how the desktop icons are shaped and arranged, what chrome the open window carries, and whether a dock or a
 * widget panel is present. The archetype is picked from the entry's own id, so neighbouring entries in the grid
 * are different pictures rather than one picture in different colours, and every colour, radius, border weight,
 * shadow depth and chip shape comes from the entry itself. Nothing here invents a value the entry does not have.
 */
public final class ThemePreview extends Canvas {

    /** Chip rendering stays available behind a switch so the cost of the two can be measured side by side. */
    public static final boolean CHIPS = "chips".equalsIgnoreCase(com.dsx.core.BuildFlags.testProperty("dsx.preview", ""));

    private static final double DESIGN_W = 244;
    private static final double DESIGN_H = 104;

    /** How many distinct desktop compositions the renderer knows. */
    public static final int ARCHETYPES = 8;

    private final Theme theme;
    private boolean drawn;

    public ThemePreview(Theme th, double width, double height) {
        super(width, height);
        this.theme = th;
        setMouseTransparent(true);
        // lazy: the card is drawn when it is actually mounted, so a grid of thousands of entries only pays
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

    /** The composition this entry is drawn with, derived from its own id so it is stable across runs. */
    public static int archetypeOf(Theme th) {
        if (th == null) return 0;
        if (th.paletteIndex >= 0 && th.shapeIndex >= 0) {
            // neighbours in the grid are consecutive shapes of one palette, so the shape index is weighted to
            // land them on different compositions instead of the same picture in another colour
            return Math.floorMod(th.paletteIndex * 5 + th.shapeIndex * 3, ARCHETYPES);
        }
        String key = th.id == null ? th.name : th.id;
        return Math.floorMod((key == null ? 0 : key.hashCode()) * 31 + 7, ARCHETYPES);
    }

    private void draw() {
        GraphicsContext g = getGraphicsContext2D();
        double canvasW = getWidth();
        double canvasH = getHeight();
        g.clearRect(0, 0, canvasW, canvasH);
        double k = Math.min(canvasW / DESIGN_W, canvasH / DESIGN_H);
        g.save();
        g.translate((canvasW - DESIGN_W * k) / 2.0, (canvasH - DESIGN_H * k) / 2.0);
        g.scale(k, k);

        Palette p = new Palette(theme);
        int arch = archetypeOf(theme);
        wallpaper(g, p, arch);
        desktopIcons(g, p, arch);
        windowOrWindows(g, p, arch);
        taskbar(g, p, arch);
        startMenu(g, p, arch);
        dockOrWidget(g, p, arch);
        g.restore();
    }

    // ---------------------------------------------------------------- wallpaper

    private void wallpaper(GraphicsContext g, Palette p, int arch) {
        double w = DESIGN_W, h = DESIGN_H;
        switch (arch % 4) {
            case 0: {   // diagonal wash
                g.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0, p.bg), new Stop(1, p.bgAlt)));
                g.fillRect(0, 0, w, h);
                break;
            }
            case 1: {   // radial glow behind the window
                g.setFill(p.bg);
                g.fillRect(0, 0, w, h);
                g.setFill(new RadialGradient(0, 0, w * 0.62, h * 0.45, w * 0.62, false, CycleMethod.NO_CYCLE,
                        new Stop(0, alpha(p.accent, 0.30)), new Stop(1, alpha(p.accent, 0.0))));
                g.fillRect(0, 0, w, h);
                break;
            }
            case 2: {   // two soft bands
                g.setFill(p.bg);
                g.fillRect(0, 0, w, h);
                g.setFill(alpha(p.bgAlt, 0.95));
                g.fillRect(0, 0, w, h * 0.42);
                g.setFill(alpha(p.accent2, 0.10));
                g.fillRect(0, h * 0.42, w, h * 0.10);
                break;
            }
            default: {  // faint grid over a flat field
                g.setFill(p.bg);
                g.fillRect(0, 0, w, h);
                g.setStroke(alpha(p.border, 0.35));
                g.setLineWidth(0.4);
                for (double x = 0; x < w; x += 14) g.strokeLine(x, 0, x, h);
                for (double y = 0; y < h; y += 14) g.strokeLine(0, y, w, y);
                break;
            }
        }
    }

    // ---------------------------------------------------------------- desktop icons

    private void desktopIcons(GraphicsContext g, Palette p, int arch) {
        int count = 4 + (arch % 4);
        boolean circles = (arch & 1) == 0;
        boolean rightSide = arch >= 4;
        double size = circles ? 9 : 11;
        double gap = 4;
        double x0 = rightSide ? DESIGN_W - size - 6 : 6;
        for (int i = 0; i < count; i++) {
            double y = 8 + i * (size + gap + 5);
            if (y + size > DESIGN_H - 18) break;
            g.setFill(alpha(p.surfaceAlt, 0.92));
            if (circles) {
                g.fillOval(x0, y, size, size);
                g.setStroke(alpha(p.border, 0.9));
                g.setLineWidth(0.5);
                g.strokeOval(x0, y, size, size);
            } else {
                g.fillRoundRect(x0, y, size, size, 3, 3);
                g.setStroke(alpha(p.border, 0.9));
                g.setLineWidth(0.5);
                g.strokeRoundRect(x0, y, size, size, 3, 3);
            }
            g.setFill(alpha(p.accent, 0.85));
            g.fillOval(x0 + size * 0.3, y + size * 0.3, size * 0.4, size * 0.4);
            g.setFill(alpha(p.dim, 0.9));
            g.fillRoundRect(x0 + 1, y + size + 1.5, size - 2, 1.6, 1, 1);
        }
    }

    // ---------------------------------------------------------------- windows

    private void windowOrWindows(GraphicsContext g, Palette p, int arch) {
        double r = clamp(p.radius * 0.6, 2, 14);
        double bw = Math.max(0.5, Math.min(2.0, p.borderWidth));
        switch (arch % 4) {
            // the window fills most of the desktop: a preview has to read as a whole desktop with the skin
            // applied, not as a small window floating in a frame with wallpaper around it
            case 0: // one centred window with a title bar and three dots
                panel(g, p, 22, 8, 200, 84, r, bw, true);
                windowBody(g, p, 22, 8, 200, 84, r, true);
                break;
            case 1: // main window plus a small dialog, offset
                panel(g, p, 12, 6, 168, 82, r, bw, true);
                windowBody(g, p, 12, 6, 168, 82, r, true);
                panel(g, p, 150, 52, 88, 38, r, bw, false);
                smallDialog(g, p, 150, 52, 88, 38, r);
                break;
            case 2: // maximised window with a tab strip
                panel(g, p, 8, 5, 228, 86, r, bw, true);
                windowBody(g, p, 8, 5, 228, 86, r, true);
                tabStrip(g, p, 8, 5, 228, r);
                break;
            default: // frameless window with a sidebar of its own
                panel(g, p, 16, 8, 208, 82, r, bw, false);
                g.setFill(alpha(p.surfaceAlt, 0.95));
                g.fillRoundRect(16 + bw, 8 + bw, 38, 82 - bw * 2, Math.max(0, r - bw), Math.max(0, r - bw));
                g.setFill(alpha(p.dim, 0.8));
                for (int i = 0; i < 4; i++) g.fillRoundRect(24, 22 + i * 14, 22, 3, 1.5, 1.5);
                g.setFill(alpha(p.accent, 0.9));
                g.fillRoundRect(24, 14, 16, 3, 1.5, 1.5);
                windowBody(g, p, 54, 8, 170, 82, r, false);
                break;
        }
    }

    private void panel(GraphicsContext g, Palette p, double x, double y, double w, double h, double r,
                       double bw, boolean shadow) {
        if (shadow && p.shadowBlur > 0.5) {
            g.setEffect(new DropShadow(clamp(p.shadowBlur * 0.35, 2, 13), 0, 2, Color.rgb(0, 0, 0, 0.55)));
        }
        g.setFill(alpha(p.surface, 0.97));
        g.fillRoundRect(x, y, w, h, r, r);
        g.setEffect(null);
        g.setStroke(alpha(p.border, 0.95));
        g.setLineWidth(bw);
        g.strokeRoundRect(x, y, w, h, r, r);
    }

    private void windowBody(GraphicsContext g, Palette p, double x, double y, double w, double h, double r,
                            boolean titleBar) {
        double stripH = titleBar ? Math.max(9, h * 0.16) : 0;
        if (titleBar) {
            g.setFill(alpha(p.surfaceAlt, 0.95));
            g.fillRoundRect(x + 1, y + 1, w - 2, stripH, Math.max(0, r - 1), Math.max(0, r - 1));
            g.setFill(p.accent);
            g.fillOval(x + 6, y + stripH / 2 - 1.6, 3.2, 3.2);
            g.setFill(alpha(p.dim, 0.9));
            g.fillRoundRect(x + 12, y + stripH / 2 - 1, Math.min(40, w * 0.3), 2, 1, 1);
            // window buttons: three dots on the right
            for (int i = 0; i < 3; i++) {
                g.setFill(alpha(p.dim, 0.75));
                g.fillOval(x + w - 20 + i * 6, y + stripH / 2 - 1.4, 2.8, 2.8);
            }
        }
        double cx = x + 8;
        double cy = y + stripH + 7;
        double cw = w - 16;
        g.setFill(p.text);
        g.fillRoundRect(cx, cy, Math.min(cw * 0.55, 74), 5, 2, 2);
        g.setFill(alpha(p.dim, 0.85));
        g.fillRoundRect(cx, cy + 9, cw * 0.7, 3, 1.5, 1.5);
        g.fillRoundRect(cx, cy + 15, cw * 0.48, 3, 1.5, 1.5);
        // two content cards, so surface, border weight and radius are visible as panels
        double cardW = Math.min((cw - 8) / 2, 52);
        double cardH = Math.min(30, h - stripH - 26);
        if (cardH > 10) {
            for (int i = 0; i < 2; i++) {
                double cardX = cx + i * (cardW + 8);
                g.setFill(alpha(p.surfaceAlt, 0.95));
                g.fillRoundRect(cardX, cy + 22, cardW, cardH, Math.max(1, r * 0.7), Math.max(1, r * 0.7));
                g.setStroke(alpha(p.border, 0.85));
                g.setLineWidth(Math.max(0.4, p.borderWidth * 0.7));
                g.strokeRoundRect(cardX, cy + 22, cardW, cardH, Math.max(1, r * 0.7), Math.max(1, r * 0.7));
                g.setFill(i == 0 ? alpha(p.accent, 0.95) : alpha(p.accent2, 0.95));
                g.fillRoundRect(cardX + 5, cy + 27, Math.min(14, cardW - 10), 5, clamp(p.chipRadius * 0.5, 1, 4),
                        clamp(p.chipRadius * 0.5, 1, 4));
                g.setFill(alpha(p.dim, 0.8));
                g.fillRoundRect(cardX + 5, cy + 36, cardW - 14, 2.4, 1.2, 1.2);
                g.fillRoundRect(cardX + 5, cy + 41, cardW - 22, 2.4, 1.2, 1.2);
            }
        }
        // primary action at the foot of the window
        double btnY = y + h - 13;
        if (btnY > cy + 24) {
            g.setFill(p.accent);
            g.fillRoundRect(cx, btnY, Math.min(34, cw * 0.4), 9, clamp(p.chipRadius * 0.6, 1, 6),
                    clamp(p.chipRadius * 0.6, 1, 6));
        }
    }

    private void smallDialog(GraphicsContext g, Palette p, double x, double y, double w, double h, double r) {
        g.setFill(alpha(p.surfaceAlt, 0.98));
        g.fillRoundRect(x + 1, y + 1, w - 2, Math.max(8, h * 0.22), Math.max(0, r - 1), Math.max(0, r - 1));
        g.setFill(alpha(p.dim, 0.9));
        g.fillRoundRect(x + 6, y + 6, Math.min(26, w * 0.4), 2.2, 1, 1);
        g.setFill(alpha(p.text, 0.9));
        g.fillRoundRect(x + 6, y + h * 0.42, w - 26, 2.6, 1.3, 1.3);
        g.setFill(p.accent);
        g.fillRoundRect(x + 6, y + h - 12, 18, 7, clamp(p.chipRadius * 0.5, 1, 4), clamp(p.chipRadius * 0.5, 1, 4));
        g.setFill(alpha(p.dim, 0.8));
        g.fillRoundRect(x + 28, y + h - 12, 14, 7, clamp(p.chipRadius * 0.5, 1, 4), clamp(p.chipRadius * 0.5, 1, 4));
    }

    private void tabStrip(GraphicsContext g, Palette p, double x, double y, double w, double r) {
        double tabW = Math.min(46, w * 0.22);
        for (int i = 0; i < 3; i++) {
            g.setFill(i == 0 ? alpha(p.accent, 0.35) : alpha(p.surfaceAlt, 0.9));
            g.fillRoundRect(x + 6 + i * (tabW + 3), y + 2.5, tabW, 7, Math.max(1, r * 0.5), Math.max(1, r * 0.5));
        }
    }

    // ---------------------------------------------------------------- shell pieces

    private void taskbar(GraphicsContext g, Palette p, int arch) {
        double bw = Math.max(0.5, Math.min(2.0, p.borderWidth));
        double chip = clamp(p.chipRadius * 0.5, 1, 5);
        switch (arch % 5) {
            case 0: {   // full-width bar at the bottom
                double h = 13;
                g.setFill(alpha(p.surfaceAlt, 0.97));
                g.fillRect(0, DESIGN_H - h, DESIGN_W, h);
                g.setStroke(alpha(p.border, 0.9));
                g.setLineWidth(bw);
                g.strokeLine(0, DESIGN_H - h, DESIGN_W, DESIGN_H - h);
                g.setFill(p.accent);
                g.fillRoundRect(5, DESIGN_H - h + 3.5, 14, 6, chip, chip);
                for (int i = 0; i < 4; i++) {
                    g.setFill(alpha(p.dim, 0.75));
                    g.fillRoundRect(26 + i * 13, DESIGN_H - h + 4, 9, 5, chip, chip);
                }
                g.setFill(alpha(p.text, 0.85));
                g.fillRoundRect(DESIGN_W - 34, DESIGN_H - h + 4.5, 26, 4, 1.5, 1.5);
                break;
            }
            case 1: {   // floating centred pill
                double w = DESIGN_W * 0.55, h = 12;
                double x = (DESIGN_W - w) / 2, y = DESIGN_H - h - 4;
                g.setFill(alpha(p.surfaceAlt, 0.96));
                g.fillRoundRect(x, y, w, h, h / 2, h / 2);
                g.setStroke(alpha(p.border, 0.9));
                g.setLineWidth(bw);
                g.strokeRoundRect(x, y, w, h, h / 2, h / 2);
                for (int i = 0; i < 5; i++) {
                    g.setFill(i == 2 ? p.accent : alpha(p.dim, 0.7));
                    g.fillOval(x + 8 + i * 16, y + 3.5, 5, 5);
                }
                break;
            }
            case 2: {   // vertical rail on the left
                double w = 13;
                g.setFill(alpha(p.surfaceAlt, 0.97));
                g.fillRect(0, 0, w, DESIGN_H);
                g.setStroke(alpha(p.border, 0.9));
                g.setLineWidth(bw);
                g.strokeLine(w, 0, w, DESIGN_H);
                for (int i = 0; i < 6; i++) {
                    g.setFill(i == 0 ? p.accent : alpha(p.dim, 0.7));
                    g.fillRoundRect(3.5, 6 + i * 15, 6, 6, chip, chip);
                }
                break;
            }
            case 3: {   // bar at the top with the clock on the right
                double h = 11;
                g.setFill(alpha(p.surfaceAlt, 0.97));
                g.fillRect(0, 0, DESIGN_W, h);
                g.setStroke(alpha(p.border, 0.9));
                g.setLineWidth(bw);
                g.strokeLine(0, h, DESIGN_W, h);
                g.setFill(p.accent);
                g.fillRoundRect(4, 3, 12, 5, chip, chip);
                for (int i = 0; i < 3; i++) {
                    g.setFill(alpha(p.dim, 0.7));
                    g.fillRoundRect(22 + i * 11, 3.5, 8, 4, chip, chip);
                }
                g.setFill(alpha(p.text, 0.85));
                g.fillRoundRect(DESIGN_W - 30, 4, 24, 3.4, 1.4, 1.4);
                break;
            }
            default: {  // no taskbar: a dock is drawn instead, see dockOrWidget
                break;
            }
        }
    }

    private void startMenu(GraphicsContext g, Palette p, int arch) {
        if (arch % 8 != 6) return;   // one archetype opens the start menu
        double x = 6, y = DESIGN_H - 60, w = 74, h = 46;
        g.setFill(alpha(p.surface, 0.98));
        g.fillRoundRect(x, y, w, h, clamp(p.radius * 0.6, 2, 10), clamp(p.radius * 0.6, 2, 10));
        g.setStroke(alpha(p.border, 0.95));
        g.setLineWidth(Math.max(0.5, p.borderWidth));
        g.strokeRoundRect(x, y, w, h, clamp(p.radius * 0.6, 2, 10), clamp(p.radius * 0.6, 2, 10));
        g.setFill(alpha(p.text, 0.9));
        g.fillRoundRect(x + 6, y + 6, 22, 3, 1.5, 1.5);
        for (int i = 0; i < 8; i++) {
            double cx = x + 6 + (i % 4) * 17;
            double cy = y + 14 + (i / 4) * 15;
            g.setFill(i % 3 == 0 ? alpha(p.accent, 0.9) : alpha(p.dim, 0.75));
            g.fillRoundRect(cx, cy, 10, 10, clamp(p.chipRadius * 0.4, 1, 4), clamp(p.chipRadius * 0.4, 1, 4));
        }
    }

    private void dockOrWidget(GraphicsContext g, Palette p, int arch) {
        if (arch % 8 == 7) {          // widget panel on the right
            double x = DESIGN_W - 52, y = 10, w = 46, h = 40;
            g.setFill(alpha(p.surfaceAlt, 0.95));
            g.fillRoundRect(x, y, w, h, clamp(p.radius * 0.6, 2, 10), clamp(p.radius * 0.6, 2, 10));
            g.setStroke(alpha(p.border, 0.9));
            g.setLineWidth(Math.max(0.5, p.borderWidth));
            g.strokeRoundRect(x, y, w, h, clamp(p.radius * 0.6, 2, 10), clamp(p.radius * 0.6, 2, 10));
            g.setFill(alpha(p.text, 0.9));
            g.fillRoundRect(x + 6, y + 6, 18, 3, 1.5, 1.5);
            g.setFill(alpha(p.accent, 0.9));
            g.fillRoundRect(x + 6, y + 14, 22, 10, 2, 2);
            g.setFill(alpha(p.dim, 0.8));
            g.fillRoundRect(x + 6, y + 28, w - 16, 2.4, 1.2, 1.2);
            g.fillRoundRect(x + 6, y + 33, w - 22, 2.4, 1.2, 1.2);
            return;
        }
        if (arch % 5 == 4) {          // dock at the bottom centre instead of a taskbar
            double w = 96, h = 15;
            double x = (DESIGN_W - w) / 2, y = DESIGN_H - h - 4;
            g.setFill(alpha(p.surfaceAlt, 0.94));
            g.fillRoundRect(x, y, w, h, 7, 7);
            g.setStroke(alpha(p.border, 0.9));
            g.setLineWidth(Math.max(0.5, p.borderWidth));
            g.strokeRoundRect(x, y, w, h, 7, 7);
            for (int i = 0; i < 6; i++) {
                g.setFill(i == 1 ? p.accent : (i == 4 ? p.accent2 : alpha(p.dim, 0.7)));
                g.fillOval(x + 7 + i * 14, y + 4, 7, 7);
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private static Color alpha(Color c, double a) {
        return Color.color(c.getRed(), c.getGreen(), c.getBlue(), clamp(a, 0, 1));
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

    /** The entry's own values, resolved once per draw. */
    private static final class Palette {
        final Color bg, bgAlt, surface, surfaceAlt, border, text, dim, accent, accent2;
        final double radius, borderWidth, chipRadius, shadowBlur;

        Palette(Theme t) {
            Color b = web(t.bg, Color.web("#0b0c10"));
            bg = b;
            bgAlt = web(t.bgAlt, b);
            surface = web(t.surface, bgAlt);
            surfaceAlt = web(t.surfaceAlt, surface);
            border = web(t.border, surface);
            text = web(t.text, Color.WHITE);
            dim = web(t.textDim, text);
            accent = web(t.accent, text);
            accent2 = web(t.accent2, accent);
            radius = t.radius;
            borderWidth = t.borderWidth;
            chipRadius = t.chipRadius;
            shadowBlur = t.shadowBlur;
        }
    }
}
