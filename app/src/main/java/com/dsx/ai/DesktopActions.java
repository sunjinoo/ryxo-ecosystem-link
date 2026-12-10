package com.dsx.ai;

import java.util.List;
import java.util.Set;

/**
 * The things the built-in command engine is allowed to do on this machine.
 *
 * <p>Kept as an interface so the engine can be tested without a window, and so the set of things it can do is
 * written in one place that a reviewer can read. Nothing here starts a process the app does not already start
 * itself, and nothing here is reachable from the linked engine without its own permission check.
 */
public interface DesktopActions {

    /** Page ids this build actually has, from the shell. */
    Set<String> pages();

    /** Opens a page by id. False when this build has no such page. */
    boolean openPage(String pageId);

    /** Theme ids this build carries, or an empty list when the list cannot be read. */
    List<String> themes();

    /** Applies a theme by id. False when the id is not one of this build's themes. */
    boolean applyTheme(String themeId);

    /** play, pause, playpause, next, previous. False when there is no player to act on. */
    boolean media(String what);

    /** Launches an installed application by name. Empty on success, otherwise the reason it could not. */
    String launchApp(String name);
}
