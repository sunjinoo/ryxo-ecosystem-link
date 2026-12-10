package com.dsx.core;

import com.dsx.platform.PlatformAdapter;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/**
 * The four cases the start-with-the-system choice has to agree on, run against a stand-in adapter so the decision can
 * be exercised without a Windows registry. The stand-in writes a file where the real adapter writes a Run value and
 * reads it back the same way, and it can be told to fail.
 *
 * Not a JUnit test: this project has no test runner, and the point is a printed table that says what each case did.
 * Run it with tools/autostart-cases.sh, which compiles the application classes and this file.
 */
public final class AutostartCases {

    /** A stand-in for the Windows adapter: one file where the real one writes HKCU\...\Run. */
    static final class StandIn implements PlatformAdapter {
        final Path entry;
        final boolean failWrites;
        int writes;
        int removes;

        StandIn(Path entry, boolean failWrites) { this.entry = entry; this.failWrites = failWrites; }

        public String id() { return "stand-in"; }
        public String label() { return "Stand-in"; }
        public PlatformInfo.Support support(String capability) { return PlatformInfo.Support.UNSUPPORTED; }
        public Result setWallpaper(Path image, String fit) { return new Result(false, "not a wallpaper adapter"); }
        public String currentWallpaper() { return ""; }
        public String autostartMethod() { return "Stand-in entry (" + entry + ")"; }
        public Path autostartEntry() { return entry; }
        public boolean autostartEnabled() { return Files.exists(entry); }

        public Result enableAutostart(String launchCommand) {
            if (failWrites) return new Result(false, "Could not write the entry: the stand-in was told to fail");
            writes++;
            try {
                Files.createDirectories(entry.getParent());
                Files.write(entry, launchCommand.getBytes(StandardCharsets.UTF_8));
                String back = new String(Files.readAllBytes(entry), StandardCharsets.UTF_8);
                if (!launchCommand.equals(back)) return new Result(false, "The entry did not survive the write: " + back);
                return new Result(true, "Entry written for this user: " + back, entry);
            } catch (Exception e) {
                return new Result(false, "Could not write the entry: " + e.getMessage());
            }
        }

        public Result disableAutostart() {
            removes++;
            try {
                return new Result(Files.deleteIfExists(entry), "Entry removed", entry);
            } catch (Exception e) {
                return new Result(false, "Could not remove the entry: " + e.getMessage());
            }
        }
    }

    static int failures = 0;

    static void check(String what, boolean got, boolean want) {
        boolean ok = got == want;
        if (!ok) failures++;
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + what + " -> " + got + " (wanted " + want + ")");
    }

    static Settings settings(Path file) {
        Settings s = new Settings(file);
        s.load();
        return s;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-autostart-cases");
        Path entry = dir.resolve("Ryxo.cmd");
        Path settingsFile = dir.resolve("settings-infinity.json");

        System.out.println("Case 1: a fresh start, no entry and no choice recorded");
        StandIn a = new StandIn(entry, false);
        Autostart.useAdapterForTest(a);
        Settings s1 = settings(settingsFile);
        boolean recorded1 = Autostart.chooseOnFirstRun(s1, true);
        check("the entry was written", Files.exists(entry), true);
        check("the entry names the layer flag", new String(Files.readAllBytes(entry), StandardCharsets.UTF_8).contains("--desktop-layer"), true);
        check("the choice was recorded", s1.getBool(Autostart.KEY_CHOSEN, false), true);
        check("the adapter saw one write", a.writes == 1, true);
        check("the choice is in the saved file", Files.readString(settingsFile).contains("autostartChosen"), true);

        System.out.println("Case 2: a start with the entry already there and no choice recorded");
        StandIn b = new StandIn(entry, false);
        Autostart.useAdapterForTest(b);
        Path sf2 = dir.resolve("settings-2.json");
        Settings s2 = settings(sf2);
        boolean recorded2 = Autostart.chooseOnFirstRun(s2, true);
        check("no second write", b.writes == 0, true);
        check("the choice was recorded", s2.getBool(Autostart.KEY_CHOSEN, false), true);
        check("recorded reports true", recorded2, true);

        System.out.println("Case 3: the person turns it on, then off, in Settings");
        StandIn c = new StandIn(entry, false);
        Autostart.useAdapterForTest(c);
        Autostart.Result off = Autostart.disable();
        check("off removes the entry", Files.exists(entry), false);
        check("off reports ok", off.ok, true);
        check("enabled reads off", Autostart.enabled(), false);
        Autostart.Result on = Autostart.enable("");
        check("on writes the entry", Files.exists(entry), true);
        check("on reports ok", on.ok, true);
        check("enabled reads on", Autostart.enabled(), true);
        check("the choice stays recorded across both", s2.getBool(Autostart.KEY_CHOSEN, false), true);

        System.out.println("Case 4: a start whose write fails");
        Path failed = dir.resolve("no-entry-here.cmd");
        StandIn d = new StandIn(failed, true);
        Autostart.useAdapterForTest(d);
        Path sf4 = dir.resolve("settings-4.json");
        Settings s4 = settings(sf4);
        boolean recorded4 = Autostart.chooseOnFirstRun(s4, false);
        check("nothing was written", Files.exists(failed), false);
        check("the choice was NOT recorded", s4.getBool(Autostart.KEY_CHOSEN, false), false);
        check("chooseOnFirstRun reports false", recorded4, false);
        check("enabled reads off", Autostart.enabled(), false);

        System.out.println("Case 5: the next start after that failure, with a write that works");
        StandIn e = new StandIn(failed, false);
        Autostart.useAdapterForTest(e);
        boolean recorded5 = Autostart.chooseOnFirstRun(s4, false);
        check("the retry wrote the entry", Files.exists(failed), true);
        check("the choice is now recorded", s4.getBool(Autostart.KEY_CHOSEN, false), true);
        check("chooseOnFirstRun reports true", recorded5, true);

        System.out.println("Case 6: the command written into the entry");
        Path install = dir.resolve("Ryxo");
        Files.createDirectories(install.resolve("runtime").resolve("bin"));
        Path launcher = install.resolve("Ryxo.cmd");
        Files.write(launcher, "@echo off\r\n".getBytes(StandardCharsets.UTF_8));
        String savedHome = System.getProperty("java.home");
        String savedLaunch = System.getProperty("dsx.launchCommand");
        System.clearProperty("dsx.launchCommand");
        System.setProperty("java.home", install.resolve("runtime").toString());
        String cmd = Autostart.launchCommand("");
        check("the entry names the launcher, not javaw", cmd.startsWith("\"" + launcher.toAbsolutePath() + "\""), true);
        check("the entry carries --tray", cmd.endsWith(" --tray"), true);
        check("the entry does not name a java executable", cmd.contains("javaw") || cmd.contains("/bin/java"), false);
        String cmdLayer = Autostart.launchCommand("--desktop-layer");
        check("the layer flag follows the launcher", cmdLayer.endsWith(" --tray --desktop-layer"), true);
        check("the launcher is found", Autostart.launcher() != null, true);
        // A machine with no launcher beside the runtime keeps the old behaviour rather than writing a path that is not there.
        System.setProperty("java.home", dir.resolve("no-launcher").resolve("runtime").toString());
        check("no launcher is reported when there is none", Autostart.launcher() == null, true);
        if (savedHome != null) System.setProperty("java.home", savedHome);
        if (savedLaunch != null) System.setProperty("dsx.launchCommand", savedLaunch);

        System.out.println();
        System.out.println(failures == 0 ? "all cases agree" : failures + " case(s) disagreed");
        System.exit(failures == 0 ? 0 : 1);
    }
}
