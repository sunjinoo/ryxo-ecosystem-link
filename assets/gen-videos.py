#!/usr/bin/env python3
"""Builds the 4K animated wallpaper library from this project's own wallpapers.

Each clip is a slow move over one wallpaper we drew, with the motion direction alternating between clips so the set is
distinct rather than the same pan fourteen times. Nothing is downloaded and nothing is a copy of another clip.

Run: python3 assets/gen-videos.py [--only N]
"""
import argparse
import os
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "assets", "wallpapers-4k")
OUT = os.path.join(ROOT, "assets", "video-wallpapers-4k")
FFMPEG = "/opt/instinct/media/bin/ffmpeg"
SECONDS = 10
FPS = 30
BITRATE = "12M"

# zoom direction per clip index, so consecutive clips do not move the same way
MOVES = ["in", "out", "left", "right", "up", "down"]


def clip(src, dst, move):
    w, h = 3840, 2160
    frames = SECONDS * FPS
    if move == "in":
        z = "min(1.0+0.0006*on,1.18)"
        x, y = "iw/2-(iw/zoom/2)", "ih/2-(ih/zoom/2)"
    elif move == "out":
        z = "max(1.18-0.0006*on,1.0)"
        x, y = "iw/2-(iw/zoom/2)", "ih/2-(ih/zoom/2)"
    elif move == "left":
        z, x, y = "1.12", "max(0,(iw-iw/zoom)-on*0.35)", "ih/2-(ih/zoom/2)"
    elif move == "right":
        z, x, y = "1.12", "min(iw-iw/zoom,on*0.35)", "ih/2-(ih/zoom/2)"
    elif move == "up":
        z, x, y = "1.12", "iw/2-(iw/zoom/2)", "max(0,(ih-ih/zoom)-on*0.2)"
    else:
        z, x, y = "1.12", "iw/2-(iw/zoom/2)", "min(ih-ih/zoom,on*0.2)"
    vf = ("scale=3840:-1,zoompan=z='%s':x='%s':y='%s':d=%d:s=%dx%d:fps=%d,format=yuv420p"
          % (z, x, y, frames, w, h, FPS))
    cmd = [FFMPEG, "-y", "-loglevel", "error", "-loop", "1", "-i", src,
           "-vf", vf, "-t", str(SECONDS), "-c:v", "libx264", "-preset", "veryfast",
           "-b:v", BITRATE, "-pix_fmt", "yuv420p", "-movflags", "+faststart", dst]
    subprocess.run(cmd, check=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", type=int, default=0)
    args = ap.parse_args()
    os.makedirs(OUT, exist_ok=True)
    srcs = sorted(f for f in os.listdir(SRC) if f.lower().endswith((".jpg", ".png"))) if os.path.isdir(SRC) else []
    if not srcs:
        print("no 4K wallpapers in", SRC)
        return 1
    for i, name in enumerate(srcs):
        n = i + 1
        if args.only and n != args.only:
            continue
        dst = os.path.join(OUT, "wallpaper-motion-%02d.mp4" % n)
        move = MOVES[i % len(MOVES)]
        clip(os.path.join(SRC, name), dst, move)
        print("%02d %s %s %d bytes" % (n, name, move, os.path.getsize(dst)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
