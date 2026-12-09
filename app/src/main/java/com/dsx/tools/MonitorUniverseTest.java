package com.dsx.tools;

import com.dsx.display.MonitorUniverse;
import com.dsx.display.MonitorUniverse.Monitor;
import com.dsx.display.MonitorUniverse.Reconciliation;
import com.dsx.display.ScreenTheme;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Headless checks for the multi-monitor model: enumeration, per-screen settings, detach, reattach, storage. */
public final class MonitorUniverseTest {

    private static int checks = 0;
    private static int failures = 0;

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL " + what); }
    }

    private static void eq(String what, Object expected, Object actual) {
        checks++;
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) { failures++; System.out.println("FAIL " + what + " expected=" + expected + " actual=" + actual); }
    }

    private static Monitor screen(String id, String label, int x, int w, int h, double scale, boolean primary) {
        return new Monitor(id, label, x, 0, w, h, scale, primary);
    }

    public static void main(String[] args) throws Exception {
        List<Monitor> detected = new ArrayList<>();
        detected.add(screen("S1", "Built-in", 0, 1920, 1080, 1.0, true));
        detected.add(screen("S2", "Studio", 1920, 2560, 1440, 1.5, false));

        MonitorUniverse u = new MonitorUniverse(() -> new ArrayList<>(detected));
        Reconciliation r = u.reconcile();
        eq("two screens", 2, r.count());
        eq("both attached first time", 2, r.attached.size());
        eq("both unconfigured", 2, r.unconfigured.size());
        eq("primary flagged", true, u.byId("S1").primary);
        eq("pixel width honours scale", 3840, u.byId("S2").pixelWidth());
        eq("unknown id", null, u.byId("nope"));

        check("set wallpaper", u.setWallpaper("S1", "/w/a.jpg"));
        check("set layout", u.setLayout("S1", "stack"));
        check("set theme", u.setTheme("S1", "dwarf-ember"));
        eq("S1 configured", true, u.byId("S1").configured());
        eq("S2 still unconfigured", false, u.byId("S2").configured());
        eq("blank layout refused", false, u.setLayout("S1", "  "));
        eq("unknown screen refused", false, u.setWallpaper("nope", "/w/x.jpg"));
        eq("layout unchanged after refusal", "stack", u.byId("S1").layout);

        r = u.reconcile();
        eq("second look keeps settings", 2, r.retained.size());
        eq("no new screens second look", 0, r.attached.size());
        eq("wallpaper survived reconcile", "/w/a.jpg", u.byId("S1").wallpaper);

        detected.remove(1);
        r = u.reconcile();
        eq("one screen after unplug", 1, r.count());
        eq("detach reported", "S2", r.detached.isEmpty() ? "" : r.detached.get(0));
        eq("offline keeps the screen", 1, u.offline().size());

        u.setTheme("S2", "dwarf-ice");
        detected.add(screen("S2", "Studio", 1920, 2560, 1440, 1.5, false));
        r = u.reconcile();
        eq("reattach restores", 2, r.retained.size());
        eq("theme survived the unplug", "dwarf-ice", u.byId("S2").theme);
        eq("nothing left offline", 0, u.offline().size());

        detected.add(screen("S3", "Projector", 4480, 1280, 720, 1.0, false));
        r = u.reconcile();
        eq("new screen attached", 1, r.attached.size());
        eq("new screen unconfigured", "S3", r.unconfigured.isEmpty() ? "" : r.unconfigured.get(0));

        eq("apply to all", 3, u.applyToAll("/w/shared.jpg", null, null));
        eq("all share wallpaper", "/w/shared.jpg", u.byId("S3").wallpaper);
        eq("layout untouched by apply-all", "stack", u.byId("S1").layout);

        detected.add(screen("S1", "Built-in", 0, 1920, 1080, 1.0, true));
        r = u.reconcile();
        eq("duplicate id not double counted", 3, r.count());

        Path dir = Files.createTempDirectory("ryxo-monitors");
        Path file = dir.resolve("nested/monitors.conf");
        u.save(file);
        check("save wrote the file", Files.isRegularFile(file));
        MonitorUniverse v = new MonitorUniverse(() -> {
            List<Monitor> again = new ArrayList<>();
            again.add(screen("S1", "Built-in", 0, 1920, 1080, 1.0, true));
            again.add(screen("S2", "Studio", 1920, 2560, 1440, 1.5, false));
            again.add(screen("S3", "Projector", 4480, 1280, 720, 1.0, false));
            return again;
        });
        v.load(file);
        Reconciliation rr = v.reconcile();
        eq("loaded settings restore", "/w/shared.jpg", v.byId("S2").wallpaper);
        eq("loaded theme restores", "dwarf-ice", v.byId("S2").theme);
        eq("loaded layout restores", "stack", v.byId("S1").layout);
        eq("loaded geometry restores", 1.5, v.byId("S2").scale);

        String good = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        Files.write(file, (good + "S9\tnotanumber\t0\t0\t0\t1\t0\tBad\t\t\t\n").getBytes(StandardCharsets.UTF_8));
        MonitorUniverse w = new MonitorUniverse(ArrayList::new);
        w.load(file);
        check("damaged row does not take the file down", w.offline().size() >= 3);

        Path missing = dir.resolve("absent.conf");
        MonitorUniverse x = new MonitorUniverse(ArrayList::new);
        x.load(missing);
        eq("missing file is not an error", 0, x.offline().size());

        String statement = MonitorUniverse.wallpaperStatement("Linux");
        check("statement names the product", statement.contains("Ryxo"));
        check("statement does not claim the OS wallpaper", statement.contains("does not change it"));

        eq("summary counts screens", true, u.reconcile().summary().startsWith("3 screens"));


        // a screen's saved theme id becomes an index into the desktop's theme list
        java.util.List<String> keys = java.util.List.of("dwarf", "stealth-black", "dwarf-ember");
        java.util.List<Integer> numbers = java.util.List.of(290, 12, 300);
        eq("theme by key", 1, ScreenTheme.indexFor("stealth-black", keys, numbers));
        eq("theme by number as text", 2, ScreenTheme.indexFor("300", keys, numbers));
        eq("blank theme means no preference", -1, ScreenTheme.indexFor("  ", keys, numbers));
        eq("theme the build no longer carries", -1, ScreenTheme.indexFor("retired-theme", keys, numbers));
        eq("null theme means no preference", -1, ScreenTheme.indexFor(null, keys, numbers));
        eq("case does not matter", 0, ScreenTheme.indexFor("DWARF", keys, numbers));
        eq("screen by window position", "S2",
                ScreenTheme.screenFor(u.active(), 2000, 100) == null ? "" : ScreenTheme.screenFor(u.active(), 2000, 100).id);
        eq("window off every screen falls back to primary", "S1",
                ScreenTheme.screenFor(u.active(), 99999, 99999) == null ? "" : ScreenTheme.screenFor(u.active(), 99999, 99999).id);


        // the screen record the desktop reads: saved wallpaper for the screen under the window
        Path conf = Files.createTempDirectory("ryxo-screenconf").resolve("monitors.conf");
        MonitorUniverse seed = new MonitorUniverse(() -> {
            List<Monitor> l = new ArrayList<>();
            l.add(screen("display-0", "Display 1", 0, 1600, 1000, 1.0, true));
            return l;
        });
        seed.reconcile();
        seed.setWallpaper("display-0", "/tmp/example-wallpaper.png");
        seed.setTheme("display-0", "290");
        seed.save(conf);
        Monitor fromFile = ScreenTheme.monitorFor(conf, 100, 100, () -> {
            List<Monitor> l = new ArrayList<>();
            l.add(screen("display-0", "Display 1", 0, 1600, 1000, 1.0, true));
            return l;
        });
        eq("desktop reads the screen's wallpaper", "/tmp/example-wallpaper.png", fromFile == null ? "" : fromFile.wallpaper);
        eq("desktop reads the screen's theme", "290", fromFile == null ? "" : fromFile.theme);
        eq("no screens means no record", null, ScreenTheme.monitorFor(conf, 0, 0, ArrayList::new));

        System.out.println(failures == 0
                ? "ALL PASS (" + checks + " checks)"
                : failures + " FAILURES of " + checks + " checks");
        if (failures != 0) System.exit(1);
    }
}
