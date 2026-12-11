package com.dsx.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Installing one edition over another replaces the tree; it does not merge into it.
 *
 * <p>The runner measured this on a real machine - Lite over Max, Infinity over Lite - and found no leftovers. That
 * makes the behaviour true today and unowned: it is safe because the promote step happens to move the old folder aside,
 * and the next person to touch that step could turn it into a copy-over without noticing. This pins it.
 *
 * <p>What is proved here is the rule the installer's promote step implements, run on real files: the previous
 * installation is moved aside, the staged copy is moved into place, the previous one is deleted. A merge - copying the
 * new files over the old ones - leaves the old edition's extra files behind, and the same measurement shows that,
 * because a check that cannot fail proves nothing.
 *
 * <p>Settings are the other half. They live outside the installation folder, in the per-user settings folder, so a
 * replaced tree does not touch them. The case here writes a distinctive setting, replaces the tree, and reads it back.
 */
public final class InstallOverTest {

    private static int checks;
    private static int failures;
    private static final List<String> lines = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("install-over");
        Path install = root.resolve("Ryxo");
        Path settings = root.resolve("appdata").resolve("Ryxo");
        Files.createDirectories(settings);
        Path settingsFile = settings.resolve("settings.json");
        Files.writeString(settingsFile, "{\"ui.theme\": \"midnight-terminal\", \"limits.downloads\": 6}");

        // Two real trees: a big edition and a small one, the way Max and Lite differ.
        Path big = tree(root.resolve("big"), 60);
        Path small = tree(root.resolve("small"), 13);
        // The small tree is moved into place, so its file list is taken now: comparing the installed folder against a
        // folder that no longer exists is how the first version of this test fell over.
        List<String> smallFiles = relativeFiles(small);

        // 1. the rule the installer uses: move the previous installation aside, move the new one in, delete the old one
        promote(big, install);
        int first = count(install);
        promote(small, install);
        int after = count(install);
        int leftovers = leftovers(install, smallFiles);
        check("the first install puts its whole tree in place (" + first + " files)", first == 60);
        check("installing a smaller edition leaves only the new tree (" + after + " files)", after == 13);
        check("no file from the larger edition survives (" + leftovers + " leftovers)", leftovers == 0);
        check("the settings file is untouched by installing over",
                Files.readString(settingsFile).contains("midnight-terminal")
                        && Files.readString(settingsFile).contains("limits.downloads"));

        // 2. the same measurement against the defect: a merge instead of a replace
        Path merged = root.resolve("merged");
        // A fresh large tree: the first one was moved into place by promote and no longer exists at its own path.
        Path bigAgain = tree(root.resolve("big-again"), 60);
        Path smallAgain = tree(root.resolve("small-again"), 13);
        copyTree(bigAgain, merged);
        copyTreeOver(smallAgain, merged);
        int mergedLeftovers = leftovers(merged, smallFiles);
        check("a merge would leave the larger edition's files behind (" + mergedLeftovers + " leftovers), so the "
                + "leftover check above can fail", mergedLeftovers > 0);

        // 3. and the reason settings survive: they are not in the folder that gets replaced
        check("the settings file lives outside the installation folder",
                !settingsFile.startsWith(install) && Files.isRegularFile(settingsFile));

        // 4. the installer's own promote step, read rather than assumed
        String setup = Files.readString(Path.of("packaging/windows/Setup.cmd"));
        int promote = setup.indexOf("\n:promote");
        int stop = setup.indexOf("\n:stop_running");
        String block = setup.substring(promote, stop);
        check("the installer moves the previous installation aside before placing the new one",
                block.contains("move \"%~2\" \"%~2.old\""));
        // The delete has to come after the new tree is in place. The first version of this check passed while the
        // final delete was gone, because the tidy-up inside the move-aside block carries the same line.
        int placed = block.indexOf("move \"%~1\" \"%~2\"");
        String afterPlacing = placed < 0 ? "" : block.substring(placed);
        check("the installer deletes the previous installation once the new one is in place",
                placed >= 0 && afterPlacing.contains("rd /s /q \"%~2.old\""));
        check("the installer puts the staged copy in place by moving it, not by copying over the old files",
                block.contains("move \"%~1\" \"%~2\"") && !block.contains("xcopy"));
        check("the promote step is the one the install runs", setup.contains("call :promote \"%STAGE_DIR%\" \"%INSTALL_DIR%\""));
        check("the installation folder is not the settings folder",
                setup.contains("set \"INSTALL_DIR=%LOCALAPPDATA%\\%APPNAME%\"")
                        && setup.contains("%APPDATA%\\%APPNAME%"));

        for (String l : lines) System.out.println(l);
        System.out.println();
        System.out.println("InstallOverTest: " + checks + " checks, " + failures + " failed");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** A tree with a realistic shape: a program group and one folder per optional part. */
    private static Path tree(Path dir, int files) throws Exception {
        Files.createDirectories(dir.resolve("lib"));
        Files.createDirectories(dir.resolve("assets/renders"));
        Files.createDirectories(dir.resolve("assets/skins"));
        for (int i = 0; i < files; i++) {
            Path where = i < 3 ? dir.resolve("lib") : (i % 3 == 0 ? dir.resolve("assets/renders") : dir.resolve("assets/skins"));
            Files.writeString(where.resolve("f" + i + ".bin"), "x" + i);
        }
        return dir;
    }

    /** The installer's promote: the previous installation is kept until the new one is in place, then removed. */
    private static void promote(Path staged, Path install) throws Exception {
        if (Files.isDirectory(install)) {
            Path old = install.resolveSibling(install.getFileName() + ".old");
            deleteTree(old);
            Files.move(install, old);
            Files.move(staged, install);
            deleteTree(old);
        } else {
            Files.move(staged, install);
        }
    }

    /** The defect this pins against: copy the new files over the old ones and call it an install. */
    private static void copyTreeOver(Path from, Path to) throws Exception {
        try (Stream<Path> walk = Files.walk(from)) {
            for (Path p : walk.toList()) {
                Path target = to.resolve(from.relativize(p).toString());
                if (Files.isDirectory(p)) Files.createDirectories(target);
                else Files.copy(p, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void copyTree(Path from, Path to) throws Exception {
        Files.createDirectories(to);
        copyTreeOver(from, to);
    }

    private static int count(Path dir) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            return (int) walk.filter(Files::isRegularFile).count();
        }
    }

    /** The relative path of every file in a tree. */
    private static List<String> relativeFiles(Path dir) throws Exception {
        List<String> out = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.filter(Files::isRegularFile).forEach(p -> out.add(dir.relativize(p).toString()));
        }
        return out;
    }

    /** Files in the installed tree that the edition just installed does not carry. */
    private static int leftovers(Path install, List<String> theirs) throws Exception {
        int n = 0;
        try (Stream<Path> walk = Files.walk(install)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                if (!theirs.contains(install.relativize(p).toString())) n++;
            }
        }
        return n;
    }

    private static void deleteTree(Path dir) throws Exception {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }

    private static void check(String what, boolean ok) {
        checks++;
        lines.add((ok ? "PASS " : "FAIL ") + what);
        if (!ok) failures++;
    }
}
