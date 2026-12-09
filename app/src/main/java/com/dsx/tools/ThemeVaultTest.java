package com.dsx.tools;

import com.dsx.core.ThemeVault;
import com.dsx.theme.Theme;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Proves the theme store round-trips, and that what lands on disk is neither readable nor named after the theme. */
public final class ThemeVaultTest {

    private static int checks = 0, failures = 0;

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL " + what);
        } else {
            System.out.println("ok   " + what);
        }
    }

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("ryxo-vault-");
        System.setProperty("dsx.home", home.toString());

        Theme t = new Theme();
        t.id = "studio-proof-theme";
        t.name = "Studio Proof Theme";
        t.accent = "#ff0055";
        t.cardStyle = "neon";
        t.pad = 21;

        Path written = ThemeVault.save(t);
        check("save wrote a file", Files.isRegularFile(written));
        check("file name is not the theme id", !written.getFileName().toString().contains("studio-proof"));
        check("file name is not the theme name", !written.getFileName().toString().toLowerCase().contains("studio"));
        check("file name ends .t", written.getFileName().toString().endsWith(".t"));

        String raw = new String(Files.readAllBytes(written), StandardCharsets.ISO_8859_1);
        check("stored bytes do not contain the id", !raw.contains("studio-proof-theme"));
        check("stored bytes do not contain the name", !raw.contains("Studio Proof"));
        check("stored bytes do not contain the accent colour", !raw.contains("ff0055"));
        check("stored bytes are not JSON", !raw.trim().startsWith("{"));

        Theme back = ThemeVault.load(t.id);
        check("load returned the theme", back != null);
        check("accent survived", back != null && "#ff0055".equals(back.accent));
        check("card style survived", back != null && "neon".equals(back.cardStyle));
        check("padding survived", back != null && Math.abs(back.pad - 21) < 0.001);

        List<Theme> all = ThemeVault.all();
        check("list finds exactly one", all.size() == 1);
        check("list carries the id", all.size() == 1 && t.id.equals(all.get(0).id));

        Theme second = new Theme();
        second.id = "another-one";
        second.name = "Another";
        ThemeVault.save(second);
        check("second save lands beside the first", ThemeVault.all().size() == 2);
        check("exists() sees it", ThemeVault.exists("another-one"));

        check("delete removes it", ThemeVault.delete("another-one"));
        check("delete is reported once", !ThemeVault.delete("another-one"));
        check("one left after delete", ThemeVault.all().size() == 1);
        check("unknown id loads as null", ThemeVault.load("never-saved") == null);

        // Part 6.5: a composed theme must keep its provenance through the encrypted store, not arrive flat.
        Theme composed = new Theme();
        composed.id = "composed-one";
        composed.name = "Composed";
        composed.scope = "composite";
        composed.baseId = "stealth-black";
        composed.target = "colours@aurora, type@ember";
        ThemeVault.save(composed);
        Theme loadedComposed = ThemeVault.load("composed-one");
        check("composed scope survives", loadedComposed != null && "composite".equals(loadedComposed.scope));
        check("composed base survives", loadedComposed != null && "stealth-black".equals(loadedComposed.baseId));
        check("composed parts survive", loadedComposed != null && "colours@aurora, type@ember".equals(loadedComposed.target));

        Path exported = home.resolve("exported.json");
        ThemeVault.export(back, exported);
        String exportedText = Files.readString(exported);
        check("explicit export is plain JSON", exportedText.trim().startsWith("{"));

        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
