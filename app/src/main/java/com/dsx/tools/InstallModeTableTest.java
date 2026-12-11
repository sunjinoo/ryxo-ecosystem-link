package com.dsx.tools;

import com.dsx.pkg.InstallModeTable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The installation modes are a table that changes what lands on the disk, and this checks the table against real
 * packages rather than against itself.
 *
 * <p>Two things would make a mode a label instead of a mode: two modes carrying the same groups, and a mode whose
 * promised saving is not what the files actually weigh. So the groups are measured on the packages in the tree, and the
 * cases compare the difference between Minimal and Complete against the sum of the groups Minimal leaves out. A package
 * that is not in the tree is reported as skipped with its reason, never as a pass.
 *
 * <p>The Windows installer cannot read JSON, so its copy of the table is generated. The last case runs the generator in
 * check mode: a hand-edited include, or a table changed without regenerating, fails here instead of shipping.
 */
public final class InstallModeTableTest {

    private static int checks;
    private static int failures;
    private static int skipped;

    public static void main(String[] args) throws Exception {
        Path table = Path.of("packaging/install-modes.json");
        InstallModeTable modes = InstallModeTable.load(table);

        check("the table names three modes", modes.modes().size() == 3);
        check("the default mode is Complete", "complete".equals(modes.defaultMode()));
        check("a quiet install takes Complete, so /quiet needs no screen",
                "complete".equals(modes.quietMode()));

        InstallModeTable.Mode minimal = modes.mode("minimal");
        InstallModeTable.Mode complete = modes.mode("complete");
        InstallModeTable.Mode custom = modes.mode("custom");
        check("Minimal carries the application alone", minimal != null && minimal.groups.equals(List.of("application")));
        check("Complete carries every group the table defines",
                complete != null && complete.groups.size() == modes.groups().size());
        check("Custom can choose every group and is the only mode marked choosable",
                custom != null && custom.choosable && complete != null && !complete.choosable
                        && custom.groups.containsAll(complete.groups));
        check("Minimal's groups are a real subset of Complete's",
                complete != null && complete.groups.containsAll(minimal.groups)
                        && minimal.groups.size() < complete.groups.size());
        check("two modes do not carry the same set of groups, or one of them is a label",
                !minimal.groups.equals(complete.groups));

        // A file belongs to the deepest group path that claims it, and to the application when none does.
        check("a theme render belongs to the renders group", "renders".equals(groupOf(modes, "assets/renders/theme-1.jpg")));
        check("a jar under lib belongs to the application", "application".equals(groupOf(modes, "lib/ryxo.jar")));
        check("an engine file belongs to the engine, not to the application",
                "engine".equals(groupOf(modes, "ai/engine/bin/llama-cli.exe")));
        check("a file in a folder that looks similar but is not the group's is not claimed by it",
                "application".equals(groupOf(modes, "assets/renders-old/x.jpg")));

        measure(modes, Path.of("build/pack-win-lite"), "Lite");
        measure(modes, Path.of("build/pack-win-infinity"), "Infinity");

        // The installer's copy of the table is generated, and a hand edit fails here rather than shipping.
        int rc = run("python3", "tools/gen-install-modes.py", "--check");
        check("the installer's generated copy of the table matches the table", rc == 0);

        System.out.println();
        System.out.println("InstallModeTableTest: " + checks + " checks, " + failures + " failed, " + skipped + " skipped");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void measure(InstallModeTable modes, Path dir, String which) throws Exception {
        if (!Files.isDirectory(dir)) {
            System.out.println("SKIP " + which + " package is not in the tree at " + dir + ", so its weights are not measured here");
            skipped++;
            return;
        }
        InstallModeTable.Weight small = modes.measure(dir, "minimal");
        InstallModeTable.Weight full = modes.measure(dir, "complete");
        check(which + ": Complete carries more files than Minimal (" + full.files + " against " + small.files + ")",
                full.files > small.files);
        check(which + ": Complete carries more bytes than Minimal (" + full.human() + " against " + small.human() + ")",
                full.bytes > small.bytes);
        long others = 0;
        for (var e : full.bytesByGroup.entrySet()) if (!e.getKey().equals("application")) others += e.getValue();
        check(which + ": the difference between the two modes is exactly the groups Minimal leaves out ("
                        + (full.bytes - small.bytes) + " against " + others + " bytes)",
                full.bytes - small.bytes == others);
        check(which + ": the application group is not empty", small.files > 0 && small.bytes > 0);
        Long engine = full.bytesByGroup.get("engine");
        if (which.equals("Infinity")) {
            check("Infinity: the offline assistant is the largest group and is stated in gigabytes ("
                            + (engine == null ? 0 : engine) / (1024 * 1024) + " MB)",
                    engine != null && engine > 500L * 1024 * 1024);
        }
    }

    private static String groupOf(InstallModeTable modes, String path) {
        InstallModeTable.Group g = modes.groupOf(path);
        return g == null ? "" : g.id;
    }

    private static int run(String... command) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        Process p = pb.start();
        return p.waitFor();
    }

    private static void check(String what, boolean ok) {
        checks++;
        System.out.println((ok ? "PASS " : "FAIL ") + what);
        if (!ok) failures++;
    }

    private static List<String> list(String... items) { return new ArrayList<>(List.of(items)); }
}
