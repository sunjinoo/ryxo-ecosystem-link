package com.dsx.tools;

import com.dsx.core.BundleAssets;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** The assets folder beside the app wins over the copy inside the jar, and nothing climbs out of it. */
public final class BundleAssetsTest {
    private static int failed;

    public static void main(String[] a) throws Exception {
        Path dir = Files.createTempDirectory("bundle-assets");
        Files.createDirectories(dir.resolve("renders"));
        Files.writeString(dir.resolve("renders/theme-1.txt"), "bundled", StandardCharsets.UTF_8);
        System.setProperty("dsx.bundleAssets", dir.toString());

        check("the folder is found", BundleAssets.root() != null);
        check("a bundled file is found", BundleAssets.file("renders/theme-1.txt") != null);
        check("its bytes are the bundled ones",
                "bundled".equals(new String(BundleAssets.open("renders/theme-1.txt").readAllBytes(), StandardCharsets.UTF_8)));
        check("listing returns the bundled file", BundleAssets.files("renders").size() == 1);
        check("the subfolder listing finds the folder",
                BundleAssets.folders(".").size() == 1
                        && BundleAssets.folders(".").get(0).getFileName().toString().equals("renders"));
        check("a file that is not bundled is not invented", BundleAssets.file("renders/theme-2.txt") == null);
        check("a path climbing out is refused", BundleAssets.file("../secret.txt") == null);
        check("a jar resource still opens when the bundle lacks it",
                BundleAssets.open("app.css") != null);

        // "No folder" has to mean a folder that is not there. Clearing the property made this ask the code source
        // folder instead, and a checkout has assets/ beside build/, so root() found one and the case failed on a
        // correct fallback. The override names a path that does not exist, which is the state a package with a
        // missing asset set is actually in.
        System.setProperty("dsx.bundleAssets", dir.resolve("not-there").toString());
        check("with no folder the app falls back to the jar",
                BundleAssets.root() == null && BundleAssets.open("app.css") != null);
        System.clearProperty("dsx.bundleAssets");

        if (failed > 0) {
            System.out.println(failed + " FAILED");
            System.exit(1);
        }
        System.out.println("ALL PASS");
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failed++;
    }
}
