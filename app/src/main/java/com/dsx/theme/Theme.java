package com.dsx.theme;

import com.dsx.core.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A complete application skin, not a palette. Beyond colours it carries the surface treatment, corner geometry,
 * border weight, shadow depth, type family and scale, card padding (density) and the background treatment.
 * Two skins with the same colours but different shape values must read as two different products.
 */
public final class Theme {
    public String id = "custom";
    public String name = "Custom";
    public String description = "";
    public boolean dark = true;

    public String bg = "#0b0c10";
    public String bgAlt = "#101218";
    public String surface = "#14161e";
    public String surfaceAlt = "#1b1e28";
    public String border = "#2a2f3d";
    public String text = "#eef1f7";
    public String textDim = "#9aa3b5";
    public String accent = "#2f81f7";
    public String accent2 = "#00e5ff";
    public String success = "#2ecc71";
    public String warn = "#f5a623";
    public String danger = "#ff4d5e";

    public String fontFamily = "Segoe UI";
    public String headingFont = "";     // empty means "same as fontFamily"
    public double fontSize = 13;
    public double titleSize = 30;
    public double radius = 14;
    public double glow = 0.55;
    public double gradientAngle = 135;
    public boolean animated = true;

    // ---- shape and density: what makes two skins different products
    public String cardStyle = "glass";   // glass | flat | outline | solid | neon
    public String bgStyle = "gradient";  // gradient | solid | radial | mesh
    public double borderWidth = 1;
    public double pad = 16;              // card inner padding, in px
    public double chipRadius = 999;      // pill by default; low values square the chips and badges
    public double shadowBlur = 26;
    public double accentBarHeight = 3;
    public boolean uppercaseTitles = true;

    // what this skin changes: "comprehensive" (everything), "component" (one part, named in target),
    // or "composite" (a saved arrangement that takes one part from one entry and another part from another)
    public String scope = "comprehensive";
    public String target = "everything";

    /** For a composite: the full theme it stands on. Its own colour and shape fields hold a copy of that theme. */
    public String baseId = "stealth-black";

    /** The cursor pack this theme asks for, by folder name under assets/cursors, or empty for the standard cursors. */
    public String cursorPack = "";

    /** The sound pack this theme asks for, by folder name under assets/sounds, or empty for silence. */
    public String soundPack = "";

    /** Where this entry sits in the library's two axes, so its preview composition can differ from its neighbours. */
    public int paletteIndex = -1;
    public int shapeIndex = -1;

    /** For a composite: the part each entry was taken from, part id -> library entry id. */
    public java.util.Map<String, String> parts = new LinkedHashMap<>();


    /**
     * CSS for a component skin: only the element it names changes, and only the properties that element owns.
     * Everything else keeps the base skin, which is what "component" means. Returns null when this application
     * has no surface for that target, so the caller can say so instead of restyling the whole app by accident.
     */
    public String scopedCss(String selector) {
        if (selector == null || selector.isBlank()) return null;
        StringBuilder b = new StringBuilder();
        b.append("/* component skin ").append(id).append(" -> ").append(target).append(" (").append(selector).append(") */\n");
        b.append(selector).append(" {\n");
        b.append("  -fx-background-color: ").append(bgStyle.equals("solid") ? surface : rgba(surface, dark ? 0.86 : 0.94)).append(";\n");
        b.append("  -fx-border-color: ").append(border).append(";\n");
        b.append("  -fx-border-width: ").append(fmt(borderWidth)).append("px;\n");
        b.append("  -fx-background-radius: ").append(fmt(radius)).append("px;\n");
        b.append("  -fx-border-radius: ").append(fmt(radius)).append("px;\n");
        b.append("}\n");
        b.append(selector).append(" .label { -fx-text-fill: ").append(text).append("; }\n");
        b.append(selector).append(" .card-title { -fx-text-fill: ").append(text).append("; }\n");
        b.append(selector).append(" .card-subtitle, ").append(selector).append(" .metric-note { -fx-text-fill: ").append(textDim).append("; }\n");
        b.append(selector).append(" .chip { -fx-background-color: ").append(rgba(accent, 0.22)).append("; -fx-text-fill: ").append(accent2).append("; -fx-background-radius: ").append(fmt(chipRadius)).append("px; }\n");
        b.append(selector).append(" .nav-btn:selected { -fx-background-color: ").append(rgba(accent, 0.26)).append("; -fx-text-fill: ").append(text).append("; }\n");
        b.append(selector).append(" .nav-btn:hover { -fx-background-color: ").append(rgba(surfaceAlt, 0.9)).append("; }\n");
        b.append(selector).append(" .nav-icon { -fx-text-fill: ").append(accent).append("; }\n");
        b.append(selector).append(" .nav-section { -fx-text-fill: ").append(textDim).append("; }\n");
        return b.toString();
    }

    /** The element in this application that a component skin's target maps to, or null when there is none. */
    public static String selectorFor(String target) {
        if (target == null) return null;
        switch (target) {
            case "taskbar": return ".taskbar";
            case "icon-shapes": return ".desktop-icon, .desktop-icon-glyph";
            case "folders": return ".folder-tile, .desktop-icon";
            // the desktop surface exists now, so these parts reach it instead of being refused
            case "clock": return ".taskbar-clock, .lock-clock";
            case "lock-screen": return ".lock-screen, .lock-clock";
            case "open-apps": return ".taskbar-button";
            case "window-frame": return ".card";
            case "desktop-area": return ".desktop-surface, .desktop-wallpaper";
            // the Files page lists the disk in rows, so the file-list part has a surface to change
            case "files": return ".file-row, .file-list, .file-name, .file-kind";
            default: return null;
        }
    }

    /**
     * The name of the part a single-part change works on, in the interface's own words. A full theme changes
     * everything, so it has no part name. Kept apart from the target id so the id stays stable in files.
     */
    public static String partName(String target) {
        if (target == null) return "";
        switch (target) {
            case "taskbar": return "Taskbar";
            case "icon-shapes": return "Icon shapes";
            case "taskbar-bottom": return "Taskbar at the bottom";
            case "folders": return "Folders";
            case "desktop-area": return "Desktop area";
            case "clock": return "Clock and status bar";
            case "window-frame": return "Window frames";
            case "files": return "File lists";
            case "open-apps": return "Open apps";
            case "lock-screen": return "Lock screen";
            default: return target.replace('-', ' ');
        }
    }

    /** True when this entry is a full theme: it changes every part at once. */
    public boolean isFullTheme() { return "comprehensive".equals(scope); }

    /** True when this entry is an arrangement saved from parts, not a single skin. */
    public boolean isComposite() { return "composite".equals(scope); }

    /** Plain-language statement of what applying this entry will change. */
    public String effectSummary() {
        if (isComposite()) {
            return "Changes " + parts.size() + (parts.size() == 1 ? " part" : " parts")
                    + " over " + Themes.name(baseId) + "; every part not named keeps that theme.";
        }
        if (!"component".equals(scope)) return "Changes every part of the interface.";
        String sel = selectorFor(target);
        String part = partName(target);
        if (sel == null) return "This application has no " + part + " surface yet, so this change cannot be applied here.";
        return "Changes the " + part + " only; every other part keeps the current theme.";
    }

    public Theme copy() {
        Theme t = new Theme();
        t.id = id; t.name = name; t.description = description; t.dark = dark;
        t.bg = bg; t.bgAlt = bgAlt; t.surface = surface; t.surfaceAlt = surfaceAlt; t.border = border;
        t.text = text; t.textDim = textDim; t.accent = accent; t.accent2 = accent2;
        t.success = success; t.warn = warn; t.danger = danger;
        t.fontFamily = fontFamily; t.headingFont = headingFont; t.fontSize = fontSize; t.titleSize = titleSize;
        t.radius = radius; t.glow = glow; t.gradientAngle = gradientAngle; t.animated = animated;
        t.cardStyle = cardStyle; t.bgStyle = bgStyle; t.borderWidth = borderWidth; t.pad = pad;
        t.chipRadius = chipRadius; t.shadowBlur = shadowBlur; t.accentBarHeight = accentBarHeight;
        t.uppercaseTitles = uppercaseTitles;
        t.scope = scope; t.target = target;
        t.baseId = baseId;
        t.paletteIndex = paletteIndex;
        t.shapeIndex = shapeIndex;
        t.parts = new LinkedHashMap<>(parts);
        return t;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id); m.put("name", name); m.put("description", description); m.put("dark", dark);
        m.put("bg", bg); m.put("bgAlt", bgAlt); m.put("surface", surface); m.put("surfaceAlt", surfaceAlt);
        m.put("border", border); m.put("text", text); m.put("textDim", textDim);
        m.put("accent", accent); m.put("accent2", accent2);
        m.put("success", success); m.put("warn", warn); m.put("danger", danger);
        m.put("fontFamily", fontFamily); m.put("headingFont", headingFont);
        m.put("fontSize", fontSize); m.put("titleSize", titleSize); m.put("radius", radius);
        m.put("glow", glow); m.put("gradientAngle", gradientAngle); m.put("animated", animated);
        m.put("cardStyle", cardStyle); m.put("bgStyle", bgStyle); m.put("borderWidth", borderWidth);
        m.put("pad", pad); m.put("chipRadius", chipRadius); m.put("shadowBlur", shadowBlur);
        m.put("accentBarHeight", accentBarHeight); m.put("uppercaseTitles", uppercaseTitles);
        m.put("scope", scope); m.put("target", target);
        m.put("baseId", baseId);
        m.put("paletteIndex", paletteIndex); m.put("shapeIndex", shapeIndex);
        if (!parts.isEmpty()) m.put("parts", new LinkedHashMap<>(parts));
        return m;
    }

    public static Theme fromMap(Map<String, Object> m) {
        Theme t = new Theme();
        t.id = Json.str(m, "id", "custom");
        t.name = Json.str(m, "name", "Custom");
        t.description = Json.str(m, "description", "");
        t.dark = Json.bool(m, "dark", true);
        t.bg = Json.str(m, "bg", t.bg);
        t.bgAlt = Json.str(m, "bgAlt", t.bgAlt);
        t.surface = Json.str(m, "surface", t.surface);
        t.surfaceAlt = Json.str(m, "surfaceAlt", t.surfaceAlt);
        t.border = Json.str(m, "border", t.border);
        t.text = Json.str(m, "text", t.text);
        t.textDim = Json.str(m, "textDim", t.textDim);
        t.accent = Json.str(m, "accent", t.accent);
        t.accent2 = Json.str(m, "accent2", t.accent2);
        t.success = Json.str(m, "success", t.success);
        t.warn = Json.str(m, "warn", t.warn);
        t.danger = Json.str(m, "danger", t.danger);
        t.fontFamily = Json.str(m, "fontFamily", t.fontFamily);
        t.headingFont = Json.str(m, "headingFont", t.headingFont);
        t.fontSize = Json.dbl(m, "fontSize", t.fontSize);
        t.titleSize = Json.dbl(m, "titleSize", t.titleSize);
        t.radius = Json.dbl(m, "radius", t.radius);
        t.glow = Json.dbl(m, "glow", t.glow);
        t.gradientAngle = Json.dbl(m, "gradientAngle", t.gradientAngle);
        t.animated = Json.bool(m, "animated", true);
        t.cardStyle = Json.str(m, "cardStyle", t.cardStyle);
        t.bgStyle = Json.str(m, "bgStyle", t.bgStyle);
        t.borderWidth = Json.dbl(m, "borderWidth", t.borderWidth);
        t.pad = Json.dbl(m, "pad", t.pad);
        t.chipRadius = Json.dbl(m, "chipRadius", t.chipRadius);
        t.shadowBlur = Json.dbl(m, "shadowBlur", t.shadowBlur);
        t.accentBarHeight = Json.dbl(m, "accentBarHeight", t.accentBarHeight);
        t.uppercaseTitles = Json.bool(m, "uppercaseTitles", t.uppercaseTitles);
        t.scope = Json.str(m, "scope", t.scope);
        t.target = Json.str(m, "target", t.target);
        t.baseId = Json.str(m, "baseId", t.baseId);
        t.paletteIndex = Json.i(m, "paletteIndex", t.paletteIndex);
        t.shapeIndex = Json.i(m, "shapeIndex", t.shapeIndex);
        Map<String, Object> pm = Json.obj(m, "parts");
        if (pm != null) for (Map.Entry<String, Object> e : pm.entrySet()) {
            if (e.getValue() != null) t.parts.put(e.getKey(), String.valueOf(e.getValue()));
        }
        return t;
    }

    /** The generated stylesheet body for this skin: colours, surfaces, geometry, type scale and lighting. */
    public String toCss(boolean reduceEffects) {
        String glass = rgba(surface, dark ? 0.55 : 0.72);
        String glassStrong = rgba(surfaceAlt, dark ? 0.78 : 0.9);
        String borderSoft = rgba(border, 0.55);
        String accentSoft = rgba(accent, 0.45);
        String accentGlow = rgba(accent, reduceEffects ? 0.0 : Math.min(0.55, glow * 0.5));
        // eight-digit hex, not rgba(): JavaFX cannot coerce an rgba() string to a Color inside dropshadow()
        String shadow = dark ? "#0000008C" : "#141E322E";
        String heroA = rgba(accent, dark ? 0.16 : 0.12);
        String heroB = rgba(bgAlt, 0.9);
        String headFont = headingFont == null || headingFont.isBlank() ? fontFamily : headingFont;

        StringBuilder b = new StringBuilder();
        b.append(".root {\n");
        b.append("  -dsx-bg: ").append(bg).append(";\n");
        b.append("  -dsx-bg-alt: ").append(bgAlt).append(";\n");
        b.append("  -dsx-surface: ").append(surface).append(";\n");
        b.append("  -dsx-surface-alt: ").append(surfaceAlt).append(";\n");
        b.append("  -dsx-border: ").append(border).append(";\n");
        b.append("  -dsx-border-soft: ").append(borderSoft).append(";\n");
        b.append("  -dsx-glass: ").append(glass).append(";\n");
        b.append("  -dsx-glass-strong: ").append(glassStrong).append(";\n");
        b.append("  -dsx-text: ").append(text).append(";\n");
        b.append("  -dsx-text-dim: ").append(textDim).append(";\n");
        // .metric-value reads -dsx-metric and no theme ever published it, so the big figures had no colour of
        // their own and came out pale on a light hero. The accent is what those figures are drawn in.
        b.append("  -dsx-metric: ").append(accent).append(";\n");
        b.append("  -dsx-accent: ").append(accent).append(";\n");
        b.append("  -dsx-accent-2: ").append(accent2).append(";\n");
        b.append("  -dsx-accent-soft: ").append(accentSoft).append(";\n");
        b.append("  -dsx-accent-glow: ").append(accentGlow).append(";\n");
        // What is written on top of the accent. .primary-button used to hardcode white, which on Graphite Pro's amber
        // (#ff9f43) measured 1.8:1 on a shipped package: the label was close to unreadable. The ink is chosen from the
        // accent's own luminance instead, so a light accent gets dark text and a dark accent gets white.
        b.append("  -dsx-on-accent: ").append(onAccent(accent, accent2)).append(";\n");
        b.append("  -dsx-success: ").append(success).append(";\n");
        b.append("  -dsx-warn: ").append(warn).append(";\n");
        b.append("  -dsx-danger: ").append(danger).append(";\n");
        b.append("  -dsx-danger-soft: ").append(rgba(danger, 0.45)).append(";\n");
        b.append("  -dsx-shadow: ").append(shadow).append(";\n");
        b.append("  -dsx-hero-a: ").append(heroA).append(";\n");
        b.append("  -dsx-hero-b: ").append(heroB).append(";\n");
        // The family is asked for through Fonts: in Arabic the shipped Arabic face replaces the default one, so the
        // Arabic interface is drawn in a face that belongs to the product instead of whatever Windows happens to fall
        // back to. A theme that names its own family keeps it.
        b.append("  -fx-font-family: \"").append(com.dsx.ui.Fonts.familyFor(fontFamily)).append("\";\n");
        b.append("  -fx-font-size: ").append(fmt(fontSize)).append("px;\n");
        b.append("  -fx-background-color: ").append(background());
        b.append(";\n");
        b.append("  -fx-text-fill: ").append(text).append(";\n");
        b.append("}\n");

        // ---- page geometry driven by the skin
        b.append(".section-title { -fx-font-size: ").append(fmt(titleSize)).append("px; -fx-font-family: \"").append(headFont).append("\"; }\n");
        b.append(".metric-value { -fx-font-family: \"").append(headFont).append("\"; -fx-font-size: ").append(fmt(fontSize * 2.3)).append("px; }\n");
        b.append(".card-title { -fx-font-size: ").append(fmt(Math.max(9, fontSize * 0.75))).append("px; }\n");
        b.append(".brand-title { -fx-font-family: \"").append(headFont).append("\"; }\n");

        // ---- surfaces
        b.append(".dsx-card { ");
        b.append("-fx-background-color: ").append(cardBackground()).append("; ");
        b.append("-fx-background-radius: ").append(fmt(radius + 2)).append("px; ");
        b.append("-fx-border-radius: ").append(fmt(radius + 2)).append("px; ");
        b.append("-fx-border-width: ").append(fmt(borderWidth)).append("px; ");
        b.append("-fx-border-color: ").append("neon".equals(cardStyle) ? accentSoft : borderSoft).append("; ");
        b.append("-fx-padding: ").append(fmt(pad)).append("px; ");
        if (!reduceEffects && shadowBlur > 0) {
            b.append("-fx-effect: dropshadow(gaussian, ").append(shadow).append(", ").append(fmt(shadowBlur)).append(", 0.18, 0, ")
                    .append(fmt(Math.max(2, shadowBlur * 0.3))).append("); ");
        } else {
            b.append("-fx-effect: none; ");
        }
        b.append("}\n");
        b.append(".hero { -fx-background-radius: ").append(fmt(radius + 2)).append("px; -fx-border-radius: ").append(fmt(radius + 2)).append("px; ")
                .append("-fx-padding: ").append(fmt(Math.max(6, pad - 2))).append("px; }\n");
        b.append(".button, .toggle-button, .combo-box, .choice-box, .text-field, .text-area, .nav-btn, .tab-pane .tab:selected { ")
                .append("-fx-background-radius: ").append(fmt(Math.max(2, radius * 0.55))).append("px; ")
                .append("-fx-border-radius: ").append(fmt(Math.max(2, radius * 0.55))).append("px; }\n");
        b.append(".chip, .badge { -fx-background-radius: ").append(fmt(chipRadius)).append("px; -fx-border-radius: ").append(fmt(chipRadius)).append("px; }\n");
        b.append(".dsx-accent-bar { -fx-background-radius: ").append(fmt(Math.max(1, radius * 0.35))).append("px; ")
                .append("-fx-min-height: ").append(fmt(accentBarHeight)).append("px; -fx-pref-height: ").append(fmt(accentBarHeight)).append("px; ")
                .append("-fx-background-color: ").append(accentBarPaint()).append("; }\n");
        b.append(".panel-inset { -fx-background-radius: ").append(fmt(Math.max(2, radius * 0.7))).append("px; -fx-border-radius: ").append(fmt(Math.max(2, radius * 0.7))).append("px; }\n");
        b.append(".nav-rail { -fx-padding: ").append(fmt(Math.max(8, pad - 2))).append("px; }\n");

        if (reduceEffects) {
            b.append(".dsx-card, .hero, .primary-button { -fx-effect: none; }\n");
            b.append(".dsx-card:hover { -fx-border-color: ").append(border).append("; }\n");
        } else {
            b.append(".dsx-card:hover { -fx-effect: dropshadow(gaussian, ").append(rgba(accent, 0.35)).append(", ")
                    .append(fmt(Math.max(18, shadowBlur + 8))).append(", 0.25, 0, 10); -fx-border-color: ").append(accentSoft).append("; }\n");
        }
        return b.toString();
    }

    /** The window backdrop: one of four treatments, each a different visual identity. */
    private String background() {
        switch (bgStyle == null ? "gradient" : bgStyle) {
            case "solid":
                return bg;
            case "radial":
                return "radial-gradient(focus-angle 0deg, focus-distance 0%, center 20% 0%, radius 120%, " + bgAlt + ", " + bg + ")";
            case "mesh":
                return "radial-gradient(focus-angle 0deg, focus-distance 0%, center 0% 0%, radius 90%, " + rgba(accent, 0.20) + ", transparent), "
                        + "radial-gradient(focus-angle 0deg, focus-distance 0%, center 100% 100%, radius 90%, " + rgba(accent2, 0.18) + ", transparent), "
                        + bg;
            case "gradient":
            default:
                return "linear-gradient(from 0% 0% to 100% 100%, " + bg + ", " + bgAlt + ")";
        }
    }

    private String cardBackground() {
        switch (cardStyle == null ? "glass" : cardStyle) {
            case "flat":
                return surface;
            case "solid":
                return "linear-gradient(from 0% 0% to 0% 100%, " + surface + ", " + surfaceAlt + ")";
            case "outline":
                return bgAlt;
            case "neon":
                return "linear-gradient(from 0% 0% to 100% 100%, " + rgba(surfaceAlt, 0.95) + ", " + rgba(surface, 0.9) + ")";
            case "glass":
            default:
                return "linear-gradient(from 0% 0% to 100% 100%, " + rgba(surfaceAlt, dark ? 0.78 : 0.9) + ", " + rgba(surface, dark ? 0.55 : 0.72) + ")";
        }
    }

    private String accentBarPaint() {
        if ("flat".equals(cardStyle)) return accent;
        if ("outline".equals(cardStyle)) return rgba(accent, 0.6);
        return "linear-gradient(to right, " + accent + ", " + accent2 + ")";
    }

    /** Hex plus alpha as a CSS rgba() the JavaFX parser accepts. */
    /** The relative luminance of a #rrggbb colour, as WCAG defines it. */
    static double luminance(String hex) {
        String h = hex == null ? "" : hex.trim().replace("#", "");
        if (h.length() < 6) return 0;
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16) / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    /** The contrast ratio between two #rrggbb colours, from 1:1 to 21:1. */
    public static double contrast(String a, String b) {
        double la = luminance(a), lb = luminance(b);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    /**
     * White or a near-black ink, whichever reads better across the whole fill the label sits on. The button fills
     * with a gradient from the accent to the second accent, so one ink has to carry both ends: the choice is made on
     * the worse of the two, not on the accent alone.
     */
    public static String onAccent(String accent, String accent2) {
        double white = Math.min(contrast("#ffffff", accent), contrast("#ffffff", accent2));
        double ink = Math.min(contrast("#0b0e12", accent), contrast("#0b0e12", accent2));
        return white >= ink ? "#ffffff" : "#0b0e12";
    }

    private static String rgba(String hex, double alpha) {
        try {
            String h = hex.replace("#", "");
            if (h.length() == 8) h = h.substring(0, 6);
            int v = Integer.parseInt(h, 16);
            return String.format(java.util.Locale.ROOT, "rgba(%d,%d,%d,%.2f)", (v >> 16) & 0xFF, (v >> 8) & 0xFF, v & 0xFF, alpha);
        } catch (Exception e) {
            return hex;
        }
    }

    private static String fmt(double d) {
        if (d == Math.rint(d)) return String.valueOf((long) d);
        return String.format(java.util.Locale.ROOT, "%.1f", d);
    }
}
