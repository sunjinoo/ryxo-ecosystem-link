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

            DesktopThemeSpec.builder(278, "Neon Rain", "مطر النيون")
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

    /** Every deep theme built so far. The remaining kinds are added here as they are built. */
    public static final List<DesktopThemeSpec> ALL = ANIMATED;
}
