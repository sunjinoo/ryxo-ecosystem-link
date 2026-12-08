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
                .build();
    }

    // ------------------------------------------------------------------ 04
    private static AppSkin arcticMinimal() {
        return new AppSkin.Builder("arctic-minimal", 4, "Arctic Minimal", "\u0627\u0644\u0628\u0633\u0627\u0637\u0629 \u0627\u0644\u0642\u0637\u0628\u064a\u0629")
                .tagline("Cold light: white surfaces, hairline rules, nothing that does not carry information.")
                .description("A bright, precise identity built on snow and engineering paper. White and cool grey "
                        + "surfaces, hairline rules instead of shadows, tight corners and one restrained blue accent "
                        + "with a teal second. Spacing is generous and typography does the work. It ships with a dark "
                        + "variant that keeps the same identity: same hairlines, same restraint, inverted surfaces.")
                .identity("White ground, cool grey surfaces, hairline rules, tight radius, no shadows, blue accent.")
                .modes("Light (default) and Dark variant")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 21).shape(4, 0.0, 14).motion(0)
                .structure("outline", "bar-left", "plain", "plain")
                .dark(AppSkin.palette("#0d1117", "#11161d", "#151b23", "#1b232d", "#2a3441",
                        "#e6edf5", "#94a3b2", "#4d9bff", "#2ee6c8"))
                .light(AppSkin.palette("#f7f9fb", "#eef2f6", "#ffffff", "#f3f6fa", "#d5dde6",
                        "#0f1419", "#5a6675", "#1f6feb", "#0e9f8a"))
                .defaultMode(false)
                .extra(".card, .dsx-card, .hero { -fx-effect: none; }\n"
                        + ".nav-rail { -fx-border-width: 0 1 0 0; }\n"
                        + ".dsx-card:hover { -fx-border-color: -dsx-accent; }\n")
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
                .build();
    }

    // ------------------------------------------------------------------ 06
    private static AppSkin auroraFlow() {
        return new AppSkin.Builder("aurora-flow", 6, "Aurora Flow", "\u062a\u062f\u0641\u0642 \u0627\u0644\u0634\u0641\u0642")
                .tagline("Aurora light: deep teal to violet gradients, soft green accent, wide rounding.")
                .description("An atmospheric identity built on aurora light. Deep teal and violet surfaces, soft "
                        + "green and lilac accents, wide rounding and low contrast. Gradients appear as controlled "
                        + "accents on the hero panel and the accent bar rather than across every surface, and "
                        + "transitions are the slowest in the set because the identity is about calm movement.")
                .identity("Teal-violet gradient ground, soft green accent, wide radius, low contrast, slow transitions.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Light, Carlito, DejaVu Sans Light", "Consolas, DejaVu Sans Mono")
                .type(13.5, 23).shape(18, 0.28, 18).motion(240)
                .structure("gradient", "pill", "plain", "gradient")
                .dark(AppSkin.palette("#061216", "#08191f", "#0b2229", "#103039", "#1d4550",
                        "#dff7f3", "#8fb6b8", "#46e0b0", "#a06bff"))
                .extra(".hero { -fx-background-color: linear-gradient(to bottom right, rgba(16,48,57,0.95), rgba(24,30,60,0.9)); }\n"
                        + ".dsx-card, .card { -fx-background-color: rgba(11,34,41,0.92); -fx-border-color: rgba(70,224,176,0.16); }\n"
                        + ".dsx-accent-bar { -fx-background-radius: 999; }\n")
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
                .build();
    }

    // ------------------------------------------------------------------ 08
    private static AppSkin royalViolet() {
        return new AppSkin.Builder("royal-violet", 8, "Royal Violet", "\u0627\u0644\u0628\u0646\u0641\u0633\u062c\u064a \u0627\u0644\u0645\u0644\u0643\u064a")
                .tagline("Rich violet and lavender on near-black, serif headings, soft light.")
                .description("A luxurious dark identity built around rich violet, deep purple and lavender rather "
                        + "than a purple recolour. Serif headings give it a different voice from every other skin, "
                        + "cards are wide and softly lit, the dashboard and the dialogs share one coordinated "
                        + "treatment, and transitions are unhurried.")
                .identity("Deep violet ground, lavender accents, serif headings, wide radius, soft inner light.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "DejaVu Serif, Georgia, Cambria", "Consolas, DejaVu Sans Mono")
                .type(13.5, 24).shape(14, 0.3, 18).motion(200)
                .structure("outline", "pill", "rule", "gradient")
                .dark(AppSkin.palette("#0c0713", "#120b1d", "#180f26", "#201533", "#35254d",
                        "#f0e9fb", "#a596c0", "#a970ff", "#e0b3ff"))
                .extra(".section-title, .card-title { -fx-font-family: \"DejaVu Serif\"; }\n"
                        + ".hero { -fx-background-color: linear-gradient(to bottom right, rgba(32,21,51,0.95), rgba(18,11,29,0.95)); }\n"
                        + ".dsx-card, .card { -fx-border-color: rgba(169,112,255,0.2); }\n")
                .build();
    }

    // ------------------------------------------------------------------ 09
    private static AppSkin emeraldIntelligence() {
        return new AppSkin.Builder("emerald-intelligence", 9, "Emerald Intelligence", "\u0627\u0644\u0630\u0643\u0627\u0621 \u0627\u0644\u0632\u0645\u0631\u062f\u064a")
                .tagline("Forest green and emerald data on dark neutral, mono figures, clear states.")
                .description("An identity for a control system that has to be trusted at a glance. Deep forest "
                        + "green ground, emerald highlights, dark neutral panels and monospaced figures so numbers "
                        + "line up between cards. Success, warning and error each have their own clear hue, and "
                        + "monitoring cards are the most distinctive surface in the set.")
                .identity("Forest green ground, emerald accent, mono figures, distinct success/warn/error hues.")
                .modes("Dark (default identity)")
                .fonts("Segoe UI, Carlito, DejaVu Sans", "Segoe UI Semibold, Carlito, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 22).shape(10, 0.24, 16).motion(140)
                .structure("stripe-left", "bar-left", "rule", "plain")
                .dark(AppSkin.palette("#06110d", "#08170f", "#0b1f16", "#102a1e", "#1d3d2c",
                        "#e3f5ea", "#8fb5a0", "#21d07a", "#35d0c0", "#21d07a", "#ffc23d", "#ff5a5f"))
                .extra(".metric-value { -fx-font-family: \"DejaVu Sans Mono\"; }\n"
                        + ".dsx-card, .card { -fx-border-color: rgba(33,208,122,0.18); }\n"
                        + ".nav-btn:selected { -fx-background-color: rgba(33,208,122,0.16); }\n")
                .build();
    }

    // ------------------------------------------------------------------ 10
    private static AppSkin solarFlare() {
        return new AppSkin.Builder("solar-flare", 10, "Solar Flare", "\u0627\u0644\u062a\u0648\u0647\u062c \u0627\u0644\u0634\u0645\u0633\u064a")
                .tagline("Warm sunlight: amber and gold on cream, energetic but readable.")
                .description("A bright, energetic identity: cream and warm neutral surfaces, amber, orange and warm "
                        + "gold accents. Buttons and selected states carry the warm treatment, while large content "
                        + "areas stay quiet so saturation never takes over. It ships with a dark variant that keeps "
                        + "the same warmth on a charcoal ground.")
                .identity("Cream ground, amber-orange accents, warm gradient buttons, medium radius, light shadows.")
                .modes("Light (default) and Dark variant")
                .fonts("Carlito, Segoe UI, DejaVu Sans", "Carlito, Segoe UI Semibold, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13, 22).shape(12, 0.2, 16).motion(160)
                .structure("stripe-top", "block", "rule", "gradient")
                .dark(AppSkin.palette("#14100c", "#1a1510", "#221a13", "#2b2118", "#43331f",
                        "#fbeee1", "#b79a80", "#ffa04d", "#ff6b3d"))
                .light(AppSkin.palette("#fffaf3", "#fdf1e2", "#ffffff", "#fff6ea", "#efdcc6",
                        "#241a10", "#7a6653", "#e8862a", "#d94f2b"))
                .defaultMode(false)
                .extra(".primary-button { -fx-background-color: linear-gradient(to right, #e8862a, #d94f2b); -fx-text-fill: #ffffff; }\n"
                        + ".nav-btn:selected { -fx-background-color: rgba(232,134,42,0.18); }\n"
                        + ".dsx-accent-bar { -fx-background-radius: 999; }\n")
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
                .build();
    }

    // ------------------------------------------------------------------ 13
    private static AppSkin softHorizon() {
        return new AppSkin.Builder("soft-horizon", 13, "Soft Horizon", "\u0627\u0644\u0623\u0641\u0642 \u0627\u0644\u0647\u0627\u062f\u0626")
                .tagline("Warm neutral everyday interface: muted blue and beige, low fatigue.")
                .description("A comfortable identity for everyday work. Warm neutral surfaces, gentle gradients, "
                        + "muted blue and beige accents, soft shadows and generous spacing. Nothing shouts, every "
                        + "control behaves the way it looks, and the type is sized for long reading. It ships with a "
                        + "dark variant that keeps the same warmth rather than turning cold.")
                .identity("Warm neutral ground, muted blue and beige accents, soft shadows, comfortable spacing.")
                .modes("Light (default) and Dark variant")
                .fonts("Carlito, Segoe UI, DejaVu Sans", "Carlito, Segoe UI Semibold, DejaVu Sans", "Consolas, DejaVu Sans Mono")
                .type(13.5, 22).shape(14, 0.14, 18).motion(180)
                .structure("flat", "block", "plain", "plain")
                .dark(AppSkin.palette("#16130f", "#1c1814", "#241f19", "#2c261f", "#423a30",
                        "#f4eee6", "#b3a695", "#7fa6c9", "#d0a06a"))
                .light(AppSkin.palette("#fbf8f4", "#f5efe7", "#ffffff", "#f8f3ec", "#e2d8ca",
                        "#241f1a", "#6f665c", "#5b7fa8", "#c08a5e"))
                .defaultMode(false)
                .extra(".hero { -fx-background-color: linear-gradient(to bottom right, #fffdfa, #f3ece1); }\n"
                        + ".dsx-card, .card { -fx-border-color: rgba(226,216,202,0.9); }\n"
                        + ".nav-btn:selected { -fx-background-color: rgba(91,127,168,0.14); }\n")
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
                        "#f7ecee", "#b99aa1", "#e01f3d", "#ff6b81", "#3ddc84", "#ffb020", "#ff5f5f"))
                .extra(".section-title { -fx-font-family: \"DejaVu Serif\"; -fx-border-color: transparent transparent #e01f3d transparent; -fx-border-width: 0 0 2 0; -fx-padding: 0 0 5 0; }\n"
                        + ".nav-btn:selected { -fx-background-color: #e01f3d; -fx-text-fill: #14080a; }\n"
                        + ".nav-btn:selected .nav-icon { -fx-text-fill: #14080a; }\n")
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
