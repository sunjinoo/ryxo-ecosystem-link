package com.dsx.appskin;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The twenty built-in application skins, in the owner's order and under the names he gave.
 *
 * A skin is a whole interface identity - palette, surfaces, typography, corner radius, density, motion and its
 * own extra rules - never a recolour. Each entry here is a design that exists in code; a skin counts as visually
 * verified only when captures from the running application exist for it, and those captures are listed in
 * previews/manifest.txt by the capture run itself, not by this file.
 */
public final class AppSkins {

    private static final List<AppSkin> ALL = new ArrayList<>();

    static {
        ALL.add(nexus());
        ALL.add(overdrive());
        ALL.add(obsidianGlass());
        ALL.add(arcticMinimal());
        ALL.add(cyberpunkCircuit());
        ALL.add(auroraFlow());
        ALL.add(graphitePro());
        ALL.add(royalViolet());
        ALL.add(emeraldIntelligence());
        ALL.add(solarFlare());
        ALL.add(midnightTerminal());
        ALL.add(neoBlueprint());
        ALL.add(softHorizon());
        ALL.add(quantumInterface());
        ALL.add(titaniumEdge());
        ALL.add(retroDigital());
        ALL.add(crimsonDominion());
        ALL.add(oceanicDepth());
        ALL.add(monochromeStudio());
        ALL.add(holographicInfinity());
    }

    // ------------------------------------------------------------------ 01
    private static AppSkin nexus() {
        return new AppSkin.Builder("ryxo-nexus", 1, "RYXO Nexus", "\u0631\u064a\u0643\u0632\u0648 \u0646\u064a\u0643\u0633\u0648\u0633")
                .tagline("The flagship command center: deep navy, violet and cyan, calm depth.")
                .description("RYXO's default identity and the quality bar for the other nineteen. A deep navy "
                        + "and near-black foundation, an electric violet to cyan accent pair, layered panels with "
                        + "luminous hairline borders and restrained gradients. The navigation is a clean vertical "
                        + "rail, the workspace is spacious, and performance figures sit in modular cards above the "
                        + "quick actions. Lisa is part of the surface, not a decoration beside it.")
                .identity("Navy foundation, violet-to-cyan accent pair, layered panels, hairline luminous borders, "
                        + "medium radius, soft depth, restrained motion.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 23).shape(12, 0.26, 16).motion(170)
                .structure("elevated", "pill", "rule", "bordered")
                .dark(AppSkin.palette("#070b14", "#0a101c", "#0e1626", "#14203a", "#26344a",
                        "#e8eefb", "#8fa0bb", "#6c7bff", "#35e0d0"))
                .extra(".dsx-card, .card { -fx-border-color: rgba(108,123,255,0.18); }\n"
                        + ".hero { -fx-border-color: rgba(108,123,255,0.22); -fx-border-width: 1; -fx-border-radius: 14px; }\n"
                        + ".nav-rail { -fx-background-color: linear-gradient(to bottom, #0b1220, #070b14); }\n")
                .forms(AppSkin.CardForm.ROUNDED, AppSkin.MetricForm.BAR, AppSkin.ControlForm.CIRCLE_ICON, AppSkin.TypeForm.STANDARD, AppSkin.LayoutForm.SINGLE_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 02
    private static AppSkin overdrive() {
        return new AppSkin.Builder("msi-overdrive", 2, "MSI Overdrive", "\u0625\u0645 \u0625\u0633 \u0622\u064a \u0623\u0648\u0641\u0631\u062f\u0631\u0627\u064a\u0641")
                .tagline("Performance red on black: hard edges, dense readouts, one hot accent.")
                .description("A gaming and performance identity: black foundation, metallic grey structure, a "
                        + "single aggressive red accent and an orange second light. Corners are almost square, "
                        + "section headings are heavy, monitoring panels are compact and the active state is marked "
                        + "with a hard edge rather than a glow. An original RYXO interpretation of the performance "
                        + "aesthetic, with no vendor artwork or logos.")
                .identity("Black ground, metallic grey panels, red accent bar on every card, square corners, heavy headings.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Black, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(12.5, 21).shape(2, 0.18, 12).motion(90)
                .structure("stripe-left", "block", "double-rule", "inset")
                .dark(AppSkin.palette("#08080a", "#0d0d11", "#121218", "#1a1a22", "#2e2e3a",
                        "#f2f3f6", "#9a9aa8", "#ff2d3f", "#ff7a1a"))
                .extra(".dsx-card, .card { -fx-border-width: 0 0 0 3; -fx-border-color: #ff2d3f; -fx-border-radius: 2px; }\n"
                        + ".nav-btn:selected { -fx-background-color: #ff2d3f; -fx-text-fill: #0b0b0d; }\n"
                        + ".nav-btn:selected .nav-icon { -fx-text-fill: #0b0b0d; }\n"
                        + ".section-title { -fx-border-color: transparent transparent #ff2d3f transparent; -fx-border-width: 0 0 2 0; -fx-padding: 0 0 4 0; }\n")
                .forms(AppSkin.CardForm.PILL, AppSkin.MetricForm.RING, AppSkin.ControlForm.PILL, AppSkin.TypeForm.EDITORIAL, AppSkin.LayoutForm.FLOATING_PANELS)
.build();
    }

    // ------------------------------------------------------------------ 03
    private static AppSkin obsidianGlass() {
        return new AppSkin.Builder("obsidian-glass", 3, "Obsidian Glass", "\u0632\u062c\u0627\u062c \u0627\u0644\u0623\u0648\u0628\u0633\u064a\u062f\u064a\u0627\u0646")
                .tagline("Black glass: translucent layered panels, wide corners, one cool violet light.")
                .description("A quiet, premium glass identity. Near-black ground, translucent panels that sit in "
                        + "layers above it, wide corners and a single cool violet light with a cyan second. The "
                        + "navigation reads as a separate sheet from the workspace, dialogs feel like refined glass, "
                        + "and nothing glows more than it needs to. Where transparency is unavailable the surfaces "
                        + "stay opaque and readable.")
                .identity("Near-black ground, translucent layered panels, wide radius, violet light, no hard borders.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Light, Carlito, DejaVu Sans Light", "Consolas, DejaVu Sans Mono")
                .type(13.5, 23).shape(16, 0.3, 18).motion(220)
                .structure("glass", "outline", "plain", "gradient")
                .dark(AppSkin.palette("#06070a", "#090b10", "#0c1016", "#121722", "#232a36",
                        "#eef1f7", "#93a0b4", "#8f7bff", "#4ad4ff"))
                .extra(".dsx-card, .card { -fx-background-color: rgba(18,23,34,0.66); -fx-border-color: rgba(143,123,255,0.18); }\n"
                        + ".topbar { -fx-background-color: rgba(9,11,16,0.82); }\n"
                        + ".hero { -fx-background-color: rgba(18,23,34,0.55); }\n"
                        + ".nav-rail { -fx-background-color: rgba(12,16,22,0.9); -fx-border-color: transparent rgba(143,123,255,0.16) transparent transparent; }\n")
                                .forms(AppSkin.CardForm.CIRCLE_CLUSTER, AppSkin.MetricForm.RADIAL_GAUGE, AppSkin.ControlForm.SQUARE_BEVEL, AppSkin.TypeForm.DISPLAY_HEAVY, AppSkin.LayoutForm.TWO_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 04
    private static AppSkin arcticMinimal() {
        return new AppSkin.Builder("arctic-minimal", 4, "Arctic Minimal", "\u0623\u0631\u0643\u062a\u064a\u0643 \u0628\u0633\u064a\u0637")
                .tagline("Snow white and glacier blue: air, light, and almost nothing else.")
                .description("A light identity that removes weight instead of adding it: white surfaces on a faint "
                        + "blue-grey ground, thin cool hairlines, small radii, tight type and fast, quiet motion.")
                .identity("White surfaces, glacier blue accent, thin hairlines, small radii, fast motion.")
                .modes("Light (default identity), Deep blue dark")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Light, Segoe UI, Carlito", "Consolas, DejaVu Sans Mono")
                .type(12.5, 20).shape(8, 0.12, 14).motion(130)
                .structure("flat", "pill", "rule", "bordered")
                .light(AppSkin.palette("#F7FAFC", "#EDF3F8", "#FFFFFF", "#F2F7FB", "#D9E4EE",
                        "#16232E", "#5F7789", "#2E7CF6", "#5AC8E0"))
                .dark(AppSkin.palette("#0B141C", "#101C26", "#152430", "#1B2E3C", "#2A4356",
                        "#E8F1F8", "#8FA8BA", "#4E9BFF", "#6FD8E8"))
                .defaultMode(false)
                .extra(".page-surface { -fx-background-color: #F4F8FC; }\n"
                        + ".dsx-card, .card { -fx-border-width: 1; -fx-border-color: #E1EAF3; -fx-background-radius: 8px; -fx-effect: none; }\n"
                        + ".hero { -fx-background-color: #FFFFFF; -fx-border-width: 1; -fx-border-color: #E1EAF3; -fx-border-radius: 10px; }\n"
                        + ".topbar { -fx-background-color: #FFFFFF; }\n"
                        + ".nav-rail { -fx-background-color: #FFFFFF; }\n"
                        + ".section-title { -fx-font-size: 20px; }\n"
                        + ".nav-btn:selected { -fx-background-color: #EAF3FF; -fx-border-width: 0 0 0 3; -fx-border-color: #2E7CF6; -fx-background-radius: 0; -fx-border-radius: 0; }\n")
                .extraDark(".page-surface { -fx-background-color: #101C26; }\n"
                        + ".nav-btn:selected { -fx-background-color: #1B2E3C; -fx-border-color: #4E9BFF; }\n"
                        + ".dsx-card, .card { -fx-border-color: #2A4356; }\n"
                        + ".hero { -fx-background-color: #152430; -fx-border-color: #2A4356; }\n"
                        + ".topbar { -fx-background-color: #152430; }\n"
                        + ".nav-rail { -fx-background-color: #101C26; }")
                .forms(AppSkin.CardForm.FRAMED, AppSkin.MetricForm.DOT_MATRIX, AppSkin.ControlForm.TEXT_UNDERLINE, AppSkin.TypeForm.COMPACT_UI, AppSkin.LayoutForm.TWO_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 05
    private static AppSkin cyberpunkCircuit() {
        return new AppSkin.Builder("cyberpunk-circuit", 5, "Cyberpunk Circuit", "\u0627\u0644\u062f\u0627\u0626\u0631\u0629 \u0627\u0644\u0633\u064a\u0628\u0631\u0627\u0646\u064a\u0629")
                .tagline("Circuit neon: charcoal ground, magenta and cyan traces, square edges, deliberate glow.")
                .description("A digital operations center. Deep charcoal surfaces, magenta and cyan traces, "
                        + "technical separators, luminous active indicators and compact information panels. Corners "
                        + "are square, the selected navigation item is a gradient block, and glow is spent on the "
                        + "active element only so a long session stays readable.")
                .identity("Charcoal ground, magenta/cyan neon pair, square corners, technical separators, single glow point.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Black, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 24).shape(2, 0.5, 16).motion(120)
                .structure("outline", "gradient", "rule", "bordered")
                .dark(AppSkin.palette("#05060a", "#080a12", "#0b0f1a", "#111826", "#1e2a3f",
                        "#e6f6ff", "#7f92ad", "#ff2bd6", "#00e5ff", "#39ff88", "#ffd23f", "#ff3860"))
                .extra(".dsx-card, .card { -fx-border-width: 1; -fx-border-color: rgba(255,43,214,0.28); }\n"
                        + ".nav-btn:selected { -fx-background-color: linear-gradient(to right, rgba(255,43,214,0.28), rgba(0,229,255,0.14)); }\n"
                        + ".section-title { -fx-text-fill: #00e5ff; }\n"
                        + ".separator .line { -fx-border-color: rgba(0,229,255,0.22) transparent transparent transparent; }\n")
                                .forms(AppSkin.CardForm.SHEET, AppSkin.MetricForm.TICKER, AppSkin.ControlForm.CIRCLE_ICON, AppSkin.TypeForm.TECHNICAL, AppSkin.LayoutForm.SINGLE_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 06
    private static AppSkin auroraFlow() {
        return new AppSkin.Builder("aurora-flow", 6, "Aurora Flow", "\u062a\u062f\u0641\u0642 \u0627\u0644\u0634\u0641\u0642")
                .tagline("Pale sky with a violet aurora: airy, luminous, gentle.")
                .description("A light identity with a cool sky ground, a teal accent and a violet second light, "
                        + "translucent panels, medium-large radii and soft glow. The one that feels like morning.")
                .identity("Pale sky ground, teal and violet accents, translucent panels, soft glow, gentle motion.")
                .modes("Light (default identity), Night aurora")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Light, Segoe UI Semibold, Carlito", "Consolas, DejaVu Sans Mono")
                .type(13.5, 24).shape(16, 0.3, 19).motion(200)
                .structure("glass", "pill", "rule", "inset")
                .light(AppSkin.palette("#F6FBFF", "#E8F4FF", "#FFFFFF", "#F0F8FF", "#D3E7F7",
                        "#1B2B3A", "#5F7C93", "#22A6B3", "#A78BFA"))
                .dark(AppSkin.palette("#081018", "#0C1822", "#10212E", "#152A3A", "#1F3C51",
                        "#E6F3FB", "#93AFC4", "#3FC9D6", "#BBA4FF"))
                .defaultMode(false)
                .extra(".page-surface { -fx-background-color: linear-gradient(to bottom right, #F2FAFF, #E7F2FF 55%, #F1E9FF); }\n"
                        + ".dsx-card, .card { -fx-background-color: #FFFFFF; -fx-border-width: 1; -fx-border-color: #DCEBF8; -fx-background-radius: 16px; -fx-effect: dropshadow(gaussian, rgba(90,150,200,0.16), 20, 0.18, 0, 6); }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #FFFFFF, #EFF8FF); }\n"
                        + ".nav-rail { -fx-background-color: linear-gradient(to bottom, #EAF5FF, #F4F0FF); }\n"
                        + ".section-title { -fx-font-size: 26px; }\n")
                .extraDark(".page-surface { -fx-background-color: linear-gradient(to bottom right, #0C1822, #081018 55%, #10212E); }\n"
                        + ".dsx-card, .card { -fx-background-color: #10212E; -fx-border-color: #1F3C51; }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #10212E, #0C1822); }\n"
                        + ".nav-rail { -fx-background-color: linear-gradient(to bottom, #0C1822, #10212E); }\n"
                        + ".button { -fx-background-color: #152A3A; -fx-text-fill: #E6F3FB; -fx-border-color: #1F3C51; }\n")
                                .forms(AppSkin.CardForm.ROUNDED, AppSkin.MetricForm.FIGURE_DELTA, AppSkin.ControlForm.PILL, AppSkin.TypeForm.STANDARD, AppSkin.LayoutForm.FLOATING_PANELS)
.build();
    }

    // ------------------------------------------------------------------ 07
    private static AppSkin graphitePro() {
        return new AppSkin.Builder("graphite-pro", 7, "Graphite Pro", "\u0627\u0644\u062c\u0631\u0627\u0641\u064a\u062a \u0627\u0644\u0627\u062d\u062a\u0631\u0627\u0641\u064a")
                .tagline("Graphite and amber: dense, precise, built for diagnostics and long sessions.")
                .description("A professional technical identity for people who live in settings, diagnostics and "
                        + "system tools. Graphite grey surfaces, restrained amber and blue highlights, compact "
                        + "spacing, smaller type and precise rules. Tables, configuration panels and monitoring "
                        + "readouts are the surfaces it treats best: density without crowding.")
                .identity("Graphite grey surfaces, amber accent, compact spacing, small type, ruled tables.")
                .modes("Dark (default identity)")
                .fonts("Carlito, Segoe UI, DejaVu Sans", "Carlito, Segoe UI Semibold, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(12.5, 20).shape(8, 0.12, 12).motion(100)
                .structure("ruled", "inset", "rule", "inset")
                .dark(AppSkin.palette("#1b2027", "#20262e", "#252c35", "#2c343f", "#3a4450",
                        "#eef2f7", "#98a4b3", "#ff9f43", "#4aa3ff"))
                .extra(".dsx-card, .card { -fx-padding: 12; -fx-border-color: rgba(58,68,80,0.9); }\n"
                        + ".metric-note, .card-subtitle { -fx-font-size: 10.5px; }\n"
                        + ".table-row-cell { -fx-cell-size: 26px; }\n")
                                .forms(AppSkin.CardForm.PILL, AppSkin.MetricForm.BAR, AppSkin.ControlForm.SQUARE_BEVEL, AppSkin.TypeForm.EDITORIAL, AppSkin.LayoutForm.TWO_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 08
    private static AppSkin royalViolet() {
        return new AppSkin.Builder("royal-violet", 8, "Royal Violet", "\u0628\u0646\u0641\u0633\u062c\u064a \u0645\u0644\u0643\u064a")
                .tagline("Lilac candy: bold violet, pink light, chunky rounded panels.")
                .description("A playful light identity: lilac ground, white cards with fat corners and a violet "
                        + "drop edge, a pink second accent, heavy friendly headings and springy motion.")
                .identity("Lilac ground, violet and pink accents, chunky radii, heavy friendly headings, springy motion.")
                .modes("Light (default identity), Violet night")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Black, Segoe UI Semibold, Carlito", "Consolas, DejaVu Sans Mono")
                .type(14.5, 30).shape(20, 0.34, 22).motion(210)
                .structure("stripe-top", "block", "accent-rule", "soft")
                .light(AppSkin.palette("#FBF7FF", "#F2E9FF", "#FFFFFF", "#F8F1FF", "#E2D1FA",
                        "#2C1B44", "#7A639B", "#8B5CF6", "#F472B6"))
                .dark(AppSkin.palette("#150E22", "#1B1230", "#221739", "#2A1E45", "#3D2C60",
                        "#F1E9FF", "#B4A0D4", "#A98BFF", "#FF8AC8"))
                .defaultMode(false)
                .extra(".page-surface { -fx-background-color: linear-gradient(to bottom right, #FDF9FF, #F3E7FF 55%, #EBD9FF); }\n"
                        + ".dsx-card, .card { -fx-border-width: 0; -fx-background-radius: 20px; -fx-effect: dropshadow(gaussian, rgba(139,92,246,0.30), 22, 0.24, 0, 8); }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #FFFFFF, #F6EBFF); }\n"
                        + ".nav-rail { -fx-background-color: #FBF5FF; }\n"
                        + ".nav-btn:selected { -fx-background-color: linear-gradient(to right, #8B5CF6, #A855F7); -fx-border-width: 0; }\n"
                        + ".nav-btn:selected .label, .nav-btn:selected .nav-icon { -fx-text-fill: #FFFFFF; }\n"
                        + ".section-title { -fx-font-size: 30px; }\n")
                // The light rail above is the approved light identity and is left exactly as it was. In the night mode
                // the same rule was painting that light rail under the night palette's light ink, which measured 1.10:1
                // on the app's own name and the nav group labels. The night mode now has its own rail.
                .extraDark(".nav-rail { -fx-background-color: #1B1230; }\n"
                        + ".page-surface { -fx-background-color: linear-gradient(to bottom right, #1B1230, #150E22 55%, #221739); }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #221739, #1B1230); }\n")
                                .forms(AppSkin.CardForm.CIRCLE_CLUSTER, AppSkin.MetricForm.RING, AppSkin.ControlForm.TEXT_UNDERLINE, AppSkin.TypeForm.DISPLAY_HEAVY, AppSkin.LayoutForm.TWO_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 09
    private static AppSkin emeraldIntelligence() {
        return new AppSkin.Builder("emerald-intelligence", 9, "Emerald Intelligence", "\u0632\u0645\u0631\u062f\u064a \u0630\u0643\u064a")
                .tagline("Fresh mint: clean white, green accents, calm and open.")
                .description("A light working identity in mint and deep green: white surfaces on a pale green "
                        + "ground, a leaf-green accent with a teal second light, medium radii and steady motion.")
                .identity("Pale mint ground, white panels, leaf green accent, teal second light, medium radii.")
                .modes("Light (default identity), Forest dark")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13.5, 23).shape(14, 0.22, 19).motion(170)
                .structure("outline", "inset", "rule", "bordered")
                .light(AppSkin.palette("#F4FBF6", "#E6F5EC", "#FFFFFF", "#EEF9F2", "#CBE8D8",
                        "#16352A", "#5E8574", "#12A66A", "#3FC9A0"))
                .dark(AppSkin.palette("#07130E", "#0B1B14", "#0F241B", "#142E22", "#1F4433",
                        "#E6F7EE", "#8FBBA6", "#2ED08A", "#57E0B4"))
                .defaultMode(false)
                .extra(".page-surface { -fx-background-color: radial-gradient(center 20% 0%, radius 90%, #EAF9F0, #F4FBF6); }\n"
                        + ".dsx-card, .card { -fx-border-width: 1; -fx-border-color: #CFE9DA; -fx-background-radius: 14px; }\n"
                        + ".hero { -fx-background-color: #FFFFFF; -fx-border-width: 1; -fx-border-color: #CFE9DA; -fx-border-radius: 16px; }\n"
                        + ".nav-rail { -fx-background-color: #EFF9F3; }\n"
                        + ".section-title { -fx-font-size: 24px; }\n")
                .extraDark(".page-surface { -fx-background-color: radial-gradient(center 20% 0%, radius 90%, #0B1B14, #07130E); }\n"
                        + ".dsx-card, .card { -fx-border-color: #1F4433; }\n"
                        + ".hero { -fx-background-color: #0F241B; -fx-border-color: #1F4433; }\n"
                        + ".nav-rail { -fx-background-color: #0B1B14; }")
                                .forms(AppSkin.CardForm.FRAMED, AppSkin.MetricForm.RADIAL_GAUGE, AppSkin.ControlForm.CIRCLE_ICON, AppSkin.TypeForm.COMPACT_UI, AppSkin.LayoutForm.SINGLE_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 10
    private static AppSkin solarFlare() {
        return new AppSkin.Builder("solar-flare", 10, "Solar Flare", "\u062a\u0648\u0647\u062c \u0634\u0645\u0633\u064a")
                .tagline("Sunlit amber and peach: warm, bright, and friendly.")
                .description("A light identity the colour of late afternoon: warm off-white ground, amber accent "
                        + "with a coral second light, rounded panels, comfortable type and unhurried motion.")
                .identity("Warm off-white ground, amber and coral accents, rounded panels, comfortable type.")
                .modes("Light (default identity), Ember dark")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13.5, 26).shape(18, 0.26, 20).motion(190)
                .structure("elevated", "pill", "accent-rule", "soft")
                .light(AppSkin.palette("#FFFBF2", "#FFF2DA", "#FFFFFF", "#FFF6E6", "#F2DEC0",
                        "#3B2A14", "#8B7551", "#F59E0B", "#FB7185"))
                .dark(AppSkin.palette("#16110A", "#1D1710", "#241C13", "#2C2318", "#42341F",
                        "#FBEFD9", "#C3AA80", "#FFB020", "#FF8A9A"))
                .defaultMode(false)
                .extra(".page-surface { -fx-background-color: linear-gradient(to bottom, #FFF9EC, #FFF0D2 60%, #FFE6C0); }\n"
                        + ".dsx-card, .card { -fx-border-width: 0; -fx-background-radius: 18px; -fx-effect: dropshadow(gaussian, rgba(214,160,90,0.22), 20, 0.2, 0, 7); }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #FFFFFF, #FFF4DF); -fx-border-width: 1; -fx-border-color: #F6DFB6; -fx-border-radius: 18px; }\n"
                        + ".nav-rail { -fx-background-color: #FFF8EA; }\n"
                        + ".section-title { -fx-font-size: 26px; }\n")
                .extraDark(".page-surface { -fx-background-color: linear-gradient(to bottom, #1D1710, #241C13 60%, #2C2318); }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #241C13, #1D1710); -fx-border-color: #42341F; }\n"
                        + ".nav-rail { -fx-background-color: #1D1710; }")
                                .forms(AppSkin.CardForm.SHEET, AppSkin.MetricForm.DOT_MATRIX, AppSkin.ControlForm.PILL, AppSkin.TypeForm.TECHNICAL, AppSkin.LayoutForm.FLOATING_PANELS)
.build();
    }

    // ------------------------------------------------------------------ 11
    private static AppSkin midnightTerminal() {
        return new AppSkin.Builder("midnight-terminal", 11, "Midnight Terminal", "\u0637\u0631\u0641\u064a\u0629 \u0645\u0646\u062a\u0635\u0641 \u0627\u0644\u0644\u064a\u0644")
                .tagline("Console identity: monospaced everywhere, green on black, square corners.")
                .description("An advanced technical identity for people who read logs. Near-black surfaces, "
                        + "monospaced type throughout, green and cyan indicators, hairline rules and square corners. "
                        + "Diagnostic output, code and system information get the best treatment here. It stays a "
                        + "normal graphical application: navigation, buttons and dialogs keep their usual shapes.")
                .identity("Near-black ground, monospaced type, green indicator, zero radius, hairline rules.")
                .modes("Dark (default identity)")
                .fonts("DejaVu Sans Mono, Consolas", "DejaVu Sans Mono, Consolas", "DejaVu Sans Mono, Consolas")
                .type(12.5, 20).shape(0, 0.0, 12).motion(0)
                .structure("ruled", "bracket", "double-rule", "inset")
                .dark(AppSkin.palette("#040704", "#060b06", "#091009", "#0d150d", "#1c2a1c",
                        "#b9f6c1", "#6f9a75", "#29ff6a", "#00c2a8"))
                .extra(".dsx-card, .card, .hero { -fx-effect: none; -fx-border-width: 1; }\n"
                        + ".chip, .ghost-button, .button, .badge { -fx-background-radius: 0; -fx-border-radius: 0; }\n"
                        + ".section-title { -fx-text-transform: none; }\n")
                .forms(AppSkin.CardForm.ROUNDED, AppSkin.MetricForm.TICKER, AppSkin.ControlForm.SQUARE_BEVEL, AppSkin.TypeForm.STANDARD, AppSkin.LayoutForm.SINGLE_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 12
    private static AppSkin neoBlueprint() {
        return new AppSkin.Builder("neo-blueprint", 12, "Neo Blueprint", "\u0627\u0644\u0645\u062e\u0637\u0637 \u0627\u0644\u0631\u0642\u0645\u064a")
                .tagline("Blueprint blue, fine grid, precise lines, geometric structure.")
                .description("An interface drawn like an engineering drawing. Deep blueprint blue, a fine grid "
                        + "across the workspace, precise thin rules, rectangular structure and monospaced labels for "
                        + "technical values. Navigation and cards read as blocks on a drawing sheet, and the grid is "
                        + "kept faint so it never competes with the content.")
                .identity("Blueprint blue ground, faint grid, thin cyan rules, square radius, monospaced labels.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 22).shape(3, 0.18, 16).motion(120)
                .structure("outline", "bar-left", "rule", "bordered")
                .dark(AppSkin.palette("#061428", "#08192f", "#0a1f3a", "#0d2745", "#1b4a72",
                        "#dcecff", "#8bb2d6", "#4db8ff", "#a5f3fc"))
                .extra(".page-surface { -fx-background-color: #08192f; }\n"
                        + ".section-title { -fx-border-color: transparent transparent rgba(77,184,255,0.45) transparent; -fx-border-width: 0 0 1 0; -fx-padding: 0 0 5 0; }\n"
                        + ".dsx-card, .card { -fx-border-width: 1; -fx-border-color: rgba(77,184,255,0.28); -fx-background-radius: 3; }\n"
                        + ".metric-note { -fx-font-family: \"DejaVu Sans Mono\"; }\n")
                                .forms(AppSkin.CardForm.PILL, AppSkin.MetricForm.FIGURE_DELTA, AppSkin.ControlForm.TEXT_UNDERLINE, AppSkin.TypeForm.EDITORIAL, AppSkin.LayoutForm.TWO_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 13
    private static AppSkin softHorizon() {
        return new AppSkin.Builder("soft-horizon", 13, "Soft Horizon", "\u0623\u0641\u0642 \u0646\u0627\u0639\u0645")
                .tagline("Warm cream and apricot: soft corners, generous space, unhurried.")
                .description("A warm, friendly identity built for comfort rather than density. Cream paper ground, "
                        + "apricot and butter accents, panels with large soft corners and no hard lines, roomy "
                        + "padding and slow motion. Nothing on this screen looks like a terminal.")
                .identity("Cream ground, apricot and butter accents, very large radii, generous padding, no hairlines, slow motion.")
                .modes("Light (default identity), Warm dark")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13.5, 26).shape(22, 0.18, 22).motion(220)
                .structure("ruled", "bar-left", "accent-rule", "soft")
                .light(AppSkin.palette("#FFF7EE", "#FFEFE2", "#FFFFFF", "#FFF3E8", "#F3DAC7",
                        "#3A2A22", "#8A7266", "#FF8A5B", "#FFC46B"))
                .dark(AppSkin.palette("#1B1512", "#221A16", "#2A211C", "#332823", "#4A3A31",
                        "#F6EADF", "#C0A797", "#FF9A6B", "#FFD08A"))
                .defaultMode(false)
                .extra(".page-surface { -fx-background-color: linear-gradient(to bottom right, #FFF9F2, #FFEFE2 58%, #FFE3D1); }\n"
                        + ".dsx-card, .card { -fx-border-width: 0; -fx-background-radius: 22px; -fx-effect: dropshadow(gaussian, rgba(214,150,110,0.20), 22, 0.2, 0, 8); }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #FFFFFF, #FFF1E4); }\n"
                        + ".nav-btn:selected { -fx-background-color: #FFE3D2; -fx-border-width: 0; }\n"
                        + ".section-title { -fx-font-size: 26px; }\n"
                        + ".nav-rail { -fx-background-color: linear-gradient(to bottom, #FFF8F0, #FFF2E6); }\n"
                        + ".metric-value.metric-value { -fx-text-fill: #0000FF; }\n")
                .extraDark(".page-surface { -fx-background-color: linear-gradient(to bottom right, #221A16, #1B1512 58%, #2A211C); }\n"
                        + ".hero { -fx-background-color: linear-gradient(to right, #2A211C, #221A16); }\n"
                        + ".nav-rail { -fx-background-color: #221A16; }")
                .forms(AppSkin.CardForm.CIRCLE_CLUSTER, AppSkin.MetricForm.BAR, AppSkin.ControlForm.CIRCLE_ICON, AppSkin.TypeForm.DISPLAY_HEAVY, AppSkin.LayoutForm.SINGLE_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 14
    private static AppSkin quantumInterface() {
        return new AppSkin.Builder("quantum-interface", 14, "Quantum Interface", "\u0627\u0644\u0648\u0627\u062c\u0647\u0629 \u0627\u0644\u0643\u0645\u064a\u0629")
                .tagline("Deep indigo instrument panels, cool cyan, layered data surfaces.")
                .description("A scientific identity: deep indigo and cool cyan, layered data surfaces, monospaced "
                        + "figures and instrument-like monitoring panels. It borrows the language of research "
                        + "equipment without inventing measurements: every figure it shows is a real value the "
                        + "application already has, and missing values still say they are missing.")
                .identity("Indigo ground, cyan accent, layered panels, mono figures, instrument-style readouts.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 22).shape(10, 0.28, 16).motion(150)
                .structure("elevated", "pill", "rule", "inset")
                .dark(AppSkin.palette("#070a1f", "#0a0e28", "#0d1332", "#121a42", "#22306b",
                        "#e7ecff", "#8f9ccb", "#4f7cff", "#35f0ff"))
                .extra(".metric-value { -fx-font-family: \"DejaVu Sans Mono\"; }\n"
                        + ".panel-inset { -fx-border-color: rgba(79,124,255,0.22); -fx-border-width: 1; }\n"
                        + ".dsx-card, .card { -fx-border-color: rgba(53,240,255,0.16); }\n")
                                .forms(AppSkin.CardForm.FRAMED, AppSkin.MetricForm.RING, AppSkin.ControlForm.PILL, AppSkin.TypeForm.COMPACT_UI, AppSkin.LayoutForm.FLOATING_PANELS)
.build();
    }

    // ------------------------------------------------------------------ 15
    private static AppSkin titaniumEdge() {
        return new AppSkin.Builder("titanium-edge", 15, "Titanium Edge", "\u062d\u0627\u0641\u0629 \u0627\u0644\u062a\u064a\u062a\u0627\u0646\u064a\u0648\u0645")
                .tagline("Brushed titanium: metallic greys, silver highlights, strong structure.")
                .description("An industrial identity built on brushed titanium and precision hardware. Metallic "
                        + "grey surfaces, dark graphite structure, restrained silver highlights and firm dividers. "
                        + "Panels carry precise borders and a controlled top highlight instead of texture noise, so "
                        + "the interface reads as machined rather than busy.")
                .identity("Metallic grey surfaces, graphite structure, silver highlights, precise borders, no texture noise.")
                .modes("Dark (default identity)")
                .fonts("Carlito, Segoe UI, DejaVu Sans", "Carlito, Segoe UI Semibold, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 21).shape(6, 0.14, 14).motion(90)
                .structure("gradient", "inset", "rule", "gradient")
                .dark(AppSkin.palette("#15171a", "#1a1d21", "#1f2328", "#262b31", "#3a4048",
                        "#f0f2f4", "#9aa1a9", "#b8c2cc", "#7fa8d9"))
                .extra(".topbar { -fx-background-color: linear-gradient(to bottom, #2a2f35, #1a1d21); }\n"
                        + ".dsx-card, .card { -fx-border-width: 1; -fx-border-color: #3a4048; -fx-background-color: linear-gradient(to bottom, #22262c, #1c2025); }\n"
                        + ".nav-rail { -fx-background-color: linear-gradient(to bottom, #1d2126, #15171a); }\n")
                                .forms(AppSkin.CardForm.SHEET, AppSkin.MetricForm.RADIAL_GAUGE, AppSkin.ControlForm.SQUARE_BEVEL, AppSkin.TypeForm.TECHNICAL, AppSkin.LayoutForm.BAR_BOTTOM)
.build();
    }

    // ------------------------------------------------------------------ 16
    private static AppSkin retroDigital() {
        return new AppSkin.Builder("retro-digital", 16, "Retro Digital", "\u0627\u0644\u0631\u0642\u0645\u064a \u0627\u0644\u0643\u0644\u0627\u0633\u064a\u0643\u064a")
                .tagline("Retro computing: amber on black, thick rules, monospaced, square.")
                .description("An original retro-computing identity. Amber display text on near-black, thick "
                        + "square rules, monospaced type and blocky panels with the feel of a classic information "
                        + "system. Retro elements are used where they do not cost usability: type stays readable, "
                        + "controls stay full size, and there is no fake scanline or pixel noise over content.")
                .identity("Amber on black, thick square rules, monospaced type, zero radius, blocky panels.")
                .modes("Dark (default identity)")
                .fonts("DejaVu Sans Mono, Consolas", "DejaVu Sans Mono, Consolas", "DejaVu Sans Mono, Consolas")
                .type(13, 21).shape(0, 0.0, 14).motion(0)
                .structure("ruled", "block", "double-rule", "inset")
                .dark(AppSkin.palette("#0a0a0c", "#101014", "#15161b", "#1d1f26", "#33363f",
                        "#ffd98a", "#9a9f8a", "#ffb03a", "#6ee7a0", "#6ee7a0", "#ffb03a", "#ff5f5f"))
                .extra(".dsx-card, .card { -fx-border-width: 2; -fx-border-color: #33363f; -fx-background-radius: 0; }\n"
                        + ".button, .ghost-button, .badge, .chip { -fx-background-radius: 0; -fx-border-radius: 0; }\n"
                        + ".section-title { -fx-text-fill: #ffb03a; }\n")
                                .forms(AppSkin.CardForm.ROUNDED, AppSkin.MetricForm.DOT_MATRIX, AppSkin.ControlForm.TEXT_UNDERLINE, AppSkin.TypeForm.STANDARD, AppSkin.LayoutForm.TWO_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 17
    private static AppSkin crimsonDominion() {
        return new AppSkin.Builder("crimson-dominion", 17, "Crimson Dominion", "\u0627\u0644\u0647\u064a\u0645\u0646\u0629 \u0627\u0644\u0642\u0631\u0645\u0632\u064a\u0629")
                .tagline("Deep crimson on charcoal, bold headers, confident geometry.")
                .description("A dramatic dark identity: deep crimson accents on charcoal, bold serif headings and "
                        + "strong geometric structure. Red is used for identity and emphasis, not as the universal "
                        + "warning colour, so an actual error still stands out from the furniture of the skin.")
                .identity("Charcoal ground, crimson identity accent, bold serif headings, square structure.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "DejaVu Serif, Georgia, Cambria", "Consolas, DejaVu Sans Mono")
                .type(13, 23).shape(4, 0.2, 16).motion(130)
                .structure("stripe-left", "block", "rule", "bordered")
                .dark(AppSkin.palette("#0d0709", "#130a0d", "#1a0e12", "#22131a", "#3d1f28",
                        "#f7ecee", "#b99aa1", "#ee2242", "#ff6b81", "#3ddc84", "#ffb020", "#ff5f5f"))
                .extra(".section-title { -fx-font-family: \"DejaVu Serif\"; -fx-border-color: transparent transparent #ee2242 transparent; -fx-border-width: 0 0 2 0; -fx-padding: 0 0 5 0; }\n"
                        + ".nav-btn:selected { -fx-background-color: #ee2242; -fx-text-fill: #14080a; }\n"
                        + ".nav-btn:selected .nav-icon { -fx-text-fill: #14080a; }\n")
                                .forms(AppSkin.CardForm.PILL, AppSkin.MetricForm.TICKER, AppSkin.ControlForm.CIRCLE_ICON, AppSkin.TypeForm.EDITORIAL, AppSkin.LayoutForm.SINGLE_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 18
    private static AppSkin oceanicDepth() {
        return new AppSkin.Builder("oceanic-depth", 18, "Oceanic Depth", "\u0623\u0639\u0645\u0627\u0642 \u0627\u0644\u0645\u062d\u064a\u0637")
                .tagline("Deep ocean navy with turquoise light, layered dimensional panels.")
                .description("A calm, dimensional identity drawn from deep water. Dark navy ground, ocean blue "
                        + "and turquoise light, layered gradient panels and gentle highlights. Movement is slow and "
                        + "the contrast stays strong enough to read at a glance, so the calm never costs clarity.")
                .identity("Navy ground, turquoise accent, layered gradients, wide radius, gentle highlights.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Light, Carlito, DejaVu Sans Light", "Consolas, DejaVu Sans Mono")
                .type(13.5, 23).shape(16, 0.26, 18).motion(220)
                .structure("glass", "bar-left", "plain", "inset")
                .dark(AppSkin.palette("#041018", "#061a24", "#082230", "#0c2e3f", "#17505f",
                        "#dff4fa", "#8ab4c2", "#22c9d6", "#3d7bff"))
                .extra(".hero { -fx-background-color: linear-gradient(to bottom, rgba(12,46,63,0.95), rgba(4,16,24,0.95)); }\n"
                        + ".dsx-card, .card { -fx-background-color: linear-gradient(to bottom, rgba(12,46,63,0.9), rgba(8,34,48,0.9)); }\n"
                        + ".dsx-accent-bar { -fx-background-radius: 999; }\n")
                                .forms(AppSkin.CardForm.CIRCLE_CLUSTER, AppSkin.MetricForm.FIGURE_DELTA, AppSkin.ControlForm.PILL, AppSkin.TypeForm.DISPLAY_HEAVY, AppSkin.LayoutForm.FLOATING_PANELS)
.build();
    }

    // ------------------------------------------------------------------ 19
    private static AppSkin monochromeStudio() {
        return new AppSkin.Builder("monochrome-studio", 19, "Monochrome Studio", "\u0627\u0644\u0627\u0633\u062a\u0648\u062f\u064a\u0648 \u0627\u0644\u0623\u062d\u0627\u062f\u064a")
                .tagline("Black, white and grey: structure and type instead of colour.")
                .description("A monochromatic workspace where type, spacing, contrast and layout do the work. "
                        + "Black, white and a small ladder of greys, serif headings against a sans body, and cards "
                        + "that differ by structure and weight rather than by a bright accent. It ships with a dark "
                        + "variant, and it is the identity that depends most on alignment, so it is the strictest "
                        + "test of the layout grid.")
                .identity("Grey ladder only, serif headings, structural rules, no colour accent.")
                .modes("Light (default) and Dark variant")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "DejaVu Serif, Georgia, Cambria", "Consolas, DejaVu Sans Mono")
                .type(13, 23).shape(6, 0.0, 16).motion(120)
                .structure("outline", "outline", "plain", "plain")
                .dark(AppSkin.palette("#0b0b0b", "#111111", "#161616", "#1d1d1d", "#2e2e2e",
                        "#f2f2f2", "#9b9b9b", "#f2f2f2", "#a8a8a8", "#4ec97a", "#e0b34a", "#ef5350"))
                .light(AppSkin.palette("#fafafa", "#f0f0f0", "#ffffff", "#f5f5f5", "#d6d6d6",
                        "#0d0d0d", "#5f5f5f", "#1a1a1a", "#7a7a7a", "#1f9d55", "#b7791f", "#c53030"))
                .defaultMode(false)
                .extra(".section-title, .card-title { -fx-font-family: \"DejaVu Serif\"; }\n"
                        + ".dsx-card, .card { -fx-border-width: 1; -fx-border-color: -dsx-border; }\n"
                        + ".nav-btn:selected { -fx-background-color: -dsx-surface-alt; -fx-border-color: -dsx-text; }\n")
                                .forms(AppSkin.CardForm.FRAMED, AppSkin.MetricForm.BAR, AppSkin.ControlForm.SQUARE_BEVEL, AppSkin.TypeForm.COMPACT_UI, AppSkin.LayoutForm.SINGLE_COLUMN)
.build();
    }

    // ------------------------------------------------------------------ 20
    private static AppSkin holographicInfinity() {
        return new AppSkin.Builder("holographic-infinity", 20, "Holographic Infinity", "\u0627\u0644\u0647\u0648\u0644\u0648\u063a\u0631\u0627\u0645 \u0627\u0644\u0644\u0627\u0646\u0647\u0627\u0626\u064a")
                .tagline("Iridescent cyan and violet on near-black, layered depth, spectral highlights.")
                .description("A futuristic identity for holographic information surfaces. Near-black foundation, "
                        + "controlled iridescent cyan and violet, spectral gradient accents and refined layered "
                        + "depth. Highlights appear on the selected element and the accent bar, never everywhere, so "
                        + "the interface stays readable while it still feels like light on glass.")
                .identity("Near-black ground, iridescent cyan-violet gradients, layered depth, spectral highlights.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Light, Carlito, DejaVu Sans Light", "Consolas, DejaVu Sans Mono")
                .type(13, 23).shape(14, 0.34, 17).motion(260)
                .structure("glass", "gradient", "rule", "bordered")
                .dark(AppSkin.palette("#05060f", "#080a18", "#0b0e22", "#101430", "#232a5c",
                        "#eef0ff", "#959cc4", "#35e0ff", "#b06bff"))
                .extra(".dsx-accent-bar { -fx-background-color: linear-gradient(to right, #35e0ff, #7f6bff, #b06bff); -fx-background-radius: 999; }\n"
                        + ".dsx-card, .card { -fx-background-color: rgba(16,20,48,0.86); -fx-border-color: rgba(53,224,255,0.22); }\n"
                        + ".nav-btn:selected { -fx-background-color: linear-gradient(to right, rgba(53,224,255,0.22), rgba(176,107,255,0.2)); }\n"
                        + ".metric-value { -fx-text-fill: linear-gradient(to right, #35e0ff, #b06bff); }\n")
                                .forms(AppSkin.CardForm.SHEET, AppSkin.MetricForm.RING, AppSkin.ControlForm.TEXT_UNDERLINE, AppSkin.TypeForm.TECHNICAL, AppSkin.LayoutForm.TWO_COLUMN)
.build();
    }

    private AppSkins() { }

    public static List<AppSkin> all() { return new ArrayList<>(ALL); }

    public static AppSkin byId(String id) {
        if (id == null) return null;
        for (AppSkin s : ALL) if (s.id.equals(id)) return s;
        return null;
    }

    /** The skin used when nothing else has been chosen: the flagship. */
    public static AppSkin defaultSkin() { return ALL.get(0); }

    public static boolean exists(String id) { return byId(id) != null; }

    public static List<String> ids() {
        List<String> out = new ArrayList<>();
        for (AppSkin s : ALL) out.add(s.id);
        return out;
    }

    // ------------------------------------------------------------------ captures

    /**
     * The captures that exist for a skin, read from previews/manifest.txt, which the capture run writes.
     * A skin with no entry here has never been rendered for a capture by this build and is not visually verified.
     */
    public static Map<String, Set<String>> captures() {
        Map<String, Set<String>> out = new LinkedHashMap<>();
        try (InputStream in = AppSkins.class.getResourceAsStream("/previews/manifest.txt")) {
            if (in == null) return out;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\\s+");
                if (parts.length < 2) continue;
                out.computeIfAbsent(parts[0], k -> new LinkedHashSet<>()).add(parts[1]);
            }
        } catch (Exception ignored) {
            return out;
        }
        return out;
    }

    public static Set<String> capturesFor(String id) {
        Set<String> s = captures().get(id);
        return s == null ? new LinkedHashSet<>() : s;
    }
}
