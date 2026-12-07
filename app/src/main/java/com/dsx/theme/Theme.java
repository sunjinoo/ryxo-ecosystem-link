package com.dsx.theme;

import com.dsx.core.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/** A complete application skin: colours, typography, geometry and effect strength. */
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
    public double fontSize = 13;
    public double radius = 14;
    public double glow = 0.55;
    public double gradientAngle = 135;
    public boolean animated = true;

    public Theme copy() {
        Theme t = new Theme();
        t.id = id; t.name = name; t.description = description; t.dark = dark;
        t.bg = bg; t.bgAlt = bgAlt; t.surface = surface; t.surfaceAlt = surfaceAlt; t.border = border;
        t.text = text; t.textDim = textDim; t.accent = accent; t.accent2 = accent2;
        t.success = success; t.warn = warn; t.danger = danger;
        t.fontFamily = fontFamily; t.fontSize = fontSize; t.radius = radius; t.glow = glow;
        t.gradientAngle = gradientAngle; t.animated = animated;
        return t;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id); m.put("name", name); m.put("description", description); m.put("dark", dark);
        m.put("bg", bg); m.put("bgAlt", bgAlt); m.put("surface", surface); m.put("surfaceAlt", surfaceAlt);
        m.put("border", border); m.put("text", text); m.put("textDim", textDim);
        m.put("accent", accent); m.put("accent2", accent2);
        m.put("success", success); m.put("warn", warn); m.put("danger", danger);
        m.put("fontFamily", fontFamily); m.put("fontSize", fontSize); m.put("radius", radius);
        m.put("glow", glow); m.put("gradientAngle", gradientAngle); m.put("animated", animated);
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
        t.fontSize = Json.dbl(m, "fontSize", t.fontSize);
        t.radius = Json.dbl(m, "radius", t.radius);
        t.glow = Json.dbl(m, "glow", t.glow);
        t.gradientAngle = Json.dbl(m, "gradientAngle", t.gradientAngle);
        t.animated = Json.bool(m, "animated", true);
        return t;
    }

    /** The generated stylesheet body for this theme. app.css consumes these looked-up colours. */
    public String toCss(boolean reduceEffects) {
        double r = radius;
        StringBuilder b = new StringBuilder();
        b.append(".root {\n");
        b.append("  -dsx-bg: ").append(bg).append(";\n");
        b.append("  -dsx-bg-alt: ").append(bgAlt).append(";\n");
        b.append("  -dsx-surface: ").append(surface).append(";\n");
        b.append("  -dsx-surface-alt: ").append(surfaceAlt).append(";\n");
        b.append("  -dsx-border: ").append(border).append(";\n");
        b.append("  -dsx-text: ").append(text).append(";\n");
        b.append("  -dsx-text-dim: ").append(textDim).append(";\n");
        b.append("  -dsx-accent: ").append(accent).append(";\n");
        b.append("  -dsx-accent-2: ").append(accent2).append(";\n");
        b.append("  -dsx-success: ").append(success).append(";\n");
        b.append("  -dsx-warn: ").append(warn).append(";\n");
        b.append("  -dsx-danger: ").append(danger).append(";\n");
        b.append("  -dsx-radius: ").append(fmt(r)).append("px;\n");
        b.append("  -dsx-radius-sm: ").append(fmt(Math.max(4, r * 0.55))).append("px;\n");
        b.append("  -fx-font-family: \"").append(fontFamily).append("\";\n");
        b.append("  -fx-font-size: ").append(fmt(fontSize)).append("px;\n");
        b.append("  -fx-background-color: -dsx-bg;\n");
        b.append("  -fx-text-fill: -dsx-text;\n");
        b.append("}\n");
        double g = reduceEffects ? 0 : glow;
        String sm = fmt(Math.max(4, r * 0.55)) + "px";
        String lg = fmt(r) + "px";
        b.append(".dsx-card, .hero { -fx-background-radius: ").append(lg).append("; -fx-border-radius: ").append(lg).append("; }\n");
        b.append(".button, .toggle-button, .combo-box, .choice-box, .text-field, .text-area, .nav-btn, .tab-pane .tab:selected { -fx-background-radius: ").append(sm).append("; -fx-border-radius: ").append(sm).append("; }\n");
        b.append(".chip, .badge { -fx-background-radius: 999px; -fx-border-radius: 999px; }\n");
        b.append(".dsx-accent-bar { -fx-background-color: linear-gradient(to right, -dsx-accent, -dsx-accent-2); }\n");
        b.append(".dsx-glow { -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.55), ").append(fmt(18 + g * 26)).append(", 0.2, 0, ").append(fmt(4 + g * 6)).append("); }\n");
        b.append(".dsx-btn:hover { -fx-border-color: -dsx-accent; }\n");
        if (reduceEffects) {
            b.append(".dsx-anim { -fx-opacity: 1; }\n");
        }
        return b.toString();
    }

    private static String fmt(double d) {
        if (d == Math.rint(d)) return String.valueOf((long) d);
        return String.format(java.util.Locale.ROOT, "%.1f", d);
    }
}
