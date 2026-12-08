# Local language model: the record

## What was installed

- Runtime: llama.cpp build `b13056`, release asset `llama-b13056-bin-ubuntu-x64.tar.gz`, 23,823,878 bytes,
  extracted to `/downloads/llama-runtime/llama-b13056` (`llama-cli`, `libllama.so`, `libggml*.so`).
- Model: `qwen2.5-0.5b-instruct-q4_k_m.gguf`, 491,400,032 bytes, which is exactly the size the publisher lists.
- Checksum: SHA-256 `74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db`, which is exactly the hash the
  publisher lists for that file. Verified on disk with `sha256sum` before anything was built on it.
- Licence: Apache-2.0, from the model card.

## Real inference on this machine (2 cores, 1,940 MB RAM)

```
$ llama-cli -m qwen2.5-0.5b-instruct-q4_k_m.gguf -p "In one sentence, what is a desktop theme?" -n 40 -t 2 -c 512
> In one sentence, what is a desktop theme?
A desktop theme is a collection of colors, fonts, and design elements tailored to a specific desktop
environment, enhancing the visual appeal and user experience of a computer screen.
[ Prompt: 213.8 t/s | Generation: 32.3 t/s ]
exit 0, 1.88 s wall, peak RSS 772 MB
```

Repeated through the app's own code path (`com.dsx.ai.llm.LocalLlm`), three runs:

```
run 1: ok, 1.80 s wall, prompt 204.8 tok/s, generation 30.0 tok/s
run 2: ok, 1.79 s wall, prompt 212.1 tok/s, generation 32.4 tok/s
run 3: ok, 1.71 s wall, prompt 198.6 tok/s, generation 30.9 tok/s
```

And through `Assistant.ask`, which is what the chat page calls:

```
assistant: A desktop theme is a collection of themes and styles applied to a computer's display...
```

## Every failure case tried, and its result

| Case | Result |
| --- | --- |
| Runtime missing | Refused: "The inference runtime is not installed at <path>. Install it, or set its path in Settings." |
| Runtime present, not executable | Refused: "<path> is not executable." |
| Model file missing | Refused: "No model file at <path>..." |
| Model present, wrong size | Refused: "The model file is N bytes but the manifest says 491400032: it is incomplete or a different file, so it was not loaded." |
| File is not a GGUF model | Refused: "Not a GGUF model: the file begins with \"JUNK\"." |
| Not enough memory (400 MB free, 900 MB needed) | Refused: "This model needs about 900 MB of free memory and only 400 MB is available, so it was not loaded." |
| Enough memory (2000 MB free) | Accepted, proceeds to load |
| Corrupt archive | Refused: "The archive is corrupt or is not a zip file: ..." |
| Archive with no model inside | Refused: "The archive contains no .gguf model." |
| Archive with a model inside | Installed, reports the file and its size |
| Runtime output parsing | Answer extracted correctly, prompt and generation speeds parsed from the real line |
| Generation with no text produced | Reported as a failure with the runtime's own last lines, never as an empty answer |
| Generation exceeding 180 s | Process stopped and reported, no hang |

## Two defects this work found and fixed

1. The readiness check read the whole model file into the Java heap to look at four header bytes. On the real
   491 MB file that threw `OutOfMemoryError`. It now reads four bytes through a stream.
2. The answer parser matched the prompt as a single line. A conversation prompt has several lines, so the
   assistant returned "produced no text" for every multi-turn prompt. It now uses the last line of the prompt as
   the marker; the test that caught it is in the suite.

## Test suite

`LocalLlmTest`: 16 checks, all passing, including a real generation when the runtime and model are present on the
machine. Suite wall time about 10 s, of which about 6 s is real inference.
