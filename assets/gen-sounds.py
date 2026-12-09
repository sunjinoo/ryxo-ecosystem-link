#!/usr/bin/env python3
"""Generates the sound packs the Theme Studio ships.

Each sound is synthesised here, sample by sample, so the packs are original: no audio file is downloaded or copied. A
pack is a folder of short WAVs plus a manifest naming the events it carries.

Run: python3 assets/gen-sounds.py
"""
import json
import math
import os
import struct
import wave

RATE = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "sounds")

# pack: (base frequency, waveform, decay, character)
PACKS = {
    "soft": (440.0, "sine", 9.0),
    "glass": (880.0, "sine", 14.0),
    "metal": (330.0, "square", 16.0),
}

EVENTS = {
    # event: (frequency ratio, seconds, second tone ratio or None)
    "open": (1.0, 0.16, 1.5),
    "close": (0.75, 0.14, None),
    "minimise": (0.6, 0.12, None),
    "error": (0.5, 0.22, 0.42),
    "notification": (1.25, 0.18, 1.0),
}


def tone(base, ratio, seconds, wave_kind, decay, second=None):
    n = int(RATE * seconds)
    out = []
    for i in range(n):
        t = i / RATE
        f = base * ratio
        if second is not None and i > n * 0.45:
            f = base * second
        phase = 2 * math.pi * f * t
        if wave_kind == "square":
            v = 1.0 if math.sin(phase) >= 0 else -1.0
            v *= 0.45
        else:
            v = math.sin(phase)
        # a short attack and an exponential decay, so nothing clicks and nothing rings on
        attack = min(1.0, i / (RATE * 0.004))
        env = attack * math.exp(-decay * t)
        out.append(v * env * 0.6)
    return out


def write_wav(path, samples):
    with wave.open(path, "w") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        frames = b"".join(struct.pack("<h", int(max(-1.0, min(1.0, s)) * 32767)) for s in samples)
        w.writeframes(frames)


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, (base, kind, decay) in PACKS.items():
        folder = os.path.join(OUT, name)
        os.makedirs(folder, exist_ok=True)
        events = {}
        for event, (ratio, seconds, second) in EVENTS.items():
            samples = tone(base, ratio, seconds, kind, decay, second)
            path = os.path.join(folder, event + ".wav")
            write_wav(path, samples)
            events[event] = {"file": event + ".wav", "seconds": round(len(samples) / RATE, 3)}
        with open(os.path.join(folder, "manifest.json"), "w", encoding="utf-8") as f:
            json.dump({"pack": name, "rate": RATE, "events": events}, f, indent=2)
        print(name, len(events), "events")


if __name__ == "__main__":
    main()
