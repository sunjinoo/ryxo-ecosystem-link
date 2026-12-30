package com.dsx.gaming;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MSI Afterburner and RivaTuner Statistics Server, as they are installed on this machine: what version, which profile
 * it is set to, and the values that profile carries.
 *
 * <p>Nothing here is bundled, installed, started or changed. Guru3D's own download page states that only Guru3D and MSI
 * may distribute MSI Afterburner, so a package that carried it would be redistributing software it has no right to;
 * this reads what the person installed themselves, and says where to get it if it is absent.
 *
 * <p>The reader is deliberately literal: it reports the keys it finds in the files Afterburner writes and never fills a
 * missing key with a guess. A file it cannot read is reported as unreadable, not as an empty profile.
 */
public final class Afterburner {

    /** What was found, and nothing more. Every field is null when the file did not carry it. */
    public static final class State {
        public boolean installed;
        public String installDir = "";
        public String version = "";
        public String profileName = "";
        public String profileFile = "";
        public boolean rtssInstalled;
        public String rtssDir = "";
        public final Map<String, String> values = new LinkedHashMap<>();
        public final List<String> unreadable = new ArrayList<>();

        public String summary() {
            if (!installed) return "";
            StringBuilder b = new StringBuilder();
            b.append(profileName.isEmpty() ? "no profile file" : profileName);
            if (!values.isEmpty()) {
                b.append(": ");
                boolean first = true;
                for (Map.Entry<String, String> e : values.entrySet()) {
                    if (!first) b.append(", ");
                    b.append(e.getKey()).append(" ").append(e.getValue());
                    first = false;
                }
            }
            return b.toString();
        }
    }

    /** The keys worth showing: the overclock the profile carries and the switches that decide whether it draws. */
    private static final String[] KEYS = {
            "CoreClkBoost", "MemClkBoost", "PowerLimit", "TempLimit", "FanSpeed", "FanMode",
            "EnableOSD", "OSD", "ShowOSD", "EnableOverlay", "FramerateLimit"
    };

    private Afterburner() { }

    /** The folders Afterburner and RTSS are installed into, in the order Windows would name them. */
    public static List<Path> candidateDirs() {
        List<Path> out = new ArrayList<>();
        if (!PlatformInfo.WINDOWS) return out;
        for (String base : new String[]{"ProgramFiles(x86)", "ProgramFiles"}) {
            String root = System.getenv(base);
            if (root == null || root.isBlank()) continue;
            out.add(Path.of(root, "MSI Afterburner"));
            out.add(Path.of(root, "RivaTuner Statistics Server"));
        }
        return out;
    }

    public static Path installDir() {
        for (Path p : candidateDirs()) if (Files.isDirectory(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).startsWith("msi")) return p;
        return null;
    }

    public static Path rtssDir() {
        for (Path p : candidateDirs()) if (Files.isDirectory(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).startsWith("rivatuner")) return p;
        return null;
    }

    /** Reads what is installed. Never throws: an unreadable file is reported, and the rest is still read. */
    public static State read() {
        State s = new State();
        Path dir = installDir();
        if (dir != null) {
            s.installed = true;
            s.installDir = dir.toString();
            s.version = versionOf(dir);
            Path cfg = dir.resolve("MSIAfterburner.cfg");
            if (Files.isRegularFile(cfg)) {
                Map<String, String> all = ini(cfg, s);
                for (String k : KEYS) if (all.containsKey(k) && !s.values.containsKey(k)) s.values.put(k, all.get(k));
            }
            Path profiles = dir.resolve("Profiles");
            Path chosen = newestProfile(profiles);
            if (chosen != null) {
                s.profileName = chosen.getFileName().toString().replaceAll("\\.cfg$", "");
                s.profileFile = chosen.toString();
                Map<String, String> all = ini(chosen, s);
                for (String k : KEYS) if (all.containsKey(k)) s.values.put(k, all.get(k));
            }
        }
        Path rtss = rtssDir();
        if (rtss != null) {
            s.rtssInstalled = true;
            s.rtssDir = rtss.toString();
            Path global = rtss.resolve("Profiles").resolve("Global");
            if (Files.isRegularFile(global)) {
                Map<String, String> all = ini(global, s);
                for (String k : KEYS) if (all.containsKey(k) && !s.values.containsKey(k)) s.values.put(k, all.get(k));
            }
        }
        return s;
    }

    /** The version Afterburner records in its own executable's file name or in its config, when either says it. */
    private static String versionOf(Path dir) {
        Path cfg = dir.resolve("MSIAfterburner.cfg");
        if (Files.isRegularFile(cfg)) {
            State sink = new State();
            Map<String, String> all = ini(cfg, sink);
            for (String k : new String[]{"Version", "AppVersion", "ProductVersion"}) {
                String v = all.get(k);
                if (v != null && !v.isBlank()) return v.trim();
            }
        }
        return "";
    }

    /** The profile file written most recently, which is the one Afterburner last saved. */
    private static Path newestProfile(Path profiles) {
        if (!Files.isDirectory(profiles)) return null;
        Path best = null;
        long bestTime = Long.MIN_VALUE;
        try (java.util.stream.Stream<Path> list = Files.list(profiles)) {
            for (Path p : list.toList()) {
                if (!Files.isRegularFile(p)) continue;
                String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!name.endsWith(".cfg")) continue;
                long t = Files.getLastModifiedTime(p).toMillis();
                if (t > bestTime) { bestTime = t; best = p; }
            }
        } catch (Exception e) {
            Log.warn("afterburner: could not list " + profiles + ": " + Log.describe(e));
        }
        return best;
    }

    /**
     * The file as key/value pairs. Afterburner's files are INI-shaped, so a line that has an equals sign is a key and
     * its value; section headers and comments are skipped. Everything is kept as written: nothing is parsed into a
     * number here, because a value this build does not understand must reach the person as the file wrote it.
     */
    private static Map<String, String> ini(Path file, State sink) {
        Map<String, String> out = new LinkedHashMap<>();
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith(";") || t.startsWith("#") || t.startsWith("[")) continue;
                int eq = t.indexOf('=');
                if (eq <= 0) continue;
                String k = t.substring(0, eq).trim();
                String v = t.substring(eq + 1).trim();
                if (!k.isEmpty()) out.put(k, v);
            }
        } catch (Exception e) {
            sink.unreadable.add(file + ": " + Log.describe(e));
            Log.warn("afterburner: could not read " + file + ": " + Log.describe(e));
        }
        return out;
    }

    /** Where the person can get it, when it is not here: the page Guru3D publishes it on. */
    public static String downloadPage() {
        return "https://www.guru3d.com/download/msi-afterburner-beta-download/";
    }
}
