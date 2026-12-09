package com.dsx.desktop;

import java.util.List;

/**
 * The deep themes: numbers 276 to 300, the tail of the 300.
 *
 * <p>Their names, Arabic names and descriptions are written here, by this build, not by the owner: his catalogue
 * ends before this range, and nothing in this file should be read as his text. What makes them deep is not their
 * palette but the mechanism each one carries, declared in {@link DesktopThemeSpec.Deep}:
 *
 * <ul>
 *   <li>ANIMATED - the wallpaper is drawn live and moves.</li>
 *   <li>ARABIC - the wallpaper is composed with Arabic letterforms and geometry, and the interface follows.</li>
 *   <li>EDGE - the chrome of windows and cards is reshaped, not repainted.</li>
 *   <li>INTERIOR - the inside of the application is restyled.</li>
 * </ul>
 */
public final class DesktopThemesDeep {

    private DesktopThemesDeep() { }

    /** The eight animated themes, 276 to 283. */
    public static final List<DesktopThemeSpec> ANIMATED = List.of(
            DesktopThemeSpec.builder(276, "Aurora Drift", "الشفق القطبي الزاحف")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#060B18", "#0C1730", "#4ADE80", "#22D3EE", "#EAF7F0")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.AURORA_MOUNTAIN, 27601)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "aurora")
                    .description("Curtains of polar light that actually move: five bands of green and cyan drift across "
                            + "the desktop at different speeds, over a slow field of twinkling stars.")
                    .build(),

            DesktopThemeSpec.builder(277, "Starfield Warp", "حقل النجوم المتسارع")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#03040C", "#0A0F26", "#A5B4FC", "#F472B6", "#F5F3FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.STAR_MAP, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SPACE_STARFIELD, 27702)
                    .fonts("sans", "mono")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "starfield")
                    .description("Two hundred and twenty stars fly toward you and leave streaks that lengthen as they "
                            + "pass, so the desktop reads as forward motion rather than a picture of space.")
                    .build(),

            DesktopThemeSpec.builder(278, "Rainlit Alley", "زقاق المطر المضيء")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#07030F", "#150A24", "#F0ABFC", "#38BDF8", "#F8F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_RAIN_REFLECT, 27803)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "rain")
                    .description("A hundred and fifty streaks of lit rain fall at their own speeds and angles, over a "
                            + "wet sheen that grows at the bottom of the desktop.")
                    .build(),

            DesktopThemeSpec.builder(279, "Ember Rise", "الجمر الصاعد")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#120704", "#221008", "#FB923C", "#FDE68A", "#FFF6EC")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_WOODEN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.EMBERFALL, 27904)
                    .fonts("serif", "sans")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "ember")
                    .description("Embers lift off a heat glow at the bottom of the screen, each drifting and flickering "
                            + "on its own phase, some brighter and larger than others.")
                    .build(),

            DesktopThemeSpec.builder(280, "Plasma Tide", "مدّ البلازما")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#050B14", "#0B1B2A", "#2DD4BF", "#60A5FA", "#ECFEFF")
                    .clock(DesktopThemeSpec.ClockStyle.REACTOR_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM,
                            DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.QUANTUM_LAB, 28005)
                    .fonts("mono", "mono")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "plasma")
                    .description("A field of colour cells driven by two waves that travel across the desktop in "
                            + "different directions, so the whole surface flows without anything moving in a straight line.")
                    .build(),

            DesktopThemeSpec.builder(281, "Orbit Rings", "الحلقات المدارية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#080513", "#120C24", "#C084FC", "#34D399", "#F5F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.ORBITAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SIGNATURE_RYXO)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.MOON_PHASE, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOLAR_SYSTEM, 28106)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "orbit")
                    .description("Six rings turn around the centre at different rates and in alternating directions, "
                            + "each carrying a lit bead, so the desktop has a slow mechanical orbit of its own.")
                    .build(),

            DesktopThemeSpec.builder(282, "Grid Pulse", "نبض الشبكة")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#04070D", "#0A1220", "#F43F5E", "#22D3EE", "#F1F5FF")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.GRID_FLOOR, 28207)
                    .fonts("mono", "mono")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "grid")
                    .description("A perspective grid runs to a horizon and horizontal lines travel out of it toward the "
                            + "viewer, brightening as they come, like a floor that is being scanned.")
                    .build(),

            DesktopThemeSpec.builder(283, "Cloud Morph", "السحاب المتحوّل")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#0B0F14", "#161C24", "#93C5FD", "#E5E7EB", "#F8FAFC")
                    .clock(DesktopThemeSpec.ClockStyle.NORDIC_SIMPLE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MORPH_CLOUDS, 28308)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "cloud")
                    .description("Nine soft cloud shapes drift across the frame at different speeds and heights, some "
                            + "large and slow, some small and quick, over a darkening lower edge.")
                    .build()
    );


    /** The six Arabic themes, 284 to 289: the wallpaper is composed in Arabic design and the interface follows it. */
    public static final List<DesktopThemeSpec> ARABIC = List.of(
            DesktopThemeSpec.builder(284, "Mashrabiya Light", "\u0636\u0648\u0621 \u0627\u0644\u0645\u0634\u0631\u0628\u064a\u0629")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0E0B07", "#1C1509", "#D9A441", "#8C5A2B", "#FBF3E2")
                    .clock(DesktopThemeSpec.ClockStyle.ANTIQUE_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_REFINED)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.SUN_POSITION)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MASHRABIYA_LIGHT, 28401)
                    .fonts("serif", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "mashrabiya")
                    .description("A carved wooden screen seen from inside, its eight-point openings letting warm light "
                            + "through, with the word for light set into the lattice.")
                    .build(),

            DesktopThemeSpec.builder(285, "Girih Constellation", "\u0627\u0644\u062b\u0631\u064a\u0627")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#070A14", "#101A2E", "#7DD3FC", "#C4B5FD", "#F2F7FF")
                    .clock(DesktopThemeSpec.ClockStyle.ORNATE_CELESTIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.STAR_MAP, DesktopThemeSpec.Widget.MOON_PHASE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_STRUCTURE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GIRIH_CONSTELLATION, 28502)
                    .fonts("serif", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "girih")
                    .description("An eight-fold girih tessellation laid over a night field, the same geometry that "
                            + "carries the star names in Arabic, with the Pleiades written across the middle.")
                    .build(),

            DesktopThemeSpec.builder(286, "Naskh Manuscript", "\u0645\u062e\u0637\u0648\u0637 \u0627\u0644\u0646\u0633\u062e")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#12100A", "#1F1A10", "#E8C87A", "#9B2D2D", "#FBF6E7")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.NASKH_MANUSCRIPT, 28603)
                    .fonts("serif", "serif")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "manuscript")
                    .description("A manuscript page as a wallpaper: gold illumination and corner bosses, a red rubric, "
                            + "ruled lines and a Naskh hand, all of it drawn with real shaped Arabic.")
                    .build(),

            DesktopThemeSpec.builder(287, "Kufic Horizon", "\u0627\u0644\u0623\u0641\u0642")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#0A0F0C", "#14201A", "#34D399", "#E2E8E4", "#F3FBF7")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.EDGE_RAIL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.KUFIC_HORIZON, 28704)
                    .fonts("mono", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "kufic")
                    .description("Square Kufic built the way it is actually built, from a tile grid, laid as a band "
                            + "across a lit horizon with the ground running away from it.")
                    .build(),

            DesktopThemeSpec.builder(288, "Andalusian Arch", "\u0627\u0644\u062d\u0645\u0631\u0627\u0621")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0B0A12", "#1A1526", "#F0A868", "#7C6BD6", "#FFF6EC")
                    .clock(DesktopThemeSpec.ClockStyle.SIGNATURE_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PETAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ANDALUSIAN_ARCH, 28805)
                    .fonts("serif", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "arch")
                    .description("Two arcades of horseshoe arches, the deeper one dimmer behind the nearer one, over a "
                            + "band of zellige tiles in gold and violet.")
                    .build(),

            DesktopThemeSpec.builder(289, "Muqarnas Dusk", "\u0645\u0642\u0631\u0646\u0635\u0627\u062a")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0A0710", "#181022", "#F5C77E", "#8E7CF0", "#FFF7EE")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.SUN_POSITION)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_BOTANICAL)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MUQARNAS_DUSK, 28906)
                    .fonts("serif", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "muqarnas")
                    .description("A muqarnas vault in dusk light: rows of niches, each shaded from lit at the top to "
                            + "dark at the bottom, so the ceiling recedes.")
                    .build()
    );


    /**
     * The last eleven, 290 to 300: the dwarfs and the kinds the earlier range did not carry.
     *
     * <p>290 is the publisher's own request of 2026-12-08: thirteen dwarfs drawn into the scene, with the two axes
     * they asked for inside the theme (see {@link DwarfOptions}). The rest are the remaining kinds the tail of the
     * 300 was meant to hold: window-edge themes, themes that restyle the inside of the application, three more
     * Arabic scenes, and one more live background.
     */
    public static final List<DesktopThemeSpec> TAIL = List.of(
            DesktopThemeSpec.builder(290, "Dwarf Hall", "قاعة الأقزام")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0B0F12", "#131A1E", "#C08A3E", "#6FD3C7", "#F2E9D8")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 29001)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "dwarfs")
                    .description("Thirteen dwarfs at work in a hall under a mountain, drawn live: each one breathes, "
                            + "one of them is hammering at an anvil, and the theme's own options choose what they are "
                            + "made of and where they stand.")
                    .build(),

            DesktopThemeSpec.builder(291, "Chamfered Steel", "فولاذ مشطوف")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0D0F12", "#171B21", "#9FB2C8", "#5B7A9E", "#E8EEF5")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 29101)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.EDGE, "chamfer")
                    .description("Brushed steel with cut corners: the cards and the dock are chamfered rather than "
                            + "rounded, so the desk reads as machined rather than soft.")
                    .build(),

            DesktopThemeSpec.builder(292, "Paper Cut", "ورق مقصوص")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#F6F2EA", "#FFFFFF", "#2F4858", "#C4623A", "#1B1F24")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.PAPER_DESK, 29201)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.EDGE, "papercut")
                    .description("Cut paper on a pale desk: cards sit on straight-cut edges with a shadow line "
                            + "under them, the way a paper layer sits on another sheet.")
                    .build(),

            DesktopThemeSpec.builder(293, "Inner Workshop", "الورشة الداخلية")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#14100C", "#1F1813", "#D08A3C", "#7FB7A6", "#F4EAD9")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 29301)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.INTERIOR, "workshop")
                    .description("The inside of the application takes the workshop's materials: panel edges, rule "
                            + "lines and headings are drawn in the theme's timber and brass instead of the default skin.")
                    .build(),

            DesktopThemeSpec.builder(294, "Terminal Skin", "جلد الطرفية")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#04110A", "#08200F", "#41D67A", "#8CE99A", "#D7FFE3")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.CIRCUIT_TRACES, 29401)
                    .fonts("mono", "mono")
                    .deep(DesktopThemeSpec.Deep.INTERIOR, "terminal")
                    .description("A green-phosphor terminal inside as well as out: monospaced labels, rule lines "
                            + "instead of cards and a cursor mark beside the active page.")
                    .build(),

            DesktopThemeSpec.builder(295, "Ledger Green", "سجل أخضر")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#0E1A14", "#16261D", "#7FD1A6", "#E0B75C", "#EAF5EE")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.LIBRARY_SHELVES, 29501)
                    .fonts("serif", "sans")
                    .deep(DesktopThemeSpec.Deep.INTERIOR, "ledger")
                    .description("A counting house: ruled columns, a serif heading face and notes that read as "
                            + "entries in a book rather than cards on a board.")
                    .build(),

            DesktopThemeSpec.builder(296, "Blueprint Room", "غرفة المخططات")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#081426", "#0E2138", "#6FB4E8", "#F2C14E", "#E8F3FF")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.SCHEMATIC, 29601)
                    .fonts("sans", "mono")
                    .deep(DesktopThemeSpec.Deep.INTERIOR, "blueprint")
                    .description("Drafting paper as an interface: dimension lines, a grid behind the panels and "
                            + "annotations in the theme's own hand.")
                    .build(),

            DesktopThemeSpec.builder(297, "Diwani Flow", "الديواني")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#120E22", "#1D1733", "#B79CFF", "#F0C36B", "#F6F1FF")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MASHRABIYA_LIGHT, 29701)
                    .fonts("serif", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "diwani")
                    .description("Diwani calligraphy sweeping across the desk, mirrored with the interface: the "
                            + "clock and the panels sit where an Arabic reader looks first.")
                    .build(),

            DesktopThemeSpec.builder(298, "Andalus Garden", "حدائق الأندلس")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0C1A14", "#14261C", "#8FD1A8", "#E8B45C", "#F2FAF4")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ANDALUSIAN_ARCH, 29801)
                    .fonts("serif", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "andalus")
                    .description("A courtyard of arches and water channels, mirrored for Arabic: the calendar and "
                            + "tasks sit in the column an Arabic reader starts from.")
                    .build(),

            DesktopThemeSpec.builder(299, "Kufic Ledger", "سجل كوفي")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0A0E1A", "#141A2C", "#7FA8FF", "#F0A85C", "#EDF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.KUFIC_HORIZON, 29901)
                    .fonts("mono", "sans")
                    .language("ar")
                    .deep(DesktopThemeSpec.Deep.ARABIC, "kufic")
                    .description("Kufic letterforms built as a grid: the same geometry rules the desk and the "
                            + "panels, mirrored for Arabic.")
                    .build(),

            DesktopThemeSpec.builder(300, "Solar Tide", "المد الشمسي")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#1A0A04", "#2A1206", "#FF9A3C", "#FFD27A", "#FFF4E6")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE,
                            DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SOLAR_FLARE, 30001)
                    .fonts("sans", "sans")
                    .deep(DesktopThemeSpec.Deep.ANIMATED, "plasma")
                    .description("A slow tide of plasma over a dark disc: the last of the three hundred, and the "
                            + "one that shows the whole list closing.")
                    .build()
    );

    /** Every deep theme built so far. The remaining kinds are added here as they are built. */
    public static final List<DesktopThemeSpec> ALL = all();

    private static List<DesktopThemeSpec> all() {
        java.util.List<DesktopThemeSpec> out = new java.util.ArrayList<>(ANIMATED);
        out.addAll(ARABIC);
        out.addAll(TAIL);
        return List.copyOf(out);
    }
}
