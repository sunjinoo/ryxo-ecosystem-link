package com.dsx.tools;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.core.Settings;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Measures the contrast of every piece of text in the build against the pixels it is actually drawn on.
 *
 * <p>Not against the palette token: a label's declared ink says nothing about the tint, scrim or gradient under it, and
 * a button's fill is not the surface its label sits on. This renders each page in each skin and appearance mode and
 * reads the pixels inside each text node's own box. The ground is the box's median luminance, the ink is the median of
 * the extreme luminance cluster on whichever side of the ground is further away, and the ratio is WCAG's. That is the
 * same arithmetic as tools/theme-legibility.py, which is the desktop-side measurement, so a number here and a number
 * there mean the same thing.
 *
 * <p>Floor: 4.5:1 for normal text, 3:1 for large text (>= 18.66 px, or >= 14 px bold), which is WCAG AA. A node drawn
 * at a scale other than 1 is a preview of a surface, not the surface, and is reported separately rather than counted.
 *
 * <p>Needs a display; the suite runs it under a virtual one.
 */
public final class TextContrastTest {

    private static final double W = 1280, H = 860;

    private static final List<String> below = new ArrayList<>();
    private static final List<String> scaled = new ArrayList<>();
    private static final List<String> perSkin = new ArrayList<>();
    private static int measured = 0;
    private static int noGlyphs = 0;
    private static int disabled = 0;
    /** Below this many measured nodes a skin's sweep did not really run: a killed run and a clean skin must not look
     * the same, and an empty log has already been mistaken for a clean sweep once. */
    private static final int MIN_NODES_PER_SKIN = 1200;
    private static final List<String> incomplete = new ArrayList<>();
    private static String onlySkin;
    private static boolean asJson;

    public static void main(String[] args) throws Exception {
        String only = null;
        boolean json = false;
        for (int i = 0; i < args.length; i++) {
            if ("--skin".equals(args[i]) && i + 1 < args.length) only = args[++i];
            if ("--json".equals(args[i])) json = true;
        }
        onlySkin = only;
        asJson = json;
        Path tmp = Files.createTempDirectory("text-contrast");
        CountDownLatch done = new CountDownLatch(1);
        Platform.startup(() -> {
            try {
                AppContext ctx = new AppContext(new Settings(tmp.resolve("settings.json")));
                Stage stage = new Stage();
                Shell shell = new Shell(ctx, stage);
                Scene scene = new Scene(shell, W, H);
                java.net.URL css = TextContrastTest.class.getResource("/app.css");
                if (css != null) {
                    ctx.themeEngine.setAppCss(css.toExternalForm());
                    scene.getStylesheets().add(css.toExternalForm());
                }
                ctx.themeEngine.register(scene);
                // Without the skin engine registered the scene never receives a skin stylesheet, every -dsx- variable
                // stays unresolved, and the snapshot is a white window: a reading of nothing dressed as a pass.
                ctx.appSkins.register(scene);
                stage.setScene(scene);
                stage.show();
                // The first snapshot of a scene that has never been pulsed comes back blank, so every reading would
                // be a white box on a white box. The sweep runs after the window has drawn once.
                Platform.runLater(() -> { sweep(ctx, shell, scene); done.countDown(); });
            } catch (Throwable t) {
                t.printStackTrace();
                done.countDown();
            }
        });
        done.await(900, TimeUnit.SECONDS);
        Platform.exit();
        System.exit(below.isEmpty() && incomplete.isEmpty() ? 0 : 1);
    }

    private static void sweep(AppContext ctx, Shell shell, Scene scene) {
                int skins = 0;
                for (AppSkin s : AppSkins.all()) {
                    if (onlySkin != null && !onlySkin.equals(s.id)) continue;
                    skins++;
                    for (boolean dark : new boolean[]{true, false}) {
                        if (!dark && !s.hasVariant()) continue;
                        String where = s.id + (dark ? " dark" : " light");
                        if (!ctx.appSkins.apply(s, dark)) { below.add(where + ": the skin could not be applied"); continue; }
                        double worst = 99;
                        String worstAt = "";
                        int nodesBefore = measured, rowsBefore = below.size();
                        for (String id : shell.pageIds()) {
                            try {
                                shell.show(id);
                                shell.applyCss();
                                shell.layout();
                                // A page fades in from opacity 0 over 180 ms, so a snapshot taken at once is a picture of
                                // the chrome with the page missing: every reading would be the background against
                                // itself. The nested loop lets the animation finish before the pixels are read.
                                settle(220);
                                shell.applyCss();
                                shell.layout();
                                WritableImage img = scene.snapshot(null);
                                PixelReader px = img.getPixelReader();
                                for (Node n : all(shell)) {
                                    String text = textOf(n);
                                    if (text == null) continue;
                                    if (scaled(n)) { scaled.add(where + " " + id + ": \"" + cut(text) + "\""); continue; }
                                    double floor = floor(n);
                                    Result r = measure(px, n, img);
                                    if (r == null) continue;
                                    measured++;
                                    if (r.ratio < worst) { worst = r.ratio; worstAt = id + ": \"" + cut(text) + "\" " + r.ink + " on " + r.ground; }
                                    if (r.ratio + 0.005 < floor) {
                                        // The node and its parent are printed with the row: when a reading says light ink on
                                        // a light ground, which node it was and what it sits in is the next question.
                                        below.add(String.format(Locale.ROOT, "%s %s: \"%s\" %.2f:1 (floor %.1f) ink %s on ground %s%s [%s in %s]",
                                                where, id, cut(text), r.ratio, floor, r.ink, r.ground,
                                                r.fontPx >= 18 ? " large" : "",
                                                n.getClass().getSimpleName(),
                                                n.getParent() == null ? "-" : n.getParent().getClass().getSimpleName()));
                                    }
                                }
                            } catch (Throwable t) {
                                below.add(where + " " + id + ": the page could not be shown: " + t);
                            }
                        }
                        int skinNodes = measured - nodesBefore, skinRows = below.size() - rowsBefore;
                        if (skinNodes < MIN_NODES_PER_SKIN) {
                            incomplete.add(String.format(Locale.ROOT, "%s: only %d text nodes measured, below the %d a "
                                    + "real sweep of this skin produces - INCOMPLETE, not clean", where, skinNodes, MIN_NODES_PER_SKIN));
                        }
                        perSkin.add(String.format(Locale.ROOT, "%s	nodes=%d	rows=%d	worst=%.2f	%s",
                                where, skinNodes, skinRows, worst, worstAt));
                    }
                }
                // A sweep that measured nothing is not a clean sweep: it is a hole, and it says so.
                if (skins == 0) incomplete.add("no skin matched the filter, so nothing was measured");
                if (measured == 0) incomplete.add("no text node was measured, so nothing was checked");
                System.out.println("skins measured: " + skins + ", text nodes measured: " + measured
                        + ", boxes with no glyph pixels (not counted): " + noGlyphs
                        + ", disabled text (not counted): " + disabled);
                for (String line : perSkin) System.out.println("SKIN " + line);
                for (String line : incomplete) System.out.println("INCOMPLETE " + line);
                for (String line : below) System.out.println("BELOW " + line);
                if (!scaled.isEmpty()) {
                    System.out.println("SCALED (not counted): " + scaled.size() + " node(s), e.g. " + scaled.get(0));
                }
                if (asJson) {
                    System.out.println("{\"measured\":" + measured + ",\"below\":" + below.size() + "}");
                }
                if (!incomplete.isEmpty()) {
                    // Never both: a run that did not measure a skin is not a pass, whatever the rows it did measure say.
                    System.out.println("INCOMPLETE - " + incomplete.size() + " skin(s) were not measured, so this sweep "
                            + "is not a pass; " + below.size() + " rows below the floor of " + measured + " measured");
                } else {
                    System.out.println(below.isEmpty() ? "ALL PASS of " + measured + " measured"
                            : below.size() + " BELOW FLOOR of " + measured + " measured");
                }
    }

    /** Waits on the FX thread while pulses keep running, so an animation that is mid-flight can finish. */
    private static void settle(double ms) {
        Object key = new Object();
        javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(javafx.util.Duration.millis(ms));
        p.setOnFinished(e -> Platform.exitNestedEventLoop(key, null));
        p.play();
        Platform.enterNestedEventLoop(key);
    }

    private static final class Result {
        double ratio; String ink; String ground; double fontPx;
    }

    /** The floor for this node: 4.5:1 for normal text, 3:1 for large text, as WCAG AA defines them. */
    private static double floor(Node n) {
        Font f = n instanceof Labeled l ? l.getFont() : n instanceof Text t ? t.getFont() : null;
        if (f == null) return 4.5;
        double size = f.getSize();
        boolean bold = f.getStyle().toLowerCase(Locale.ROOT).contains("bold");
        boolean large = size >= 18.66 || (bold && size >= 14);
        return large ? 3.0 : 4.5;
    }

    /** Reads the ink and the ground out of the node's own pixels. Null when the box holds too little to measure. */
    private static Result measure(PixelReader px, Node n, WritableImage img) {
        Bounds b = glyphBox(n);
        int x0 = (int) Math.max(0, Math.floor(b.getMinX()));
        int y0 = (int) Math.max(0, Math.floor(b.getMinY()));
        int x1 = (int) Math.min(img.getWidth(), Math.ceil(b.getMaxX()));
        int y1 = (int) Math.min(img.getHeight(), Math.ceil(b.getMaxY()));
        int w = x1 - x0, h = y1 - y0;
        if (w < 3 || h < 3) return null;
        int step = Math.max(1, Math.min(w, h) / 48);
        List<Double> lum = new ArrayList<>();
        for (int y = y0; y < y1; y += step) {
            for (int x = x0; x < x1; x += step) {
                int argb = px.getArgb(x, y);
                lum.add(luminance((argb >> 16) & 0xff, (argb >> 8) & 0xff, argb & 0xff));
            }
        }
        if (lum.size() < 40) return null;
        java.util.Collections.sort(lum);
        double ground = lum.get(lum.size() / 2);
        int k = Math.min(lum.size(), Math.max(12, (int) Math.round(0.005 * lum.size())));
        double darkInk = lum.get(k / 2);
        double brightInk = lum.get(lum.size() - 1 - k / 2);
        double bright = contrast(brightInk, ground), dark = contrast(darkInk, ground);
        // A box whose ink cluster is its own ground holds no glyph pixels: the words are drawn somewhere else, or
        // clipped away, or not painted at all. Reading that as 1:1 would be a failure invented by the measurement, so
        // it is counted separately and never reported as a value.
        if (Math.abs(brightInk - ground) < 0.01 && Math.abs(darkInk - ground) < 0.01) { noGlyphs++; return null; }
        Result r = new Result();
        r.ratio = Math.max(bright, dark);
        r.ink = bright >= dark ? hex(brightInk) : hex(darkInk);
        r.ground = hex(ground);
        Font f = n instanceof Labeled l ? l.getFont() : n instanceof Text t ? t.getFont() : null;
        r.fontPx = f == null ? 0 : f.getSize();
        return r;
    }

    /**
     * The box the glyphs are in, not the box the control occupies.
     *
     * <p>A Label in a VBox fills the column, so its own bounds can run past the panel it is drawn on and into whatever
     * is beside it: the median of that box is the neighbour's colour and the reading is a light-on-light 1.1:1 that
     * describes the layout, not the theme. A Labeled draws its words in a LabeledText child, and that child's bounds are
     * the words. When there is one, that is what gets measured, clipped to the control so a scrolled or clipped label
     * cannot report a region it is not drawn in.
     */
    private static Bounds glyphBox(Node n) {
        Bounds own = n.localToScene(n.getBoundsInLocal());
        if (!(n instanceof Labeled) || !(n instanceof Parent p)) return own;
        for (Node c : p.getChildrenUnmodifiable()) {
            if (c instanceof Text t && t.getText() != null && !t.getText().isBlank() && t.isVisible()) {
                Bounds tb = t.localToScene(t.getBoundsInLocal());
                if (tb.getWidth() < 1 || tb.getHeight() < 1) continue;
                double x0 = Math.max(own.getMinX(), tb.getMinX()), y0 = Math.max(own.getMinY(), tb.getMinY());
                double x1 = Math.min(own.getMaxX(), tb.getMaxX()), y1 = Math.min(own.getMaxY(), tb.getMaxY());
                if (x1 - x0 >= 2 && y1 - y0 >= 2) return new javafx.geometry.BoundingBox(x0, y0, x1 - x0, y1 - y0);
            }
        }
        return own;
    }

    private static double channel(int c) {
        double v = c / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static double luminance(int r, int g, int b) {
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b);
    }

    private static double contrast(double a, double b) {
        double hi = Math.max(a, b), lo = Math.min(a, b);
        return (hi + 0.05) / (lo + 0.05);
    }

    /** A luminance back to an 8-bit grey, which is all a measured pixel's ink can honestly be reported as. */
    private static String hex(double lum) {
        int v = (int) Math.round(255 * (lum <= 0.0031308 ? lum * 12.92 : 1.055 * Math.pow(lum, 1 / 2.4) - 0.055));
        v = Math.max(0, Math.min(255, v));
        return String.format(Locale.ROOT, "#%02x%02x%02x", v, v, v);
    }

    private static String cut(String s) {
        s = s.replace('\n', ' ').trim();
        return s.length() > 44 ? s.substring(0, 41) + "..." : s;
    }

    /** The node's own visible text, or null when it draws none. */
    private static String textOf(Node n) {
        if (!n.isVisible() || n.getOpacity() < 0.2) return null;
        // WCAG 1.4.3 exempts inactive components, and a greyed-out control is greyed out on purpose. Counted, named,
        // and kept out of the floor check rather than reported as a defect the theme cannot have.
        for (Node c = n; c != null; c = c.getParent()) if (c.isDisabled()) { disabled++; return null; }
        if (n instanceof Labeled l) {
            String t = l.getText();
            return t == null || t.isBlank() ? null : t;
        }
        if (n instanceof Text t) {
            // A Labeled draws its words in a Text child of its own; measuring both counts one label twice.
            if (t.getParent() instanceof Labeled) return null;
            String s = t.getText();
            return s == null || s.isBlank() ? null : s;
        }
        return null;
    }

    private static boolean scaled(Node n) {
        for (Node c = n; c != null; c = c.getParent()) {
            if (Math.abs(c.getScaleX() - 1) > 0.001 || Math.abs(c.getScaleY() - 1) > 0.001) return true;
        }
        return false;
    }

    private static List<Node> all(Node root) {
        List<Node> out = new ArrayList<>();
        walk(root, out);
        return out;
    }

    private static void walk(Node n, List<Node> out) {
        out.add(n);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) walk(c, out);
    }
}
