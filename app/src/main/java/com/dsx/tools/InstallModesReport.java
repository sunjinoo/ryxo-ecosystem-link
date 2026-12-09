package com.dsx.tools;

import com.dsx.pkg.InstallModes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Writes the measured installation-mode sizes next to the package manifests.
 *
 * <p>Run from the build: the sizes come from the built jar, so no page has to carry a number a person typed.
 * usage: InstallModesReport &lt;package.jar&gt; &lt;out.json&gt;
 */
public final class InstallModesReport {

    public static void main(String[] args) throws Exception {
        Path archive = Path.of(args.length > 0 ? args[0] : "build/ryxo.jar");
        Path out = Path.of(args.length > 1 ? args[1] : "dist/packages/install-modes.json");
        if (!Files.isRegularFile(archive)) {
            System.out.println("no package at " + archive + ": nothing written");
            return;
        }
        List<InstallModes.Group> groups = InstallModes.measure(archive);
        InstallModes.writeJson(groups, out);
        for (String line : InstallModes.report(groups)) System.out.println(line);
        System.out.println("written: " + out);
    }
}
