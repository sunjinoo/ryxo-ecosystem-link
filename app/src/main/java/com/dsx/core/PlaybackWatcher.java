package com.dsx.core;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Watches for playback starting, with no window in front, and tells the application when it does.
 *
 * <p>On Linux it asks the session bus for an MPRIS player and reads that player's PlaybackStatus: the same
 * interface every media player on the desktop publishes. On Windows the equivalent is the system transport
 * information, which is not implemented here and is reported as unsupported rather than pretended. Polling is
 * deliberately slow: a status read every few seconds is enough to notice playback and costs nothing.
 */
public final class PlaybackWatcher {

    /** What the watcher reports. */
    public interface Listener {
        void playbackStarted(String player);
        void playbackStopped();
    }

    private final Listener listener;
    private volatile boolean running;
    private volatile boolean playing;
    private volatile String lastPlayer = "";
    private Thread thread;
    private int intervalMs = 2500;

    public PlaybackWatcher(Listener listener) {
        this.listener = listener;
    }

    public void setIntervalMs(int ms) { this.intervalMs = Math.max(500, ms); }

    public boolean playing() { return playing; }

    public String player() { return lastPlayer; }

    /** True when this platform can be watched at all, and says why not when it cannot. */
    public static boolean supported() {
        if (PlatformInfo.LINUX) return hasCommand("dbus-send");
        return false;
    }

    public static String supportNote() {
        if (PlatformInfo.LINUX) {
            return hasCommand("dbus-send")
                    ? "Playback is watched through the session bus, with no window open."
                    : "Playback watching needs the session bus tool dbus-send, which this system does not have.";
        }
        if (PlatformInfo.WINDOWS) return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NOT_IN_VERSION,
                "Playback watching on Windows is not implemented in this build.");
        return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.UNKNOWN,
                "Playback watching is not available on this platform.");
    }

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "ryxo-playback");
        thread.setDaemon(true);
        thread.start();
        Log.info("playback watcher started (" + supportNote() + ")");
    }

    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
    }

    private void loop() {
        boolean testMode = "1".equals(com.dsx.core.BuildFlags.testProperty("dsx.playbackTest", ""));
        int tick = 0;
        while (running) {
            try {
                Thread.sleep(intervalMs);
            } catch (InterruptedException e) {
                return;
            }
            boolean now;
            String who;
            if (testMode) {
                // wiring test: no player here, so the watcher is told playback started after a few ticks
                tick++;
                now = tick >= 2;
                who = "test";
            } else if (!supported()) {
                continue;
            } else {
                who = activePlayer();
                now = !who.isEmpty() && isPlaying(who);
            }
            if (now && !playing) {
                playing = true;
                lastPlayer = who;
                Log.info("playback started on " + who);
                try { listener.playbackStarted(who); } catch (RuntimeException e) { Log.error("playback listener failed", e); }
            } else if (!now && playing) {
                playing = false;
                Log.info("playback stopped");
                try { listener.playbackStopped(); } catch (RuntimeException e) { Log.error("playback listener failed", e); }
            }
        }
    }

    /** The name of a running MPRIS player on the session bus, or an empty string. */
    static String activePlayer() {
        String names = run("dbus-send", "--session", "--dest=org.freedesktop.DBus", "--print-reply",
                "/org/freedesktop/DBus", "org.freedesktop.DBus.ListNames");
        String best = "";
        for (String line : names.split("\n")) {
            int i = line.indexOf("org.mpris.MediaPlayer2.");
            if (i >= 0) {
                String name = line.substring(i).replaceAll("[\"\\s].*$", "").trim();
                if (!name.isEmpty()) { best = name; break; }
            }
        }
        return best;
    }

    static boolean isPlaying(String player) {
        String reply = run("dbus-send", "--session", "--print-reply", "--dest=" + player,
                "/org/mpris/MediaPlayer2", "org.freedesktop.DBus.Properties.Get",
                "string:org.mpris.MediaPlayer2.Player", "string:PlaybackStatus");
        return reply.contains("Playing");
    }

    private static String run(String... cmd) {
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly();
            return out.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean hasCommand(String name) {
        String path = System.getenv("PATH");
        if (path == null) return false;
        for (String dir : path.split(":")) {
            if (new java.io.File(dir, name).canExecute()) return true;
        }
        return false;
    }
}
