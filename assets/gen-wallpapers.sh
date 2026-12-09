#!/usr/bin/env bash
# Generates the original-resolution wallpaper pack that ships in the Full edition.
#
# One wallpaper per built-in skin, at each resolution asked for on the command line (default: all three).
# The image is built from that skin's own palette and background treatment, plus grain and a vignette, so it is
# an asset a person can actually use as a desktop background - and the Desktop page can apply it directly.
#
#   ./assets/gen-wallpapers.sh 1920x1080 2560x1440 3840x2160
#
# Everything is generated locally; nothing is downloaded and nothing is padded.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT="assets/wallpapers"
mkdir -p "$OUT"
RESOLUTIONS=("${@:-}")
if [ -z "${RESOLUTIONS[0]:-}" ]; then RESOLUTIONS=(1920x1080 2560x1440 3840x2160); fi

# id|bg|bgAlt|accent|accent2|treatment
SKINS=(
  "gaming-red|#08070a|#0d0b10|#ff2d3f|#ff7a3d|radial"
  "cyberpunk-neon|#06060f|#0a0a18|#00f0ff|#ff2bd6|mesh"
  "arctic-white|#eef2f7|#e4e9f1|#1f6feb|#0aa2c0|linear"
  "midnight-purple|#0a0714|#0f0b1d|#9d4edd|#c77dff|radial"
  "matrix-green|#040805|#071009|#00ff6a|#37ffa8|linear"
  "stealth-black|#0b0c10|#111319|#d8dde8|#8f98a8|linear"
  "futuristic-blue|#050a14|#081020|#2f81f7|#48d6ff|mesh"
  "minimal-professional|#12141a|#171a21|#5b8def|#7f9ec9|linear"
  "obsidian-flat|#0a0a0b|#0e0e10|#c9cdd4|#7a7f88|linear"
  "porcelain-light|#f7f7f4|#eeeeea|#2b5f4a|#8a9a5b|linear"
  "neon-grid|#050507|#08080c|#39ff88|#00c2ff|mesh"
  "soft-bubble|#0e0b12|#151020|#b57bff|#ff8ad4|radial"
  "terminal-mono|#0a0d0a|#0c110c|#4bff7a|#d4ff4b|linear"
  "editorial-sand|#f4efe6|#e9e2d5|#a4552b|#7c6a4f|linear"
)

for res in "${RESOLUTIONS[@]}"; do
  W=${res%x*}; H=${res#*x}
  for row in "${SKINS[@]}"; do
    IFS='|' read -r id bg bgalt accent accent2 treatment <<< "$row"
    dir="$OUT/$id"; mkdir -p "$dir"
    file="$dir/$id-$res.png"
    [ -f "$file" ] && { echo "skip $file"; continue; }

    case "$treatment" in
      radial) base=(radial-gradient:"$bgalt-$bg") ;;
      mesh)   base=(gradient:"$bg-$bgalt") ;;
      *)      base=(gradient:"$bg-$bgalt") ;;
    esac

    # base wash + two accent blooms placed off-centre, then grain, then vignette
    magick -size "$W"x"$H" "${base[0]}" \
      \( -size "$W"x"$H" radial-gradient:"$accent-none" -alpha set -channel A -evaluate multiply 0.28 +channel \) \
        -gravity northwest -geometry +0+0 -compose over -composite \
      \( -size "$W"x"$H" radial-gradient:"$accent2-none" -alpha set -channel A -evaluate multiply 0.20 +channel \) \
        -gravity southeast -geometry +0+0 -compose over -composite \
      -attenuate 0.42 +noise Gaussian -blur 0x0.4 \
      \( -size "$W"x"$H" radial-gradient:none-black -alpha set -channel A -evaluate multiply 0.55 +channel \) \
        -compose over -composite \
      -depth 8 "PNG24:$file" 2>/dev/null

    printf '%s %s\n' "$(stat -c %s "$file")" "$file"
  done
done

echo "---"
du -sh "$OUT"
