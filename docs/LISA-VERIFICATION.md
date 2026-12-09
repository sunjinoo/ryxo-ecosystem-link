# Lisa - verification report in section 24 format

Build: `build/ryxo.jar`, 15,870,057 bytes, from commit `e0c6905` plus the test-hygiene change after it.
Machine the checks ran on: 2 logical processors, 1,940 MB RAM, Linux, no sensors exposed, no GPU interface.
Nothing in this report was written from the existence of a screen or a model name; each line says what was run.

## What was executed here

Nine headless suites, run against the built jar:

| Suite | Checks | Failures | Wall time |
| --- | --- | --- | --- |
| ToolGateTest | 6 | 0 |
| BackupTest | 12 | 0 |
| ModForgeTest | 15 | 0 |
| TtsTest | 35 | 0 |
| ComponentTest | 33 | 0 |
| EditionTest | 21 | 0 |
| GamingTest | 44 | 0 |
| SensorsTest | 14 | 0 |
| WindowTest | 10 | 0 |

Total: 190 checks, 0 failures. Every suite exits non-zero on any failure, so a green run is a real pass, not a skipped one.

The application was also launched on a virtual display and the rendered result was read back and inspected for the
assistant page, the voice engine panel, the gaming page, the system page, the dashboard and the on-screen overlay.

## The 22 acceptance criteria

| # | Criterion | Status | Evidence |
| --- | --- | --- | --- |
| 1 | Local LLM engine | Not implemented | No inference runtime is in the build: no llama.cpp or GGUF binding, no weight loader, no tokenizer. `Assistant` has two paths - a deterministic preset rule engine, labelled as such wherever it answers, and an optional user-supplied API key calling a remote chat-completions endpoint. Neither is a local model. |
| 2 | Egyptian Arabic speech recognition | Partially implemented | `RecognitionEngine` resolves an external recogniser binary and a capture tool and reports the reason when there is none; nothing is bundled. On this machine no recogniser was found and the page says so. Detection and refusal are functionally tested; no transcription has ever been produced. |
| 3 | Egyptian Arabic speech generation | Partially implemented | NAMAA adapter, offline worker, model manifest and checksum verification exist. Model files: 3,208,977,218 bytes across 6 files, every checksum verified. The model does not load here - killed at 1,668,580 kB resident on a 1.94 GB machine, and the half-precision route failed to map the 2,143,989,752-byte weights file. No audio has been produced. |
| 4 | Six distinct voice profiles | Partially implemented | Six profile entries exist, each with pitch, rate and a preferred system voice name. The Egyptian engine has a single speaker, so the six are not six distinct identities, and nothing was recorded to prove distinctness. |
| 5 | Local VAD | Not implemented | No voice-activity detector in the build. |
| 6 | Optional wake word | Not implemented | No wake-word detection in the build. |
| 7 | Persistent single main conversation | Partially implemented | One conversation on the assistant page. Turns are held in memory by the view and are not written to disk, so they do not survive a restart. |
| 8 | ChatGPT-style message controls | Partially implemented | Stop exists. Copy, edit, regenerate, branch and export do not. |
| 9 | Long-term conversation memory | Not implemented | No store, no summaries, no retrieval. |
| 10 | Local context retrieval | Not implemented | No index over local data. |
| 11 | Smart hardware detection | Implemented, functionally tested, visually verified | OSHI hardware layer, a driver sensor reader (temperatures, fans, voltages, power, PWM) and nvidia-smi for graphics clocks, fan, temperature and utilisation. Sensor parsing is covered by 14 checks against a fixture tree; the pages were read back and inspected. |
| 12 | CPU monitoring and resource management | Partially implemented | Monitoring is real: sampled CPU load, per-core, sparklines, live overlay. No resource management or throttling exists. |
| 13 | RAM monitoring and configurable memory budget | Partially implemented | Memory in use and available are measured and shown. There is no configurable budget and nothing enforces one. |
| 14 | GPU monitoring where supported | Partially implemented | The card and its memory are reported where the platform exposes them; GPU load is not exposed by the APIs used, and the page says that rather than inventing a percentage. |
| 15 | VRAM monitoring and allocation management | Partially implemented | VRAM total is reported. No allocation management exists. |
| 16 | User-configurable resource limits | Not implemented | No limits UI, no enforcement. |
| 17 | Automatic hardware-aware model selection | Not implemented | Nothing selects a model from detected hardware. |
| 18 | Model management centre | Partially implemented | The voice model manager shows size, RAM, disk, licence and components before download, verifies checksums and removes cleanly. There is no language-model centre because there is no language model. |
| 19 | Full text and voice interaction | Partially implemented | Text works through the preset path, and through a remote endpoint only when the user stores their own key. Speech output goes through the engine interface but has never produced audio here. Speech input has no engine. |
| 20 | RYXO tool integration | Implemented, functionally tested, visually verified | Tool registry with permission gating, four built-in tools, an Actions card and a confirmation dialog. ToolGateTest 6/6. |
| 21 | Local privacy and storage controls | Partially implemented | The API key is stored in a separate owner-only file and never logged; everything else is local. The model path is a remote endpoint, which conflicts with the spec's local-only rule unless the user chooses it, and the page states that plainly. |
| 22 | Actual functional and performance testing | Partially implemented | 190 headless checks and the visual checks above. No language-model, recognition or synthesis performance number can be produced on this machine, and none is quoted. |

## The eight required categories

**Implemented.** 11 (hardware detection), 20 (RYXO tool integration).

**Build verified.** All 22 compile into the shipped jar. 1, 3 and 18 are build-verified only, in the sense that the
code exists and builds and has never produced a model answer or a spoken word.

**Functionally tested.** 11, 20, plus the supporting machinery under 2, 3, 12, 13, 14, 18 and 21 (engine detection,
manifest verification, sensor parsing, metrics sampling, key storage). 190 checks, 0 failures.

**Performance tested.** Nothing in Lisa. No inference, recognition or synthesis has been timed, because none of them
ran. The only timing figures below are the test suites themselves.

**Visually verified.** The assistant page with its actions card and confirmation dialog, the voice engine panel, the
sensor cards on the system page and dashboard, the gaming page, and the on-screen overlay - each read back from a
real render and inspected.

**Partially implemented.** 2, 3, 4, 7, 8, 12, 13, 14, 15, 18, 19, 21, 22.

**Not implemented.** 1, 5, 6, 9, 10, 16, 17.

**Blocked by unavailable dependencies or hardware.** 1, 3 and 19 (speech) are blocked on this machine: the model needs
about 8 GB of RAM against 1,940 MB here, 4 cores against 2, and about 9 GB of free disk. 2 is blocked by the absence
of any recogniser. Nothing in the list is blocked by a licence: the two model repositories are MIT and the
restricted component found earlier (a GPL transliteration library) is kept out of the bundle.

## Benchmarks, actual numbers

- Headless suites: 190 checks in 1.74 s total; the slowest is the gaming suite at 1,055 ms, which includes closing
  and restarting a real process and waiting for the process table.
- Machine: 2 logical processors, 1,940 MB RAM, no swap.
- Voice model: 3,208,977,218 bytes over 6 files, all checksums verified against the published hashes.
- Voice model load attempt: process killed at 1,668,580 kB resident; half-precision route failed to map the
  2,143,989,752-byte weights file. No audio produced.
- Application jar: 15,870,057 bytes.

## What each gap needs

- 1, 9, 10, 16, 17: a real inference runtime and a model that fits the machine, then the memory store, retrieval
  index, resource budget and model selection on top of it.
- 5, 6: a voice-activity detector and a wake-word engine, both of which can run in a few tens of megabytes.
- 2: a recogniser that can be installed or bundled under a licence that permits commercial use.
- 3, 19: the voice engine on a machine that can hold it - 8 GB minimum, 16 comfortable, 4 cores, about 9 GB disk.
- 4: reference audio for six speakers, or six engines.
- 7, 8: writing the conversation to disk and the remaining message controls.
- 12 to 15: a budget that is enforced, not only displayed.
