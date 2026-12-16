# The Windows installer

One download per edition. Each download is the whole product, and the installer is inside it. Nothing is fetched at
install time: no download, no update check, no network connection of any kind, before, during or after the install.

## What the buyer does

1. Download one file: the edition's zip.
2. Extract it (Windows can do this itself: right-click, Extract All).
3. Run `Setup.cmd` in the folder it made.

That is the whole install. The folder also runs without installing: `Ryxo.cmd` starts the app in place, from the
extracted folder, with nothing written outside the user profile.

## Switches, for a script

A double-click gets the menu. A script uses a switch, and then the Setup asks nothing and waits for nothing:

| Command | What it does |
|---|---|
| `Setup.cmd` | the menu |
| `Setup.cmd /install [lite\|max\|infinity] /quiet` | installs, no questions. Naming an edition other than this package's is refused rather than installed |
| `Setup.cmd /uninstall /quiet` | removes, no questions |
| `Setup.cmd /check` | reports on the folder and the machine, then exits |
| `Setup.cmd /help` | the switches and the exit codes |

`/quiet` means no question and no key: every prompt in the file sits behind a check that a person is at the menu, so
nothing can sit waiting on a terminal that will never answer. It does not mean silence: every step still prints a line.

Exit codes: 0 done, 1 bad usage or the wrong edition, 2 the folder is not a complete package, 3 the jar is not the file
this Setup was cut with, 4 the checksum tool did not run, 5 the copy failed, 6 the files could not be moved into place,
8 some files could not be removed, 10 the install folder is in use by a program running from it. Code 6 also covers an install that could not write its uninstaller beside the
settings, and an uninstall that had to write one and could not. A failure
prints the step it failed at, by number.

An uninstall that finds nothing to remove exits 0. Nothing left is the end state that was asked for, so it is not a
failure, and Add or remove programs must not report one. Exit code 7 used to mean that case; it is no longer used.

### When the install folder is in use

A program working inside the install folder stops that folder being moved aside, and an install over the top of it used
to put the new tree inside the old one and print Installed: 945 files became 1889, with a `Ryxo-staging` folder nested
inside the root. That is fixed at the promote step, which now checks that the folder it is replacing actually moved,
stops anything running from inside it, retries three times, and refuses rather than nesting. The refusal names the
folder, says the folder is in use by a program running from it, says to close RYXO and anything it started, says nothing
was installed and the copy in place keeps working, and returns exit code 10. The result is then proved rather than
assumed: `Ryxo.cmd` at the top of the folder and no staging tree inside it.

## What a run prints

    [1/8] checking this folder is a complete package
    [2/8] checking lib\ryxo.jar against the checksum this Setup was cut with
    [3/8] copying the package to C:\Users\<name>\AppData\Local\Ryxo-staging
          this takes a moment; a line appears for every file copied
          source      : [D:\<where the zip was extracted>\]
          destination : [C:\Users\<name>\AppData\Local\Ryxo-staging]
          running     : xcopy "D:\<...>\*" "C:\Users\<name>\AppData\Local\Ryxo-staging" /E /I /H /Y
    <one line per file, from xcopy, ending in "565 File(s) copied" for Lite>
    [4/8] checking the copy against the same checksum (a few seconds on a 130 MB file)
    [5/8] moving the copy into C:\Users\<name>\AppData\Local\Ryxo
    [6/8] Start menu entry: Ryxo
    [7/8] registry entries: start with Windows, and Add or remove programs
    [8/8] done

    Installed. Ryxo Lite 2.0.0 is in C:\Users\<name>\AppData\Local\Ryxo
    the log of this run: C:\Users\<name>\AppData\Local\Temp\ryxo-setup.log

Step 3 prints no file count and compares none. xcopy's own summary is the progress, and xcopy's exit code is the
judgement: 0 is success, and a failure names the code it got. If the copy fails, the line reads

    step 3/8 failed: the copy did not finish.
    xcopy returned [5]: 0 is success, 1 no files found, 2 stopped, 4 it could not start, 5 a write failed.
    source      : [D:\<where the zip was extracted>\]
    destination : [C:\Users\<name>\AppData\Local\Ryxo-staging]
    the partial copy in [C:\Users\<name>\AppData\Local\Ryxo-staging] was removed

Every refusal from step 3 on removes the partial copy and says what it did with it, on its own line: either that the
folder was removed or, when it could not be, that it is still there and can be deleted by hand. Before this, three of
those refusals deleted the folder without saying so and three left it in place without saying so, and a refusal that
left 130 MB of a failed install in the profile with no line about it is the kind of thing a person finds weeks later.

Each refusal names the step and the check that refused it. That is not decoration: on the 2.0.0 package a jar that
matched printed a build-record failure at step 2, and a jar that did not match walked to step 4 and was refused there
with a message about the copy, so the two lines a buyer read named the wrong check both times. Step 2's record check
now compares the record against the hash of the jar that is in the folder, read out of `certutil` on that file, and the
jar check compares that same hash against the value this Setup was cut with. Two questions, two answers: "is this the
jar we cut" and "does the record name the jar that is here". The 2.0.0 code compared the record with the stamped value
and nothing with the jar on the disk, so a record naming the file beside it was refused and a record naming the stamped
value was accepted whatever the jar was. A checksum result that is none of 0, 1 or 3 gets its own line and exit code 7
rather than being reported as a missing `certutil`.

## The log

Every run writes `%TEMP%\ryxo-setup.log`, one line per step with the values it used, and prints the path at the end
and on every failure. A console scrolls and a buyer cannot be asked to reproduce a run; this file can be read instead.
It records the edition, the version, the package folder, the install folder, the staging folder, the switches, each
step, the exit code of the copy, the result of both checksum checks, and the values a failure used. A machine whose
`TEMP` cannot be written loses the log and nothing else: every write to it is allowed to fail.

## Starting the app

`Ryxo.cmd` hands its own folder to `bin\launch-hidden.vbs`, which starts the runtime by full path from that folder. It
does not use the folder the launcher happened to be started in. It did, by mistake: the test for the runtime read a
variable that is only set further down, so the path it tested was relative to the caller's current folder. From the
extracted package that folder is the package, which is why a double-click worked and hid it; an installed copy started
from anywhere else reported `the runtime it carries is not there` while printing the correct path underneath. The test
now names the folder the launcher sits in.

## What Setup.cmd does

- Checks that the folder is a complete package: `Ryxo.cmd`, `lib\ryxo.jar`, `runtime\bin\java.exe`,
  `runtime\bin\javaw.exe`, `runtime\lib\modules` and `bin\launch-hidden.vbs` must all be there.
- Checks that `lib\ryxo.jar` is the file this package was cut with, by comparing its SHA-256 with the value stamped
  into `Setup.cmd` when the zip was built, and that `build-record.json` names that jar - the one on the disk, not the
  stamped value - so the identity the app presents matches the files beside it. A folder that lost or damaged a file in transit is refused, not installed.
  The comparison is made with `certutil -hashfile`, a plain program in `System32`, and the Start menu shortcut is made
  by `wscript.exe`, Windows' own script host. Neither is a PowerShell cmdlet or a module, so a caller's environment
  (`PSModulePath`, execution policy, a stripped `PATH`) cannot change the answer. An earlier version used
  `Get-FileHash`, and on an image whose `PSModulePath` pointed elsewhere the cmdlet was simply absent: the hash came
  back empty and a clean download was refused as damaged.
- Copies the folder to `%LOCALAPPDATA%\Ryxo-staging`, re-checks the copied jar's checksum, then moves it into
  `%LOCALAPPDATA%\Ryxo`. The copy is `xcopy` with `/E /I /H /Y`, and it prints its source, its destination and the
  exact command line before it runs, with the two values in brackets so an empty one cannot read as a number or as
  nothing. The copy is judged by xcopy's exit code, and the payload is proved by the checksum of `lib\ryxo.jar`
  before the copy and again on the copy that landed in the staging folder.
- Counts nothing, and lists no directory. Three earlier versions of step 3 judged a good copy by a number and were
  wrong every time: one expected 609 files where the copy moved 565, because the count came from a directory listing
  that counts folders as well as files; the next printed an empty count after a copy that had worked. A number cannot
  prove anything the checksum does not prove better, so the counting and the enumeration are gone, and the cut refuses
  a Setup that contains either. An existing installation is moved aside and put back if the new one cannot be moved into
  place, so there is no half-installed state.
- Writes the Start menu entry, the Start-with-Windows entry and the Add or remove programs entry (below).
- Offers to start the app.

It makes no network call of any kind. A search of the shipped `Setup.cmd` for a URL, `Invoke-WebRequest`,
`Start-BitsTransfer`, `bitsadmin`, `curl` or `wget` finds nothing, and the packaged copy is the only thing that runs.
(`certutil` appears, but only as `certutil -hashfile`, which reads a local file and touches no network.) The build
refuses to cut a package whose `Setup.cmd` mentions PowerShell or a cmdlet anywhere outside a comment, so this cannot
creep back in.

### Two failures, told apart

The checksum step can fail in two ways that need different words, and it used to say the same thing for both:

- **The file is not the one this Setup was cut with.** The hash was computed and it is different: the folder was
  changed or damaged after download. The buyer extracts the zip again.
- **The check could not be made at all.** `certutil.exe` is missing from `System32` or did not run. Nothing is wrong
  with the downloaded file, and the message says so and names the path to look at.

## Where it installs

`%LOCALAPPDATA%\Ryxo`, that is `C:\Users\<name>\AppData\Local\Ryxo`. Per user, no administrator rights. Settings, logs
and the wallpaper backup live beside it in `%APPDATA%\Ryxo` and survive an uninstall.

**Installing one edition over another replaces the installation folder; it never merges into it.** The promote step
moves the previous installation aside, moves the new tree into place, and then deletes the one it moved aside, so an
edition that carries fewer files leaves none of the larger edition's files behind. That is what makes Lite over Max and
Infinity over Lite come out clean in both directions, and it is why the per-edition settings in `%APPDATA%\Ryxo` are
untouched: they are outside the folder that is replaced. `InstallOverTest` pins both halves - the leftover count after
a smaller tree is installed over a larger one, and the settings file read back unchanged - and it fails if the promote
step is changed into a copy-over or stops deleting the previous tree.

**One consequence to keep in mind for anything that writes into the folder.** Because the tree is replaced rather than
merged, a file the app creates inside its own folder is gone at the next install: not preserved, not carried across.
Settings, logs and the wallpaper backup live outside it in `%APPDATA%\Ryxo`, so nothing of the person's is lost today.
A portable copy is the case that would differ, because it keeps its data in a `data` folder beside the launcher: an
upgrade run against such a copy would delete that data along with the old tree. If portable data ever becomes a real
mode, the promote step has to carry that folder across, and a test has to pin it, the way `InstallOverTest` pins the
two halves above.

## The Start menu entry

The entry is named **Ryxo**: `%APPDATA%\Microsoft\Windows\Start Menu\Programs\Ryxo.lnk`, pointing at
`%LOCALAPPDATA%\Ryxo\Ryxo.cmd` with the product icon and the install folder as its working directory. No desktop
shortcut is made, so the buyer's desktop is left as it was. The app also writes itself into
`HKCU\Software\Microsoft\Windows\CurrentVersion\Run` as `Ryxo`, so the desktop is customised when the PC opens; the
app's own Settings - Startup switch removes that entry.

## Add or remove programs

The install writes one entry under `HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\Ryxo`:

- Display name: `Ryxo 2.0.0 (Lite)`, `Ryxo 2.0.0 (Max)` or `Ryxo 2.0.0 (Infinity)`
- Version `2.0.0`, publisher `Mohamed.A.F`, install location, the product icon
- `UninstallString`: `"<install folder>\Setup.cmd" /uninstall /quiet`

**Add or remove programs runs the same removal the menu does, including the process-id stop.** `/uninstall` asks
nothing beyond the confirmation Windows has already shown, then:

1. Stops the running copy, by the process id the app wrote to `%APPDATA%\Ryxo\desktop-layer.pid`, and only when that
   id is a number and the process holding it is `java.exe` or `javaw.exe`. With no pid file, or a pid that is not a
   running Java process, nothing is killed and it says `No running copy to stop`.
2. Hands the buyer's own wallpaper back, if RYXO is holding it, by running the app once with `--restore-wallpaper`
   while the app is still on disk.
3. Deletes the Start-with-Windows entry, the Start menu shortcut, the desktop shortcut if one was ever made, the Add
   or remove entry and the install folder. Settings in `%APPDATA%\Ryxo` are kept.

   The Start-with-Windows value is the one the app writes, not only the one Setup writes. The app creates
   `HKCU\...\Run\Ryxo` itself the first time it starts, pointing at `javaw.exe --tray`, so a value can be there with
   nothing installed behind it; left alone it would relaunch a deleted app at every sign-in. Every removal path clears
   it, including the path where nothing else is left to remove, and the Startup-folder entry an earlier build used is
   cleared with it.

A batch file cannot delete the folder it is being read from: cmd wants the next line, the folder is gone, and the run
dies with `The batch file cannot be found` after doing all of the work. So `/uninstall` always hands off to a working
copy first, before anything is removed.

**The copy is written at install time, in step 8.** That is the whole of it: the installer creates `%APPDATA%\Ryxo` if it
is not there, copies itself to `%APPDATA%\Ryxo\ryxo-uninstall.cmd`, checks the folder and the file are on disk, and
fails the install with code 6 if either is missing. An install that cannot leave a way to remove itself is a failed
install, and the buyer finds out then rather than a year later. The folder is the one this removal is built to leave
alone, because it holds the buyer's settings.

Nothing in that step is judged by `ERRORLEVEL`. A copy into a folder that does not exist prints `0 file(s) copied.` and
`The system cannot find the path specified.` and still returns 0, and a redirect that fails does the same, so the step
creates the folder, copies once, and then asks the disk whether the folder and the file are there. The folder is made
with `mkdir "%APPDATA%\Ryxo"`, with no trailing backslash inside the quotes, and checked as `"%APPDATA%\Ryxo\."` for
the same reason. The command it runs is printed before it runs and its errors are left on the screen.

Then:

1. `/uninstall` checks that the copy is there and hands off to it. It writes one only when an install made before this
   left none, and that path is as loud as the install's: the folder, the command, its errors, and the file checked
   afterwards.

   The copy is a copy of `Setup.cmd`, so it runs this same code and arrives back at the same handoff. Three things stop
   it handing off again, and each alone is enough: the copy is started with `/from-copy`, which the switch parser reads
   as a marker (not a switch for people) and which sends the run straight to the removal; a run whose own file is the
   copy sends itself straight to the removal; and the handoffs are counted in the environment, so a second one prints
   both paths and the count and exits 6 without starting another process. The `.14` uninstall had none of these in
   working order: it compared `%~dp0` with the settings folder and that operand ended in a trailing backslash inside
   quotes, so the comparison never matched, and the copy called itself 4,146 times in 300 seconds.
2. It starts the copy with `start /wait` and exits on the same line, so nothing here is read again once the folder is
   gone, and the code this process returns is the copy's own. That code is corrected once against the end state: if the
   install folder is gone, the run returns 0 whatever the copy said on the way out. A non-zero code survives only when
   something is still on disk, which is the one case worth reporting to Add or remove programs.
3. The copy removes itself when it finishes, and it does that on every exit, including a failed one: a run that could
   not remove the folder still must not leave the uninstaller behind. It is not this process that deletes the file.
   A batch file cannot delete the file cmd is reading, and the `(goto) 2>nul & del` trick that was meant to release it
   failed twice on Windows, leaving the copy behind and turning a clean removal into exit code 1. Instead a detached
   `cmd` waits two seconds, until this process is gone, and deletes the copy from outside it: no handle to release and
   no race. A copy that survives that for any reason - a locked file, an antivirus holding it - is swept by the next
   install in step 8, which clears both `ryxo-uninstall-*.cmd` and the fixed name.

**The exit code is read from the disk, not from the moment `rd` returned.** `rd /s /q` can return before the directory
is really gone, so a single look straight after it loses the race: the `.16` run removed everything and still exited 1.
The copy now reads the end state over five seconds, sets the exit code from that reading, and prints the decision
(`install folder gone: exit code 0`), and the handoff line prints the code it is about to return.

**The launcher never removes the folder it is being read from.** The installed `Setup.cmd` is the command Add or
remove programs runs, and it sits inside the folder the removal deletes. cmd reads a batch file a line at a time, so
once that folder is gone cmd cannot reopen its own script: the `.17` run removed everything and still came back as exit
code 1 with `The system cannot find the path specified.` twice, which was cmd failing on itself rather than the removal
failing. So the uninstall branch first copies itself to `%TEMP%\ryxo-uninstall-launcher.cmd`, checks the copy is there,
and re-executes from it with `/launched`; that copy does the work and returns its code. The source of that copy is
`%SELF%`, the path saved before the switch loop, never `%~f0`: `shift` moves `%0`, so a `%~f0` read after the loop
is the last switch. The run prints the resolved source and the resolved destination on their own lines, and both
go to the run log, so a run quotes each path as it was resolved. `%TEMP%` always exists and this
uninstall never removes it, so there is nothing to race. `/launched` marks the copy so it does the work instead of
re-executing itself, and a second re-execution is caught by a counter and fails loudly with both paths printed. That
counter is given a value before it is tested: the `.18` cut tested it with `if defined REEXEC_GEN if %REEXEC_GEN% GEQ 1`
before anything had set it, which stopped the batch file with `1 was unexpected at this time.` and made the removal
impossible on every entry point.

**Leaving the folder, and the two things that keep it from going.** Windows will not delete a directory that is a
process's current directory, and the uninstall starts in the folder it is removing: the installed `Setup.cmd` lives in
it. So the uninstall path does `cd /d "%TEMP%"` at its top, before the handoff, and again in the copy before anything is
removed. The other holder is the launcher: `bin\launch-hidden.vbs` waits for the app with this folder as its own
current directory, and when the app stops with an error it puts a box on the screen and waits for a person. The stop
therefore waits until the process is actually gone - `tasklist` on the pid, a second apart, up to ten - and the box is
closed by its own title before each removal attempt, so nothing of the launcher is left holding the folder.

The removal itself is five attempts a second apart. A folder held by a process that is only just exiting goes on the
next attempt. A folder held for good is not reported as "some files could not be removed": the run prints what is
still in the folder, the `javaw`, `java`, `wscript` and `cmd` processes still running, and the directory it is working
in, which is what names the holder.

The copy went in `%TEMP%` before, then in `%APPDATA%\Ryxo` under a process-id name. Both were written at uninstall
time, where the folder might not exist yet, and both judged the copy by a value that lied about it.

**A leftover folder is something to remove, not "nothing is installed".** Step 1 checks the install folder as well as
the registry. When the folder is there without `Ryxo.cmd` in it - an earlier removal that failed, an entry deleted by
hand, an install interrupted before it registered - the run says so, skips the process stop and the wallpaper handback
(they need the app's own files), removes the entries and the folder, and exits 0.

## How the package is built

`packaging/build-windows-edition.sh <lite|max|infinity>` cuts the edition, links the Windows runtime, copies the
launchers, and then bundles every asset a page reads, in the layout the app reads it from:

| In the package | Lite | Max | Infinity |
|---|---|---|---|
| `assets/renders/theme-N.jpg`, the 300 theme renders | yes | yes | yes |
| `assets/wallpapers/4K wallpapers/`, 14 full-size backgrounds | yes | yes | yes |
| `assets/video-wallpapers/`, three animated clips with their posters | no | yes | yes |
| `assets/cursors/`, `assets/sounds/` | yes | yes | yes |

It then stamps `Setup.cmd` with the edition name, the version, this cut's own package name and the SHA-256 of the jar it
just built, converts the launchers and the Setup to Windows line endings, and refuses to package if a placeholder is
left unstamped, a required file is missing, the Setup mentions PowerShell or a cmdlet, or one of nine checks in
`packaging/setup-lint.py` fails: a variable used but never set, a count taken from a directory listing, a value read in
the same block that sets it, a `goto`/`call` naming a label that does not exist, a value read on the line that tests whether it exists, a
`%0`, `%~f0`, `%*` or `%1`..`%9` read after the switch loop has shifted the argument list, a line after the
re-execution handoff, a label defined twice, or a failure label that sits immediately after a conditional `goto`.

The first of those exists because of a real defect: the `.7` Setup printed its destination correctly and then handed an
empty one to the copy, because the line above read `%STAGE_DIR%` and the copy line read `%STAGE%`, which nothing sets.
The second exists because three versions of step 3 judged a good copy by a number and were wrong. The third exists
because `%VAR%` inside a parenthesised block or a FOR body is expanded when the block is parsed, before it runs, so a
value the block sets is still empty at the read; those reads use `!VAR!` now.

The fourth check exists because the `.12` cut shipped a `goto :fail_no_copy` with no such label: a text replacement
matched the `goto :fail_promote` in the install path instead of the label it was meant to sit next to. The install
jumped into the uninstaller's copy-failure block and exited 6, and the uninstall died with `The system cannot find the
batch label specified`. A label that does not exist costs nothing to find at cut time and costs a Windows round to find
on a machine. The packaged `.12` Setup is refused by the check twice, once for each `goto`.

The fifth check exists because the `.18` package could not uninstall at all. Its uninstall read
`if defined REEXEC_GEN if %REEXEC_GEN% GEQ 1 goto ...` on line 749, and `REEXEC_GEN` is only set further down, after the
copy is made. cmd replaces `%VAR%` in a line before it runs any of that line, so the guard never got the chance to skip
anything: the test became `if defined REEXEC_GEN if  GEQ 1`, and cmd stopped the batch file right there. Every entry
point into the uninstall died at once with exit 255, empty stdout and one stderr line, `1 was unexpected at this time.`,
which is what the Windows run measured. The fix is the smallest one: `if not defined REEXEC_GEN set "REEXEC_GEN=0"` on
the line above the test. The check refuses the shape unless an earlier line gives the variable a value, which is why the
same shape at line 807 is left alone - `UNINST_GEN` is defaulted nine lines above it, so it is safe there. The packaged
`.18` Setup is refused by the check at line 749, and all three `.19` Setups pass it.

The sixth check exists because the `.19` uninstall could not start on any of the four entry points: each exited 6 in
about a second with empty stderr and the file's own line naming the cause, `copy /y "C:\quiet" ...` and
`The system cannot find the file specified.` The source was wrong because `shift` moves `%0` along with `%1`..`%9`, and
`%~f0` was read after the loop that parses the switches: it printed `C:\from-copy` on a run with three switches and
`C:\quiet` on a run with two. The path was already saved before the loop as `SELF`, and every later read now uses it;
the command line is saved the same way as `ARGS`. The check refuses a `%0`, `%~f0`, `%*` or `%1`..`%9` read after the
last `shift` - reads inside a label reached with `call :name` are that label's own arguments and are left alone - and
it refuses the shipped `.19` Setup at all twelve sites, including the one that broke it.

The eighth and ninth checks are the two that would have stopped the 2.0.0 package, and they are the reason the first
seven were not enough: every one of them reads the text, and this defect was in the control flow. At 2a5ae0c the
build-record check was inserted into the top of the success path, which did two things. It put a `:fail_record` block
directly after the branches on the jar's checksum, so a jar that matched - the result with no branch of its own - fell
into it, printed `step 2/8 failed: the build record in this folder does not name the jar it ships` about a folder whose
record was fine, and exited 9 on every Windows machine. And it added a second `:fail_mismatch` label above the real one,
and cmd resolves a label to its first definition: a jar that did not match jumped to a label that logged "the jar in
this folder is the one this Setup was cut with", ran the record check, passed it and installed the substituted jar. The
installer's integrity check failed open. The check that a `goto` names a label that exists cannot see either, because
both labels exist.

The eighth check refuses a label defined twice anywhere in the file. The ninth refuses a failure label that sits
immediately after a conditional `goto`, which is the fall-through shape: the condition not firing is what arrives at
the label. The success continuation is now a label of its own, `:hash_matched`, reached only by its own `goto`, and each
outcome of the checksum has its own branch - 0 continues, 1 goes to the mismatch block and exits 3, 3 goes to the
missing-tool block and exits 4, and any other value is treated as a failure rather than a pass. Both checks are proven
their own way: `tools/setup-lint-check.py` builds the shipped shape back into the current file, once as it shipped and
once as each half of it alone, and requires both refusals to fire on the defect and neither on the fixed file, and
`tools/setup-flow-check.py` walks the batch file's labels for every result of the checksum and the record check and
reports where the run ends. The control flow itself can only be proven on Windows, which is what the runner does.

The first three checks were written inside the PowerShell branch of this build until the `.10` cut, which means they
only ran when PowerShell had already been found. That is how the `.7` Setup used `%STAGE%` and was packaged anyway. All
nine now run on every cut, before the zip is made.

## Sizes, against what was asked for

| Edition | Asked for | This package | Short by |
|---|---|---|---|
| Lite | 250,000,000 bytes | 129,070,740 bytes | 120,929,260 bytes |
| Max | 500,000,000 bytes | 147,607,599 bytes | 352,392,401 bytes |
| Infinity | 800,000,000 bytes | 147,669,819 bytes | 652,330,181 bytes |

Sizes are of the published `.20` zips, measured on copies downloaded back from the release. Each package holds:

| Edition | Files | Folders |
|---|---|---|
| Lite | 565 | 45 |
| Max | 571 | 46 |
| Infinity | 571 | 46 |

Nothing is padded to close the gap. What is missing is content that does not exist in this repository:

- **The full-size background of each theme.** The 300 themes ship a thumbnail render each (38.7 MB in total, about
  129 KB each) and there are 14 full-size 4K backgrounds (12.7 MB). The resolution ladder the packaging comments
  describe - 1080p in Lite, 1440p in Max, all three in Infinity, as `assets/wallpapers/<theme>/<theme>-<res>.png` -
  is 0 files: no such folder exists. Real backgrounds for 300 themes at three resolutions is the one block of content
  that could close the gap, and it has to be produced, not packed.
- **Animated wallpapers.** Three clips exist (21.7 MB) and ship in Max and Infinity. There is one more 4K motion clip
  in the repository that no page reads.
- **The AI engines.** The small, medium and large engines are 0.5 GB to 8 GB, recorded in
  `packaging/components/engines.json` with sizes and checksums. They are in no package, so the assistant does not work
  offline in any edition. The in-app Components page that used to fetch them was removed from every edition in
  `2d1628f`, so nothing in the shipped build downloads them.

## Not tested

There is no Windows machine in this environment, so nothing here has run an install end to end. The repository's
Windows workflow does execute now: its runs on the buyer's runner produce real step output (`[1/8]`, `[2/8]`, then
`[3/8]` with xcopy's own summary), which is where the last three installer defects were found. Earlier text here said
that workflow never executed a step; that is no longer true and the sentence is gone.

What has been checked from this machine: the packaged `Setup.cmd` is stamped, has Windows line endings, contains no URL
or network command, uses one `xcopy` and no `robocopy`, contains no counting construct, sets every variable it reads,
and reads nothing inside a block that the block sets; the packaged `bin\launch-hidden.vbs` tests the folder it sits in
and never the current one; the tree it installs is complete and its jar matches the checksum stamped in its own Setup;
and each downloaded `.13` copy matches the release's `SHA256SUMS.txt`, passes the four cut-time checks, carries no
`%TEMP%` handoff, and carries the working copy in `%APPDATA%`, the leftover path, the self-delete and the Run-value
removal on every path. The install with the
network disconnected, the Add or remove entry, and the log file itself are the runner's measurement.
