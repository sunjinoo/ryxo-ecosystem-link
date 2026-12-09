# The media widget: what it reads, what it sends, and how it was proved

Spec points 1 and 2 of the publisher's widget list: a widget that reflects and controls the real running thing, and a
media widget that shows the track's length.

## What was wrong before

`MediaSession` already read the running player and sent it commands, and the desktop tile already had three buttons.
Four things were not true:

- The card showed no position and no length. The player reports both; the card did not read them.
- The play button always drew the play glyph, including while the track was playing.
- The three buttons were live with no player on the machine: clicking them changed nothing.
- The artist was read with a pattern that only matched a bare gdbus string, so the artist field came back holding the
  track title. On a real player the card read "Says - Says".
- MPRIS reports `Position` in microseconds, and the reader divided `mpris:length` but not `Position`, so a position
  would have been a thousand times too large.

The Widget Studio refused to add the media widget at all (`functional = false`), on the grounds that there is no
portable API for the OS media session. There is: MPRIS on Linux, the system media transport controls on Windows and
the player's AppleScript interface on macOS, all three already implemented in `MediaSession`.

## What it does now

- The desktop media card shows the track, `position / length` from the player, a progress bar at the player's own
  position, and play/pause, previous and next. The play glyph follows the player's state.
- A player that reports no length (a live stream) gets the position and the words "the player reports no length for
  this track" instead of a made-up length, and no bar.
- With no player running, the card says so and the three buttons are disabled rather than offered.
- A command that the player refuses prints "The player did not accept that command." on the card.
- The Widget Studio's Now playing widget can be added and shows the same readout with the same controls.
- The audio visualiser inside the card is absent when no audio is captured, rather than a flat line sitting in the
  middle of the card.

## How it was proved

`MediaTest` (in the self-test suite) checks the readout against a real gdbus `GetAll` reply, including the microsecond
fields, and the four states a card can be in: playing, paused, a stream with no length, and no player at all.

`tools/mediatest.sh` stands up a real MPRIS player (`tools/fake-mpris.py`) on a private session bus and runs the app's
own `MediaSession` against it:

    PASS  a player on the bus is found: Says - Nils Frahm
    PASS  the live card reads position and length -> 0:42 / 3:18
    PASS  the pause command reaches the player
    PASS  the player itself now reports paused
    PASS  the play command reaches the player
    --- what the player received:
    player up
    PlayPause -> Paused
    PlayPause -> Playing

The card itself, captured from the running application with the player on the bus (`-Ddsx.captureElements`,
`-Ddsx.captureScale=2`): `/downloads/elements3/desk-media-card.png`, 504x254. Contrast measured on the rendered
pixels against the card's own fill: caption 8.27:1, track title 16.37:1, position line 12.05:1, control glyphs
16.22:1, all over the 5.5:1 gate.

Status: the Linux half is TESTED HERE. The Windows (system media transport controls) and macOS (AppleScript) halves
are IMPLEMENTED NOT VERIFIED: neither can be run on this machine, and the macOS position and duration reads were added
in this pass and have never executed.

## Site

`desktop.html` and `desktop-ar.html`: the gallery now carries the media widget as its fifth card, with the real
capture. The widget-type line reads "Nine widget types in this build, eight of which read a real source" and the chips
add Now playing, because the media widget is no longer one of the two that cannot exist. The Arabic page still carried
the old "seventeen widget types" sentence (the earlier automated replacement had not matched), and both pages'
`description` and `og:description` still claimed seventeen types plus a notification centre and a visualiser that do
not exist in the build. All four are corrected, and the Arabic page's English description was Arabic and is now
English.

Still stale, not touched because it is outside the pages the gallery change covers: `desktop/index.html` and
`desktop/index-ar.html` still mention the notification centre and the visualiser.
