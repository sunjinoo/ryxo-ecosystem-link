#!/usr/bin/env python3
"""A real MPRIS player for tests: the same D-Bus interface a music player exposes, on the session bus.

It reports one track and answers PlayPause, Next, Previous and Stop the way a player does, and writes each command it
receives to $FAKE_MPRIS_LOG so a test can see that the app's button actually reached the player.
"""
import os
import sys

import dbus
import dbus.service
from dbus.mainloop.glib import DBusGMainLoop
from gi.repository import GLib

LOG = os.environ.get("FAKE_MPRIS_LOG", "/tmp/fake-mpris.log")
STATE = {"playing": True, "position": 42_000_000, "length": 198_000_000, "title": "Says", "artist": "Nils Frahm"}


def note(line):
    with open(LOG, "a", encoding="utf-8") as f:
        f.write(line + "\n")


class Player(dbus.service.Object):
    def __init__(self, bus):
        super().__init__(bus, "/org/mpris/MediaPlayer2")

    # -- org.freedesktop.DBus.Properties
    @dbus.service.method("org.freedesktop.DBus.Properties", in_signature="ss", out_signature="v")
    def Get(self, interface, prop):
        return self._property(prop)

    @dbus.service.method("org.freedesktop.DBus.Properties", in_signature="s", out_signature="a{sv}")
    def GetAll(self, interface):
        return {name: self._property(name) for name in
                ("PlaybackStatus", "Metadata", "Position", "CanPlay", "CanPause", "CanGoNext", "CanGoPrevious")}

    def _property(self, prop):
        if prop == "PlaybackStatus":
            return dbus.String("Playing" if STATE["playing"] else "Paused")
        if prop == "Position":
            return dbus.Int64(STATE["position"])
        if prop == "Metadata":
            return dbus.Dictionary({
                "xesam:title": dbus.String(STATE["title"]),
                "xesam:artist": dbus.Array([dbus.String(STATE["artist"])], signature="s"),
                "xesam:album": dbus.String("All Melody"),
                "mpris:length": dbus.Int64(STATE["length"]),
            }, signature="sv")
        if prop in ("CanPlay", "CanPause", "CanGoNext", "CanGoPrevious"):
            return dbus.Boolean(True)
        raise dbus.exceptions.DBusException("org.freedesktop.DBus.Error.InvalidArgs", "no property " + prop)

    # -- org.mpris.MediaPlayer2.Player
    @dbus.service.method("org.mpris.MediaPlayer2.Player", in_signature="", out_signature="")
    def PlayPause(self):
        STATE["playing"] = not STATE["playing"]
        note("PlayPause -> " + ("Playing" if STATE["playing"] else "Paused"))

    @dbus.service.method("org.mpris.MediaPlayer2.Player", in_signature="", out_signature="")
    def Play(self):
        STATE["playing"] = True
        note("Play")

    @dbus.service.method("org.mpris.MediaPlayer2.Player", in_signature="", out_signature="")
    def Pause(self):
        STATE["playing"] = False
        note("Pause")

    @dbus.service.method("org.mpris.MediaPlayer2.Player", in_signature="", out_signature="")
    def Next(self):
        note("Next")

    @dbus.service.method("org.mpris.MediaPlayer2.Player", in_signature="", out_signature="")
    def Previous(self):
        note("Previous")

    @dbus.service.method("org.mpris.MediaPlayer2.Player", in_signature="", out_signature="")
    def Stop(self):
        STATE["playing"] = False
        note("Stop")


def main():
    DBusGMainLoop(set_as_default=True)
    bus = dbus.SessionBus()
    # Both of these have to stay referenced: a collected BusName releases the well-known name on the bus.
    name = dbus.service.BusName("org.mpris.MediaPlayer2.fake", bus)
    player = Player(bus)
    note("player up")
    loop = GLib.MainLoop()
    loop.run()
    return name, player


if __name__ == "__main__":
    sys.exit(main())
