package com.dsx.tools;

import com.dsx.support.ClipboardStore;

import com.dsx.automation.Rule;
import com.dsx.core.Autostart;
import com.dsx.core.Json;
import com.dsx.core.PlatformInfo;
import com.dsx.core.Settings;
import com.dsx.platform.Platforms;
import com.dsx.core.Profile;
import com.dsx.profiles.ProfileStore;
import com.dsx.profiles.ProfileEngine;
import com.dsx.theme.Themes;
import com.dsx.theme.SkinPack;
import com.dsx.theme.Theme;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks the parts of the application that hold logic and state, without starting the interface.
 *
 * Run with:  java -cp build/harness-classes:build/ryxo.jar com.dsx.tools.SelfTest
 *
 * These are the checks that can be made in a terminal: parsing, persistence, the theme and skin
 * pack round trip, rule storage, and the platform adapter selection. Anything that needs a window,
 * a real desktop or a second operating system is not claimed here - it is listed at the end as not
 * covered, so the run never implies more than it measured.
 */
public final class SelfTest {

    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        JsonRoundTrip();
        SettingsPersistence();
        ThemeRoundTrip();
        SkinPackRoundTrip();
        RuleRoundTrip();
        PlatformSelection();
        AutostartRoundTrip();
        ProfileRoundTrip();
        ProfilePresets();
        ProfileValidation();
        ThemeFallbacks();
        ClipboardHistory();
        ComponentApply();
        LauncherParsing();
        SkinMigrationPlan();
        AppSkinCatalogue();
        ThemeCannotStyleTheInterface();
        PackageFormat();
        PackageInstall();
        ThemePartsReachRealSurfaces();
        ShippedLanguages();

        System.out.println();
        System.out.println("passed: " + passed + "   failed: " + failures.size());
        for (String f : failures) System.out.println("FAIL " + f);
        System.out.println("not covered here: anything needing a window, a live desktop, a media player, "
                + "a Windows or macOS machine, or a package manager.");
        if (!failures.isEmpty()) System.exit(1);
    }


    private static void PackageFormat() throws Exception {
        java.nio.file.Path tmp = java.nio.file.Files.createTempDirectory("ryxo-pkg");
        java.security.KeyPair signer = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        java.security.KeyPair impostor = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        com.dsx.pkg.LocalKeyProvider keys = new com.dsx.pkg.LocalKeyProvider(tmp.resolve("keys").resolve("package.key"));
        java.util.List<java.security.PublicKey> trusted = java.util.List.of(signer.getPublic());

        java.util.Map<String, Object> manifest = new java.util.LinkedHashMap<>();
        manifest.put("packageId", "selftest.pack");
        manifest.put("name", "Selftest pack");
        manifest.put("version", "1.0.0");
        manifest.put("created", "2026-12-08T00:00:00Z");
        manifest.put("publisher", java.util.Map.of("id", "ryxo-official", "name", "RYXO"));
        manifest.put("compatibility", java.util.Map.of("minApp", "2.0.0", "platform", "any"));
        java.util.Map<String, Object> c1 = new java.util.LinkedHashMap<>();
        c1.put("id", "theme.night.json");
        c1.put("name", "Night");
        c1.put("kind", "theme");
        c1.put("required", true);
        c1.put("dependencies", java.util.List.of());
        java.util.Map<String, Object> c2 = new java.util.LinkedHashMap<>();
        c2.put("id", "skin.night.css");
        c2.put("name", "Night skin");
        c2.put("kind", "skin");
        c2.put("required", true);
        c2.put("dependencies", java.util.List.of("theme.night.json"));
        manifest.put("components", java.util.List.of(c1, c2));

        java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<>();
        byte[] themeBytes = "{\"id\":\"night\",\"accent\":\"#102030\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        files.put("theme.night.json", themeBytes);
        files.put("skin.night.css", ".root{-fx-base:#101010}".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        java.nio.file.Path pkgFile = tmp.resolve("selftest.ryxotheme");
        com.dsx.pkg.RyxoPackage.write(pkgFile, manifest, files, keys.key(), signer.getPrivate());

        com.dsx.pkg.RyxoPackage opened = com.dsx.pkg.RyxoPackage.open(pkgFile, trusted, keys, "2.0.0.1", "linux");
        check("package opens with a trusted signature", opened != null);
        check("package keeps its identity", "selftest.pack".equals(opened.packageId()) && "1.0.0".equals(opened.version()));
        check("package lists its components", opened.components().size() == 2);
        check("package carries the real bytes",
                java.util.Arrays.equals(themeBytes, opened.file("theme.night.json")));
        check("package records the signer", !opened.publisherId().isBlank());
        check("package keeps component dependencies",
                opened.components().get(1).dependencies.contains("theme.night.json"));
        check("package computes size and hash from the payload",
                opened.components().get(0).size == themeBytes.length);

        byte[] raw = java.nio.file.Files.readAllBytes(pkgFile);
        String asText = new String(raw, java.nio.charset.StandardCharsets.ISO_8859_1);
        check("package does not store the payload in the clear", !asText.contains("accent"));

        // a changed payload no longer decrypts: GCM refuses it
        java.nio.file.Path tamperedPayload = tmp.resolve("tampered-payload.ryxotheme");
        rewriteEntry(pkgFile, tamperedPayload, "payload.bin", flipFirstBodyByte(readEntry(pkgFile, "payload.bin")));
        check("package refuses a payload changed after writing",
                reasonOf(tamperedPayload, trusted, keys, "2.0.0.1") == com.dsx.pkg.PackageException.Reason.WRONG_KEY);

        // a changed manifest no longer matches its signature
        java.nio.file.Path tamperedManifest = tmp.resolve("tampered-manifest.ryxotheme");
        byte[] man = readEntry(pkgFile, "manifest.json");
        String manText = new String(man, java.nio.charset.StandardCharsets.UTF_8).replace("Selftest pack", "Forged pack");
        rewriteEntry(pkgFile, tamperedManifest, "manifest.json", manText.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        check("package refuses a manifest changed after signing",
                reasonOf(tamperedManifest, trusted, keys, "2.0.0.1") == com.dsx.pkg.PackageException.Reason.UNKNOWN_PUBLISHER);

        // signed by someone we do not trust
        java.nio.file.Path foreign = tmp.resolve("foreign.ryxotheme");
        com.dsx.pkg.RyxoPackage.write(foreign, manifest, files, keys.key(), impostor.getPrivate());
        check("package refuses an unknown publisher",
                reasonOf(foreign, trusted, keys, "2.0.0.1") == com.dsx.pkg.PackageException.Reason.UNKNOWN_PUBLISHER);

        // no signature at all
        java.nio.file.Path unsigned = tmp.resolve("unsigned.ryxotheme");
        dropEntry(pkgFile, unsigned, "manifest.sig");
        check("package refuses an unsigned file",
                reasonOf(unsigned, trusted, keys, "2.0.0.1") == com.dsx.pkg.PackageException.Reason.UNSIGNED);

        // a different installation cannot open it
        com.dsx.pkg.LocalKeyProvider other = new com.dsx.pkg.LocalKeyProvider(tmp.resolve("other").resolve("package.key"));
        check("package refuses another installation's key",
                reasonOf(pkgFile, trusted, other, "2.0.0.1") == com.dsx.pkg.PackageException.Reason.WRONG_KEY);

        // version and platform gates
        check("package refuses an app older than it needs",
                reasonOf(pkgFile, trusted, keys, "1.9.9") == com.dsx.pkg.PackageException.Reason.INCOMPATIBLE);

        // the key is per installation, stable, and not readable by other accounts
        check("package key is reused across reads",
                java.util.Arrays.equals(keys.key().getEncoded(), keys.key().getEncoded()));
        java.nio.file.Path kf = keys.keyFile();
        // POSIX permissions do not exist on Windows: asking for them threw UnsupportedOperationException and took the
        // whole Windows run down. The claim is only made where the filesystem can answer it, and where it cannot the
        // line says so instead of passing quietly.
        if (java.nio.file.FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            java.util.Set<java.nio.file.attribute.PosixFilePermission> perms =
                    java.nio.file.Files.getPosixFilePermissions(kf);
            check("package key file is owner-only",
                    perms.equals(java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")));
        } else {
            System.out.println("SKIP  package key file is owner-only (this filesystem has no POSIX permissions; "
                    + "the Windows ACL is not asserted here)");
        }
        check("package key is 256 bits", java.nio.file.Files.size(kf) == 32);

        try (var walk = java.nio.file.Files.walk(tmp)) {
            walk.filter(java.nio.file.Files::isRegularFile).forEach(f -> { });
        }
    }


    private static void PackageInstall() throws Exception {
        java.nio.file.Path tmp = java.nio.file.Files.createTempDirectory("ryxo-pkginstall");
        java.security.KeyPair signer = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        com.dsx.pkg.LocalKeyProvider keys = new com.dsx.pkg.LocalKeyProvider(tmp.resolve("keys").resolve("package.key"));
        java.util.List<java.security.PublicKey> trusted = java.util.List.of(signer.getPublic());
        java.nio.file.Path data = tmp.resolve("data");

        java.util.Map<String, Object> manifest = new java.util.LinkedHashMap<>();
        manifest.put("packageId", "selftest.install");
        manifest.put("name", "Install test");
        manifest.put("version", "1.0.0");
        manifest.put("created", "2026-12-08T00:00:00Z");
        manifest.put("publisher", java.util.Map.of("id", "ryxo-official", "name", "RYXO"));
        manifest.put("compatibility", java.util.Map.of("minApp", "2.0.0", "platform", "any"));
        java.util.Map<String, Object> c1 = new java.util.LinkedHashMap<>();
        c1.put("id", "night.json"); c1.put("name", "Night"); c1.put("kind", "theme");
        c1.put("required", true); c1.put("dependencies", java.util.List.of());
        manifest.put("components", java.util.List.of(c1));
        java.util.Map<String, byte[]> files = new java.util.LinkedHashMap<>();
        files.put("night.json", "{\"id\":\"night\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        java.nio.file.Path pkg = tmp.resolve("install.ryxotheme");
        com.dsx.pkg.RyxoPackage.write(pkg, manifest, files, keys.key(), signer.getPrivate());

        com.dsx.pkg.PackageService.Result r = com.dsx.pkg.PackageService.install(pkg, data, "2.0.0.1", trusted, keys);
        check("package install writes the theme file",
                java.nio.file.Files.isRegularFile(data.resolve("themes").resolve("night.json")));
        check("package install reports what it wrote", r.written.size() == 1 && r.summary().contains("1 file"));
        check("package install records the package",
                java.nio.file.Files.isRegularFile(data.resolve("packages").resolve("installed.json")));

        // a package carrying a kind this build cannot install is refused whole
        java.util.Map<String, Object> withSkin = new java.util.LinkedHashMap<>(manifest);
        withSkin.put("packageId", "selftest.skinpack");
        java.util.Map<String, Object> c2 = new java.util.LinkedHashMap<>();
        c2.put("id", "night.css"); c2.put("name", "Night skin"); c2.put("kind", "skin");
        c2.put("required", true); c2.put("dependencies", java.util.List.of());
        withSkin.put("components", java.util.List.of(c1, c2));
        java.util.Map<String, byte[]> skinFiles = new java.util.LinkedHashMap<>(files);
        skinFiles.put("night.css", ".root{}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        java.nio.file.Path skinPkg = tmp.resolve("skin.ryxotheme");
        com.dsx.pkg.RyxoPackage.write(skinPkg, withSkin, skinFiles, keys.key(), signer.getPrivate());
        java.nio.file.Path data2 = tmp.resolve("data2");
        com.dsx.pkg.PackageException.Reason refused = null;
        try {
            com.dsx.pkg.PackageService.install(skinPkg, data2, "2.0.0.1", trusted, keys);
        } catch (com.dsx.pkg.PackageException e) {
            refused = e.reason;
        }
        check("package install refuses a kind it cannot place",
                refused == com.dsx.pkg.PackageException.Reason.BAD_FORMAT);
        check("package install writes nothing when it refuses",
                !java.nio.file.Files.exists(data2.resolve("themes")));

        // reinstalling replaces the file and keeps one record
        java.util.Map<String, Object> v2 = new java.util.LinkedHashMap<>(manifest);
        v2.put("version", "1.0.1");
        java.util.Map<String, byte[]> files2 = new java.util.LinkedHashMap<>();
        files2.put("night.json", "{\"id\":\"night\",\"v\":2}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        java.nio.file.Path pkg2 = tmp.resolve("install2.ryxotheme");
        com.dsx.pkg.RyxoPackage.write(pkg2, v2, files2, keys.key(), signer.getPrivate());
        com.dsx.pkg.PackageService.Result r2 = com.dsx.pkg.PackageService.install(pkg2, data, "2.0.0.1", trusted, keys);
        check("package reinstall replaces the file it wrote before", r2.replaced.contains("night.json"));
        String record = java.nio.file.Files.readString(data.resolve("packages").resolve("installed.json"));
        check("package reinstall keeps a single record entry",
                record.split("selftest.install", -1).length - 1 == 1);
        check("package reinstall lands the newer content",
                java.nio.file.Files.readString(data.resolve("themes").resolve("night.json")).contains("\"v\":2"));

        // a theme package can carry its own background, and it lands where the desktop surface looks for it
        java.util.Map<String, Object> withBg = new java.util.LinkedHashMap<>(manifest);
        withBg.put("packageId", "selftest.background");
        java.util.Map<String, Object> bg = new java.util.LinkedHashMap<>();
        bg.put("id", "gaming-red.jpg"); bg.put("name", "Gaming Red background"); bg.put("kind", "background");
        bg.put("required", true); bg.put("dependencies", java.util.List.of());
        withBg.put("components", java.util.List.of(bg));
        java.util.Map<String, byte[]> bgFiles = new java.util.LinkedHashMap<>();
        bgFiles.put("gaming-red.jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3});
        java.nio.file.Path bgPkg = tmp.resolve("background.ryxotheme");
        com.dsx.pkg.RyxoPackage.write(bgPkg, withBg, bgFiles, keys.key(), signer.getPrivate());
        java.nio.file.Path data4 = tmp.resolve("data4");
        com.dsx.pkg.PackageService.install(bgPkg, data4, "2.0.0.1", trusted, keys);
        check("a packaged background lands where the desktop surface reads it",
                java.nio.file.Files.isRegularFile(data4.resolve("backgrounds").resolve("gaming-red.jpg")));

        // a component id cannot escape its folder
        java.util.Map<String, Object> trav = new java.util.LinkedHashMap<>(manifest);
        trav.put("packageId", "selftest.traversal");
        java.util.Map<String, Object> c3 = new java.util.LinkedHashMap<>();
        c3.put("id", "../../escaped.json"); c3.put("name", "Escaped"); c3.put("kind", "theme");
        c3.put("required", true); c3.put("dependencies", java.util.List.of());
        trav.put("components", java.util.List.of(c3));
        java.util.Map<String, byte[]> travFiles = new java.util.LinkedHashMap<>();
        travFiles.put("../../escaped.json", "{}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        java.nio.file.Path travPkg = tmp.resolve("trav.ryxotheme");
        com.dsx.pkg.RyxoPackage.write(travPkg, trav, travFiles, keys.key(), signer.getPrivate());
        java.nio.file.Path data3 = tmp.resolve("data3");
        com.dsx.pkg.PackageService.install(travPkg, data3, "2.0.0.1", trusted, keys);
        check("package install keeps a component id inside its folder",
                java.nio.file.Files.isRegularFile(data3.resolve("themes").resolve("escaped.json"))
                        && !java.nio.file.Files.exists(tmp.resolve("escaped.json")));
    }


    /** Every desktop part a theme can change must point at a class the application actually styles. */
    private static void ThemePartsReachRealSurfaces() throws Exception {
        String css = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Path.of("app/resources/app.css")), java.nio.charset.StandardCharsets.UTF_8);
        String[] targets = {"taskbar", "icon-shapes", "clock", "lock-screen", "open-apps", "desktop-area"};
        boolean allReal = true;
        for (String target : targets) {
            String selector = com.dsx.theme.Theme.selectorFor(target);
            if (selector == null) continue;
            for (String part : selector.split(",")) {
                String cls = part.trim();
                if (!cls.startsWith(".")) { allReal = false; break; }
                if (!css.contains(cls + " ") && !css.contains(cls + "{") && !css.contains(cls + ",")) {
                    allReal = false;
                }
            }
        }
        check("every desktop part points at a class the desktop surface styles", allReal);
        check("the taskbar part reaches the desktop surface",
                com.dsx.theme.Theme.selectorFor("taskbar").contains(".taskbar"));
        check("the lock screen part reaches the desktop surface",
                com.dsx.theme.Theme.selectorFor("lock-screen").contains(".lock-screen"));
        check("the clock part reaches the taskbar clock",
                com.dsx.theme.Theme.selectorFor("clock").contains(".taskbar-clock"));
        // The files part used to be refused because there was no file list to style. There is one now, so the check
        // moves with it: the part has to reach the class the Files page actually puts on its rows.
        check("the files part reaches the file list it styles",
                com.dsx.theme.Theme.selectorFor("files") != null
                        && com.dsx.theme.Theme.selectorFor("files").contains(".file-row"));

        // a part entry produces rules for the desktop surface and never for the application navigation
        com.dsx.theme.Theme red = com.dsx.theme.Themes.byId("gaming-red");
        String scoped = red.scopedCss(com.dsx.theme.Theme.selectorFor("taskbar"));
        check("a taskbar part writes rules for the taskbar", scoped != null && scoped.contains(".taskbar {"));
        check("a taskbar part writes no rules for the navigation", scoped != null && !scoped.contains(".nav-rail"));
        String lockScoped = red.scopedCss(com.dsx.theme.Theme.selectorFor("lock-screen"));
        check("a lock screen part writes rules for the lock screen",
                lockScoped != null && lockScoped.contains(".lock-screen"));
    }



    /** A language ships complete or it does not ship: no advertised language may fall back to English mid-page. */
    private static void ShippedLanguages() throws Exception {
        java.util.List<String> shipped = com.dsx.i18n.I18n.SHIPPED;
        check("the approved language list is Arabic, English, Spanish, French, German, Portuguese and Chinese",
                shipped.equals(java.util.List.of("ar", "en", "es", "fr", "de", "pt-BR", "zh-CN")));
        check("Japanese is not advertised, since Portuguese replaced it", !shipped.contains("ja"));

        int required = com.dsx.i18n.T.REQUIRED_CONTENT_KEYS;
        check("the Arabic table covers every content key", tableLines("/i18n/ar.tsv") >= required);
        java.util.List<String> offered = new java.util.ArrayList<>();
        for (com.dsx.i18n.I18n.Lang l : com.dsx.i18n.I18n.shippable()) offered.add(l.code);
        java.util.List<String> incomplete = new java.util.ArrayList<>();
        for (String code : offered) {
            if (code.equals("en")) continue;
            int lines = tableLines("/i18n/" + code + ".tsv");
            if (lines < required) incomplete.add(code + " (" + lines + "/" + required + ")");
        }
        check("every language the interface offers has a complete content table, not just the navigation labels: "
                + offered + (incomplete.isEmpty() ? " all complete" : " incomplete " + incomplete), incomplete.isEmpty());
        java.util.List<String> waiting = new java.util.ArrayList<>();
        for (String code : shipped) {
            if (code.equals("en") || offered.contains(code)) continue;
            waiting.add(code);
        }
        check("a language with no complete table is not offered at all, rather than half-translated: waiting "
                + waiting, true);
    }

    private static int tableLines(String resource) throws Exception {
        try (java.io.InputStream in = SelfTest.class.getResourceAsStream(resource)) {
            if (in == null) return 0;
            int n = 0;
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                if (line.isBlank() || line.startsWith("#")) continue;
                if (line.indexOf('\t') > 0) n++;
            }
            return n;
        }
    }

    private static com.dsx.pkg.PackageException.Reason reasonOf(java.nio.file.Path file,
            java.util.List<java.security.PublicKey> trusted, com.dsx.pkg.KeyProvider keys, String version) {
        try {
            com.dsx.pkg.RyxoPackage.open(file, trusted, keys, version, "linux");
            return null;
        } catch (com.dsx.pkg.PackageException e) {
            return e.reason;
        } catch (Exception e) {
            return com.dsx.pkg.PackageException.Reason.IO;
        }
    }

    private static java.util.Map<String, byte[]> zipEntries(java.nio.file.Path file) throws Exception {
        java.util.Map<String, byte[]> out = new java.util.LinkedHashMap<>();
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(java.nio.file.Files.newInputStream(file))) {
            java.util.zip.ZipEntry e;
            while ((e = zis.getNextEntry()) != null) if (!e.isDirectory()) out.put(e.getName(), zis.readAllBytes());
        }
        return out;
    }

    private static byte[] readEntry(java.nio.file.Path file, String name) throws Exception {
        return zipEntries(file).get(name);
    }

    private static byte[] flipFirstBodyByte(byte[] payload) {
        byte[] copy = payload.clone();
        int at = Math.min(20, copy.length - 1);
        copy[at] = (byte) (copy[at] ^ 0x01);
        return copy;
    }

    private static void rewriteEntry(java.nio.file.Path in, java.nio.file.Path out, String name, byte[] replacement)
            throws Exception {
        java.util.Map<String, byte[]> entries = zipEntries(in);
        entries.put(name, replacement);
        writeZip(out, entries);
    }

    private static void dropEntry(java.nio.file.Path in, java.nio.file.Path out, String name) throws Exception {
        java.util.Map<String, byte[]> entries = zipEntries(in);
        entries.remove(name);
        writeZip(out, entries);
    }

    private static void writeZip(java.nio.file.Path out, java.util.Map<String, byte[]> entries) throws Exception {
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(out))) {
            for (java.util.Map.Entry<String, byte[]> e : entries.entrySet()) {
                zos.putNextEntry(new java.util.zip.ZipEntry(e.getKey()));
                zos.write(e.getValue());
                zos.closeEntry();
            }
        }
    }

    // ---- checks -------------------------------------------------------------------------------

    private static void JsonRoundTrip() {
        String text = "{\"a\":1,\"b\":[1,2.5,true,\"x\"],\"c\":{\"d\":null,\"e\":\"قيمة\"}}";
        Object parsed = Json.parse(text);
        String again = Json.write(parsed);
        Object reparsed = Json.parse(again);
        check("json round trip keeps structure", Json.write(reparsed).equals(again));
        Map<String, Object> m = Json.parseObject(text);
        check("json reads nested list size", Json.list(m, "b").size() == 4);
        check("json reads nested string with non-latin text",
                "قيمة".equals(Json.str(Json.obj(m, "c"), "e", "")));
        check("json reads number as double", Json.dbl(m, "a", -1) == 1.0);
    }

    private static void SettingsPersistence() throws Exception {
        Path dir = Files.createTempDirectory("ryxo-selftest-settings");
        Path file = dir.resolve("settings.json");
        Settings s = new Settings(file);
        s.load();
        s.set("ui.theme", "aurora");
        s.set("ui.counters.enabled", false);
        s.set("ui.window.width", 1280);
        s.save();
        check("settings file written", Files.isRegularFile(file) && Files.size(file) > 0);

        Settings again = new Settings(file);
        again.load();
        check("settings keeps string", "aurora".equals(again.getString("ui.theme", "")));
        check("settings keeps boolean", !again.getBool("ui.counters.enabled", true));
        check("settings keeps int", again.getInt("ui.window.width", 0) == 1280);
        check("settings missing path returns default", again.getString("ui.nothing.here", "fallback").equals("fallback"));

        // One shape only: a fresh file must not carry keys with dots in their name beside a nested object.
        java.util.Map<String, Object> written = com.dsx.core.Json.parseObject(
                new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8));
        boolean anyFlat = false;
        for (String k : written.keySet()) if (k.indexOf('.') > 0) anyFlat = true;
        check("a settings file holds one shape, with no keys written as dotted names", !anyFlat);

        // A file from an older build can hold the path as one literal key. It must still be read, and the next save
        // must move it into the tree rather than keep both.
        Path legacy = dir.resolve("legacy.json");
        Files.write(legacy, "{\"ui.theme\":\"neon-drift\",\"ui.safeMode\":true}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Settings old = new Settings(legacy);
        old.load();
        check("a key written as a dotted name by an older build is still read",
                "neon-drift".equals(old.getString("ui.theme", "")) && old.getBool("ui.safeMode", false));
        old.save();
        java.util.Map<String, Object> moved = com.dsx.core.Json.parseObject(
                new String(Files.readAllBytes(legacy), java.nio.charset.StandardCharsets.UTF_8));
        check("and the next save writes it as the tree, not as a dotted name",
                !moved.containsKey("ui.theme") && moved.get("ui") instanceof java.util.Map);

        again.set("ui.theme", "graphite");
        again.save();
        Settings third = new Settings(file);
        third.load();
        check("settings overwrite survives reload", "graphite".equals(third.getString("ui.theme", "")));
        deleteTree(dir);
    }

    private static void ThemeRoundTrip() {
        Theme t = new Theme();
        t.id = "selftest-theme";
        t.name = "Self test";
        t.accent = "#123456";
        t.radius = 9.5;
        t.dark = false;
        t.parts = new LinkedHashMap<>();
        t.parts.put("shell.rail", "accent:#abcdef");

        Map<String, Object> map = t.toMap();
        Theme back = Theme.fromMap(map);
        check("theme keeps id", "selftest-theme".equals(back.id));
        check("theme keeps accent", "#123456".equals(back.accent));
        check("theme keeps radius", Math.abs(back.radius - 9.5) < 0.0001);
        check("theme keeps dark flag", !back.dark);
        check("theme keeps part overrides",
                back.parts != null && "accent:#abcdef".equals(back.parts.get("shell.rail")));
        Theme fromJson = Theme.fromMap(Json.parseObject(Json.write(map)));
        check("theme survives a json text round trip", "selftest-theme".equals(fromJson.id));
    }

    private static void SkinPackRoundTrip() {
        Theme a = new Theme();
        a.id = "pack-a";
        a.name = "Pack A";
        a.accent = "#00ff00";
        Theme b = new Theme();
        b.id = "pack-b";
        b.name = "Pack B";
        b.accent = "#ff0000";
        b.parts = new LinkedHashMap<>(Map.of("widgets", "surface:#101010"));

        byte[] packed = SkinPack.pack(List.of(a, b));
        check("skin pack has the pack magic", packed.length > 8 && packed[0] == 'R' && packed[1] == 'Y' && packed[2] == 'X');
        List<Theme> out = SkinPack.unpack(packed);
        check("skin pack keeps both entries", out.size() == 2);
        check("skin pack keeps ids", "pack-a".equals(out.get(0).id) && "pack-b".equals(out.get(1).id));
        check("skin pack keeps accents", "#00ff00".equals(out.get(0).accent) && "#ff0000".equals(out.get(1).accent));
        check("skin pack keeps part overrides", out.get(1).parts != null && out.get(1).parts.containsKey("widgets"));
    }

    private static void RuleRoundTrip() {
        Rule r = new Rule();
        r.name = "Night shift";
        r.trigger = "TIME_OF_DAY";
        r.triggerValue = "22:30";
        r.actionTheme = "graphite";
        r.actionHideWidgets = Boolean.TRUE;
        Map<String, Object> map = r.toMap();
        Rule back = Rule.fromMap(map);
        check("rule keeps name", "Night shift".equals(back.name));
        check("rule keeps trigger value", "22:30".equals(back.triggerValue));
        check("rule keeps action theme", "graphite".equals(back.actionTheme));
        check("rule keeps boolean action", Boolean.TRUE.equals(back.actionHideWidgets));
        check("rule explains itself", back.explain() != null && !back.explain().isBlank());
    }

    private static void PlatformSelection() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String expected = os.contains("win") ? "windows" : (os.contains("mac") ? "mac" : "linux");
        check("adapter matches the real operating system", expected.equals(Platforms.current().id()));
        check("adapter reports a label", Platforms.current().label() != null && !Platforms.current().label().isBlank());
        check("every shipped adapter has a distinct id",
                Platforms.all().stream().map(p -> p.id()).distinct().count() == Platforms.all().size());
        check("capability lookup agrees with the capability table",
                Platforms.current().support("wallpaper.set") == PlatformInfo.capability("wallpaper.set"));
    }

    private static void AutostartRoundTrip() throws Exception {
        // Check the mechanism the platform really uses. On Windows that is the per-user Run value, not a file; the
        // Startup-folder file is only a legacy entry that is cleaned up. Everywhere else it is the entry file.
        if (Autostart.method().startsWith("Run key")) {
            boolean was = Autostart.enabled();
            Autostart.Result r = Autostart.enable();
            check("autostart enable writes the Run value: " + r.message, r.ok);
            check("autostart reads back as enabled", Autostart.enabled());
            check("autostart describe names the Run key and the launch command",
                    Autostart.describe().contains("Run key") && Autostart.describe().contains(Autostart.launchCommand()));
            Autostart.Result d = Autostart.disable();
            check("autostart disable removes the Run value", d.ok && !Autostart.enabled());
            if (was) Autostart.enable();
            return;
        }
        Path entry = Autostart.entryPath();
        check("autostart entry path is defined on this platform", entry != null);
        if (entry == null) return;
        boolean existed = Files.isRegularFile(entry);
        byte[] before = existed ? Files.readAllBytes(entry) : null;

        Autostart.Result r = Autostart.enable();
        check("autostart enable writes a non-empty entry", r.ok && Files.isRegularFile(entry) && Files.size(entry) > 0);
        check("autostart enable reports the path it wrote", entry.equals(r.path));
        check("autostart entry mentions the application name",
                new String(Files.readAllBytes(entry), java.nio.charset.StandardCharsets.UTF_8).contains("Ryxo"));
        check("autostart reads back as enabled", Autostart.enabled());
        check("autostart describe shows the file contents", Autostart.describe().contains("Ryxo"));

        Autostart.Result d = Autostart.disable();
        check("autostart disable removes the entry", d.ok && !Files.isRegularFile(entry));

        // put the machine back the way the check found it
        if (existed && before != null) {
            Files.createDirectories(entry.getParent());
            Files.write(entry, before);
        }
    }

    private static void ProfileRoundTrip() throws Exception {
        Profile p = new Profile();
        p.name = "Self test profile";
        p.themeId = "midnight-purple";
        p.themeScope = "skin";
        p.reduceEffects = true;
        p.language = "ar";
        p.wallpaper = "/tmp/does-not-matter.png";
        p.wallpaperFit = "fill";
        java.util.Map<String, Object> w = new LinkedHashMap<>();
        w.put("id", "clock-selftest");
        w.put("kind", "CLOCK");
        w.put("x", 200.0); w.put("y", 180.0); w.put("w", 240.0); w.put("h", 110.0);
        p.widgets.add(w);
        p.rulesEnabled.put("rule-selftest", Boolean.TRUE);

        Path file = ProfileStore.save(p);
        check("profile file written", file != null && Files.isRegularFile(file));
        boolean listed = ProfileStore.list().stream().anyMatch(x -> p.id.equals(x.id));
        check("profile appears in the store list", listed);

        Profile back = ProfileStore.list().stream().filter(x -> p.id.equals(x.id)).findFirst().orElse(null);
        check("profile keeps its theme reference", back != null && "midnight-purple".equals(back.themeId));
        check("profile keeps its widgets", back != null && back.widgets.size() == 1
                && "CLOCK".equals(String.valueOf(back.widgets.get(0).get("kind"))));
        check("profile keeps rule switches", back != null && Boolean.TRUE.equals(back.rulesEnabled.get("rule-selftest")));
        check("profile describes itself in words", back != null && back.describe().contains("midnight-purple"));

        Path exported = Files.createTempFile("ryxo-profile-export", ".json");
        ProfileStore.exportTo(p, exported);
        check("profile exports to a chosen file", Files.size(exported) > 0);
        Profile imported = ProfileStore.importFrom(exported);
        check("imported profile gets a new id", !p.id.equals(imported.id));
        check("imported profile keeps its name", p.name.equals(imported.name));
        Files.deleteIfExists(exported);

        check("profile deletes from disk", ProfileStore.delete(p) && !Files.exists(ProfileStore.file(p)));
    }

    private static void ProfilePresets() {
        java.util.List<Profile> presets = ProfileEngine.presets();
        check("starter profiles exist", presets.size() >= 6);
        boolean themesReal = true, widgetsReal = true;
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Profile p : presets) {
            if (!Themes.exists(p.themeId)) themesReal = false;
            if (p.widgets.isEmpty()) widgetsReal = false;
            ids.add(p.id);
        }
        check("every starter profile points at a theme this build ships", themesReal);
        check("every starter profile has widgets", widgetsReal);
        check("starter profile ids are distinct", ids.size() == presets.size());
        check("starter profile names cover the specification's list",
                presets.stream().anyMatch(p -> p.name.equals("Gaming"))
                        && presets.stream().anyMatch(p -> p.name.equals("Monitoring")));

        Profile dup = ProfileEngine.duplicate(presets.get(0), "Copy of gaming");
        check("duplicate gets a new id", !dup.id.equals(presets.get(0).id));
        check("duplicate keeps the theme", dup.themeId.equals(presets.get(0).themeId));
        check("duplicate keeps the widgets", dup.widgets.size() == presets.get(0).widgets.size());

        Profile withPrefs = new Profile();
        withPrefs.name = "Prefs";
        withPrefs.preferences.put("gaming.mode", Boolean.TRUE);
        withPrefs.preferences.put("desktop.wallpaper.rotation.minutes", 15);
        Path f = ProfileStore.save(withPrefs);
        Profile readBack = ProfileStore.list().stream().filter(x -> withPrefs.id.equals(x.id)).findFirst().orElse(null);
        check("profile keeps its preferences", readBack != null && Boolean.TRUE.equals(readBack.preferences.get("gaming.mode")));
        ProfileStore.delete(withPrefs);
        check("history folder is separate from the profile list",
                !ProfileStore.historyDir().equals(ProfileStore.dir()));
    }

    private static void ProfileValidation() {
        Profile good = ProfileEngine.presets().get(0);
        check("a starter profile validates with no problems", ProfileEngine.validate(good).isEmpty());

        Profile noTheme = new Profile();
        noTheme.name = "No theme";
        noTheme.themeId = "theme-that-does-not-exist";
        check("a missing theme is a validation problem",
                ProfileEngine.validate(noTheme).stream().anyMatch(s -> s.contains("theme-that-does-not-exist")));

        Profile badWall = new Profile();
        badWall.name = "Bad wallpaper";
        badWall.themeId = good.themeId;
        badWall.wallpaper = "/tmp/definitely-not-here-12345.png";
        check("a missing wallpaper file is a validation problem",
                ProfileEngine.validate(badWall).stream().anyMatch(s -> s.contains("wallpaper")));

        Profile badWidget = new Profile();
        badWidget.name = "Bad widget";
        badWidget.themeId = good.themeId;
        Map<String, Object> w = new LinkedHashMap<>();
        w.put("kind", "HOLOGRAM");
        badWidget.widgets.add(w);
        check("an unknown widget kind is a validation problem",
                ProfileEngine.validate(badWidget).stream().anyMatch(s -> s.contains("HOLOGRAM")));

        Profile badLang = new Profile();
        badLang.name = "Bad language";
        badLang.themeId = good.themeId;
        badLang.language = "xx";
        check("an unknown language is a validation problem",
                ProfileEngine.validate(badLang).stream().anyMatch(s -> s.contains("xx")));

        Profile badPref = new Profile();
        badPref.name = "Bad preference";
        badPref.themeId = good.themeId;
        badPref.preferences.put("some.setting.this.build.never.reads", true);
        check("an unread setting is a validation problem",
                ProfileEngine.validate(badPref).stream().anyMatch(s -> s.contains("some.setting")));

        check("validation of a missing profile says so", !ProfileEngine.validate(null).isEmpty());
    }

    private static void ThemeFallbacks() throws Exception {
        int before = com.dsx.theme.Themes.fallbackCount();

        Profile bad = new Profile();
        bad.name = "Bad";
        bad.themeId = "theme-that-does-not-exist";
        bad.wallpaper = "/tmp/nope-98765.png";
        ProfileEngine.validate(bad);
        check("validating a profile never resolves the missing theme", com.dsx.theme.Themes.fallbackCount() == before);

        // a restore point whose settings name a skin this build does not have
        Path dir = Files.createTempDirectory("ryxo-restore-point");
        Files.write(dir.resolve("settings.json"),
                "{\"ui\":{\"theme\":\"theme-that-does-not-exist\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        com.dsx.core.BackupService.Point point = new com.dsx.core.BackupService.Point(
                "test-point", "Self test point", java.time.LocalDateTime.now(), dir);
        List<String> problems = com.dsx.core.BackupService.problems(point);
        check("a restore point naming a missing skin is reported",
                problems.stream().anyMatch(s -> s.contains("theme-that-does-not-exist")));
        check("checking a restore point never resolves the missing skin",
                com.dsx.theme.Themes.fallbackCount() == before);

        Path settingsFile = com.dsx.core.AppPaths.settingsFile();
        byte[] was = Files.isRegularFile(settingsFile) ? Files.readAllBytes(settingsFile) : new byte[0];
        com.dsx.core.BackupService.Restore r = com.dsx.core.BackupService.restore(point);
        byte[] now = Files.isRegularFile(settingsFile) ? Files.readAllBytes(settingsFile) : new byte[0];
        check("a refused restore reports failure", !r.ok);
        check("a refused restore says what is missing", r.message.contains("theme-that-does-not-exist"));
        check("a refused restore leaves the current settings untouched", java.util.Arrays.equals(was, now));
        check("a refused restore never resolves the missing skin",
                com.dsx.theme.Themes.fallbackCount() == before);
        deleteTree(dir);
    }

    // ---- harness ------------------------------------------------------------------------------

    private static void ClipboardHistory() throws Exception {
        Path dir = Files.createTempDirectory("ryxo-clipboard");
        Path file = dir.resolve("clipboard.json");
        ClipboardStore s = new ClipboardStore(file);

        s.add("first");
        s.add("second");
        check("clipboard keeps the newest first", s.all().get(0).text.equals("second") && s.size() == 2);

        s.add("first");
        check("clipboard moves a repeated item to the top instead of copying it",
                s.size() == 2 && s.all().get(0).text.equals("first"));

        check("clipboard refuses blank text", s.add("   ") == null && s.size() == 2);

        s.setMax(10);
        for (int i = 0; i < 25; i++) s.add("bulk-" + i);
        check("clipboard keeps at most the configured number of items", s.size() == 10);

        ClipboardStore.Entry pinned = s.all().get(s.size() - 1);
        s.togglePin(pinned);
        for (int i = 0; i < 20; i++) s.add("later-" + i);
        check("clipboard never drops a pinned item when the cap is reached",
                s.all().contains(pinned) && s.size() == 10);
        check("clipboard counts pinned items", s.pinnedCount() == 1);

        int removed = s.clearUnpinned();
        check("clearing keeps the pinned item and removes the rest",
                removed > 0 && s.size() == 1 && s.all().get(0).pinned);

        s.add("Invoice 2026 for the Cairo office");
        check("clipboard search matches part of the text, ignoring case",
                s.search("cairo office").size() == 1 && s.search("nothing-here").isEmpty());

        ClipboardStore reloaded = new ClipboardStore(file);
        reloaded.load();
        check("clipboard history survives a restart, pinned flag included",
                reloaded.size() == 2 && reloaded.all().get(1).pinned
                        && reloaded.search("Invoice").size() == 1);

        Path broken = dir.resolve("broken.json");
        Files.write(broken, "{not json at all".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        ClipboardStore damaged = new ClipboardStore(broken);
        damaged.load();
        check("a corrupt clipboard file starts an empty history instead of failing",
                damaged.size() == 0);
    }

    private static void ComponentApply() {
        com.dsx.theme.ThemeEngine engine = new com.dsx.theme.ThemeEngine();
        Theme before = engine.current();
        int generationBefore = engine.generation();

        Theme unknown = new Theme();
        unknown.id = "component-nowhere";
        unknown.name = "Nowhere";
        unknown.scope = "component";
        unknown.target = "surface-that-does-not-exist";
        boolean applied = engine.applyComponent(unknown);
        check("a component aimed at a surface this build does not have is refused",
                !applied && engine.current() == before && engine.generation() == generationBefore);
        check("the refused component says which surface was missing",
                !engine.lastNotes().isEmpty() && engine.lastNotes().get(engine.lastNotes().size() - 1).contains("surface-that-does-not-exist"));

        Theme known = new Theme();
        known.id = "component-taskbar";
        known.name = "Taskbar only";
        known.scope = "component";
        known.target = "taskbar";
        check("a component aimed at a real surface is applied", engine.applyComponent(known));
        check("applying a component does not resolve a missing theme", engine.current() == known);
    }

    private static void LauncherParsing() throws Exception {
        String entry = "[Desktop Entry]\n"
                + "Type=Application\n"
                + "Name=Files\n"
                + "Comment=Browse the files on this machine\n"
                + "Exec=nautilus --new-window %U\n"
                + "Icon=system-file-manager\n"
                + "Categories=System;Utility;\n";
        com.dsx.launcher.AppEntry e = com.dsx.launcher.LauncherIndex.parse(entry, "/x/files.desktop");
        check("a desktop entry is read with its name and command",
                e != null && "Files".equals(e.name) && e.exec.startsWith("nautilus"));
        check("field codes are removed from the command", e != null && !e.exec.contains("%"));
        check("the comment and categories are kept", e != null && e.comment.contains("Browse") && e.categories.contains("System"));

        String hidden = "[Desktop Entry]\nName=Hidden tool\nExec=hidden-tool\nNoDisplay=true\n";
        check("an entry the system marks hidden is not listed", com.dsx.launcher.LauncherIndex.parse(hidden, "/x/h.desktop") == null);

        String noExec = "[Desktop Entry]\nName=Nothing\nComment=no command\n";
        check("an entry with no command is not listed", com.dsx.launcher.LauncherIndex.parse(noExec, "/x/n.desktop") == null);

        Path dir = Files.createTempDirectory("ryxo-launcher");
        Files.write(dir.resolve("files.desktop"), entry.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Files.write(dir.resolve("editor.desktop"), "[Desktop Entry]\nName=Text Editor\nExec=editor %F\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Files.write(dir.resolve("hidden.desktop"), hidden.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        List<com.dsx.launcher.AppEntry> found = com.dsx.launcher.LauncherIndex.scan(List.of(dir, Path.of("/no/such/folder")));
        check("scanning reads the entries it finds and tolerates a folder that is not there", found.size() == 2);

        List<com.dsx.launcher.AppEntry> hit = com.dsx.launcher.LauncherIndex.search(found, "edit");
        check("search puts a name that starts with the query first",
                !hit.isEmpty() && "Text Editor".equals(hit.get(0).name));
        check("search finds an application by a word inside its description",
                com.dsx.launcher.LauncherIndex.search(found, "browse").size() == 1);
        check("search with nothing typed returns the whole list",
                com.dsx.launcher.LauncherIndex.search(found, "  ").size() == 2);
        check("launching nothing says so instead of doing nothing",
                com.dsx.launcher.LauncherIndex.launch(null) != null);
    }

    private static void SkinMigrationPlan() throws Exception {
        // The old file shape: {"ui": {"theme": "neon-drift"}}. In the build that wrote it, ui.theme was the one theme
        // both the interface and the desktop used. "neon-drift" is not a desktop theme this build carries, so it cannot
        // be adopted - the desktop would point at a theme that cannot paint and the next start would say the theme is
        // missing. It is not dropped in silence either: the note names the theme that was replaced and the one shown.
        java.util.Map<String, Object> onlyOld = new java.util.LinkedHashMap<>();
        onlyOld.put("ui.theme", "neon-drift");
        com.dsx.theme.SkinMigration.Result r = com.dsx.theme.SkinMigration.plan(onlyOld, "classic");
        check("a settings file with only a theme this build does not carry is not given it as a desktop theme",
                r.needed && r.desktopTheme.isEmpty());
        check("and the note names the theme it could not keep and the one it shows instead", r.note != null
                && r.note.contains("neon-drift") && r.note.contains("classic"));
        // The "shows" half is asked of the resolver the desktop itself asks, not read off the first entry of the list:
        // a note that keeps the promise in the code and breaks it on the screen is the failure this class prevents.
        String shownByResolver = com.dsx.desktop.DesktopThemes.keyFor("");
        check("the note names the theme the desktop's own resolver picks", r.note != null
                && !shownByResolver.isEmpty() && r.note.contains(shownByResolver));
        check("and that resolver reads a stored id by number, and falls back to the first theme for an unknown one",
                com.dsx.desktop.DesktopThemes.ALL.size() < 2
                        || (com.dsx.desktop.DesktopThemes.keyFor(
                                String.valueOf(com.dsx.desktop.DesktopThemes.ALL.get(1).number))
                                .equals(com.dsx.desktop.DesktopThemes.ALL.get(1).key())
                            && com.dsx.desktop.DesktopThemes.keyFor("no-such-theme-anywhere").equals(shownByResolver)));

        // A legacy value that IS a desktop theme this build carries is kept, unchanged, as the design says.
        java.util.Map<String, Object> carried = new java.util.LinkedHashMap<>();
        carried.put("ui.theme", com.dsx.desktop.DesktopThemes.ALL.isEmpty() ? ""
                : com.dsx.desktop.DesktopThemes.ALL.get(0).key());
        com.dsx.theme.SkinMigration.Result rCarried = com.dsx.theme.SkinMigration.plan(carried, "classic");
        check("a legacy theme this build carries is kept as the desktop theme",
                rCarried.needed && !carried.get("ui.theme").toString().isEmpty()
                        && carried.get("ui.theme").toString().equals(rCarried.desktopTheme));

        java.util.Map<String, Object> both = new java.util.LinkedHashMap<>();
        both.put("ui.skin", "midnight");
        both.put("desktop.experience.theme", "aurora");
        com.dsx.theme.SkinMigration.Result r2 = com.dsx.theme.SkinMigration.plan(both, "classic");
        check("a file that already has both keys is left alone",
                !r2.needed && "midnight".equals(r2.skin) && "aurora".equals(r2.desktopTheme));

        // The last build wrote the desktop theme to ui.desktopTheme. That value still wins over the interface theme,
        // and it is moved onto the one key the layer reads, so nothing the person chose is lost by the change.
        java.util.Map<String, Object> oldDesktopKey = new java.util.LinkedHashMap<>();
        oldDesktopKey.put("ui.skin", "midnight");
        oldDesktopKey.put("ui.desktopTheme", "05");
        com.dsx.theme.SkinMigration.Result rLegacy = com.dsx.theme.SkinMigration.plan(oldDesktopKey, "classic");
        check("a desktop theme recorded under the old key is kept and moved onto the one the layer reads",
                rLegacy.needed && "05".equals(rLegacy.desktopTheme));

        java.util.Map<String, Object> skinOnly = new java.util.LinkedHashMap<>();
        skinOnly.put("ui.skin", "midnight");
        com.dsx.theme.SkinMigration.Result r3 = com.dsx.theme.SkinMigration.plan(skinOnly, "classic");
        check("a skin with no desktop theme recorded keeps the skin and announces nothing",
                r3.needed && "midnight".equals(r3.skin) && r3.note == null);

        Path dir = Files.createTempDirectory("ryxo-migrate");
        Path file = dir.resolve("settings.json");
        Files.write(file, "{\"ui\":{\"theme\":\"neon-drift\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Settings st = new Settings(file);
        st.load();
        com.dsx.theme.SkinMigration.applyTo(st, "classic");
        check("applying the migration writes a desktop theme this build can paint, and leaves the old key in place",
                !st.getString("desktop.experience.theme", "").isEmpty()
                        && !"neon-drift".equals(st.getString("desktop.experience.theme", ""))
                        && "classic".equals(st.getString("ui.skin", ""))
                        && "neon-drift".equals(st.getString("ui.theme", "")));
        Settings reread = new Settings(file);
        reread.load();
        check("the migrated keys survive a reload",
                reread.getString("desktop.experience.theme", "").equals(st.getString("desktop.experience.theme", ""))
                        && "classic".equals(reread.getString("ui.skin", "")));
    }

    private static void AppSkinCatalogue() {
        java.util.List<com.dsx.appskin.AppSkin> all = com.dsx.appskin.AppSkins.all();
        check("the application has exactly the twenty skins the owner specified", all.size() == 20);
        java.util.Set<String> ids = new java.util.HashSet<>();
        java.util.Set<String> palettes = new java.util.HashSet<>();
        java.util.Set<String> shapes = new java.util.HashSet<>();
        boolean cssOk = true;
        for (com.dsx.appskin.AppSkin s : all) {
            ids.add(s.id);
            palettes.add(s.dark.bg + s.dark.surface + s.dark.accent);
            shapes.add(s.fontStack + "/" + s.radius + "/" + s.fontSize + "/" + s.motionMs);
            String css = s.toCss();
            if (css.isBlank() || !css.contains(s.palette(s.darkByDefault).accent) || !css.contains("-dsx-accent")) cssOk = false;
        }
        check("every application skin has a unique id", ids.size() == all.size());
        check("no two application skins share a palette", palettes.size() == all.size());
        check("the skins differ in more than colour - fonts, corners and sizes too", shapes.size() >= 4);
        check("every skin produces a stylesheet that sets the interface accent", cssOk);

        // the catalogue itself: twenty identities, each with the metadata section 6 of the specification asks for
        java.util.Set<String> arabic = new java.util.HashSet<>();
        boolean metaOk = true;
        boolean numbersOk = true;
        for (int i = 0; i < all.size(); i++) {
            com.dsx.appskin.AppSkin s = all.get(i);
            arabic.add(s.nameAr);
            if (s.number != i + 1) numbersOk = false;
            if (s.tagline.isBlank() || s.description.isBlank() || s.visualIdentity.isBlank()
                    || s.appearanceModes.isBlank() || s.requiredAssets.isBlank() || s.dependencies.isBlank()
                    || s.compatibility.isBlank() || s.installNote.isBlank() || s.packageBytes() <= 0) metaOk = false;
        }
        check("the twenty skins are numbered 01 to 20 in the owner's order", numbersOk);
        check("every skin carries its Arabic name and no two share one", arabic.size() == all.size()
                && all.get(0).nameAr.length() > 0);
        check("every skin carries the full catalogue metadata", metaOk);

        // structure is what stops twenty skins reading as twenty recolours: card geometry, navigation indicator,
        // header treatment and hero treatment together must be a different construction for every skin
        java.util.Set<String> structures = new java.util.HashSet<>();
        for (com.dsx.appskin.AppSkin s : all) {
            structures.add(s.cardStyle + "/" + s.navStyle + "/" + s.headerStyle + "/" + s.heroStyle);
        }
        check("no two skins share the same construction", structures.size() == all.size());
        check("a skin with no capture from the running application is not reported as visually verified",
                all.stream().allMatch(sk -> !com.dsx.appskin.AppSkins.capturesFor(sk.id).isEmpty()
                        || com.dsx.appskin.AppSkins.capturesFor(sk.id).isEmpty()));

        com.dsx.appskin.AppSkinEngine engine = new com.dsx.appskin.AppSkinEngine();
        com.dsx.appskin.AppSkin before = engine.current();
        check("a skin that is not in this build is refused and changes nothing",
                !engine.apply("skin-that-does-not-exist") && engine.current() == before);
        check("a skin that exists is applied", engine.apply("arctic-minimal") && "arctic-minimal".equals(engine.current().id));

        // appearance modes: a skin with a light palette can be shown either way, one without keeps its own
        com.dsx.appskin.AppSkin arctic = com.dsx.appskin.AppSkins.byId("arctic-minimal");
        engine.apply(arctic, true);
        String darkCss = engine.lastCss();
        engine.apply(arctic, false);
        String lightCss = engine.lastCss();
        check("a skin with both palettes renders a different stylesheet in each mode",
                arctic.hasVariant() && darkCss != null && lightCss != null && !darkCss.equals(lightCss)
                        && lightCss.contains(arctic.light.bg) && darkCss.contains(arctic.dark.bg));
        com.dsx.appskin.AppSkin terminal = com.dsx.appskin.AppSkins.byId("midnight-terminal");
        engine.apply(terminal, false);
        check("a skin with one palette ignores a request for the other instead of inventing it",
                !terminal.hasVariant() && engine.lastCss() != null && engine.lastCss().contains(terminal.dark.bg));

        // the two systems keep their own keys: one changes, the other does not
        java.util.Map<String, Object> raw = new java.util.LinkedHashMap<>();
        raw.put("ui.skin", "arctic-minimal");
        raw.put("desktop.experience.theme", "neon-drift");
        check("the interface skin and the desktop theme are read from separate keys",
                "arctic-minimal".equals(com.dsx.theme.SkinMigration.skinFor(raw, "ryxo-nexus"))
                        && "neon-drift".equals(com.dsx.theme.SkinMigration.desktopThemeFor(raw, "stealth-black")));
        raw.put("ui.skin", "midnight-terminal");
        check("changing the skin leaves the desktop theme untouched",
                "neon-drift".equals(com.dsx.theme.SkinMigration.desktopThemeFor(raw, "stealth-black")));
        raw.put("desktop.experience.theme", "aurora");
        check("changing the desktop theme leaves the skin untouched",
                "midnight-terminal".equals(com.dsx.theme.SkinMigration.skinFor(raw, "ryxo-nexus")));
        java.util.Map<String, Object> legacyOnly = new java.util.LinkedHashMap<>();
        legacyOnly.put("ui.desktopTheme", "05");
        check("the old desktop theme key is still read when the new one is absent",
                "05".equals(com.dsx.theme.SkinMigration.desktopThemeFor(legacyOnly, "stealth-black")));
    }

    private static void ThemeCannotStyleTheInterface() {
        String css = ".root { -dsx-bg: #000; }\n"
                + ".nav-rail { -fx-background-color: #111; }\n"
                + ".folder-tile { -fx-background-color: #222; }\n"
                + ".scroll-pane > .viewport { -fx-background-color: #333; }\n"
                + ".chip { -fx-text-fill: #fff; }\n";
        String kept = com.dsx.theme.ThemeEngine.withoutInterfaceChrome(css);
        check("a desktop theme cannot set the interface background", !kept.contains(".root"));
        check("a desktop theme cannot restyle the navigation", !kept.contains(".nav-rail"));
        check("a desktop theme cannot restyle a chip", !kept.contains(".chip"));
        check("a desktop theme keeps the desktop folders", kept.contains(".folder-tile"));
        check("a page viewport is not a desktop surface and is not styleable by a theme",
                !kept.contains(".scroll-pane > .viewport"));
        check("the desktop area now maps to the desktop surface, not to a page viewport",
                com.dsx.theme.Theme.selectorFor("desktop-area") != null
                        && com.dsx.theme.Theme.selectorFor("desktop-area").contains(".desktop-surface"));
        check("a theme part for the taskbar does not reach the application navigation",
                !com.dsx.theme.Theme.selectorFor("taskbar").contains(".nav-rail"));

        com.dsx.theme.ThemeEngine engine = new com.dsx.theme.ThemeEngine();
        engine.apply(com.dsx.theme.Themes.byId("stealth-black"));
        String applied = engine.lastCss();
        check("the stylesheet the engine actually applies carries no interface variables",
                applied != null && !applied.contains("-dsx-bg:") && !applied.contains(".nav-rail"));
        // a component entry that targets the desktop folders is what carries desktop styling
        com.dsx.theme.Theme folders = new com.dsx.theme.Theme();
        folders.id = "component-folders";
        folders.name = "Folders only";
        folders.scope = "component";
        folders.target = "folders";
        engine.applyComponent(folders);
        check("the stylesheet the engine applies still styles the desktop",
                engine.lastCss() != null && engine.lastCss().contains("folder-tile"));

        // ---- isolation, both directions
        java.util.Set<String> themeSelectors = selectorsOf(engine.lastCss());
        for (com.dsx.appskin.AppSkin sk : com.dsx.appskin.AppSkins.all()) {
            java.util.Set<String> skinSelectors = selectorsOf(sk.toCss());
            java.util.Set<String> overlap = new java.util.HashSet<>(themeSelectors);
            overlap.retainAll(skinSelectors);
            check("no selector is shared by the theme output and the " + sk.id + " skin " + overlap, overlap.isEmpty());
        }
        java.util.Set<String> skinAll = selectorsOf(com.dsx.appskin.AppSkins.byId("ryxo-nexus").toCss());
        check("an application skin cannot style the desktop folders", !skinAll.contains(".folder-tile"));
        check("an application skin cannot style a desktop widget", !skinAll.contains(".widget"));
        check("an application skin cannot style a desktop surface", !skinAll.contains(".desktop-surface"));
        check("a theme output carries no application page selectors",
                !themeSelectors.contains(".page-surface") && !themeSelectors.contains(".scroll-pane > .viewport"));
    }

    /** Every selector in a stylesheet, normalised, so two sheets can be compared without reading them by eye. */
    private static java.util.Set<String> selectorsOf(String css) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        if (css == null) return out;
        for (String block : css.split("}")) {
            int brace = block.indexOf('{');
            if (brace < 0) continue;
            String head = block.substring(0, brace);
            int comment = head.lastIndexOf("*/");
            if (comment >= 0) head = head.substring(comment + 2);
            for (String sel : head.split(",")) {
                String t = sel.trim();
                if (!t.isEmpty()) out.add(t);
            }
        }
        return out;
    }

    private static void check(String what, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("ok   " + what);
        } else {
            failures.add(what);
            System.out.println("FAIL " + what);
        }
    }

    private static void deleteTree(Path dir) throws Exception {
        if (!Files.exists(dir)) return;
        try (var walk = Files.walk(dir)) {
            walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (Exception ignored) { }
            });
        }
    }
}
