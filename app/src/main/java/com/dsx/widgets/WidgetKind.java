package com.dsx.widgets;

/** Every widget the prompt asks for, with the honest status of each on this build. */
public enum WidgetKind {
    CLOCK("Digital clock", "Time and date from the system clock", true),
    CALENDAR("Calendar", "This month with today highlighted", true),
    CPU("CPU monitor", "Live CPU load and per-core bars", true),
    MEMORY("Memory monitor", "Used and available RAM", true),
    NETWORK("Network monitor", "Receive and send rates", true),
    STORAGE("Storage monitor", "Used and free space on the largest volume", true),
    NOTES("Notes", "A scratch pad saved to your settings folder", true),
    MUSIC("Now playing", "The player running on this machine: the track, how far into it the player is and how long it runs, with play, previous and next. It reads MPRIS on Linux, the system media transport controls on Windows and the player's AppleScript interface on macOS, and says in words when nothing is playing", true),
    VISUALIZER("Audio visualiser", "Needs audio capture from the output device, which this build does not implement", false);

    public final String label;
    public final String description;
    public final boolean functional;

    WidgetKind(String label, String description, boolean functional) {
        this.label = label;
        this.description = description;
        this.functional = functional;
    }
}
