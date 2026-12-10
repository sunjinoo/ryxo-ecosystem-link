package com.dsx.desktop;

import java.util.List;

/**
 * The desktop themes that are implemented, generated from the owner's catalogue by
 * tools/gen-desktop-themes.py. Names, Arabic names and descriptions are his text verbatim; the palette
 * and the named style of each surface are the design work for that theme.
 */
public final class DesktopThemes {

    private DesktopThemes() { }

    private static final List<DesktopThemeSpec> CORE = List.of(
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
                    // the violet accent was 4.15:1 on this near-black wallpaper: the rendered gate caught a caption
                    // drawn in it. Lifted one step along the same hue to 7.9:1, identity unchanged.
                    .palette("#050508", "#101018", "#A78BFA", "#22D3EE", "#F0EEFF")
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
                    .scene(DesktopThemeSpec.Scene.SPACE_TUNNEL, 1717)
                    .fonts("mono", "sans")
                    .description("""
                    Create a professional spacecraft control-room desktop. Use structured technical panels, navigation-inspired graphics, and a prominent mission clock. Include system performance, calendar, tasks, and media controls. The design should prioritize clear hierarchy and functional information density.
                    """)
                    .build(),
            DesktopThemeSpec.builder(18, "Photon Drive", "محرك الفوتون")
                    .category(DesktopThemeSpec.Category.SCI_FI)
                    // accent used as caption text on near-black measured 4.50:1 in the rendered gate; same hue, lifted
                    .palette("#06080F", "#0E1220", "#60A5FA", "#EAF2FF", "#F4F8FF")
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
                    // 4.23:1 as caption text in the rendered gate; same hue, lifted
                    .palette("#04040A", "#0C0A18", "#C084FC", "#22D3EE", "#F2EEFF")
                    .clock(DesktopThemeSpec.ClockStyle.REACTOR_RING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.REACTOR_VAULT, 1919)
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
                    .build(),
            DesktopThemeSpec.builder(21, "Neon Tokyo", "طوكيو النيون")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    // caption contrast in the rendered gate; same hot pink, lifted
                    .palette("#0A0510", "#150820", "#FF6FB5", "#22E6FF", "#F5EEFF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_NEON_DENSE, 2101)
                    .fonts("mono", "sans")
                    .description("""
                    Create a dense futuristic Tokyo-inspired night environment with illuminated signs, layered buildings, and wet-street reflections. Use magenta, cyan, and black. Include a Japanese-inspired digital clock, weather widget, music controls, and a transparent dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(22, "Night District", "حي الليل")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#0B0618", "#1A0F33", "#E879F9", "#8B5CF6", "#F6EEFF")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CITY_SKYLINE, 2202)
                    .fonts("serif", "sans")
                    .description("""
                    Design a mysterious futuristic city district after dark. Use deep purple, dark navy, and pink lighting. Include a large clock, compact weather panel, system statistics, and floating shortcut panels. The wallpaper should establish a cinematic nighttime atmosphere.
                    """)
                    .build(),
            DesktopThemeSpec.builder(23, "Chrome Alley", "زقاق الكروم")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#0C0E12", "#1A1E24", "#C9D3DE", "#22D3EE", "#F2F6FA")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_ALLEY, 2303)
                    .fonts("mono", "mono")
                    .description("""
                    Build a cyberpunk industrial alley with reflective metallic architecture and colored neon signage. Use chrome silver, dark graphite, and cyan. Arrange widgets as compact urban information screens with clear typography and subtle glowing borders.
                    """)
                    .build(),
            DesktopThemeSpec.builder(24, "Redline City", "مدينة الخط الأحمر")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    // caption contrast in the rendered gate; same red, lifted
                    .palette("#08060A", "#161014", "#F87171", "#F97316", "#FFF2F2")
                    .clock(DesktopThemeSpec.ClockStyle.DASHBOARD_RACING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.COMPACT_DARK_CRIMSON)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRIMSON_STROKES)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 2404)
                    .fonts("sans", "sans")
                    .description("""
                    Create an aggressive cyberpunk city identity using red illumination, black architecture, and sharp geometric forms. Include a prominent clock, hardware monitoring, task list, and a red-accented dock. Keep all information readable against the dramatic background.
                    """)
                    .build(),
            DesktopThemeSpec.builder(25, "Ghost Circuit", "الدائرة الشبحية")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#05080A", "#0D1412", "#10B981", "#9CA3AF", "#EAF7F1")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CIRCUIT_TRACES, 2505)
                    .fonts("mono", "mono")
                    .description("""
                    Design a mysterious digital environment with glowing circuit paths and fragmented electronic patterns. Use black, emerald green, and muted gray. Include compact system monitoring, clock, calendar, and notifications styled as digital terminals.
                    """)
                    .build(),
            DesktopThemeSpec.builder(26, "Neon Rain", "المطر النيون")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#060B1A", "#101A33", "#60A5FA", "#8B5CF6", "#EAF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CITY_RAIN_REFLECT, 2606)
                    .fonts("sans", "sans")
                    .description("""
                    Create a rainy futuristic city atmosphere with reflections, illuminated windows, and layered rain effects. Use blue and violet lighting. Include translucent widgets for weather, time, media playback, and tasks. Animations should be lightweight and optional.
                    """)
                    .build(),
            DesktopThemeSpec.builder(27, "Black Market 2099", "السوق السوداء 2099")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#0A0806", "#1C1710", "#F59E0B", "#DC2626", "#FBF3E4")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_NEON_DENSE, 2707)
                    .fonts("mono", "sans")
                    .description("""
                    Build a fictional underground cyberpunk trading-district aesthetic. Use dark metallic surfaces, amber signage, red accents, and dense information panels. Include a clock, system monitoring, shortcuts, and a customizable activity panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(28, "Tokyo Afterdark", "طوكيو بعد منتصف الليل")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#070612", "#141029", "#F0ABFC", "#818CF8", "#F5F2FF")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_DELICATE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CITY_SKYLINE, 2808)
                    .fonts("sans", "sans")
                    .description("""
                    Create a calmer Japanese metropolitan night scene with distant skyscrapers, illuminated windows, and subtle signage. Use indigo, purple, and soft pink. Arrange the clock and calendar on one side and media and weather widgets on the other.
                    """)
                    .build(),
            DesktopThemeSpec.builder(29, "Glitch Avenue", "شارع التشويش")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#06060A", "#141420", "#22D3EE", "#FF00A0", "#F5F5FF")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.ARCADE_PIXEL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.GLITCH_BANDS, 2909)
                    .fonts("mono", "mono")
                    .description("""
                    Design a digital city environment inspired by controlled screen glitches and corrupted visual signals. Use black, white, cyan, and magenta. Include modular panels, a digital clock, system status, and a distinctive glitch-inspired dock. Glitch effects must never interfere with text readability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(30, "Synthetic Soul", "الروح الاصطناعية")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#0A0618", "#1B0E36", "#C084FC", "#F472B6", "#F7EEFF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_NEBULA, 3010)
                    .fonts("sans", "sans")
                    .description("""
                    Create a cyberpunk environment exploring the relationship between artificial intelligence and digital identity. Use violet, electric pink, and deep blue. Include a central abstract visual, time, weather, tasks, and system widgets with soft animated gradients.
                    """)
                    .build(),
            DesktopThemeSpec.builder(31, "Red Signal", "الإشارة الحمراء")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#0A0708", "#1A1013", "#DC2626", "#F87171", "#FFF1F1")
                    .clock(DesktopThemeSpec.ClockStyle.PRESSURE_GAUGE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TACTICAL_TRACE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 3111)
                    .fonts("mono", "sans")
                    .description("""
                    Build a warning-inspired futuristic control interface with red status indicators and dark technical surfaces. Include hardware temperature monitoring, resource gauges, storage status, and notifications. Red should communicate visual hierarchy, not imply fake system warnings.
                    """)
                    .build(),
            DesktopThemeSpec.builder(32, "Midnight Protocol", "بروتوكول منتصف الليل")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#050A14", "#0D1524", "#38BDF8", "#94A3B8", "#EAF3FF")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_CONCRETE, 3212)
                    .fonts("sans", "mono")
                    .description("""
                    Create a sophisticated nighttime workstation with dark blue surfaces, subtle cyan lines, and compact information panels. Include time, calendar, tasks, and system monitoring. The overall appearance should feel restrained, professional, and technologically advanced.
                    """)
                    .build(),
            DesktopThemeSpec.builder(33, "Neon Samurai", "الساموراي النيون")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#0B0509", "#1A0A16", "#DC2626", "#8B5CF6", "#FFF1F2")
                    .clock(DesktopThemeSpec.ClockStyle.RING_ASTRONOMICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.ORBITAL_RINGS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_NEON_DENSE, 3313)
                    .fonts("serif", "sans")
                    .description("""
                    Design a Japanese cyberpunk desktop featuring a futuristic samurai-inspired environment, illuminated architecture, and atmospheric lighting. Use crimson, violet, and cyan. Include a Japanese-inspired clock, weather, music controls, and a clean shortcut dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(34, "Cyber Ronin", "الرونين السيبراني")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#0A0A0B", "#1B1B1E", "#B91C1C", "#A1A1AA", "#F4F4F5")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CITY_ALLEY, 3414)
                    .fonts("serif", "sans")
                    .description("""
                    Create a solitary futuristic warrior-inspired environment with dark urban scenery and red illuminated details. Use charcoal, crimson, and muted silver. Arrange the clock, tasks, and system information in compact panels that complement the wallpaper.
                    """)
                    .build(),
            DesktopThemeSpec.builder(35, "Digital Outlaw", "الخارج عن القانون الرقمي")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    // accent used as caption text measured below the floor; same orange, lifted
                    .palette("#0B0B0D", "#191A1F", "#FB923C", "#3B82F6", "#F5F5F7")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DOCK_TILTED)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LIGHTNING_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 3515)
                    .fonts("mono", "sans")
                    .description("""
                    Build a rebellious cyberpunk identity featuring industrial textures, fragmented signage, and asymmetrical layouts. Use dark gray, orange, and electric blue. Include a large clock, shortcut launcher, media panel, and compact hardware indicators.
                    """)
                    .build(),
            DesktopThemeSpec.builder(36, "Toxic Neon", "النيون السام")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#04070A", "#0A1410", "#22C55E", "#A3E635", "#EDFFF4")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.GREEN_ACCENTED)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.GREEN_FLOW)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 3616)
                    .fonts("mono", "mono")
                    .description("""
                    Create a high-contrast cyberpunk environment with toxic green illumination and black metallic surfaces. Include glowing data panels, system monitoring, a clock, and a customizable dock. Use green as the primary visual accent while keeping important text accessible.
                    """)
                    .build(),
            DesktopThemeSpec.builder(37, "Purple District", "الحي البنفسجي")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    // accent used as caption text measured below the floor; same violet, lifted
                    .palette("#0A0616", "#180F2E", "#C084FC", "#E9D5FF", "#F7F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.SIGNATURE_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CITY_BOULEVARD, 3717)
                    .fonts("serif", "sans")
                    .description("""
                    Design a futuristic city scene dominated by violet and purple lighting. Include a large elegant clock, translucent weather and calendar panels, media controls, and a bottom dock. The design should feel atmospheric rather than aggressive.
                    """)
                    .build(),
            DesktopThemeSpec.builder(38, "Underground 2099", "عالم الأنفاق 2099")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#07090B", "#121619", "#FACC15", "#38BDF8", "#F5F7F8")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_UNDERGROUND, 3818)
                    .fonts("mono", "sans")
                    .description("""
                    Create a futuristic underground transit environment with industrial architecture, illuminated route indicators, and digital signage. Include time, calendar, task information, and resource monitoring styled as transit control displays.
                    """)
                    .build(),
            DesktopThemeSpec.builder(39, "Neon Boulevard", "شارع النيون")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#070A18", "#121A33", "#F472B6", "#3B82F6", "#F0F4FF")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CITY_BOULEVARD, 3919)
                    .fonts("sans", "sans")
                    .description("""
                    Build a wide futuristic boulevard with bright storefronts and glowing road lines. Use blue, pink, and dark purple. Place the clock and weather on the left, media and tasks on the right, and a floating translucent dock at the bottom.
                    """)
                    .build(),
            DesktopThemeSpec.builder(40, "Cyber Eclipse", "الكسوف السيبراني")
                    .category(DesktopThemeSpec.Category.CYBERPUNK)
                    .palette("#05060E", "#0E1224", "#6366F1", "#8B5CF6", "#EEF0FF")
                    .clock(DesktopThemeSpec.ClockStyle.ORBITAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SOLAR_RAYS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_ECLIPSE, 4020)
                    .fonts("sans", "sans")
                    .description("""
                    Create a dramatic eclipse-inspired cyberpunk environment with a luminous circular eclipse against a dark city skyline. Use black, blue, and violet. Include a large clock, compact system gauges, weather, and a minimal shortcut panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(41, "MSI Overdrive", "إم إس آي أوفردرايف")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#08070A", "#141216", "#E11D48", "#F43F5E", "#FFF1F3")
                    .clock(DesktopThemeSpec.ClockStyle.DASHBOARD_RACING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.PERFORMANCE_BOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 4101)
                    .fonts("sans", "mono")
                    .description("""
                    Create a premium gaming desktop inspired by aggressive gaming hardware aesthetics. Use black and deep red with sharp geometric lighting and metallic surfaces. Include GPU, CPU, RAM, storage, and temperature monitoring, plus a gaming shortcut dock and a large performance clock. Do not use official brand logos without permission.
                    """)
                    .build(),
            DesktopThemeSpec.builder(42, "Razer Venom", "ريزر فينوم")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#05080A", "#0C1210", "#22C55E", "#84CC16", "#F0FFF4")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.GREEN_FLOW)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CIRCUIT_TRACES, 4202)
                    .fonts("mono", "sans")
                    .description("""
                    Develop a green-and-black gaming identity with angular surfaces, illuminated borders, and a dark gaming atmosphere. Include system monitoring, a media controller, shortcuts, and a performance dashboard. Avoid relying on green recoloring alone; create a distinctive composition and visual language.
                    """)
                    .build(),
            DesktopThemeSpec.builder(43, "ROG Dominion", "آر أو جي دومينيون")
                    .category(DesktopThemeSpec.Category.GAMING)
                    // accent used as caption text measured below the floor; same orange, lifted
                    .palette("#0A0806", "#171310", "#FB923C", "#EF4444", "#FFF7ED")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 4303)
                    .fonts("sans", "mono")
                    .description("""
                    Create a high-performance gaming command center with bold angular panels, dark metallic textures, and red-orange lighting. Include system statistics, gaming shortcuts, clock, and a compact task panel. The design should feel powerful and organized.
                    """)
                    .build(),
            DesktopThemeSpec.builder(44, "Phantom Strike", "الضربة الشبحية")
                    .category(DesktopThemeSpec.Category.GAMING)
                    // accent used as caption text measured below the floor; same blue, lifted
                    .palette("#050B1A", "#0C1730", "#60A5FA", "#93C5FD", "#EAF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TACTICAL_TRACE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GRID_FLOOR, 4404)
                    .fonts("mono", "mono")
                    .description("""
                    Build a tactical gaming desktop with dark navy surfaces, blue illumination, and precision-inspired graphics. Include hardware monitoring, FPS information where supported, network status, and game shortcuts. Make the performance panels readable during gaming sessions.
                    """)
                    .build(),
            DesktopThemeSpec.builder(45, "Shadow Arena", "ساحة الظلال")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#08060A", "#150D12", "#DC2626", "#F87171", "#FFF1F1")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.COMPACT_DARK_CRIMSON)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRIMSON_STROKES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ARENA_STAGE, 4505)
                    .fonts("serif", "sans")
                    .description("""
                    Create a dramatic competitive gaming environment with shadowy arena visuals and controlled red lighting. Include a large clock, system statistics, gaming shortcuts, and a compact notification area. Use a cinematic background without sacrificing desktop usability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(46, "Hyper Gaming", "هايبر جيمينج")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#060614", "#12102A", "#6366F1", "#A855F7", "#F2F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SPEED_LINES, 4606)
                    .fonts("sans", "sans")
                    .description("""
                    Design a high-energy gaming desktop featuring bright directional shapes and layered geometric elements. Use electric blue, purple, and black. Include a performance dashboard, media controls, game shortcuts, and a responsive dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(47, "Critical Ops", "العمليات الحرجة")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#0A0B08", "#171A12", "#F59E0B", "#84CC16", "#F7F8F0")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_CONCRETE, 4707)
                    .fonts("mono", "mono")
                    .description("""
                    Build a tactical operations-inspired gaming desktop with military-style typography, dark olive surfaces, and amber status accents. Include CPU/GPU monitoring, network indicators, task information, and organized game shortcuts.
                    """)
                    .build(),
            DesktopThemeSpec.builder(48, "Pixel Warrior", "محارب البكسل")
                    .category(DesktopThemeSpec.Category.GAMING)
                    // accent used as caption text measured below the floor; same pink, lifted
                    .palette("#0A0812", "#1B1330", "#F9A8D4", "#38BDF8", "#FFF3FA")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.ARCADE_PIXEL)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.PIXEL_ART, 4808)
                    .fonts("mono", "mono")
                    .description("""
                    Create a retro-pixel gaming desktop with a detailed pixel-art environment and colorful game-inspired interface elements. Include a pixel clock, compact task list, media controls, and a shortcut dock designed to match the artwork.
                    """)
                    .build(),
            DesktopThemeSpec.builder(49, "Dark Respawn", "العودة المظلمة")
                    .category(DesktopThemeSpec.Category.GAMING)
                    // accent used as caption text measured 4.37:1; same red, lifted
                    .palette("#07070A", "#121218", "#F87171", "#71717A", "#FAFAFA")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 4909)
                    .fonts("sans", "sans")
                    .description("""
                    Design a dark gaming environment with black surfaces, red highlights, and dramatic lighting. Include system monitoring, game shortcuts, a large digital clock, and a clean media controller. Keep the overall design minimal enough for daily use.
                    """)
                    .build(),
            DesktopThemeSpec.builder(50, "Velocity X", "السرعة إكس")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#08080A", "#16161A", "#F97316", "#A3A3A3", "#FFF8F1")
                    .clock(DesktopThemeSpec.ClockStyle.DASHBOARD_RACING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SPEED_LINES, 5010)
                    .fonts("mono", "sans")
                    .description("""
                    Create a racing-inspired desktop with speedometer graphics, road textures, and directional lighting. Use black, orange, and metallic gray. Include a clock styled as a dashboard instrument, performance gauges, media controls, and racing-game shortcuts.
                    """)
                    .build(),
            DesktopThemeSpec.builder(51, "Level Up", "ارتقِ بالمستوى")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#070B14", "#101A2E", "#38BDF8", "#A78BFA", "#EFF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.SIGNATURE_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_RINGS, 5111)
                    .fonts("sans", "sans")
                    .description("""
                    Build a gaming-progress desktop with achievement-inspired cards, progress indicators, and an organized task system. Include a clock, calendar, goals, and system monitoring. The visual identity should celebrate progression without using fake achievements or inaccurate game statistics.
                    """)
                    .build(),
            DesktopThemeSpec.builder(52, "Arcade Legends", "أساطير الأركيد")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#0B0713", "#1D1030", "#FACC15", "#22D3EE", "#FFF9E8")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.ARCADE_PIXEL)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.PIXEL_ART, 5212)
                    .fonts("mono", "sans")
                    .description("""
                    Create a classic arcade environment with colorful pixel graphics, retro signage, and glowing cabinet-inspired panels. Include a pixel-style clock, music widget, shortcut dock, and customizable game-library panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(53, "Boss Mode", "وضع الزعيم")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#060607", "#101012", "#B91C1C", "#52525B", "#F4F4F5")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 5313)
                    .fonts("sans", "sans")
                    .description("""
                    Design a distraction-minimized gaming desktop with a bold central clock and only essential performance information. Use deep black, muted red, and metallic gray. Include optional gaming shortcuts and a configurable performance overlay.
                    """)
                    .build(),
            DesktopThemeSpec.builder(54, "Elite Squadron", "السرب النخبوي")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#060B14", "#0F1826", "#F59E0B", "#64748B", "#F1F5F9")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.ORBITAL_RINGS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SPACE_ECLIPSE, 5414)
                    .fonts("mono", "sans")
                    .description("""
                    Create a squadron command environment inspired by futuristic aviation and tactical operations. Include system monitoring, calendar, tasks, communication shortcuts, and a large mission-style clock. Use navy, steel gray, and orange accents.
                    """)
                    .build(),
            DesktopThemeSpec.builder(55, "Frostbite Gaming", "صقيع الألعاب")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#050A14", "#0B1626", "#67E8F9", "#E0F2FE", "#F0FAFF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.UNDERWATER_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CRYSTAL, 5515)
                    .fonts("sans", "sans")
                    .description("""
                    Build an icy gaming desktop with frozen textures, cold blue lighting, and crystalline geometric details. Include performance indicators, game shortcuts, clock, and weather. Use white and cyan highlights against a dark blue background.
                    """)
                    .build(),
            DesktopThemeSpec.builder(56, "Inferno Gaming", "جحيم الألعاب")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#0A0505", "#1A0C08", "#F97316", "#FBBF24", "#FFF4E8")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SOLAR_RAYS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.INFERNO_HEAT, 5616)
                    .fonts("mono", "sans")
                    .description("""
                    Create a fiery gaming environment with glowing orange-red lighting, dark metallic surfaces, and angular panels. Include hardware monitoring, a clock, shortcuts, and media controls. Keep fire effects subtle and provide an option to disable animations.
                    """)
                    .build(),
            DesktopThemeSpec.builder(57, "Stealth Mode", "وضع التخفي")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#050506", "#0D0D0F", "#7F1D1D", "#3F3F46", "#E4E4E7")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 5717)
                    .fonts("sans", "mono")
                    .description("""
                    Design an extremely dark and discreet gaming desktop with minimal visual distractions. Use black, charcoal, and tiny muted red or gray accents. Include only essential time, system performance, and shortcut elements. Prioritize low resource usage.
                    """)
                    .build(),
            DesktopThemeSpec.builder(58, "Cyber Racer", "المتسابق السيبراني")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#060A14", "#0E1730", "#22D3EE", "#A855F7", "#EAF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.STREAMLINED_LUMINOUS)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.CITY_BOULEVARD, 5818)
                    .fonts("mono", "sans")
                    .description("""
                    Create a futuristic racing desktop with neon road lines, holographic speed indicators, and a dark urban background. Include a speed-inspired clock, performance monitoring, media controls, and a racing-game dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(59, "Victory Screen", "شاشة الانتصار")
                    .category(DesktopThemeSpec.Category.GAMING)
                    .palette("#08070A", "#15120C", "#EAB308", "#3B82F6", "#FFFBEB")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ARENA_STAGE, 5919)
                    .fonts("serif", "sans")
                    .description("""
                    Build a celebratory gaming desktop inspired by tournament victory screens. Use gold, black, and controlled blue lighting. Include achievement-style personal task cards, a clock, calendar, and system statistics. Do not fabricate external gaming achievements.
                    """)
                    .build(),
            DesktopThemeSpec.builder(60, "Nexus Player", "مركز اللاعب")
                    .category(DesktopThemeSpec.Category.GAMING)
                    // accent caption measured 5.14:1; same indigo, lifted
                    .palette("#070A16", "#111830", "#A5B4FC", "#C084FC", "#F1F2FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DELICATE_PINK)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_GLASS, 6020)
                    .fonts("sans", "sans")
                    .description("""
                    Create a unified gaming workstation with an organized launcher area, system monitoring, media playback, calendar, and task widgets. Use a balanced dark blue and purple identity. The layout should be practical for everyday gaming and general desktop use.
                    """)
                    .build(),
            DesktopThemeSpec.builder(61, "Pure Space", "المساحة النقية")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    // a light theme: the accent has to go darker, not lighter, to clear the floor
                    .palette("#F4F2EE", "#FFFFFF", "#4F4B3F", "#C9C4B8", "#1C1B19")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 6101)
                    .fonts("sans", "sans")
                    .description("""
                    Create an exceptionally clean desktop with a soft neutral wallpaper and generous empty space. Use white, warm gray, and subtle black typography. Include a simple clock, compact calendar, and discreet bottom dock. Prioritize clarity and minimal visual noise.
                    """)
                    .build(),
            DesktopThemeSpec.builder(62, "Quiet Horizon", "الأفق الهادئ")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    // light theme: accent darkened to clear the floor on its pale panel
                    .palette("#E8E2D6", "#F7F3EA", "#3C5265", "#C8BFB0", "#2A2A28")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_DELICATE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 6202)
                    .fonts("sans", "sans")
                    .description("""
                    Design a peaceful desktop with a soft distant-horizon landscape and gentle natural lighting. Use beige, pale blue, and muted gray. Place a clean clock and weather panel in one corner with a small task widget and unobtrusive dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(63, "Monochrome", "أحادي اللون")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#0E0E0F", "#1A1A1B", "#F2F2F2", "#8A8A8A", "#F7F7F7")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 6303)
                    .fonts("sans", "mono")
                    .description("""
                    Build a strictly monochromatic desktop using black, white, and carefully selected gray tones. Use strong typography and geometric alignment. Include clock, calendar, system status, and shortcuts without decorative color accents.
                    """)
                    .build(),
            DesktopThemeSpec.builder(64, "White Canvas", "اللوحة البيضاء")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    // light theme: the grey accent was 2.47:1 as caption text, darkened
                    .palette("#FBFBFB", "#FFFFFF", "#3C4043", "#DADCE0", "#202124")
                    .clock(DesktopThemeSpec.ClockStyle.ARCHIVE_PLAIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 6404)
                    .fonts("sans", "sans")
                    .description("""
                    Create a bright desktop with an almost-white background and delicate gray interface elements. Use soft shadows and thin borders. Include a clean clock, calendar, task list, and dock, ensuring sufficient contrast and readability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(65, "Soft Geometry", "الهندسة الناعمة")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#F2EDE4", "#FFFFFF", "#435261", "#D9D2C6", "#2B2A27")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 6505)
                    .fonts("sans", "sans")
                    .description("""
                    Design a minimalist desktop with large geometric shapes and rounded forms. Use cream, muted blue, and soft gray. Organize time, weather, and tasks into simple floating cards with consistent spacing.
                    """)
                    .build(),
            DesktopThemeSpec.builder(66, "Nordic Calm", "الهدوء الاسكندنافي")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#E9DFD0", "#F8F3EA", "#544838", "#CFC3AE", "#2E2A24")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_WOODEN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 6606)
                    .fonts("serif", "sans")
                    .description("""
                    Create a Scandinavian-inspired desktop with light wood textures, soft daylight, and natural neutral colors. Include a simple clock, weather panel, calendar, and minimal dock. Keep the arrangement balanced and comfortable.
                    """)
                    .build(),
            DesktopThemeSpec.builder(67, "Silent Grid", "الشبكة الصامتة")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#17181A", "#232527", "#E8E6E1", "#4FA3A5", "#F5F4F1")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 6707)
                    .fonts("sans", "mono")
                    .description("""
                    Build a strict grid-based desktop with carefully aligned information cards. Use charcoal, off-white, and one restrained accent color. Include clock, calendar, tasks, and system information within a precise modular layout.
                    """)
                    .build(),
            DesktopThemeSpec.builder(68, "Minimal Black", "الأسود البسيط")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#08080A", "#111113", "#3F3F46", "#71717A", "#D4D4D8")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 6808)
                    .fonts("mono", "sans")
                    .description("""
                    Design a deep-black desktop with subtle gray typography and minimal decoration. Include a thin digital clock, compact system indicators, and a small dock. Avoid large bright surfaces and unnecessary animations.
                    """)
                    .build(),
            DesktopThemeSpec.builder(69, "Ivory Morning", "صباح العاج")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#F5EEE0", "#FFFBF3", "#644E33", "#DCCFB8", "#332C22")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 6909)
                    .fonts("serif", "sans")
                    .description("""
                    Create a warm ivory desktop inspired by morning sunlight and clean interiors. Use ivory, beige, and muted brown. Include a gentle clock, calendar, weather, and small productivity panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(70, "Slate Balance", "توازن الأردواز")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#3A3F45", "#4A5057", "#8FB0C9", "#6B7178", "#F0F2F4")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_CONCRETE, 7010)
                    .fonts("sans", "sans")
                    .description("""
                    Build a balanced desktop with slate-gray surfaces and muted blue accents. Include clearly separated clock, calendar, tasks, and hardware widgets. Use restrained shadows and consistent typography.
                    """)
                    .build(),
            DesktopThemeSpec.builder(71, "Bare Essentials", "الأساسيات فقط")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#F0EFEC", "#FFFFFF", "#54534F", "#D5D3CD", "#232220")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 7111)
                    .fonts("sans", "sans")
                    .description("""
                    Create a desktop that displays only essential information: time, date, weather, and a small shortcut dock. Use a quiet wallpaper and very limited decoration. Allow users to reveal additional widgets when needed.
                    """)
                    .build(),
            DesktopThemeSpec.builder(72, "Linear Form", "الشكل الخطي")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#FAFAF8", "#FFFFFF", "#2E2E2E", "#22B8CF", "#1A1A1A")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_PRECISE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 7212)
                    .fonts("sans", "sans")
                    .description("""
                    Design a linear desktop composed of clean horizontal and vertical information bands. Use white, charcoal, and a subtle cyan accent. Include clock, calendar, tasks, and system status with precise alignment.
                    """)
                    .build(),
            DesktopThemeSpec.builder(73, "Soft Contrast", "التباين الهادئ")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#2A2C2E", "#3A3D40", "#E6E2DA", "#8A8F94", "#F4F2EE")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 7313)
                    .fonts("sans", "sans")
                    .description("""
                    Create a minimalist desktop using carefully balanced light and dark surfaces. Include a clear clock, weather, calendar, and compact shortcuts. Use gentle contrast rather than harsh black-and-white transitions.
                    """)
                    .build(),
            DesktopThemeSpec.builder(74, "Modern Neutral", "الحياد العصري")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#EAE5DC", "#F8F5EF", "#4E4A43", "#C7C0B4", "#26241F")
                    .clock(DesktopThemeSpec.ClockStyle.SIGNATURE_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 7414)
                    .fonts("sans", "sans")
                    .description("""
                    Build a modern neutral desktop with warm gray, sand, and charcoal tones. Use a large elegant clock and simple productivity cards. Avoid decorative clutter and prioritize practical everyday readability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(75, "Cloud White", "الأبيض السحابي")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#EDF3F8", "#FFFFFF", "#4A555E", "#D6E2EC", "#243240")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CLOUD_SKY, 7515)
                    .fonts("sans", "sans")
                    .description("""
                    Create a bright airy desktop inspired by soft clouds and daylight. Use white, pale blue, and subtle silver. Include a clean weather widget, calendar, clock, and translucent dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(76, "Deep Minimal", "البساطة العميقة")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#0B1220", "#141C2B", "#7FA3F5", "#33405A", "#E8EDF5")
                    .clock(DesktopThemeSpec.ClockStyle.PHANTOM_THIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 7616)
                    .fonts("sans", "mono")
                    .description("""
                    Design a minimalist dark desktop with deep navy and graphite surfaces. Use restrained blue accents, a compact clock, system indicators, and a carefully spaced dock. Maintain high readability without excessive glow.
                    """)
                    .build(),
            DesktopThemeSpec.builder(77, "Calm Structure", "الهيكل الهادئ")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#EFEDE6", "#FBFAF6", "#435748", "#CFCABC", "#2B2F2A")
                    .clock(DesktopThemeSpec.ClockStyle.NORDIC_SIMPLE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PLANT_WAVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 7717)
                    .fonts("sans", "sans")
                    .description("""
                    Create a structured desktop using soft rectangular cards and a balanced information hierarchy. Include time, tasks, calendar, weather, and system information. Use muted green, cream, and gray.
                    """)
                    .build(),
            DesktopThemeSpec.builder(78, "Mono Architecture", "العمارة الأحادية")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#8E8E8B", "#A6A6A2", "#2E2E2C", "#6E6E6A", "#141413")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_CONCRETE, 7818)
                    .fonts("sans", "mono")
                    .description("""
                    Build an architectural minimalist environment featuring concrete textures, strong lines, and monochromatic composition. Include a vertical clock, compact calendar, and small system panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(79, "Open Space", "الفضاء المفتوح")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#E9EFF4", "#F8FBFD", "#425663", "#CFDDE7", "#233240")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 7919)
                    .fonts("sans", "sans")
                    .description("""
                    Create a wide, uncluttered desktop with a landscape or abstract open-space wallpaper. Place widgets along the edges, leaving the center almost entirely free. Use pale blue, white, and soft gray.
                    """)
                    .build(),
            DesktopThemeSpec.builder(80, "Essential Flow", "التدفق الأساسي")
                    .category(DesktopThemeSpec.Category.MINIMAL)
                    .palette("#F3F1ED", "#FFFFFF", "#49535C", "#D3CEC6", "#242322")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 8020)
                    .fonts("sans", "sans")
                    .description("""
                    Design a simple productivity-focused desktop with a flowing arrangement of clock, tasks, calendar, and shortcuts. Use neutral colors, consistent rounded cards, and subtle transitions.
                    """)
                    .build(),
            DesktopThemeSpec.builder(81, "Crystal Glass", "الزجاج الكريستالي")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#0A1424", "#12233B", "#8FD3F4", "#E6F4FF", "#F2FAFF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_LAYERS, 8101)
                    .fonts("sans", "sans")
                    .description("""
                    Create a premium glass desktop with translucent panels, soft reflections, and a layered depth effect. Use icy blue, white, and dark navy. Include a large clock, weather, calendar, and a floating dock with realistic blur where supported.
                    """)
                    .build(),
            DesktopThemeSpec.builder(82, "Frosted Horizon", "الأفق المصنفر")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#243040", "#33465C", "#A9C4DA", "#D7E3EC", "#F2F7FA")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.EDGE_RAIL)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 8202)
                    .fonts("sans", "sans")
                    .description("""
                    Build a glass-inspired environment with frosted translucent surfaces over a calm atmospheric landscape. Include clock, tasks, weather, and media controls. Use muted blue and silver with carefully controlled transparency.
                    """)
                    .build(),
            DesktopThemeSpec.builder(83, "Liquid Chrome", "الكروم السائل")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#0D0F12", "#1B1F24", "#C9D3DC", "#22D3EE", "#F4F7FA")
                    .clock(DesktopThemeSpec.ClockStyle.CIRCULAR_METALLIC, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.STREAMLINED_LUMINOUS)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SIGNATURE_RYXO)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 8303)
                    .fonts("sans", "mono")
                    .description("""
                    Design a reflective metallic desktop with liquid-chrome shapes and polished surfaces. Use silver, graphite, and restrained cyan. Include compact system monitoring, a large clock, and a premium dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(84, "Aurora Glass", "زجاج الشفق")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#07101C", "#0F2233", "#2DD4BF", "#A78BFA", "#EEFBFF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_AURORA, 8404)
                    .fonts("sans", "sans")
                    .description("""
                    Create a layered glass desktop with a flowing aurora-inspired background. Use teal, violet, and deep blue. Place weather, clock, calendar, and tasks inside translucent cards with soft luminous edges.
                    """)
                    .build(),
            DesktopThemeSpec.builder(85, "Obsidian Luxury", "فخامة الأوبسيديان")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#08080A", "#141418", "#D4AF5A", "#8A7A4A", "#F6F1E4")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 8505)
                    .fonts("serif", "sans")
                    .description("""
                    Build a premium dark desktop with obsidian textures, subtle gold lines, and elegant typography. Include a large clock, calendar, system status, and a compact dock. The atmosphere should feel refined and understated.
                    """)
                    .build(),
            DesktopThemeSpec.builder(86, "Silver Mirage", "السراب الفضي")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#E7EBEF", "#F6F8FA", "#9FB2C4", "#C9D6E2", "#1E2730")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_LAYERS, 8606)
                    .fonts("sans", "sans")
                    .description("""
                    Create a light metallic desktop with soft silver gradients and translucent panels. Include time, weather, calendar, and media controls. Use pale gray, white, and muted blue.
                    """)
                    .build(),
            DesktopThemeSpec.builder(87, "Velvet Glass", "الزجاج المخملي")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#140A14", "#241226", "#C084FC", "#9F1239", "#FBF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 8707)
                    .fonts("serif", "sans")
                    .description("""
                    Design a luxurious desktop combining dark glass panels with soft violet and burgundy lighting. Include a large clock, tasks, weather, and media widgets. Use smooth rounded surfaces and carefully layered transparency.
                    """)
                    .build(),
            DesktopThemeSpec.builder(88, "Prism Flow", "تدفق المنشور")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#0A0A10", "#16161F", "#7DD3FC", "#F0ABFC", "#F8FAFF")
                    .clock(DesktopThemeSpec.ClockStyle.PRISM_SPLIT, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GLASS_PRISM, 8808)
                    .fonts("sans", "sans")
                    .description("""
                    Build a colorful glass environment inspired by refracted light passing through a prism. Use subtle rainbow gradients over a dark background. Include modular widgets with distinct but harmonious accent colors.
                    """)
                    .build(),
            DesktopThemeSpec.builder(89, "Arctic Crystal", "الكريستال القطبي")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#050C18", "#0B1830", "#A5F3FC", "#FFFFFF", "#F0FAFF")
                    .clock(DesktopThemeSpec.ClockStyle.PRISM_SPLIT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_STRUCTURE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CRYSTAL, 8909)
                    .fonts("sans", "sans")
                    .description("""
                    Create a cool glass desktop with icy translucent surfaces and crystalline geometric shapes. Use white, cyan, and deep blue. Include weather, time, calendar, and system monitoring in floating cards.
                    """)
                    .build(),
            DesktopThemeSpec.builder(90, "Midnight Glass", "زجاج منتصف الليل")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#0C0E12", "#1A1E25", "#3B82F6", "#94A3B8", "#EFF3F8")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 9010)
                    .fonts("sans", "sans")
                    .description("""
                    Design a premium dark glass environment with translucent charcoal surfaces and restrained electric-blue borders. Include clock, calendar, tasks, and media controls with a floating bottom dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(91, "Opal Surface", "سطح الأوبال")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#EFEAF6", "#FAF7FF", "#B39DDB", "#A5D8E6", "#2A2436")
                    .clock(DesktopThemeSpec.ClockStyle.PEARL_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_AURORA, 9111)
                    .fonts("serif", "sans")
                    .description("""
                    Create an elegant desktop inspired by opal reflections and soft iridescent materials. Use pale violet, pearl white, and muted cyan. Include a refined clock, weather, and translucent information panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(92, "Luminous Layers", "الطبقات المضيئة")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#070F1E", "#101E33", "#22D3EE", "#A78BFA", "#EEF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 9212)
                    .fonts("sans", "sans")
                    .description("""
                    Build a layered interface with translucent cards floating at different visual depths. Use deep navy, cyan, and soft violet. Include system monitoring, calendar, time, and productivity widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(93, "Pearl Interface", "الواجهة اللؤلؤية")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#F4F2F7", "#FFFFFF", "#C7BEDB", "#DCE6EC", "#241F2E")
                    .clock(DesktopThemeSpec.ClockStyle.PEARL_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 9313)
                    .fonts("serif", "sans")
                    .description("""
                    Create a bright premium desktop with pearl-like surfaces, soft shadows, and delicate highlights. Include a large clock, calendar, weather, and task cards. Keep the layout elegant and uncluttered.
                    """)
                    .build(),
            DesktopThemeSpec.builder(94, "Graphite Luxe", "فخامة الجرافيت")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#131315", "#1F2023", "#D9C7A3", "#8E8A82", "#F5F2EC")
                    .clock(DesktopThemeSpec.ClockStyle.CIRCULAR_METALLIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.HI_FI_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 9414)
                    .fonts("sans", "sans")
                    .description("""
                    Design a sophisticated dark metallic desktop with graphite surfaces and muted champagne accents. Include a large clock, hardware monitoring, calendar, and media controls in refined panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(95, "Hologlass", "الزجاج الهولوجرافي")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#0A0F1E", "#141C31", "#22D3EE", "#C084FC", "#F0F6FF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GLASS_PRISM, 9515)
                    .fonts("sans", "sans")
                    .description("""
                    Create a holographic glass environment with layered translucent panels and subtle color shifts. Include clock, system status, media playback, and tasks. Use cyan, violet, and dark blue.
                    """)
                    .build(),
            DesktopThemeSpec.builder(96, "Aurora Prism", "منشور الشفق")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#081018", "#102030", "#5EEAD4", "#818CF8", "#F0FBFF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_BOTANICAL)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_AURORA, 9616)
                    .fonts("sans", "sans")
                    .description("""
                    Build a premium aurora-inspired desktop with a luminous gradient background and transparent information cards. Include time, weather, calendar, and system widgets. Ensure the gradient remains visually subtle behind text.
                    """)
                    .build(),
            DesktopThemeSpec.builder(97, "Titanium Glass", "زجاج التيتانيوم")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#0A0F16", "#161E29", "#94A3B8", "#C0CCD8", "#F1F5F9")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_GLASS, 9717)
                    .fonts("sans", "mono")
                    .description("""
                    Combine industrial titanium surfaces with translucent glass panels. Use steel gray, dark navy, and silver. Include detailed system monitoring and a large clock with a clean dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(98, "Crystal Night", "ليلة الكريستال")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#07060F", "#12102A", "#8B5CF6", "#3B82F6", "#F2F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.PRISM_SPLIT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_STRUCTURE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CRYSTAL, 9818)
                    .fonts("sans", "sans")
                    .description("""
                    Create a dark crystal-inspired desktop with glowing edges and reflective geometric forms. Use violet, blue, and black. Include clock, weather, tasks, and compact performance information.
                    """)
                    .build(),
            DesktopThemeSpec.builder(99, "Luxury Spectrum", "الطيف الفاخر")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#0A0A12", "#16161F", "#E879F9", "#38BDF8", "#FAF8FF")
                    .clock(DesktopThemeSpec.ClockStyle.SIGNATURE_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SIGNATURE_RYXO)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.STUDIO_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GLASS_PRISM, 9919)
                    .fonts("sans", "sans")
                    .description("""
                    Design a premium desktop with carefully controlled spectral gradients and polished glass cards. Include a large clock, calendar, media controls, and a refined shortcut dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(100, "Infinite Glass", "الزجاج اللامتناهي")
                    .category(DesktopThemeSpec.Category.GLASS)
                    .palette("#06070F", "#101426", "#6366F1", "#A855F7", "#F0F2FF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DOCK_TILTED)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_LAYERS, 10020)
                    .fonts("sans", "sans")
                    .description("""
                    Build a deep layered glass environment with floating panels and subtle depth transitions. Use black, blue, and violet. Include system monitoring, clock, calendar, and customizable widget positioning.
                    """)
                    .build(),
            DesktopThemeSpec.builder(101, "Focus Station", "محطة التركيز")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#0D1626", "#182740", "#5B8DB8", "#93A7BD", "#EEF3F8")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 10101)
                    .fonts("sans", "sans")
                    .description("""
                    Create a distraction-controlled workspace with a large clock, task list, calendar, and focus timer. Use a calm navy and gray palette. Organize widgets into a clear daily workflow and allow unnecessary panels to be hidden quickly.
                    """)
                    .build(),
            DesktopThemeSpec.builder(102, "Deep Work", "العمل العميق")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#121316", "#1C1E22", "#8A8F98", "#C7CBD1", "#E9EBEE")
                    .clock(DesktopThemeSpec.ClockStyle.PHANTOM_THIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 10202)
                    .fonts("sans", "sans")
                    .description("""
                    Design a minimal environment for uninterrupted work. Use a dark neutral background, a prominent focus timer, and a compact task panel. Keep notifications and decorative elements out of the main visual area.
                    """)
                    .build(),
            DesktopThemeSpec.builder(103, "Daily Command", "القيادة اليومية")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#141A22", "#1F2833", "#4F9BD9", "#E0A44A", "#F0F4F8")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_PRECISE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PRODUCTIVITY_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 10303)
                    .fonts("sans", "sans")
                    .description("""
                    Build a daily productivity dashboard with calendar, priorities, reminders, weather, and time. Use clean cards with clear hierarchy and a balanced two-column layout.
                    """)
                    .build(),
            DesktopThemeSpec.builder(104, "Task Flow", "تدفق المهام")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#E9EDF2", "#F7F9FB", "#3B7DD8", "#9FB4C9", "#1F2833")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 10404)
                    .fonts("sans", "sans")
                    .description("""
                    Create a task-centered desktop with organized task groups, progress indicators, and a calendar. Use blue and soft gray. Ensure task information remains readable and widgets can be rearranged.
                    """)
                    .build(),
            DesktopThemeSpec.builder(105, "Study Mode", "وضع الدراسة")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#F3EFE3", "#FBF8F0", "#6E8F7C", "#A9BED6", "#2B2A24")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.PAPER_DESK, 10505)
                    .fonts("serif", "sans")
                    .description("""
                    Design a student-focused environment with a timetable, countdown timer, notes shortcut, task list, and calendar. Use soft blue, cream, and muted green. Avoid distracting animations and keep essential study tools accessible.
                    """)
                    .build(),
            DesktopThemeSpec.builder(106, "Executive Desk", "المكتب التنفيذي")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#14161A", "#1F242C", "#C6A664", "#8C939C", "#F4F1E9")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.HI_FI_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_CONCRETE, 10606)
                    .fonts("serif", "sans")
                    .description("""
                    Build a premium professional workspace with a large clock, schedule, tasks, calendar, and system indicators. Use charcoal, navy, and restrained gold. Keep the layout formal, balanced, and information-rich.
                    """)
                    .build(),
            DesktopThemeSpec.builder(107, "Creator Workspace", "مساحة المبدع")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#101216", "#1B1E24", "#A855F7", "#22D3EE", "#F2F4F8")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.STUDIO_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.STUDIO_DARK, 10707)
                    .fonts("sans", "mono")
                    .description("""
                    Create a flexible workspace for people working with multiple creative applications. Include customizable shortcuts, media controls, task cards, calendar, and system monitoring. Use dark graphite with energetic purple and cyan accents.
                    """)
                    .build(),
            DesktopThemeSpec.builder(108, "Project Control", "إدارة المشاريع")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#0C1524", "#16233A", "#F97316", "#E5E7EB", "#F3F6FA")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 10808)
                    .fonts("sans", "sans")
                    .description("""
                    Design a project-management-inspired desktop with project cards, deadlines, progress indicators, and a calendar. Use dark blue, white, and orange accents. Allow users to connect supported task sources without inventing project data.
                    """)
                    .build(),
            DesktopThemeSpec.builder(109, "Time Architect", "مهندس الوقت")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#0A1220", "#131F33", "#60A5FA", "#A5B4CB", "#EDF2F9")
                    .clock(DesktopThemeSpec.ClockStyle.TIMELINE_DUAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_RINGS, 10909)
                    .fonts("mono", "sans")
                    .description("""
                    Build a time-management desktop with a prominent clock, multiple countdowns, calendar, and scheduling widgets. Use structured lines and subtle blue lighting. Make time-related information the visual centerpiece.
                    """)
                    .build(),
            DesktopThemeSpec.builder(110, "Clear Agenda", "جدول واضح")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#FAFBFC", "#FFFFFF", "#7FA6C9", "#C6D3DF", "#1B2530")
                    .clock(DesktopThemeSpec.ClockStyle.ARCHIVE_PLAIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 11010)
                    .fonts("sans", "sans")
                    .description("""
                    Create a bright daily agenda environment with a large schedule panel and a compact task list. Use white, pale blue, and gray. Include weather and a discreet dock while preserving generous empty space.
                    """)
                    .build(),
            DesktopThemeSpec.builder(111, "Workstation One", "محطة العمل الأولى")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#101519", "#1B2229", "#4FA3A5", "#93A1AC", "#EEF3F5")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_GLASS, 11111)
                    .fonts("sans", "mono")
                    .description("""
                    Develop a practical all-purpose workstation with system monitoring, clock, tasks, calendar, and shortcuts. Use a dark professional palette with clear visual separation between functional areas.
                    """)
                    .build(),
            DesktopThemeSpec.builder(112, "Mindful Desk", "المكتب الواعي")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#EDF0E8", "#F8FAF4", "#7FA383", "#C8C3B2", "#262B24")
                    .clock(DesktopThemeSpec.ClockStyle.NATURAL_GEOMETRIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BOTANICAL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PLANT_WAVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 11212)
                    .fonts("sans", "sans")
                    .description("""
                    Create a calm workspace focused on balanced daily routines. Include a clock, task list, calendar, optional break reminders, and weather. Use soft green, beige, and light gray.
                    """)
                    .build(),
            DesktopThemeSpec.builder(113, "Scholar Space", "مساحة الباحث")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#101A2E", "#1B2740", "#C8A96B", "#E8DFC9", "#F2EEE2")
                    .clock(DesktopThemeSpec.ClockStyle.ANTIQUE_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_REFINED)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.PAPER_DESK, 11313)
                    .fonts("serif", "sans")
                    .description("""
                    Build an academic workstation with timetable, calendar, notes shortcuts, research links, and task management. Use deep navy, parchment, and muted gold. Keep the layout suitable for long study sessions.
                    """)
                    .build(),
            DesktopThemeSpec.builder(114, "Meeting Ready", "جاهز للاجتماع")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#1B1F24", "#262C33", "#4F7FA8", "#8C949C", "#F1F4F7")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PRODUCTIVITY_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 11414)
                    .fonts("sans", "sans")
                    .description("""
                    Design a professional desktop with a prominent schedule, upcoming events, clock, microphone status where supported, and quick application shortcuts. Use neutral gray, navy, and subtle blue.
                    """)
                    .build(),
            DesktopThemeSpec.builder(115, "Flow State", "حالة الانسياب")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#0A0F1E", "#141C33", "#818CF8", "#5EEAD4", "#EFF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BOTANICAL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_AURORA, 11515)
                    .fonts("sans", "sans")
                    .description("""
                    Create a workspace that visually guides the user through focused work sessions. Include a focus timer, current task, music controls, and a compact daily agenda. Use flowing gradients and calm blue-purple tones.
                    """)
                    .build(),
            DesktopThemeSpec.builder(116, "Minimal Office", "المكتب البسيط")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#F0EDE8", "#FBF9F5", "#A08A72", "#CFC7BA", "#2A2723")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_WOODEN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LIGHTNING_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 11616)
                    .fonts("serif", "sans")
                    .description("""
                    Build a clean office-inspired desktop with a simple clock, calendar, task list, and weather. Use warm gray, white, and muted brown. Avoid unnecessary decoration and excessive information density.
                    """)
                    .build(),
            DesktopThemeSpec.builder(117, "Productivity Grid", "شبكة الإنتاجية")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#0E1319", "#1A222B", "#38BDF8", "#94A3B8", "#EEF4F8")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SIGNATURE_RYXO)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.GRID_FLOOR, 11717)
                    .fonts("sans", "mono")
                    .description("""
                    Design a modular desktop grid where every widget occupies a clearly defined area. Include tasks, calendar, time, system status, and shortcuts. Support rearrangement without breaking the visual grid.
                    """)
                    .build(),
            DesktopThemeSpec.builder(118, "Workflow Central", "مركز سير العمل")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#0A1526", "#132238", "#22D3EE", "#7C93A8", "#ECF3FA")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 11818)
                    .fonts("mono", "sans")
                    .description("""
                    Create a workflow-oriented desktop with task stages, recent activity, shortcuts, and calendar information. Use dark blue and cyan. The design should make it easy to identify current priorities.
                    """)
                    .build(),
            DesktopThemeSpec.builder(119, "Priority First", "الأولوية أولًا")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#1A1815", "#262320", "#F97316", "#A8A29E", "#F5F3EF")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 11919)
                    .fonts("sans", "sans")
                    .description("""
                    Build a desktop that emphasizes the user's most important tasks. Place a large priority panel near the top, with calendar, clock, and secondary tasks below. Use restrained orange and charcoal accents.
                    """)
                    .build(),
            DesktopThemeSpec.builder(120, "Balanced Routine", "الروتين المتوازن")
                    .category(DesktopThemeSpec.Category.PRODUCTIVITY)
                    .palette("#EFEAE1", "#FAF7F1", "#7FA383", "#C9C0B2", "#2A2823")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PLANT_WAVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 12020)
                    .fonts("sans", "sans")
                    .description("""
                    Create a balanced daily desktop with time, weather, schedule, tasks, and optional wellness reminders. Use warm neutral colors and soft green accents. Keep the experience calm and practical.
                    """)
                    .build(),
            DesktopThemeSpec.builder(121, "System Pulse", "نبض النظام")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0B0E12", "#161B22", "#22D3EE", "#94A3B8", "#EEF4F8")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 12101)
                    .fonts("mono", "mono")
                    .description("""
                    Create a hardware-monitoring desktop with detailed CPU, GPU, RAM, storage, and network panels. Use dark graphite and cyan. Include a large digital clock and a structured performance dashboard.
                    """)
                    .build(),
            DesktopThemeSpec.builder(122, "Hardware Observatory", "مرصد العتاد")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A0F14", "#141C24", "#7DD3FC", "#F59E0B", "#EDF3F8")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SCHEMATIC, 12202)
                    .fonts("mono", "sans")
                    .description("""
                    Design a technical workstation that presents hardware information as a scientific observation dashboard. Include supported temperatures, utilization, clock speeds, storage, and network data. Clearly distinguish unavailable sensors from actual zero values.
                    """)
                    .build(),
            DesktopThemeSpec.builder(123, "Performance Matrix", "مصفوفة الأداء")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#06080B", "#111820", "#3B82F6", "#4ADE80", "#EAF2F8")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.TELEMETRY_WALL, 12303)
                    .fonts("mono", "mono")
                    .description("""
                    Build a dense but organized performance matrix with individual panels for hardware components. Use black, blue, and muted green. Include historical graphs where supported and provide clear labels and units.
                    """)
                    .build(),
            DesktopThemeSpec.builder(124, "CPU Command", "قيادة المعالج")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A0C10", "#15181E", "#F97316", "#3B82F6", "#F2F5F8")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CIRCUIT_TRACES, 12404)
                    .fonts("mono", "mono")
                    .description("""
                    Create a CPU-focused monitoring desktop with processor utilization, frequency, core information, and temperature where available. Use a technical dark interface with orange and blue indicators.
                    """)
                    .build(),
            DesktopThemeSpec.builder(125, "GPU Vision", "رؤية الرسوميات")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0B0716", "#171028", "#C084FC", "#22D3EE", "#F4F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GLASS_PRISM, 12505)
                    .fonts("sans", "mono")
                    .description("""
                    Design a GPU monitoring environment showing supported utilization, memory, temperature, and performance information. Use dark purple and cyan with a large GPU-focused visualization. Never fabricate unavailable sensor readings.
                    """)
                    .build(),
            DesktopThemeSpec.builder(126, "Memory Watch", "مراقبة الذاكرة")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A1220", "#152238", "#94A3B8", "#3B82F6", "#EFF4FA")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_RINGS, 12606)
                    .fonts("sans", "mono")
                    .description("""
                    Build a RAM and storage-focused desktop with clear memory usage panels, disk capacity, and system resource indicators. Use deep blue and silver. Include a clock and compact task widget.
                    """)
                    .build(),
            DesktopThemeSpec.builder(127, "Network Radar", "رادار الشبكة")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#07131F", "#0F2233", "#22D3EE", "#4ADE80", "#ECF8FF")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPECTRUM_TRACES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 12707)
                    .fonts("mono", "mono")
                    .description("""
                    Create a network monitoring desktop with live upload/download indicators, connection status, and historical traffic graphs where supported. Use dark navy, cyan, and green. Include time and system status.
                    """)
                    .build(),
            DesktopThemeSpec.builder(128, "Thermal Control", "التحكم الحراري")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0C0A08", "#1A1611", "#F59E0B", "#FBBF24", "#FBF5EA")
                    .clock(DesktopThemeSpec.ClockStyle.PRESSURE_GAUGE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.TELEMETRY_WALL, 12808)
                    .fonts("mono", "sans")
                    .description("""
                    Design a temperature-focused dashboard showing available CPU, GPU, and other hardware sensor readings. Use charcoal and amber with clear temperature scales. Clearly label unsupported sensors and avoid fake readings.
                    """)
                    .build(),
            DesktopThemeSpec.builder(129, "Resource Command", "قيادة الموارد")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#101317", "#1C2128", "#3B82F6", "#8B98A5", "#EFF3F7")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.UNDERWATER_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 12909)
                    .fonts("sans", "mono")
                    .description("""
                    Build a unified resource dashboard covering CPU, GPU, RAM, storage, and network. Arrange each resource into a separate readable panel with a shared visual style. Use dark gray and electric blue.
                    """)
                    .build(),
            DesktopThemeSpec.builder(130, "Disk Sentinel", "حارس الأقراص")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0B0E11", "#171B20", "#94A3B8", "#4ADE80", "#F0F4F7")
                    .clock(DesktopThemeSpec.ClockStyle.CIRCULAR_METALLIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SOLAR_RAYS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 13010)
                    .fonts("sans", "mono")
                    .description("""
                    Create a storage-monitoring desktop with disk usage, free space, drive labels, and supported health information. Use metallic gray, dark blue, and green accents. Include a clean clock and storage overview.
                    """)
                    .build(),
            DesktopThemeSpec.builder(131, "Process Observatory", "مرصد العمليات")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0D1014", "#181D23", "#22D3EE", "#A78BFA", "#F1F5F8")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.STUDIO_DARK, 13111)
                    .fonts("mono", "sans")
                    .description("""
                    Design a desktop focused on application and process activity using supported system information. Include resource consumption summaries, recent activity, and hardware monitoring. Do not expose controls that could terminate protected or critical system processes.
                    """)
                    .build(),
            DesktopThemeSpec.builder(132, "FPS Command", "قيادة الإطارات")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#08080A", "#141418", "#EF4444", "#22D3EE", "#F5F7FA")
                    .clock(DesktopThemeSpec.ClockStyle.DASHBOARD_RACING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.PERFORMANCE_BOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SPEED_LINES, 13212)
                    .fonts("mono", "sans")
                    .description("""
                    Build a gaming-performance dashboard with FPS information where a reliable supported source exists, plus GPU and CPU monitoring. Use dark black, red, and cyan. Clearly indicate when FPS data is unavailable.
                    """)
                    .build(),
            DesktopThemeSpec.builder(133, "System Diagnostics", "تشخيص النظام")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#08100E", "#122019", "#4ADE80", "#94A3B8", "#EFFAF3")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.GREEN_FLOW)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.DIAGNOSTIC_WALL, 13313)
                    .fonts("mono", "mono")
                    .description("""
                    Create a technical diagnostics environment with system status, available diagnostics, storage information, and resource monitoring. Use clean dark panels and green status indicators. Do not represent unperformed diagnostics as successful.
                    """)
                    .build(),
            DesktopThemeSpec.builder(134, "Silicon Monitor", "مراقبة السيليكون")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A0D14", "#151A24", "#60A5FA", "#94A3B8", "#EFF4FB")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SCHEMATIC, 13414)
                    .fonts("mono", "mono")
                    .description("""
                    Design a hardware-focused desktop inspired by processor architecture. Use circuit patterns, metallic surfaces, and blue highlights. Include CPU, GPU, memory, and supported sensor readings.
                    """)
                    .build(),
            DesktopThemeSpec.builder(135, "Data Stream", "تدفق البيانات")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#050A08", "#0C1712", "#22C55E", "#22D3EE", "#ECFFF5")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.GREEN_FLOW)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.TELEMETRY_WALL, 13515)
                    .fonts("mono", "mono")
                    .description("""
                    Create a live-data-inspired desktop with scrolling visualizations and modular information panels. Use black, green, and cyan. All displayed data must come from actual supported sources.
                    """)
                    .build(),
            DesktopThemeSpec.builder(136, "Kernel View", "عرض النواة")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#06070A", "#101318", "#9CA3AF", "#22D3EE", "#E9EEF3")
                    .clock(DesktopThemeSpec.ClockStyle.PHANTOM_THIN, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PETAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 13616)
                    .fonts("mono", "mono")
                    .description("""
                    Build a developer-oriented technical desktop with system information, process summaries, network status, and storage panels. Use a terminal-inspired aesthetic without presenting fake terminal output.
                    """)
                    .build(),
            DesktopThemeSpec.builder(137, "Voltage Station", "محطة الجهد")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A0B0D", "#16181C", "#F59E0B", "#67E8F9", "#F4F6F8")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CIRCUIT_TRACES, 13717)
                    .fonts("mono", "sans")
                    .description("""
                    Create a hardware dashboard inspired by electronic laboratory equipment. Include supported voltage, temperature, and frequency readings. Use dark gray, amber, and muted cyan. Unsupported sensors must be clearly identified.
                    """)
                    .build(),
            DesktopThemeSpec.builder(138, "Benchmark Lab", "مختبر الأداء")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A1020", "#152036", "#F97316", "#94A3B8", "#EFF4FC")
                    .clock(DesktopThemeSpec.ClockStyle.TIMELINE_DUAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PRODUCTIVITY_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 13818)
                    .fonts("sans", "mono")
                    .description("""
                    Design a benchmarking workstation with test history, performance summaries, hardware details, and a dedicated results area. Use dark navy and orange. Only display actual benchmark results generated by completed tests.
                    """)
                    .build(),
            DesktopThemeSpec.builder(139, "Uptime Monitor", "مراقبة وقت التشغيل")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A1420", "#152436", "#4ADE80", "#60A5FA", "#EFF6FB")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.DELICATE_PINK)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.DIAGNOSTIC_WALL, 13919)
                    .fonts("sans", "mono")
                    .description("""
                    Build a desktop focused on uptime, system activity, network status, and resource utilization. Use dark blue, soft green, and gray. Include a large uptime display and compact calendar.
                    """)
                    .build(),
            DesktopThemeSpec.builder(140, "Tech Control Room", "غرفة التحكم التقنية")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0B0D11", "#171A20", "#3B82F6", "#94A3B8", "#EEF2F7")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_BOTANICAL)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SCHEMATIC, 14020)
                    .fonts("sans", "mono")
                    .description("""
                    Create a comprehensive control-room desktop with multiple organized monitoring panels, system status, storage, network, and hardware information. Use dark graphite, blue lighting, and clear visual hierarchy.
                    """)
                    .build(),
            DesktopThemeSpec.builder(141, "Sakura Evening", "مساء الساكورا")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#2A1526", "#3B1E2E", "#E8A0B4", "#F0B26A", "#FDF1F3")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_BOTANICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DELICATE_PINK)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PETAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SAKURA_DUSK, 14101)
                    .fonts("serif", "sans")
                    .description("""
                    Create a peaceful Japanese-inspired desktop with cherry blossoms, a sunset sky, and gentle atmospheric lighting. Use soft pink, violet, and warm orange. Include a Japanese-inspired clock, weather, calendar, and a clean media widget.
                    """)
                    .build(),
            DesktopThemeSpec.builder(142, "Shonen Energy", "طاقة الشونين")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#120A06", "#1F120A", "#F97316", "#3B82F6", "#FFF3E8")
                    .clock(DesktopThemeSpec.ClockStyle.DASHBOARD_RACING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PERFORMANCE_BOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.QUICK_INFO)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.HI_FI_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.SPEED_LINES, 14202)
                    .fonts("sans", "sans")
                    .description("""
                    Build an energetic anime-inspired desktop with dynamic composition, dramatic lighting, and bold color contrast. Use orange, blue, and black. Include a large clock, media controls, tasks, and customizable shortcuts. Use original artwork or properly licensed assets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(143, "Moonlit Anime", "أنمي تحت ضوء القمر")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0A1024", "#141C33", "#8FA8D8", "#A78BFA", "#EAF0FF")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MOONLIT_LAND, 14303)
                    .fonts("serif", "sans")
                    .description("""
                    Design a calm anime-inspired night environment featuring a moonlit landscape and atmospheric sky. Use navy, silver, and violet. Include clock, calendar, weather, and a compact music controller.
                    """)
                    .build(),
            DesktopThemeSpec.builder(144, "Spirit Realm", "عالم الأرواح")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#07161A", "#0E2A2E", "#2DD4BF", "#A78BFA", "#EAFBF8")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.UNDERWATER_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MOON_PHASE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ANIME_CASTLE, 14404)
                    .fonts("serif", "sans")
                    .description("""
                    Create a mysterious fantasy-inspired anime environment with floating lights, magical architecture, and atmospheric scenery. Use teal, violet, and deep blue. Include a floating clock and carefully positioned widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(145, "Crimson Blade", "النصل القرمزي")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0C0507", "#1A0A0E", "#DC2626", "#7F1D1D", "#FBEDEE")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.QUICK_INFO)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRIMSON_STROKES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_ALLEY, 14505)
                    .fonts("sans", "sans")
                    .description("""
                    Build a dramatic anime-action desktop with crimson lighting, dark scenery, and sharp visual composition. Include a large clock, task panel, media controls, and a red-accented dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(146, "Celestial Anime", "أنمي سماوي")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#101A2E", "#1B2740", "#BFD7FF", "#C4B5FD", "#F7FAFF")
                    .clock(DesktopThemeSpec.ClockStyle.ORNATE_CELESTIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSPARENT_BOTTOM)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_NEBULA, 14606)
                    .fonts("serif", "sans")
                    .description("""
                    Create a dreamy celestial anime environment: a deep navy nebula with stars, soft violet and pale blue light, and no bright sky band behind the clock. Use pale blue, lavender, and white. Include weather, clock, calendar, and a minimal dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(147, "Mecha Frontier", "حدود الميكا")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0C0F12", "#181D22", "#EF4444", "#1E3A8A", "#EDF1F5")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LIGHTNING_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 14707)
                    .fonts("mono", "mono")
                    .description("""
                    Design a futuristic mecha-inspired desktop with industrial machinery, large mechanical silhouettes, and technical interface elements. Use steel gray, red, and dark blue. Include hardware monitoring and a mission-style clock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(148, "Dreamscape Academy", "أكاديمية الأحلام")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#1A1410", "#2A2018", "#F2C879", "#8FB3D9", "#FBF3E6")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 14808)
                    .fonts("serif", "sans")
                    .description("""
                    Build a peaceful anime-school-inspired environment featuring a beautiful campus atmosphere, warm daylight, and organized information cards. Include a timetable, calendar, clock, and tasks.
                    """)
                    .build(),
            DesktopThemeSpec.builder(149, "Neon Idol", "الآيدول النيون")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#150A1E", "#241033", "#F472B6", "#22D3EE", "#FDF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.STREAMLINED_LUMINOUS)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.QUICK_INFO)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.STUDIO_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.IDOL_STAGE, 14909)
                    .fonts("sans", "sans")
                    .description("""
                    Create a colorful entertainment desktop inspired by futuristic music performances. Use pink, cyan, and violet lighting. Include media controls, music visualization where supported, clock, and a customizable dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(150, "Fantasy Chronicles", "سجلات الخيال")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#12100C", "#1E1A14", "#C9A227", "#4E6B8A", "#F7F1E4")
                    .clock(DesktopThemeSpec.ClockStyle.ANTIQUE_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ANIME_CASTLE, 15010)
                    .fonts("serif", "serif")
                    .description("""
                    Design an anime fantasy desktop with castles, distant mountains, magical scenery, and parchment-inspired interface details. Include a clock, calendar, tasks, and weather.
                    """)
                    .build(),
            DesktopThemeSpec.builder(151, "Mystic Garden", "الحديقة الغامضة")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#06140F", "#0C241C", "#34D399", "#A78BFA", "#EAFBF4")
                    .clock(DesktopThemeSpec.ClockStyle.NATURAL_GEOMETRIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BOTANICAL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MOON_PHASE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_BOTANICAL)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CRYSTAL, 15111)
                    .fonts("sans", "sans")
                    .description("""
                    Create an enchanted anime garden with glowing flowers, floating particles, and atmospheric nighttime lighting. Use emerald, violet, and soft blue. Include a gentle clock, weather, and calendar.
                    """)
                    .build(),
            DesktopThemeSpec.builder(152, "Anime Night Drive", "قيادة الأنمي الليلية")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0A0A14", "#151527", "#22D3EE", "#F472B6", "#F2F5FF")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.EDGE_RAIL)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.QUICK_INFO)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPECTRUM_TRACES)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.CITY_RAIN_REFLECT, 15212)
                    .fonts("sans", "mono")
                    .description("""
                    Build a cinematic anime-inspired nighttime city with roads, distant lights, and atmospheric reflections. Include a digital clock, media controller, weather, and shortcuts.
                    """)
                    .build(),
            DesktopThemeSpec.builder(153, "Pixel Anime World", "عالم الأنمي البكسلي")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#101018", "#1B1B26", "#F472B6", "#38BDF8", "#F7F5FF")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.ARCADE_PIXEL)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.PIXEL_ART, 15313)
                    .fonts("mono", "mono")
                    .description("""
                    Create a pixel-art anime environment with detailed scenery and retro game-inspired interface elements. Include a pixel clock, task panel, calendar, and media controls.
                    """)
                    .build(),
            DesktopThemeSpec.builder(154, "Eternal Summer", "الصيف الأبدي")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0A2436", "#134A5E", "#4EC3E0", "#F2C879", "#F7FCFF")
                    .clock(DesktopThemeSpec.ClockStyle.SUNLIT_TYPO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SEASIDE_DAY, 15414)
                    .fonts("sans", "sans")
                    .description("""
                    Design a bright anime-inspired summer desktop featuring blue skies, seaside scenery, and warm sunlight. Use turquoise, sky blue, and white. Include weather, clock, and a clean calendar widget.
                    """)
                    .build(),
            DesktopThemeSpec.builder(155, "Dark Fantasy", "الفانتازيا المظلمة")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0B0A0C", "#171518", "#B91C1C", "#C7A252", "#F2EEE7")
                    .clock(DesktopThemeSpec.ClockStyle.STORM_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_METAL_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.QUICK_INFO, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRIMSON_STROKES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ANIME_CASTLE, 15515)
                    .fonts("serif", "serif")
                    .description("""
                    Build a dark fantasy environment with ancient architecture, dramatic skies, and mysterious visual details. Use charcoal, crimson, and muted gold. Include clock, tasks, and a fantasy-inspired information dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(156, "Starlight Memories", "ذكريات ضوء النجوم")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0A0E1E", "#141B30", "#93A8D6", "#C4B5FD", "#EEF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.RING_ASTRONOMICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.STAR_MAP)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_NEBULA, 15616)
                    .fonts("serif", "sans")
                    .description("""
                    Create an emotional, peaceful anime-inspired environment with a starry sky and distant illuminated scenery. Use dark blue, lavender, and silver. Include a clock, calendar, and compact media widget.
                    """)
                    .build(),
            DesktopThemeSpec.builder(157, "Spirit Blossom", "زهرة الروح")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#180C1A", "#2A1230", "#F472B6", "#2DD4BF", "#FDF3FF")
                    .clock(DesktopThemeSpec.ClockStyle.PEARL_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PETAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SAKURA_DUSK, 15717)
                    .fonts("serif", "sans")
                    .description("""
                    Design a fantasy-anime desktop inspired by glowing blossoms, elegant nature, and magical atmosphere. Use pink, turquoise, and violet. Include a floating clock and translucent widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(158, "Manga Studio", "استوديو المانجا")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#101012", "#1A1A1E", "#2B2B31", "#8A8A92", "#F4F4F2")
                    .clock(DesktopThemeSpec.ClockStyle.VERTICAL_BAND, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.QUICK_INFO)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MANGA_PANELS, 15818)
                    .fonts("sans", "mono")
                    .description("""
                    Create a monochrome manga-inspired desktop with comic-panel composition, ink textures, and high-contrast visuals. Include a clock, calendar, task cards, and shortcuts styled like clean manga panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(159, "Anime City Lights", "أضواء مدينة الأنمي")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#0E0A1A", "#1A1230", "#A78BFA", "#22D3EE", "#F6F2FF")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_DELICATE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SIGNATURE_RYXO)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.QUICK_INFO)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_NEON_DENSE, 15919)
                    .fonts("sans", "sans")
                    .description("""
                    Build a lively anime city environment with illuminated buildings, colorful signs, and atmospheric night lighting. Use violet, cyan, and pink. Include clock, weather, media, and shortcut panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(160, "Dream of Sakura", "حلم الساكورا")
                    .category(DesktopThemeSpec.Category.ANIME)
                    .palette("#22121A", "#33202A", "#F9A8D4", "#FBBF24", "#FFF7F9")
                    .clock(DesktopThemeSpec.ClockStyle.NORDIC_SIMPLE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SAKURA_DUSK, 16020)
                    .fonts("serif", "sans")
                    .description("""
                    Create a soft cinematic cherry-blossom desktop with floating petals, warm sunset lighting, and a peaceful Japanese landscape. Include a large elegant clock, calendar, weather, and subtle dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(161, "Forest Whisper", "همس الغابة")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#0C1A12", "#16291D", "#7FB069", "#C9A227", "#F5F2E6")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_BOTANICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_BOTANICAL)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.FOREST_WHISPER, 16121)
                    .fonts("serif", "sans")
                    .description("""
                    Create a peaceful forest desktop featuring dense trees, filtered sunlight, and natural depth. Use forest green, brown, and warm cream. Include weather, clock, calendar, and small translucent widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(162, "Ocean Depth", "أعماق المحيط")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#04121F", "#0A2A40", "#22D3EE", "#14B8A6", "#E8FBFF")
                    .clock(DesktopThemeSpec.ClockStyle.PHANTOM_THIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.UNDERWATER_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.OCEAN_DEPTH, 16222)
                    .fonts("sans", "sans")
                    .description("""
                    Build an underwater-inspired desktop with deep ocean gradients, subtle light rays, and distant marine scenery. Use navy, turquoise, and cyan. Include weather, clock, and a clean media panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(163, "Mountain Dawn", "فجر الجبال")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#141C28", "#26313F", "#F4A261", "#93A8C4", "#FFF6EC")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_PRECISE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MOUNTAIN_DAWN, 16323)
                    .fonts("sans", "serif")
                    .description("""
                    Design a mountain landscape at sunrise with layered peaks and soft atmospheric lighting. Use pale orange, blue, and gray. Include a large clock, weather, calendar, and task list.
                    """)
                    .build(),
            DesktopThemeSpec.builder(164, "Desert Mirage", "سراب الصحراء")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#1A1206", "#33260F", "#E8A33D", "#C2410C", "#FFF3DD")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.DESERT_MIRAGE, 16424)
                    .fonts("mono", "sans")
                    .description("""
                    Create a warm desert desktop with dunes, distant mountains, and a dramatic sunset. Use sand, amber, and deep brown. Include a minimal clock, weather, and a compact dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(165, "Arctic Silence", "صمت القطب")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#0B1420", "#182634", "#BFE3F2", "#7C9BB5", "#F7FBFE")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.ARCTIC_SILENCE, 16525)
                    .fonts("sans", "sans")
                    .description("""
                    Build a frozen landscape with snowy mountains, pale skies, and soft atmospheric lighting. Use icy blue, white, and gray. Include weather, clock, calendar, and translucent panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(166, "Tropical Escape", "الهروب الاستوائي")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#062A2E", "#0E4A46", "#2DD4BF", "#F97316", "#FFF7E8")
                    .clock(DesktopThemeSpec.ClockStyle.NORDIC_SIMPLE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.TROPICAL_ESCAPE, 16626)
                    .fonts("sans", "sans")
                    .description("""
                    Design a tropical desktop with palm trees, turquoise water, and bright natural sunlight. Use emerald, turquoise, and warm yellow. Include weather, clock, and a compact media controller.
                    """)
                    .build(),
            DesktopThemeSpec.builder(167, "Rainforest Life", "حياة الغابات المطيرة")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#06170F", "#0E2C1C", "#34D399", "#A3E635", "#EFFBF2")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_WOODEN, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.BOTANICAL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.GREEN_FLOW)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.RAINFOREST_LIFE, 16727)
                    .fonts("serif", "sans")
                    .description("""
                    Create a lush rainforest environment with dense foliage, mist, and natural light. Use deep green, teal, and muted gold. Include weather, calendar, and a clean system information panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(168, "Autumn Leaves", "أوراق الخريف")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#1B0F08", "#2E1A0E", "#F59E0B", "#B45309", "#FFF3E2")
                    .clock(DesktopThemeSpec.ClockStyle.ANTIQUE_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_REFINED)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.AUTUMN_LEAVES, 16828)
                    .fonts("serif", "serif")
                    .description("""
                    Build a warm autumn desktop with colorful falling leaves, golden trees, and soft sunlight. Use orange, rust, and brown. Include a large clock, calendar, and weather widget.
                    """)
                    .build(),
            DesktopThemeSpec.builder(169, "Winter Cabin", "كوخ الشتاء")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#0A121C", "#16222F", "#FCD34D", "#93C5FD", "#F8FAFC")
                    .clock(DesktopThemeSpec.ClockStyle.TRADITIONAL_BOLD, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.WINTER_CABIN, 16929)
                    .fonts("sans", "serif")
                    .description("""
                    Design a cozy winter environment featuring a wooden cabin, snow, and warm window lighting. Use dark brown, cream, and icy blue. Include weather, clock, tasks, and a warm-toned dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(170, "Sakura Garden", "حديقة الساكورا")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#1A1016", "#2A1A22", "#F9A8D4", "#86EFAC", "#FFF7FA")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_DELICATE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DELICATE_PINK)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PETAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SAKURA_GARDEN, 17030)
                    .fonts("serif", "sans")
                    .description("""
                    Create a Japanese garden with cherry trees, a peaceful pond, and delicate pink blossoms. Include a simple clock, weather, and calendar. Use pink, green, and soft gray.
                    """)
                    .build(),
            DesktopThemeSpec.builder(171, "Golden Coast", "الساحل الذهبي")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#FBF1DE", "#FFFFFF", "#E0902B", "#2E7FA8", "#2A2118")
                    .clock(DesktopThemeSpec.ClockStyle.PRISM_SPLIT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SEASIDE_DAY, 17101)
                    .fonts("serif", "sans")
                    .description("""
                    Build a coastal desktop with golden sunlight, ocean waves, and a distant horizon. Use warm gold, sky blue, and white. Include weather, time, calendar, and a small dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(172, "Midnight Ocean", "المحيط الليلي")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#050D1A", "#0B1B2E", "#B9C9D9", "#1F7A8C", "#EAF3FB")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.UNDERWATER_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.OCEAN_DEPTH, 17202)
                    .fonts("sans", "sans")
                    .description("""
                    Create a deep nighttime ocean environment with moonlight reflecting on calm water. Use navy, silver, and dark teal. Include a luminous clock, weather, and minimal system widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(173, "Wild Savannah", "السافانا البرية")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#1A1206", "#2A1F0C", "#D89A2B", "#7A8B4A", "#FBF3DF")
                    .clock(DesktopThemeSpec.ClockStyle.ORNATE_CELESTIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.DESERT_MIRAGE, 17303)
                    .fonts("serif", "sans")
                    .description("""
                    Design an African savannah environment featuring open grasslands, distant trees, and warm sunset lighting. Use ochre, gold, and muted green. Include weather, clock, and calendar.
                    """)
                    .build(),
            DesktopThemeSpec.builder(174, "Misty Valley", "الوادي الضبابي")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#101A18", "#1B2725", "#A9C7BE", "#7E9BB5", "#EFF6F3")
                    .clock(DesktopThemeSpec.ClockStyle.ARCHIVE_PLAIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MOUNTAIN_DAWN, 17404)
                    .fonts("sans", "serif")
                    .description("""
                    Build a quiet mountain valley covered in soft morning mist. Use muted green, gray, and pale blue. Include a minimal clock, calendar, weather, and translucent information cards.
                    """)
                    .build(),
            DesktopThemeSpec.builder(175, "Blooming Fields", "الحقول المزهرة")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#FDF6EF", "#FFFFFF", "#E88AA8", "#6FA85C", "#2A2622")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DELICATE_PINK)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PETAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 17505)
                    .fonts("sans", "sans")
                    .description("""
                    Create a colorful field of flowers under a bright sky. Use soft pink, yellow, green, and blue. Include a large clock, weather, and a small productivity panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(176, "Volcanic Earth", "الأرض البركانية")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#0A0503", "#17100C", "#FF6A1A", "#B3261E", "#FFEDE3")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.COMPACT_DARK_CRIMSON)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRIMSON_STROKES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.INFERNO_HEAT, 17606)
                    .fonts("mono", "sans")
                    .description("""
                    Design a dramatic volcanic landscape with glowing lava and dark rock formations. Use black, deep red, and orange. Include system monitoring, clock, and a compact dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(177, "Celestial Earth", "الأرض السماوية")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#030814", "#08152B", "#E8F4FF", "#39C6E0", "#F2F9FF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_ECLIPSE, 17711)
                    .fonts("sans", "sans")
                    .description("""
                    Create an Earth-from-space desktop with atmospheric clouds, illuminated continents, and a starry background. Use deep blue, white, and subtle cyan. Include world clock, weather, and system information.
                    """)
                    .build(),
            DesktopThemeSpec.builder(178, "River Serenity", "سكينة النهر")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#0E1512", "#18211C", "#7FB069", "#8FB6C9", "#F2F0E6")
                    .clock(DesktopThemeSpec.ClockStyle.VERTICAL_BAND, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GREEN_ACCENTED)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PLANT_WAVES)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.FOREST_WHISPER, 17808)
                    .fonts("serif", "sans")
                    .description("""
                    Build a peaceful river landscape surrounded by trees and soft daylight. Use natural green, blue, and beige. Include a calm clock, weather, calendar, and minimal dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(179, "Cloud Kingdom", "مملكة السحاب")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#EAF0F8", "#FFFFFF", "#B9A6E8", "#8FB4D9", "#2A2E38")
                    .clock(DesktopThemeSpec.ClockStyle.PEARL_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.CLOUD_SKY, 17909)
                    .fonts("sans", "serif")
                    .description("""
                    Design a dreamy sky environment with layered clouds, distant mountains, and warm sunlight. Use pale blue, white, and lavender. Include weather, clock, and translucent panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(180, "Lunar Landscape", "المشهد القمري")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#0B0E14", "#161B23", "#C9D2DE", "#3B4A66", "#F2F5F9")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MOONLIT_LAND, 18010)
                    .fonts("mono", "mono")
                    .description("""
                    Create a quiet lunar environment featuring a detailed moon surface and distant Earth. Use silver, charcoal, and deep navy. Include a futuristic clock, system monitoring, and a compact information dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(181, "Retro Wave", "الموجة القديمة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0B0620", "#170A38", "#FF2D95", "#22D3EE", "#FFF0FB")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.ARCADE_PIXEL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPECTRUM_TRACES)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.GRID_FLOOR, 18101)
                    .fonts("mono", "mono")
                    .description("""
                    Create an 1980s-inspired synthwave desktop with a glowing sunset, grid horizon, and neon mountains. Use magenta, cyan, and deep purple. Include a retro digital clock and media controls.
                    """)
                    .build(),
            DesktopThemeSpec.builder(182, "VHS Memories", "ذكريات VHS")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#14161A", "#1E2228", "#9FB0A8", "#C98A5B", "#EDEFEA")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.GLITCH_BANDS, 18202)
                    .fonts("mono", "sans")
                    .description("""
                    Build a nostalgic analog-video desktop with subtle tape textures, scanline-inspired details, and muted colors. Include a clock, calendar, and media widget. Make visual distortion optional.
                    """)
                    .build(),
            DesktopThemeSpec.builder(183, "Pixel Era", "عصر البكسل")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0A12", "#161626", "#E8E8F0", "#FFD166", "#FFFFFF")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.EDGE_RAIL)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.PIXEL_ART, 18303)
                    .fonts("mono", "mono")
                    .description("""
                    Design a classic pixel-art desktop with an 8-bit visual language and retro game-inspired elements. Include a pixel clock, calendar, shortcuts, and a compact task panel.
                    """)
                    .build(),
            DesktopThemeSpec.builder(184, "Analog Dreams", "أحلام تناظرية")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#F2E8D8", "#FFFBF2", "#8A5A34", "#C08A54", "#2E2419")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_HORIZON, 18411)
                    .fonts("serif", "serif")
                    .description("""
                    Create a warm vintage desktop inspired by analog photography and old electronic devices. Use cream, brown, and faded orange. Include a classic clock, calendar, and soft paper-like panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(185, "Synthwave Sunset", "غروب السينث ويف")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#160726", "#2A0C42", "#FF6FB5", "#FFA14A", "#FFEAF6")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DOCK_TILTED)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SOLAR_RAYS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 18505)
                    .fonts("sans", "sans")
                    .description("""
                    Build a dramatic retro-futuristic sunset with a glowing sun and geometric landscape. Use purple, pink, and orange. Include a digital clock and a neon shortcut dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(186, "Classic Terminal", "الطرفية الكلاسيكية")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#030A05", "#07160C", "#39FF88", "#7BE0A6", "#D8FFE4")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.TELEMETRY_WALL, 18606)
                    .fonts("mono", "mono")
                    .description("""
                    Design a vintage computer-terminal desktop with dark green backgrounds, monospaced typography, and simple information panels. Display only actual system information, not fake command output.
                    """)
                    .build(),
            DesktopThemeSpec.builder(187, "Arcade 1985", "أركيد 1985")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0D0418", "#1B0A2E", "#FFD400", "#FF3CAC", "#FFF7E0")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.CITY_NEON_DENSE, 18712)
                    .fonts("sans", "mono")
                    .description("""
                    Create a colorful 1980s arcade environment with cabinet-inspired shapes and retro neon typography. Include clock, media controls, and a pixel-art dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(188, "Vintage Office", "المكتب القديم")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#E8DCC4", "#F6EEDC", "#6B5B3E", "#8C6A3F", "#2A241A")
                    .clock(DesktopThemeSpec.ClockStyle.TRADITIONAL_BOLD, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 18808)
                    .fonts("serif", "sans")
                    .description("""
                    Build a nostalgic office desktop inspired by classic paper documents, wooden desks, and old stationery. Use beige, brown, and muted olive. Include calendar, tasks, and a traditional clock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(189, "Old School Tech", "التقنية القديمة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#D9D2C2", "#EFE9DB", "#4E5B4A", "#3A3F3A", "#23261F")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 18909)
                    .fonts("mono", "sans")
                    .description("""
                    Design a desktop inspired by classic computers and early electronic devices. Use beige plastic, dark gray, and green display accents. Include a retro clock, system indicators, and shortcuts.
                    """)
                    .build(),
            DesktopThemeSpec.builder(190, "Cassette Dreams", "أحلام الكاسيت")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#1E1408", "#2E2012", "#E0913A", "#B4611F", "#FBF0DC")
                    .clock(DesktopThemeSpec.ClockStyle.SUNLIT_TYPO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 19010)
                    .fonts("serif", "sans")
                    .description("""
                    Create a music-inspired vintage desktop featuring cassette imagery and warm analog textures. Use brown, orange, and muted cream. Include media controls, clock, and music visualization where supported.
                    """)
                    .build(),
            DesktopThemeSpec.builder(191, "Retro Gridline", "خطوط الشبكة القديمة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#060A14", "#0C1424", "#2CE8F5", "#F5D90A", "#EAF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.SCHEMATIC, 19112)
                    .fonts("mono", "sans")
                    .description("""
                    Build a geometric retro desktop with a perspective grid and classic computer-inspired colors. Include a digital clock, weather, and minimal shortcut dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(192, "Neon Nostalgia", "حنين النيون")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0A1E", "#141434", "#3D7BFF", "#FF4FB8", "#F2EEFF")
                    .clock(DesktopThemeSpec.ClockStyle.PRISM_SPLIT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPECTRUM_TRACES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.CITY_BOULEVARD, 19202)
                    .fonts("sans", "sans")
                    .description("""
                    Create a nostalgic night environment inspired by vintage neon signage and classic city photography. Use blue, pink, and violet. Include clock, media controls, and calendar.
                    """)
                    .build(),
            DesktopThemeSpec.builder(193, "Pixel Sunset", "غروب البكسل")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#1A0B2E", "#2E1240", "#FF9E3D", "#FF4F7B", "#FFF3E0")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.ARCADE_PIXEL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.PIXEL_ART, 19303)
                    .fonts("mono", "mono")
                    .description("""
                    Design a pixel-art sunset landscape with layered mountains and a retro horizon. Include a pixel clock, weather, calendar, and task widget.
                    """)
                    .build(),
            DesktopThemeSpec.builder(194, "Mechanical Age", "العصر الميكانيكي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#14100A", "#241A10", "#C08A3E", "#7A5A2E", "#F6E9CF")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_RINGS, 19404)
                    .fonts("serif", "serif")
                    .description("""
                    Build a vintage mechanical desktop with gears, brass surfaces, and precision clockwork details. Use bronze, dark brown, and cream. Include a clock, calendar, and organized information panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(195, "Typewriter Desk", "مكتب الآلة الكاتبة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#F4ECDC", "#FFF9EF", "#6E5B44", "#A8895E", "#2B2519")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 19511)
                    .fonts("serif", "sans")
                    .description("""
                    Create a classic writing-desk environment with paper textures, typewriter-inspired graphics, and warm lighting. Include a clock, task list, calendar, and minimal shortcuts.
                    """)
                    .build(),
            DesktopThemeSpec.builder(196, "CRT Vision", "رؤية CRT")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#050806", "#0C120C", "#35C46A", "#E0A83C", "#EAF6EE")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.DIAGNOSTIC_WALL, 19606)
                    .fonts("mono", "mono")
                    .description("""
                    Design a retro CRT-monitor-inspired desktop with curved display aesthetics and subtle scanline effects. Use dark green, amber, and black. Include system information and a classic digital clock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(197, "Golden Age", "العصر الذهبي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#16100A", "#241A12", "#D4AF5A", "#F0E2C0", "#FFF8E6")
                    .clock(DesktopThemeSpec.ClockStyle.ANTIQUE_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ARCHITECTURE_GLASS, 19707)
                    .fonts("serif", "serif")
                    .description("""
                    Build a luxurious vintage desktop inspired by classic architecture and old cinema aesthetics. Use gold, cream, and deep brown. Include a classic clock, calendar, and elegant dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(198, "Retro Future", "المستقبل القديم")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#E8E2D2", "#F6F2E6", "#E2703A", "#3E7F86", "#22201A")
                    .clock(DesktopThemeSpec.ClockStyle.PRESSURE_GAUGE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 19808)
                    .fonts("mono", "sans")
                    .description("""
                    Create a retro-futuristic environment imagining how the future was once envisioned. Use cream, orange, steel, and teal. Include analog-style meters, digital clock, and futuristic shortcuts.
                    """)
                    .build(),
            DesktopThemeSpec.builder(199, "Neon Arcade City", "مدينة أركيد النيون")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#08081A", "#121230", "#FF2D95", "#22D3EE", "#F4F0FF")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.CITY_ALLEY, 19909)
                    .fonts("sans", "mono")
                    .description("""
                    Design a lively retro arcade city with colorful signage and pixel-inspired buildings. Include clock, media controls, and game shortcuts. Use magenta, cyan, and deep navy.
                    """)
                    .build(),
            DesktopThemeSpec.builder(200, "Timeless Classic", "الكلاسيكي الخالد")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#F0E9DC", "#FBF6EC", "#2E2B26", "#B09A62", "#1E1C18")
                    .clock(DesktopThemeSpec.ClockStyle.TRADITIONAL_BOLD, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.MINIMAL_PLAIN, 20010)
                    .fonts("serif", "serif")
                    .description("""
                    Create an elegant timeless desktop with traditional typography, balanced spacing, and restrained decoration. Use cream, charcoal, and muted gold. Include a classic clock, calendar, tasks, and minimal dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(201, "Fluid Motion", "الحركة السائلة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#060B1E", "#0C1530", "#4F7BFF", "#8B5CF6", "#EAF0FF")
                    .clock(DesktopThemeSpec.ClockStyle.NORDIC_SIMPLE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOFT_SHAPES, 20111)
                    .fonts("sans", "sans")
                    .description("""
                    Create an abstract desktop with flowing liquid shapes and smooth color transitions. Use blue, violet, and cyan. Include floating clock, weather, and calendar widgets that complement the background.
                    """)
                    .build(),
            DesktopThemeSpec.builder(202, "Color Theory", "نظرية الألوان")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#101014", "#1A1A20", "#FF4D4D", "#2D6BFF", "#F5F5F7")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PRODUCTIVITY_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 20202)
                    .fonts("sans", "sans")
                    .description("""
                    Build a visually structured desktop inspired by professional color theory. Use balanced complementary color blocks and clean geometric panels. Include clock, tasks, calendar, and a customizable information dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(203, "Abstract Dimension", "البعد التجريدي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#080C1A", "#121A30", "#FF7A3D", "#6C5CE7", "#EDEFFF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_STRUCTURE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_LAYERS, 20313)
                    .fonts("serif", "sans")
                    .description("""
                    Design a three-dimensional abstract environment with layered geometric objects and atmospheric shadows. Use deep blue, orange, and muted purple. Include a large clock and modular widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(204, "Liquid Spectrum", "الطيف السائل")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0B0616", "#161028", "#22D3EE", "#F472B6", "#F8F5FF")
                    .clock(DesktopThemeSpec.ClockStyle.PRISM_SPLIT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GLASS_PRISM, 20404)
                    .fonts("sans", "sans")
                    .description("""
                    Create a vibrant fluid-gradient desktop with flowing color transitions and organic shapes. Use cyan, pink, violet, and blue. Include translucent panels for time, weather, and tasks.
                    """)
                    .build(),
            DesktopThemeSpec.builder(205, "Geometric Pulse", "النبض الهندسي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0A0A", "#151515", "#FF6A00", "#F5F5F5", "#FFFFFF")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_PRECISE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_LINES, 20505)
                    .fonts("mono", "sans")
                    .description("""
                    Build a geometric desktop with bold shapes, structured lines, and rhythm-inspired patterns. Use black, white, and electric orange. Include clock, calendar, and clean shortcut panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(206, "Chromatic Flow", "التدفق اللوني")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A1020", "#141C34", "#5AA9FF", "#A855F7", "#F0F5FF")
                    .clock(DesktopThemeSpec.ClockStyle.PEARL_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_SOFT, 20616)
                    .fonts("sans", "sans")
                    .description("""
                    Design an abstract environment featuring layered color gradients and smooth visual transitions. Include a large clock, weather, and media controls. Keep the center of the screen visually balanced.
                    """)
                    .build(),
            DesktopThemeSpec.builder(207, "Fractal Universe", "عالم الفراكتال")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0518", "#160B2C", "#8B5CF6", "#22D3EE", "#EFE9FF")
                    .clock(DesktopThemeSpec.ClockStyle.PHANTOM_THIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_RINGS, 20737)
                    .fonts("mono", "mono")
                    .description("""
                    Create a mathematically inspired fractal desktop with detailed repeating patterns and a deep visual atmosphere. Use violet, cyan, and black. Include a minimal clock and organized floating widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(208, "Motion Canvas", "لوحة الحركة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#101018", "#1A1A26", "#FF8A3D", "#4F7BFF", "#F2F2F7")
                    .clock(DesktopThemeSpec.ClockStyle.ARCHIVE_PLAIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPECTRUM_TRACES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.STUDIO_DARK, 20808)
                    .fonts("sans", "sans")
                    .description("""
                    Build a creative desktop inspired by animated motion-design compositions. Use large abstract shapes, controlled gradients, and layered depth. Include a clock, tasks, and calendar without allowing animation to distract.
                    """)
                    .build(),
            DesktopThemeSpec.builder(209, "Digital Sculpture", "النحت الرقمي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0C0E14", "#171A22", "#C0C8D4", "#5A7BA8", "#F2F5F9")
                    .clock(DesktopThemeSpec.ClockStyle.CIRCULAR_METALLIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.CRYSTAL, 20909)
                    .fonts("sans", "serif")
                    .description("""
                    Design a desktop with abstract sculptural forms, polished materials, and dramatic lighting. Use silver, black, and muted blue. Include a premium clock, calendar, and compact information cards.
                    """)
                    .build(),
            DesktopThemeSpec.builder(210, "Infinite Shapes", "الأشكال اللامتناهية")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#080B1A", "#121732", "#22D3EE", "#A855F7", "#EEF3FF")
                    .clock(DesktopThemeSpec.ClockStyle.VERTICAL_BAND, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.COMPACT_DARK_CRIMSON)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 21010)
                    .fonts("sans", "sans")
                    .description("""
                    Create a modular abstract environment with repeating shapes and layered geometric structures. Use violet, cyan, and dark navy. Include widgets arranged in a balanced composition.
                    """)
                    .build(),
            DesktopThemeSpec.builder(211, "Gradient Theory", "نظرية التدرج")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#120C18", "#1C1424", "#FF8A3D", "#4F7BFF", "#F5F0EA")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GRADIENT_ZONES, 21101)
                    .fonts("sans", "sans")
                    .description("""
                    Build a modern gradient desktop with carefully selected color transitions and smooth surfaces. Use warm and cool gradients in separate visual zones. Include clock, weather, and productivity widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(212, "Liquid Marble", "الرخام السائل")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0B0B0D", "#17171A", "#C9A227", "#E8E6E1", "#F7F5F0")
                    .clock(DesktopThemeSpec.ClockStyle.ANTIQUE_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_METAL_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MARBLE_VEINS, 21202)
                    .fonts("serif", "sans")
                    .description("""
                    Design an abstract marble environment with flowing veins and polished surfaces. Use black, white, and metallic gold. Include a large elegant clock and compact translucent panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(213, "Spectrum Wave", "موجة الطيف")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#080A18", "#121531", "#22D3EE", "#FF4FD8", "#F0F4FF")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPECTRUM_TRACES)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SPECTRUM_WAVE, 21303)
                    .fonts("sans", "mono")
                    .description("""
                    Create a vibrant abstract wave composition inspired by sound and light. Use cyan, purple, pink, and blue. Include media controls, a clock, and a visualization panel where supported.
                    """)
                    .build(),
            DesktopThemeSpec.builder(214, "Polygon World", "عالم المضلعات")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0E1B1E", "#16292C", "#2FB8A6", "#E8804A", "#EFEAE3")
                    .clock(DesktopThemeSpec.ClockStyle.NATURAL_GEOMETRIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.LOW_POLY, 21404)
                    .fonts("sans", "sans")
                    .description("""
                    Build a low-poly desktop with faceted landscapes and geometric structures. Use teal, orange, and muted purple. Include clock, weather, and calendar in simple floating cards.
                    """)
                    .build(),
            DesktopThemeSpec.builder(215, "Optical Illusion", "الخداع البصري")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0A0A", "#151515", "#E8E8E8", "#B45309", "#F5F5F5")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.OPTICAL_ART, 21505)
                    .fonts("mono", "mono")
                    .description("""
                    Design a carefully controlled optical-art desktop with geometric repetition and visual depth. Use black, white, and restrained accent colors. Ensure that the background does not interfere with widget readability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(216, "Soft Morph", "التحول الناعم")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#F2ECF7", "#FFFFFF", "#8B7BD8", "#6BA8D8", "#2A2436")
                    .clock(DesktopThemeSpec.ClockStyle.PEARL_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PILL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PLANT_WAVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MORPH_CLOUDS, 21606)
                    .fonts("sans", "sans")
                    .description("""
                    Create a gentle abstract environment with smoothly morphing shapes and soft gradients. Use lavender, blue, and cream. Include a minimal clock, weather, and calendar with subtle transitions.
                    """)
                    .build(),
            DesktopThemeSpec.builder(217, "Monolith Studio", "استوديو المونوليث")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#14120F", "#1F1C18", "#E07B39", "#8A8378", "#F2EDE6")
                    .clock(DesktopThemeSpec.ClockStyle.VERTICAL_BAND, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MONOLITH_BLOCKS, 21707)
                    .fonts("sans", "sans")
                    .description("""
                    Build a dramatic abstract desktop featuring large architectural blocks and strong lighting. Use charcoal, concrete gray, and orange. Include a vertical clock and compact productivity panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(218, "Dream Geometry", "هندسة الأحلام")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#C9D8F2", "#F3E9F7", "#A78BFA", "#F0A6C8", "#2B2540")
                    .clock(DesktopThemeSpec.ClockStyle.ORBITAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FLOATING_GLASS_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MOON_PHASE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCULAR_RINGS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.FLOATING_GEOMETRY, 21808)
                    .fonts("sans", "sans")
                    .description("""
                    Design a surreal geometric landscape with floating structures and atmospheric lighting. Use pastel blue, violet, and pink. Include clock, weather, and a carefully balanced dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(219, "Pixel Fusion", "اندماج البكسل")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#06101F", "#0D1A2E", "#22D3EE", "#FB923C", "#EAF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.PIXEL_FUSION, 21909)
                    .fonts("mono", "mono")
                    .description("""
                    Create a hybrid visual identity combining pixel art and modern abstract graphics. Use bright cyan, orange, and deep navy. Include a pixel-inspired clock and modular widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(220, "Creative Spectrum", "الطيف الإبداعي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0C0F14", "#171C24", "#4ADE80", "#F472B6", "#F4F7FB")
                    .clock(DesktopThemeSpec.ClockStyle.TIMELINE_DUAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SPECTRUM_PANELS, 22010)
                    .fonts("sans", "mono")
                    .description("""
                    Build a colorful creative workstation with organized media, tasks, shortcuts, and system information. Use a balanced spectrum of colors across modular panels. Maintain consistent spacing and readable typography.
                    """)
                    .build(),
            DesktopThemeSpec.builder(221, "RYXO Signature", "بصمة رايكسو")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#05081A", "#0B1029", "#2E6BFF", "#8B5CF6", "#EAF0FF")
                    .clock(DesktopThemeSpec.ClockStyle.SIGNATURE_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SIGNATURE_RYXO)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SIGNATURE_RYXO)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SIGNATURE_X, 22101)
                    .fonts("sans", "sans")
                    .description("""
                    Create an official-looking RYXO desktop identity using deep navy, black, electric blue, and violet. Feature a distinctive geometric X-inspired visual centerpiece, a premium clock, system dashboard, and a carefully designed dock. This should feel like a flagship desktop experience, not an application skin.
                    """)
                    .build(),
            DesktopThemeSpec.builder(222, "Dark Matter", "المادة المظلمة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#060509", "#100B1C", "#6D28D9", "#2563EB", "#EDE9FE")
                    .clock(DesktopThemeSpec.ClockStyle.PHANTOM_THIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.DARK_MATTER, 22202)
                    .fonts("sans", "sans")
                    .description("""
                    Build a mysterious cosmic desktop with dark abstract matter, subtle particles, and atmospheric depth. Use black, deep purple, and blue. Include clock, calendar, system monitoring, and a minimal floating dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(223, "Solar Empire", "الإمبراطورية الشمسية")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0805", "#171008", "#E0A030", "#C2410C", "#FDF6E7")
                    .clock(DesktopThemeSpec.ClockStyle.RING_ASTRONOMICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.ORBITAL_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SOLAR_SYSTEM, 22303)
                    .fonts("serif", "sans")
                    .description("""
                    Create a dramatic solar-system-inspired desktop with a luminous sun and orbital planetary elements. Use gold, orange, and dark navy. Include a world clock, weather, calendar, and a compact system dashboard.
                    """)
                    .build(),
            DesktopThemeSpec.builder(224, "Elemental Balance", "توازن العناصر")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0B0F0C", "#16211A", "#7FB069", "#3E8FA8", "#F0EDE4")
                    .clock(DesktopThemeSpec.ClockStyle.INSTRUMENT_DIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_REFINED)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ELEMENTAL_QUADRANTS, 22404)
                    .fonts("sans", "sans")
                    .description("""
                    Design a desktop inspired by the four classical elements: earth, water, air, and fire. Use a balanced combination of natural textures and controlled accent colors. Include time, weather, calendar, and system information.
                    """)
                    .build(),
            DesktopThemeSpec.builder(225, "Infinity Garden", "حديقة اللانهاية")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#06120F", "#0D211C", "#34D399", "#8B5CF6", "#EAFBF3")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_DELICATE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BOTANICAL_SOFT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_BOTANICAL)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.FLOATING_GARDEN, 22505)
                    .fonts("sans", "sans")
                    .description("""
                    Build a surreal garden environment with floating plants, glowing pathways, and an expansive atmosphere. Use emerald, teal, and violet. Include a calm clock, weather, and translucent widgets.
                    """)
                    .build(),
            DesktopThemeSpec.builder(226, "Midnight Library", "مكتبة منتصف الليل")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#140A0B", "#241314", "#B8860B", "#7F1D1D", "#F5E9D6")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_WOODEN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.LIBRARY_SHELVES, 22606)
                    .fonts("serif", "serif")
                    .description("""
                    Create a sophisticated nighttime library environment with bookshelves, warm lamps, and dark wooden surfaces. Use burgundy, brown, and gold. Include clock, tasks, calendar, and a reading-friendly shortcut dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(227, "Dream Portal", "بوابة الأحلام")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#080A18", "#131428", "#8B5CF6", "#22D3EE", "#EEF0FF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.PORTAL_GATE, 22707)
                    .fonts("sans", "sans")
                    .description("""
                    Design a surreal portal-inspired desktop with a luminous central gateway and atmospheric surrounding landscape. Use violet, cyan, and dark blue. Arrange clock, weather, and tasks around the central composition.
                    """)
                    .build(),
            DesktopThemeSpec.builder(228, "Iron Horizon", "الأفق الحديدي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0C0E", "#171B1F", "#F97316", "#94A3B8", "#EEF2F6")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PERFORMANCE_BOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.IRON_STRUCTURE, 22808)
                    .fonts("mono", "sans")
                    .description("""
                    Build an industrial desktop featuring massive metal structures, mechanical details, and a dramatic horizon. Use graphite, steel, and orange. Include hardware monitoring, clock, and a structured dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(229, "Blue Silence", "الصمت الأزرق")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#050C14", "#0B1826", "#3B82F6", "#7DD3FC", "#E8F3FC")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MOON_PHASE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.BLUE_HAZE, 22909)
                    .fonts("sans", "sans")
                    .description("""
                    Create a peaceful blue monochromatic environment with soft atmospheric lighting and minimal visual elements. Include a large elegant clock, weather, calendar, and a discreet dock. Prioritize calmness and readability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(230, "Golden Eclipse", "الكسوف الذهبي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#08070A", "#141216", "#D4AF37", "#8A8578", "#F7F2E4")
                    .clock(DesktopThemeSpec.ClockStyle.CIRCULAR_METALLIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SPACE_ECLIPSE, 23010)
                    .fonts("serif", "sans")
                    .description("""
                    Design a premium eclipse-inspired desktop with a glowing golden ring against a dark background. Use black, gold, and warm gray. Include clock, calendar, system indicators, and a refined dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(231, "Blackout Protocol", "بروتوكول الإظلام")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#050505", "#0C0C0C", "#DC2626", "#3B82F6", "#E8E8E8")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.EDGE_RAIL)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.BLACKOUT_VOID, 23101)
                    .fonts("mono", "mono")
                    .description("""
                    Build an ultra-dark desktop with a minimal interface and extremely restrained lighting. Use black, charcoal, and small red or blue indicators. Include only essential system information, time, and shortcuts.
                    """)
                    .build(),
            DesktopThemeSpec.builder(232, "Oceanic Glass", "الزجاج المحيطي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#04121A", "#0A2230", "#2DD4BF", "#38BDF8", "#E6FBFF")
                    .clock(DesktopThemeSpec.ClockStyle.GLASS_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.UNDERWATER_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.FLUID_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.UNDERWATER_GLASS, 23202)
                    .fonts("sans", "sans")
                    .description("""
                    Create a glassmorphism environment inspired by underwater light and ocean depth. Use turquoise, deep blue, and translucent white. Include clock, weather, calendar, and floating information cards.
                    """)
                    .build(),
            DesktopThemeSpec.builder(233, "Emberfall", "سقوط الجمر")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0D0805", "#1A0F09", "#F97316", "#FBBF24", "#FDF1E3")
                    .clock(DesktopThemeSpec.ClockStyle.PRESSURE_GAUGE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_ELECTRIC)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SOLAR_RAYS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.EMBERFALL, 23303)
                    .fonts("sans", "mono")
                    .description("""
                    Design a dramatic environment with glowing embers, dark atmospheric scenery, and warm orange lighting. Include a large clock, task panel, and system monitoring. Animations must be optional and lightweight.
                    """)
                    .build(),
            DesktopThemeSpec.builder(234, "Silent Aurora", "الشفق الصامت")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#060B10", "#0C1620", "#34D399", "#6366F1", "#EAF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.NORDIC_SIMPLE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.STREAMLINED_LUMINOUS)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.AURORA_MOUNTAIN, 23404)
                    .fonts("sans", "sans")
                    .description("""
                    Create a quiet northern-lights desktop with flowing aurora colors and a dark mountain landscape. Use green, blue, and violet. Include weather, clock, calendar, and a minimal dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(235, "Crimson Cathedral", "الكاتدرائية القرمزية")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#12070A", "#1F0D12", "#B91C1C", "#C9A227", "#F6E9E4")
                    .clock(DesktopThemeSpec.ClockStyle.ORNATE_CELESTIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.COMPACT_DARK_CRIMSON)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRIMSON_STROKES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GOTHIC_CATHEDRAL, 23505)
                    .fonts("serif", "serif")
                    .description("""
                    Build a dark architectural environment inspired by grand Gothic interiors and dramatic red lighting. Use crimson, charcoal, and muted gold. Include clock, calendar, and elegant information panels.
                    """)
                    .build(),
            DesktopThemeSpec.builder(236, "Floating Islands", "الجزر العائمة")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A1622", "#14283A", "#7DD3FC", "#A78BFA", "#EAF4FF")
                    .clock(DesktopThemeSpec.ClockStyle.SUNLIT_TYPO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.FLOATING_ISLANDS, 23606)
                    .fonts("sans", "sans")
                    .description("""
                    Design a fantasy environment featuring floating islands, distant waterfalls, and atmospheric clouds. Use sky blue, green, and lavender. Include weather, clock, tasks, and a clean floating dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(237, "Solar Flare", "التوهج الشمسي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#08060A", "#171018", "#F59E0B", "#FBBF24", "#FFF7E8")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LIGHTNING_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SOLAR_FLARE, 23707)
                    .fonts("mono", "sans")
                    .description("""
                    Create an energetic solar-inspired desktop with luminous orange gradients and abstract solar flares. Use black, orange, and gold. Include system monitoring, a digital clock, and a performance-focused dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(238, "Ancient Future", "المستقبل الأثري")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#14100A", "#221A10", "#C08A3E", "#3B82F6", "#F5EEDF")
                    .clock(DesktopThemeSpec.ClockStyle.TRADITIONAL_BOLD, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.HI_FI_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ANCIENT_FUTURE, 23808)
                    .fonts("serif", "sans")
                    .description("""
                    Build a unique fusion of ancient architecture and futuristic technology. Use sandstone, bronze, and electric blue. Include a clock, calendar, and technical information panels that combine classical shapes with modern interfaces.
                    """)
                    .build(),
            DesktopThemeSpec.builder(239, "Dimension X", "البعد إكس")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#04060C", "#0A1020", "#3B82F6", "#8B5CF6", "#EAF0FF")
                    .clock(DesktopThemeSpec.ClockStyle.PRISM_SPLIT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DOCK_TILTED)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.STUDIO_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.DIMENSION_PORTALS, 23909)
                    .fonts("sans", "mono")
                    .description("""
                    Create a distinctive dimensional environment with layered portals, geometric structures, and dramatic lighting. Use black, electric blue, and violet. Include a central visual identity, clock, system widgets, and modular dock.
                    """)
                    .build(),
            DesktopThemeSpec.builder(240, "Eternal Nexus", "الرابط الأبدي")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#040A1A", "#0A1430", "#22D3EE", "#8B5CF6", "#EAF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.REACTOR_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ETERNAL_NEXUS, 24010)
                    .fonts("sans", "sans")
                    .description("""
                    Design a flagship mixed-environment desktop combining cosmic scenery, advanced glass panels, and carefully structured productivity widgets. Use deep navy, cyan, and violet. Include clock, calendar, weather, hardware monitoring, and a customizable dock. It should feel like a complete, premium RYXO desktop experience.
                    """)
                    .build(),
            DesktopThemeSpec.builder(241, "Vertical Metropolis", "المدينة العمودية")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#070A10", "#0F1620", "#6EA8FE", "#94A3B8", "#E8EEF7")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.HI_FI_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.VERTICAL_CITY, 24101)
                    .fonts("sans", "mono")
                    .description("""
                    Create a futuristic vertical-city desktop environment inspired by enormous architectural towers, elevated transit systems, and layered urban infrastructure. Use a cinematic skyline wallpaper with strong depth and atmospheric perspective. Arrange system-monitoring widgets as compact floating information panels positioned around the screen edges, leaving the central workspace clear. Include a clock, weather panel, system performance monitor, and calendar with a sophisticated architectural visual language.
                    """)
                    .build(),
            DesktopThemeSpec.builder(242, "Concrete Architecture", "العمارة الخرسانية")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0E0E0F", "#1A1A1C", "#C9C4BA", "#8C8880", "#F2F0EC")
                    .clock(DesktopThemeSpec.ClockStyle.GRID_STRICT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.BRUTALIST_FORMS, 24202)
                    .fonts("sans", "sans")
                    .description("""
                    Build a minimalist architectural desktop experience inspired by modern brutalist structures, geometric concrete forms, and monumental proportions. Use a high-resolution architectural wallpaper with natural shadows and realistic material textures. Widgets should resemble carefully integrated architectural information plaques, with a structured grid layout, restrained typography, and clear spacing. Avoid decorative clutter and prioritize readability.
                    """)
                    .build(),
            DesktopThemeSpec.builder(243, "Coastal Cityscape", "المدينة الساحلية")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0B1418", "#16242A", "#5FB3C9", "#E8D9B5", "#F2F7F8")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_DELICATE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.COASTAL_CITY, 24303)
                    .fonts("sans", "sans")
                    .description("""
                    Design a desktop environment inspired by peaceful coastal cities, waterfront buildings, harbors, and Mediterranean architecture. Use a realistic coastal-city wallpaper with natural daylight and atmospheric depth. Integrate weather, clock, calendar, and media widgets using subtle translucent panels. The layout should feel open, balanced, and connected to the waterfront environment.
                    
                    Category 14 — Scientific & Experimental
                    """)
                    .build(),
            DesktopThemeSpec.builder(244, "Quantum Laboratory", "المختبر الكمي")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#060B14", "#0E1A26", "#38BDF8", "#7C3AED", "#E6F2FA")
                    .clock(DesktopThemeSpec.ClockStyle.CIRCULAR_METALLIC, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TACTICAL_TRACE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.QUANTUM_LAB, 24404)
                    .fonts("mono", "mono")
                    .description("""
                    Create a scientific desktop experience inspired by quantum physics laboratories, particle visualization, and experimental research interfaces. Use a dark scientific environment with subtle particle structures and precise technical details. Include system monitoring, time, resource graphs, and information widgets arranged like a professional laboratory control interface. All data must remain readable and functional.
                    """)
                    .build(),
            DesktopThemeSpec.builder(245, "Stellar Observatory", "المرصد النجمي")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#04060E", "#0A1020", "#A5B4FC", "#F0D9A8", "#EEF1FA")
                    .clock(DesktopThemeSpec.ClockStyle.RING_ASTRONOMICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NEARLY_INVISIBLE)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MOON_PHASE, DesktopThemeSpec.Widget.STAR_MAP, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.ORBITAL_RINGS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.OBSERVATORY_DOME, 24505)
                    .fonts("serif", "sans")
                    .description("""
                    Design an observatory-inspired desktop with a realistic astronomical background featuring distant stars, celestial objects, and deep-space structures. Widgets should resemble instruments used for observation and measurement, including time, date, weather, system statistics, and optional astronomy information when supported. Maintain a calm scientific atmosphere rather than an overly decorative science-fiction appearance.
                    """)
                    .build(),
            DesktopThemeSpec.builder(246, "Molecular Lab", "مختبر الجزيئات")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0B0F14", "#151C24", "#5EEAD4", "#A78BFA", "#EAF4F4")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_PRECISE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MOLECULAR_LATTICE, 24606)
                    .fonts("sans", "mono")
                    .description("""
                    Build a desktop environment based on molecular structures, chemical models, and scientific visualization. Use a clean dark or neutral background with realistic molecular forms and carefully controlled visual depth. Arrange widgets in modular scientific panels, with clear labels, structured data, and subtle visual indicators. Avoid presenting simulated scientific measurements as real system data.
                    
                    Category 15 — Transportation & Engineering
                    """)
                    .build(),
            DesktopThemeSpec.builder(247, "Aviation Cockpit", "قمرة الطيران")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A0D0F", "#161B1F", "#F5B301", "#7FB3D5", "#EEF2F4")
                    .clock(DesktopThemeSpec.ClockStyle.DASHBOARD_RACING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.PERFORMANCE_BOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.SIDE_RAIL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.COCKPIT_INSTRUMENTS, 24707)
                    .fonts("mono", "sans")
                    .description("""
                    Create a professional aviation-inspired desktop environment with a cockpit-like information hierarchy. Use a realistic aviation background or subtle instrument-panel imagery. Include clock, calendar, system monitoring, network information, and optional weather data. Organize widgets into clearly separated instrument groups with readable typography and functional controls. The interface must remain practical for everyday desktop use.
                    """)
                    .build(),
            DesktopThemeSpec.builder(248, "Railway Control", "محطة القطارات")
                    .category(DesktopThemeSpec.Category.ARCHITECTURE)
                    .palette("#0C1013", "#181F24", "#F59E0B", "#94A3B8", "#EFF3F6")
                    .clock(DesktopThemeSpec.ClockStyle.ARCHIVE_PLAIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.EDGE_RAIL)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.RAILWAY_PLATFORM, 24808)
                    .fonts("mono", "sans")
                    .description("""
                    Design a desktop inspired by modern railway stations and transportation control centers. Use a detailed railway environment wallpaper with tracks, platforms, signage, and realistic lighting. Widgets should resemble digital departure boards and control panels, featuring time, calendar, system statistics, and optional configurable task information. Use a clear information hierarchy and avoid unnecessary visual complexity.
                    """)
                    .build(),
            DesktopThemeSpec.builder(249, "Engine Engineering", "هندسة المحركات")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0D0E10", "#1B1E22", "#C2410C", "#94A3B8", "#F1F3F5")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_LAYERED, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.GPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.ENGINE_MECHANISM, 24909)
                    .fonts("sans", "mono")
                    .description("""
                    Build a technical desktop experience inspired by mechanical engineering, precision machinery, and industrial engine systems. Use a detailed mechanical background with realistic metal surfaces and engineered components. Arrange CPU, GPU, RAM, storage, and temperature widgets as independent diagnostic instruments. Each monitoring element must display actual available system information rather than decorative placeholder values.
                    
                    Category 16 — Natural Phenomena
                    """)
                    .build(),
            DesktopThemeSpec.builder(250, "Aurora Borealis", "الشفق القطبي")
                    .category(DesktopThemeSpec.Category.NATURE)
                    .palette("#050B10", "#0B1620", "#34D399", "#8B5CF6", "#EAF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.ROUNDED_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DISCREET_REVEAL)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PETAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.BOREAL_SKY, 25010)
                    .fonts("sans", "sans")
                    .description("""
                    Create a complete desktop environment inspired by the northern lights, with a high-quality aurora wallpaper featuring realistic atmospheric colors and a dark natural landscape. Use elegant translucent widgets that complement the background without obscuring it. Include clock, weather, calendar, and system monitoring. The overall experience should feel atmospheric, peaceful, and visually immersive.
                    """)
                    .build(),
            DesktopThemeSpec.builder(251, "Compiler Garden", "\u062d\u062f\u064a\u0642\u0629 \u0627\u0644\u0645\u062a\u0631\u062c\u0645")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#060D0A", "#0E1A14", "#4ADE80", "#22D3EE", "#E9FFF3")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_PRECISE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.EDGE_RAIL)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.GREEN_FLOW)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GLITCH_BANDS, 25113)
                    .fonts("mono", "mono")
                    .description("""
                    A desk for someone who reads build output for a living: dark green terminal light over a wall of banded interference, a narrow column of live counters down the left, and a clock set in precise type rather than a ring. Every number is a real reading; nothing on this desktop pretends to be a compiler run.
                    """)
                    .build(),
            DesktopThemeSpec.builder(252, "Packet Storm", "\u0639\u0627\u0635\u0641\u0629 \u0627\u0644\u062d\u0632\u0645")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#04070E", "#0B1220", "#38BDF8", "#818CF8", "#E6F1FF")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.PERFORMANCE_BOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.TELEMETRY_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.NETWORK_NODES, 25207)
                    .fonts("mono", "sans")
                    .description("""
                    Traffic as weather: a field of connected nodes under a cold blue sky, widgets gathered in the corners so the middle of the screen stays clear, and a seconds clock for someone watching latency. Built for a network engineer's desk, not for a film set.
                    """)
                    .build(),
            DesktopThemeSpec.builder(253, "Night Shift Terminal", "\u0648\u0631\u062f\u064a\u0629 \u0627\u0644\u0644\u064a\u0644")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0B0A08", "#1A1712", "#FBBF24", "#A3A3A3", "#FFF7E6")
                    .clock(DesktopThemeSpec.ClockStyle.MONO_MINIMAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.DIAGNOSTIC_WALL, 25319)
                    .fonts("mono", "sans")
                    .description("""
                    The 3am desk: amber monospace on charcoal, a diagnostic wall behind it, and one quiet strip along the bottom holding the numbers that matter when nobody else is awake. Deliberately dim so a bright window is the only thing that glares.
                    """)
                    .build(),
            DesktopThemeSpec.builder(254, "Vinyl Loft", "\u0639\u0644\u064a\u0629 \u0627\u0644\u0623\u0633\u0637\u0648\u0627\u0646\u0627\u062a")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#120C08", "#241811", "#F59E0B", "#E11D48", "#FFF4E3")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_WOODEN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_LABELLED)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 25411)
                    .fonts("serif", "sans")
                    .description("""
                    A listening room: warm wood, a low amber lamp, an analogue clock instead of digits, and the media widget given the same weight as the clock because the music is the point. Two panels, one for time and one for sound.
                    """)
                    .build(),
            DesktopThemeSpec.builder(255, "Arena Lights", "\u0623\u0636\u0648\u0627\u0621 \u0627\u0644\u0633\u0627\u062d\u0629")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0A0610", "#1B0E2A", "#F472B6", "#60A5FA", "#FDF2FF")
                    .clock(DesktopThemeSpec.ClockStyle.BILLBOARD_VERTICAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.STREAMLINED_LUMINOUS)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.STUDIO_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.ARENA_STAGE, 25523)
                    .fonts("sans", "sans")
                    .description("""
                    Stage light rather than desk light: a vertical billboard clock, the media widget orbiting the centre, and a spectrum that reads the room. For streaming and for a screen that is watched rather than worked on.
                    """)
                    .build(),
            DesktopThemeSpec.builder(256, "Debug Den", "\u0648\u0643\u0631 \u0627\u0644\u062a\u0646\u0642\u064a\u062d")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0C0507", "#1B0A0F", "#F87171", "#FBBF24", "#FFF1F2")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_ELECTRONIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.NARROW_ELECTRONIC)
                    .layout(DesktopThemeSpec.WidgetLayout.DASHBOARD_SPLIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.CIRCUIT_TRACES, 25617)
                    .fonts("mono", "mono")
                    .description("""
                    A room for hunting a bug at night: red trace light, a split dashboard so the counters and the notes sit apart, and a segmented clock that reads like a register dump rather than a dial.
                    """)
                    .build(),
            DesktopThemeSpec.builder(257, "Firmware Bench", "\u0637\u0627\u0648\u0644\u0629 \u0627\u0644\u062a\u062d\u0643\u0645")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A0C0E", "#171C21", "#94A3B8", "#38BDF8", "#F1F5F9")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.OPERATIONS_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STATIC)
                    .scene(DesktopThemeSpec.Scene.TELEMETRY_WALL, 25741)
                    .fonts("mono", "sans")
                    .description("""
                    Steel, no animation, everything in its place: an edge-to-edge instrument wall for someone flashing boards, with the seconds visible because a flash takes time and nothing here moves for decoration.
                    """)
                    .build(),
            DesktopThemeSpec.builder(258, "Stack Trace", "\u0623\u062b\u0631 \u0627\u0644\u0645\u0643\u062f\u0633")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    // the ink and the wallpaper were both dark purple here: 1.57:1, unreadable. The ink is the
                    // light lavender now and the amber stays as the second accent.
                    .palette("#4B3A6E", "#6B5590", "#F5F3FF", "#FDE68A", "#F7F4FF")
                    .clock(DesktopThemeSpec.ClockStyle.PIXEL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TECHNICAL_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.GRID_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PIXEL_BARS)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.SCHEMATIC, 25867)
                    .fonts("mono", "mono")
                    .description("""
                    A grid of panels over a schematic, violet on near-black, with a pixel clock: the desktop of someone who reads a stack from the bottom up and wants every panel in the same place each time.
                    """)
                    .build(),
            DesktopThemeSpec.builder(259, "Mixtape Room", "\u063a\u0631\u0641\u0629 \u0627\u0644\u0634\u0631\u064a\u0637")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#F2E8D8", "#E4D3BA", "#B45309", "#7C2D12", "#2A1C12")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.PAPER_DESK, 25907)
                    .fonts("serif", "serif")
                    .description("""
                    A light desk for the evening: paper and warm cream, a serif analogue clock, and the media card given the corner. Deliberately the one bright theme in the music set, so the set is not eight dark rooms.
                    """)
                    .build(),
            DesktopThemeSpec.builder(260, "Live Set", "\u0639\u0631\u0636 \u0645\u0628\u0627\u0634\u0631")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#050A18", "#0D1730", "#22D3EE", "#F472B6", "#ECFEFF")
                    .clock(DesktopThemeSpec.ClockStyle.SPHERE_HOLO, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_REFLECTIVE)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.IDOL_STAGE, 26019)
                    .fonts("sans", "sans")
                    .description("""
                    Stage-front energy on a working desk: a holographic sphere clock, the media card on top where a streamer watches it, and particles that move fast because the room does. Everything else stays legible.
                    """)
                    .build(),
            DesktopThemeSpec.builder(261, "Cipher Room", "\u063a\u0631\u0641\u0629 \u0627\u0644\u062a\u0634\u0641\u064a\u0631")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#123A34", "#1E5A50", "#A7F3D0", "#FDE68A", "#F0FDFA")
                    .clock(DesktopThemeSpec.ClockStyle.PHANTOM_THIN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.SUBTLE_FLOAT)
                    .layout(DesktopThemeSpec.WidgetLayout.RING_AROUND_CLOCK)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_STRUCTURE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.METAL_BRUSHED, 26107)
                    .fonts("mono", "sans")
                    .description("""
                    Quiet cryptography: brushed metal under teal light, the counters ringed around a thin clock, and nothing shouting. A room where the work is reading, not watching.
                    """)
                    .build(),
            DesktopThemeSpec.builder(262, "Byte Kitchen", "\u0645\u0637\u0628\u062e \u0627\u0644\u0628\u0627\u064a\u062a")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#14100C", "#241C15", "#F59E0B", "#84CC16", "#FFF8ED")
                    .clock(DesktopThemeSpec.ClockStyle.NORDIC_SIMPLE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.PRODUCTIVITY_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GRID_FLOOR, 26211)
                    .fonts("sans", "mono")
                    .description("""
                    A working kitchen rather than a lab: warm grey and amber, tasks and notes where the hands are, and a grid floor that keeps the eye level. Built for small builds done often.
                    """)
                    .build(),
            DesktopThemeSpec.builder(263, "Satellite Uplink", "\u0648\u0635\u0644\u0629 \u0627\u0644\u0642\u0645\u0631 \u0627\u0644\u0635\u0646\u0627\u0639\u064a")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#030A16", "#0A1730", "#60A5FA", "#F472B6", "#EFF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.SPATIAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.SPECTRUM_WAVE, 26313)
                    .fonts("mono", "sans")
                    .description("""
                    For a link that has to hold: deep blue with a spectrum behind it, the network card first in the column, and a status-strip clock with seconds, because a dropped uplink is measured in seconds.
                    """)
                    .build(),
            DesktopThemeSpec.builder(264, "Radio Booth", "\u0643\u0634\u0643 \u0627\u0644\u0625\u0630\u0627\u0639\u0629")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#140609", "#2A0D14", "#FB7185", "#FCD34D", "#FFF1F2")
                    .clock(DesktopThemeSpec.ClockStyle.THIN_ATMOSPHERIC, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DARK_METAL_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.HI_FI_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.STUDIO_DARK, 26417)
                    .fonts("sans", "sans")
                    .description("""
                    A late broadcast from a small room: burgundy and rose light, the media card in reach, and a thin clock that does not compete with the meters.
                    """)
                    .build(),
            DesktopThemeSpec.builder(265, "Encore", "\u0639\u0648\u062f\u0629 \u0627\u0644\u0645\u0633\u0631\u062d")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#0B0803", "#1F1608", "#FBBF24", "#FDE68A", "#FFFBEB")
                    .clock(DesktopThemeSpec.ClockStyle.ORNATE_CELESTIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.LUXURY_METAL)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.WEATHER)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.LUMINOUS_PARTICLES)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.GLASS_LAYERS, 26519)
                    .fonts("serif", "sans")
                    .description("""
                    The last number of the night: black and gold, an ornate clock, and glass layers that catch the light. Deliberately theatrical, and the only gold theme in the set.
                    """)
                    .build(),
            DesktopThemeSpec.builder(266, "Patch Bay", "\u0644\u0648\u062d\u0629 \u0627\u0644\u062a\u0648\u0635\u064a\u0644")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#0A0E1A", "#141B2E", "#93C5FD", "#F0ABFC", "#EFF6FF")
                    .clock(DesktopThemeSpec.ClockStyle.TACTICAL_DIGITAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.COMPACT_DARK_CRIMSON)
                    .layout(DesktopThemeSpec.WidgetLayout.TWO_PANEL)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.RAM, DesktopThemeSpec.Widget.TEMPERATURE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CIRCUIT_SPECTRUM)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GLASS_PRISM, 26613)
                    .fonts("mono", "sans")
                    .description("""
                    Cables, ports and a cold blue light: two panels, one for the machine and one for the link, with a prism behind them. For someone who patches things together and needs to see both ends at once.
                    """)
                    .build(),
            DesktopThemeSpec.builder(267, "Final Cut", "\u0627\u0644\u0645\u0642\u0637\u0639 \u0627\u0644\u0623\u062e\u064a\u0631")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#12060C", "#2A0C18", "#F43F5E", "#FBBF24", "#FFF1F2")
                    .clock(DesktopThemeSpec.ClockStyle.DASHBOARD_RACING, "HH:mm:ss")
                    .dock(DesktopThemeSpec.DockStyle.BRIGHT_TRANSLUCENT)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.EQUALIZER_BARS)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.PIXEL_ART, 26717)
                    .fonts("sans", "mono")
                    .description("""
                    An edit bay at the end of a render: rose and amber over pixel blocks, the media card and the storage card side by side in the bottom strip, and seconds on the clock because a render finishes when it finishes.
                    """)
                    .build(),
            DesktopThemeSpec.builder(268, "Majlis", "المجلس")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .language("ar")
                    .palette("#1A120B", "#2B1D12", "#E0A458", "#8C3A2B", "#FDF6EC")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_WOODEN, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_REFINED)
                    .layout(DesktopThemeSpec.WidgetLayout.EDGE_PANELS)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.WARM_PULSE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.WOOD_INTERIOR, 26821)
                    .fonts("serif", "serif")
                    .description("""
                    An Arabic-interface theme: warm sand and terracotta with brass, the interface in Arabic and the whole desktop mirrored so the clock and the panels sit where an Arabic reader looks first.
                    """)
                    .build(),
            DesktopThemeSpec.builder(269, "Mashrabiya", "المشربية")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .language("ar")
                    .palette("#08201E", "#0E302C", "#D9B26A", "#2F9E8F", "#F2FBF7")
                    .clock(DesktopThemeSpec.ClockStyle.IMPERIAL_RING, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.GLASS_GOLD)
                    .layout(DesktopThemeSpec.WidgetLayout.CORNER_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.NOTES, DesktopThemeSpec.Widget.NETWORK)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.CRYSTAL_STRUCTURE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.SCHEMATIC, 26923)
                    .fonts("sans", "sans")
                    .description("""
                    A lattice screen in teal and brass, drawn as a technical screen: an Arabic interface, mirrored, with the day's tasks and notes where the lattice opens.
                    """)
                    .build(),
            DesktopThemeSpec.builder(270, "Thuluth", "خط الثلث")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .language("ar")
                    .palette("#0B0A1F", "#171533", "#C7B27A", "#5B5BD6", "#F5F2E8")
                    .clock(DesktopThemeSpec.ClockStyle.ANALOG_SERIF, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.MINIMAL_LINE)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.MEDIA, DesktopThemeSpec.Widget.STORAGE)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MIST_WAVE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.MARBLE_VEINS, 27029)
                    .fonts("serif", "serif")
                    .description("""
                    Indigo and cream on marble, for the script that fills a page: an Arabic interface, mirrored, with a serif clock and the calendar in the column an Arabic reader starts from.
                    """)
                    .build(),            DesktopThemeSpec.builder(271, "Cold Storage", "مخزن بارد")
                    .category(DesktopThemeSpec.Category.TECHNICAL)
                    .palette("#141A18", "#1F2A26", "#B9C4A8", "#E0A458", "#F6F3EC")
                    .clock(DesktopThemeSpec.ClockStyle.SEGMENTED_INDUSTRIAL, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.HEAVY_RECTANGULAR)
                    .layout(DesktopThemeSpec.WidgetLayout.LEFT_COLUMN)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.STORAGE, DesktopThemeSpec.Widget.TASKS, DesktopThemeSpec.Widget.CPU)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.MECHANICAL_BARS)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.GEOMETRIC_PANELS, 27131)
                    .fonts("mono", "sans")
                    .description("""
                    A warehouse at shift change: concrete panels, safety orange on the readouts, the storage card given the space it deserves, and nothing decorative anywhere.
                    """)
                    .build(),
            DesktopThemeSpec.builder(272, "Orchid Hour", "\u0633\u0627\u0639\u0629 \u0627\u0644\u0623\u0648\u0631\u0643\u064a\u062f")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#6B4E86", "#3B2A4D", "#FFD1F5", "#FFEFC2", "#FFF9FF")
                    .clock(DesktopThemeSpec.ClockStyle.PEARL_SOFT, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.DELICATE_PINK)
                    .layout(DesktopThemeSpec.WidgetLayout.CENTER_ORBIT)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.MOON_PHASE, DesktopThemeSpec.Widget.CALENDAR)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.PASTEL_CURVES)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.MORPH_CLOUDS, 27253)
                    .fonts("serif", "sans")
                    .description("""
                    The hour before dark: violet cloud, a pale pink bloom, a soft pearl clock and a moon card for the evening. Deliberately the lightest of the dark themes in feel, with nothing sharp in it.
                    """)
                    .build(),
            DesktopThemeSpec.builder(273, "Morning Paper", "صحيفة الصباح")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#F6F1E7", "#FFFDF8", "#1F3A5F", "#B4552D", "#1A1A1A")
                    .clock(DesktopThemeSpec.ClockStyle.TYPO_DELICATE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.FROSTED_CLEAN)
                    .layout(DesktopThemeSpec.WidgetLayout.TOP_BAR_CLUSTER)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.CALENDAR, DesktopThemeSpec.Widget.NOTES)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.THIN_LINE)
                    .motion(DesktopThemeSpec.Motion.CALM)
                    .scene(DesktopThemeSpec.Scene.PAPER_DESK, 27341)
                    .fonts("serif", "serif")
                    .description("""
                    A printed page left on a desk: cream paper, ink blue, one rust rule, and the day's weather and calendar set like a newspaper column. The only light theme of this batch.
                    """)
                    .build(),
            DesktopThemeSpec.builder(274, "Tram Line", "خط الترام")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#1B3B5F", "#26507A", "#FFD24A", "#9FE0EF", "#F7FBFF")
                    .clock(DesktopThemeSpec.ClockStyle.FLIGHT_STATUS, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.TRANSIT_STRIP)
                    .layout(DesktopThemeSpec.WidgetLayout.BOTTOM_STRIP)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.WEATHER, DesktopThemeSpec.Widget.NETWORK, DesktopThemeSpec.Widget.TASKS)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.COASTAL_WAVE)
                    .motion(DesktopThemeSpec.Motion.QUICK)
                    .scene(DesktopThemeSpec.Scene.RAILWAY_PLATFORM, 27443)
                    .fonts("sans", "mono")
                    .description("""
                    A platform board at night: navy and signal yellow, a departure-board clock, and the cards lined up like the next three services.
                    """)
                    .build(),
            DesktopThemeSpec.builder(275, "Kiln", "الفرن")
                    .category(DesktopThemeSpec.Category.OTHER)
                    .palette("#1C0F0A", "#2E1A10", "#E2703A", "#F0C987", "#FDF3E7")
                    .clock(DesktopThemeSpec.ClockStyle.PRESSURE_GAUGE, "HH:mm")
                    .dock(DesktopThemeSpec.DockStyle.WOODEN_COMPACT)
                    .layout(DesktopThemeSpec.WidgetLayout.ASYMMETRIC)
                    .widgets(DesktopThemeSpec.Widget.CLOCK, DesktopThemeSpec.Widget.DATE, DesktopThemeSpec.Widget.TEMPERATURE, DesktopThemeSpec.Widget.CPU, DesktopThemeSpec.Widget.MEDIA)
                    .visualizer(DesktopThemeSpec.VisualizerStyle.AMBER_WAVE)
                    .motion(DesktopThemeSpec.Motion.STANDARD)
                    .scene(DesktopThemeSpec.Scene.EMBERFALL, 27547)
                    .fonts("serif", "sans")
                    .description("""
                    A pottery kiln at the end of a firing: clay browns, ember orange, a gauge for a clock, and the temperature card sitting where you can see it from across the room.
                    """)
                    .build()
    );

    /**
     * Every theme the build carries: the 275 from the owner's catalogue, then the deep themes that complete the 300.
     * The deep ones are not a separate product feature with a switch; they are the tail of the same list.
     */
    public static final List<DesktopThemeSpec> ALL = all();

    /**
     * The theme a stored id names - by key or by number - or the first theme this build carries when the id names
     * nothing. This is the one place the desktop's fallback is decided: the desktop asks it to paint, and the
     * migration note asks it so the theme it says the desktop shows is the theme the desktop shows.
     */
    public static DesktopThemeSpec specFor(String wanted) {
        String want = wanted == null ? "" : wanted.trim();
        for (DesktopThemeSpec t : ALL) {
            if (t.key().equals(want) || String.valueOf(t.number).equals(want)) return t;
        }
        return ALL.isEmpty() ? null : ALL.get(0);
    }

    /** The key {@link #specFor} resolves, or "" when this build carries no theme at all. */
    public static String keyFor(String wanted) {
        DesktopThemeSpec t = specFor(wanted);
        return t == null ? "" : t.key();
    }

    private static List<DesktopThemeSpec> all() {
        java.util.List<DesktopThemeSpec> out = new java.util.ArrayList<>(CORE);
        out.addAll(DesktopThemesDeep.ALL);
        // The clock face is assigned from what each theme is, so the set spreads over all eight faces instead of
        // falling back to one ring. Done here, once, so every consumer sees the same catalogue.
        out.replaceAll(ClockOutlines::fit);
        return List.copyOf(out);
    }
}
