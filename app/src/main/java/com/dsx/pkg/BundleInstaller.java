package com.dsx.pkg;

import com.dsx.i18n.T;

import com.dsx.core.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The installer's view of the publisher's seven files.
 *
 * <p>Each file is independent: nothing depends on another, so the installer installs whichever ones are sitting
 * beside it, records what it installed, and reports the rest as missing. A file that arrives later installs on its
 * own without touching what is already there.
 *
 * <p>The role of a file comes from its name, which the publisher controls: ryxo-application, ryxo-skins,
 * ryxo-gaming, ryxo-lisa-chat, ryxo-lisa-voice, ryxo-languages, ryxo-other, with a .ryxo extension.
 */
public final class BundleInstaller {

    /** The version this build reports when it checks a package's minApp. Matches the shipped 2.0.0.1 artifacts. */
    /** The same constant the window and the record check use: one build, one version. */
    public static final String APP_VERSION = com.dsx.core.AppVersion.VERSION;

    public static final List<String> ROLES = List.of(
            "application", "skins", "gaming", "languages", "other");

    public static final class Found {
        public final String role;
        public final Path file;
        public final long bytes;

        Found(String role, Path file, long bytes) { this.role = role; this.file = file; this.bytes = bytes; }

        @Override public String toString() { return role + " <- " + file.getFileName(); }
    }

    public static final class Report {
        public final List<String> installed = new ArrayList<>();
        public final List<String> alreadyThere = new ArrayList<>();
        public final List<String> missing = new ArrayList<>();
        public final List<String> failed = new ArrayList<>();

        public String summary() {
            StringBuilder b = new StringBuilder();
            b.append(installed.isEmpty() ? "Nothing new was installed." : "Installed: " + String.join(T.listSep(), installed) + ".");
            if (!alreadyThere.isEmpty()) b.append(" Already there: ").append(String.join(T.listSep(), alreadyThere)).append('.');
            if (!missing.isEmpty()) b.append(" Not in the folder yet, and can be added later: ")
                    .append(String.join(T.listSep(), missing)).append('.');
            if (!failed.isEmpty()) b.append(" Failed: ").append(String.join("; ", failed)).append('.');
            return b.toString();
        }
    }

    private BundleInstaller() { }

    /** Which of the seven files are in this folder. Files that are not one of the seven are ignored. */
    public static List<Found> scan(Path folder) {
        List<Found> out = new ArrayList<>();
        if (folder == null || !Files.isDirectory(folder)) return out;
        try (var list = Files.list(folder)) {
            for (Path p : list.sorted().toList()) {
                String name = p.getFileName().toString().toLowerCase();
                if (!name.endsWith(".ryxo")) continue;
                for (String role : ROLES) {
                    if (name.contains("ryxo-" + role)) {
                        try {
                            out.add(new Found(role, p, Files.size(p)));
                        } catch (IOException e) {
                            Log.warn("could not read " + p + ": " + Log.describe(e));
                        }
                        break;
                    }
                }
            }
        } catch (IOException e) {
            Log.warn("could not list " + folder + ": " + Log.describe(e));
        }
        return out;
    }

    /** Roles present in the folder that are not among the found files, in the publisher's order. */
    /** Theme packages in the folder: each carries its own parts, so it is listed apart from the seven roles. */
    public static List<Found> themePackages(Path folder) {
        List<Found> out = new ArrayList<>();
        try (var stream = Files.list(folder)) {
            for (Path p : stream.sorted().toList()) {
                if (!p.getFileName().toString().toLowerCase().endsWith(".ryxotheme")) continue;
                try {
                    out.add(new Found("theme:" + p.getFileName(), p, Files.size(p)));
                } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
        return out;
    }

    public static List<String> missing(List<Found> found) {
        List<String> have = new ArrayList<>();
        for (Found f : found) have.add(f.role);
        List<String> out = new ArrayList<>();
        for (String role : ROLES) if (!have.contains(role)) out.add(role);
        return out;
    }

    /** role -> sha256 of the file that was installed for it. */
    public static Map<String, String> installed(Path dataRoot) {
        Path file = record(dataRoot);
        Map<String, String> out = new LinkedHashMap<>();
        if (!Files.isRegularFile(file)) return out;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (eq > 0) out.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        } catch (IOException e) {
            Log.warn("could not read " + file + ": " + Log.describe(e));
        }
        return out;
    }

    private static Path record(Path dataRoot) {
        return dataRoot.resolve("packages").resolve("bundle.properties");
    }

    private static void save(Path dataRoot, Map<String, String> state) {
        Path file = record(dataRoot);
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : state.entrySet()) b.append(e.getKey()).append('=').append(e.getValue()).append('\n');
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, b.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Log.error("could not record the installed components in " + file, e);
        }
    }

    /**
     * Installs every one of the seven files that is present and not already installed, and leaves everything else
     * exactly as it is. A file that fails is reported by name and the rest still go in.
     */
    /**
     * Installs only the parts the person ticked. A part that is not ticked is not written: not the file, and not
     * the component inside a theme package.
     */
    public static Report installSelected(Path folder, Path dataRoot, String appVersion,
                                         List<PublicKey> trusted, KeyProvider keys, java.util.Set<String> chosen) {
        Report report = new Report();
        for (Found f : scan(folder)) {
            if (!chosen.contains(f.role)) continue;
            try {
                PackageService.install(f.file, dataRoot, appVersion, trusted, keys);
                report.installed.add(f.role);
            } catch (Exception e) {
                report.failed.add(f.role + " (" + Log.describe(e) + ")");
            }
        }
        for (Found f : themePackages(folder)) {
            java.util.Set<String> ids = new java.util.LinkedHashSet<>();
            for (String k : chosen) if (k.startsWith(f.role + "#")) ids.add(k.substring(f.role.length() + 1));
            if (ids.isEmpty()) continue;
            try {
                PackageService.install(f.file, dataRoot, appVersion, trusted, keys, ids);
                report.installed.add(f.role + " (" + ids.size() + " of its parts)");
            } catch (Exception e) {
                report.failed.add(f.role + " (" + Log.describe(e) + ")");
            }
        }
        return report;
    }

    public static Report install(Path folder, Path dataRoot, String appVersion,
                                 List<PublicKey> trusted, KeyProvider keys) {
        Report report = new Report();
        List<Found> found = scan(folder);
        Map<String, String> state = installed(dataRoot);
        for (Found f : found) {
            String sha;
            try {
                sha = sha256(f.file);
            } catch (Exception e) {
                report.failed.add(f.role + " (" + Log.describe(e) + ")");
                continue;
            }
            if (sha.equals(state.get(f.role))) {
                report.alreadyThere.add(f.role);
                continue;
            }
            try {
                PackageService.install(f.file, dataRoot, appVersion, trusted, keys);
                state.put(f.role, sha);
                save(dataRoot, state);
                report.installed.add(f.role);
            } catch (Exception e) {
                report.failed.add(f.role + " (" + Log.describe(e) + ")");
            }
        }
        report.missing.addAll(missing(found));
        return report;
    }

    private static String sha256(Path file) throws Exception {
        byte[] bytes = Files.readAllBytes(file);
        return RyxoPackage.sha256(bytes);
    }
}
