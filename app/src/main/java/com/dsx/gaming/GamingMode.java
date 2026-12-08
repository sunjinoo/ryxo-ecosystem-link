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

    public GamingMode(Settings settings, Notifications notifications) {
        this.settings = settings;
        this.notifications = notifications;
    }

    public void onChange(Consumer<Boolean> c) { listeners.add(c); }

    public boolean active() { return active; }

    public String activeGame() { return activeGame; }

    public GameDetector.Detection detect() { return detector.detect(); }

    public void activate(String reason, String game) {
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

    public Map<String, Object> profileFor(String game) {
        return settings.getMap("gaming.profiles." + (game == null || game.isBlank() ? "default" : game.replace('.', '_')));
    }

    public void saveProfile(String game, Map<String, Object> profile) {
        settings.set("gaming.profiles." + (game == null || game.isBlank() ? "default" : game.replace('.', '_')), profile);
        settings.save();
    }
}
