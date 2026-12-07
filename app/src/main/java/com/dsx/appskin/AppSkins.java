package com.dsx.appskin;

import java.util.ArrayList;
import java.util.List;

/**
 * The built-in application skins. Each one is a whole interface identity - palette, surfaces, typography,
 * corner radius, density and effects together - not a recolour of the one before it.
 *
 * The count here is a count of skins that exist in code. A skin is reported as done only when it has been
 * applied in the running application and captured.
 */
public final class AppSkins {

    private static final List<AppSkin> ALL = new ArrayList<>();

    static {
        ALL.add(new AppSkin("obsidian", "Obsidian", "أوبسيديان",
                "Dark neutral studio: near-black surfaces, one blue accent, soft corners.",
                true, "#0b0d11", "#0f1319", "#141922", "#1a212b", "#2a3340",
                "#e9eef5", "#93a1b3", "#3d8bff", "#00d6c2",
                "Segoe UI", "Segoe UI Semibold", 13, 22, 10, 0.18, 16,
                ""));

        ALL.add(new AppSkin("porcelain", "Porcelain", "بورسلين",
                "Light minimal: paper surfaces, hairline borders, no glow, tight corners.",
                false, "#f7f8fa", "#eef1f5", "#ffffff", "#f2f5f9", "#d7dde6",
                "#14181f", "#5c6673", "#2f6bff", "#0aa07a",
                "Segoe UI", "Segoe UI Semibold", 13, 21, 5, 0.0, 14,
                ".card, .dsx-card, .hero { -fx-effect: none; }\n"
                + ".nav-rail { -fx-border-width: 0 1 0 0; }\n"));

        ALL.add(new AppSkin("neon-grid", "Neon Grid", "الشبكة النيون",
                "Futuristic: deep space black, cyan and violet light, square corners, visible glow.",
                true, "#05070f", "#080c16", "#0b1220", "#111a2c", "#1d2b45",
                "#dff3ff", "#7d93b3", "#00e5ff", "#b14bff",
                "Segoe UI", "Segoe UI Black", 13, 24, 3, 0.5, 16,
                ".dsx-card, .card { -fx-border-width: 1; -fx-border-color: -dsx-accent-soft; }\n"
                + ".nav-btn:selected { -fx-background-color: linear-gradient(to right, rgba(0,229,255,0.22), rgba(177,75,255,0.12)); }\n"));

        ALL.add(new AppSkin("terminal", "Terminal", "الطرفية",
                "Monospaced green on black: no rounding, hairline rules, everything reads like a console.",
                true, "#050805", "#070b07", "#0a100a", "#0e160e", "#1d2a1d",
                "#b9f6c1", "#6f9a75", "#29ff6a", "#00c2a8",
                "Monospaced", "Monospaced", 12.5, 20, 0, 0.0, 12,
                ".dsx-card, .card, .hero { -fx-effect: none; -fx-border-width: 1; }\n"
                + ".chip, .ghost-button { -fx-background-radius: 0; -fx-border-radius: 0; }\n"));

        ALL.add(new AppSkin("aurora-glass", "Aurora Glass", "زجاج الشفق",
                "Translucent glass: layered panels, wide corners, a teal-to-violet accent pair.",
                true, "#0a1018", "#0e1622", "#121c2a", "#162233", "#2b3d52",
                "#eaf4ff", "#9db2c9", "#39d9c8", "#8a6bff",
                "Segoe UI", "Segoe UI Light", 13.5, 23, 16, 0.35, 18,
                ".dsx-card, .card { -fx-background-color: rgba(22,34,51,0.62); -fx-border-color: rgba(120,200,220,0.22); }\n"
                + ".topbar { -fx-background-color: rgba(18,28,42,0.72); }\n"));

        ALL.add(new AppSkin("slate-pro", "Slate Pro", "سليت برو",
                "Productivity: cool slate surfaces, amber accent, denser spacing for long working sessions.",
                true, "#1b2027", "#20262e", "#252c35", "#2c343f", "#3a4450",
                "#eef2f7", "#98a4b3", "#ffb347", "#4aa3ff",
                "Segoe UI", "Segoe UI Semibold", 12.5, 20, 8, 0.12, 12,
                ".dsx-card, .card { -fx-padding: 12; }\n"
                + ".metric-note { -fx-font-size: 11px; }\n"));
    }

    private AppSkins() { }

    public static List<AppSkin> all() { return new ArrayList<>(ALL); }

    public static AppSkin byId(String id) {
        for (AppSkin s : ALL) if (s.id.equals(id)) return s;
        return null;
    }

    /** The skin used when nothing else has been chosen. */
    public static AppSkin defaultSkin() { return ALL.get(0); }

    public static boolean exists(String id) { return byId(id) != null; }

    public static List<String> ids() {
        List<String> out = new ArrayList<>();
        for (AppSkin s : ALL) out.add(s.id);
        return out;
    }
}
