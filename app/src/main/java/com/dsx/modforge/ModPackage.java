package com.dsx.modforge;

import com.dsx.i18n.T;

import com.dsx.appskin.AppSkin;
import com.dsx.appskin.AppSkins;
import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.desktop.DesktopThemeSpec;
import com.dsx.desktop.DesktopThemes;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * The .ryxomod package: a mod project written to a zip with a mod.json and a README, validated against the
 * components this build actually has.
 *
 * <p>Validation is the point. A package is only buildable when every reference is to something installed, and a
 * package that names a theme or skin this build does not have is rejected by name rather than shipped and failing
 * later. Nothing here changes the system: a mod is a description of a configuration, and applying it stays in the
 * app's own pages.
 */
public final class ModPackage {

    public static final String ENTRY = "mod.json";
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9._-]{2,63}");
    private static final Pattern VERSION = Pattern.compile("\\d+\\.\\d+\\.\\d+");
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");

    private ModPackage() {
    }

    /** Where built mods are written. */
    public static Path folder() {
        Path p = AppPaths.root().resolve("mods");
        try { Files.createDirectories(p); } catch (IOException ignored) { }
        return p;
    }

    /** Everything wrong with a project, in the order a person can fix it. Empty means it can be built. */
    public static List<String> validate(ModProject p) {
        List<String> out = new ArrayList<>();
        if (p == null) { out.add("there is no project to check"); return out; }
        if (!ID.matcher(p.id == null ? "" : p.id).matches()) {
            out.add("the id must be 3 to 64 characters, lowercase letters, digits, dot, dash or underscore, starting with a letter or digit");
        }
        if (p.name == null || p.name.isBlank()) out.add("the name is empty");
        else if (p.name.length() > 60) out.add("the name is longer than 60 characters");
        if (!VERSION.matcher(p.version == null ? "" : p.version).matches()) out.add("the version must look like 1.0.0");
        if (p.author == null || p.author.isBlank()) out.add("the author is empty");
        if (p.themeNumber != 0 && theme(p.themeNumber) == null) {
            out.add("there is no desktop theme number " + p.themeNumber + " in this build");
        }
        if (p.skinId != null && !p.skinId.isBlank() && !AppSkins.exists(p.skinId)) {
            out.add("there is no skin called " + p.skinId + " in this build");
        }
        for (String w : p.widgets) {
            boolean known = false;
            for (DesktopThemeSpec.Widget k : DesktopThemeSpec.Widget.values()) if (k.name().equals(w)) known = true;
            if (!known) out.add("there is no widget called " + w);
        }
        if (p.accent != null && !p.accent.isBlank() && !HEX.matcher(p.accent).matches()) {
            out.add("the accent must be a colour like #3b82f6");
        }
        return out;
    }

    /** Writes the package into the mods folder and returns the file. */
    public static Path build(ModProject p) throws IOException {
        List<String> problems = validate(p);
        if (!problems.isEmpty()) throw new IOException(String.join("; ", problems));
        Path file = folder().resolve(p.fileName());
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("format", "ryxo-mod");
        json.put("formatVersion", 1);
        json.put("id", p.id);
        json.put("name", p.name);
        json.put("version", p.version);
        json.put("author", p.author);
        json.put("description", p.description == null ? "" : p.description);
        json.put("template", p.template);
        json.put("theme", p.themeNumber);
        json.put("skin", p.skinId == null ? "" : p.skinId);
        json.put("accent", p.accent == null ? "" : p.accent);
        json.put("widgets", new ArrayList<Object>(p.widgets));
        json.put("requires", "RYXO desktop themes and skins that ship with this build");

        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry(ENTRY));
            zip.write(Json.write(json).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("README.md"));
            zip.write(readme(p).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return file;
    }

    private static String readme(ModProject p) {
        StringBuilder b = new StringBuilder();
        b.append("# ").append(p.name).append('\n').append('\n')
                .append(p.description == null || p.description.isBlank() ? "No description was written." : p.description)
                .append("\n\n")
                .append("Version ").append(p.version).append(" by ").append(p.author).append('\n').append('\n')
                .append("## What it changes\n\n");
        if (p.themeNumber != 0) {
            DesktopThemeSpec t = theme(p.themeNumber);
            b.append("- Desktop theme: ").append(p.themeNumber).append(" ").append(t == null ? "" : t.nameEn).append('\n');
        }
        if (p.skinId != null && !p.skinId.isBlank()) {
            AppSkin s = AppSkins.byId(p.skinId);
            b.append("- Skin: ").append(p.skinId).append(s == null ? "" : " " + s.name).append('\n');
        }
        if (p.accent != null && !p.accent.isBlank()) b.append("- Accent colour: ").append(p.accent).append('\n');
        if (!p.widgets.isEmpty()) b.append("- Widgets: ").append(String.join(T.listSep(), p.widgets)).append('\n');
        b.append("\nThis package contains no programs and changes nothing outside RYXO's own settings.\n");
        return b.toString();
    }

    /** Reads a package back into a project. */
    public static ModProject read(Path file) throws IOException {
        Map<String, Object> json = readJson(file);
        ModProject p = new ModProject();
        p.id = Json.str(json, "id", "");
        p.name = Json.str(json, "name", "");
        p.version = Json.str(json, "version", "");
        p.author = Json.str(json, "author", "");
        p.description = Json.str(json, "description", "");
        p.template = Json.str(json, "template", ModProject.Template.THEME_TWEAK.id);
        p.themeNumber = Json.i(json, "theme", 0);
        String skin = Json.str(json, "skin", "");
        p.skinId = skin.isBlank() ? null : skin;
        p.accent = Json.str(json, "accent", "");
        for (Object o : Json.list(json, "widgets")) p.widgets.add(String.valueOf(o));
        return p;
    }

    /** Problems with a package on disk. Empty means it is a valid RYXO mod for this build. */
    public static List<String> check(Path file) {
        List<String> out = new ArrayList<>();
        if (!Files.isRegularFile(file)) { out.add("there is no file at " + file); return out; }
        try {
            ModProject p = read(file);
            out.addAll(validate(p));
        } catch (Exception e) {
            out.add("this file is not a RYXO mod: " + e.getMessage());
        }
        return out;
    }

    /** Every built mod in the mods folder, newest first. */
    public static List<Path> installed() {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(folder())) {
            s.filter(p -> p.getFileName().toString().endsWith(".ryxomod")).forEach(out::add);
        } catch (IOException ignored) { }
        out.sort(java.util.Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
        return out;
    }

    private static Map<String, Object> readJson(Path file) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("there is no file at " + file);
        String json = null;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(file))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (e.getName().equals(ENTRY)) {
                    try (InputStream in = zip) {
                        json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    }
                    break;
                }
            }
        }
        if (json == null) throw new IOException("the package has no " + ENTRY);
        return Json.parseObject(json);
    }

    /** Convenience for the page: the installed theme numbers, for a picker. */
    public static List<Integer> themeNumbers() {
        List<Integer> out = new ArrayList<>();
        for (DesktopThemeSpec t : DesktopThemes.ALL) out.add(t.number);
        return out;
    }

    static DesktopThemeSpec theme(int number) {
        for (DesktopThemeSpec t : DesktopThemes.ALL) if (t.number == number) return t;
        return null;
    }
}
