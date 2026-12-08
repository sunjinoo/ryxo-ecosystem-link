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

        ALL.add(new AppSkin("paper-ink", "Paper & Ink", "ورق وحبر",
                "Warm paper, serif headings, ink-black text: reads like a printed page, not a dashboard.",
                false, "#f6f2e9", "#efe9dc", "#fffdf7", "#f3eee2", "#d8cfbc",
                "#1d1a14", "#6b6355", "#8a3b2a", "#2f6b4f",
                "Georgia", "Georgia", 13.5, 22, 3, 0.0, 16,
                ".card, .dsx-card, .hero { -fx-effect: none; }\n"));

        ALL.add(new AppSkin("solar-flare", "Solar Flare", "وهج الشمس",
                "Warm dark: burnt-amber light on deep brown-black, generous rounding, strong glow.",
                true, "#14100c", "#1a1510", "#211a13", "#2a2118", "#463726",
                "#f6ead8", "#b8a48c", "#ff9a3c", "#ffd166",
                "Segoe UI", "Segoe UI Semibold", 13, 23, 14, 0.4, 16,
                ".dsx-card, .card { -fx-border-color: rgba(255,154,60,0.22); }\n"));

        ALL.add(new AppSkin("ocean-depth", "Ocean Depth", "عمق المحيط",
                "Deep water: layered teal surfaces, soft aqua accent, wide corners, low contrast.",
                true, "#071318", "#0a1a20", "#0d2229", "#123039", "#1d4550",
                "#dff5f7", "#8fb3ba", "#22c1c3", "#4d8dff",
                "Segoe UI", "Segoe UI Light", 13, 22, 18, 0.22, 18,
                ".dsx-card, .card { -fx-background-color: rgba(13,34,41,0.9); }\n"));

        ALL.add(new AppSkin("mono-print", "Mono Print", "طباعة أحادية",
                "Light and technical: near-white grey, monospaced everything, no rounding, no glow.",
                false, "#f4f5f6", "#eceef0", "#ffffff", "#f0f2f4", "#cfd4d9",
                "#101214", "#57606a", "#111418", "#57606a",
                "Monospaced", "Monospaced", 12.5, 20, 0, 0.0, 12,
                ".card, .dsx-card, .hero { -fx-effect: none; -fx-border-width: 1; }\n"
                + ".chip, .ghost-button, .nav-btn { -fx-background-radius: 0; -fx-border-radius: 0; }\n"));

        ALL.add(new AppSkin("carbon", "Carbon", "كربون",
                "Graphite and red: dense panels, sharp corners, a single hot accent for alerts.",
                true, "#0d0f10", "#111416", "#161a1d", "#1d2226", "#2e353a",
                "#e6e9ec", "#8b949c", "#ff3b30", "#ff8a3d",
                "Segoe UI", "Segoe UI Black", 12.5, 21, 2, 0.15, 12,
                ".dsx-card, .card { -fx-border-width: 1; -fx-border-color: rgba(255,59,48,0.18); }\n"));

        ALL.add(new AppSkin("bloom", "Bloom", "زهر",
                "Soft light violet and rose, very round corners, gentle surfaces for long reading.",
                false, "#faf7fd", "#f2ecfa", "#ffffff", "#f6f0fd", "#ded2ef",
                "#221a2e", "#6b5f7d", "#8a4fff", "#ff5fa2",
                "Segoe UI", "Segoe UI Semibold", 13.5, 23, 20, 0.0, 18,
                ".card, .dsx-card, .hero { -fx-effect: none; }\n"));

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
