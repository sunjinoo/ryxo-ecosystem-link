package com.dsx.tools;

import com.dsx.core.UninstallInventory;
import com.dsx.core.UninstallInventory.Kind;
import com.dsx.core.UninstallInventory.Plan;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

/** Headless checks for the uninstall inventory and the upgrade promise. */
public final class UninstallInventoryTest {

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

    private static void write(Path p, String body) throws Exception {
        Files.createDirectories(p.getParent());
        Files.write(p, body.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("ryxo-uninstall");
        write(root.resolve("settings.json"), "{\"a\":1}");
        write(root.resolve("profiles/work.json"), "profile");
        write(root.resolve("themes/dwarf-ember/theme.json"), "theme");
        write(root.resolve("skins/x/skin.css"), "css");
        write(root.resolve("plugins/p.jar"), "jar");
        write(root.resolve("logs/app.log"), "log line");
        write(root.resolve("wallpapers/mine.png"), "png bytes here");
        write(root.resolve("exports/my-theme.json"), "export");

        UninstallInventory inv = new UninstallInventory(root).scan();
        eq("every file inventoried", 8, inv.items().size());
        eq("settings recognised", Kind.SETTINGS, inv.items().stream().filter(i -> i.relative(root).equals("settings.json")).findFirst().orElseThrow().kind);
        eq("profiles recognised", Kind.PROFILES, inv.items().stream().filter(i -> i.relative(root).startsWith("profiles/")).findFirst().orElseThrow().kind);
        eq("themes recognised", Kind.THEMES, inv.items().stream().filter(i -> i.relative(root).startsWith("themes/")).findFirst().orElseThrow().kind);
        eq("user wallpaper is user content", Kind.USER_CONTENT, inv.items().stream().filter(i -> i.relative(root).startsWith("wallpapers/")).findFirst().orElseThrow().kind);
        eq("an export is user content", Kind.USER_CONTENT, inv.items().stream().filter(i -> i.relative(root).startsWith("exports/")).findFirst().orElseThrow().kind);
        eq("logs are logs", Kind.LOGS, inv.items().stream().filter(i -> i.relative(root).startsWith("logs/")).findFirst().orElseThrow().kind);
        eq("user content counted", 2, inv.countOf(Kind.USER_CONTENT));
        check("sizes add up", inv.bytesOf(Kind.USER_CONTENT) > 0);

        // the defaults: settings, profiles, themes, skins, resources and user files are kept
        Set<Kind> keepDefaults = EnumSet.of(Kind.SETTINGS, Kind.PROFILES, Kind.THEMES, Kind.SKINS, Kind.RESOURCES,
                Kind.USER_CONTENT);
        Plan keepAll = inv.planRemoval(keepDefaults, false);
        eq("keeping everything removes only program files and logs", 1, keepAll.remove.size());
        check("nothing refused when nothing personal is touched", !keepAll.refused());
        eq("logs go", Kind.LOGS, keepAll.remove.get(0).kind);

        // removing everything without saying so is refused for the user's own files
        Plan nuke = inv.planRemoval(EnumSet.noneOf(Kind.class), false);
        check("plan refuses to take user content unasked", nuke.refused());
        eq("refusals name both personal files", 2, nuke.refusals.size());
        eq("user content left out of the removal", 2, (int) nuke.keep.stream().filter(i -> i.kind == Kind.USER_CONTENT).count());
        check("plan does not claim user content is included", !nuke.includesUserContent);

        // saying so explicitly lets the plan include them
        Plan explicit = inv.planRemoval(EnumSet.noneOf(Kind.class), true);
        check("explicit inclusion has no refusals", !explicit.refused());
        check("explicit inclusion says user content is included", explicit.includesUserContent);
        eq("everything is then in the plan", 8, explicit.remove.size());

        // execute refuses a user file even when handed a plan that contains one
        boolean refused = false;
        try {
            inv.execute(explicit);
        } catch (Exception e) {
            refused = true;
        }
        check("execute refuses to delete a user file", refused);
        check("the user's wallpaper is still on disk", Files.isRegularFile(root.resolve("wallpapers/mine.png")));

        // the upgrade promise
        Plan upgrade = inv.planUpgrade();
        eq("upgrade removes only program files and logs", 1, upgrade.remove.size());
        check("upgrade keeps settings", upgrade.keep.stream().anyMatch(i -> i.relative(root).equals("settings.json")));
        check("upgrade keeps profiles", upgrade.keep.stream().anyMatch(i -> i.relative(root).startsWith("profiles/")));
        check("upgrade keeps themes", upgrade.keep.stream().anyMatch(i -> i.relative(root).startsWith("themes/")));
        check("upgrade keeps the user's own files", upgrade.keep.stream().anyMatch(i -> i.relative(root).startsWith("wallpapers/")));
        check("upgrade must-keep list names the settings", inv.upgradeMustKeep().contains("settings.json"));
        eq("upgrade must-keep covers settings, profiles, themes, skins and both user files", 6, inv.upgradeMustKeep().size());

        eq("human bytes: bytes", "512 B", UninstallInventory.humanBytes(512));
        eq("human bytes: kilobytes", "1.5 KB", UninstallInventory.humanBytes(1536));
        eq("human bytes: megabytes", "2.0 MB", UninstallInventory.humanBytes(2 * 1024 * 1024));

        UninstallInventory empty = new UninstallInventory(root.resolve("does-not-exist")).scan();
        eq("a missing data folder is an empty inventory, not an error", 0, empty.items().size());

        System.out.println(failures == 0
                ? "ALL PASS (" + checks + " checks)"
                : failures + " FAILURES of " + checks + " checks");
        if (failures != 0) System.exit(1);
    }
}
