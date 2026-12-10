package com.dsx.ai;

import com.dsx.core.Log;
import com.dsx.launcher.AppEntry;
import com.dsx.launcher.LauncherIndex;
import com.dsx.theme.Themes;
import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import javafx.application.Platform;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The command engine's hands, bound to the running application.
 *
 * <p>Only calls what the app already calls from its own pages: the shell's own navigation, the theme engine's own
 * apply, the media session the dashboard already drives, and the launcher's own search and launch. No new process,
 * no new permission, no new path into Windows.
 */
public final class DesktopActionsImpl implements DesktopActions {

    private final AppContext ctx;
    private final Shell shell;

    public DesktopActionsImpl(AppContext ctx, Shell shell) {
        this.ctx = ctx;
        this.shell = shell;
    }

    @Override
    public Set<String> pages() {
        try {
            return shell.pageIds();
        } catch (RuntimeException | LinkageError e) {
            return Set.of();
        }
    }

    @Override
    public boolean openPage(String pageId) {
        try {
            if (pageId == null || !shell.pageIds().contains(pageId)) return false;
            if (Platform.isFxApplicationThread()) shell.show(pageId);
            else Platform.runLater(() -> shell.show(pageId));
            return true;
        } catch (RuntimeException e) {
            Log.warn("assistant could not open page " + pageId + ": " + Log.describe(e));
            return false;
        }
    }

    @Override
    public List<String> themes() {
        try {
            return Themes.ids();
        } catch (RuntimeException | LinkageError e) {
            return new ArrayList<>();
        }
    }

    @Override
    public boolean applyTheme(String themeId) {
        try {
            if (themeId == null || !Themes.exists(themeId)) return false;
            return ctx.themeEngine.apply(themeId);
        } catch (RuntimeException e) {
            Log.warn("assistant could not apply theme " + themeId + ": " + Log.describe(e));
            return false;
        }
    }

    @Override
    public boolean media(String what) {
        try {
            if (ctx.media == null || !ctx.media.available()) return false;
            switch (what) {
                case "play": return ctx.media.play();
                case "pause": return ctx.media.pause();
                case "playpause": return ctx.media.playPause();
                case "next": return ctx.media.next();
                case "previous": return ctx.media.previous();
                default: return false;
            }
        } catch (RuntimeException e) {
            Log.warn("assistant could not drive the player: " + Log.describe(e));
            return false;
        }
    }

    @Override
    public String launchApp(String name) {
        try {
            List<AppEntry> entries = LauncherIndex.scan(LauncherIndex.defaultDirs());
            List<AppEntry> found = LauncherIndex.search(entries, name);
            if (found.isEmpty()) {
                return EngineText.t("no installed application matches that name",
                        "no installed application matches that name");
            }
            String problem = LauncherIndex.launch(found.get(0));
            return problem == null ? "" : problem;
        } catch (RuntimeException | LinkageError e) {
            return Log.describe(e);
        }
    }
}
