package com.dsx.icons;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * One icon design, rendered at any size with Java2D so the same picture becomes every size in the ICO.
 *
 * <p>Deliberately small: a shape, a two-colour background, an optional ring, and a glyph. That is enough to
 * make a real application icon, and everything here is drawn, never sampled from an image.
 */
public final class IconDesign {

    public enum Body { SQUIRCLE, CIRCLE, SQUARE }

    public Body shape = Body.SQUIRCLE;
    /** Corner radius as a fraction of the size, used by SQUIRCLE. */
    public double corner = 0.22;
    public String topColor = "#4C6FFF";
    public String bottomColor = "#8B3DFF";
    public boolean ring = true;
    public String ringColor = "#FFFFFF";
    public double ringWidth = 0.045;
    public String glyph = "R";
    public String glyphColor = "#FFFFFF";
    public boolean shadow = true;

    public static IconDesign of(String top, String bottom, String glyph) {
        IconDesign d = new IconDesign();
        d.topColor = top;
        d.bottomColor = bottom;
        d.glyph = glyph == null ? "" : glyph;
        return d;
    }

    /** The silhouette of the icon, inset so the shadow has room. */
    private Shape silhouette(double size, double inset) {
        double s = size - inset * 2;
        double x = inset;
        double y = inset;
        switch (shape) {
            case CIRCLE:
                return new Ellipse2D.Double(x, y, s, s);
            case SQUARE:
                return new RoundRectangle2D.Double(x, y, s, s, s * 0.06, s * 0.06);
            case SQUIRCLE:
            default:
                double r = s * Math.max(0.02, Math.min(0.5, corner));
                return new RoundRectangle2D.Double(x, y, s, s, r * 2, r * 2);
        }
    }

    /** Renders this design at exactly {@code size} x {@code size} pixels. */
    public BufferedImage render(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        double inset = shadow ? size * 0.035 : 0;

        if (shadow) {
            // a soft shadow drawn as concentric translucent silhouettes, so it scales to any size
            for (int i = 6; i >= 1; i--) {
                double grow = size * 0.012 * i;
                Shape s = silhouette(size, Math.max(0, inset - grow));
                g.setColor(new Color(0, 0, 0, Math.max(4, 14 - i * 2)));
                g.fill(s);
            }
        }

        Shape body = silhouette(size, inset);
        g.setPaint(new GradientPaint(0, (float) inset, Color.decode(topColor),
                0, (float) (size - inset), Color.decode(bottomColor)));
        g.fill(body);

        if (ring) {
            g.setColor(withAlpha(Color.decode(ringColor), 0.55));
            g.setStroke(new BasicStroke((float) Math.max(1.0, size * ringWidth)));
            double pad = size * ringWidth * 1.6;
            Shape inner = insetShape(body, pad);
            g.draw(inner);
        }

        String text = glyph == null ? "" : glyph.trim();
        if (!text.isEmpty()) {
            g.setColor(Color.decode(glyphColor));
            float target = (float) (size * (text.length() > 1 ? 0.34 : 0.52));
            Font f = pickFont(text, target, size);
            g.setFont(f);
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth(text);
            int ascent = fm.getAscent();
            int descent = fm.getDescent();
            float x = (float) ((size - w) / 2.0);
            float y = (float) ((size + ascent - descent) / 2.0);
            g.drawString(text, x, y);
        }

        g.dispose();
        return img;
    }

    private static Shape insetShape(Shape body, double pad) {
        if (body instanceof RoundRectangle2D) {
            RoundRectangle2D r = (RoundRectangle2D) body;
            return new RoundRectangle2D.Double(r.getX() + pad, r.getY() + pad,
                    r.getWidth() - pad * 2, r.getHeight() - pad * 2, r.getArcWidth(), r.getArcHeight());
        }
        if (body instanceof Ellipse2D) {
            Ellipse2D e = (Ellipse2D) body;
            return new Ellipse2D.Double(e.getX() + pad, e.getY() + pad,
                    e.getWidth() - pad * 2, e.getHeight() - pad * 2);
        }
        return body;
    }

    /** Picks the largest font that still fits the glyph inside the icon, so one design works at 16 px and 256 px. */
    private static Font pickFont(String text, float target, int size) {
        String family = "SansSerif";
        int style = Font.BOLD;
        float best = 6f;
        for (float cand = target; cand >= 6f; cand -= Math.max(0.5f, size * 0.01f)) {
            Font f = new Font(family, style, Math.max(6, Math.round(cand)));
            java.awt.image.BufferedImage probe = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D pg = probe.createGraphics();
            pg.setFont(f);
            FontMetrics fm = pg.getFontMetrics();
            int w = fm.stringWidth(text);
            int h = fm.getAscent() + fm.getDescent();
            pg.dispose();
            if (w <= size * 0.62 && h <= size * 0.66) {
                best = f.getSize2D();
                break;
            }
        }
        return new Font(family, style, Math.max(6, Math.round(best)));
    }

    private static Color withAlpha(Color c, double a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(Math.max(0, Math.min(1, a)) * 255));
    }
}
