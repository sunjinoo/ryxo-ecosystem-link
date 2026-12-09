package com.dsx.tools;

import com.dsx.pkg.InstallModes;
import com.dsx.pkg.InstallModes.Group;
import com.dsx.pkg.InstallModes.Mode;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Headless checks for installation modes: sizes measured from a package, not estimated. */
public final class InstallModesTest {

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

    private static void put(ZipOutputStream zip, String name, int bytes) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(new byte[bytes]);
        zip.closeEntry();
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("ryxo-modes");
        Path archive = dir.resolve("package.zip");
        try (OutputStream out = Files.newOutputStream(archive); ZipOutputStream zip = new ZipOutputStream(out)) {
            put(zip, "com/dsx/ui/Main.class", 1000);
            put(zip, "com/dsx/core/AppPaths.class", 500);
            put(zip, "META-INF/MANIFEST.MF", 80);
            put(zip, "backgrounds/17.jpg", 4000);
            put(zip, "backgrounds/18.jpg", 2000);
            put(zip, "skins/library.rsk", 3000);
            put(zip, "assets/img/logo.png", 700);
        }

        List<Group> groups = InstallModes.measure(archive);
        check("groups measured", groups.size() >= 4);
        Group program = groups.stream().filter(g -> g.id.equals("program")).findFirst().orElseThrow();
        Group backgrounds = groups.stream().filter(g -> g.id.equals("backgrounds")).findFirst().orElseThrow();
        Group skins = groups.stream().filter(g -> g.id.equals("skins")).findFirst().orElseThrow();
        eq("program bytes measured", 1580L, program.bytes);
        eq("backgrounds bytes measured", 6000L, backgrounds.bytes);
        eq("skins bytes measured", 3000L, skins.bytes);
        eq("program is required", true, program.required);
        eq("backgrounds are optional", false, backgrounds.required);
        eq("program listed first", "program", groups.get(0).id);

        long minimal = InstallModes.bytesFor(groups, Mode.MINIMAL);
        long complete = InstallModes.bytesFor(groups, Mode.COMPLETE);
        eq("minimal is the program alone", 1580L, minimal);
        eq("complete is everything", 11280L, complete);
        check("complete is larger than minimal", complete > minimal);
        eq("custom has no size until chosen", -1L, InstallModes.bytesFor(groups, Mode.CUSTOM));

        eq("choosing backgrounds adds them", 7580L, InstallModes.bytesFor(groups, Set.of("backgrounds")));
        eq("choosing skins adds them", 4580L, InstallModes.bytesFor(groups, Set.of("skins")));
        eq("an unknown group adds nothing", 1580L, InstallModes.bytesFor(groups, Set.of("no-such-group")));
        eq("the program cannot be dropped", 1580L, InstallModes.bytesFor(groups, Set.of()));

        check("minimal text names the program", InstallModes.describe(Mode.MINIMAL).contains("program"));
        check("custom text says the program is always installed",
                InstallModes.describe(Mode.CUSTOM).contains("always installed"));
        check("complete text says everything", InstallModes.describe(Mode.COMPLETE).startsWith("Everything"));

        eq("human bytes: bytes", "512 B", InstallModes.humanBytes(512));
        eq("human bytes: megabytes", "1.0 MB", InstallModes.humanBytes(1024 * 1024));

        List<String> report = InstallModes.report(groups);
        eq("report has a line per mode", 3, report.size());
        check("report carries the measured minimal size", report.get(0).contains("1.5 KB"));

        Path json = dir.resolve("out/install-modes.json");
        InstallModes.writeJson(groups, json);
        String body = Files.readString(json, StandardCharsets.UTF_8);
        check("json names the program group", body.contains("\"program\""));
        check("json carries the complete size", body.contains("\"complete\": 11280"));

        // the real package, when it has been built: measured, never assumed
        Path built = Path.of("build/ryxo.jar");
        if (Files.isRegularFile(built)) {
            List<Group> real = InstallModes.measure(built);
            long realMinimal = InstallModes.bytesFor(real, Mode.MINIMAL);
            long realComplete = InstallModes.bytesFor(real, Mode.COMPLETE);
            check("built package: complete is larger than minimal", realComplete > realMinimal);
            check("built package: minimal is more than a megabyte", realMinimal > 1024 * 1024);
            System.out.println("measured on build/ryxo.jar: minimal " + InstallModes.humanBytes(realMinimal)
                    + ", complete " + InstallModes.humanBytes(realComplete));
            for (Group g : real) System.out.println("  " + g.id + " " + InstallModes.humanBytes(g.bytes)
                    + " (" + g.entries + " entries)");
        } else {
            System.out.println("build/ryxo.jar not present: measured sizes of the real package not checked here");
        }

        System.out.println(failures == 0
                ? "ALL PASS (" + checks + " checks)"
                : failures + " FAILURES of " + checks + " checks");
        if (failures != 0) System.exit(1);
    }
}
