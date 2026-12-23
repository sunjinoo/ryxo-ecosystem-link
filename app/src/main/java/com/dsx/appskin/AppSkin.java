package com.dsx.appskin;

import com.dsx.theme.Theme;
import javafx.scene.text.Font;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * An application skin: the identity of RYXO's own interface.
 *
 * Deliberately not a desktop theme. A skin owns the window - colours, surfaces, panels, navigation,
 * typography, corner radius, effects, density and motion. It never touches wallpapers, desktop widgets or the
 * desktop theme setting, and a desktop theme never touches it.
 *
 * A skin is a design system, not a recolour: two palettes (a dark one, and a light one where the identity asks
 * for a variant), its own typography stack, its own shape and density, its own motion timing, and its own extra
 * rules for the surfaces that give it character.
 */
public final class AppSkin {

    /** One set of colours. A skin carries a dark palette always, and a light one when it has a light variant. */
    public static final class Palette {
        public final String bg, bgAlt, surface, surfaceAlt, border, text, textDim, accent, accent2;
        public final String success, warn, danger;

        public Palette(String bg, String bgAlt, String surface, String surfaceAlt, String border,
                       String text, String textDim, String accent, String accent2,
                       String success, String warn, String danger) {
            this.bg = bg; this.bgAlt = bgAlt; this.surface = surface; this.surfaceAlt = surfaceAlt;
            this.border = border; this.text = text;
            // The dimmed ink is the one colour every skin paints secondary text with, and the one that sat just
            // under the floor on the light palettes. It is held to the floor here, against all four surfaces, so a
            // new skin cannot ship the same defect by picking a dim colour that looks right in the editor.
            this.textDim = floorInk(textDim, DIM_FLOOR, bg, bgAlt, surface, surfaceAlt);
            this.accent = accent; this.accent2 = accent2;
            this.success = success; this.warn = warn; this.danger = danger;
        }
    }


    /**
     * The five structural axes. The style words above are CSS; these decide the shape of the thing itself, so two
     * skins with the same palette but different tuples still read as different interfaces.
     */
    public enum CardForm { ROUNDED, PILL, CIRCLE_CLUSTER, FRAMED, SHEET }

    public enum MetricForm { BAR, RADIAL_GAUGE, FIGURE_DELTA, DOT_MATRIX, TICKER, RING }

    public enum ControlForm { CIRCLE_ICON, PILL, SQUARE_BEVEL, TEXT_UNDERLINE }

    public enum TypeForm { STANDARD, COMPACT_UI, EDITORIAL, TECHNICAL, DISPLAY_HEAVY }

    public enum LayoutForm { SINGLE_COLUMN, TWO_COLUMN, RAIL_TOP, BAR_BOTTOM, FLOATING_PANELS }

    public final String id;
    public final int number;
    public final String name;
    public final String nameAr;
    /** One line that tells this skin from the next one without seeing it. */
    public final String tagline;
    /** The catalogue description: what the identity is and what it does to the interface. */
    public final String description;
    public final boolean darkByDefault;
    public final Palette dark, light;

    public final String fontStack, headingStack, monoStack;
    public final double fontSize, titleSize, radius, glow, pad;
    /** Length of the content fade when a page opens, in milliseconds. 0 means the page appears at once. */
    public final int motionMs;
    public final String extraCss;
    /** Extra rules that apply only in the night mode. A skin whose extra CSS paints a surface has to say what that
     * surface is in each mode, or the night mode inherits the light one's paint and its light ink lands on it. */
    public final String extraDarkCss;

    /**
     * The structural half of a skin: how its cards are built, how the selected navigation item is marked, how a
     * page header is drawn and how the hero panel sits. Two skins with different palettes but the same structure
     * read as recolours of each other, so this is what makes each of the twenty its own design system.
     */
    public final String cardStyle, navStyle, headerStyle, heroStyle;
    /** The five structural axes, read by Card, DashboardView, Shell and the button builders. */
    public final CardForm cardForm;
    public final MetricForm metricForm;
    public final ControlForm controlForm;
    public final TypeForm typeForm;
    public final LayoutForm layoutForm;

    // catalogue metadata, section 6 of the interface specification
    public final String visualIdentity, appearanceModes, requiredAssets, optionalAssets,
            dependencies, compatibility, installNote;

    private AppSkin(Builder b) {
        this.id = b.id; this.number = b.number; this.name = b.name; this.nameAr = b.nameAr;
        this.tagline = b.tagline; this.description = b.description;
        this.darkByDefault = b.dark;
        this.dark = b.darkPalette; this.light = b.lightPalette;
        this.fontStack = b.fontStack; this.headingStack = b.headingStack; this.monoStack = b.monoStack;
        this.fontSize = b.fontSize; this.titleSize = b.titleSize; this.radius = b.radius;
        this.glow = b.glow; this.pad = b.pad; this.motionMs = b.motionMs;
        this.cardStyle = b.cardStyle; this.navStyle = b.navStyle;
        this.headerStyle = b.headerStyle; this.heroStyle = b.heroStyle;
        this.cardForm = b.cardForm; this.metricForm = b.metricForm;
        this.controlForm = b.controlForm; this.typeForm = b.typeForm; this.layoutForm = b.layoutForm;
        this.extraCss = b.extraCss == null ? "" : b.extraCss;
        this.extraDarkCss = b.extraDarkCss == null ? "" : b.extraDarkCss;
        this.visualIdentity = b.visualIdentity; this.appearanceModes = b.appearanceModes;
        this.requiredAssets = b.requiredAssets; this.optionalAssets = b.optionalAssets;
        this.dependencies = b.dependencies; this.compatibility = b.compatibility;
        this.installNote = b.installNote;
    }

    /**
     * The parts a skin can lend to another skin.
     *
     * <p>A skin is one design system, so applying it whole is the ordinary case. These three are the pieces a person
     * can take on their own: the colours and the paint rules that carry them, the typography, and the shape and
     * density (geometry, spacing, motion). Nothing else moves, so a part can never leave the rest of the skin
     * describing something that is no longer on screen.
     */
    public enum Part {
        COLOURS("Colours"), TYPE("Typography"), SHAPE("Shape and density");

        /** The English label the interface translates; it is a source string, not a key of its own. */
        public final String label;

        Part(String label) { this.label = label; }
    }

    /**
     * This skin wearing one part of {@code other}, and nothing else of it.
     *
     * <p>Built through the same builder every shipped skin goes through, so the result is an ordinary skin: the
     * stylesheet, the structure forms and every reader of {@code AppSkin} treat it like any other. Its id names the
     * pair, so a composed skin is never mistaken for a catalogue entry, and the catalogue entry it came from is still
     * what the library and the settings record.
     */
    public AppSkin wearing(Part part, AppSkin other) {
        if (part == null || other == null || other == this) return this;
        String composedId = id + "+" + other.id + "." + part.name().toLowerCase(java.util.Locale.ROOT);
        Builder b = new Builder(composedId, number, name, nameAr)
                .tagline(tagline).description(description)
                .identity(visualIdentity).modes(appearanceModes)
                .assets(requiredAssets, optionalAssets)
                .dependencies(dependencies).compatibility(compatibility).install(installNote)
                .dark(dark).light(light).defaultMode(darkByDefault)
                .fonts(fontStack, headingStack, monoStack)
                .type(fontSize, titleSize)
                .shape(radius, glow, pad)
                .motion(motionMs)
                .structure(cardStyle, navStyle, headerStyle, heroStyle)
                .extra(extraCss).extraDark(extraDarkCss)
                .forms(cardForm, metricForm, controlForm, typeForm, layoutForm);
        switch (part) {
            // the glow is an opacity on the accent, so it travels with the colours; the radius and the padding are
            // geometry and stay where they are
            case COLOURS -> b.dark(other.dark).light(other.light).defaultMode(other.darkByDefault)
                    .shape(radius, other.glow, pad)
                    .extra(other.extraCss).extraDark(other.extraDarkCss);
            case TYPE -> b.fonts(other.fontStack, other.headingStack, other.monoStack)
                    .type(other.fontSize, other.titleSize)
                    .forms(cardForm, metricForm, controlForm, other.typeForm, layoutForm);
            case SHAPE -> b.shape(other.radius, glow, other.pad).motion(other.motionMs)
                    .structure(other.cardStyle, other.navStyle, other.headerStyle, other.heroStyle)
                    .forms(other.cardForm, other.metricForm, other.controlForm, typeForm, other.layoutForm);
        }
        return b.build();
    }

    public boolean hasVariant() { return light != null; }

    /** The full structure tuple, for the check that refuses two skins with the same one. */
    public String structureKey() {
        return cardForm + "/" + metricForm + "/" + controlForm + "/" + typeForm + "/" + layoutForm
                + "/" + cardStyle + "/" + navStyle + "/" + headerStyle + "/" + heroStyle;
    }

    public Palette palette(boolean darkMode) { return (darkMode || light == null) ? dark : light; }

    /** The stylesheet as shipped with the skin's own default mode. */
    public String toCss() { return toCss(darkByDefault); }

    /** The stylesheet for one appearance mode. It is attached after the desktop theme, so it decides the interface. */
    public String toCss(boolean darkMode) {
        Palette p = palette(darkMode);
        boolean dark = (p == this.dark);
        String font = pick(fontStack), heading = pick(headingStack), mono = pick(monoStack);
        // Text drawn in the accent or in a status colour keeps that colour's hue; where it could not be read on the
        // surface behind it, only its lightness moves. Fills, borders, gradients and glows keep the colour itself.
        String accentInk = ink(p.accent, p.surface, p.bgAlt);
        String accentBadgeInk = ink(p.accent, blend(p.accent, 0.16, p.surfaceAlt));
        String successInk = ink(p.success, p.surface, p.bgAlt);
        String warnInk = ink(p.warn, p.surface, p.bgAlt);
        String successBadgeInk = ink(p.success, blend(p.success, 0.16, p.surfaceAlt));
        StringBuilder b = new StringBuilder(4096);
        b.append("/* application skin: ").append(id).append(" - ").append(name).append(" */\n");
        b.append(".root {\n");
        b.append("  -fx-focus-color: ").append(p.accent).append(";\n");
        b.append("  -fx-faint-focus-color: ").append(alpha(p.accent, 0.22)).append(";\n");
        b.append("  -dsx-bg: ").append(p.bg).append(";\n");
        b.append("  -dsx-bg-alt: ").append(p.bgAlt).append(";\n");
        b.append("  -dsx-surface: ").append(p.surface).append(";\n");
        b.append("  -dsx-surface-alt: ").append(p.surfaceAlt).append(";\n");
        b.append("  -dsx-border: ").append(p.border).append(";\n");
        b.append("  -dsx-border-soft: ").append(soft(p.border)).append(";\n");
        b.append("  -dsx-glass: ").append(alpha(p.surface, dark ? 0.55 : 0.72)).append(";\n");
        b.append("  -dsx-glass-strong: ").append(alpha(p.surfaceAlt, dark ? 0.78 : 0.9)).append(";\n");
        b.append("  -dsx-text: ").append(p.text).append(";\n");
        b.append("  -dsx-text-dim: ").append(p.textDim).append(";\n");
        b.append("  -dsx-accent: ").append(p.accent).append(";\n");
        b.append("  -dsx-accent-2: ").append(p.accent2).append(";\n");
        b.append("  -dsx-metric: ").append(p.accent).append(";\n");
        b.append("  -dsx-accent-soft: ").append(alpha(p.accent, 0.45)).append(";\n");
        b.append("  -dsx-accent-glow: ").append(alpha(p.accent, glow)).append(";\n");
        // What is written on top of the accent, published by the skin as well as by the theme. The application's own
        // .primary-button reads -dsx-on-accent, and a skin that does not publish it leaves that declaration
        // unresolvable: the label then falls back to the ordinary button ink, which on Graphite Pro's amber measured
        // 1.8:1 on a shipped package. Chosen from the accent's luminance across both ends of the fill, like the theme.
        b.append("  -dsx-on-accent: ").append(onAccentInk(p)).append(";\n");
        b.append("  -dsx-success: ").append(p.success).append(";\n");
        b.append("  -dsx-warn: ").append(p.warn).append(";\n");
        b.append("  -dsx-danger: ").append(p.danger).append(";\n");
        // text colours derived from the skin's own colours, readable on the surfaces they are drawn on
        b.append("  -dsx-accent-ink: ").append(accentInk).append(";\n");
        b.append("  -dsx-accent-badge-ink: ").append(accentBadgeInk).append(";\n");
        b.append("  -dsx-success-ink: ").append(successInk).append(";\n");
        b.append("  -dsx-warn-ink: ").append(warnInk).append(";\n");
        b.append("  -dsx-success-badge-ink: ").append(successBadgeInk).append(";\n");
        b.append("  -dsx-danger-soft: ").append(alpha(p.danger, 0.45)).append(";\n");
        // the hero panel belongs to the skin too, and its text keeps the skin's own contrast
        b.append("  -dsx-hero-a: ").append(p.surface).append(";\n");
        b.append("  -dsx-hero-b: ").append(p.bgAlt).append(";\n");
        b.append("  -fx-font-family: \"").append(font).append("\";\n");
        b.append("  -fx-font-size: ").append(num(fontSize)).append("px;\n");
        b.append("  -fx-background-color: ").append(p.bg).append(";\n");
        b.append("  -fx-text-fill: ").append(p.text).append(";\n");
        b.append("}\n");
        b.append(".label { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".hero .label, .hero .text { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".hero .metric-note, .hero .section-sub { -fx-text-fill: ").append(p.textDim).append("; }\n");
        b.append(".text { -fx-fill: ").append(p.text).append("; }\n");
        b.append(".mono-small, .technical { -fx-font-family: \"").append(mono).append("\"; }\n");
        // the page surface is the application's own background; scroll panes stay transparent so no page
        // carries a background of its own and the desktop theme has nothing here to reach
        b.append(".page-surface { -fx-background-color: ").append(p.bgAlt).append("; }\n");
        b.append(".scroll-pane, .scroll-pane > .viewport { -fx-background-color: transparent; -fx-background: transparent; }\n");

        // ---- title bar
        b.append(".topbar { -fx-background-color: ").append(alpha(p.surfaceAlt, dark ? 0.88 : 0.97))
                .append("; -fx-border-color: transparent transparent ").append(soft(p.border))
                .append(" transparent; -fx-border-width: 0 0 1 0; }\n");
        b.append(".brand-title { -fx-font-family: \"").append(heading).append("\"; -fx-text-fill: ")
                .append(p.text).append("; }\n");
        b.append(".brand-sub { -fx-text-fill: ").append(p.textDim).append("; }\n");

        // ---- navigation
        b.append(".nav-rail { -fx-background-color: ").append(p.surface)
                .append("; -fx-border-color: transparent ").append(soft(p.border))
                .append(" transparent transparent; -fx-border-width: 0 1 0 0; }\n");
        b.append(".nav-section { -fx-text-fill: ").append(p.textDim).append("; }\n");
        b.append(".nav-btn { -fx-background-radius: ").append(num(radius)).append("px; -fx-border-radius: ")
                .append(num(radius)).append("px; -fx-text-fill: ").append(p.textDim).append("; }\n");
        b.append(".nav-btn:hover { -fx-background-color: ").append(alpha(p.surfaceAlt, 0.85))
                .append("; -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".nav-btn:selected { -fx-background-color: ").append(alpha(p.accent, 0.16))
                .append("; -fx-border-color: ").append(p.accent).append("; -fx-text-fill: ")
                .append(p.text).append("; }\n");
        b.append(".nav-icon { -fx-text-fill: -dsx-accent-ink; }\n");
        b.append(".nav-btn:focused { -fx-border-color: ").append(alpha(p.accent, 0.7)).append("; }\n");

        // ---- page headers
        b.append(".section-title { -fx-font-family: \"").append(heading).append("\"; -fx-font-size: ")
                .append(num(titleSize)).append("px; -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".page-title { -fx-font-family: \"").append(heading).append("\"; -fx-text-fill: ")
                .append(p.text).append("; }\n");
        b.append(".section-sub, .metric-note, .card-subtitle, .card-desc { -fx-text-fill: ")
                .append(p.textDim).append("; }\n");
        b.append(".eyebrow, .accent { -fx-text-fill: -dsx-accent-ink; }\n");

        // ---- cards, panels, hero
        b.append(".dsx-card, .card { -fx-background-color: ").append(p.surface)
                .append("; -fx-background-radius: ").append(num(radius + 2)).append("px; -fx-border-radius: ")
                .append(num(radius + 2)).append("px; -fx-border-color: ").append(soft(p.border))
                .append("; -fx-padding: ").append(num(pad)).append("px; }\n");
        b.append(".dsx-card:hover { -fx-border-color: ").append(alpha(p.accent, 0.45)).append("; }\n");
        b.append(".card-title { -fx-font-family: \"").append(heading).append("\"; -fx-text-fill: ")
                .append(p.text).append("; }\n");
        b.append(".hero, .hero-glow { -fx-background-color: ").append(alpha(p.surfaceAlt, dark ? 0.9 : 1.0))
                .append("; -fx-background-radius: ").append(num(radius + 2)).append("px; }\n");
        b.append(".hero .label, .hero .metric-value { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".panel-inset { -fx-background-color: ").append(p.bgAlt).append("; -fx-background-radius: ")
                .append(num(radius)).append("px; }\n");
        b.append(".dsx-card .metric-value, .card .metric-value, .metric-value { -fx-font-family: \"").append(heading).append("\"; -fx-font-size: ")
                .append(num(fontSize * 2.3)).append("px; -fx-text-fill: -dsx-accent-ink; }\n");
        b.append(".metric-small { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".dsx-accent-bar { -fx-background-color: linear-gradient(to right, ").append(p.accent)
                .append(", ").append(p.accent2).append("); }\n");

        // ---- buttons
        b.append(".button, .toggle-button, .combo-box, .choice-box { -fx-background-color: ")
                .append(p.surfaceAlt).append("; -fx-border-color: ").append(soft(p.border))
                .append("; -fx-background-radius: ").append(num(radius)).append("px; -fx-border-radius: ")
                .append(num(radius)).append("px; -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".button:hover, .toggle-button:hover { -fx-border-color: ").append(p.accent)
                .append("; -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".button:pressed { -fx-background-color: ").append(alpha(p.surfaceAlt, 0.7)).append("; }\n");
        b.append(".primary-button { -fx-background-color: ").append(p.accent).append("; -fx-text-fill: ")
                .append(onAccentInk(p)).append("; -fx-border-color: transparent; }\n");
        b.append(".ghost-button { -fx-background-color: transparent; -fx-border-color: ").append(p.border)
                .append("; -fx-text-fill: ").append(p.text).append("; -fx-background-radius: ")
                .append(num(radius)).append("px; }\n");
        b.append(".ghost-button:hover { -fx-background-color: ").append(alpha(p.accent, 0.14))
                .append("; -fx-border-color: ").append(p.accent).append("; }\n");
        b.append(".danger-button { -fx-text-fill: ").append(p.danger).append("; -fx-border-color: ")
                .append(alpha(p.danger, 0.45)).append("; }\n");
        b.append(".toggle-button:selected { -fx-background-color: ").append(alpha(p.accent, 0.18))
                .append("; -fx-border-color: ").append(p.accent).append("; }\n");
        b.append(".button:focused, .toggle-button:focused { -fx-border-color: ").append(p.accent).append("; }\n");

        // ---- inputs
        b.append(".text-field, .text-area, .password-field, .spinner { -fx-background-color: ")
                .append(p.bgAlt).append("; -fx-border-color: ").append(p.border)
                .append("; -fx-background-radius: ").append(num(radius)).append("px; -fx-border-radius: ")
                .append(num(radius)).append("px; -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".text-field:focused, .text-area:focused { -fx-border-color: ").append(p.accent).append("; }\n");
        b.append(".text-area .content { -fx-background-color: ").append(p.bgAlt).append("; }\n");
        b.append(".search-field { -fx-background-color: ").append(p.bgAlt).append("; -fx-border-color: ")
                .append(soft(p.border)).append("; -fx-background-radius: ").append(num(radius)).append("px; }\n");
        b.append(".check-box { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".check-box .box { -fx-background-color: ").append(p.bgAlt).append("; -fx-border-color: ")
                .append(p.border).append("; -fx-background-radius: ").append(num(Math.min(radius, 6)))
                .append("px; -fx-border-radius: ").append(num(Math.min(radius, 6))).append("px; }\n");
        b.append(".check-box:selected .mark { -fx-background-color: ").append(p.accent).append("; }\n");
        b.append(".slider .track { -fx-background-color: ").append(alpha(p.surfaceAlt, 0.9)).append("; }\n");
        b.append(".slider .thumb { -fx-background-color: ").append(p.accent).append("; }\n");

        // ---- dropdowns and lists
        b.append(".combo-box .list-cell { -fx-text-fill: ").append(p.text).append("; -fx-background-color: ")
                .append(p.surface).append("; }\n");
        b.append(".combo-box-popup .list-view { -fx-background-color: ").append(p.surface)
                .append("; -fx-border-color: ").append(soft(p.border)).append("; }\n");
        b.append(".combo-box-popup .list-view .list-cell:filled:hover { -fx-background-color: ")
                .append(alpha(p.accent, 0.14)).append("; }\n");
        b.append(".list-view .list-cell { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".list-view .list-cell:filled:selected { -fx-background-color: ").append(alpha(p.accent, 0.2))
                .append("; }\n");

        // ---- context menus
        b.append(".context-menu { -fx-background-color: ").append(p.surfaceAlt).append("; -fx-border-color: ")
                .append(soft(p.border)).append("; -fx-background-radius: ").append(num(radius)).append("px; }\n");
        b.append(".menu-item .label { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".menu-item:focused { -fx-background-color: ").append(alpha(p.accent, 0.18)).append("; }\n");

        // ---- dialogs
        b.append(".dsx-dialog { -fx-background-color: ").append(p.bg).append("; }\n");
        b.append(".dialog-pane { -fx-background-color: ").append(p.surface).append("; -fx-border-color: ")
                .append(soft(p.border)).append("; }\n");
        b.append(".dialog-pane .header-panel { -fx-background-color: ").append(p.surfaceAlt).append("; }\n");
        b.append(".dialog-pane .header-panel .label { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".dialog-pane .content.label { -fx-text-fill: ").append(p.text).append("; }\n");

        // ---- tables
        b.append(".table-view { -fx-background-color: transparent; -fx-border-color: ").append(soft(p.border))
                .append("; -fx-border-radius: ").append(num(radius)).append("px; }\n");
        b.append(".table-view .column-header, .table-view .filler { -fx-background-color: ")
                .append(p.surfaceAlt).append("; -fx-border-color: transparent transparent ")
                .append(soft(p.border)).append(" transparent; }\n");
        b.append(".table-view .column-header .label { -fx-text-fill: ").append(p.textDim).append("; }\n");
        b.append(".table-row-cell { -fx-background-color: transparent; -fx-border-color: transparent transparent ")
                .append(soft(p.border)).append(" transparent; }\n");
        b.append(".table-row-cell:odd { -fx-background-color: ").append(alpha(p.bgAlt, 0.6)).append("; }\n");
        b.append(".table-row-cell:selected { -fx-background-color: ").append(alpha(p.accent, 0.2)).append("; }\n");
        b.append(".table-cell { -fx-text-fill: ").append(p.text).append("; }\n");

        // ---- charts
        b.append(".chart-plot-background { -fx-background-color: ").append(p.bgAlt).append("; }\n");
        b.append(".chart-vertical-grid-lines, .chart-horizontal-grid-lines { -fx-stroke: ")
                .append(soft(p.border)).append("; }\n");
        b.append(".axis { -fx-tick-label-fill: ").append(p.textDim).append("; }\n");
        b.append(".chart-series-line { -fx-stroke: ").append(p.accent).append("; }\n");
        b.append(".default-color0.chart-bar { -fx-bar-fill: ").append(p.accent).append("; }\n");
        b.append(".default-color1.chart-bar { -fx-bar-fill: ").append(p.accent2).append("; }\n");

        // ---- notifications, badges, tooltips
        b.append(".notice-bar { -fx-background-color: ").append(p.surfaceAlt).append("; -fx-border-color: ")
                .append(soft(p.border)).append("; -fx-background-radius: ").append(num(radius)).append("px; }\n");
        b.append(".notice-text { -fx-text-fill: ").append(p.text).append("; }\n");
        b.append(".badge { -fx-background-radius: ").append(num(Math.min(radius, 999))).append("; }\n");
        b.append(".badge-info { -fx-background-color: ").append(alpha(p.accent, 0.16))
                .append("; -fx-text-fill: -dsx-accent-badge-ink; }\n");
        b.append(".badge-ok { -fx-background-color: ").append(alpha(p.success, 0.16))
                .append("; -fx-text-fill: -dsx-success-badge-ink; }\n");
        b.append(".badge-warn { -fx-background-color: ").append(alpha(p.warn, 0.9))
                .append("; -fx-text-fill: ").append(dark ? "#1a1205" : "#241a02").append("; }\n");
        b.append(".badge-bad { -fx-background-color: ").append(alpha(p.danger, 0.9))
                .append("; -fx-text-fill: #ffffff; }\n");
        b.append(".chip { -fx-background-color: ").append(p.surfaceAlt).append("; -fx-text-fill: ")
                .append(p.textDim).append("; -fx-background-radius: ").append(num(radius)).append("px; }\n");
        b.append(".tooltip { -fx-background-color: ").append(p.surfaceAlt).append("; -fx-text-fill: ")
                .append(p.text).append("; -fx-border-color: ").append(soft(p.border))
                .append("; -fx-background-radius: ").append(num(radius)).append("px; }\n");

        // ---- loading, empty and error states
        b.append(".progress-bar > .track { -fx-background-color: ").append(alpha(p.surfaceAlt, 0.9))
                .append("; -fx-background-radius: 999; }\n");
        b.append(".progress-bar > .bar { -fx-background-color: linear-gradient(to right, ").append(p.accent)
                .append(", ").append(p.accent2).append("); -fx-background-radius: 999; }\n");
        b.append(".progress-indicator .indicator { -fx-progress-color: ").append(p.accent).append("; }\n");
        b.append(".empty-state, .empty-title { -fx-text-fill: ").append(p.textDim).append("; }\n");
        b.append(".error-state, .error-text { -fx-text-fill: ").append(p.danger).append("; }\n");
        b.append(".ok { -fx-text-fill: -dsx-success-ink; }\n");
        b.append(".warn { -fx-text-fill: -dsx-warn-ink; }\n");

        // ---- Lisa and the search interface
        b.append(".assistant-bubble { -fx-background-color: ").append(p.surfaceAlt)
                .append("; -fx-background-radius: ").append(num(radius + 2)).append("px; -fx-text-fill: ")
                .append(p.text).append("; }\n");
        b.append(".assistant-bubble-user { -fx-background-color: ").append(alpha(p.accent, 0.18))
                .append("; -fx-background-radius: ").append(num(radius + 2)).append("px; -fx-text-fill: ")
                .append(p.text).append("; }\n");
        b.append(".assistant-input { -fx-background-color: ").append(p.bgAlt).append("; -fx-border-color: ")
                .append(soft(p.border)).append("; }\n");
        b.append(structure(p, dark, heading));
        b.append(extraCss);
        if (dark) b.append(extraDarkCss);
        // the control axis: what a button is, not what colour it is
        switch (controlForm == null ? ControlForm.PILL : controlForm) {
            case CIRCLE_ICON -> b.append(".button { -fx-background-radius: 999; -fx-padding: 7 14 7 14; }\n");
            case PILL -> b.append(".button { -fx-background-radius: 999; }\n");
            case SQUARE_BEVEL -> b.append(".button { -fx-background-radius: 2; -fx-border-radius: 2; -fx-border-width: 1;"
                    + " -fx-border-color: ").append(p.border).append("; }\n");
            case TEXT_UNDERLINE -> b.append(".button { -fx-background-color: transparent; -fx-background-radius: 0;"
                    + " -fx-border-width: 0 0 1 0; -fx-border-color: ").append(p.accent)
                    .append("; -fx-padding: 4 2 4 2; }\n")
                    // The underline is this skin's control shape, but a control that carries a surface or a frame
                    // keeps it: Apply, Preview, Keep and Revert must still read as buttons, not as lines of text.
                    // These rules follow the .button rule above because it would otherwise flatten them.
                    .append(".primary-button { -fx-background-color: ").append(p.accent)
                    .append("; -fx-text-fill: ").append(onAccentInk(p))
                    .append("; -fx-border-width: 0; -fx-padding: 7 14 7 14; }\n")
                    .append(".ghost-button { -fx-background-color: transparent; -fx-border-width: 1; -fx-border-color: ")
                    .append(p.border).append("; -fx-padding: 7 14 7 14; }\n")
                    .append(".danger-button { -fx-border-width: 1; -fx-border-color: ")
                    .append(alpha(p.danger, 0.45)).append("; -fx-padding: 7 14 7 14; }\n");
        }
        // the type axis: which face and scale the interface speaks in
        switch (typeForm == null ? TypeForm.STANDARD : typeForm) {
            case STANDARD -> { }
            case COMPACT_UI -> b.append(".root { -fx-font-size: 11px; }\n.metric-value { -fx-font-size: 19px; }\n"
                    + ".card-title { -fx-font-size: 10px; }\n");
            case EDITORIAL -> b.append(".card-title { -fx-font-family: \"").append(heading)
                    .append("\"; -fx-font-style: italic; -fx-font-size: 13px; }\n"
                    + ".metric-value { -fx-font-size: 27px; -fx-font-style: italic; }\n");
            case TECHNICAL -> b.append(".metric-value, .metric-small, .metric-note, .card-subtitle { -fx-font-family: \"")
                    .append(mono).append("\"; }\n.metric-value { -fx-font-size: 21px; }\n");
            case DISPLAY_HEAVY -> b.append(".metric-value { -fx-font-size: 40px; -fx-font-weight: 800; }\n"
                    + ".card-title { -fx-font-size: 10px; }\n");
        }
        return b.toString();
    }

    /**
     * The ink this skin writes on its accent: white or a near-black, whichever reads better across the whole fill the
     * label sits on. One decision per skin, used by the variable, the button rule and the selected nav item alike, so
     * the three cannot disagree.
     */
    private static String onAccentInk(Palette p) {
        return com.dsx.theme.Theme.onAccent(p.accent, p.accent2);
    }

    /** The rules that give this skin its own construction, as opposed to its colours. */
    private String structure(Palette p, boolean dark, String heading) {
        String onAccent = onAccentInk(p);
        StringBuilder b = new StringBuilder(1024);
        switch (cardStyle) {
            case "flat" -> b.append(".dsx-card, .card { -fx-border-width: 0; -fx-effect: none; }\n");
            case "outline" -> b.append(".dsx-card, .card { -fx-border-width: 1; -fx-border-color: ")
                    .append(soft(p.border)).append("; }\n");
            case "stripe-left" -> b.append(".dsx-card, .card { -fx-border-width: 0 0 0 3; -fx-border-color: ")
                    .append(p.accent).append("; -fx-border-radius: 0; }\n");
            case "stripe-top" -> b.append(".dsx-card, .card { -fx-border-width: 3 0 0 0; -fx-border-color: ")
                    .append(p.accent).append("; }\n");
            case "elevated" -> b.append(".dsx-card, .card { -fx-border-width: 0; -fx-effect: dropshadow(gaussian, ")
                    .append(alpha("#000000", dark ? 0.5 : 0.14)).append(", 26, 0.22, 0, 9); }\n");
            case "glass" -> b.append(".dsx-card, .card { -fx-background-color: ")
                    .append(alpha(p.surfaceAlt, dark ? 0.62 : 0.82)).append("; -fx-border-width: 1; -fx-border-color: ")
                    .append(alpha(p.accent, 0.18)).append("; }\n");
            case "gradient" -> b.append(".dsx-card, .card { -fx-background-color: linear-gradient(to bottom, ")
                    .append(p.surfaceAlt).append(", ").append(p.surface).append("); -fx-border-width: 0; }\n");
            case "ruled" -> b.append(".dsx-card, .card { -fx-border-width: 1 0 0 0; -fx-border-color: ")
                    .append(soft(p.border)).append("; -fx-background-radius: 0; -fx-border-radius: 0; }\n");
            default -> { }
        }
        switch (navStyle) {
            case "block" -> b.append(".nav-btn:selected { -fx-background-color: ").append(p.accent)
                    .append("; -fx-border-color: transparent; -fx-text-fill: ").append(onAccent).append("; }\n")
                    .append(".nav-btn:selected .nav-icon { -fx-text-fill: ").append(onAccent).append("; }\n");
            case "bar-left" -> b.append(".nav-btn:selected { -fx-background-color: transparent; -fx-border-width: 0 0 0 3; ")
                    .append("-fx-border-color: ").append(p.accent).append("; -fx-background-radius: 0; -fx-border-radius: 0; }\n");
            case "outline" -> b.append(".nav-btn:selected { -fx-background-color: transparent; -fx-border-width: 1; ")
                    .append("-fx-border-color: ").append(p.accent).append("; }\n");
            case "bracket" -> b.append(".nav-btn:selected { -fx-background-color: ").append(alpha(p.accent, 0.08))
                    .append("; -fx-border-width: 0 2 0 2; -fx-border-color: ").append(p.accent)
                    .append("; -fx-background-radius: 0; -fx-border-radius: 0; }\n");
            case "gradient" -> b.append(".nav-btn:selected { -fx-background-color: linear-gradient(to right, ")
                    .append(alpha(p.accent, 0.3)).append(", ").append(alpha(p.accent2, 0.14))
                    .append("); -fx-border-color: transparent; }\n");
            case "inset" -> b.append(".nav-btn:selected { -fx-background-color: ").append(alpha(p.surfaceAlt, 0.95))
                    .append("; -fx-border-color: ").append(soft(p.border)).append("; -fx-background-insets: 0 7 0 7; }\n");
            default -> b.append(".nav-btn:selected { -fx-background-color: ").append(alpha(p.accent, 0.16))
                    .append("; -fx-border-color: ").append(p.accent).append("; }\n");
        }
        switch (headerStyle) {
            case "rule" -> b.append(".section-title { -fx-border-width: 0 0 1 0; -fx-border-color: ")
                    .append(alpha(p.accent, 0.55)).append("; -fx-padding: 0 0 6 0; }\n");
            case "double-rule" -> b.append(".section-title { -fx-border-width: 0 0 3 0; -fx-border-color: ")
                    .append(p.accent).append("; -fx-padding: 0 0 8 0; }\n");
            case "eyebrow" -> b.append(".eyebrow { -fx-font-size: 10.5px; }\n")
                    .append(".section-title { -fx-font-family: \"").append(heading).append("\"; }\n");
            default -> { }
        }
        switch (heroStyle) {
            case "gradient" -> b.append(".hero { -fx-background-color: linear-gradient(to bottom right, ")
                    .append(p.surfaceAlt).append(", ").append(p.bg).append("); }\n");
            case "bordered" -> b.append(".hero { -fx-border-width: 1; -fx-border-color: ")
                    .append(alpha(p.accent, 0.28)).append("; -fx-border-radius: ").append(num(radius + 2)).append("px; }\n");
            case "inset" -> b.append(".hero { -fx-background-color: ").append(p.bgAlt)
                    .append("; -fx-border-width: 1; -fx-border-color: ").append(soft(p.border)).append("; }\n");
            default -> { }
        }
        return b.toString();
    }

    /** The real size of this skin as it ships: the stylesheet it generates, in bytes, with no invented figures. */
    public int packageBytes() { return toCss(darkByDefault).getBytes(StandardCharsets.UTF_8).length; }

    public String packageSize() {
        int n = packageBytes();
        return (n < 1024) ? n + " B" : (Math.round(n / 102.4) / 10.0) + " KB";
    }

    @Override public String toString() { return name; }

    // ---------------------------------------------------------------- helpers

    private static final Set<String> INSTALLED = new LinkedHashSet<>();
    private static boolean probed;

    /** The first family in a stack that this machine really has, so a stack works on Windows and on Linux. */
    private static String pick(String stack) {
        if (stack == null || stack.isBlank()) return "Segoe UI";
        String[] parts = stack.split(",");
        String first = parts[0].trim();
        if (!probed) {
            probed = true;
            try { INSTALLED.addAll(Font.getFamilies()); } catch (Throwable ignored) { /* no toolkit: keep the first */ }
        }
        for (String p : parts) {
            String t = p.trim();
            if (INSTALLED.contains(t)) return t;
        }
        return first;
    }

    private static String num(double v) { return String.valueOf(Math.round(v * 100.0) / 100.0); }

    /**
     * The floor a dimmed ink is held to. WCAG asks for 4.5:1 for body text; a rendered glyph cluster measures a little
     * lighter than its declared colour once it is anti-aliased against the ground, so the declared value is kept a
     * step above the floor rather than resting on it. The measured sweep is the authority on whether the step is
     * enough; this constant is what the stylesheet is built from.
     */
    public static final double DIM_FLOOR = 5.0;

    /**
     * The same ink, moved toward black or white until it clears {@code floor} against every ground it is used on.
     * A ground that cannot be read is skipped rather than treated as a pass.
     */
    static String floorInk(String ink, double floor, String... grounds) {
        if (ink == null || ink.length() != 7 || ink.charAt(0) != '#') return ink;
        String out = ink;
        for (String g : grounds) {
            if (g == null || g.length() != 7 || g.charAt(0) != '#') continue;
            out = against(out, g, floor);
        }
        return out;
    }

    private static String against(String ink, String ground, double floor) {
        if (Theme.contrast(ink, ground) >= floor) return ink;
        // A light ground pushes the ink down, a dark one pushes it up. Read from the ground's own contrast against
        // black and white, which is the same comparison luminance would make without exposing another class's maths.
        boolean towardBlack = Theme.contrast(ground, "#000000") > Theme.contrast(ground, "#ffffff");
        for (int i = 1; i <= 100; i++) {
            String candidate = mix(ink, towardBlack ? "#000000" : "#ffffff", i / 100.0);
            if (Theme.contrast(candidate, ground) >= floor) return candidate;
        }
        return towardBlack ? "#000000" : "#ffffff";
    }

    private static String mix(String a, String b, double t) {
        StringBuilder sb = new StringBuilder(7).append('#');
        for (int i = 1; i <= 5; i += 2) {
            int ca = Integer.parseInt(a.substring(i, i + 2), 16);
            int cb = Integer.parseInt(b.substring(i, i + 2), 16);
            int v = (int) Math.round(ca + (cb - ca) * t);
            sb.append(String.format("%02x", Math.max(0, Math.min(255, v))));
        }
        return sb.toString();
    }

    static String alpha(String hex, double a) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (h.length() != 6) return hex;
        int r = Integer.parseInt(h.substring(0, 2), 16);
        int g = Integer.parseInt(h.substring(2, 4), 16);
        int b = Integer.parseInt(h.substring(4, 6), 16);
        return "rgba(" + r + "," + g + "," + b + "," + (Math.round(a * 100.0) / 100.0) + ")";
    }

    static String soft(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (h.length() != 6) return hex;
        int r = Integer.parseInt(h.substring(0, 2), 16);
        int g = Integer.parseInt(h.substring(2, 4), 16);
        int b = Integer.parseInt(h.substring(4, 6), 16);
        return "rgba(" + r + "," + g + "," + b + ",0.55)";
    }

    // ------------------------------------------------- readable text on a surface

    /** #rrggbb as three 0-255 channels, or null when the value is not a plain six-digit hex colour. */
    private static double[] rgb(String hex) {
        if (hex == null) return null;
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (h.length() != 6) return null;
        try {
            return new double[]{Integer.parseInt(h.substring(0, 2), 16),
                    Integer.parseInt(h.substring(2, 4), 16),
                    Integer.parseInt(h.substring(4, 6), 16)};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double channel(double v) {
        double x = v / 255.0;
        return x <= 0.04045 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4);
    }

    private static double luminance(double[] c) {
        return 0.2126 * channel(c[0]) + 0.7152 * channel(c[1]) + 0.0722 * channel(c[2]);
    }

    /** WCAG 2.x contrast ratio between two colours, 1.0 to 21.0. */
    static double contrast(double[] a, double[] b) {
        double la = luminance(a), lb = luminance(b);
        return la > lb ? (la + 0.05) / (lb + 0.05) : (lb + 0.05) / (la + 0.05);
    }

    private static double[] toHsl(double[] c) {
        double r = c[0] / 255, g = c[1] / 255, b = c[2] / 255;
        double max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        double l = (max + min) / 2, h = 0, sat = 0;
        if (max != min) {
            double d = max - min;
            sat = l > 0.5 ? d / (2 - max - min) : d / (max + min);
            if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
            else if (max == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            h /= 6;
        }
        return new double[]{h, sat, l};
    }

    private static double[] fromHsl(double h, double sat, double l) {
        double r, g, b;
        if (sat == 0) {
            r = g = b = l;
        } else {
            double q = l < 0.5 ? l * (1 + sat) : l + sat - l * sat;
            double p = 2 * l - q;
            r = hueToRgb(p, q, h + 1.0 / 3);
            g = hueToRgb(p, q, h);
            b = hueToRgb(p, q, h - 1.0 / 3);
        }
        return new double[]{r * 255, g * 255, b * 255};
    }

    private static double hueToRgb(double p, double q, double t) {
        if (t < 0) t += 1;
        if (t > 1) t -= 1;
        if (t < 1.0 / 6) return p + (q - p) * 6 * t;
        if (t < 0.5) return q;
        if (t < 2.0 / 3) return p + (q - p) * (2.0 / 3 - t) * 6;
        return p;
    }

    /** #rrggbb from three channels, built by hand so no locale can change the digits. */
    private static String hexOf(double[] c) {
        StringBuilder b = new StringBuilder("#");
        for (double v : c) {
            int i = (int) Math.round(v);
            if (i < 0) i = 0;
            if (i > 255) i = 255;
            String h = Integer.toHexString(i);
            if (h.length() < 2) b.append('0');
            b.append(h);
        }
        return b.toString();
    }

    /** One colour laid over another at an opacity, the way the stylesheet's rgba() rules stack. */
    static String blend(String fg, double a, String bg) {
        double[] f = rgb(fg), b = rgb(bg);
        if (f == null || b == null) return bg;
        return hexOf(new double[]{f[0] * a + b[0] * (1 - a), f[1] * a + b[1] * (1 - a), f[2] * a + b[2] * (1 - a)});
    }

    /**
     * The same colour, readable on the surfaces it is drawn on.
     *
     * A colour that already reaches 3:1 against every surface it sits on is returned untouched, so a skin whose
     * text is fine keeps exactly the value its author set. Below that, the hue and the saturation are kept and only
     * the lightness moves - the shorter way, and only as far as it takes to reach 4.5:1 (4.6 is the internal target
     * so that rounding to 8-bit hex cannot land back under it). The skin's accent, its surfaces, its fills, borders,
     * gradients and glows are never touched: this exists for text a person could not read, not to restyle the skin.
     */
    static String ink(String colour, String... surfaces) {
        double[] c = rgb(colour);
        if (c == null || surfaces.length == 0) return colour;
        double[][] backs = new double[surfaces.length][];
        for (int i = 0; i < surfaces.length; i++) {
            backs[i] = rgb(surfaces[i]);
            if (backs[i] == null) return colour;
        }
        boolean readable = true;
        for (double[] b : backs) if (contrast(c, b) < 3.0) readable = false;
        if (readable) return colour;
        double[] hsl = toHsl(c);
        String best = null;
        double bestStep = 2.0;
        for (int dir = -1; dir <= 1; dir += 2) {
            for (double l = hsl[2] + dir * 0.002; l >= 0.0 && l <= 1.0; l += dir * 0.002) {
                double[] cand = fromHsl(hsl[0], hsl[1], l);
                boolean ok = true;
                for (double[] b : backs) if (contrast(cand, b) < 4.6) ok = false;
                if (ok) {
                    double step = Math.abs(l - hsl[2]);
                    if (step < bestStep) { bestStep = step; best = hexOf(cand); }
                    break;
                }
            }
        }
        return best == null ? colour : best;
    }


    // ---------------------------------------------------------------- builder

    public static final class Builder {
        private final String id; private final int number; private final String name; private final String nameAr;
        private String tagline = "", description = "", visualIdentity = "", appearanceModes = "Dark only",
                requiredAssets = "None - the whole identity is drawn by its stylesheet",
                optionalAssets = "None", dependencies = "None",
                compatibility = "RYXO 2.5.3.1 Infinity - Linux and Windows",
                installNote = "Built in. Choose it in the Skin Library or in Settings > Appearance.";
        private boolean dark = true;
        private Palette darkPalette, lightPalette;
        private String fontStack = "Segoe UI, Carlito, DejaVu Sans",
                headingStack = "Segoe UI Semibold, Carlito, DejaVu Sans",
                monoStack = "Consolas, DejaVu Sans Mono";
        private double fontSize = 13, titleSize = 22, radius = 10, glow = 0.25, pad = 16;
        private int motionMs = 160;
        private String cardStyle = "outline", navStyle = "pill", headerStyle = "plain", heroStyle = "plain";
        private String extraCss = "";
        private String extraDarkCss = "";
        private CardForm cardForm = CardForm.ROUNDED;
        private MetricForm metricForm = MetricForm.BAR;
        private ControlForm controlForm = ControlForm.PILL;
        private TypeForm typeForm = TypeForm.STANDARD;
        private LayoutForm layoutForm = LayoutForm.SINGLE_COLUMN;

        public Builder(String id, int number, String name, String nameAr) {
            this.id = id; this.number = number; this.name = name; this.nameAr = nameAr;
        }

        public Builder tagline(String v) { tagline = v; return this; }
        public Builder description(String v) { description = v; return this; }
        public Builder identity(String v) { visualIdentity = v; return this; }
        public Builder modes(String v) { appearanceModes = v; return this; }
        public Builder assets(String required, String optional) { requiredAssets = required; optionalAssets = optional; return this; }
        public Builder dependencies(String v) { dependencies = v; return this; }
        public Builder compatibility(String v) { compatibility = v; return this; }
        public Builder install(String v) { installNote = v; return this; }
        public Builder dark(Palette p) { darkPalette = p; return this; }
        public Builder light(Palette p) { lightPalette = p; return this; }
        public Builder defaultMode(boolean darkMode) { dark = darkMode; return this; }
        public Builder fonts(String body, String heading, String mono) {
            fontStack = body; headingStack = heading; monoStack = mono; return this;
        }
        public Builder type(double size, double title) { fontSize = size; titleSize = title; return this; }
        public Builder shape(double radiusPx, double glowAmount, double padding) {
            radius = radiusPx; glow = glowAmount; pad = padding; return this;
        }
        public Builder motion(int ms) { motionMs = ms; return this; }

        /** card geometry, navigation indicator, header treatment and hero treatment, in that order */
        public Builder structure(String card, String nav, String header, String hero) {
            cardStyle = card; navStyle = nav; headerStyle = header; heroStyle = hero; return this;
        }
        public Builder extra(String css) { extraCss = css; return this; }

        /** Rules for the night mode only, appended after extra(): the surfaces that differ from the light mode's. */
        public Builder extraDark(String css) { extraDarkCss = css; return this; }

        /** The five structural axes: card form, metric form, control form, type form, layout form. */
        public Builder forms(CardForm card, MetricForm metric, ControlForm control, TypeForm type, LayoutForm layout) {
            cardForm = card; metricForm = metric; controlForm = control; typeForm = type; layoutForm = layout;
            return this;
        }

        public AppSkin build() {
            if (darkPalette == null) throw new IllegalStateException("skin " + id + " has no palette");
            return new AppSkin(this);
        }
    }

    /** A palette with the same three state colours most identities share. */
    public static Palette palette(String bg, String bgAlt, String surface, String surfaceAlt, String border,
                                 String text, String textDim, String accent, String accent2) {
        return new Palette(bg, bgAlt, surface, surfaceAlt, border, text, textDim, accent, accent2,
                "#2ecc71", "#f0a52a", "#e5484d");
    }

    public static Palette palette(String bg, String bgAlt, String surface, String surfaceAlt, String border,
                                 String text, String textDim, String accent, String accent2,
                                 String success, String warn, String danger) {
        return new Palette(bg, bgAlt, surface, surfaceAlt, border, text, textDim, accent, accent2,
                success, warn, danger);
    }
}
