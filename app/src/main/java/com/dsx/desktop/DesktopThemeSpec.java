package com.dsx.desktop;

import java.util.List;

/**
 * One desktop theme as the desktop experience layer needs it.
 *
 * The palette is only one of the things that makes a theme: the clock style, the clock's format and typeface, the
 * dock, the widget layout, the visualizer and the wallpaper recipe are each chosen per theme, so two themes that
 * share a colour family still build a different desktop. The name, the Arabic name and the description are the
 * owner's own text, kept verbatim.
 */
public final class DesktopThemeSpec {

    public enum Category {
        SCI_FI, CYBERPUNK, GAMING, MINIMAL, GLASS, PRODUCTIVITY, TECHNICAL, ANIME, NATURE, ARCHITECTURE, OTHER
    }

    /** How the clock is drawn. */
    public enum ClockStyle {
        RING_ASTRONOMICAL, BILLBOARD_VERTICAL, ANALOG_BOTANICAL, SEGMENTED_LAYERED, CIRCULAR_METALLIC,
        INSTRUMENT_DIAL, DASHBOARD_RACING, ANALOG_SERIF, PRESSURE_GAUGE, PIXEL_DIGITAL, MONO_MINIMAL,
        TYPO_DELICATE, SEGMENTED_INDUSTRIAL, ROUNDED_SOFT, TACTICAL_DIGITAL, ORNATE_CELESTIAL, TYPO_PRECISE,
        STORM_DIGITAL, ANALOG_WOODEN, FLIGHT_STATUS, SUNLIT_TYPO, ANTIQUE_SERIF, SEGMENTED_ELECTRONIC,
        IMPERIAL_RING, THIN_ATMOSPHERIC, TRADITIONAL_BOLD, GLASS_LAYERED, NATURAL_GEOMETRIC, PHANTOM_THIN,
        SIGNATURE_RING, ORBITAL_RING, TIMELINE_DUAL, REACTOR_RING, SPHERE_HOLO, ARCHIVE_PLAIN, NORDIC_SIMPLE,
        GRID_STRICT, VERTICAL_BAND, PRISM_SPLIT, PEARL_SOFT
    }

    public enum DockStyle {
        FLOATING_GLASS_METAL, TRANSIT_STRIP, BOTANICAL_SOFT, TECHNICAL_COMPACT, LUXURY_METAL, FROSTED_CLEAN,
        PERFORMANCE_BOLD, WOODEN_LABELLED, UNDERWATER_FLOAT, ARCADE_PIXEL, NEARLY_INVISIBLE, DELICATE_PINK,
        HEAVY_RECTANGULAR, PILL_SOFT, OPERATIONS_COMPACT, GLASS_GOLD, PRODUCTIVITY_COMPACT, DARK_ELECTRIC,
        WOODEN_COMPACT, STREAMLINED_LUMINOUS, BRIGHT_TRANSLUCENT, WOODEN_REFINED, NARROW_ELECTRONIC,
        DARK_METAL_GOLD, SUBTLE_FLOAT, COMPACT_DARK_CRIMSON, GLASS_REFLECTIVE, GREEN_ACCENTED, DISCREET_REVEAL,
        SIGNATURE_RYXO, TRANSPARENT_BOTTOM, EDGE_RAIL, DOCK_TILTED, MINIMAL_LINE
    }

    public enum WidgetLayout {
        EDGE_PANELS, TOP_BAR_CLUSTER, LEFT_COLUMN, CENTER_ORBIT, CORNER_CLUSTER, GRID_PANELS, TWO_PANEL,
        BOTTOM_STRIP, DASHBOARD_SPLIT, RING_AROUND_CLOCK, ASYMMETRIC, SIDE_RAIL
    }

    public enum VisualizerStyle {
        ORBITAL_RINGS, EQUALIZER_BARS, PLANT_WAVES, SPECTRUM_TRACES, SOLAR_RAYS, CRYSTAL_BARS, TELEMETRY_BARS,
        AMBER_WAVE, FLUID_WAVE, PIXEL_BARS, THIN_LINE, PETAL_WAVE, MECHANICAL_BARS, PASTEL_CURVES, TACTICAL_TRACE,
        LUMINOUS_BOTANICAL, STUDIO_SPECTRUM, LIGHTNING_WAVE, WARM_PULSE, SPATIAL_WAVE, COASTAL_WAVE, HI_FI_BARS,
        CIRCUIT_SPECTRUM, CIRCULAR_RINGS, MIST_WAVE, CRIMSON_STROKES, CRYSTAL_STRUCTURE, GREEN_FLOW,
        LUMINOUS_PARTICLES, SIGNATURE_RYXO
    }

    /** Transition speed. STATIC honours a reduced-motion setting. */
    public enum Motion { CALM, STANDARD, QUICK, STATIC }

    /**
     * What a deep theme changes beyond its palette. NONE for the 275 catalogue themes, which restyle the desktop
     * through the palette, clock, dock, layout, visualiser, scene and typefaces alone.
     */
    public enum Deep { NONE, ANIMATED, ARABIC, EDGE, INTERIOR }

    /**
     * The background composition the build-time generator draws. Each recipe is a different scene, not a different
     * tint of the same scene.
     */
    public enum Scene {
        CITY_SKYLINE, CITY_NEON_DENSE, CITY_RAIN_REFLECT, CITY_ALLEY, CITY_BOULEVARD, CITY_UNDERGROUND,
        SPACE_STARFIELD, SPACE_ORBIT, SPACE_BLACKHOLE, SPACE_NEBULA, SPACE_TUNNEL, SPACE_ECLIPSE,
        LAB_REACTOR, LAB_GRID, NETWORK_NODES, CIRCUIT_TRACES, GLITCH_BANDS,
        GEOMETRIC_PANELS, GEOMETRIC_RINGS, GEOMETRIC_LINES, GEOMETRIC_SOFT,
        MINIMAL_PLAIN, MINIMAL_HORIZON, ARCHITECTURE_CONCRETE, ARCHITECTURE_GLASS, WOOD_INTERIOR,
        GLASS_LAYERS, GLASS_PRISM, GLASS_AURORA, METAL_BRUSHED, PIXEL_ART, ARENA_STAGE, SPEED_LINES,
        GRID_FLOOR, CRYSTAL, CLOUD_SKY, SOFT_SHAPES, PAPER_DESK, STUDIO_DARK, SCHEMATIC, TELEMETRY_WALL,
        SAKURA_DUSK, MOONLIT_LAND, ANIME_CASTLE, MANGA_PANELS, SEASIDE_DAY,
        INFERNO_HEAT, IDOL_STAGE, DIAGNOSTIC_WALL, REACTOR_VAULT,
        FOREST_WHISPER, OCEAN_DEPTH, MOUNTAIN_DAWN, DESERT_MIRAGE, ARCTIC_SILENCE,
        TROPICAL_ESCAPE, RAINFOREST_LIFE, AUTUMN_LEAVES, WINTER_CABIN, SAKURA_GARDEN,
        GRADIENT_ZONES, MARBLE_VEINS, SPECTRUM_WAVE, LOW_POLY, OPTICAL_ART,
        MORPH_CLOUDS, MONOLITH_BLOCKS, FLOATING_GEOMETRY, PIXEL_FUSION, SPECTRUM_PANELS,
        SIGNATURE_X, DARK_MATTER, ELEMENTAL_QUADRANTS, FLOATING_GARDEN, LIBRARY_SHELVES,
        PORTAL_GATE, BLUE_HAZE, IRON_STRUCTURE, SOLAR_SYSTEM,
        BLACKOUT_VOID, UNDERWATER_GLASS, EMBERFALL, AURORA_MOUNTAIN, GOTHIC_CATHEDRAL,
        FLOATING_ISLANDS, SOLAR_FLARE, ANCIENT_FUTURE, DIMENSION_PORTALS, ETERNAL_NEXUS,
        VERTICAL_CITY, BRUTALIST_FORMS, COASTAL_CITY, QUANTUM_LAB, OBSERVATORY_DOME,
        MOLECULAR_LATTICE, COCKPIT_INSTRUMENTS, RAILWAY_PLATFORM, ENGINE_MECHANISM, BOREAL_SKY,
        MASHRABIYA_LIGHT, GIRIH_CONSTELLATION, NASKH_MANUSCRIPT, KUFIC_HORIZON, ANDALUSIAN_ARCH, MUQARNAS_DUSK;

        /** Where this scene's own artwork owns the surface. See {@link Artwork}. */
        public Artwork artwork() {
            return switch (this) {
                // A city, a landscape or an interior builds its picture on the ground, so the lower part of the surface
                // is the scene's own and the readings keep to the open sky above it.
                case CITY_SKYLINE, CITY_NEON_DENSE, CITY_RAIN_REFLECT, CITY_ALLEY, CITY_BOULEVARD,
                     CITY_UNDERGROUND, VERTICAL_CITY, COASTAL_CITY, RAILWAY_PLATFORM, ARENA_STAGE,
                     ARCHITECTURE_CONCRETE, ARCHITECTURE_GLASS, IRON_STRUCTURE, GOTHIC_CATHEDRAL,
                     WOOD_INTERIOR, STUDIO_DARK, PAPER_DESK, LIBRARY_SHELVES, WINTER_CABIN,
                     FOREST_WHISPER, OCEAN_DEPTH, MOUNTAIN_DAWN, DESERT_MIRAGE, ARCTIC_SILENCE,
                     TROPICAL_ESCAPE, RAINFOREST_LIFE, AUTUMN_LEAVES, SAKURA_GARDEN, SEASIDE_DAY,
                     MOONLIT_LAND, ANIME_CASTLE, SAKURA_DUSK, BOREAL_SKY, AURORA_MOUNTAIN,
                     FLOATING_ISLANDS, FLOATING_GARDEN, LOW_POLY, EMBERFALL, UNDERWATER_GLASS,
                     BRUTALIST_FORMS -> new Artwork(0, 0.58, 1, 1);
                // A disc, a ring or a single lit form in the middle of the frame: the middle is the picture.
                case SPACE_BLACKHOLE, SPACE_ORBIT, SPACE_TUNNEL, SPACE_ECLIPSE, SPACE_NEBULA,
                     LAB_REACTOR, GEOMETRIC_RINGS, PORTAL_GATE, DIMENSION_PORTALS, ETERNAL_NEXUS,
                     SOLAR_SYSTEM, OBSERVATORY_DOME, MASHRABIYA_LIGHT, GIRIH_CONSTELLATION,
                     NASKH_MANUSCRIPT, ANDALUSIAN_ARCH, MUQARNAS_DUSK, SIGNATURE_X, MONOLITH_BLOCKS,
                     OPTICAL_ART, SPECTRUM_WAVE, QUANTUM_LAB, MOLECULAR_LATTICE, DARK_MATTER,
                     ELEMENTAL_QUADRANTS -> new Artwork(0.24, 0.22, 0.76, 0.78);
                // A line drawn across the frame: the horizon keeps its own strip and the readings sit above or below.
                case MINIMAL_HORIZON, GRID_FLOOR, SPEED_LINES, GLITCH_BANDS, KUFIC_HORIZON,
                     SPECTRUM_PANELS, ANCIENT_FUTURE -> new Artwork(0, 0.44, 1, 0.62);
                default -> Artwork.NONE;
            };
        }
    }

    /**
     * Where a scene's own artwork owns the surface, as fractions of the window.
     *
     * <p>The composition may not put a reading here. A scene is a picture - a skyline fills the lower half, a black
     * hole owns the middle, a horizon cuts across the width - and a dial laid over a skyline or a date across a black
     * hole reads as an accident rather than as an arrangement. Every scene declares its own region instead of all of
     * them sharing one rule, because a starfield owns nothing worth protecting and a city owns its whole lower half.
     * A scene that owns nothing declares {@link #NONE} and readings may sit anywhere on it.
     */
    public record Artwork(double x0, double y0, double x1, double y1) {
        public static final Artwork NONE = new Artwork(0, 0, 0, 0);

        public boolean isEmpty() {
            return x1 <= x0 || y1 <= y0;
        }
    }

    /** A desktop widget. Every one of these reads a real source or says it has none. */
    public enum Widget {
        CLOCK("Clock"), DATE("Date"), WEATHER("Weather"), CALENDAR("Calendar"), TASKS("Tasks"), NOTES("Notes"),
        CPU("CPU"), GPU("GPU"), RAM("RAM"), STORAGE("Storage"), NETWORK("Network"), TEMPERATURE("Temperature"),
        MEDIA("Media"), MOON_PHASE("Moon phase"), STAR_MAP("Star map"), SUN_POSITION("Sun position"),
        QUICK_INFO("Quick info");

        /** The word a person reads. The constant's name is an identifier and read as English on an Arabic page. */
        public final String label;

        Widget(String label) { this.label = label; }

        public String label() { return label; }
    }

    public final int number;
    public final String nameEn;
    public final String nameAr;
    public final String description;
    public final Category category;
    public final String background;
    public final String panel;
    public final String accent;
    public final String accentAlt;
    public final String text;
    public final ClockStyle clock;
    public final String clockFormat;
    public final DockStyle dock;
    public final WidgetLayout layout;
    public final List<Widget> widgets;
    public final VisualizerStyle visualizer;
    public final Motion motion;
    public final Scene scene;
    public final int sceneSeed;
    public final String displayFont;
    public final String bodyFont;
    /**
     * Interface language this theme carries, or null for "leave the interface as it is". The three
     * Arabic-interface themes set "ar": switching to one switches the whole interface to Arabic and mirrors the
     * desktop, because an Arabic-interface theme whose interface is still English is not that theme.
     */
    public final String uiLanguage;
    /** The mechanism this theme carries beyond its palette, and which of that mechanism's styles it uses. */
    public final Deep deep;
    public final String deepStyle;

    private DesktopThemeSpec(Builder b) {
        this.number = b.number;
        this.nameEn = b.nameEn;
        this.nameAr = b.nameAr;
        this.description = b.description;
        this.category = b.category;
        this.background = b.background;
        this.panel = b.panel;
        this.accent = b.accent;
        this.accentAlt = b.accentAlt;
        this.text = b.text;
        this.clock = b.clock;
        this.clockFormat = b.clockFormat;
        this.dock = b.dock;
        this.layout = b.layout;
        this.widgets = List.copyOf(b.widgets);
        this.visualizer = b.visualizer;
        this.motion = b.motion;
        this.scene = b.scene;
        this.sceneSeed = b.sceneSeed;
        this.displayFont = b.displayFont;
        this.bodyFont = b.bodyFont;
        this.uiLanguage = b.uiLanguage;
        this.deep = b.deep;
        this.deepStyle = b.deepStyle;
        if (nameEn == null || nameEn.isBlank()) throw new IllegalArgumentException("theme " + number + " has no English name");
        if (nameAr == null || nameAr.isBlank()) throw new IllegalArgumentException("theme " + number + " has no Arabic name");
        if (widgets.isEmpty()) throw new IllegalArgumentException("theme " + number + " defines no widgets");
    }

    /**
     * This theme's palette with another theme's look: the clock style, format and typefaces, the dock style, the widget
     * set and layout, and the visualiser. That is what "take the clock from theme 07" means - the element is drawn the
     * way that theme draws it, on this desktop's own colours.
     */
    public DesktopThemeSpec withLook(DesktopThemeSpec other) {
        if (other == null) return this;
        return new DesktopThemeSpec(builder(number, nameEn, nameAr)
                .description(description).category(category)
                .palette(background, panel, accent, accentAlt, text)
                .clock(other.clock, other.clockFormat).dock(other.dock).layout(other.layout)
                .widgets(other.widgets.toArray(new Widget[0]))
                .visualizer(other.visualizer).motion(motion).scene(scene, sceneSeed)
                .fonts(other.displayFont, other.bodyFont).deep(deep, deepStyle));
    }

    /** The same theme with another clock style and format, everything else kept: what the shape assignment needs. */
    public DesktopThemeSpec withClock(ClockStyle style, String format) {
        Builder b = builder(number, nameEn, nameAr)
                .description(description).category(category).palette(background, panel, accent, accentAlt, text)
                .clock(style, format == null ? clockFormat : format).dock(dock).layout(layout)
                .widgets(widgets.toArray(new Widget[0]))
                .visualizer(visualizer).motion(motion).scene(scene, sceneSeed)
                .fonts(displayFont, bodyFont).deep(deep, deepStyle);
        if (uiLanguage != null) b.language(uiLanguage);
        return new DesktopThemeSpec(b);
    }

    /** The same theme with a different accent, for an element that carries a colour of its own. */
    public DesktopThemeSpec withAccent(String accent) {
        Builder b = builder(number, nameEn, nameAr)
                .description(description).category(category).palette(background, panel, accent, accentAlt, text)
                .clock(clock, clockFormat).dock(dock).layout(layout).widgets(widgets.toArray(new Widget[0]))
                .visualizer(visualizer).motion(motion).scene(scene, sceneSeed)
                .fonts(displayFont, bodyFont).deep(deep, deepStyle);
        if (uiLanguage != null) b.language(uiLanguage);
        return new DesktopThemeSpec(b);
    }

    /** "01", the number the catalogue and the owner use. */
    public String key() { return String.format("%02d", number); }

    public boolean has(Widget w) { return widgets.contains(w); }

    public static Builder builder(int number, String nameEn, String nameAr) {
        return new Builder(number, nameEn, nameAr);
    }

    public static final class Builder {
        private final int number;
        private final String nameEn;
        private final String nameAr;
        private String description = "";
        private Category category = Category.OTHER;
        private String background = "#0A0A0A";
        private String panel = "#161616";
        private String accent = "#5B8DEF";
        private String accentAlt = "#8A8FA3";
        private String text = "#F2F2F2";
        private ClockStyle clock = ClockStyle.MONO_MINIMAL;
        private String clockFormat = "HH:mm";
        private DockStyle dock = DockStyle.SUBTLE_FLOAT;
        private WidgetLayout layout = WidgetLayout.EDGE_PANELS;
        private List<Widget> widgets = List.of(Widget.CLOCK, Widget.DATE);
        private VisualizerStyle visualizer = VisualizerStyle.THIN_LINE;
        private Motion motion = Motion.STANDARD;
        private Scene scene = Scene.MINIMAL_PLAIN;
        private int sceneSeed = 1;
        private String displayFont = "sans";
        private String bodyFont = "sans";
        private String uiLanguage;
        private Deep deep = Deep.NONE;
        private String deepStyle = "";

        private Builder(int number, String nameEn, String nameAr) {
            this.number = number;
            this.nameEn = nameEn;
            this.nameAr = nameAr;
        }

        public Builder description(String v) { this.description = v; return this; }
        /** Language code this theme carries into the interface (see {@link #uiLanguage}). */
        public Builder language(String code) { this.uiLanguage = code; return this; }
        public Builder category(Category v) { this.category = v; return this; }
        public Builder palette(String bg, String panel, String accent, String accentAlt, String text) {
            this.background = bg; this.panel = panel; this.accent = accent; this.accentAlt = accentAlt; this.text = text;
            return this;
        }
        public Builder clock(ClockStyle v, String format) { this.clock = v; this.clockFormat = format; return this; }
        public Builder dock(DockStyle v) { this.dock = v; return this; }
        public Builder layout(WidgetLayout v) { this.layout = v; return this; }
        public Builder widgets(Widget... v) { this.widgets = List.of(v); return this; }
        public Builder visualizer(VisualizerStyle v) { this.visualizer = v; return this; }
        public Builder motion(Motion v) { this.motion = v; return this; }
        public Builder scene(Scene v, int seed) { this.scene = v; this.sceneSeed = seed; return this; }
        /** Declares the mechanism this theme carries, and the style within it. */
        public Builder deep(Deep kind, String style) {
            this.deep = kind == null ? Deep.NONE : kind;
            this.deepStyle = style == null ? "" : style;
            return this;
        }
        public Builder fonts(String display, String body) { this.displayFont = display; this.bodyFont = body; return this; }
        public DesktopThemeSpec build() { return new DesktopThemeSpec(this); }
    }
}
