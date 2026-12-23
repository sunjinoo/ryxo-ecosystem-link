# Packaging

## Linux x64

Linux ships one edition, Infinity. Run `PKG_REV=<revision> DSX_AI_RUNTIME_LINUX=<directory> packaging/build-linux.sh`
with Java 17, Linux JavaFX 17, the release assets, model weights and the usual link provisioning file. It writes
one `ryxo-2.0.0-infinity.<revision>-linux-x64.zip` and its build receipt. Extract the ZIP and run `ryxo/bin/ryxo`.
The ZIP includes Java, the media module, bundled visual assets, cursor and sound packs, and the local model and
CPU runtime under `ai/engine`. Existing build revisions are never overwritten.

The Linux CPU runtime source for this release line is llama.cpp `b13132` (`llama-b13132-bin-ubuntu-x64.tar.gz`,
23,861,853 bytes, SHA-256 `881768c96a88784bfd9e90e68855612ab3929a03c2e58c80b5492fa396588529`).

## Windows x64

Use `packaging/build-windows-edition.sh` for the Lite, Max and Infinity editions. Windows needs the matching JDK
jmods even when the packages are assembled on Linux. The legacy `build-windows.sh` is not the release cutter.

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

## BUILD.txt, in every package

Every package carries a `BUILD.txt` in its root, four lines, in this order:

```
commit=<40-character sha>[ dirty]
built=<UTC ISO-8601, seconds>
version=<the package version, e.g. 2.0.0-infinity.111>
edition=<lite|max|infinity>
```

The commit is read from git at build time: the frozen commit when `PKG_BASE_COMMIT` is set, HEAD otherwise, never a
pasted value. When the working tree is not clean the commit line ends with ` dirty`, because a clean sha over a dirty
tree is worse than no sha at all. `BUILD_TIMESTAMP` pins the `built` line when a run needs two cuts to agree byte for
byte: `freeze-run.sh` sets it once for the whole run, so the repeat cuts stay identical. A parser reads the four keys
and never the line order.

## The inputs the 2.5.5 cut was made with

Recorded because a cut that cannot be repeated cannot be checked. Temurin 17.0.21.1+2 on both sides (JH and
WIN_JDK, the same IMPLEMENTOR_VERSION, so no reproducibility warning), JavaFX 17.0.13 for win and for linux,
PresentMon 2.6.1 with all three files matching `packaging/windows/presentmon.pin`, llama.cpp `b13132` for Windows and
for Linux, and `qwen2.5-0.5b-instruct-q5_k_m.gguf` at 522,186,592 bytes sha256 `04147455...fd55`, which is the size and
hash `docs/AI-ENGINES.md` records.

The ecosystem linking code is not a secret and its canonical copy is `ecosystem-code.txt` in this repository, as
`docs/integration-contract-v1.md` says: it ships inside every package that carries the link, so treating it as a
credential would be theatre.
