package com.dsx.desktop;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A real external media session: the player that is running on this machine, asked for its own state.
 *
 * Nothing here plays or stores audio itself and nothing touches a media file. It reads what the player reports
 * (MPRIS over D-Bus on Linux, the system media transport controls on Windows, the player's own AppleScript
 * interface on macOS) and sends the same player its play, next and previous commands. When no player is running,
 * {@link #snapshot()} says so in words instead of showing an empty track or a placeholder.
 */
public final class MediaSession {

    /** What the player reports right now. Every field is empty or -1 when the player does not expose it. */
    public static final class Now {
        public final boolean available;
        public final String reason;
        public final String player;
        public final String title;
        public final String artist;
        public final String album;
        public final boolean playing;
        public final long positionMs;
        public final long lengthMs;

        Now(boolean available, String reason, String player, String title, String artist, String album,
            boolean playing, long positionMs, long lengthMs) {
            this.available = available;
            this.reason = reason == null ? "" : reason;
            this.player = player == null ? "" : player;
            this.title = title == null ? "" : title;
            this.artist = artist == null ? "" : artist;
            this.album = album == null ? "" : album;
            this.playing = playing;
            this.positionMs = positionMs;
            this.lengthMs = lengthMs;
        }

        static Now none(String reason) { return new Now(false, reason, "", "", "", "", false, -1, -1); }

        /** A state built by a test, so the widget's readout can be checked without a player running. */
        public static Now reading(boolean available, String reason, String player, String title, String artist,
                                  String album, boolean playing, long positionMs, long lengthMs) {
            return new Now(available, reason, player, title, artist, album, playing, positionMs, lengthMs);
        }

        /** The line the media widget shows: the track, or the reason there is none. */
        public String describe() {
            if (!available) return reason;
            if (title.isBlank()) return player + " is open but reports no track.";
            String who = artist.isBlank() ? "" : " - " + artist;
            return title + who + (playing ? "" : " (paused)");
        }

        /** m:ss for a duration, or the empty string when the player did not report one. */
        public static String clock(long ms) {
            if (ms < 0) return "";
            long total = Math.round(ms / 1000.0);
            return String.format(java.util.Locale.ROOT, "%d:%02d", total / 60, total % 60);
        }

        /**
         * The position and length as the player reports them: "1:12 / 3:45". A player that reports no length, such as
         * a live stream, gets the position and a plain statement that the length is unknown - never a made-up one.
         */
        public String progress() {
            if (!available) return "";
            if (positionMs < 0 && lengthMs <= 0) return "";
            String at = positionMs < 0 ? "" : clock(positionMs);
            if (lengthMs <= 0) {
                return at.isEmpty() ? "The player reports no length for this track."
                        : at + " - the player reports no length for this track.";
            }
            return (at.isEmpty() ? "" : at + " / ") + clock(lengthMs);
        }

        /** How far through the track, 0..1, or -1 when the player reports no length to measure it against. */
        public double fraction() {
            if (!available || lengthMs <= 0 || positionMs < 0) return -1;
            return Math.min(1.0, Math.max(0.0, (double) positionMs / (double) lengthMs));
        }

        /** The glyph the play button carries in this state. */
        public String playGlyph() { return playing ? "\u23F8" : "\u25B6"; }
    }

    private static final String BUS = "org.freedesktop.DBus";
    private static final Pattern MPRIS_NAME = Pattern.compile("org\\.mpris\\.MediaPlayer2\\.([A-Za-z0-9_.\\-]+)");
    /** A gdbus string, and a gdbus array of strings, which prints as `<['first', 'second']>`. */
    private static final Pattern STR = Pattern.compile("<\\[?'([^']*)'");
    private static final Pattern LONG = Pattern.compile("<(?:u?int(?:16|32|64)|x)?\\s*(-?\\d+)>");

    private final String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);

    /** The player to talk to, remembered between calls so a pause does not land on a different player. */
    private volatile String currentPlayer = "";

    public boolean available() { return snapshot().available; }

    public String mechanism() {
        if (os.contains("linux")) return "MPRIS";
        if (os.contains("win")) return "system media controls";
        if (os.contains("mac")) return "AppleScript";
        return com.dsx.sensors.Cause.of(com.dsx.sensors.Cause.NOTHING_RUNNING,
                "no media interface on this system");
    }

    /** Reads the live state of whichever supported player is running. */
    public Now snapshot() {
        if (os.contains("linux")) return linuxSnapshot();
        if (os.contains("win")) return windowsSnapshot();
        if (os.contains("mac")) return macSnapshot();
        return Now.none("This system has no media session interface this build can talk to.");
    }

    public boolean playPause() { return command("PlayPause"); }

    /** A real Play. MPRIS has one; the Windows and macOS paths only toggle, which is why media-play is published on Linux. */
    public boolean play() { return command("Play"); }

    /** A real Pause, on the same terms as play(). */
    public boolean pause() { return command("Pause"); }

    public boolean next() { return command("Next"); }

    public boolean previous() { return command("Previous"); }

    public boolean stop() { return command("Stop"); }

    // ------------------------------------------------------------------ Linux / MPRIS

    private Now linuxSnapshot() {
        if (!has("gdbus")) return Now.none("Media controls are unavailable here: the system tool that reports what is playing is not installed.");
        String names = run(List.of("gdbus", "call", "--session", "--dest", BUS, "--object-path", "/org/freedesktop/DBus",
                "--method", "org.freedesktop.DBus.ListNames"), 4000);
        if (names == null) {
            return Now.none("No D-Bus session bus is reachable, so no player can be asked for its state.");
        }
        List<String> players = new ArrayList<>();
        Matcher m = MPRIS_NAME.matcher(names);
        while (m.find()) {
            String name = m.group(1);
            if (!name.equals("players") && !players.contains(name)) players.add(name);
        }
        if (players.isEmpty()) {
            return Now.none("Nothing is playing. Start a track and it appears here.");
        }
        String player = players.contains(currentPlayer) ? currentPlayer : players.get(0);
        currentPlayer = player;
        String props = run(List.of("gdbus", "call", "--session", "--dest", "org.mpris.MediaPlayer2." + player,
                "--object-path", "/org/mpris/MediaPlayer2", "--method", "org.freedesktop.DBus.Properties.GetAll",
                "org.mpris.MediaPlayer2.Player"), 4000);
        if (props == null) {
            return Now.none("The player " + player + " is on the bus but did not answer.");
        }
        return parseMpris(props, player);
    }

    /**
     * Reads a player's GetAll reply. Kept separate from the D-Bus call so the parsing - including the microsecond
     * fields - can be checked against a real reply without a player running.
     */
    static Now parseMpris(String props, String player) {
        String status = between(props, "'PlaybackStatus': <'", "'>");
        String title = between(props, "'xesam:title': <'", "'>");
        String album = between(props, "'xesam:album': <'", "'>");
        String artist = "";
        int artists = props.indexOf("'xesam:artist': <[");
        if (artists >= 0) {
            Matcher am = STR.matcher(props.substring(artists));
            if (am.find()) artist = am.group(1);
        }
        // MPRIS reports both of these in microseconds; the widget counts in milliseconds.
        long position = number(props, "'Position': <");
        long length = number(props, "'mpris:length': <");
        if (position > 0) position /= 1000L;
        if (length > 0) length /= 1000L;
        return new Now(true, "", player, title, artist, album, "Playing".equals(status), position, length);
    }

    private boolean command(String method) {
        if (os.contains("linux")) {
            String player = currentPlayer;
            if (player.isBlank()) {
                Now now = linuxSnapshot();
                if (!now.available) return false;
                player = currentPlayer;
            }
            return run(List.of("gdbus", "call", "--session", "--dest", "org.mpris.MediaPlayer2." + player,
                    "--object-path", "/org/mpris/MediaPlayer2",
                    "--method", "org.mpris.MediaPlayer2.Player." + method), 4000) != null;
        }
        if (os.contains("win")) return windowsCommand(method);
        if (os.contains("mac")) return macCommand(method);
        return false;
    }

    // ------------------------------------------------------------------ Windows / SMTC

    private static final String PS_SESSION =
            "$ErrorActionPreference='Stop';"
            + "$m=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime];"
            + "$s=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync().GetAwaiter().GetResult();"
            + "$c=$s.GetCurrentSession();"
            + "if($c -eq $null){'none';exit 0};"
            + "$p=$c.TryGetMediaPropertiesAsync().GetAwaiter().GetResult();"
            + "$i=$c.GetPlaybackInfo();"
            + "'player='+$c.SourceAppUserModelId;"
            + "'title='+$p.Title;'artist='+$p.Artist;'album='+$p.AlbumTitle;"
            + "'playing='+$i.PlaybackStatus.ToString();"
            + "$t=$c.GetTimelineProperties();"
            + "'position='+[int]$t.Position.TotalMilliseconds;'length='+[int]$t.EndTime.TotalMilliseconds";

    private Now windowsSnapshot() {
        String ps = com.dsx.core.PowerShell.exe();
        if (ps == null) return Now.none("PowerShell is not installed on this system, so the system media session cannot be read.");
        String out = run(List.of(ps, "-NoProfile", "-NonInteractive", "-Command", PS_SESSION), 8000);
        if (out == null) return Now.none(com.dsx.i18n.T.t("The system media session did not answer."));
        if (out.trim().equals("none")) {
            return Now.none("Nothing is playing. Start a track and it appears here.");
        }
        String player = line(out, "player=");
        String title = line(out, "title=");
        if (player.isBlank() && title.isBlank()) {
            return Now.none("The system media session reported nothing readable.");
        }
        return new Now(true, "", player, title, line(out, "artist="), line(out, "album="),
                line(out, "playing=").toLowerCase(java.util.Locale.ROOT).contains("playing"),
                parseLong(line(out, "position=")), parseLong(line(out, "length=")));
    }

    private boolean windowsCommand(String method) {
        String call = switch (method) {
            case "Next" -> "TrySkipNextAsync";
            case "Previous" -> "TrySkipPreviousAsync";
            case "Stop" -> "TryStopAsync";
            default -> "TryTogglePlayPauseAsync";
        };
        String script = "$ErrorActionPreference='Stop';"
                + "$m=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime];"
                + "$s=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync().GetAwaiter().GetResult();"
                + "$c=$s.GetCurrentSession();if($c -eq $null){exit 1};"
                + "$r=$c." + call + "().GetAwaiter().GetResult();if($r){'ok'}else{'refused'}";
        String ps = com.dsx.core.PowerShell.exe();
        if (ps == null) return false;
        String out = run(List.of(ps, "-NoProfile", "-NonInteractive", "-Command", script), 8000);
        return out != null && out.trim().equals("ok");
    }

    // ------------------------------------------------------------------ macOS

    private Now macSnapshot() {
        if (!has("osascript")) return Now.none("osascript is not available, so no player can be asked for its state.");
        String script = "tell application \"System Events\" to get name of every process whose background only is false";
        String apps = run(List.of("osascript", "-e", script), 6000);
        if (apps == null) return Now.none("The system did not answer the AppleScript query.");
        String player = null;
        for (String candidate : new String[]{"Spotify", "Music"}) {
            if (apps.contains(candidate)) { player = candidate; break; }
        }
        if (player == null) {
            return Now.none("Nothing is playing. Start a track in Spotify or Music and it appears here.");
        }
        currentPlayer = player;
        String state = run(List.of("osascript", "-e",
                "tell application \"" + player + "\" to if it is running then get player state as string"), 6000);
        String track = run(List.of("osascript", "-e",
                "tell application \"" + player + "\" to if it is running then get name of current track"), 6000);
        String artist = run(List.of("osascript", "-e",
                "tell application \"" + player + "\" to if it is running then get artist of current track"), 6000);
        String album = run(List.of("osascript", "-e",
                "tell application \"" + player + "\" to if it is running then get album of current track"), 6000);
        if (track == null) return Now.none(player + " is open but did not report a track.");
        // Both players expose these in seconds; a stream that reports no duration leaves the length unknown.
        String posText = run(List.of("osascript", "-e",
                "tell application \"" + player + "\" to if it is running then get player position"), 6000);
        String lenText = run(List.of("osascript", "-e",
                "tell application \"" + player + "\" to if it is running then get duration of current track"), 6000);
        long position = -1, length = -1;
        try { if (posText != null && !posText.isBlank()) position = Math.round(Double.parseDouble(posText.trim().replace(',', '.')) * 1000); }
        catch (NumberFormatException ignored) { }
        try { if (lenText != null && !lenText.isBlank()) length = Math.round(Double.parseDouble(lenText.trim().replace(',', '.')) * 1000); }
        catch (NumberFormatException ignored) { }
        return new Now(true, "", player, track.trim(), artist == null ? "" : artist.trim(),
                album == null ? "" : album.trim(), state != null && state.contains("playing"), position, length);
    }

    private boolean macCommand(String method) {
        if (currentPlayer.isBlank()) {
            Now now = macSnapshot();
            if (!now.available) return false;
        }
        String verb = switch (method) {
            case "Next" -> "next track";
            case "Previous" -> "previous track";
            case "Stop" -> "stop";
            default -> "playpause";
        };
        return run(List.of("osascript", "-e",
                "tell application \"" + currentPlayer + "\" to " + verb), 6000) != null;
    }

    // ------------------------------------------------------------------ helpers

    private static boolean has(String binary) {
        String path = System.getenv("PATH");
        if (path == null) return false;
        for (String dir : path.split(File.pathSeparator)) {
            File f = new File(dir, binary);
            if (f.isFile() && f.canExecute()) return true;
        }
        return false;
    }

    private static String run(List<String> cmd, long timeoutMs) {
        Process p = null;
        try {
            p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            byte[] out = p.getInputStream().readAllBytes();
            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                return null;
            }
            if (p.exitValue() != 0) return null;
            return new String(out, StandardCharsets.UTF_8);
        } catch (Exception e) {
            if (p != null) p.destroyForcibly();
            return null;
        }
    }

    static String between(String haystack, String open, String close) {
        int i = haystack.indexOf(open);
        if (i < 0) return "";
        int j = haystack.indexOf(close, i + open.length());
        if (j < 0) return "";
        return haystack.substring(i + open.length(), j);
    }

    static long number(String haystack, String open) {
        int i = haystack.indexOf(open);
        if (i < 0) return -1;
        Matcher m = LONG.matcher(haystack.substring(i, Math.min(haystack.length(), i + 80)));
        if (!m.find()) return -1;
        try {
            return Long.parseLong(m.group(1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String line(String out, String prefix) {
        for (String l : out.split("\\R")) if (l.startsWith(prefix)) return l.substring(prefix.length()).trim();
        return "";
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return -1;
        }
    }
}
