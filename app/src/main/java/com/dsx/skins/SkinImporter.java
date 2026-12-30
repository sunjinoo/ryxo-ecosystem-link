package com.dsx.skins;

import com.dsx.core.Log;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Takes a Rainmeter skin the person already has - a single .ini, or a .rmskin package, which is a zip - and writes what
 * can be converted into this application's own skin folder.
 *
 * <p>Every converted skin is written as a plain text file beside the pictures it uses, so the person can open it and
 * change it. Every skin that could not be converted is named with the reason, because a skin that silently disappears is
 * worse than one that says it needs a plugin.
 */
public final class SkinImporter {

    /** What one import did: the skins written, the skins refused with reasons, and anything approximated. */
    public static final class Report {
        public final List<String> written = new ArrayList<>();
        public final List<String> refused = new ArrayList<>();
        public final List<String> notes = new ArrayList<>();
        public Path folder;

        public String summary() {
            StringBuilder b = new StringBuilder();
            b.append(written.size()).append(" imported");
            if (!refused.isEmpty()) b.append(", ").append(refused.size()).append(" not supported");
            return b.toString();
        }
    }

    private SkinImporter() { }

    /**
     * Imports one file into {@code skinsRoot}, which is the desktop skins folder. A .rmskin is unpacked in memory, so
     * nothing of the original is installed or run.
     */
    public static Report importFile(Path source, Path skinsRoot) {
        Report report = new Report();
        if (source == null || !Files.isRegularFile(source)) {
            report.refused.add("that file is not there any more");
            return report;
        }
        String name = source.getFileName().toString().toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(".rmskin")) {
                importPackage(source, skinsRoot, report);
            } else if (name.endsWith(".ini")) {
                Path out = folderFor(skinsRoot, stripExt(source.getFileName().toString()));
                String text = Files.readString(source, StandardCharsets.UTF_8);
                RainmeterImport.Result r = RainmeterImport.convert(text, source.getFileName().toString());
                write(r, out, source.getParent(), null, report);
            } else {
                report.refused.add(source.getFileName() + " is not a .ini or a .rmskin");
            }
        } catch (Exception e) {
            Log.warn("skin import: " + source + " failed: " + Log.describe(e));
            report.refused.add(source.getFileName() + " could not be read: " + Log.describe(e));
        }
        return report;
    }

    private static void importPackage(Path packageFile, Path skinsRoot, Report report) throws Exception {
        try (ZipFile zip = new ZipFile(packageFile.toFile())) {
            int found = 0;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            List<ZipEntry> inis = new ArrayList<>();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory()) continue;
                String n = e.getName().toLowerCase(Locale.ROOT);
                if (!n.endsWith(".ini")) continue;
                // the package's own manifest is not a skin
                if (n.equals("rmskin.ini") || n.endsWith("/rmskin.ini")) continue;
                inis.add(e);
            }
            for (ZipEntry ini : inis) {
                found++;
                String skinName = stripExt(ini.getName().substring(ini.getName().lastIndexOf('/') + 1));
                Path out = folderFor(skinsRoot, skinName);
                String text;
                try (InputStream in = zip.getInputStream(ini)) {
                    text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                RainmeterImport.Result r = RainmeterImport.convert(text, skinName);
                String base = ini.getName().substring(0, ini.getName().lastIndexOf('/') + 1);
                write(r, out, null, new PackagedSkin(zip, base), report);
            }
            if (found == 0) report.refused.add(packageFile.getFileName() + " carries no .ini skin inside it");
        }
    }

    /** A skin inside a package: the pictures it names are read from the same zip, beside its .ini. */
    private record PackagedSkin(ZipFile zip, String base) { }

    private static void write(RainmeterImport.Result r, Path folder, Path sourceFolder, PackagedSkin pack,
                              Report report) throws Exception {
        if (!r.usable()) {
            report.refused.add(r.name + ": " + r.refused);
            return;
        }
        Files.createDirectories(folder);
        for (String note : r.notes) report.notes.add(r.name + ": " + note);
        // the pictures the skin draws, beside the converted file
        for (String image : r.images) {
            String clean = image.replace('\\', '/');
            Path target = folder.resolve(clean);
            Files.createDirectories(target.getParent() == null ? folder : target.getParent());
            try {
                if (pack != null) {
                    ZipEntry e = pack.zip().getEntry(pack.base() + clean);
                    if (e == null) e = pack.zip().getEntry(clean);
                    if (e != null) {
                        try (InputStream in = pack.zip().getInputStream(e)) {
                            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                } else if (sourceFolder != null) {
                    Path from = sourceFolder.resolve(clean);
                    if (Files.isRegularFile(from)) Files.copy(from, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception e) {
                report.notes.add(r.name + ": the picture " + clean + " could not be copied");
            }
        }
        Path file = folder.resolve("skin.ryxskin");
        Files.writeString(file, r.text, StandardCharsets.UTF_8);
        report.written.add(r.name);
        if (report.folder == null) report.folder = folder;
        Log.info("skin import: wrote " + file + " (" + r.name + ")");
    }

    private static Path folderFor(Path skinsRoot, String name) {
        String safe = name.replaceAll("[^A-Za-z0-9 _-]", "").trim();
        if (safe.isEmpty()) safe = "imported";
        return skinsRoot.resolve("imported").resolve(safe);
    }

    private static String stripExt(String n) {
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }
}
