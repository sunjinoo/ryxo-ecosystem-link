package com.dsx.desktop;


/**
 * Headless proof of what the media widget shows and sends.
 *
 * The readout is checked against a player's own GetAll reply, including the microsecond fields, so the "0:42 / 3:18"
 * on the card is arithmetic on the player's numbers rather than a guess. With DSX_MEDIA_LIVE set the same checks run
 * against a real MPRIS player on the session bus, and the play button is pressed to see the player itself change.
 */
public final class MediaTest {

    private static int failures = 0;

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failures++;
    }

    private static void same(String what, String got, String want) {
        check(what + " -> " + (got.isEmpty() ? "(empty)" : got), got.equals(want));
    }

    /** A real gdbus reply, in the shape gdbus prints it: Position and mpris:length are microseconds. */
    private static final String REPLY = "({'CanGoNext': <true>, 'Metadata': <{'mpris:length': <int64 198000000>, "
            + "'xesam:album': <'All Melody'>, 'xesam:artist': <['Nils Frahm']>, 'xesam:title': <'Says'>}>, "
            + "'PlaybackStatus': <'Playing'>, 'Position': <int64 42123456>, 'Volume': <0.800000>},)";

    public static void main(String[] args) {
        same("0 ms", MediaSession.Now.clock(0), "0:00");
        same("42 s", MediaSession.Now.clock(42_000), "0:42");
        same("3 min 18 s", MediaSession.Now.clock(198_000), "3:18");
        same("an hour is minutes, not a new unit", MediaSession.Now.clock(3_723_000), "62:03");
        same("an unreported duration is empty, not 0:00", MediaSession.Now.clock(-1), "");

        MediaSession.Now playing = MediaSession.parseMpris(REPLY, "fake");
        same("the player's title", playing.title, "Says");
        same("the player's artist", playing.artist, "Nils Frahm");
        same("the player's album", playing.album, "All Melody");
        check("the player is reported as playing", playing.playing);
        check("position is milliseconds, not the microseconds the bus sent: " + playing.positionMs,
                playing.positionMs == 42_123);
        check("length is milliseconds, not the microseconds the bus sent: " + playing.lengthMs,
                playing.lengthMs == 198_000);
        same("the card reads position and length", playing.progress(), "0:42 / 3:18");
        check("the bar sits at the player's own position: " + playing.fraction(),
                Math.abs(playing.fraction() - 42_123.0 / 198_000.0) < 1e-9);
        same("the button offers pause while it plays", playing.playGlyph(), "\u23F8");

        MediaSession.Now paused = MediaSession.Now.reading(true, "", "fake", "Says", "Nils Frahm", "All Melody",
                false, 42_123, 198_000);
        same("the button offers play while it is paused", paused.playGlyph(), "\u25B6");
        same("a paused track says so", paused.describe(), "Says - Nils Frahm (paused)");

        MediaSession.Now stream = MediaSession.Now.reading(true, "", "radio", "Live at Ronn", "", "", true, 61_000, -1);
        same("a stream reports no length in words", stream.progress(),
                "1:01 - the player reports no length for this track.");
        check("a stream draws no progress bar: " + stream.fraction(), stream.fraction() < 0);
        same("a stream without a title fallback still describes itself", stream.describe(), "Live at Ronn");

        MediaSession.Now idle = MediaSession.Now.none("Nothing is playing. Start a track and it appears here.");
        same("with no player the card says why", idle.describe(),
                "Nothing is playing. Start a track and it appears here.");
        same("with no player there is no position line", idle.progress(), "");
        same("with no player the button is not pretending to be pause", idle.playGlyph(), "\u25B6");
        check("with no player the bar has nothing to show", idle.fraction() < 0);

        MediaSession.Now open = MediaSession.Now.reading(true, "", "Spotify", "", "", "", false, -1, -1);
        same("an open player with no track says so", open.describe(), "Spotify is open but reports no track.");

        if (System.getenv("DSX_MEDIA_LIVE") != null) live();
        else System.out.println("SKIP  the live bus checks (DSX_MEDIA_LIVE not set)");

        System.out.println(failures == 0 ? "MediaTest: all checks passed" : "MediaTest: " + failures + " failed");
        if (failures > 0) System.exit(1);
    }

    /** The same readout, but read from a player that is really on the session bus, and controlled through it. */
    private static void live() {
        MediaSession media = new MediaSession();
        MediaSession.Now first = media.snapshot();
        check("a player on the bus is found: " + first.describe(), first.available);
        same("the live player's title", first.title, "Says");
        check("the live player reports a length: " + first.lengthMs, first.lengthMs > 0);
        same("the live card reads position and length", first.progress(), "0:42 / 3:18");
        check("the live player starts out playing", first.playing);

        check("the pause command reaches the player", media.playPause());
        MediaSession.Now second = media.snapshot();
        check("the player itself now reports paused", !second.playing);
        same("the button follows the player", second.playGlyph(), "\u25B6");

        check("the play command reaches the player", media.playPause());
        check("the player itself is playing again", media.snapshot().playing);
    }
}
