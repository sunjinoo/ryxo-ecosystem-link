package com.dsx.tools;

import com.dsx.core.AppPaths;
import com.dsx.modforge.ModPackage;
import com.dsx.modforge.ModProject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Headless proof of the mod forge: validation, build, read back, and rejection of bad packages. */
public final class ModForgeTest {

    public static void main(String[] args) throws Exception {
        Path home = Files.createTempDirectory("ryxo-mod-test");
        System.setProperty("dsx.home", home.toString());
        Files.createDirectories(AppPaths.root());
        int failures = 0;

        ModProject p = new ModProject();
        p.id = "sample.accent";
        p.name = "Sample accent";
        p.version = "1.0.0";
        p.author = "Test";
        p.description = "Changes the accent of an installed theme.";
        p.themeNumber = 1;
        p.accent = "#3b82f6";
        p.widgets.add("CLOCK");
        p.widgets.add("CPU");

        failures += check("a clean project validates", ModPackage.validate(p).isEmpty());

        ModProject bad = new ModProject();
        bad.id = "Bad Id!";
        bad.name = "";
        bad.version = "1";
        bad.author = "";
        bad.themeNumber = 9999;
        bad.skinId = "no-such-skin";
        bad.widgets.add("NOPE");
        bad.accent = "blue";
        List<String> problems = ModPackage.validate(bad);
        failures += check("a broken project reports every problem", problems.size() >= 7);
        failures += check("it names the missing theme", problems.stream().anyMatch(s -> s.contains("9999")));
        failures += check("it names the missing skin", problems.stream().anyMatch(s -> s.contains("no-such-skin")));
        failures += check("it names the unknown widget", problems.stream().anyMatch(s -> s.contains("NOPE")));

        boolean refused = false;
        try { ModPackage.build(bad); } catch (Exception e) { refused = true; }
        failures += check("a broken project cannot be built", refused);

        Path built = ModPackage.build(p);
        failures += check("the package is written", Files.isRegularFile(built));
        failures += check("the package is named after the id and version", built.getFileName().toString().equals("sample.accent-1.0.0.ryxomod"));

        ModProject back = ModPackage.read(built);
        failures += check("it reads back with the same id", "sample.accent".equals(back.id));
        failures += check("it keeps the theme number", back.themeNumber == 1);
        failures += check("it keeps both widgets", back.widgets.equals(List.of("CLOCK", "CPU")));
        failures += check("a built package passes the check", ModPackage.check(built).isEmpty());
        failures += check("the mods folder lists it", ModPackage.installed().size() == 1);

        Path foreign = Files.createTempFile("foreign", ".ryxomod");
        Files.writeString(foreign, "not a zip");
        failures += check("a file that is not a package is refused", !ModPackage.check(foreign).isEmpty());

        // a package naming a theme this build does not have must be refused when read back
        Path tampered = Files.createTempFile("tampered", ".ryxomod");
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(tampered))) {
            zip.putNextEntry(new java.util.zip.ZipEntry("mod.json"));
            zip.write("{\"format\":\"ryxo-mod\",\"id\":\"tamper.test\",\"name\":\"Tamper\",\"version\":\"1.0.0\",\"author\":\"x\",\"theme\":4242}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        failures += check("a package naming an unknown theme is refused",
                ModPackage.check(tampered).stream().anyMatch(s -> s.contains("4242")));

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
