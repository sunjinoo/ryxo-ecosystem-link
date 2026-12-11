# Freeze runbook: the Windows three-edition cut

This is the run that turns a frozen commit into the three packages that are published. It is written to be run, not
read: every command is the command, and every check has a stop condition. Nothing here uploads anything.

## 0. What must be true before the first cut

- **The frozen commit and the revision.** `PKG_BASE_COMMIT` is the frozen commit (the code), `HEAD` is the packaging
  commit that carries the cutter (its parent must be the frozen commit, and everything between the two must be under
  `packaging/`; the cutter refuses otherwise). `PKG_REV` is the revision the publisher names. Both are typed by the
  person running this, never guessed from a branch head.
- **One JDK build for both roles.** `JH` and `WIN_JDK` must carry the same `IMPLEMENTOR_VERSION`. The cutter refuses
  a mismatch; `DSX_ALLOW_JDK_MISMATCH=1` exists only for a diagnostic cut and stamps `NOT REPRODUCIBLE` into the
  receipt.
- **The pinned inputs are on disk and unmodified.** The release key and certificate in `$HOME/.ryxo-release`, the
  linking code in `$HOME/.ryxo-release/ecosystem-code.txt` (Max and Infinity), the model at
  `assets/ai-engines/qwen2.5-0.5b-instruct-q5_k_m.gguf` (Infinity), the engine runtime under
  `$HOME/.ryxo-release/ai-bin/bin` (Infinity), and PresentMon in `$HOME/.ryxo-release/presentmon`. Every one of them
  is checked by hash during the cut; a missing or changed file stops the cut.
- **A clean tree at the packaging commit.** `git status --porcelain` empty.

## 1. The commands, in order

Run each edition on its own, in this order: Lite, then Max, then Infinity. Each cut rebuilds the jar, so they cannot
run at the same time.

```
cd /home/sandbox/ryxo
git fetch origin && git checkout <packaging commit>
export JH=/home/sandbox/jdk/jdk-17.0.21.1+2
export WIN_JDK=/home/sandbox/winjdk/jdk-17.0.21.1+2
export JFX=/home/sandbox/jfx
export LIBS=/home/sandbox/libs
export PATH=$JH/bin:$PATH

PKG_REV=<revision> bash packaging/build-windows-edition.sh lite
PKG_REV=<revision> bash packaging/build-windows-edition.sh max
PKG_REV=<revision> bash packaging/build-windows-edition.sh infinity
```

The cutter prints one receipt at the end of each run and writes two files into `dist/`:
`ryxo-2.0.0-<edition>.<revision>-windows-x64.zip` and its `.txt` receipt. `dist/SHA256SUMS.txt` is updated with the
new zip and every live zip still present in `dist/`.

## 2. What is checked during each cut, and what stops it

The cutter does all of this itself; the runbook lists it so the log can be read rather than trusted.

| Check | Stop condition |
| --- | --- |
| `JH` and `WIN_JDK` are one build | different `IMPLEMENTOR_VERSION` |
| The jar's `edition.txt` equals the edition being cut | anything else |
| The jar's `AppVersion.class` carries the version in `app/version.txt` | anything else |
| `tools/jar-exclusions.py --check` on the jar this cut made | any forbidden class or a true test flag |
| `com.dsx.tools.EditionTest` | non-zero exit |
| Max/Infinity: the signed record verifies against the fingerprint `PublisherKeys.java` pins | record absent, wrong fields, wrong key, bad signature |
| Lite: no record in the tree | a record present |
| Infinity: the model matches the size and SHA-256 in `docs/AI-ENGINES.md`; the runtime folder matches its pin | any difference |
| PresentMon: `PresentMon.exe`, `LICENSE.txt`, `THIRD_PARTY.txt` match `packaging/windows/presentmon.pin` | any difference |
| The staged tree is complete (runtime image, JavaFX incl. media, the five pinned jars) | a missing file |
| `Setup.cmd` is stamped from the jar actually in the package | a placeholder left in it |

## 3. Checks after each cut

Run these on the finished zip, not on the staging tree:

```
z=dist/ryxo-2.0.0-<edition>.<revision>-windows-x64.zip
unzip -Z1 "$z" | grep -E '^(Setup\.cmd|lib/PresentMon\.exe|lib/LICENSE-PresentMon\.txt|lib/THIRD-PARTY-PresentMon\.txt)$'
unzip -p "$z" lib/PresentMon.exe | sha256sum          # must equal the pin
unzip -p "$z" THIRD-PARTY-NOTICES.txt | grep -c 'PresentMon 2.6.1'
unzip -p "$z" lib/ryxo.jar > /tmp/jar && python3 tools/jar-exclusions.py --check /tmp/jar
python3 tools/check-edition-record.py --jar /tmp/jar --edition <edition> [--record <extracted build-record.json>]
python3 tools/setup-flow-check.py <extracted Setup.cmd>     # 28 PASS / 0 FAIL
sha256sum "$z"; cat "dist/ryxo-2.0.0-<edition>.<revision>-windows-x64.txt"
```

The receipt's first line names the zip, its bytes, its sha256, the commit and the time. Its second line names the JDK
build, the source date and the jar's sha256. If the second line reads `NOT REPRODUCIBLE`, the cut is diagnostic only
and must not be published.

## 4. The determinism check

Before the three packages are accepted as the frozen set, cut Lite a second time at the same revision into a scratch
folder and compare:

```
DIST=/tmp/freeze-repeat PKG_REV=<revision> bash packaging/build-windows-edition.sh lite
cmp /tmp/freeze-repeat/ryxo-2.0.0-lite.<revision>-windows-x64.zip \
    dist/ryxo-2.0.0-lite.<revision>-windows-x64.zip && echo identical
```

The two must be byte identical. If they are not, the cut is not reproducible and the run stops: the difference is
reported by entry, not smoothed over. (This is how the last four-byte DOS-minute difference in `META-INF/` was found.)

## 5. The sums file the page links to

`dist/SHA256SUMS.txt` is the working file: it keeps a line for every zip still in `dist/`, including the earlier cuts
kept as evidence. That is right for the machine and wrong for a visitor, because most of those files are never
uploaded. So the run writes a second file, `dist/publish/SHA256SUMS.txt`, holding exactly the four artifacts this
release publishes, one line each:

```
packaging/make-publish-sums.sh \
  ryxo-2.0.0-lite.<rev>-windows-x64.zip \
  ryxo-2.0.0-max.<rev>-windows-x64.zip \
  ryxo-2.0.0-infinity.<rev>-windows-x64.zip \
  ryxo-2.0.0.<rev>-linux-x64.zip
```

Every line comes from the receipt the cut wrote and is then checked against the bytes on disk; a receipt that
disagrees with its archive, or a missing receipt, stops the run instead of producing a typed hash. This is the file
the download page's sha256 link points at, uploaded under the name `SHA256SUMS.txt`. Nothing is deleted from `dist/`:
the earlier zips are the evidence that those cuts were made and reproduced.

## 6. What the run produces, and what it must never do

Reported per edition: file name, byte size, sha256, the jar's sha256, whether the signed record is present and
verifies, the receipt lines, and the result of each gate above. Sizes are reported as measured; Lite and Max have no
size minimum (the publisher relaxed them), Infinity is held to 800 MB.

Never in this run: an upload, a release, a tag, an asset change, a repository visibility change, a push to `main`, a
change to the `windows` workflow, or a change to billing. The private transport release is not touched. The packages
stay in `dist/` until the publisher says where they go.

## 7. Linux

Linux ships one package, the full feature set. It is a separate cut with
`packaging/build-linux-edition.sh infinity`, from the same frozen commit with `PKG_BASE_COMMIT` set. It is not part of
this Windows run.

The commands, in order:

```
export JH=/home/sandbox/jdk/jdk-17.0.21.1+2 JFX=/home/sandbox/jfx LIBS=/home/sandbox/libs
export PATH=$JH/bin:$PATH
export DSX_AI_RUNTIME_LINUX=<the pinned llama.cpp Linux x64 CPU runtime, see packaging/linux/ai-runtime-linux.pin>
export PKG_BASE_COMMIT=<the frozen commit>

PKG_REV=<revision> bash packaging/build-linux-edition.sh infinity
```

The edition argument stays required: the cutter refuses to build something it cannot identify. The full set's name
carries no edition segment on the user's instruction - `ryxo-2.0.0.<revision>-linux-x64.zip` and the folder
`ryxo-2.0.0.<revision>-linux-x64/` - and the receipt says so in a line of its own, naming the edition the jar carries
(`infinity`), so the missing word is never read as a missing edition. Lite and Max keep their edition in the name.

The receipt names the edition, whether the suffix was suppressed, the frozen commit, the packaging commit, the bytes,
the sha256, the jar's sha256, whether a build record is present, the JDK build and the source date. The Linux cutter
also writes its own line into `dist/SHA256SUMS.txt`, from the sha256 of the archive it just made rather than a typed
value, so the sums file the download page points at covers every package in `dist/` and not only the Windows ones. The engine pin must
print "runtime matches the pin: 61 file(s)" on the full set and the package must carry no `ai/engine` at all in Lite or
Max.

**Starting it is a check, not a suggestion.** Every Linux package is unpacked, started on a virtual display and looked
at, because that is what showed the three editions differ in the window and not only in the file list:

```
Xvfb :99 -screen 0 1280x800x24 &
DISPLAY=:99 <unpacked>/bin/ryxo > /tmp/app.log 2>&1 &
sleep 28
kill -0 <pid> || { echo "it did not stay up"; }        # must be alive
DISPLAY=:99 scrot /tmp/shot.png                        # must be a 1280x800 PNG, not blank
```

Then read the sidebar against `app/resources/editions.json` - every item that edition grants must be there and every
item it removes must be absent, not merely "the studios are missing":

| Edition | Removes (editions.json) | Sidebar must show | Sidebar must not show |
| --- | --- | --- | --- |
| Infinity | nothing | Dashboard, Theme Engine, Theme Studio, Skins, Visual Studio, Icon Studio, Desktop, Window chrome, Files, Widget Studio, Screens, Gaming Center, Automation, Clipboard Center, Start X, Launcher, Profiles, Recovery & Backup, System Info, Settings, About | nothing missing |
| Max | icon-studio, widget-studio, mod-forge, multi-monitor, theme-studio, ecosystem-link, desktop-bridge | the same list without Theme Studio, Visual Studio, Icon Studio, Widget Studio and Screens, and with Gaming Center | any of those five, ModForge, the assistant or the desktop bridge |
| Lite | the Max removals plus gaming and record-check | the Max list without Gaming Center | any of the above, and Gaming Center |

A middle edition is where a wrong exclusion hides, so Max is checked first, not last.

A repeat cut at the same revision into a scratch `DIST` must produce a byte-identical zip, exactly as the Windows
section says. Until that comparison has been run for Linux, the Linux archives are built the deterministic way but are
reported as unproven.
