package com.dsx.tools;

import com.dsx.core.Autostart;
import com.dsx.core.Settings;
import com.dsx.platform.PlatformAdapter;
import com.dsx.core.PlatformInfo;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The start-with-the-system decision, driven through the adapter seam instead of the real registry.
 *
 * <p>Autostart had no test of its own: it was covered by a manual probe that asserts nothing, so "start with Windows"
 * was a claim with nothing behind it. This exercises the decisions - one entry, removing it, the first-run default
 * written once, and a person's off never silently turned back on - against a stand-in adapter that writes a real file in
 * a temporary folder and counts what it was asked to do.
 */
public final class AutostartTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("ryxo-autostart");
        FakeAdapter fake = new FakeAdapter(tmp.resolve("autostart.desktop"));
        Autostart.useAdapterForTest(fake);

        // Enabling writes one entry and only one.
        Autostart.Result on = Autostart.enable();
        failures += check("enabling reports what the platform did: " + on.message, on.ok);
        failures += check("enabling wrote exactly one entry", fake.writes == 1);
        failures += check("and the entry is there", Files.isRegularFile(fake.entry));
        failures += check("and the app agrees it is on", Autostart.enabled());
        String body = Files.readString(fake.entry, StandardCharsets.UTF_8);
        failures += check("the entry holds one launch command, not a list: " + body.replace('\n', ' '),
                body.lines().filter(l -> !l.isBlank()).count() == 1);
        failures += check("and that command is the one Autostart builds", body.contains("--tray"));

        // Enabling again does not stack entries.
        Autostart.enable();
        failures += check("a second enable rewrites the same entry rather than adding another",
                fake.writes == 2 && Files.readAllLines(fake.entry).size() == 1);

        // Disabling removes it.
        Autostart.Result off = Autostart.disable();
        failures += check("disabling reports what the platform did: " + off.message, off.ok);
        failures += check("disabling removed the entry", !Files.exists(fake.entry));
        failures += check("and the app agrees it is off", !Autostart.enabled());

        // The first-run default: written once, recorded only when the write really happened.
        Path s1 = tmp.resolve("settings-first-run.json");
        Settings settings = new Settings(s1);
        FakeAdapter first = new FakeAdapter(tmp.resolve("first.desktop"));
        Autostart.useAdapterForTest(first);
        boolean recorded = Autostart.chooseOnFirstRun(settings, false);
        failures += check("the first run records the choice it made", recorded);
        failures += check("and it wrote the entry once", first.writes == 1 && Files.isRegularFile(first.entry));
        boolean again = Autostart.chooseOnFirstRun(settings, false);
        failures += check("a second run does not rewrite it", !again && first.writes == 1);

        // A person who turned it off is not silently re-enabled.
        Autostart.disable();
        int writesBefore = first.writes;
        boolean afterOptOut = Autostart.chooseOnFirstRun(settings, false);
        failures += check("someone who turned it off stays off: no write, no record",
                !afterOptOut && first.writes == writesBefore && !Files.exists(first.entry));

        // A write that failed leaves the choice unmade, so the next start tries again.
        Path s2 = tmp.resolve("settings-failed-write.json");
        Settings failing = new Settings(s2);
        FakeAdapter refuses = new FakeAdapter(tmp.resolve("refused.desktop"));
        refuses.refuse = true;
        Autostart.useAdapterForTest(refuses);
        boolean recordedOnFailure = Autostart.chooseOnFirstRun(failing, false);
        failures += check("a write that failed does not record the choice", !recordedOnFailure);
        failures += check("and the next start therefore tries again",
                !new Settings(s2).getBool(Autostart.KEY_CHOSEN, false));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }

    /** A platform with a real file behind it and a count of what it was asked to do. */
    private static final class FakeAdapter implements PlatformAdapter {
        final Path entry;
        int writes = 0;
        boolean refuse = false;

        FakeAdapter(Path entry) { this.entry = entry; }

        @Override public String id() { return "fake"; }
        @Override public String label() { return "Test platform"; }
        @Override public PlatformInfo.Support support(String capability) { return PlatformInfo.Support.FULLY_SUPPORTED; }
        @Override public Result setWallpaper(Path image, String fit) { return new Result(false, "not a wallpaper test"); }
        @Override public String currentWallpaper() { return ""; }
        @Override public String autostartMethod() { return "a file in a temporary folder"; }
        @Override public Path autostartEntry() { return entry; }

        @Override public Result enableAutostart(String launchCommand) {
            if (refuse) return new Result(false, "the platform refused the write", entry);
            writes++;
            try {
                Files.createDirectories(entry.getParent());
                Files.writeString(entry, launchCommand + System.lineSeparator(), StandardCharsets.UTF_8);
                return new Result(true, "wrote " + entry, entry);
            } catch (Exception e) {
                return new Result(false, "could not write " + entry + ": " + e, entry);
            }
        }

        @Override public Result disableAutostart() {
            try {
                Files.deleteIfExists(entry);
                return new Result(true, "removed " + entry, entry);
            } catch (Exception e) {
                return new Result(false, "could not remove " + entry + ": " + e, entry);
            }
        }
    }
}
