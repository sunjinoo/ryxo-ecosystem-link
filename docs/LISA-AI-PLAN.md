# Lisa AI - implementation plan

Authority: `/downloads/ryxo-lisa-ai-spec-27fcca8e.txt` (1,252 lines, received 2026-12-08).
It supersedes earlier Lisa notes. It does not authorise a rebuild: Lisa extends the
existing app, and existing working modules stay.

## What exists today

- `com/dsx/ai/Assistant.java` - a rule-based preset assistant, labelled as a preset wherever
  it speaks, plus an own-key model path that posts OpenAI-compatible chat completions to
  `settings.ai.endpoint` (default `https://api.openai.com/v1/chat/completions`) with
  `settings.ai.model` (default `gpt-4o-mini`); the key lives in a separate owner-only file.
- No local model, no speech recognition, no speech generation, no audio capture.

## Engine architecture

Ten responsibilities, each behind its own interface so a runtime can be replaced without
touching the others: LLM, ASR, TTS, VAD, wake word, embeddings/retrieval, context and memory,
hardware intelligence, resource manager, RYXO tool execution.

Runtime choices, from the spec's own candidates:

| Engine | Runtime | Model files | State |
| --- | --- | --- | --- |
| LLM | llama.cpp `llama-server` over HTTP | Qwen3 GGUF (0.6B / 1.7B / 4B tiers) | runtime chosen, no model downloaded yet |
| TTS | audio.cpp (`omnivoice` family) | VoiceTut-TTS GGUF, 1.26 GiB Q8 | model verified, weights non-commercial, see licence findings |
| ASR | audio.cpp (`qwen3_asr` family) | QwenCleo-ASR or Qwen3-ASR 0.6B / 1.7B | Apache 2.0, commercial use allowed |
| VAD | audio.cpp (`silero_vad`) | Silero VAD v6.2 | MIT, bundled with the runtime |
| Wake word | openWakeWord or equivalent | pretrained words only, no "Lisa" model exists | blocker for the "Lisa" word itself |

The LLM engine plugs into the existing own-key client shape: a local `llama-server` is just
another OpenAI-compatible endpoint, so the app gains a local engine without a rewrite.

audio.cpp is a pure C++ ggml engine with no Python and covers TTS, STT, VAD, voice conversion
and music in one binary, with CPU, CUDA, Vulkan, Metal, ROCm and SYCL backends. If its licence
clears, one runtime serves three engines and the installer ships one process to budget.

## Verified model facts (2026-12-08)

- VoiceTut-TTS: Egyptian Arabic TTS, fine-tuned from OmniVoice on about 380 hours of Egyptian
  podcast speech. Apache 2.0. Code-switches Arabic and English mid-sentence. 19 built-in voices
  in the PyTorch package; the GGUF package lists 17 studio reference voices with transcripts
  (Abdelrahman, Abdullah, Ahmed, Aly, Asmaa, Esraa, Essam, Hanan, Hossam, Kamal, Mohamed, Omar,
  Omnia, Sarah, Sayed, Yasmin, Zaki). Streaming and long-text chunking. Language id `arz`.
  https://huggingface.co/mohammedaly22/VoiceTut-TTS
- VoiceTut-TTS-GGUF: self-contained packages for audio.cpp, Q8_0 1.26 GiB (recommended) and
  F16 1.53 GiB. https://huggingface.co/mohammedaly22/VoiceTut-TTS-GGUF
- audio.cpp: https://github.com/0xShug0/audio.cpp - pure C++, ggml, no Python, server mode,
  model manager. Its own licence is listed as "Other"; model weights keep their own licences
  and `docs/model_licenses.md` states per family whether commercial use is allowed.
- QwenCleo-ASR: Egyptian Arabic ASR companion by the same author.
  https://huggingface.co/mohammedaly22/QwenCleo-ASR - not examined yet.
- Qwen3-ASR 1.7B and 0.6B are open sourced. https://huggingface.co/Qwen/Qwen3-ASR-1.7B

## Licence findings (read 2026-12-08)

- audio.cpp itself is Apache 2.0. The GitHub badge saying "Other" is a detection failure; the
  project's own licence document states Apache 2.0.
- The `omnivoice` family is listed in that document as commercial use: No. The base OmniVoice
  weights moved from Apache 2.0 to CC-BY-NC on 2026-07-03 because of training-data constraints,
  and the audio tokenizer VoiceTut reuses unchanged is under the Boson Higgs Audio 2 Community
  License. VoiceTut-TTS's card declares Apache 2.0, but a fine-tune cannot relicense inherited
  weights or a tokenizer.
  https://github.com/0xShug0/audio.cpp/blob/main/docs/model_licenses.md
- Clean for commercial use in the same table: Qwen3-ASR 0.6B and 1.7B and QwenCleo-ASR
  (Apache 2.0), Silero VAD (MIT), Qwen3-TTS 0.6B and 1.7B (Apache 2.0), CosyVoice3 (Apache 2.0).

Consequence: speech recognition, VAD and the LLM have clean paths. An Egyptian-dialect voice
with a commercial licence has not been found. The options, which are the owner's decision, are
to ship Qwen3-TTS labelled honestly as Arabic rather than Egyptian, to accept a non-commercial
voice for personal use, or to license an Egyptian voice. Section 23 forbids relabelling a
generic Arabic voice as Egyptian, so that shortcut is not available.

## Stages (spec section 22 order)

1. Engine layer and chat: LLM engine interface with a local llama-server engine and the existing
   remote engine behind it; one persistent conversation in SQLite; streaming; stop, regenerate,
   continue, edit-and-resend; copy and code-block copy; Arabic-English and RTL.
2. Hardware intelligence and resource manager: real readings from /proc, sysfs, nvidia-smi on
   Linux and WMI on Windows; capability class; budgets; profiles; enforced vs best-effort kept
   visible in the UI and in any report.
3. Voice: VAD, ASR, TTS, six distinct profiles chosen from VoiceTut's named voices, wake word,
   microphone selection, interruption and replay.
4. Memory and retrieval, model manager with checksums, hardware-aware model choice, tool registry.

Themes continue in blocks of ten between stages; the review gallery republishes each time.

## What cannot be verified in this environment

- No microphone and no audio output: ASR and TTS can be built and exercised on audio files, but
  Egyptian pronunciation and recognition accuracy need the owner's ears on his machine. No
  "tested" claim for anything only wired.
- No GPU: every GPU or VRAM number is a reading of the machine it runs on, never an estimate
  presented as a measurement.
- No Windows machine: Windows hardware detection stays build-verified, never tested-on-Windows.
- No "Lisa" wake-word model exists off the shelf; the engine can be integrated, the word cannot
  be claimed.

## Rules to enforce in code review

No fake integrations, no placeholder responses, no claiming a model is installed when it is not,
no Egyptian dialect claim without a test, no six-voice claim unless the six are genuinely
distinct, no invented hardware metrics, no unenforceable limit presented as guaranteed, no silent
data deletion, no download without the owner's confirmation, no mandatory paid API, no cloud sync,
no Windows claim without Windows.
