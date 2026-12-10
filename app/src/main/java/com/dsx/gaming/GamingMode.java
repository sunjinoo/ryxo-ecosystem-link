package com.dsx.gaming;

import com.dsx.core.Log;
import com.dsx.core.Notifications;
import com.dsx.core.PlatformInfo;
import com.dsx.core.Settings;
import oshi.SystemInfo;
import oshi.software.os.OSProcess;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Gaming mode: detection, per-game profiles, and a safe way to close user-chosen applications.
 * It never touches system, security, driver, audio, input or accessibility processes, never force-kills,
 * and never interacts with anti-cheat. Every refusal is reported to the user.
 */
public final class GamingMode {
    private final Settings settings;
    private final Notifications notifications;
    private final GameDetector detector = new GameDetector();
    private final SystemInfo si = new SystemInfo();
    private final List<Consumer<Boolean>> listeners = new ArrayList<>();

    private static final String[] DENY = {
            "system", "registry", "smss", "csrss", "wininit", "winlogon", "services",
            "lsass", "svchost", "dwm", "explorer", "fontdrvhost", "ctfmon", "sihost", "taskhostw", "runtimebroker",
            "msmpeng", "nissrv", "securityhealth", "windefend", "mpcmdrun", "avast", "avg", "kaspersky", "bitdefender",
            "eset", "norton", "mcafee", "malwarebytes", "sophos", "crowdstrike", "sentinel", "carbonblack",
            "audiodg", "rpcss", "spoolsv", "searchindexer", "dllhost", "wmiprvse", "trustedinstaller",
            "easyanticheat", "battleye", "vgc", "vanguard", "anticheat",
            "riotclientservices", "nvidia", "amd", "igfx", "realtek", "synaptics", "narrator", "magnify",
            "osk", "utilman", "sethc", "java",
            // accessibility buses and session plumbing: never closable, they are not the user's applications
            "at-spi", "atspi", "dbus-daemon", "dbus-broker", "pipewire", "wireplumber", "pulseaudio",
            "gnome-shell", "plasmashell", "xfwm", "kwin", "mutter", "xorg", "xwayland", "gdm", "lightdm", "sshd",
            "systemd", "cron", "chronyd", "networkmanager", "upower", "colord", "accounts-daemon"
    };

    private boolean active;
    private String activeGame = "";
    private final Map<Integer, Integer> priorityBefore = new LinkedHashMap<>();
    private final List<String> lastAggressive = new ArrayList<>();
    private final List<Consumer<String>> gameStart = new java.util.concurrent.CopyOnWriteArrayList<>();

    public GamingMode(Settings settings, Notifications notifications) {
        this.settings = settings;
        this.notifications = notifications;
    }

    public void onChange(Consumer<Boolean> c) { listeners.add(c); }

    /** Called with the game's name when a session starts, so the overlay can take that game's own profile. */
    public void onGameStart(Consumer<String> c) { gameStart.add(c); }

    public boolean active() { return active; }

    public String activeGame() { return activeGame; }

    public GameDetector.Detection detect() { return detector.detect(); }

    public void activate(String reason, String game) {
        activate(reason, game, -1);
    }

    public void activate(String reason, String game, int gamePid) {
        if (active) return;
        active = true;
        activeGame = game == null ? "" : game;
        settings.set("gaming.mode", true);
        settings.set("gaming.activeGame", activeGame);
        settings.save();
        Log.info("gaming mode ON (" + reason + ") game=" + activeGame);
        notifications.success("Gaming mode on", reason + (activeGame.isBlank() ? "" : " - " + activeGame));
        for (Consumer<Boolean> c : listeners) {
            try { c.accept(true); } catch (Exception ignored) { }
        }
        // the monitoring overlay takes this game's own profile here, before the aggressive pass changes anything,
        // so what the player sees over the game is what that game's profile asked for
        for (Consumer<String> c : gameStart) {
            try { c.accept(activeGame); } catch (Exception ignored) { }
        }
        if (settings.getBool("gaming.aggressive", true)) {
            AggressiveReport rep = startAggressive(activeGame, gamePid, whitelist(),
                    settings.getBool("gaming.raisePriority", true),
                    settings.getBool("gaming.freeMemory", true));
            Log.info("aggressive start: " + rep.text().replace('\n', ' '));
        }
    }

    /** Raises a game's priority after the fact, e.g. once a launched game's process appears. */
    public AggressiveReport applyPriority(int pid, boolean high) {
        AggressiveReport r = new AggressiveReport();
        if (pid <= 0) {
            r.lines.add("No game process found, so its priority was not changed.");
        } else {
            int before = ProcessPriority.niceOf(pid);
            ProcessPriority.Change c = ProcessPriority.raise(pid, high);
            if (c.applied && before != Integer.MIN_VALUE) priorityBefore.put(pid, before);
            r.lines.add(c.report);
        }
        lastAggressive.clear();
        lastAggressive.addAll(r.lines);
        return r;
    }

    public void deactivate(String reason) {
        if (!active) return;
        active = false;
        String game = activeGame;
        activeGame = "";
        settings.set("gaming.mode", false);
        settings.set("gaming.activeGame", "");
        settings.save();
        Log.info("gaming mode OFF (" + reason + ") was=" + game);
        notifications.info("Gaming mode off", reason + ". Settings changed by the mode have been restored.");
        for (Consumer<Boolean> c : listeners) {
            try { c.accept(false); } catch (Exception ignored) { }
        }
        endAggressive();
        if (settings.getBool("gaming.restoreClosed", true) && !pendingRestore().isEmpty()) {
            List<String> lines = restoreClosed();
            notifications.info("Applications restored", lines.isEmpty() ? "Nothing to restore." : String.join(" ", lines));
            for (String l : lines) Log.info("restore: " + l);
        }
    }

    public boolean denied(String processName) {
        if (processName == null) return true;
        String n = processName.toLowerCase(Locale.ROOT).replace(".exe", "");
        for (String d : DENY) if (n.contains(d)) return true;
        return false;
    }

    public List<String> whitelist() {
        List<String> out = new ArrayList<>();
        for (Object o : settings.getList("gaming.whitelist")) out.add(String.valueOf(o));
        return out;
    }

    public void setWhitelist(List<String> list) {
        settings.set("gaming.whitelist", new ArrayList<Object>(list));
        settings.save();
    }

    /** An application this app closed, kept exactly as it was so it can be started again the same way. */
    public static final class ClosedApp {
        public String name = "";
        public String command = "";
        public List<String> argv = new ArrayList<>();
        public String commandLine = "";
        public long closedAt;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", name);
            m.put("command", command);
            m.put("argv", new ArrayList<Object>(argv));
            m.put("commandLine", commandLine);
            m.put("closedAt", closedAt);
            return m;
        }

        @SuppressWarnings("unchecked")
        public static ClosedApp fromMap(Map<String, Object> m) {
            ClosedApp c = new ClosedApp();
            c.name = m.get("name") == null ? "" : String.valueOf(m.get("name"));
            c.command = m.get("command") == null ? "" : String.valueOf(m.get("command"));
            Object a = m.get("argv");
            if (a instanceof List) for (Object o : (List<Object>) a) if (o != null) c.argv.add(String.valueOf(o));
            c.commandLine = m.get("commandLine") == null ? "" : String.valueOf(m.get("commandLine"));
            Object t = m.get("closedAt");
            c.closedAt = t instanceof Number ? ((Number) t).longValue() : 0L;
            return c;
        }
    }

    /** Everything this app closed and has not yet started again. */
    @SuppressWarnings("unchecked")
    public List<ClosedApp> pendingRestore() {
        List<ClosedApp> out = new ArrayList<>();
        for (Object o : settings.getList("gaming.pendingRestore")) {
            if (o instanceof Map) out.add(ClosedApp.fromMap((Map<String, Object>) o));
        }
        return out;
    }

    private void savePending(List<ClosedApp> list) {
        List<Object> raw = new ArrayList<>();
        for (ClosedApp c : list) raw.add(c.toMap());
        settings.set("gaming.pendingRestore", raw);
        settings.save();
    }

    /** Remembers how a process was started, before it is asked to close. */
    public ClosedApp capture(AppInfo app) {
        ClosedApp c = new ClosedApp();
        c.name = app.name;
        c.closedAt = System.currentTimeMillis();
        Optional<ProcessHandle> h = ProcessHandle.of(app.pid);
        if (h.isPresent()) {
            ProcessHandle.Info info = h.get().info();
            c.command = info.command().orElse("");
            info.arguments().ifPresent(a -> { for (String s : a) c.argv.add(s); });
            c.commandLine = info.commandLine().orElse("");
        }
        if (c.command.isBlank()) c.command = app.name;
        List<ClosedApp> pending = pendingRestore();
        pending.add(c);
        savePending(pending);
        Log.info("captured for restore: " + c.commandLine + " argv=" + c.argv.size());
        return c;
    }

    /**
     * Starts everything that was closed again, the same executable with the same arguments, and says exactly
     * what came back and what did not. Window position and in-app state are not restorable through any API this
     * app can use, and the report says so instead of implying a full session restore.
     */
    public List<String> restoreClosed() {
        List<String> lines = new ArrayList<>();
        List<ClosedApp> pending = pendingRestore();
        if (pending.isEmpty()) {
            lines.add("Nothing was closed, so there is nothing to bring back.");
            return lines;
        }
        List<ClosedApp> stillClosed = new ArrayList<>();
        for (ClosedApp c : pending) {
            if (c.command.isBlank()) { stillClosed.add(c); lines.add(c.name + ": no recorded command, cannot start it again."); continue; }
            List<String> cmd = new ArrayList<>();
            cmd.add(c.command);
            cmd.addAll(c.argv);
            try {
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectErrorStream(true);
                Process p = pb.start();
                lines.add(c.name + ": started again (pid " + p.pid() + ") with the same " + c.argv.size() + " argument(s).");
                Log.info("restored " + c.name + " pid=" + p.pid());
            } catch (Exception e) {
                stillClosed.add(c);
                lines.add(c.name + ": could not be started again - " + Log.describe(e));
                Log.warn("restore failed for " + c.name + ": " + Log.describe(e));
            }
        }
        savePending(stillClosed);
        if (!pending.isEmpty()) {
            lines.add("Window position and whatever was open inside each application are not restored: no API this app can use "
                    + "puts another program's windows back where they were. The applications themselves are back.");
        }
        return lines;
    }

    public static final class AppInfo {
        public final String name;
        public final int pid;
        public AppInfo(String name, int pid) { this.name = name; this.pid = pid; }
    }

    public List<AppInfo> closableProcesses() {
        List<AppInfo> out = new ArrayList<>();
        int self = (int) ProcessHandle.current().pid();
        try {
            for (OSProcess p : si.getOperatingSystem().getProcesses()) {
                String n = p.getName();
                if (n == null || n.isBlank()) continue;
                if (p.getProcessID() == self) continue;
                if (denied(n)) continue;
                out.add(new AppInfo(n, p.getProcessID()));
            }
        } catch (Exception e) {
            Log.warn("process listing failed: " + Log.describe(e));
        }
        out.sort(Comparator.comparing(a -> a.name.toLowerCase(Locale.ROOT)));
        return out;
    }

    /** Graceful close only: taskkill without /F on Windows, SIGTERM elsewhere. Never a force kill. */
    public boolean closeGracefully(AppInfo app, StringBuilder report) {
        if (denied(app.name)) {
            report.append("Refused: ").append(app.name).append(" is on the protected list.");
            return false;
        }
        capture(app);
        try {
            Process p;
            if (PlatformInfo.WINDOWS) {
                p = new ProcessBuilder("taskkill", "/PID", String.valueOf(app.pid)).redirectErrorStream(true).start();
            } else {
                p = new ProcessBuilder("kill", "-TERM", String.valueOf(app.pid)).redirectErrorStream(true).start();
            }
            String out;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                StringBuilder b = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) b.append(line).append(' ');
                out = b.toString().trim();
            }
            boolean done = p.waitFor(10, TimeUnit.SECONDS);
            boolean ok = done && p.exitValue() == 0;
            report.append(app.name).append(" (").append(app.pid).append("): ").append(ok ? "closed" : "could not close - " + out);
            Log.info("graceful close " + app.name + " -> " + ok + " " + out);
            return ok;
        } catch (Exception e) {
            report.append(app.name).append(": ").append(Log.describe(e));
            return false;
        }
    }

    /** What the aggressive start really did, line by line. */
    public List<String> lastAggressiveReport() { return new ArrayList<>(lastAggressive); }

    public static final class AggressiveReport {
        public final List<String> lines = new ArrayList<>();
        public String text() { return String.join("\n", lines); }
    }

    /** The pid of a running process by executable name, or -1. */
    public int pidOf(String processName) {
        if (processName == null || processName.isBlank()) return -1;
        String want = processName.toLowerCase(Locale.ROOT);
        int dot = want.lastIndexOf('.');
        if (dot > 0) want = want.substring(0, dot);
        try {
            for (OSProcess p : si.getOperatingSystem().getProcesses()) {
                String n = p.getName();
                if (n == null) continue;
                String m = n.toLowerCase(Locale.ROOT);
                int d2 = m.lastIndexOf('.');
                if (d2 > 0) m = m.substring(0, d2);
                if (m.equals(want)) return p.getProcessID();
            }
        } catch (Exception e) {
            Log.warn("process lookup failed: " + Log.describe(e));
        }
        return -1;
    }

    /**
     * The aggressive part of gaming mode: close only the applications the user put on his own list, raise the
     * game's priority, and release what can honestly be released. Every step reports what really happened, and
     * everything it changed is recorded so it can be put back.
     */
    public AggressiveReport startAggressive(String game, int gamePid, List<String> approvedToClose,
                                            boolean raisePriority, boolean freeMemory) {
        AggressiveReport r = new AggressiveReport();
        priorityBefore.clear();
        r.lines.add("Gaming mode for " + (game == null || game.isBlank() ? "this session" : game) + ".");

        if (approvedToClose != null && !approvedToClose.isEmpty()) {
            for (String name : approvedToClose) {
                int pid = pidOf(name);
                if (pid < 0) { r.lines.add(name + ": not running, nothing to close."); continue; }
                if (denied(name)) { r.lines.add(name + ": refused, it is on the protected list."); continue; }
                StringBuilder rep = new StringBuilder();
                boolean ok = closeGracefully(new AppInfo(name, pid), rep);
                r.lines.add(rep.toString());
            }
        } else {
            r.lines.add("No applications on your close list, so nothing was closed.");
        }

        if (raisePriority) {
            if (gamePid <= 0) {
                r.lines.add("No game process to raise. Start the game from the library, or let detection find it, and the priority is applied then.");
            } else {
                int before = ProcessPriority.niceOf(gamePid);
                ProcessPriority.Change c = ProcessPriority.raise(gamePid, true);
                if (c.applied && before != Integer.MIN_VALUE) priorityBefore.put(gamePid, before);
                r.lines.add(c.report);
            }
        } else {
            r.lines.add("Priority raising is switched off in your profile.");
        }

        if (freeMemory) {
            Runtime rt = Runtime.getRuntime();
            long before = rt.totalMemory() - rt.freeMemory();
            System.gc();
            long after = rt.totalMemory() - rt.freeMemory();
            r.lines.add("This app's own memory: " + mb(before) + " MB before, " + mb(after) + " MB after collecting garbage.");
            r.lines.add("Operating-system page cache is not dropped: that needs root (writing to /proc/sys/vm/drop_caches), "
                    + "and dropping it can slow the game's first load instead of helping it. Not attempted.");
        }

        lastAggressive.clear();
        lastAggressive.addAll(r.lines);
        Log.info("aggressive gaming start: " + r.text().replace('\n', ' '));
        return r;
    }

    /** Puts back everything the aggressive start changed. */
    public AggressiveReport endAggressive() {
        AggressiveReport r = new AggressiveReport();
        if (priorityBefore.isEmpty()) {
            r.lines.add("Nothing to restore: no process priority was changed.");
        } else {
            for (Map.Entry<Integer, Integer> e : priorityBefore.entrySet()) {
                r.lines.add(ProcessPriority.restore(e.getKey(), e.getValue()).report);
            }
            priorityBefore.clear();
        }
        lastAggressive.clear();
        lastAggressive.addAll(r.lines);
        return r;
    }

    private static String mb(long bytes) { return String.valueOf(Math.round(bytes / 1048576.0)); }

    public Map<String, Object> profileFor(String game) {
        return settings.getMap("gaming.profiles." + (game == null || game.isBlank() ? "default" : game.replace('.', '_')));
    }

    public void saveProfile(String game, Map<String, Object> profile) {
        settings.set("gaming.profiles." + (game == null || game.isBlank() ? "default" : game.replace('.', '_')), profile);
        settings.save();
    }
}
