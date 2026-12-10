# Packaging

Two profiles per platform:

- **lite** - only the JDK modules this application uses (`java.base`, `java.desktop`, `java.logging`, `java.net.http`,
  `java.management`, `jdk.crypto.ec`, `jdk.unsupported`, `jdk.zipfs`) plus the three JavaFX jars the UI loads.
  This is the image that was built and started here.
- **full** - the same image plus `jdk.jshell` and `jdk.compiler`, and the JavaFX media and web jars, for people who
  write plugins against the SDK.

Each image is a zip containing `runtime/` (a jlink runtime), `lib/` (the app jar, JavaFX jars and the OSHI/JNA
libraries), `bin/` (a launcher that uses the bundled runtime, never the machine's Java) and `sdk/`.

`build-linux.sh` was run in this project's environment: both zips were built, and the lite image was unpacked and
started under Xvfb to confirm it launches from its own runtime.

`build-windows.sh` is written and **unverified**: there is no Windows machine here. It stops with an explanation if
`WIN_JDK` does not point at Windows jmods, rather than producing a broken artifact.

Checksums in `dist/SHA256SUMS.txt` and `dist/manifest.json` are computed from the files actually written.
`site/build.py` reads that manifest, so the website lists only artifacts that exist.

## The Infinity runtime

Infinity is the only edition that carries a model, and it carries the program that runs it in
`ai/engine/bin` beside the weights. That folder is not in the repository: a cut takes it from
`$DSX_AI_RUNTIME`, which defaults to `~/.ryxo-release/ai-bin/bin`, copies every file in it, and
writes one manifest line per copied file with its size and sha256, so the Setup checks exactly
what the package holds and the list cannot drift from it.

The upstream archive is llama.cpp `b13132`, `llama-b13132-bin-win-cpu-x64.zip`, 25,646,806 bytes,
sha256 `a6e7c6fc3473e09dd2af53cb6a1ee5db97278afa27e8e423d88098e698819938`. The folder holds 12 of
its files, 34,246,429 bytes in total: `llama-cli.exe`, `llama-cli-impl.dll`, `llama-server-impl.dll`,
`mtmd.dll`, `llama.dll`, `llama-common.dll`, `ggml.dll`, `ggml-base.dll`, `ggml-cpu-x64.dll`,
`ggml-cpu-haswell.dll`, `libomp.dll` and `LICENSE-LLVM-OpenMP`.

Two of those, `llama-server-impl.dll` (10,193,920 bytes) and `mtmd.dll` (3,096,064 bytes), were
missing from the first cut and that was the whole reason the assistant never answered on Windows:
`llama-cli.exe` exits with 0xC0000135 in about half a second because `llama-cli-impl.dll` imports
`llama-server-impl.dll`, which imports `mtmd.dll`, and neither was in the package. No VC++
redistributable is needed and none is shipped: VCRUNTIME140, VCRUNTIME140_1 and MSVCP140 are in
System32 on a Windows install, and upstream does not ship them either.

The import tables are the check that this list is complete. Reading them with `objdump -p` over
every file in the folder, every non-system DLL named by any of them is present in the folder, so
the chain closes: `llama-cli.exe` -> `llama-cli-impl.dll` -> `llama-server-impl.dll` -> `mtmd.dll`.
Two CPU kernels ship, `ggml-cpu-haswell.dll` and `ggml-cpu-x64.dll`; ggml picks the best one the
processor reports and falls back to the other, so a newer processor runs a slower kernel rather
than failing to load.
