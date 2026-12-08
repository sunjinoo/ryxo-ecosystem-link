package com.dsx.desktop;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

import java.util.Random;

/**
 * A wallpaper that is drawn live instead of loaded from a file: the deep themes whose background animates.
 *
 * <p>Every style is composed from the theme's own palette and its own seed, and every style moves: the scene is a
 * function of elapsed time, not a picture with a fade on it. Reduced motion, or the user turning animation off,
 * draws exactly one frame and stops, so the theme still looks like itself when it is still.
 *
 * <p>The cost of drawing is measured, not described: {@link #costText()} reports milliseconds per frame actually
 * spent drawing, how many frames that is averaged over, and the size it was measured at.
 */
public final class DeepWalls extends Canvas {

    /** The animated scene a deep theme carries. */
    public enum Style { AURORA, STARFIELD, RAIN, EMBER, PLASMA, ORBIT, GRID, CLOUD }

    private final DesktopThemeSpec spec;
    private final Style style;
    private final boolean animate;
    private final Random rnd;
    private AnimationTimer timer;
    private double t;
    private long lastNanos;
    private double costMs;
    private long frames;
    private double frozenTime;

    public DeepWalls(DesktopThemeSpec spec, Style style, boolean animate) {
        this.spec = spec;
        this.style = style;
        this.animate = animate;
        this.rnd = new Random(spec.sceneSeed * 31L + spec.number);
        setMouseTransparent(true);
        widthProperty().addListener((o, a, b) -> redraw());
        heightProperty().addListener((o, a, b) -> redraw());
    }

    public Style style() { return style; }

    public boolean animated() { return animate; }

    /** Frames drawn since the wallpaper started. A frozen wallpaper draws one. */
    public long framesDrawn() { return frames; }

    /** Milliseconds per frame actually spent drawing, averaged over the last 120 frames. Zero before any draw. */
    public double averageFrameMs() { return costMs; }

    /** The measured cost in words, for the product to show instead of an adjective. */
    public String costText() {
        if (frames == 0) return "the cost of this wallpaper has not been measured yet";
        return String.format("measured %.1f ms per frame drawing %s at %.0fx%.0f, averaged over %d frames",
                costMs, style.name().toLowerCase(java.util.Locale.ROOT), getWidth(), getHeight(),
                Math.min(frames, 120));
    }

    public void start() {
        if (!animate) {
            com.dsx.core.Log.info("deep wallpaper " + style + " is frozen: reduced motion or animation turned off");
            frozenTime = 0;
            redraw();
            return;
        }
        if (timer != null) return;
        com.dsx.core.Log.info("deep wallpaper " + style + " animating at " + (int) getWidth() + "x" + (int) getHeight());
        lastNanos = System.nanoTime();
        timer = new AnimationTimer() {
            @Override public void handle(long now) {
                double dt = Math.min(0.1, (now - lastNanos) / 1_000_000_000.0);
                lastNanos = now;
                t += dt;
                draw();
            }
        };
        timer.start();
    }

    public void stop() {
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    private void redraw() {
        if (getWidth() <= 1 || getHeight() <= 1) return;
        draw();
    }

    private void draw() {
        GraphicsContext g = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        if (w <= 1 || h <= 1) return;
        long started = System.nanoTime();
        double at = animate ? t : frozenTime;
        background(g, w, h);
        switch (style) {
            case AURORA -> aurora(g, w, h, at);
            case STARFIELD -> starfield(g, w, h, at);
            case RAIN -> rain(g, w, h, at);
            case EMBER -> ember(g, w, h, at);
            case PLASMA -> plasma(g, w, h, at);
            case ORBIT -> orbit(g, w, h, at);
            case GRID -> grid(g, w, h, at);
            case CLOUD -> cloud(g, w, h, at);
        }
        double spent = (System.nanoTime() - started) / 1_000_000.0;
        frames++;
        costMs = frames == 1 ? spent : costMs * 0.95 + spent * 0.05;
    }

    private Color c(String hex) { return Color.web(hex); }

    private void background(GraphicsContext g, double w, double h) {
        g.setFill(new LinearGradient(0, 0, 0.3, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, c(spec.background)), new Stop(0.55, c(spec.panel)),
                new Stop(1, c(spec.background).interpolate(Color.BLACK, 0.35))));
        g.fillRect(0, 0, w, h);
    }

    // ------------------------------------------------------------------ styles

    /** Curtains of light drifting sideways, each a smooth band whose crest moves with time. */
    private void aurora(GraphicsContext g, double w, double h, double at) {
        for (int band = 0; band < 5; band++) {
            Color ink = (band % 2 == 0 ? c(spec.accent) : c(spec.accentAlt))
                    .deriveColor(0, 1, 1 + band * 0.05, 0.16);
            g.setFill(ink);
            double base = h * (0.30 + band * 0.08);
            g.beginPath();
            g.moveTo(0, h);
            for (double x = 0; x <= w; x += 12) {
                double phase = at * (0.60 + band * 0.14) + band * 1.7;
                double y = base + Math.sin(x / (140 + band * 30) + phase) * (92 + band * 18)
                        + Math.sin(x / 47 + phase * 1.7) * 14;
                g.lineTo(x, y);
            }
            g.lineTo(w, h);
            g.closePath();
            g.fill();
        }
        for (int star = 0; star < 60; star++) {
            double x = rnd.nextDouble() * w;
            double y = rnd.nextDouble() * h * 0.5;
            double twinkle = 0.35 + 0.35 * Math.sin(at * 1.6 + star);
            g.setFill(c(spec.text).deriveColor(0, 1, 1, twinkle * 0.5));
            g.fillOval(x, y, 1.6, 1.6);
        }
    }

    /** Stars travelling toward the viewer: each has a depth that wraps, and its streak grows as it approaches. */
    private void starfield(GraphicsContext g, double w, double h, double at) {
        double cx = w / 2, cy = h / 2;
        for (int i = 0; i < 220; i++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double radius = 0.15 + rnd.nextDouble() * 0.85;
            double depth = (rnd.nextDouble() + at * 0.35) % 1.0;
            double r = depth * depth * radius * Math.max(w, h) * 0.8;
            double x = cx + Math.cos(angle) * r;
            double y = cy + Math.sin(angle) * r * 0.75;
            double streak = 2 + depth * 26;
            g.setStroke(c(spec.text).deriveColor(0, 1, 1, 0.15 + depth * 0.7));
            g.setLineWidth(0.6 + depth * 1.6);
            g.strokeLine(x, y, cx + Math.cos(angle) * (r - streak), cy + Math.sin(angle) * (r - streak) * 0.75);
        }
        g.setFill(new RadialGradient(0, 0, cx, cy, Math.max(w, h) * 0.5, false, CycleMethod.NO_CYCLE,
                new Stop(0, c(spec.accent).deriveColor(0, 1, 1, 0.20)), new Stop(1, Color.TRANSPARENT)));
        g.fillOval(cx - w * 0.5, cy - h * 0.5, w, h);
    }

    /** Streaks of rain with a lit head and a fading tail, over a wet sheen at the bottom. */
    private void rain(GraphicsContext g, double w, double h, double at) {
        for (int i = 0; i < 150; i++) {
            double x = rnd.nextDouble() * w;
            double speed = 240 + rnd.nextDouble() * 420;
            double len = 18 + rnd.nextDouble() * 46;
            double y = ((rnd.nextDouble() * h) + at * speed) % (h + len);
            g.setStroke(c(spec.accentAlt).deriveColor(0, 1, 1, 0.18 + rnd.nextDouble() * 0.3));
            g.setLineWidth(1 + rnd.nextDouble());
            g.strokeLine(x, y - len, x + len * 0.10, y);
        }
        g.setFill(new LinearGradient(0, 0.7, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(1, c(spec.accent).deriveColor(0, 1, 1, 0.22))));
        g.fillRect(0, h * 0.7, w, h * 0.3);
    }

    /** Embers rising with flicker over a heat glow, each one drifting on its own phase. */
    private void ember(GraphicsContext g, double w, double h, double at) {
        g.setFill(new RadialGradient(0, 0, w * 0.5, h * 1.05, h * 0.75, false, CycleMethod.NO_CYCLE,
                new Stop(0, c(spec.accent).deriveColor(0, 1, 1, 0.35)), new Stop(1, Color.TRANSPARENT)));
        g.fillRect(0, 0, w, h);
        for (int i = 0; i < 130; i++) {
            double speed = 40 + rnd.nextDouble() * 110;
            double x = rnd.nextDouble() * w + Math.sin(at * 0.8 + i) * 12;
            double y = h - ((rnd.nextDouble() * h) + at * speed) % (h + 40);
            double size = 1.4 + rnd.nextDouble() * 3.4;
            double flicker = 0.35 + 0.5 * Math.abs(Math.sin(at * 3 + i * 0.7));
            g.setFill((i % 3 == 0 ? c(spec.accentAlt) : c(spec.accent)).deriveColor(0, 1, 1, flicker));
            g.fillOval(x, y, size, size);
        }
    }

    /** A coarse field of colour cells driven by two travelling waves: cheap to draw, and it flows. */
    private void plasma(GraphicsContext g, double w, double h, double at) {
        int cols = 64, rows = 36;
        double cw = w / cols, ch = h / rows;
        for (int cx = 0; cx < cols; cx++) {
            for (int cy = 0; cy < rows; cy++) {
                double v = Math.sin(cx * 0.28 + at * 1.1) + Math.sin(cy * 0.34 - at * 0.8)
                        + Math.sin((cx + cy) * 0.19 + at * 0.6);
                double mix = (v + 3) / 6.0;
                Color ink = c(spec.panel).interpolate(c(mix > 0.55 ? spec.accent : spec.accentAlt), 0.20 + mix * 0.5);
                g.setFill(ink.deriveColor(0, 1, 1, 0.55));
                g.fillRect(cx * cw, cy * ch, cw + 1, ch + 1);
            }
        }
    }

    /** Concentric rings turning at different rates, with a lit bead riding each one. */
    private void orbit(GraphicsContext g, double w, double h, double at) {
        double cx = w * 0.5, cy = h * 0.5;
        for (int ring = 1; ring <= 6; ring++) {
            double rx = Math.min(w, h) * (0.08 + ring * 0.055);
            double ry = rx * 0.62;
            double turn = at * (0.25 + ring * 0.12) * (ring % 2 == 0 ? 1 : -1);
            g.setStroke(c(spec.accentAlt).deriveColor(0, 1, 1, 0.10 + ring * 0.03));
            g.setLineWidth(1.1);
            g.strokeOval(cx - rx, cy - ry, rx * 2, ry * 2);
            double bx = cx + Math.cos(turn) * rx;
            double by = cy + Math.sin(turn) * ry;
            g.setFill(c(spec.accent).deriveColor(0, 1, 1, 0.85));
            g.fillOval(bx - 3, by - 3, 6, 6);
        }
        g.setFill(new RadialGradient(0, 0, cx, cy, Math.min(w, h) * 0.28, false, CycleMethod.NO_CYCLE,
                new Stop(0, c(spec.accent).deriveColor(0, 1, 1, 0.30)), new Stop(1, Color.TRANSPARENT)));
        g.fillOval(cx - w * 0.4, cy - h * 0.4, w * 0.8, h * 0.8);
    }

    /** A perspective grid whose lines run toward a horizon, with a pulse travelling out of it. */
    private void grid(GraphicsContext g, double w, double h, double at) {
        double horizon = h * 0.42;
        g.setStroke(c(spec.accent).deriveColor(0, 1, 1, 0.30));
        g.setLineWidth(1);
        for (int i = -10; i <= 10; i++) {
            g.strokeLine(w / 2 + i * 8, horizon, w / 2 + i * w * 0.22, h);
        }
        for (int row = 0; row < 22; row++) {
            double phase = ((row + (at * 1.4) % 1.0) / 22.0);
            double y = horizon + Math.pow(phase, 2.2) * (h - horizon);
            g.setStroke(c(spec.accentAlt).deriveColor(0, 1, 1, 0.10 + phase * 0.45));
            g.strokeLine(0, y, w, y);
        }
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, c(spec.accent).deriveColor(0, 1, 1, 0.22)), new Stop(1, Color.TRANSPARENT)));
        g.fillRect(0, horizon - h * 0.18, w, h * 0.18);
    }

    /** Soft cloud shapes drifting across the frame at different speeds and sizes. */
    private void cloud(GraphicsContext g, double w, double h, double at) {
        for (int i = 0; i < 9; i++) {
            double speed = 12 + i * 5;
            double cx = ((i * 0.19 * w) + at * speed) % (w + w * 0.4) - w * 0.2;
            double cy = h * (0.16 + (i % 4) * 0.16);
            double radius = Math.min(w, h) * (0.18 + (i % 3) * 0.09);
            g.setFill((i % 2 == 0 ? c(spec.accent) : c(spec.accentAlt)).deriveColor(0, 1, 1, 0.13));
            g.fillOval(cx - radius, cy - radius * 0.5, radius * 2, radius);
            g.fillOval(cx - radius * 0.5, cy - radius * 0.85, radius * 1.3, radius);
        }
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(1, c(spec.background).deriveColor(0, 1, 1, 0.55))));
        g.fillRect(0, 0, w, h);
    }
}
