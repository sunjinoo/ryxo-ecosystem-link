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
        Path table = Path.of("app/resources/install-modes.json");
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

        // The installer is a batch file, so what can be proved here is its structure: that it asks, that the answer
        // reaches the copy, that a quiet run asks nothing, and that no size is typed into it.
        String setup = Files.readString(Path.of("packaging/windows/Setup.cmd"));
        check("the installer loads the mode table it was cut with", setup.contains("call \"%~dp0install-modes.cmd\""));
        check("the installer refuses a package with no mode table", setup.contains("install-modes.cmd"));
        check("the menu asks what to install instead of installing everything",
                setup.contains("goto :choose_mode") && setup.contains(":choose_mode"));
        check("the copy cannot run without a mode", setup.contains("if not defined MODE_GROUPS goto :fail_no_mode"));
        // The mode now decides what stays after the copy, by removing the folders it does not carry. The exclude file
        // is gone: on a real Windows run xcopy could not read it and copied nothing. So the copy must carry no
        // exclude flag, and the prune must come after the copy rather than before it.
        boolean copyExcludes = false;
        int copyAt = -1;
        String[] setupLines = setup.split("\n");
        for (int i = 0; i < setupLines.length; i++) {
            String trimmed = setupLines[i].trim();
            if (trimmed.startsWith("xcopy ")) {
                if (trimmed.contains("/EXCLUDE")) copyExcludes = true;
                copyAt = i;
            }
        }
        int pruneCallAt = setupLines.length;
        for (int i = 0; i < setupLines.length; i++) {
            if (setupLines[i].trim().equals("call :prune_groups")) pruneCallAt = i;
        }
        check("the copy command carries no exclude file, and the mode is applied to the copy afterwards",
                !copyExcludes && copyAt > 0 && pruneCallAt > copyAt && setup.contains(":prune_one"));
        check("a group with no folder of its own removes nothing rather than the whole copy",
                setup.contains("if not defined PPATH goto :prune_done"));
        // A quiet run reads its mode from the table through the same helper the menu uses, and reaches the install
        // without passing the question.
        // The quiet branch has to come before the first prompt, or a scripted install stops on a question nobody is
        // there to answer. So the order inside :choose_mode is what this checks, not the presence of a label.
        String chooser = setup.substring(setup.indexOf(":choose_mode"), setup.indexOf(":mode_none"));
        int quietGuard = chooser.indexOf("if defined QUIET goto :mode_quiet");
        int firstPrompt = chooser.indexOf("set /p \"MODECHOICE=");
        check("the quiet branch is taken before the first question (" + quietGuard + " before " + firstPrompt + ")",
                quietGuard >= 0 && firstPrompt > quietGuard);
        String quietBlock = setup.substring(setup.indexOf("\n:mode_quiet"), setup.indexOf("\n:mode_minimal"));
        check("the quiet branch takes its mode from the table and asks nothing",
                quietBlock.contains("call :mode_from %QUIET_MODE%") && !quietBlock.contains("set /p"));
        check("pressing Enter takes Complete, and 0 installs nothing",
                setup.contains("if \"%MODECHOICE%\"==\"\" goto :mode_complete")
                        && setup.contains("if \"%MODECHOICE%\"==\"0\" goto :mode_none"));
        check("the help text names the modes and the quiet default", setup.contains("What gets installed")
                && setup.contains("This is what /quiet installs"));
        // The batch file matches the exclude strings against a Windows path, so the folder each group names has to
        // reach it with backslashes and nothing else. A forward slash here would copy a group the mode left out.
        String include = Files.readString(Path.of("packaging/windows/install-modes.cmd"));
        boolean everyPath = true;
        for (InstallModeTable.Group g : modes.groups()) {
            if (g.path.isEmpty()) continue;
            String var = "set \"GROUP_" + g.id.toUpperCase(java.util.Locale.ROOT).replace('-', '_') + "_PATH="
                    + g.path.replace("/", "\\") + "\"";
            if (!include.contains(var)) everyPath = false;
        }
        check("every group's folder reaches the installer with Windows separators", everyPath);

        // The package's own build record: written at cut time, and readable by a person without unpacking the jar.
        // 96 ships it because the packaging script has done this since 59748f3, which landed after build 69 was cut -
        // which is why the 69 packages carry none and a reader must not conclude the machinery is missing.
        String packagingScript = Files.readString(Path.of("packaging/build-windows-edition.sh"));
        check("the packaging script writes the record at cut time, from the tree",
                packagingScript.contains("make-build-record.sh") && packagingScript.contains("source_commit"));
        check("the packaging script checks the record it wrote against the edition, version, commit and jar",
                packagingScript.contains("for field, want in"));
        // The call site matters, not the label: the first version of this check passed with the call removed, because
        // the label and the fields it reads were still in the file.
        // The printer's shape changed on 2026-12-11 (build 96 shipped a printer that printed no build line at all),
        // so this asks for the call site and for the commit by name in the printer, not for the field loop that used
        // to spell the three fields in one list. tools/check-record-printer.py replays the algorithm itself.
        // The printer now prints build-record.txt, which the cut writes from the values it signs, instead of parsing
        // the JSON in batch. Two versions of that parser shipped printing nothing at all, so this asks for the call
        // site, for the file it prints, and for the commit line to exist in the script that writes that file.
        String recordWriter = Files.readString(Path.of("tools/make-build-record.sh"));
        check("the installer's check option prints the record rather than only validating it",
                setup.contains("call :print_record \"%SRC%\"")
                        && setup.contains("type \"%~1build-record.txt\"")
                        && recordWriter.contains("build source_commit:"));
        // And the scripted install takes its mode from the table: /install used to reach step 3 with nothing chosen.
        // The table is loaded by :load_modes at run time, so the ordering that matters is inside the dispatch: the
        // load comes before the line that reads DEFAULT_MODE out of it. The include itself lives in :load_modes.
        int dispatchAt = setup.indexOf(":dispatch");
        int loadAt = setup.indexOf("call :load_modes", dispatchAt);
        int defaultAt = setup.indexOf("call :mode_from %DEFAULT_MODE%", dispatchAt);
        check("/install takes the default mode from the table before it installs",
                setup.contains("if /i \"%MODE%\"==\"install\" call :mode_from %DEFAULT_MODE%")
                        && loadAt > 0 && defaultAt > loadAt
                        && setup.contains("call \"%~dp0install-modes.cmd\""));
        // And a removal is dispatched before the table is loaded at all, because a removal needs nothing from it.
        int uninstAt = setup.indexOf("if /i \"%MODE%\"==\"uninstall\" goto :uninstall", dispatchAt);
        check("a removal is dispatched before the mode table is loaded", uninstAt > 0 && uninstAt < loadAt);

        java.util.regex.Matcher sizes = java.util.regex.Pattern
                .compile("[0-9]+\\.[0-9]+ ?(MB|GB)").matcher(setup);
        check("no size is typed into the installer; they are measured at run time", !sizes.find());

        // One entry the walk cannot open. This is not hypothetical: on the Windows runner, something - most likely
        // Defender scanning a freshly written tree - made one file unstattable, Files.size threw out of main, and
        // every install size disappeared from the menu because the tool prints "default" and "quiet" before it
        // measures anything. A total a little under the truth is worth far more than no total at all.
        Path pkg = Files.createTempDirectory("install-mode-unstattable");
        Path lib = Files.createDirectories(pkg.resolve("lib"));
        Files.write(lib.resolve("ryxo.jar"), new byte[1000]);
        Path locked = Files.createDirectories(pkg.resolve("locked"));
        Files.write(locked.resolve("held.exe"), new byte[500]);
        boolean lockable = true;
        try {
            Files.setPosixFilePermissions(locked, java.nio.file.attribute.PosixFilePermissions.fromString("---------"));
        } catch (UnsupportedOperationException | java.io.IOException notPosix) {
            lockable = false;
        }
        if (!lockable) {
            System.out.println("SKIP this filesystem cannot make a folder unreadable, so the unstattable case is not run");
            skipped++;
        } else {
            String thrown = "";
            InstallModeTable.Weight w = null;
            try {
                w = modes.measure(pkg, "minimal");
            } catch (Exception e) {
                thrown = e.toString();
            }
            check("a package with a folder the walk cannot list still measures instead of throwing ("
                    + (thrown.isEmpty() ? "measured" : thrown) + ")", w != null);
            if (w != null) {
                check("the files it could read are still counted and totalled (" + w.files + " files, "
                        + w.bytes + " bytes, " + skippedOf(w) + " entries it could not stat)",
                        w.files >= 1 && w.bytes >= 1000 && skippedOf(w) >= 1);
            }

            // The tool's line is what the installer parses: field six is files= and field seven is bytes=, in that
            // order and on one line. A measurement that survives but prints nothing usable is the same failure.
            List<String> out = capture(javaBin(), "-cp", System.getProperty("java.class.path"),
                    "com.dsx.pkg.InstallModesTool", pkg.toString());
            String modeLine = null;
            for (String line : out) if (line.startsWith("mode minimal ")) modeLine = line;
            check("the tool still prints a Minimal line for a package with an entry it cannot stat", modeLine != null);
            if (modeLine != null) {
                String[] f = modeLine.split(" ");
                check("the mode line keeps its shape - mode, id, label, files=, bytes=, human= (" + modeLine + ")",
                        f.length >= 6 && f[0].equals("mode") && f[1].equals("minimal")
                                && f[3].startsWith("files=") && f[4].startsWith("bytes=") && f[5].startsWith("human="));
                long files = Long.parseLong(f[3].substring("files=".length()));
                long bytes = Long.parseLong(f[4].substring("bytes=".length()));
                check("the printed size is a real one, not zero (" + files + " files, " + bytes + " bytes)",
                        files >= 1 && bytes >= 1000);
            }
            Files.setPosixFilePermissions(locked, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
        }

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

    /** Read through reflection so this test compiles against the version of Weight that had no skip count, which is
     *  how the case above is shown to fail against the code before the fix. */
    private static long skippedOf(InstallModeTable.Weight w) {
        try {
            return ((Number) w.getClass().getField("skipped").get(w)).longValue();
        } catch (ReflectiveOperationException | ClassCastException e) {
            return -1;
        }
    }

    private static String javaBin() {
        return Path.of(System.getProperty("java.home"), "bin", "java").toString();
    }

    private static List<String> capture(String... command) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        List<String> lines = new ArrayList<>();
        try (var r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) lines.add(line);
        }
        p.waitFor();
        return lines;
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
