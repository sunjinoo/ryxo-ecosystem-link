package com.dsx.tools;

import com.dsx.theme.Theme;
import com.dsx.theme.Themes;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Build-time helper: writes one of the shipped theme definitions to a JSON file, so packaging starts from the
 *  application's own data rather than from a hand-written copy. */
public final class ExportTheme {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("usage: ExportTheme <theme-id> <out.json>");
            System.exit(2);
        }
        Theme found = null;
        for (Theme t : Themes.all()) if (t.id.equals(args[0])) found = t;
        if (found == null) {
            System.out.println("no theme with id " + args[0] + "; available:");
            for (Theme t : Themes.all()) System.out.println("  " + t.id + "  " + t.name);
            System.exit(1);
        }
        Files.write(Paths.get(args[1]), Themes.exportJson(found).getBytes(StandardCharsets.UTF_8));
        System.out.println("wrote " + args[1] + " for theme " + found.id + " (" + found.name + ")");
    }

    private ExportTheme() { }
}
