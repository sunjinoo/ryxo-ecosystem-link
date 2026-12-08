package com.dsx.desktop;

import java.util.List;

/**
 * The desktop themes that are implemented, generated from the owner's catalogue by
 * tools/gen-desktop-themes.py. Names, Arabic names and descriptions are his text verbatim; the palette
 * and the named style of each surface are the design work for that theme.
 */
public final class DesktopThemes {

    private DesktopThemes() { }

    public static final List<DesktopThemeSpec> ALL = List.of(
            DesktopThemeSpec.builder(1, "Neon Horizon", "أفق النيون")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#050B1E", "#0A1533", "#22D3EE", "#8B5CF6", "#EAF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPECTRUM_TRACES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CITY_SKYLINE, 101)
                    .fonts("sans", "sans")
                    .description("""
                    Create a futuristic metropolitan desktop inspired by enormous illuminated cities and advanced technology. Use a deep navy background with cyan and violet lighting, architectural skyline elements, a large digital clock, weather information, system statistics, and a transparent bottom dock. The layout should feel spacious and cinematic, with subtle animated lighting rather than excessive movement.
                    """)
                    .build(),
            DesktopThemeSpec.builder(2, "Quantum Core", "النواة الكمية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#08090C", "#12141A", "#3B82F6", "#22D3EE", "#F2F6FF")
                    .clock(DesktopThemeSpec.ClockStyle.REACTOR_RING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.LAB_REACTOR, 202)
                    .fonts("mono", "mono")
                    .description("""
                    Design a desktop inspired by quantum computing and advanced scientific laboratories. Place a distinctive energy-core visual in the center, surrounded by carefully arranged CPU, GPU, RAM, storage, and network monitoring widgets. Use dark graphite surfaces, electric blue highlights, fine technical lines, and subtle particle animations.
                    """)
                    .build(),
            DesktopThemeSpec.builder(3, "Cyber Nexus", "الرابط السيبراني")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#05060B", "#0B0E1A", "#22D3EE", "#3B82F6", "#E8F4FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 303)
                    .fonts("mono", "sans")
                    .description("""
                    Build a connected digital environment with interconnected information panels and a central network visualization. Use a black and midnight-blue background, cyan connection lines, compact system indicators, and floating widgets. The interface should communicate the feeling of a sophisticated digital network without becoming visually crowded.
                    """)
                    .build(),
            DesktopThemeSpec.builder(4, "Stellar Command", "القيادة النجمية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#061024", "#0C1B38", "#C9D6E8", "#D4AF5A", "#F2F6FF")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_METAL_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_STARFIELD, 404)
                    .fonts("serif", "sans")
                    .description("""
                    Create a space-command desktop with a starfield background, orbital information panels, and a prominent mission-style clock. Arrange calendar, tasks, weather, and hardware monitoring into structured control panels. Use dark blue, silver, and restrained gold accents.
                    """)
                    .build(),
            DesktopThemeSpec.builder(5, "Hyperion Station", "محطة هايبريون")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#0A0C10", "#14181F", "#9FB4C7", "#E0A44A", "#F2F5F8")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_CONCRETE, 505)
                    .fonts("mono", "sans")
                    .description("""
                    Develop a futuristic space-station environment with metallic surfaces, atmospheric lighting, and geometric interface elements. Include a vertical information panel, a compact media controller, system resource indicators, and a large time display. The overall identity should feel industrial, advanced, and highly organized.
                    """)
                    .build(),
            DesktopThemeSpec.builder(6, "Neural Grid", "الشبكة العصبية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#0A0714", "#150E26", "#A855F7", "#2DD4BF", "#F4F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 606)
                    .fonts("sans", "sans")
                    .description("""
                    Create a digital neural-network environment with interconnected nodes and flowing data pathways. Use a dark background with violet and turquoise highlights. Organize clock, tasks, system monitoring, and notifications into floating modules connected visually to the central network.
                    """)
                    .build(),
            DesktopThemeSpec.builder(7, "Nova Protocol", "بروتوكول نوفا")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#04050A", "#0B0F1C", "#4F7BFF", "#7C4DFF", "#F0F3FF")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_PRECISE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 707)
                    .fonts("sans", "sans")
                    .description("""
                    Design a clean next-generation desktop featuring layered translucent panels and precise geometric shapes. Use deep black, blue, and subtle purple lighting. Include a large clock, compact calendar, task list, and a modular shortcut dock. Every element should maintain a consistent futuristic visual language.
                    """)
                    .build(),
            DesktopThemeSpec.builder(8, "Orbit Zero", "المدار صفر")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#050A18", "#0B1430", "#8FB8FF", "#7FE3E0", "#E9F1FF")
                    .clock(DesktopThemeSpec.ClockStyle.ORBITAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.ORBITAL_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_ORBIT, 808)
                    .fonts("sans", "sans")
                    .description("""
                    Build a minimalist space-inspired desktop featuring planets, orbital rings, and a deep-space background. Position the clock and date within a circular orbital composition, with weather and system information in small surrounding panels. Use dark navy, silver, and soft cyan.
                    """)
                    .build(),
            DesktopThemeSpec.builder(9, "Chrono Shift", "التحول الزمني")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#0B0B0E", "#15161C", "#4C8DFF", "#F2A93B", "#F2F4F8")
                    .clock(DesktopThemeSpec.ClockStyle.TIMELINE_DUAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.PRODUCTIVITY_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 909)
                    .fonts("mono", "sans")
                    .description("""
                    Create a time-focused futuristic desktop with layered clock displays and timeline-inspired visual elements. Include a detailed calendar, world-clock widget, countdowns, and task scheduling. Use dark charcoal, electric blue, and warm amber accents, with subtle motion representing passing time.
                    """)
                    .build(),
            DesktopThemeSpec.builder(10, "Aether Station", "محطة الأثير")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#0C1220", "#16202F", "#7FD8E8", "#C9D3DD", "#F3F8FB")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 1010)
                    .fonts("sans", "sans")
                    .description("""
                    Develop a calm futuristic workstation inspired by advanced research facilities. Use soft silver, muted cyan, and deep blue. Include clean information cards, a weather panel, system indicators, and a balanced clock layout. Avoid aggressive neon and prioritize readability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(11, "Singularity", "التفرد")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#050508", "#101018", "#8B5CF6", "#22D3EE", "#F0EEFF")
                    .clock(DesktopThemeSpec.ClockStyle.REACTOR_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.ORBITAL_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_BLACKHOLE, 1111)
                    .fonts("sans", "sans")
                    .description("""
                    Create a dramatic space environment centered around a black-hole-inspired visual. Use a dark cosmic background with a luminous circular centerpiece and carefully positioned floating widgets. Include clock, calendar, system monitoring, and media controls. Keep the centerpiece visually dominant without obstructing usability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(12, "Digital Frontier", "الحدود الرقمية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#04121A", "#0A2230", "#22D3EE", "#4ADE80", "#E6F7FF")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TACTICAL_TRACE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 1212)
                    .fonts("mono", "mono")
                    .description("""
                    Design a futuristic exploration interface combining digital maps, coordinate displays, and information panels. Include a location-inspired map widget where supported, a clock, weather, task list, and hardware monitoring. Use dark blue, cyan, and muted green.
                    """)
                    .build(),
            DesktopThemeSpec.builder(13, "Titanium Pulse", "نبض التيتانيوم")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#0A0B0D", "#17191D", "#C7CDD6", "#E0454B", "#F2F4F7")
                    .clock(DesktopThemeSpec.ClockStyle.CIRCULAR_METALLIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 1313)
                    .fonts("sans", "sans")
                    .description("""
                    Create a premium industrial-futuristic desktop with brushed-metal surfaces and precision-engineered panels. Use graphite, titanium silver, and restrained red lighting. Include system performance gauges, storage indicators, a digital clock, and a compact control dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(14, "HoloSphere", "الكرة الهولوجرافية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#06101F", "#0D1D33", "#22D3EE", "#A855F7", "#EFF7FF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.ORBITAL_RINGS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_RINGS, 1414)
                    .fonts("sans", "sans")
                    .description("""
                    Build a holographic desktop with circular translucent interfaces and layered spherical visual elements. Arrange time, weather, CPU/GPU monitoring, and media controls around a central visual sphere. Use cyan, violet, and deep navy with controlled transparency.
                    """)
                    .build(),
            DesktopThemeSpec.builder(15, "Deep Space Network", "شبكة الفضاء العميق")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#040A16", "#0A1730", "#9EC5FF", "#DCE8FF", "#F0F5FF")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_NEBULA, 1515)
                    .fonts("sans", "sans")
                    .description("""
                    Create a quiet deep-space workstation featuring distant galaxies, stars, and subtle astronomical details. Use a dark navy background and restrained blue-white highlights. Include a large clock, calendar, weather, and system widgets in clean rectangular panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(16, "Cyber Genesis", "التكوين السيبراني")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#04140F", "#0A241A", "#22D3EE", "#8B5CF6", "#EAFBF3")
                    .clock(DesktopThemeSpec.ClockStyle.NATURAL_GEOMETRIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GREEN_ACCENTED)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.GREEN_FLOW)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 1616)
                    .fonts("sans", "sans")
                    .description("""
                    Develop a visual identity combining natural organic shapes with advanced digital structures. Use dark emerald, cyan, and violet. Include interconnected widgets, a central abstract digital-life visual, and a balanced arrangement of system and productivity information.
                    """)
                    .build(),
            DesktopThemeSpec.builder(17, "Astro Command", "القيادة الفلكية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#070D18", "#101A2B", "#7FA7D9", "#E0A44A", "#F1F5FA")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SPACE_STARFIELD, 1717)
                    .fonts("mono", "sans")
                    .description("""
                    Create a professional spacecraft control-room desktop. Use structured technical panels, navigation-inspired graphics, and a prominent mission clock. Include system performance, calendar, tasks, and media controls. The design should prioritize clear hierarchy and functional information density.
                    """)
                    .build(),
            DesktopThemeSpec.builder(18, "Photon Drive", "محرك الفوتون")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#06080F", "#0E1220", "#3B82F6", "#EAF2FF", "#F4F8FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.STREAMLINED_LUMINOUS)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SPEED_LINES, 1818)
                    .fonts("sans", "sans")
                    .description("""
                    Design a high-energy futuristic desktop with directional light trails and speed-inspired geometric shapes. Use electric blue, white, and dark graphite. Include a large digital clock, resource monitoring gauges, and a compact dock with illuminated active indicators.
                    """)
                    .build(),
            DesktopThemeSpec.builder(19, "Infinity Reactor", "مفاعل اللانهاية")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#04040A", "#0C0A18", "#A855F7", "#22D3EE", "#F2EEFF")
                    .clock(DesktopThemeSpec.ClockStyle.REACTOR_RING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.LAB_REACTOR, 1919)
                    .fonts("mono", "mono")
                    .description("""
                    Create a powerful energy-reactor-inspired desktop with a central circular reactor visual and surrounding technical panels. Use deep black, electric violet, and cyan. Include hardware monitoring, time, weather, and system status, with subtle reactor animations.
                    """)
                    .build(),
            DesktopThemeSpec.builder(20, "Future Archive", "أرشيف المستقبل")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    .palette("#071019", "#0E1B28", "#22D3EE", "#BFD9E8", "#F0F7FB")
                    .clock(DesktopThemeSpec.ClockStyle.ARCHIVE_PLAIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_GLASS, 2020)
                    .fonts("sans", "sans")
                    .description("""
                    Build a futuristic information-library desktop inspired by advanced digital archives. Include file shortcuts, recent activity, tasks, calendar, and system status. Use clean glass panels, dark blue surfaces, thin white borders, and restrained cyan accents.
                    """)
                    .build()
    );
}
