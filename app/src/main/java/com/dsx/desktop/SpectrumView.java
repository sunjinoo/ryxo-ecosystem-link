package com.dsx.desktop;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * The theme's audio visualizer. It draws only what {@link AudioSpectrum} actually measured: band magnitudes taken
 * from a real recording of the system's playback output.
 *
 * When there is no playback data the canvas draws a flat line and the widget prints the reason. There is no idle
 * animation standing in for music, because a moving shape that is not reading audio would be a false claim.
 */
public final class SpectrumView extends Canvas {

    private final DesktopThemeSpec spec;
    private double[] smoothed = new double[AudioSpectrum.BANDS];
    private boolean hasData;
    // The visualizer is the one instrument drawn bare on the artwork: no disc, no track, no plate behind it. A dial
    // grounds itself with its own face and keeps the theme's ink on any wallpaper; these bars do not, so on theme 88
    // the pale accent band vanished into a pale patch of the wallpaper. Only this mark is fitted to its ground.
    private boolean groundKnown;
    private boolean lightGround;
    private double groundWorst;
    private double[] lastBands;

    public SpectrumView(DesktopThemeSpec spec, double width, double height) {
        super(width, height);
        this.spec = spec;
    }

    /**
     * Tells the visualizer what it is drawn on. Called once per placement with the measured ground; every later frame
     * is drawn in a colour that can be seen against it.
     */
    public void fitTo(double mean, double darkest, double brightest) {
        groundKnown = true;
        lightGround = mean > 0.55;
        groundWorst = brightest;
        // The bars cross the whole width of the card, so one colour cannot clear both ends of it: where the ground is
        // uneven they carry an edge the way the words do - a light one under dark bars, a dark one under light bars.
        if (brightest - darkest > 0.34) {
            javafx.scene.effect.DropShadow edge = new javafx.scene.effect.DropShadow();
            edge.setRadius(4);
            edge.setSpread(0.55);
            edge.setOffsetY(0);
            edge.setColor(lightGround ? Color.rgb(255, 255, 255, 0.85) : Color.rgb(0, 0, 0, 0.85));
            setEffect(edge);
        } else {
            setEffect(null);
        }
        update(lastBands);
    }

    /** The theme's colour, moved in lightness only as far as the ground under it requires. */
    private Color fitted(Color c) {
        if (!groundKnown) return c;
        double l = 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
        if (ratio(l, groundWorst) >= 3.0) return c;
        Color target = lightGround ? Color.web("#101010") : Color.web("#F4F4F4");
        for (double f = 0.1; f <= 1.0001; f += 0.1) {
            Color mix = c.interpolate(target, f);
            double ml = 0.2126 * mix.getRed() + 0.7152 * mix.getGreen() + 0.0722 * mix.getBlue();
            if (ratio(ml, groundWorst) >= 3.0) {
                return Color.color(mix.getRed(), mix.getGreen(), mix.getBlue(), c.getOpacity());
            }
        }
        return Color.color(target.getRed(), target.getGreen(), target.getBlue(), c.getOpacity());
    }

    private static double ratio(double a, double b) {
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    /** Draws one frame from a fresh spectrum, or the flat "no data" line when bands is null. */
    public void update(double[] bands) {
        lastBands = bands;
        GraphicsContext g = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        g.clearRect(0, 0, w, h);
        Color accent = fitted(Color.web(spec.accent));
        Color alt = fitted(Color.web(spec.accentAlt));
        hasData = bands != null;
        if (bands == null) {
            g.setStroke(accent.deriveColor(0, 1, 1, 0.45));
            g.setLineWidth(1.0);
            g.strokeLine(8, h / 2, w - 8, h / 2);
            return;
        }
        for (int i = 0; i < smoothed.length; i++) {
            smoothed[i] = smoothed[i] * 0.55 + bands[i] * 0.45;
        }
        double[] v = smoothed;
        switch (spec.visualizer) {
            case ORBITAL_RINGS, CIRCULAR_RINGS, SIGNATURE_RYXO, CRYSTAL_STRUCTURE, LUMINOUS_BOTANICAL,
                 LUMINOUS_PARTICLES -> rings(g, w, h, accent, alt, v);
            case EQUALIZER_BARS, PIXEL_BARS, TELEMETRY_BARS, MECHANICAL_BARS, STUDIO_SPECTRUM, HI_FI_BARS,
                 CIRCUIT_SPECTRUM, CRYSTAL_BARS, GREEN_FLOW -> bars(g, w, h, accent, alt, v, false);
            case SPECTRUM_TRACES, TACTICAL_TRACE, THIN_LINE, MIST_WAVE, COASTAL_WAVE, PASTEL_CURVES,
                 PLANT_WAVES, PETAL_WAVE, FLUID_WAVE, SOLAR_RAYS, AMBER_WAVE, WARM_PULSE, CRIMSON_STROKES,
                 LIGHTNING_WAVE, SPATIAL_WAVE -> wave(g, w, h, accent, alt, v);
        }
    }

    public boolean hasData() { return hasData; }

    private void bars(GraphicsContext g, double w, double h, Color accent, Color alt, double[] v, boolean mirror) {
        int n = v.length;
        double gap = Math.max(1.0, w / n * 0.28);
        double bw = (w - gap * (n + 1)) / n;
        for (int i = 0; i < n; i++) {
            double bh = Math.max(2, v[i] * (h - 8));
            g.setFill(i % 3 == 0 ? alt : accent);
            g.fillRect(gap + i * (bw + gap), h - 4 - bh, bw, bh);
            if (mirror) g.fillRect(gap + i * (bw + gap), 4, bw, bh * 0.5);
        }
    }

    private void wave(GraphicsContext g, double w, double h, Color accent, Color alt, double[] v) {
        int n = v.length;
        g.setLineWidth(1.8);
        for (int pass = 0; pass < 2; pass++) {
            g.setStroke(pass == 0 ? accent : alt.deriveColor(0, 1, 1, 0.7));
            g.beginPath();
            for (int i = 0; i < n; i++) {
                double x = 6 + (w - 12) * i / (double) (n - 1);
                double amp = v[i] * (h * 0.42);
                double y = h / 2 + Math.sin(i * 0.9 + pass * Math.PI) * amp;
                if (i == 0) g.moveTo(x, y);
                else g.lineTo(x, y);
            }
            g.stroke();
        }
    }

    private void rings(GraphicsContext g, double w, double h, Color accent, Color alt, double[] v) {
        double cx = w / 2;
        double cy = h / 2;
        double base = Math.min(w, h) * 0.18;
        for (int i = 0; i < 5; i++) {
            double band = v[(i * v.length) / 5];
            double r = base + i * Math.min(w, h) * 0.07 + band * Math.min(w, h) * 0.05;
            g.setStroke(i % 2 == 0 ? accent.deriveColor(0, 1, 1, 0.9) : alt.deriveColor(0, 1, 1, 0.7));
            g.setLineWidth(1.2 + band * 2.2);
            g.strokeOval(cx - r, cy - r, r * 2, r * 2);
        }
        for (int i = 0; i < v.length; i += 3) {
            double a = (i / (double) v.length) * Math.PI * 2;
            double r = base + v[i] * Math.min(w, h) * 0.32;
            g.setFill(accent.deriveColor(0, 1, 1, 0.8));
            g.fillOval(cx + Math.cos(a) * r - 1.5, cy + Math.sin(a) * r - 1.5, 3, 3);
        }
    }
}
