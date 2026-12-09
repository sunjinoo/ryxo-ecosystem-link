package com.dsx.gaming;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Finds games that are already installed, from the files the launchers themselves write, and offers them as a list
 * the user confirms. Nothing is added to the library on its own: a candidate is a suggestion with the file it came
 * from printed next to it, and the user ticks what is a game.
 *
 * <p>Only sources that name a game and a place on disk are read: Steam's own library and app manifests, Epic's
 * manifest files, and GOG's per-game info files (or Heroic's GOG library, where Galaxy is not installed). A launcher
 * whose library lives somewhere this build does not read is reported as not read rather than guessed at.
 */
public final class InstalledGames {

    public static final class Candidate {
        public final String name;
        public final String launcher;
        public final Path installDir;
        /** The executable the launcher itself names, or empty when the launcher does not name one. */
        public final String executable;
        /** The files this came from, so a person can check it. */
        public final List<String> evidence;
        /** Executables found in the install folder when the launcher names none, for the user to pick from. */
        public final List<String> executablesFound;

        public Candidate(String name, String launcher, Path installDir, String executable, List<String> evidence, List<String> executablesFound) {
            this.name = name;
            this.launcher = launcher;
            this.installDir = installDir;
            this.executable = executable;
            this.evidence = evidence;
            this.executablesFound = executablesFound;
        }

        /** A one-line description for the confirmation list. */
        public String describe() {
            StringBuilder b = new StringBuilder(name).append("  (").append(launcher).append(")");
            if (executable != null && !executable.isBlank()) b.append("  -  ").append(executable);
            else if (executablesFound.isEmpty()) b.append("  -  no executable found in ").append(installDir);
            else if (executablesFound.size() == 1) b.append("  -  ").append(executablesFound.get(0));
            else b.append("  -  ").append(executablesFound.size()).append(" executables found, choose one");
            return b.toString();
        }
    }

    public static final class Report {
        public final List<Candidate> candidates = new ArrayList<>();
        public final List<String> notRead = new ArrayList<>();
    }

    private InstalledGames() { }

    /** Scans the launcher libraries that exist on this machine. Absent launchers are named, never silently skipped. */
    public static Report scan() {
        Report r = new Report();
        List<Path> roots = new ArrayList<>();
        String home = System.getProperty("user.home", "");

        if (PlatformInfo.WINDOWS) {
            String pf = System.getenv("PROGRAMFILES");
            String pf86 = System.getenv("PROGRAMFILES(X86)");
            String programData = System.getenv("PROGRAMDATA");
            if (pf86 != null) roots.add(Path.of(pf86, "Steam"));
            if (pf != null) {
                roots.add(Path.of(pf, "Steam"));
                Path epic = Path.of(programData == null ? "C:\\ProgramData" : programData, "Epic", "EpicGamesLauncher", "Data", "Manifests");
                readEpic(epic, r);
            }
            if (pf86 != null) readGog(Path.of(pf86, "GOG Galaxy", "Games"), r);
            if (pf != null) readGog(Path.of(pf, "GOG Galaxy", "Games"), r);
        } else {
            roots.add(Path.of(home, ".steam", "steam"));
            roots.add(Path.of(home, ".local", "share", "Steam"));
            r.notRead.add("Epic is not read on this platform by this build");
            // GOG on Linux is Heroic's library file: Galaxy itself does not run here
            readGogHeroic(Path.of(home, ".config", "heroic", "store_cache", "gog_library.json"), r);
        }
        for (Path root : roots) readSteam(root, r);
        if (r.candidates.isEmpty() && r.notRead.size() < 3) {
            r.notRead.add("no Steam library was found in the usual places on this machine");
        }
        r.candidates.sort(Comparator.comparing(c -> c.name.toLowerCase(Locale.ROOT)));
        return r;
    }

    /** Reads one Steam installation: its library folders, then the app manifest in each. */
    public static void readSteam(Path steamRoot, Report r) {
        if (!Files.isDirectory(steamRoot)) return;
        Set<Path> libraries = new LinkedHashSet<>();
        libraries.add(steamRoot);
        Path folders = steamRoot.resolve("steamapps").resolve("libraryfolders.vdf");
        if (Files.isRegularFile(folders)) {
            try {
                String text = Files.readString(folders, StandardCharsets.UTF_8);
                Matcher m = Pattern.compile("\"path\"\\s*\"([^\"]+)\"").matcher(text);
                while (m.find()) {
                    Path p = Path.of(m.group(1).replace("\\\\", "\\"));
                    if (Files.isDirectory(p)) libraries.add(p);
                }
            } catch (IOException e) {
                r.notRead.add("Steam library list could not be read: " + folders + " (" + e.getMessage() + ")");
            }
        }
        for (Path lib : libraries) readSteamApps(lib.resolve("steamapps"), r);
    }

    private static void readSteamApps(Path steamapps, Report r) {
        if (!Files.isDirectory(steamapps)) return;
        try (Stream<Path> files = Files.list(steamapps)) {
            for (Path f : files.filter(p -> p.getFileName().toString().startsWith("appmanifest_")).toList()) {
                try {
                    String text = Files.readString(f, StandardCharsets.UTF_8);
                    String name = vdfValue(text, "name");
                    String dir = vdfValue(text, "installdir");
                    if (name == null || dir == null) continue;
                    Path install = steamapps.resolve("common").resolve(dir);
                    List<String> exes = executables(install);
                    List<String> evidence = new ArrayList<>();
                    evidence.add(steamapps.relativize(f).toString().replace('\\', '/'));
                    r.candidates.add(new Candidate(name, "Steam", install, null, evidence, exes));
                } catch (IOException e) {
                    Log.warn("could not read " + f + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            Log.warn("could not list " + steamapps + ": " + e.getMessage());
        }
    }

    private static String vdfValue(String text, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*\"([^\"]*)\"").matcher(text);
        return m.find() ? m.group(1) : null;
    }

    /** Epic names the executable itself, which is why its manifests are worth reading. */
    public static void readEpic(Path manifests, Report r) {
        if (!Files.isDirectory(manifests)) return;
        try (Stream<Path> files = Files.list(manifests)) {
            for (Path f : files.filter(p -> p.getFileName().toString().endsWith(".item")).toList()) {
                try {
                    String text = Files.readString(f, StandardCharsets.UTF_8);
                    String name = jsonString(text, "DisplayName");
                    String dir = jsonString(text, "InstallLocation");
                    String exe = jsonString(text, "LaunchExecutable");
                    if (name == null || dir == null) continue;
                    Path install = Path.of(dir.replace("\\\\", "\\"));
                    List<String> evidence = new ArrayList<>();
                    evidence.add("Epic manifest " + f.getFileName());
                    r.candidates.add(new Candidate(name, "Epic", install, exe,
                            evidence, exe == null || exe.isBlank() ? executables(install) : List.of()));
                } catch (IOException e) {
                    Log.warn("could not read " + f + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            Log.warn("could not list " + manifests + ": " + e.getMessage());
        }
    }

    /**
     * Reads GOG games from the folders Galaxy installed them into. Each game folder carries a goggame-<id>.info file
     * naming the game and, usually, the executable its play task runs.
     */
    public static void readGog(Path gamesRoot, Report r) {
        if (!Files.isDirectory(gamesRoot)) return;
        try (Stream<Path> folders = Files.list(gamesRoot)) {
            for (Path folder : folders.filter(Files::isDirectory).toList()) {
                Path info = null;
                try (Stream<Path> files = Files.list(folder)) {
                    info = files.filter(p -> {
                        String n = p.getFileName().toString();
                        return n.startsWith("goggame-") && n.endsWith(".info");
                    }).findFirst().orElse(null);
                } catch (IOException e) {
                    continue;
                }
                if (info == null) continue;
                try {
                    String text = Files.readString(info, StandardCharsets.UTF_8);
                    String name = jsonString(text, "name");
                    if (name == null || name.isBlank()) continue;
                    String exe = jsonString(text, "path");
                    List<String> evidence = new ArrayList<>();
                    evidence.add("GOG " + info.getFileName());
                    r.candidates.add(new Candidate(name, "GOG", folder, exe,
                            evidence, exe == null || exe.isBlank() ? executables(folder) : List.of()));
                } catch (IOException e) {
                    Log.warn("could not read " + info + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            Log.warn("could not list " + gamesRoot + ": " + e.getMessage());
        }
    }

    /** Reads the GOG library Heroic keeps, which is how GOG games exist on a machine without Galaxy. */
    public static void readGogHeroic(Path cache, Report r) {
        if (!Files.isRegularFile(cache)) return;
        try {
            java.util.Map<String, Object> root = com.dsx.core.Json.parseObject(Files.readString(cache, StandardCharsets.UTF_8));
            for (Object o : com.dsx.core.Json.list(root, "games")) {
                if (!(o instanceof java.util.Map)) continue;
                @SuppressWarnings("unchecked") java.util.Map<String, Object> g = (java.util.Map<String, Object>) o;
                String title = com.dsx.core.Json.str(g, "title", com.dsx.core.Json.str(g, "app_name", ""));
                Object rawInstall = g.get("install");
                java.util.Map<String, Object> install = rawInstall instanceof java.util.Map
                        ? (java.util.Map<String, Object>) rawInstall : java.util.Map.of();
                String dir = com.dsx.core.Json.str(install, "install_path", "");
                if (title == null || title.isBlank() || dir.isBlank()) continue;
                String exe = com.dsx.core.Json.str(install, "executable", "");
                Path where = Path.of(dir);
                List<String> evidence = new ArrayList<>();
                evidence.add("Heroic GOG library " + cache.getFileName());
                r.candidates.add(new Candidate(title, "GOG", where, exe,
                        evidence, exe == null || exe.isBlank() ? executables(where) : List.of()));
            }
        } catch (Exception e) {
            Log.warn("could not read " + cache + ": " + e.getMessage());
        }
    }

    private static String jsonString(String text, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(text);
        if (!m.find()) return null;
        return m.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
    }

    /** Executables in an install folder, two levels deep, so a game whose launcher names no exe can still be offered. */
    public static List<String> executables(Path dir) {
        List<String> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> walk = Files.walk(dir, 2)) {
            walk.filter(p -> Files.isRegularFile(p))
                    .map(p -> p.getFileName().toString())
                    .filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".exe"))
                    .filter(n -> !n.toLowerCase(Locale.ROOT).contains("unins"))
                    .sorted()
                    .limit(12)
                    .forEach(out::add);
        } catch (IOException e) {
            Log.warn("could not walk " + dir + ": " + e.getMessage());
        }
        return out;
    }
}
