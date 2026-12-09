package com.dsx.tools;

import com.dsx.gaming.InstalledGames;

import java.nio.file.Files;
import java.nio.file.Path;

/** Headless proof that game detection reads what the launchers wrote and never invents a game. */
public final class InstalledGamesTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("ryxo-games");

        // ---- a Steam installation with two libraries, one game in each, and one manifest that is junk
        Path steam = Files.createDirectories(root.resolve("steam"));
        Path lib2 = Files.createDirectories(root.resolve("steam-library-2"));
        Files.createDirectories(steam.resolve("steamapps"));
        Files.writeString(steam.resolve("steamapps").resolve("libraryfolders.vdf"),
                "\"libraryfolders\"\n{\n  \"0\"\n  {\n    \"path\"    \"" + steam.toString().replace("\\", "\\\\") + "\"\n  }\n"
                        + "  \"1\"\n  {\n    \"path\"    \"" + lib2.toString().replace("\\", "\\\\") + "\"\n  }\n}\n");
        Path common = Files.createDirectories(steam.resolve("steamapps").resolve("common").resolve("HalfLife"));
        Files.writeString(common.resolve("hl.exe"), "not really a game");
        Files.writeString(steam.resolve("steamapps").resolve("appmanifest_70.acf"),
                "\"AppState\"\n{\n  \"appid\"  \"70\"\n  \"name\"  \"Half-Life\"\n  \"installdir\"  \"HalfLife\"\n}\n");
        Files.writeString(steam.resolve("steamapps").resolve("appmanifest_999.acf"), "this file is not a manifest\n");

        Path lib2apps = Files.createDirectories(lib2.resolve("steamapps"));
        Path portal = Files.createDirectories(lib2apps.resolve("common").resolve("Portal"));
        Files.writeString(portal.resolve("portal.exe"), "x");
        Files.writeString(portal.resolve("unins000.exe"), "x");
        Files.writeString(lib2apps.resolve("appmanifest_400.acf"),
                "\"AppState\"\n{\n  \"appid\"  \"400\"\n  \"name\"  \"Portal\"\n  \"installdir\"  \"Portal\"\n}\n");

        InstalledGames.Report steamOnly = new InstalledGames.Report();
        InstalledGames.readSteam(steam, steamOnly);
        failures += check("a game in the main library is found", steamOnly.candidates.stream().anyMatch(c -> c.name.equals("Half-Life")));
        failures += check("a game in a second library is found through libraryfolders.vdf",
                steamOnly.candidates.stream().anyMatch(c -> c.name.equals("Portal")));
        failures += check("a manifest that is not a manifest is skipped instead of inventing a game",
                steamOnly.candidates.size() == 2);
        failures += check("the launcher is named", steamOnly.candidates.stream().allMatch(c -> c.launcher.equals("Steam")));
        failures += check("the file the entry came from is kept as evidence",
                steamOnly.candidates.stream().allMatch(c -> !c.evidence.isEmpty()));
        failures += check("an executable found next to the game is offered, and uninstallers are not",
                steamOnly.candidates.stream().filter(c -> c.name.equals("Portal"))
                        .allMatch(c -> c.executablesFound.equals(java.util.List.of("portal.exe"))));

        // ---- an Epic manifest, which names the executable itself
        Path epic = Files.createDirectories(root.resolve("epic"));
        Files.writeString(epic.resolve("Fortnite.item"),
                "{\n \"DisplayName\": \"Fortnite\",\n \"InstallLocation\": \"" + root.resolve("fortnite").toString().replace("\\", "\\\\")
                        + "\",\n \"LaunchExecutable\": \"FortniteLauncher.exe\"\n}\n");
        Files.writeString(epic.resolve("broken.item"), "{ not json at all ");
        InstalledGames.Report epicOnly = new InstalledGames.Report();
        InstalledGames.readEpic(epic, epicOnly);
        failures += check("an Epic game is found with the executable the manifest names",
                epicOnly.candidates.size() == 1
                        && epicOnly.candidates.get(0).executable.equals("FortniteLauncher.exe")
                        && epicOnly.candidates.get(0).launcher.equals("Epic"));
        failures += check("a broken Epic manifest is skipped, not guessed at", epicOnly.candidates.size() == 1);

        // ---- a GOG game folder, with the info file Galaxy writes beside the game
        Path gogRoot = Files.createDirectories(root.resolve("gog-games"));
        Path witcher = Files.createDirectories(gogRoot.resolve("The Witcher 3"));
        Files.writeString(witcher.resolve("witcher3.exe"), "x");
        Files.writeString(witcher.resolve("goggame-1207664643.info"),
                "{\n \"gameId\": \"1207664643\",\n \"rootGameId\": \"1207664643\",\n"
                        + " \"name\": \"The Witcher 3: Wild Hunt\",\n"
                        + " \"playTasks\": [ { \"category\": \"game\", \"path\": \"witcher3.exe\", \"type\": \"FileTask\" } ]\n}\n");
        Files.createDirectories(gogRoot.resolve("not-a-game"));
        InstalledGames.Report gog = new InstalledGames.Report();
        InstalledGames.readGog(gogRoot, gog);
        failures += check("a GOG game is found from its goggame info file, with the executable its play task names",
                gog.candidates.size() == 1
                        && gog.candidates.get(0).name.equals("The Witcher 3: Wild Hunt")
                        && gog.candidates.get(0).launcher.equals("GOG")
                        && "witcher3.exe".equals(gog.candidates.get(0).executable));
        failures += check("a GOG folder with no info file is skipped instead of being named as a game",
                gog.candidates.size() == 1);

        // ---- Heroic's GOG library, which is how GOG games exist on a machine without Galaxy
        Path heroic = root.resolve("gog_library.json");
        Files.writeString(heroic, "{\"games\":[{\"app_name\":\"1207658924\",\"title\":\"Disco Elysium\","
                + "\"install\":{\"install_path\":\"" + root.resolve("disco").toString().replace("\\", "\\\\")
                + "\",\"executable\":\"disco.exe\"}}]}");
        InstalledGames.Report heroicReport = new InstalledGames.Report();
        InstalledGames.readGogHeroic(heroic, heroicReport);
        failures += check("a GOG game in Heroic's library is found with Galaxy not installed",
                heroicReport.candidates.size() == 1
                        && heroicReport.candidates.get(0).name.equals("Disco Elysium")
                        && heroicReport.candidates.get(0).launcher.equals("GOG"));

        // ---- nothing is added to a library by scanning
        failures += check("scanning only returns candidates; it does not write a library",
                !Files.exists(root.resolve("library.json")));

        // ---- a machine with no launchers says so instead of returning an empty silent list
        InstalledGames.Report real = InstalledGames.scan();
        failures += check("a scan on this machine names what it could not read",
                !real.notRead.isEmpty() || !real.candidates.isEmpty());

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
