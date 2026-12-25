# Freeze runbook: the four-package cut

This is the run that turns a frozen commit into the four packages that are published: three Windows editions and
one Linux package. It is written to be run, not
read: every command is the command, and every check has a stop condition. Nothing here uploads anything.

## 0. What must be true before the first cut

- **The frozen commit and the revision.** `PKG_BASE_COMMIT` is the frozen commit (the code), `HEAD` is the packaging
  commit that carries the cutter. Both cutters take it: everything between the two commits must be under `packaging/`
  or the cut refuses, and both SHAs are printed, because a receipt that names only one of them does not say what was
  built. Unset, a cut is simply `HEAD`. `PKG_REV` is the revision the publisher names. Both are typed by the person
  running this, never guessed from a branch head.
- **A revision is never reused and never deleted to get past a refusal.** The cutters refuse a revision whose zip is
  already in `dist/` ("was already cut; an existing revision is never overwritten"). If a cut dies after writing the
  zip but before its receipt, pick the next revision; deleting the zip to reuse the number destroys the record that a
  cut was made at all. `packaging/REVISIONS.md` lists every revision used so far and what became of it, including the
  ones spent on tests, so a package found later can be traced instead of guessed.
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
export PKG_BASE_COMMIT=<the frozen commit>

PKG_REV=<revision> bash packaging/build-windows-edition.sh lite
PKG_REV=<revision> bash packaging/build-windows-edition.sh max
PKG_REV=<revision> bash packaging/build-windows-edition.sh infinity
```

The cutter prints one receipt at the end of each run and writes two files into `dist/`:
`ryxo-2.0.0-<edition>.<revision>-windows-x64.zip` and its `.txt` receipt. The receipt's first line names the frozen
commit and the second names the packaging commit whenever they differ. `dist/SHA256SUMS.txt` is updated with the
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

**Priority when the clock is short, set by the publisher on 11 December:** Infinity Windows, then Linux, then Max,
then Lite - the flagship first, then the two packages nobody has ever reproduced. `REPEAT_SKIP="max lite"` leaves the
named ones out and the run writes `repeat-cut:` and `not repeat-cut:` lines into `hashes.txt`. **Determinism is never
claimed for a package that was not repeat-cut**, and a report that does it anyway is wrong even if the numbers are
right.

## 5. What the run produces, and what it must never do

Reported per edition: file name, byte size, sha256, the jar's sha256, whether the signed record is present and
verifies, the receipt lines, and the result of each gate above. Sizes are reported as measured, and nothing in the
cutter enforces a minimum: Lite and Max have none (the publisher relaxed them) and Infinity is reported against the
rev-93 reference of 861,492,119 bytes. A smaller Infinity is a finding to report, not a cut that stops.

Never in this run: an upload, a release, a tag, an asset change, a repository visibility change, a push to `main`, a
change to the `windows` workflow, or a change to billing. The private transport release is not touched. The packages
stay in `dist/` until the publisher says where they go.

## 6. Linux

Linux ships one package: the full feature set, under a name with no edition segment. It is a separate cut with
`packaging/build-linux-edition.sh infinity`, from the same frozen commit with `PKG_BASE_COMMIT` set. It is not part of
the Windows run.

```
export JH=/home/sandbox/jdk/jdk-17.0.21.1+2 JFX=/home/sandbox/jfx LIBS=/home/sandbox/libs
export PATH=$JH/bin:$PATH
export PKG_BASE_COMMIT=<the frozen commit>
export DSX_AI_RUNTIME_LINUX=<the unpacked llama.cpp b13132 Linux x64 CPU runtime>

PKG_REV=<revision> bash packaging/build-linux-edition.sh infinity
```

**The engine runtime.** The pin is `packaging/linux/ai-runtime-linux.pin`, one sha256 per file, and the cut refuses a
runtime that does not match it. The files come from llama.cpp `b13132`, `llama-b13132-bin-ubuntu-x64.tar.gz`,
23,861,853 bytes, sha256 `881768c96a88784bfd9e90e68855612ab3929a03c2e58c80b5492fa396588529`: unpack that tar and point
`DSX_AI_RUNTIME_LINUX` at the unpacked folder. The copy used on 11 December was `/tmp/llama-x/llama-b13132`, which does
not survive a restart of this machine - if the cut stops with "Point DSX_AI_RUNTIME_LINUX at the pinned llama.cpp Linux
x64 CPU runtime", unpack the tar again instead of hunting for it.

The edition argument stays required: the cutter refuses to build something it cannot identify. The full set's name
carries no edition segment on the user's instruction - `ryxo-2.0.0.<revision>-linux-x64.zip` and the folder
`ryxo-2.0.0.<revision>-linux-x64/` - and the receipt says so in a line of its own, naming the edition the jar carries
(`infinity`), so the missing word is never read as a missing edition. A Linux Lite or Max cut keeps its edition in the
name; neither is part of this release.

The receipt names the edition, whether the suffix was suppressed, the frozen commit, the packaging commit, the bytes,
the sha256, the jar's sha256, whether a build record is present, the JDK build and the source date. The engine pin must
print "runtime matches the pin: 61 file(s)"; a Lite or Max Linux package would carry no `ai/engine` at all.

**Starting it is a check, not a suggestion.** The package is unpacked, started on a virtual display and looked at:

```
Xvfb :99 -screen 0 1280x800x24 &
DISPLAY=:99 <unpacked>/bin/ryxo > /tmp/app.log 2>&1 &
sleep 28
kill -0 <pid> || { echo "it did not stay up"; }        # must be alive
DISPLAY=:99 scrot /tmp/shot.png                        # must be a 1280x800 PNG, not blank
```

Then read the sidebar against `app/resources/editions.json`: the full set removes nothing, so every page and editor
that file grants must be there and nothing may be missing. Measured at rev 97: Dashboard, Theme Engine, Theme Studio,
Skins, Visual Studio, Icon Studio, Desktop, Window chrome, Files, Widget Studio, Screens, Gaming Center, Automation,
Clipboard Center, Start X, Launcher, Profiles, Recovery & Backup, System Info, Settings, About.

**Determinism is proven, not assumed.** A repeat cut at the same revision into a scratch `DIST` must produce a
byte-identical zip, exactly as the Windows section says. Measured on 11 December at `eb1c6e0`: the rev-95 full-set cut
repeated into a scratch `DIST` was byte identical,
`b6ef3391640b8ec7234dc83e3924cd3125a40d28e9ebe98091e948ed3d8280ca`, 886,406,220 bytes; and the rev-97 naming cut
rebuilt the same jar (`cd990de438d2f30672859418dbfc363c1582f6460b95bb2b4bf9ca6f55256b84`) with 990 of its 991 entries
byte-identical to rev 95, the only differences being the README and the folder name.

## 7. The sums file the page links to

`dist/SHA256SUMS.txt` is the working file: it keeps a line for every zip still in `dist/`, including the earlier cuts
kept as evidence. That is right for the machine and wrong for a visitor, because most of those files are never
uploaded. So the run writes a second file, `dist/publish/SHA256SUMS.txt`, holding exactly the four artifacts this
release publishes, one line each. Run it after section 6, because it names the Linux archive that cut
produces:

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

## 8. The manifest the release publishes

`dist/manifest.json` is generated by `tools/build-manifest.py`, and it is not inside any package or any jar: the jars
carry `edition.txt`, `editions.json`, `credits.json`, the third-party notices and the preview index, and the build
record sits at the package root (Max and Infinity only). The manifest is published beside the release, and it is what
the site and the installers read.

It names the tree it came from in `source_commit`, and that field is the whole reason this section exists. The copy in
`dist/` on 11 December names `33abb50` and was generated at 01:43 that morning, so it predates every cut this release
publishes. A manifest that describes a different tree than the packages beside it is the same defect as a catalogue
that lists installers nobody can download, and it is the easiest one to miss because every other number in the
release is right.

Regenerate it after section 6 and before anything is uploaded, with `HEAD` at the frozen commit, because the script
takes the commit from the checkout rather than from an argument:

```
git checkout <the frozen commit>
python3 tools/build-manifest.py --out dist/manifest.json \
  --base-url <the URL the artifacts are published under>
git checkout <the packaging commit>
```

**Stop condition.** `jq -r .source_commit dist/manifest.json` must equal the frozen commit, and the run does not
proceed to any upload until it does. If it names the packaging commit, the generator ran on the wrong tree: stop and
report which commit it named. The field is `git rev-parse --short HEAD`, so compare it with
`git rev-parse --short <the frozen commit>`, not with the full SHA.

**What the manifest does and does not carry at this revision**, so a gap is not read as a missing artifact: it lists
`desktop.core` measured from `build/ryxo.jar` - the jar the last cut left in the tree - and the four installer rows,
which carry no file and say so, because `tools/components.json` declares no paths for them. The four published
archives' byte counts and sha256 values live in `dist/publish/SHA256SUMS.txt` from section 7, not here. If the
installer rows should carry the archives' bytes and hashes, that is a `tools/components.json` change and belongs to
the publisher, not to a freeze run.

## 9. The download pages, when the publisher authorises the upload

Nothing in sections 0-8 uploads or deploys anything. This section is the publish step, and it runs only when the
publisher has said the release may go out.

Four pages describe a release, all four are hand-written, and all four carry the build number, the file names and the
byte counts typed into them:

- `ryxo.surge.sh/download.html` - the three Windows editions with their sizes, linking the download host.
- `ryxo.surge.sh/desktop/download/windows.html` - the three Windows editions with direct asset links.
- `ryxo.surge.sh/desktop/download/linux.html` - the Linux package with its size and its direct asset link.
- `dsx-downloads.surge.sh/` - all four files with their sizes, linking the asset URLs.

Miss one and the site keeps offering the previous build while the assets have moved on. So the pages are rewritten
before the upload and swapped with it, not after. `packaging/make-download-pages.py` takes a saved copy of each page
as it is served, replaces exactly the names, the byte counts (the plain form and the one-decimal MB form) and the
build number, and refuses to write anything if an old value survives or a new one is missing. The byte counts come
from the archives on disk and are checked against the publish sums file, so no page can print a number that disagrees
with the file it links.

```
python3 packaging/make-download-pages.py --sums dist/publish/SHA256SUMS.txt --dist dist \
  --from-build <the build the pages carry now> --to-build <this build> \
  --replace-size <old>=<new> --replace-size <old>=<new> \
  --replace-size <old>=<new> --replace-size <old>=<new> \
  --outdir /tmp/pages-<build> \
  --page /tmp/live/download.html --page /tmp/live/windows.html \
  --page /tmp/live/linux.html --page /tmp/live/host.html
```

**Stop conditions.** A page that names none of this build's archives, a size replacement whose new value is not one of
the archives, a replacement count that does not match the archive count, an old value left in the output, a page that
prints a byte count belonging to no archive of this run, or a page with one cell holding more than one byte count -
each one stops the step, all of them are reported together, and the run does not upload.

Two more, about content rather than numbers, because a rewrite that drops an instruction is the silent regression this
whole step exists to prevent:

- the Linux page must still carry the launcher instruction - the file is checked for `bin/ryxo` and
  `chmod +x bin/ryxo`, not for any particular wording, since the wording may change and the instruction may not;
- the root download page must still link the Linux page (`desktop/download/linux.html`), or the instruction exists
  where nobody arrives.

Both are refusals, not warnings. If either fires at the freeze, the fix is to deploy the page content first, not to
rewrite around it.

The two before those exist because of `site/index.html` in this repository, which is **not** an input to this step and
must not become one. Its Linux row prints 88,471,091 bytes for a package that is 868,416,022 - wrong by an order of magnitude -
and its Windows cell holds three byte counts stacked with no edition attached to any of them, so no rewrite can make it
say which number belongs to which file. A page like that is rebuilt, not rewritten, and the script refuses it rather
than writing correct numbers into a structure that cannot carry them.

Read the four files in the output directory before anything goes out: the diff must touch only names, sizes and the
build number.

The pages are deployed by the publisher, from wherever the site is authored. This machine holds no surge credentials
and none should be put on it. What the release carries is the four archives, `SHA256SUMS-2.0.0-<build>.txt`, the same
file under the plain name `SHA256SUMS.txt` so the obvious URL is never stale, and the release body rewritten for this
build: the body is the first thing a visitor reads on the release page, and it is where the previous build's byte
counts came from.

## 10. The hosted install check has never run

`.github/workflows/windows-install-check.yml` was repointed on 11 December: it used to download a `RyxoSetup.exe`
that has never existed on the host, and now it resolves the newest published Lite package from the public download
release, unpacks it, runs `Setup.cmd /install /quiet`, and keeps the shortcut, uninstall-entry, window and screenshot
checks. Its first printed line names the artifact shape it tested.

**It has not executed once, and the reason is this repository, not the account.** Every job in this private
repository is refused before its first step, with this annotation:

> The job was not started because recent account payments have failed or your spending limit needs to be increased.
> Please check the 'Billing & plans' section in your settings.

Measured on 11 December: the last 100 runs of this repository are 96 failures and 4 skipped, with no success at all,
and the failures reach back past 2026-12-10T23:43Z. The same account's public repositories run normally - the Windows
proof harness in `sunjinoo/ryxo-windows-verification-harness` completed a 67-step job on a GitHub-hosted runner at
2026-12-11T06:10:49Z, the same second a run in this repository was refused. Private repositories are metered; public
ones are not. So the `windows` workflow failures here are not code failures, and this check is unvalidated by a run
until one completes in this repository. What to do about it - pay for private-repo minutes, or make this repository
public - is the publisher's decision, and billing is not something this runbook touches.

`sunjinoo/ryxo-windows-verification-build`, which holds the 9-10 December test packages, is private as of
14 December 2026: a harness run that needs one of those packages has to authenticate with a token, because an
anonymous download URL for it returns 404.

## 11. Reading GitHub: the API is the authority, a fetched page is a cache

Twice on 11 December a page-fetching tool returned a copy that no longer existed. The `dsx-downloads` root came back
as a "staging" page listing Linux artifacts only, while the live page was the build-69 one; and the `v2.0.0` release
page came back with its previous body, the build-1 text with 96,265,807 bytes, minutes after the body had been
replaced - the API and a direct HTTP fetch of the same URL both showed the new text.

So: **for anything on GitHub, the API is the authority.** A claim about what a release page, a release body, an asset
list or a workflow run says comes from `api.github.com`, or it is labelled as a cached read and carries no weight. The
same applies to a release's assets: their names, sizes and `digest` fields are read from the API, never from a rendered
page. A reviewer who reports a defect from a fetched page may be reporting something that was already fixed, and a
report that cannot say which of the two it read is not evidence either way.

## 12. Two checks that lied, and why

Both were found on 11 December while re-cutting Lite, and both are worth a line because neither is guessable from the
symptom.

**A record signed into a tree that is then rebuilt never reaches the package.** The Windows cutter signed
`build-record.json` into the staging tree early, and the asset copy that runs afterwards rebuilds that tree, so the
record was gone by the time the zip was made. The zip is now signed immediately before it is written, and the zip
itself is listed and checked for `build-record.json`, so a record that does not ship fails the cut.

**`unzip -l "$zip" | grep -q` fails a correct package under `set -o pipefail`.** `grep -q` exits at the first match,
`unzip` is still writing, the write gets SIGPIPE, and with `pipefail` the pipeline reports failure - so the check
said "carries no build-record.json" about a zip that carried one. Any listing check now writes to a file first and
greps the file: `unzip -l "$out" > /tmp/list.txt || refuse`, then `grep -q ... /tmp/list.txt`.

## 13. Replacing an asset, and the transport that failed

A published package sometimes has to be replaced under the same name. Three things about that are not obvious, and all
three cost time on the night of 11 December 2026.

**The order is delete, then upload, and the window between them is a dead link.** GitHub returns 422 `already_exists`
for an upload whose name is already on the release, and the existing asset is untouched by that attempt, so the old
file has to go first. The delete returns 204 and the asset is gone immediately; the URL the page links returns 404
until the upload returns 201. On 11 December the two zip links were dead for four minutes because the upload failed
after the delete had succeeded. If an upload fails there, say so at once with the exact times rather than retrying
blind: the alternative to a missing asset is a wrong one, and only the second is silent.

**Uploads go to `uploads.github.com`, never `api.github.com`.** A POST to `api.github.com/repos/OWNER/REPO/releases/ID/assets?name=NAME`
answers `404 Not Found`, which reads like a missing release or a bad token and is neither. The listing, the delete and
the PATCH all live on `api.github.com`; only the bytes go to the uploads host.

**A large body over HTTP/2 dies with curl exit 92.** Uploading the 170 MB and 341 MB packages with curl's default
negotiation ended in an HTTP/2 stream error after the server had accepted the request, so the exit code was 92 and the
asset was simply not there. `--http1.1` and `-H "Expect:"` make the same upload work first time. Both are in
`upload-release-assets.sh` now; a hand-written curl without them is how this recurs.

After any replacement, check the served file, not the upload response: a HEAD on the download URL for its
`content-length`, and the API asset's `digest` against `sha256sum` of the local file. Then regenerate everything that
quotes the package - its `.txt` receipt, the sums file, the release body and the page's size line - because each of
those carries the old hash and none of them fails loudly when it is stale.

## 14. The order that would have caught it

On 11 December two packages were cut, uploaded to the real release and announced, and then failed their install on a
real Windows machine at step 3/8: "no installation mode was chosen, so nothing was copied". The cause was one switch.
`/install` used to mean "install with the defaults"; the new installer routes it to the same step as the menu and that
step refuses to copy without a mode, so every scripted install stopped there. Static checks could not see it: the
include was present, the lint was green, the jars matched entry for entry. Only running it could.

So the order is fixed, and it is not a preference:

1. cut, and write the receipt;
2. upload the zips and receipts to a `verification-fixture-<rev>` prerelease, marked as a testing artifact, never to
   the real release;
3. install both packages on a real Windows machine from those URLs, and record what each one did;
4. only a green install promotes the same bytes, by delete-then-upload, to the real names;
5. then the sums, the receipts, the body and the page size lines, in that order, each verified against the served file.

A package that has not been installed has not been tested, whatever the lint says. The upload is not the end of the
build; it is the last thing that happens.

## 15. Count the payload, and check which way the prune goes

An exit code said the installer had succeeded on a package that installed nothing, and the same exit code said it had
succeeded on one that removed the very groups the chosen mode carried. Both were green. What caught them was arithmetic
on the package, and one static question about polarity.

**Count the payload before the install, and give the runner the number.** The package knows what a complete install
looks like: every file in the zip. On build 96 that is 897 files for Lite and 931 for Max, of which 203 are the
application, runtime and libraries, and the rest are the groups. So a Complete install must land 897 / 931 plus whatever
the installer writes itself, and a Minimal install must land 203 / 203. A count that comes back 203 on a Complete
install is the prune inverted; a count that comes back 0 is the copy never running. Neither needs a log to read.

**Check the polarity, not just the reachability.** The prune compares the mode's group list with and without a group:
chosen leaves the list different, unchosen leaves it identical. The jump belongs on `if not`, so a chosen group falls
through to the removal and an unchosen one leaves. The shipped build had it the other way round and removed exactly
what Complete carries, while the subroutine was reachable, labelled and looked right. A check that only proves the
subroutine can be reached passes that. `setup-lint.py` now judges both arms and refuses the inverted one.

The general shape, worth keeping: a check that proves a step *runs* is weaker than a check that proves what it *does*.
Where the second is possible, do the second.

## The suite runs at the frozen commit, the cut runs from the branch

The cutter compares the tree it is cutting with the tree the suite recorded, and the suite records the tree of
HEAD. Once a packaging commit exists on top of the frozen commit, HEAD's tree is the packaging tree, so a suite run
from the branch tip can never satisfy that gate. The order that works, and the only one:

1. commit the source changes; that commit is the frozen commit
2. `git checkout <frozen commit>` - detached, clean tree
3. run `tools/selftest.sh` over the whole list in as many chunks as it takes; every line lands in `.suite-trees`
4. `git checkout <branch>` and cut with `PKG_BASE_COMMIT=<frozen commit>`

The receipt is local and gitignored; it is regenerated by every suite run and it is never edited to make a cut
possible. If the ranges do not cover the list, or a line records a failure, or a line names another tree, the cut
refuses - which is the whole point of it.

`tools/selftest.sh --no-build` also refuses when `build/test-build.flag` is missing, because a cut leaves a package
jar in `build/` and a package jar is not the tree: three tests answered differently on the same commit because of
that on 24 December.
