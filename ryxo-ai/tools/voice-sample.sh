#!/usr/bin/env bash
# Makes the Egyptian voice say one sentence, as a WAV, on a machine with enough memory.
# Writes the samples into $1 (default ./voice-samples). Needs a Python 3.10+ to build the environment from.
set -e
cd "$(dirname "$0")/.."
OUT=${1:-voice-samples}
WORK=${VOICE_WORK:-/tmp/ryxo-voice}
VENV="$WORK/env"
mkdir -p "$OUT" "$WORK"

if [ ! -x "$VENV/bin/python" ]; then
  python3 -m venv "$VENV"
  "$VENV/bin/pip" install -q --upgrade pip
  "$VENV/bin/pip" install --index-url https://download.pytorch.org/whl/cpu torch torchaudio
  "$VENV/bin/pip" install chatterbox-tts
fi
export RYXO_AI_PYTHON="$VENV/bin/python"

# The jars the app builds against, checked against their published hashes, then the app itself.
bash tools/fetch-deps.sh >/dev/null
./build.sh >/dev/null
SEP=$(bash tools/cpsep.sh)
CP="build/classes${SEP}build/test-classes${SEP}$(cat build/classpath.txt)"
JH=$(ls -d "$HOME"/jdk/jdk-2* "$HOME"/jdk/jdk-17* 2>/dev/null | head -1 || true)
if [ -z "${JH:-}" ]; then JH="${JAVA_HOME:?set JAVA_HOME or install a JDK}"; fi
"$JH/bin/java" -cp "$CP" com.ryxo.ai.test.VoiceSample "$WORK/models" "$OUT" "${2:-}"

# A WhatsApp voice note is mono 48 kHz Opus, so the samples come out in that shape for a like-for-like listen.
if command -v ffmpeg >/dev/null 2>&1; then
  for f in "$OUT"/*.wav; do
    [ -e "$f" ] || continue
    ffmpeg -loglevel error -y -i "$f" -ac 1 -ar 48000 -c:a libopus -b:a 48k "${f%.wav}.ogg"
    ls -l "${f%.wav}.ogg"
  done
fi
