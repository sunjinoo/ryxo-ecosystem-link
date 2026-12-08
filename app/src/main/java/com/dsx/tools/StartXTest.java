package com.dsx.tools;

import com.dsx.core.Settings;
import com.dsx.launcher.AppEntry;
import com.dsx.startx.StartX;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Checks the Start X state: pins, groups, recents, keyboard movement and that all of it survives a restart. */
public final class StartXTest {
    private static int checks;
    private static int failed;

    public static void main(String[] a) throws Exception {
        Path dir = Files.createTempDirectory("startx-test");
        Path file = dir.resolve("settings.json");
        Settings s = new Settings(file);
        s.load();
        StartX x = new StartX(s);

        AppEntry firefox = new AppEntry("Firefox", "firefox %u", "", "", "Web browser", "Network", "test");
        AppEntry files = new AppEntry("Files", "nautilus", "", "", "Browse files", "System", "test");

        check("nothing pinned to begin", x.pins().isEmpty());
        x.pin(firefox);
        check("pin holds the entry", x.pins().size() == 1 && x.pins().get(0)[1].equals("Firefox"));
        x.pin(firefox);
        check("pinning twice keeps one pin", x.pins().size() == 1);
        check("isPinned reads the key", x.isPinned(firefox.key()));
        x.pin(files);
        check("order follows the pins", x.pins().get(1)[1].equals("Files"));

        x.createGroup("Work");
        check("group created", x.groups().containsKey("Work"));
        x.createGroup("Work");
        check("a group name is not created twice", x.groups().size() == 1);
        check("group takes a pinned entry", x.addToGroup("Work", firefox.key()));
        check("group refuses an entry that is not pinned", !x.addToGroup("Work", "cmd:nothing"));
        check("group holds the key", x.groups().get("Work").contains(firefox.key()));
        x.addToGroup("Work", firefox.key());
        check("the same key goes in once", x.groups().get("Work").size() == 1);

        x.unpin(firefox.key());
        check("unpin removes the pin", !x.isPinned(firefox.key()));
        check("unpin takes it out of its group", x.groups().get("Work").isEmpty());
        x.removeGroup("Work");
        check("group removed", x.groups().isEmpty());

        for (int i = 0; i < 14; i++) x.recordLaunch("cmd:app" + i);
        check("recents are capped", x.recents().size() == StartX.RECENT_LIMIT);
        check("newest recent is first", x.recents().get(0).equals("cmd:app13"));
        x.recordLaunch("cmd:app5");
        check("a repeated launch moves to the front", x.recents().get(0).equals("cmd:app5"));
        check("and is not duplicated", x.recents().stream().filter(k -> k.equals("cmd:app5")).count() == 1);

        check("down from nothing selects the first", StartX.move(-1, 1, 3) == 0);
        check("down at the end wraps", StartX.move(2, 1, 3) == 0);
        check("up at the start wraps", StartX.move(0, -1, 3) == 2);
        check("an empty list has no selection", StartX.move(0, 1, 0) == -1);

        check("grid is the default layout", x.gridLayout());
        x.setGridLayout(false);
        check("layout changes", !x.gridLayout());

        Settings reread = new Settings(file);
        reread.load();
        StartX again = new StartX(reread);
        check("pins survive a restart", again.pins().size() == 1 && again.pins().get(0)[1].equals("Files"));
        check("recents survive a restart", again.recents().get(0).equals("cmd:app5"));
        check("layout survives a restart", !again.gridLayout());

        Map<String, List<String>> g = again.groups();
        check("groups read back empty rather than missing", g.isEmpty());

        System.out.println("StartXTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL " + what); }
    }
}
