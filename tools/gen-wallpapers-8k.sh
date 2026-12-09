#!/bin/bash
# Generates the 8K wallpaper masters for every theme, alongside the 1080p, 1440p and 4K that exist.
# Not run by default: it is a real asset decision and starts only when the owner asks for it.
# Writes to /downloads/wallpapers-8k so the packaged backgrounds in app/resources are never touched.
# Usage: tools/gen-wallpapers-8k.sh [OUTDIR]
set -eu
cd "$(dirname "$0")/.."
OUT="${1:-/downloads/wallpapers-8k}"
mkdir -p "$OUT"
RYXO_WALL_OUT="$OUT" python3 tools/gen-desktop-wallpapers.py --size 7680x4320
echo "total bytes: $(du -sb "$OUT" | cut -f1)"
