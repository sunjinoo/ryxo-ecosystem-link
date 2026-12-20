package com.dsx.display;

import com.dsx.display.MonitorUniverse.Monitor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Which desktop theme a given screen asks for.
 *
 * <p>The Screens page stores a theme id per screen. This turns that id into an index into the theme list the desktop
 * actually draws from, and answers "no preference" for a blank id or an id the build no longer carries, so a saved
 * theme that has since been removed falls back to the desktop's own setting instead of breaking the page.
 */
public final class ScreenTheme {

    private ScreenTheme() { }

    /**
     * The index of the theme a screen asks for.
     *
     * @param themeId the saved id: a theme key, or the theme's number as text
     * @param keys    theme keys in the order the desktop lists them
     * @param numbers theme numbers in the same order
     * @return the index, or -1 for no preference
     */
    public static int indexFor(String themeId, List<String> keys, List<Integer> numbers) {
        if (themeId == null || themeId.isBlank()) return -1;
        String want = themeId.trim();
        for (int i = 0; i < keys.size(); i++) {
            if (want.equalsIgnoreCase(keys.get(i))) return i;
        }
        for (int i = 0; i < numbers.size(); i++) {
            if (numbers.get(i) != null && want.equals(String.valueOf(numbers.get(i)))) return i;
        }
        return -1;
    }

    /** The screen the app window is on, by the id the Screens page uses; the primary screen when nothing matches. */
    public static Monitor screenFor(List<Monitor> active, int windowX, int windowY) {
        Monitor primary = null;
        for (Monitor m : active) {
            if (primary == null && m.primary) primary = m;
            if (windowX >= m.x && windowX < m.x + m.width && windowY >= m.y && windowY < m.y + m.height) return m;
        }
        return primary != null ? primary : (active.isEmpty() ? null : active.get(0));
    }

    /** The saved theme id for the screen the window is on, read from the same file the Screens page writes. */
    public static String savedThemeFor(Path storeFile, int windowX, int windowY, MonitorUniverse.Screens screens) {
        MonitorUniverse u = new MonitorUniverse(screens);
        try {
            u.load(storeFile);
        } catch (Exception ignored) {
            return "";
        }
        MonitorUniverse.Reconciliation r = u.reconcile();
        Monitor m = screenFor(r.active, windowX, windowY);
        return m == null ? "" : m.theme;
    }

    /**
     * The screens the toolkit reports, in a stable order so a screen keeps its id across restarts.
     * Empty when there is no toolkit (headless), which is the honest answer rather than a guessed screen.
     */
    public static List<Monitor> toolkitScreens() {
        List<Monitor> out = new ArrayList<>();
        try {
            List<javafx.stage.Screen> list = new ArrayList<>(javafx.stage.Screen.getScreens());
            list.sort(java.util.Comparator.comparingDouble((javafx.stage.Screen s) -> s.getBounds().getMinX())
                    .thenComparingDouble(s -> s.getBounds().getMinY()));
            javafx.stage.Screen primary = javafx.stage.Screen.getPrimary();
            int i = 0;
            for (javafx.stage.Screen s : list) {
                javafx.geometry.Rectangle2D b = s.getBounds();
                out.add(new Monitor("display-" + i, com.dsx.i18n.T.fmt("Display {0}", i + 1),
                        (int) Math.round(b.getMinX()), (int) Math.round(b.getMinY()),
                        (int) Math.round(b.getWidth()), (int) Math.round(b.getHeight()),
                        s.getOutputScaleX(), s.equals(primary)));
                i++;
            }
        } catch (Throwable ignored) {
            // no toolkit: nothing to report
        }
        return out;
    }

    /** The saved record for the screen the window is on, or null when the toolkit reports no screens. */
    public static Monitor monitorFor(Path storeFile, int windowX, int windowY, MonitorUniverse.Screens screens) {
        MonitorUniverse u = new MonitorUniverse(screens);
        try {
            u.load(storeFile);
        } catch (Exception ignored) {
            return null;
        }
        return screenFor(u.reconcile().active, windowX, windowY);
    }

    /** Convenience for the tests: keys and numbers of a theme list as plain lists. */
    public static List<String> keysOf(List<String> keys) { return new ArrayList<>(keys); }
}
