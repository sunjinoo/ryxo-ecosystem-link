package com.dsx.appskin;

/**
 * An application skin: the identity of RYXO's own interface.
 *
 * Deliberately not a desktop theme. A skin owns the window: colours, surfaces, panels, navigation,
 * typography, corner radius, effects and density. It never touches wallpapers, desktop widgets or the
 * desktop theme setting, and a desktop theme never touches it.
 */
public final class AppSkin {

    public final String id;
    public final String name;
    public final String nameAr;
    /** One line a reader can use to tell this skin from the next one without seeing it. */
    public final String description;
    public final boolean dark;

    public final String bg, bgAlt, surface, surfaceAlt, border, text, textDim, accent, accent2;
    public final String fontFamily, headingFont;
    public final double fontSize, titleSize, radius, glow, pad;
    /** Extra rules this skin needs beyond the shared variables, such as a hairline border or a flat panel. */
    public final String extraCss;

    public AppSkin(String id, String name, String nameAr, String description, boolean dark,
                   String bg, String bgAlt, String surface, String surfaceAlt, String border,
                   String text, String textDim, String accent, String accent2,
                   String fontFamily, String headingFont,
                   double fontSize, double titleSize, double radius, double glow, double pad,
                   String extraCss) {
        this.id = id;
        this.name = name;
        this.nameAr = nameAr;
        this.description = description;
        this.dark = dark;
        this.bg = bg; this.bgAlt = bgAlt; this.surface = surface; this.surfaceAlt = surfaceAlt;
        this.border = border; this.text = text; this.textDim = textDim;
        this.accent = accent; this.accent2 = accent2;
        this.fontFamily = fontFamily; this.headingFont = headingFont;
        this.fontSize = fontSize; this.titleSize = titleSize; this.radius = radius;
        this.glow = glow; this.pad = pad;
        this.extraCss = extraCss == null ? "" : extraCss;
    }

    /** The stylesheet for this skin. It is attached after the desktop theme, so it decides the interface. */
    public String toCss() {
        StringBuilder b = new StringBuilder();
        b.append("/* application skin: ").append(id).append(" */\n");
        b.append(".root {\n");
        b.append("  -dsx-bg: ").append(bg).append(";\n");
        b.append("  -dsx-bg-alt: ").append(bgAlt).append(";\n");
        b.append("  -dsx-surface: ").append(surface).append(";\n");
        b.append("  -dsx-surface-alt: ").append(surfaceAlt).append(";\n");
        b.append("  -dsx-border: ").append(border).append(";\n");
        b.append("  -dsx-border-soft: ").append(soft(border)).append(";\n");
        b.append("  -dsx-glass: ").append(alpha(surface, dark ? 0.55 : 0.72)).append(";\n");
        b.append("  -dsx-glass-strong: ").append(alpha(surfaceAlt, dark ? 0.78 : 0.9)).append(";\n");
        b.append("  -dsx-text: ").append(text).append(";\n");
        b.append("  -dsx-text-dim: ").append(textDim).append(";\n");
        b.append("  -dsx-accent: ").append(accent).append(";\n");
        b.append("  -dsx-accent-2: ").append(accent2).append(";\n");
        b.append("  -dsx-accent-soft: ").append(alpha(accent, 0.45)).append(";\n");
        b.append("  -dsx-accent-glow: ").append(alpha(accent, glow)).append(";\n");
        b.append("  -fx-font-family: \"").append(fontFamily).append("\";\n");
        b.append("  -fx-font-size: ").append(num(fontSize)).append("px;\n");
        b.append("  -fx-background-color: ").append(bg).append(";\n");
        b.append("  -fx-text-fill: ").append(text).append(";\n");
        b.append("}\n");
        // the page surface is the application's own background; scroll panes stay transparent so no page
        // carries a background of its own and the desktop theme has nothing here to reach
        b.append(".page-surface { -fx-background-color: ").append(bgAlt).append("; }\n");
        b.append(".scroll-pane, .scroll-pane > .viewport { -fx-background-color: transparent; -fx-background: transparent; }\n");
        b.append(".label { -fx-text-fill: ").append(text).append("; }\n");
        // the hero panel is drawn by the theme as a gradient; the skin owns it inside the window so a dark
        // desktop theme cannot leave dark text on a dark panel in a light skin
        b.append(".hero, .hero-glow { -fx-background-color: ").append(alpha(surfaceAlt, dark ? 0.9 : 1.0))
                .append("; -fx-background-radius: ").append(num(radius + 2)).append("px; }\n");
        b.append(".hero .label, .hero .metric-value { -fx-text-fill: ").append(text).append("; }\n");
        b.append(".nav-rail { -fx-background-color: ").append(surface).append("; -fx-border-color: ").append(soft(border)).append("; }\n");
        b.append(".topbar { -fx-background-color: ").append(alpha(surfaceAlt, dark ? 0.85 : 0.95)).append("; }\n");
        b.append(".nav-btn { -fx-background-radius: ").append(num(radius)).append("px; -fx-border-radius: ")
                .append(num(radius)).append("px; }\n");
        b.append(".nav-btn:selected { -fx-background-color: ").append(alpha(accent, 0.18))
                .append("; -fx-border-color: ").append(accent).append("; }\n");
        b.append(".dsx-card, .card { -fx-background-color: ").append(surface)
                .append("; -fx-background-radius: ").append(num(radius + 2)).append("px; -fx-border-radius: ")
                .append(num(radius + 2)).append("px; -fx-border-color: ").append(soft(border))
                .append("; -fx-padding: ").append(num(pad)).append("px; }\n");
        b.append(".section-title { -fx-font-family: \"").append(headingFont).append("\"; -fx-font-size: ")
                .append(num(titleSize)).append("px; -fx-text-fill: ").append(text).append("; }\n");
        b.append(".section-sub, .metric-note { -fx-text-fill: ").append(textDim).append("; }\n");
        b.append(".metric-value { -fx-font-family: \"").append(headingFont).append("\"; -fx-font-size: ")
                .append(num(fontSize * 2.3)).append("px; -fx-text-fill: ").append(accent).append("; }\n");
        b.append(".ghost-button { -fx-border-color: ").append(border).append("; -fx-text-fill: ")
                .append(text).append("; -fx-background-radius: ").append(num(radius)).append("px; }\n");
        b.append(".ghost-button:hover { -fx-background-color: ").append(alpha(accent, 0.14))
                .append("; -fx-border-color: ").append(accent).append("; }\n");
        b.append(".dsx-accent-bar { -fx-background-color: linear-gradient(to right, ").append(accent)
                .append(", ").append(accent2).append("); }\n");
        b.append(".eyebrow { -fx-text-fill: ").append(accent).append("; }\n");
        b.append(".chip { -fx-background-color: ").append(surfaceAlt).append("; -fx-text-fill: ")
                .append(textDim).append("; -fx-background-radius: ").append(num(radius)).append("px; }\n");
        b.append(extraCss);
        return b.toString();
    }

    private static String num(double v) { return String.valueOf(Math.round(v * 100.0) / 100.0); }

    private static String alpha(String hex, double a) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (h.length() != 6) return hex;
        int r = Integer.parseInt(h.substring(0, 2), 16);
        int g = Integer.parseInt(h.substring(2, 4), 16);
        int b = Integer.parseInt(h.substring(4, 6), 16);
        return "rgba(" + r + "," + g + "," + b + "," + (Math.round(a * 100.0) / 100.0) + ")";
    }

    private static String soft(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (h.length() != 6) return hex;
        int r = Integer.parseInt(h.substring(0, 2), 16);
        int g = Integer.parseInt(h.substring(2, 4), 16);
        int b = Integer.parseInt(h.substring(4, 6), 16);
        return "rgba(" + r + "," + g + "," + b + ",0.55)";
    }
}
