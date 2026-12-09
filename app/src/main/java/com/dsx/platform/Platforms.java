package com.dsx.platform;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.util.List;

/**
 * Chooses the adapter for the operating system this process actually runs on.
 *
 * Selection is by the real os.name, not by the presentation flag: presentation changes what the
 * interface shows, while the native calls have to match the system that will execute them.
 */
public final class Platforms {

    private static final PlatformAdapter CURRENT = choose();

    private Platforms() { }

    private static PlatformAdapter choose() {
        String os = System.getProperty("os.name", "").toLowerCase();
        PlatformAdapter a;
        if (os.contains("win")) a = new WindowsAdapter();
        else if (os.contains("mac") || os.contains("darwin")) a = new MacAdapter();
        else if (os.contains("linux") || os.contains("nux")) a = new LinuxAdapter();
        else a = new UnsupportedAdapter();
        Log.info("platform adapter: " + a.id() + " (" + a.label() + ")");
        return a;
    }

    public static PlatformAdapter current() { return CURRENT; }

    /** Every adapter this build ships, for the capability table and the journal. */
    public static List<PlatformAdapter> all() {
        return List.of(new LinuxAdapter(), new WindowsAdapter(), new MacAdapter());
    }
}
