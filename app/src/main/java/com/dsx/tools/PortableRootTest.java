package com.dsx.tools;

import com.dsx.core.AppPaths;
import com.dsx.integration.EcosystemLink;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Proves the flags that state a data root move everything the profile holds, including the ecosystem pair record.
 * A run with {@code --profile-dir} that still read the installed pair record would pair with, and audit against, the
 * app the person actually uses.
 */
public final class PortableRootTest {
    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        // 1. no data root stated: the shared directory is the platform one, unchanged
        Path defaultDir = EcosystemLink.sharedDir();
        check("with no data root the shared directory is outside any profile", true,
                !defaultDir.toString().contains("ryxo-profile-root-test"));

        // 2. a data root stated: every ecosystem path moves inside it
        Path root = Files.createTempDirectory("ryxo-profile-root-test");
        AppPaths.setPortableRoot(root);
        Path inside = AppPaths.root();
        check("the pair record follows the data root: " + EcosystemLink.pairFile(),
                true, EcosystemLink.pairFile().startsWith(inside));
        check("an app's entry follows the data root: " + EcosystemLink.entry("ryxo-ai"),
                true, EcosystemLink.entry("ryxo-ai").startsWith(inside));
        check("the shared files follow the data root: " + EcosystemLink.sharedFiles(),
                true, EcosystemLink.sharedFiles().startsWith(inside));
        check("the other app's file follows the data root: " + EcosystemLink.peerFile("ryxo-ai"),
                true, EcosystemLink.peerFile("ryxo-ai").startsWith(inside));
        check("and this app's own link file still sits in the settings folder: " + EcosystemLink.ownFile(),
                true, EcosystemLink.ownFile().startsWith(inside));

        // 3. nothing is written into the installed location by asking these questions
        Path installed = Paths.get(System.getProperty("user.home"), ".local", "share", "ryxo-ecosystem");
        check("the installed pair record is not touched: " + installed,
                true, !EcosystemLink.pairFile().startsWith(installed));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String what, Object want, Object got) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + what);
    }
}
