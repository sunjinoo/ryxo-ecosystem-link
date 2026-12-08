package com.dsx.tools;

import com.dsx.core.Notifications;
import com.dsx.core.Settings;
import com.dsx.gaming.GameLibrary;
import com.dsx.gaming.GamingMode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Headless proof of the game library: it persists, it edits, it refuses to launch what is not there, and the
 *  gaming mode still refuses protected processes. No game is started and no process is touched. */
public final class GamingTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-gaming-test");
        Path file = dir.resolve("settings.json");

        Settings s = new Settings(file);
        s.load();
        GameLibrary lib = new GameLibrary(s);

        failures += check("an empty library lists nothing", lib.list().isEmpty());

        GameLibrary.Game g = lib.add("Test Game", "/tmp/does-not-exist/TestGame.exe", "--fullscreen");
        failures += check("adding a game gives it an id", !g.id.isBlank());
        failures += check("adding a game puts it in the library", lib.list().size() == 1);
        failures += check("the game keeps its executable path", lib.get(g.id).exe.endsWith("TestGame.exe"));

        Settings reopened = new Settings(file);
        reopened.load();
        GameLibrary lib2 = new GameLibrary(reopened);
        failures += check("the library survives a restart", lib2.list().size() == 1);
        failures += check("the profile flags survive a restart", lib2.list().get(0).reduceEffects);

        g.quiet = false;
        g.closeOnStart.add("discord");
        lib.update(g);
        failures += check("an edited flag is saved", !lib.get(g.id).quiet);
        failures += check("the close list is saved", lib.get(g.id).closeOnStart.contains("discord"));

        Map<String, Object> profile = lib.profile(g);
        failures += check("the profile carries all four switches",
                profile.containsKey("reduceEffects") && profile.containsKey("hideWidgets")
                        && profile.containsKey("quiet") && profile.containsKey("overlay"));
        failures += check("the profile carries the close list", profile.containsKey("closeOnStart"));

        failures += check("a detected process finds its library entry", lib.forProcess("TestGame") != null);
        failures += check("a detected process name with .exe still matches", lib.forProcess("TestGame.exe") != null);
        failures += check("an unrelated process matches nothing", lib.forProcess("firefox") == null);

        String missing = lib.launch(g);
        failures += check("launching a missing executable is refused, not faked", missing.startsWith("Not launched"));

        GameLibrary.Game folder = lib.add("Folder", dir.toString(), "");
        String dirReport = lib.launch(folder);
        failures += check("launching a folder is refused", dirReport.contains("folder"));

        GameLibrary.Game empty = lib.add("Empty", "", "");
        failures += check("an entry with no path is refused", lib.launch(empty).contains("no executable path"));

        failures += check("removing a game removes it", lib.remove(folder.id) && lib.get(folder.id) == null);
        failures += check("removal is persisted", new GameLibrary(reload(file)).get(folder.id) == null);

        GamingMode mode = new GamingMode(s, new Notifications());
        failures += check("a system process is refused", mode.denied("svchost.exe"));
        failures += check("an antivirus process is refused", mode.denied("MsMpEng.exe"));
        failures += check("an anti-cheat process is refused", mode.denied("EasyAntiCheat.exe"));
        failures += check("an ordinary game is not on the deny list", !mode.denied("TestGame.exe"));
        failures += check("the accessibility bus is refused", mode.denied("at-spi-bus-launcher"));
        failures += check("the session bus is refused", mode.denied("dbus-daemon"));
        failures += check("the display server is refused", mode.denied("Xwayland"));
        failures += check("the audio server is refused", mode.denied("pipewire"));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }

    private static Settings reload(Path file) {
        Settings s = new Settings(file);
        s.load();
        return s;
    }

    private static int check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        return ok ? 0 : 1;
    }
}
