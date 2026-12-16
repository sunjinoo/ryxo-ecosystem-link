package com.dsx.pkg;

import java.nio.file.Path;
import java.util.Map;

/**
 * Prints what each installation mode would put on the disk, measured on the package folder it is given.
 *
 * <p>This exists so the installer never carries a size in its own text. A number typed into a batch file is a number
 * that goes stale silently, and the mode table is the only place a size may come from: the tool reads the same table
 * the application ships, walks the real folder, and prints one line per mode and one per group. The installer calls it
 * and prints what it says.
 *
 * <pre>
 *   java -cp lib\ryxo.jar com.dsx.pkg.InstallModesTool "C:\path\to\package"
 * </pre>
 *
 * Output, one line each, easy to read in a batch file and easy to check in a test:
 * <pre>
 *   default complete
 *   quiet complete
 *   mode minimal Minimal files=197 bytes=129384959 human=123.4 MB
 *   group application files=197 bytes=129384959 human=123.4 MB
 *   ...
 * </pre>
 */
public final class InstallModesTool {

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args.length > 0 ? args[0] : ".");
        if (!java.nio.file.Files.isDirectory(dir)) {
            System.out.println("error not a folder: " + dir);
            System.exit(2);
        }
        InstallModeTable table = InstallModeTable.bundled();
        System.out.println("default " + table.defaultMode());
        System.out.println("quiet " + table.quietMode());
        for (InstallModeTable.Mode m : table.modes()) {
            InstallModeTable.Weight w = table.measure(dir, m.id);
            System.out.println("mode " + m.id + " " + m.label + " files=" + w.files + " bytes=" + w.bytes
                    + " human=" + w.human());
            for (Map.Entry<String, Long> e : w.bytesByGroup.entrySet()) {
                System.out.println("group " + e.getKey() + " bytes=" + e.getValue()
                        + " human=" + human(e.getValue()));
            }
            // An entry the walk could not stat makes the total a little under the truth. That is said on stderr and
            // never on stdout: the installer reads fields six and seven of the mode line, and the line does not move.
            if (w.skipped > 0) {
                System.err.println("warn " + w.skipped + " entries in the " + m.id
                        + " mode could not be measured and are counted at the size the walk reported");
            }
        }
    }

    private static String human(long bytes) {
        double mb = bytes / (1024.0 * 1024.0);
        if (mb < 1024) return String.format(java.util.Locale.ROOT, "%.1f MB", mb);
        return String.format(java.util.Locale.ROOT, "%.2f GB", mb / 1024.0);
    }

    private InstallModesTool() { }
}
