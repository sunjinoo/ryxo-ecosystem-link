package com.dsx.desktop;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * The theme's clock, drawn for its own clock style and fed the real system time.
 *
 * The style decides the mechanism (analogue, digital or both), how many rings it draws, what its hour marks are,
 * whether it carries a moon-phase sub-dial, whether the date sits under it, and how much glow it has. The theme's
 * own format string and typeface decide what the digits look like, so two themes sharing a mechanism still read
 * differently on the desktop.
 */
public final class ClockFace extends Canvas {

    /** True when the theme draws the date as its own reading, so the clock must not print it a second time. */
    private boolean dateSuppressed;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE d MMMM yyyy");

    /** The date under the clock in the interface's own language; an Arabic desktop does not print "Tue". */
    private static String dateLanguage;
    private static DateTimeFormatter dateFormatter = DATE;
    private static DateTimeFormatter dateFormat() {
        String code = com.dsx.i18n.I18n.code();
        if (!code.equals(dateLanguage)) {
            dateLanguage = code;
            java.util.Locale locale = "ar".equals(code) ? java.util.Locale.forLanguageTag("ar-EG") : java.util.Locale.getDefault();
            dateFormatter = DateTimeFormatter.ofPattern("EEE d MMMM yyyy", locale);
        }
        return dateFormatter;
    }

    private final DesktopThemeSpec spec;
    private boolean lightInk;

    public ClockFace(DesktopThemeSpec spec, double size) {
        this(spec, size, false);
    }

    public ClockFace(DesktopThemeSpec spec, double size, boolean lightInk) {
        super(size, size);
        this.spec = spec;
        this.lightInk = lightInk;
    }

    /** Switch the ink after layout has placed the clock: the wallpaper behind it decides, not the theme. */
    public void setLightInk(boolean lightInk) {
        this.lightInk = lightInk;
    }

    /**
     * The outline a style is built on. Shapes are not decoration: a square frame, a hexagon, a horizon arc and a
     * two-column face read differently at a glance, where recolouring a ring does not.
     */
    public enum Shape { RING, SQUARE, HEX, ARC, COLUMNS }

    /** Which outline this style draws. */
    Shape shape() {
        return shapeFor(spec.clock);
    }

    /** The outline for a style, with no JavaFX object needed: the test checks this without a toolkit. */
    public static Shape shapeFor(DesktopThemeSpec.ClockStyle clock) {
        return switch (clock) {
            case GRID_STRICT, GLASS_LAYERED, ARCHIVE_PLAIN, NORDIC_SIMPLE, MONO_MINIMAL -> Shape.SQUARE;
            case NATURAL_GEOMETRIC, PRISM_SPLIT, SPHERE_HOLO -> Shape.HEX;
            case THIN_ATMOSPHERIC, PHANTOM_THIN, SUNLIT_TYPO, PEARL_SOFT -> Shape.ARC;
            case BILLBOARD_VERTICAL, TIMELINE_DUAL, VERTICAL_BAND, TYPO_DELICATE, TYPO_PRECISE -> Shape.COLUMNS;
            default -> Shape.RING;
        };
    }

    /** Everything that makes one clock style different from another. */
    private record Cfg(boolean analogue, boolean digital, boolean hybrid, int rings, int ticks, boolean moon,
                       double glow, boolean pixel, boolean arc, boolean dateUnder, boolean seconds) { }

    /** Whether this style prints the time as digits. The five serif analogue styles are hands only. */
    public static boolean showsDigital(DesktopThemeSpec.ClockStyle clock) {
        return switch (clock) {
            case ANALOG_BOTANICAL, ANALOG_WOODEN, ANALOG_SERIF, ANTIQUE_SERIF, TRADITIONAL_BOLD -> false;
            default -> true;
        };
    }

    private Cfg cfg() {
        return switch (spec.clock) {
            case RING_ASTRONOMICAL, IMPERIAL_RING, SIGNATURE_RING ->
                    new Cfg(true, true, true, 3, 60, true, 0.5, false, true, true, false);
            case ORBITAL_RING, REACTOR_RING, SPHERE_HOLO, PRISM_SPLIT ->
                    new Cfg(true, true, true, 2, 24, false, 0.55, false, true, true, true);
            case BILLBOARD_VERTICAL -> new Cfg(false, true, false, 0, 0, false, 0.75, false, false, true, false);
            case ANALOG_BOTANICAL, ANALOG_WOODEN, ANALOG_SERIF, ANTIQUE_SERIF, TRADITIONAL_BOLD ->
                    new Cfg(true, false, false, 1, 12, false, 0.1, false, false, false, false);
            case SEGMENTED_LAYERED, SEGMENTED_ELECTRONIC, SEGMENTED_INDUSTRIAL, PIXEL_DIGITAL ->
                    new Cfg(false, true, false, 1, 0, false, 0.6, false, true, true, true);
            case CIRCULAR_METALLIC, INSTRUMENT_DIAL, PRESSURE_GAUGE ->
                    new Cfg(true, true, true, 2, 36, false, 0.3, false, true, true, false);
            case DASHBOARD_RACING, FLIGHT_STATUS, TACTICAL_DIGITAL, STORM_DIGITAL ->
                    new Cfg(false, true, false, 1, 40, false, 0.45, false, true, true, true);
            case MONO_MINIMAL, TYPO_PRECISE, THIN_ATMOSPHERIC, PHANTOM_THIN, ARCHIVE_PLAIN, NORDIC_SIMPLE,
                 GRID_STRICT -> new Cfg(false, true, false, 0, 0, false, 0.0, false, false, true, false);
            case TYPO_DELICATE, ROUNDED_SOFT, SUNLIT_TYPO, PEARL_SOFT ->
                    new Cfg(false, true, false, 1, 12, false, 0.12, false, false, true, false);
            case ORNATE_CELESTIAL -> new Cfg(true, true, true, 4, 72, true, 0.4, false, true, true, false);
            case GLASS_LAYERED -> new Cfg(false, true, false, 3, 0, false, 0.5, false, true, true, true);
            case NATURAL_GEOMETRIC -> new Cfg(false, true, true, 1, 8, false, 0.15, false, false, true, false);
            case TIMELINE_DUAL -> new Cfg(false, true, false, 2, 0, false, 0.35, false, true, true, true);
            case VERTICAL_BAND -> new Cfg(false, true, false, 0, 0, false, 0.3, false, false, true, true);
        };
    }

    private DateTimeFormatter formatter() {
        String f = spec.clockFormat == null || spec.clockFormat.isBlank() ? "HH:mm" : spec.clockFormat;
        try {
            return DateTimeFormatter.ofPattern(f);
        } catch (IllegalArgumentException e) {
            return DateTimeFormatter.ofPattern("HH:mm");
        }
    }

    /** Drops the date line under the clock, for a theme that already carries the date as its own reading. */
    public void suppressDate() {
        this.dateSuppressed = true;
    }

    public void render(LocalTime now, LocalDate date) {
        double w = getWidth();
        double h = getHeight();
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        Cfg c = cfg();
        Color accent = Color.web(spec.accent);
        Color alt = Color.web(spec.accentAlt);
        // over a light wallpaper the digits have to go dark or they disappear
        // Darker twice is not dark: on a near-white background it lands on mid-grey, which measured 4.04:1 against
        // the plate. The dark ink is a proper step towards black, so the digits clear the floor on every light theme.
        Color text = lightInk ? Color.web(spec.background).interpolate(Color.BLACK, 0.78) : Color.web(spec.text);
        double cx = w / 2;
        double cy = h / 2;
        double radius = Math.min(w, h) * 0.42;

        if (c.glow > 0) g.setEffect(new javafx.scene.effect.Glow(c.glow));

        Shape shape = shape();
        if (shape == Shape.SQUARE) {
            double side = Math.min(w, h) * 0.44;
            g.setStroke(accent.deriveColor(0, 1, 1, 0.75));
            g.setLineWidth(1.6);
            g.strokeRoundRect(cx - side, cy - side, side * 2, side * 2, radius * 0.22, radius * 0.22);
            g.setStroke(alt.deriveColor(0, 1, 1, 0.45));
            g.setLineWidth(0.9);
            g.strokeRoundRect(cx - side * 0.86, cy - side * 0.86, side * 1.72, side * 1.72, radius * 0.18, radius * 0.18);
            // corner marks: what makes a square frame read as a frame rather than a box
            g.setStroke(accent);
            g.setLineWidth(2.2);
            double t = side * 0.22;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    double px = cx + sx * side, py = cy + sy * side;
                    g.strokeLine(px, py, px - sx * t, py);
                    g.strokeLine(px, py, px, py - sy * t);
                }
            }
        } else if (shape == Shape.HEX) {
            for (int i = 0; i < 2; i++) {
                double r = radius * (i == 0 ? 1.0 : 0.9);
                double[] xs = new double[6];
                double[] ys = new double[6];
                for (int k = 0; k < 6; k++) {
                    double a = Math.toRadians(60 * k - 90);
                    xs[k] = cx + Math.cos(a) * r;
                    ys[k] = cy + Math.sin(a) * r;
                }
                g.setStroke(i == 0 ? accent.deriveColor(0, 1, 1, 0.8) : alt.deriveColor(0, 1, 1, 0.45));
                g.setLineWidth(i == 0 ? 1.6 : 0.9);
                g.strokePolygon(xs, ys, 6);
                if (i == 0) {
                    g.setFill(accent);
                    for (int k = 0; k < 6; k++) g.fillOval(xs[k] - 2, ys[k] - 2, 4, 4);
                }
            }
        } else if (shape == Shape.ARC) {
            // a horizon: the day's progress is the arc, the time sits above it
            double r = radius * 1.05;
            double sweep = 360.0 * ((now.getHour() * 3600 + now.getMinute() * 60 + now.getSecond()) / 86400.0);
            g.setStroke(text.deriveColor(0, 1, 1, 0.22));
            g.setLineWidth(2.4);
            g.strokeArc(cx - r, cy - r, r * 2, r * 2, 180, 180, javafx.scene.shape.ArcType.OPEN);
            g.setStroke(accent);
            g.setLineWidth(2.8);
            g.strokeArc(cx - r, cy - r, r * 2, r * 2, 180, Math.min(180, sweep), javafx.scene.shape.ArcType.OPEN);
            g.setStroke(alt.deriveColor(0, 1, 1, 0.5));
            g.setLineWidth(1.0);
            g.strokeLine(cx - r, cy, cx + r, cy);
        }

        for (int i = 0; shape == Shape.RING && i < c.rings; i++) {
            double r = radius * (1 - i * 0.12);
            g.setStroke(i % 2 == 0 ? accent.deriveColor(0, 1, 1, 0.75) : alt.deriveColor(0, 1, 1, 0.45));
            g.setLineWidth(i == 0 ? 1.6 : 0.9);
            if (c.arc && i % 2 == 1) {
                double sweep = 360.0 * ((now.getSecond() + now.getMinute() * 60) / 3600.0);
                g.strokeArc(cx - r, cy - r, r * 2, r * 2, 90 - sweep, sweep, javafx.scene.shape.ArcType.OPEN);
            } else {
                g.strokeOval(cx - r, cy - r, r * 2, r * 2);
            }
        }

        if (c.ticks > 0 && (shape == Shape.RING || shape == Shape.HEX)) {
            for (int i = 0; i < c.ticks; i++) {
                double a = Math.toRadians(i * 360.0 / c.ticks - 90);
                boolean major = c.ticks % 12 == 0 && i % (c.ticks / 12) == 0;
                double outer = radius;
                double inner = radius - (major ? radius * 0.1 : radius * 0.05);
                g.setStroke(major ? accent : text.deriveColor(0, 1, 1, 0.5));
                g.setLineWidth(major ? 2.0 : 0.8);
                g.strokeLine(cx + Math.cos(a) * inner, cy + Math.sin(a) * inner,
                        cx + Math.cos(a) * outer, cy + Math.sin(a) * outer);
            }
        }

        if (c.analogue) {
            double hourA = Math.toRadians((now.getHour() % 12 + now.getMinute() / 60.0) * 30 - 90);
            double minA = Math.toRadians(now.getMinute() * 6 - 90);
            double secA = Math.toRadians(now.getSecond() * 6 - 90);
            g.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
            g.setStroke(text);
            g.setLineWidth(3.4);
            g.strokeLine(cx, cy, cx + Math.cos(hourA) * radius * 0.52, cy + Math.sin(hourA) * radius * 0.52);
            g.setLineWidth(2.2);
            g.strokeLine(cx, cy, cx + Math.cos(minA) * radius * 0.74, cy + Math.sin(minA) * radius * 0.74);
            if (c.seconds) {
                g.setStroke(alt);
                g.setLineWidth(1.0);
                g.strokeLine(cx, cy, cx + Math.cos(secA) * radius * 0.84, cy + Math.sin(secA) * radius * 0.84);
            }
            g.setFill(accent);
            g.fillOval(cx - 3, cy - 3, 6, 6);
        }

        if (c.moon) {
            double mr = radius * 0.1;
            double mx = cx;
            double my = cy + radius * 0.42;
            double phase = moonPhase(date);
            g.setFill(text.deriveColor(0, 1, 1, 0.18));
            g.fillOval(mx - mr, my - mr, mr * 2, mr * 2);
            g.setFill(text.deriveColor(0, 1, 1, 0.85));
            g.fillArc(mx - mr, my - mr, mr * 2, mr * 2, 90, -180 * phase, javafx.scene.shape.ArcType.ROUND);
        }

        if (shape == Shape.COLUMNS) {
            String hours = String.format(java.util.Locale.ROOT, "%02d", now.getHour());
            String minutes = String.format(java.util.Locale.ROOT, "%02d", now.getMinute());
            String seconds = String.format(java.util.Locale.ROOT, "%02d", now.getSecond());
            boolean stacked = spec.clock == DesktopThemeSpec.ClockStyle.TYPO_DELICATE
                    || spec.clock == DesktopThemeSpec.ClockStyle.TYPO_PRECISE;
            boolean timeline = spec.clock == DesktopThemeSpec.ClockStyle.TIMELINE_DUAL;
            if (stacked) {
                // hours over minutes, hard left, with a rule that carries the seconds
                double size = Math.min(w, h) * 0.34;
                g.setFont(Font.font(fontFamily(spec.displayFont), FontWeight.NORMAL, size));
                g.setTextAlign(TextAlignment.LEFT);
                g.setFill(text);
                g.fillText(hours, cx - w * 0.34, cy - size * 0.10);
                g.fillText(minutes, cx - w * 0.34, cy + size * 0.92);
                g.setStroke(accent);
                g.setLineWidth(2.0);
                g.strokeLine(cx - w * 0.34, cy + size * 1.10, cx + w * 0.10, cy + size * 1.10);
                g.setFont(Font.font(fontFamily(spec.bodyFont), FontWeight.NORMAL, Math.max(9, size * 0.20)));
                g.setFill(accent);
                g.fillText(seconds, cx + w * 0.14, cy + size * 1.06);
            } else {
                double size = Math.min(w, h) * (timeline ? 0.26 : 0.28);
                g.setFont(Font.font(fontFamily(spec.displayFont), FontWeight.NORMAL, size));
                g.setTextAlign(TextAlignment.CENTER);
                g.setFill(text);
                g.fillText(hours, cx - w * 0.22, cy + size * 0.34);
                g.fillText(minutes, cx + w * 0.22, cy + size * 0.34);
                g.setFill(accent);
                double dot = Math.max(2.4, size * 0.07);
                g.fillOval(cx - dot / 2, cy - size * 0.30, dot, dot);
                g.fillOval(cx - dot / 2, cy - size * 0.02, dot, dot);
                // The seconds are not printed here. In this arrangement the hours and the minutes are two separate
                // numbers with dots between them, and a third number dropped underneath has nothing saying what it
                // counts: on theme 146 a bare "54" floated under the clock and read as a stray figure. The stacked
                // arrangement keeps its seconds because a rule carries them; this one does not print them at all.
                if (timeline) {
                    // the day so far, as a bar across the face
                    double frac = (now.getHour() * 3600 + now.getMinute() * 60 + now.getSecond()) / 86400.0;
                    double y = cy + size * 0.72;
                    g.setStroke(alt.deriveColor(0, 1, 1, 0.35));
                    g.setLineWidth(3.0);
                    g.strokeLine(cx - w * 0.36, y, cx + w * 0.36, y);
                    g.setStroke(accent);
                    g.strokeLine(cx - w * 0.36, y, cx - w * 0.36 + w * 0.72 * frac, y);
                } else {
                    g.setStroke(alt.deriveColor(0, 1, 1, 0.5));
                    g.setLineWidth(1.0);
                    g.strokeLine(cx - w * 0.34, cy + size * 0.62, cx + w * 0.34, cy + size * 0.62);
                }
            }
        } else if (c.digital) {
            String time = now.format(formatter());
            double size = c.hybrid ? Math.min(w, h) * 0.13 : Math.min(w, h) * 0.26;
            Font f = Font.font(fontFamily(spec.displayFont), c.pixel ? FontWeight.BOLD : FontWeight.NORMAL, size);
            // the digits are drawn on a canvas, so nothing clips them for us: shrink the face until the longest
            // line fits the disc instead of letting a seconds format run off the edge
            String longest = "";
            for (String part : time.split("\n")) if (part.length() > longest.length()) longest = part;
            javafx.scene.text.Text probe = new javafx.scene.text.Text(longest);
            probe.setFont(f);
            double wanted = w * (c.hybrid ? 0.42 : (c.rings > 0 ? 0.62 : 0.80));
            double measured = probe.getLayoutBounds().getWidth();
            if (measured > wanted && measured > 0) {
                size = size * wanted / measured;
                f = Font.font(fontFamily(spec.displayFont), c.pixel ? FontWeight.BOLD : FontWeight.NORMAL, size);
            }
            g.setFont(f);
            g.setTextAlign(TextAlignment.CENTER);
            // The face carries a moving hand and a printed time in the same space. On theme 260 the minute hand ran
            // straight down the middle of the "6" in "06:42", and both being the same white the two shapes merged
            // into one unreadable mark. The reading is printed on the face, so it is printed over the face's own
            // ground: a halo in the theme's ground colour, wider than a hand, and the hand passes behind the digits.
            // It only shows where something is under the reading - over bare wallpaper it is the wallpaper's colour.
            if (c.analogue) {
                g.setStroke(Color.web(spec.background));
                g.setLineWidth(Math.max(3.0, size * 0.12));
                g.setLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
                g.setLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
            }
            g.setFill(text);
            double ty = c.hybrid ? cy + radius * 0.55 : cy + size * 0.34;
            for (String lineText : time.split("\n")) {
                if (c.analogue) g.strokeText(lineText, cx, ty);
                g.fillText(lineText, cx, ty);
                ty += size * 1.05;
            }
        }

        if (c.dateUnder && !dateSuppressed) {
            g.setFont(Font.font(fontFamily(spec.bodyFont), FontWeight.NORMAL, Math.max(10, Math.min(w, h) * 0.055)));
            g.setTextAlign(TextAlignment.CENTER);
            String dateText = date.format(dateFormat());
            double dateY = h - Math.max(6, h * 0.04);
            if (shape == Shape.SQUARE) dateY -= Math.min(w, h) * 0.10;
            // the date used to carry a blurred dark halo; canvas effects are not rendered on this path, so the halo
            // only drew a second copy of the same glyphs underneath and greyed them. The date is drawn once, at full
            // ink, and the ink itself is chosen from the wallpaper behind the clock.
            g.setFill(text);
            g.fillText(dateText, cx, dateY);
        }
        g.setEffect(null);
    }

    static String fontFamily(String role) {
        return switch (role == null ? "sans" : role) {
            case "serif" -> "Serif";
            case "mono" -> "Monospaced";
            default -> "SansSerif";
        };
    }

    /** 0 = new moon, 1 = full moon, from the mean synodic month. A real date, not a decorative constant. */
    static double moonPhase(LocalDate date) {
        double days = date.toEpochDay() - LocalDate.of(2000, 1, 6).toEpochDay();
        double cycle = 29.530588853;
        double phase = (days % cycle) / cycle;
        return Math.abs(1 - 2 * Math.abs(phase - 0.5));
    }
}
