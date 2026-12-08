package com.dsx.gaming;

import com.dsx.core.Log;
import com.dsx.core.PlatformInfo;
import com.dsx.core.Settings;
import com.dsx.sensors.MangoHudProvider;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The game library: the games the user added himself, each with its own profile, and a launch that runs exactly
 * the executable he picked. Nothing here is discovered or invented - a game exists because it was added, and its
 * launch is reported honestly whether or not it started.
 */
public final class GameLibrary {
    private static final String KEY = "gaming.library";
    private final Settings settings;

    public GameLibrary(Settings settings) {
        this.settings = settings;
    }

    /** One game and the settings applied when it runs. */
    public static final class Game {
        public String id = "";
        public String name = "";
        public String exe = "";
        public String args = "";
        public boolean reduceEffects = true;
        public boolean hideWidgets = true;
        public boolean quiet = true;
        public boolean overlay = false;
        public List<String> closeOnStart = new ArrayList<>();

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("name", name);
            m.put("exe", exe);
            m.put("args", args);
            m.put("reduceEffects", reduceEffects);
            m.put("hideWidgets", hideWidgets);
            m.put("quiet", quiet);
            m.put("overlay", overlay);
            m.put("closeOnStart", new ArrayList<Object>(closeOnStart));
            return m;
        }

        @SuppressWarnings("unchecked")
        public static Game fromMap(Map<String, Object> m) {
            Game g = new Game();
            g.id = str(m.get("id"));
            g.name = str(m.get("name"));
            g.exe = str(m.get("exe"));
            g.args = str(m.get("args"));
            g.reduceEffects = bool(m.get("reduceEffects"), true);
            g.hideWidgets = bool(m.get("hideWidgets"), true);
            g.quiet = bool(m.get("quiet"), true);
            g.overlay = bool(m.get("overlay"), false);
            Object close = m.get("closeOnStart");
            if (close instanceof List) for (Object o : (List<Object>) close) if (o != null) g.closeOnStart.add(String.valueOf(o));
            return g;
        }

        private static String str(Object o) { return o == null ? "" : String.valueOf(o); }

        private static boolean bool(Object o, boolean def) {
            if (o instanceof Boolean) return (Boolean) o;
            if (o instanceof String) return Boolean.parseBoolean((String) o);
            return def;
        }

        /** The executable's file name without its extension: what a process list will show. */
        public String processName() {
            String base = exe == null ? "" : new File(exe).getName();
            int dot = base.lastIndexOf('.');
            if (dot > 0) base = base.substring(0, dot);
            return base.toLowerCase(Locale.ROOT);
        }
    }

    @SuppressWarnings("unchecked")
    public List<Game> list() {
        List<Game> out = new ArrayList<>();
        for (Object o : settings.getList(KEY)) {
            if (o instanceof Map) out.add(Game.fromMap((Map<String, Object>) o));
        }
        return out;
    }

    public Game get(String id) {
        if (id == null) return null;
        for (Game g : list()) if (g.id.equals(id)) return g;
        return null;
    }

    /** The library entry whose executable matches a detected process, or null. */
    public Game forProcess(String processName) {
        if (processName == null || processName.isBlank()) return null;
        String n = processName.toLowerCase(Locale.ROOT);
        int dot = n.lastIndexOf('.');
        if (dot > 0) n = n.substring(0, dot);
        for (Game g : list()) {
            if (g.processName().isEmpty()) continue;
            if (g.processName().equals(n) || n.contains(g.processName())) return g;
        }
        return null;
    }

    private void save(List<Game> games) {
        List<Object> raw = new ArrayList<>();
        for (Game g : games) raw.add(g.toMap());
        settings.set(KEY, raw);
        settings.save();
    }

    public Game add(String name, String exe, String args) {
        Game g = new Game();
        g.name = name == null ? "" : name.trim();
        g.exe = exe == null ? "" : exe.trim();
        g.args = args == null ? "" : args.trim();
        if (g.name.isEmpty()) g.name = g.exe.isEmpty() ? "Untitled game" : new File(g.exe).getName();
        g.id = "game-" + System.currentTimeMillis() + "-" + Integer.toHexString(g.name.hashCode() & 0xffff);
        List<Game> games = list();
        games.add(g);
        save(games);
        Log.info("game added to library: " + g.name + " (" + g.exe + ")");
        return g;
    }

    public void update(Game game) {
        List<Game> games = list();
        for (int i = 0; i < games.size(); i++) {
            if (games.get(i).id.equals(game.id)) { games.set(i, game); save(games); return; }
        }
    }

    public boolean remove(String id) {
        List<Game> games = list();
        for (int i = 0; i < games.size(); i++) {
            if (games.get(i).id.equals(id)) { games.remove(i); save(games); return true; }
        }
        return false;
    }

    /** The profile this game applies, in the shape the rest of the app already reads. */
    public Map<String, Object> profile(Game g) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("reduceEffects", g.reduceEffects);
        m.put("hideWidgets", g.hideWidgets);
        m.put("quiet", g.quiet);
        m.put("overlay", g.overlay);
        m.put("closeOnStart", new ArrayList<Object>(g.closeOnStart));
        return m;
    }

    /**
     * Arms a real frame counter for this launch, or says plainly that there is none.
     *
     * <p>MangoHud writes one line per presented frame while the game runs, and {@link MangoHudProvider} reads that
     * log back. Nothing is injected into the game and no number is estimated: if MangoHud is not installed, the
     * launch report says the frame rate will not be measured and the interface repeats it.
     */
    private String armFrameLog(ProcessBuilder pb, Game g) {
        if (!PlatformInfo.LINUX) return "";
        if (!MangoHudProvider.mangohudInstalled()) {
            return "Frame rate will not be measured: MangoHud is not installed on this machine, so nothing here can "
                    + "count the game's frames.";
        }
        try {
            java.nio.file.Path log = MangoHudProvider.newLogFile(g.name);
            pb.environment().put("MANGOHUD", "1");
            pb.environment().put("MANGOHUD_CONFIG", "output_file=" + log + ",no_display");
            return "Frame rate will be read from " + log + " when this game renders through Vulkan or OpenGL with "
                    + "MangoHud's layer loaded.";
        } catch (Exception e) {
            return "Frame rate will not be measured: " + Log.describe(e);
        }
    }

    /**
     * Starts the executable the user chose, with the arguments he typed. Returns a plain report either way;
     * it never claims a launch that did not happen.
     */
    public String launch(Game g) {
        if (g == null) return "No game selected.";
        if (g.exe == null || g.exe.isBlank()) return "This entry has no executable path.";
        Path exe = Path.of(g.exe);
        if (!Files.exists(exe)) return "Not launched: " + exe + " does not exist.";
        if (Files.isDirectory(exe)) return "Not launched: " + exe + " is a folder, not an executable.";
        if (!Files.isExecutable(exe)) return "Not launched: " + exe + " is not marked executable on this system.";
        List<String> cmd = new ArrayList<>();
        cmd.add(exe.toString());
        for (String a : g.args.split("\\s+")) if (!a.isBlank()) cmd.add(a);
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            if (exe.getParent() != null) pb.directory(exe.getParent().toFile());
            pb.redirectErrorStream(true);
            String frameNote = armFrameLog(pb, g);
            Process p = pb.start();
            Log.info("launched " + g.name + " pid=" + p.pid());
            return "Launched " + g.name + " (pid " + p.pid() + "). " + frameNote;
        } catch (Exception e) {
            Log.warn("launch failed for " + g.name + ": " + Log.describe(e));
            return "Could not launch " + g.name + ": " + Log.describe(e);
        }
    }
}
