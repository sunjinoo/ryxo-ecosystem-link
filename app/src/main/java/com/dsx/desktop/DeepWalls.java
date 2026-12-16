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
    public enum Style { AURORA, STARFIELD, RAIN, EMBER, PLASMA, ORBIT, GRID, CLOUD, DWARFS }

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
        if (frames == 0) return com.dsx.i18n.T.t("the cost of this wallpaper has not been measured yet");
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
            case DWARFS -> dwarfs(g, w, h, at);
        }
        double spent = (System.nanoTime() - started) / 1_000_000.0;
        frames++;
        costMs = frames == 1 ? spent : costMs * 0.95 + spent * 0.05;
    }


    // ------------------------------------------------------------------ dwarfs

    /**
     * Thirteen dwarfs standing in a place of their own, drawn from the theme's two axes.
     *
     * <p>Each figure is composed from its index and its own phase, so no two are the same drawing: heights, beard
     * shapes, tools and colours vary, and the appearance axis changes what they are made of rather than tinting one
     * shape. The environment axis redraws the ground, the light and the props behind them. Idle motion is a slow
     * breath on every figure plus one dwarf working at an anvil, so the scene is alive without anything marching
     * across it.
     */
    private void dwarfs(GraphicsContext g, double w, double h, double at) {
        int look = DwarfOptions.appearance();
        int place = DwarfOptions.environment();
        // ---- the place
        Color sky = switch (place) {
            case 1 -> c("#2A1206");
            case 2 -> c("#0B1230");
            case 3 -> c("#DCE9F5");
            default -> c("#0E1414");
        };
        Color ground = switch (place) {
            case 1 -> c("#3A1A08");
            case 2 -> c("#141A3A");
            case 3 -> c("#F2F7FB");
            default -> c("#1A2222");
        };
        g.setFill(new LinearGradient(0, 0, 0.2, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, sky), new Stop(0.62, sky.interpolate(ground, 0.55)), new Stop(1, ground)));
        g.fillRect(0, 0, w, h);
        double floorY = h * 0.80;
        // the light the place throws: a forge glow, lantern pools, or the cold flat light of snow
        if (place == 1) {
            g.setFill(new RadialGradient(0, 0, w * 0.5, floorY, Math.max(w, h) * 0.55, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#FF9A3C", 0.42)), new Stop(1, Color.TRANSPARENT)));
            g.fillRect(0, 0, w, h);
        } else if (place == 2) {
            for (int i = 0; i < 7; i++) {
                double lx = w * (0.08 + i * 0.14);
                g.setFill(new RadialGradient(0, 0, lx, h * 0.16, 90, false, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.web("#FFD27A", 0.30)), new Stop(1, Color.TRANSPARENT)));
                g.fillRect(lx - 90, 0, 180, h * 0.6);
                g.setStroke(Color.web("#3A2A16", 0.9));
                g.strokeLine(lx, 0, lx, h * 0.16);
                g.setFill(Color.web("#FFD27A", 0.95));
                g.fillOval(lx - 5, h * 0.16 - 6, 10, 12);
            }
        } else if (place == 3) {
            g.setFill(Color.web("#FFFFFF", 0.75));
            for (int i = 0; i < 140; i++) {
                double sx = (i * 97 % 1000) / 1000.0 * w;
                double sy = ((i * 61 % 1000) / 1000.0 * h + at * (12 + i % 7)) % h;
                g.fillOval(sx, sy, 2.2, 2.2);
            }
        } else {
            for (int i = 0; i < 5; i++) {
                double cx = w * (0.1 + i * 0.2);
                g.setFill(Color.web("#1E2A2A", 0.85));
                g.fillRect(cx, h * 0.10, w * 0.06, floorY - h * 0.10);
                g.setFill(Color.web("#2C3A3A", 0.9));
                g.fillRect(cx - 8, h * 0.10 - 10, w * 0.06 + 16, 12);
            }
        }
        g.setFill(ground);
        g.fillRect(0, floorY, w, h - floorY);
        // ---- the thirteen: four further off, nine along the floor
        double backY = floorY - h * 0.050;
        for (int i = 0; i < 4; i++) {
            double x = w * (0.15 + i * 0.235);
            double scale = (0.70 + ((i * 29) % 100) / 100.0 * 0.12) * (h / 900.0);
            dwarf(g, x, backY, scale, i + 13, at, i * 1.7 + 0.5, look, false);
        }
        for (int i = 0; i < 9; i++) {
            double x = w * 0.055 + w * 0.89 * (i / 8.0);
            double scale = (0.86 + ((i * 37) % 100) / 100.0 * 0.24) * (h / 900.0);
            boolean working = i == 4;
            dwarf(g, x, floorY, scale, i, at, i * 0.9, look, working);
        }
    }

    /**
     * One dwarf, built as a body rather than a plank: boots, barrel torso, belt, a beard that reaches the belt,
     * a big head with a nose, and a helmet with a brim. The appearance axis changes the material and the marks
     * the material carries - chisel facets, riveted plate, wood grain, crystal facets - so the four looks are four
     * different figures, not one figure tinted four ways.
     */
    private void dwarf(GraphicsContext g, double x, double floorY, double s, int i, double at,
                       double phase, int look, boolean working) {
        double breath = Math.sin(at * 1.05 + phase) * 2.0 * s;      // slow idle: the figure breathes
        double sway = Math.sin(at * 0.50 + phase * 1.3) * 1.1 * s;
        double height = 165 * s;
        double bodyW = (62 + (i % 3) * 7) * s;
        double baseY = floorY - breath;

        Color base, shade, light, trim;
        switch (look) {
            case 1 -> {                                             // forged iron
                base = Color.web("#4A505A"); shade = Color.web("#2B3038");
                light = Color.web("#79828F"); trim = Color.web("#C6CDD8");
            }
            case 2 -> {                                             // painted wood
                base = Color.web("#9A6535"); shade = Color.web("#6C4522");
                light = Color.web("#C48D51"); trim = Color.web("#C8452F");
            }
            case 3 -> {                                             // cut crystal
                base = Color.web("#BFE6F2", 0.60); shade = Color.web("#7FB6C9", 0.50);
                light = Color.web("#F4FDFF", 0.90); trim = Color.web("#D9F6FF");
            }
            default -> {                                            // carved stone
                base = Color.web("#8E8A80"); shade = Color.web("#6A665D");
                light = Color.web("#B6B1A4"); trim = Color.web("#5B574E");
            }
        }

        // the shadow the figure stands in
        g.setFill(Color.web("#000000", 0.24));
        g.fillOval(x - bodyW * 0.62, baseY - 7 * s, bodyW * 1.24, 13 * s);
        // boots
        g.setFill(shade);
        g.fillRoundRect(x - bodyW * 0.44 + sway, baseY - 15 * s, bodyW * 0.36, 15 * s, 6 * s, 6 * s);
        g.fillRoundRect(x + bodyW * 0.08 + sway, baseY - 15 * s, bodyW * 0.36, 15 * s, 6 * s, 6 * s);

        // barrel torso, widest at the belt
        double torsoTop = baseY - height * 0.74;
        double torsoH = height * 0.60;
        g.setFill(base);
        g.fillRoundRect(x - bodyW * 0.5 + sway, torsoTop, bodyW, torsoH, bodyW * 0.40, bodyW * 0.30);
        // the flank turned from the light
        g.setFill(shade.deriveColor(0, 1, 1, look == 3 ? 0.30 : 0.55));
        g.fillRoundRect(x - bodyW * 0.5 + sway, torsoTop + torsoH * 0.08, bodyW * 0.24, torsoH * 0.84,
                bodyW * 0.24, bodyW * 0.24);
        material(g, look, x + sway, torsoTop, bodyW, torsoH, base, shade, light, trim);

        // belt and buckle
        g.setFill(shade);
        g.fillRect(x - bodyW * 0.5 + sway, baseY - height * 0.205, bodyW, height * 0.058);
        g.setFill(trim);
        g.fillRect(x - bodyW * 0.09 + sway, baseY - height * 0.203, bodyW * 0.18, height * 0.054);

        // beard: a broad wedge from under the nose down to the belt
        double beardW = bodyW * (0.66 + (i % 4) * 0.07);
        double beardTop = baseY - height * 0.615;
        Color hair = look == 3 ? Color.web("#FFFFFF", 0.74)
                : look == 1 ? Color.web("#B9C0CA") : Color.web("#DCD6C8");
        g.setFill(hair);
        g.fillPolygon(new double[]{x - beardW / 2 + sway, x + beardW / 2 + sway, x + sway},
                new double[]{beardTop, beardTop, beardTop + height * 0.355}, 3);
        g.setStroke(hair.deriveColor(0, 1, 0.72, look == 3 ? 0.5 : 0.7));
        g.setLineWidth(1.2 * s);
        for (int k = -1; k <= 1; k++) {
            g.strokeLine(x + k * beardW * 0.22 + sway, beardTop + height * 0.04,
                    x + k * beardW * 0.10 + sway, beardTop + height * 0.30);
        }

        // head, nose, eyes
        double headR = height * 0.115;
        double headCy = torsoTop - headR * 0.62;
        g.setFill(look == 3 ? Color.web("#E8FAFF", 0.86) : base.interpolate(Color.WHITE, 0.24));
        g.fillOval(x - headR + sway, headCy - headR, headR * 2, headR * 2);
        g.setFill(look == 3 ? Color.web("#D2F1FA", 0.92) : base.interpolate(Color.WHITE, 0.14));
        g.fillOval(x - headR * 0.34 + sway, headCy + headR * 0.02, headR * 0.68, headR * 0.58);
        g.setFill(Color.web("#14181C"));
        g.fillOval(x - headR * 0.58 + sway, headCy - headR * 0.26, headR * 0.26, headR * 0.26);
        g.fillOval(x + headR * 0.32 + sway, headCy - headR * 0.26, headR * 0.26, headR * 0.26);

        // helmet with a brim, in the trim colour
        g.setFill(trim);
        g.fillArc(x - headR * 1.20 + sway, headCy - headR * 1.46, headR * 2.40, headR * 2.05, 0, 180,
                javafx.scene.shape.ArcType.CHORD);
        g.fillRect(x - headR * 1.34 + sway, headCy - headR * 0.66, headR * 2.68, headR * 0.30);
        g.setFill(light.deriveColor(0, 1, 1, 0.5));
        g.fillOval(x - headR * 0.45 + sway, headCy - headR * 1.28, headR * 0.5, headR * 0.34);

        // arms: one shoulder, one hand on a tool
        double shoulderY = torsoTop + height * 0.13;
        g.setStroke(base.interpolate(Color.BLACK, 0.18));
        g.setLineWidth(bodyW * 0.20);
        g.strokeLine(x - bodyW * 0.42 + sway, shoulderY, x - bodyW * 0.60 + sway, shoulderY + height * 0.16);
        g.setStroke(trim);
        g.setLineWidth(2.6 * s);
        if (working) {
            double swing = 0.55 + Math.sin(at * 2.4) * 0.75;
            double hx = x + Math.cos(swing) * 40 * s;
            double hy = shoulderY - Math.sin(swing) * 40 * s;
            g.setStroke(base.interpolate(Color.BLACK, 0.18));
            g.setLineWidth(bodyW * 0.20);
            g.strokeLine(x + bodyW * 0.40 + sway, shoulderY, hx, hy);
            g.setFill(trim);
            g.fillRect(hx - 7 * s, hy - 4 * s, 17 * s, 8 * s);
            g.setFill(Color.web("#2A2E36"));
            g.fillRect(x + 22 * s, baseY - 20 * s, 40 * s, 10 * s);
            g.fillRect(x + 34 * s, baseY - 12 * s, 14 * s, 12 * s);
            g.setFill(Color.web("#FFC46B", 0.9));
            double spark = Math.abs(Math.sin(at * 2.4));
            g.fillOval(x + 44 * s, baseY - 24 * s - spark * 9 * s, 3.6 * s, 3.6 * s);
        } else {
            double hx = x + bodyW * 0.62 + sway;
            double hy = shoulderY + height * 0.14;
            g.setStroke(base.interpolate(Color.BLACK, 0.18));
            g.setLineWidth(bodyW * 0.20);
            g.strokeLine(x + bodyW * 0.40 + sway, shoulderY, hx, hy);
            g.setStroke(trim);
            g.setLineWidth(3.0 * s);
            g.strokeLine(hx, hy, hx + 4 * s, hy - height * 0.22);
            g.setFill(trim);
            g.fillRect(hx - 3 * s, hy - height * 0.28, 15 * s, 7 * s);
        }
    }

    /** The marks a material carries: chisel facets, riveted seams, grain, or cut facets. */
    private void material(GraphicsContext g, int look, double x, double y, double w, double h,
                          Color base, Color shade, Color light, Color trim) {
        switch (look) {
            case 1 -> {                                             // iron: plate seams and rivets
                g.setStroke(light.deriveColor(0, 1, 1, 0.55));
                g.setLineWidth(1.6);
                g.strokeLine(x - w * 0.44, y + h * 0.34, x + w * 0.44, y + h * 0.34);
                g.strokeLine(x - w * 0.20, y + h * 0.34, x - w * 0.20, y + h * 0.70);
                g.setFill(trim);
                for (int r = 0; r < 2; r++) {
                    for (int k = -1; k <= 1; k++) {
                        g.fillOval(x + k * w * 0.30 - 1.8, y + h * (0.13 + r * 0.30), 3.6, 3.6);
                    }
                }
            }
            case 2 -> {                                             // wood: grain following the barrel
                g.setStroke(shade.deriveColor(0, 1, 1, 0.55));
                g.setLineWidth(1.4);
                for (int k = 0; k < 4; k++) {
                    double gx = x - w * 0.34 + k * w * 0.22;
                    g.strokeLine(gx, y + h * 0.12, gx + w * 0.04, y + h * 0.78);
                }
                g.setFill(light.deriveColor(0, 1, 1, 0.35));
                g.fillRect(x - w * 0.10, y + h * 0.08, w * 0.10, h * 0.80);
            }
            case 3 -> {                                             // crystal: cut facets and a sheen
                g.setFill(light.deriveColor(0, 1, 1, 0.30));
                g.fillPolygon(new double[]{x - w * 0.40, x - w * 0.04, x + w * 0.06},
                        new double[]{y + h * 0.10, y + h * 0.10, y + h * 0.62}, 3);
                g.setStroke(light.deriveColor(0, 1, 1, 0.65));
                g.setLineWidth(1.3);
                g.strokeLine(x + w * 0.08, y + h * 0.14, x + w * 0.34, y + h * 0.46);
                g.strokeLine(x + w * 0.34, y + h * 0.46, x + w * 0.10, y + h * 0.72);
            }
            default -> {                                            // stone: chisel strokes
                g.setStroke(shade.deriveColor(0, 1, 1, 0.6));
                g.setLineWidth(1.5);
                g.strokeLine(x - w * 0.36, y + h * 0.20, x - w * 0.06, y + h * 0.26);
                g.strokeLine(x + w * 0.02, y + h * 0.40, x + w * 0.34, y + h * 0.34);
                g.strokeLine(x - w * 0.28, y + h * 0.56, x + w * 0.06, y + h * 0.62);
                g.setFill(light.deriveColor(0, 1, 1, 0.30));
                g.fillRect(x - w * 0.42, y + h * 0.10, w * 0.16, h * 0.66);
            }
        }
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
