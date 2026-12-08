# Windows verification checklist

Two ways to run this: on GitHub's hosted Windows runner, and by hand on a real Windows machine. The runner proves the
build and the self-tests on Windows; it cannot prove a desktop session, a GPU, or anything in the consumer shell.

## A. On GitHub's hosted runner (free)

Workflow: `.github/workflows/windows-final-verify.yml`, in `sunjinoo/desktop-studio-x`, branch `main`.

1. Push the branch (or open a PR into `main`). The workflow triggers on `push` to `main` and on `workflow_dispatch`.
2. For an installer run, dispatch it with `package_url` and `package_sha256`; the job checks the hash before running the
   package. Leave them empty to only build, self-test and launch.
3. What it does, in order: records the runner image and the commit; installs JDK 17; builds the jar with
   `packaging/build-ci.sh`; runs the application's own self-test plus `SkinFormTest`, `EditionTest`, `SensorsTest`,
   `BackupTest`, `ComponentTest`, `ThemeContrastTest`, `SkinDistinctTest`, `WeatherLocalisationTest`; generates and
   checks the component manifest; starts the application under software rendering and confirms a window appears; and,
   when a package URL is given, installs it, checks the files it writes, checks the uninstall entry, uninstalls it and
   checks user data survived.
4. Record the run URL, the job names and the per-step result. Anything the runner cannot exercise stays
   WINDOWS-UNVERIFIED.

## B. By hand on a real Windows machine

Run these in order and keep the output; each step names what it proves.

1. **Clean install, Infinity.** Install `ryxo-desktop-infinity-<version>-windows-x64.exe`. Expect: the app opens, the
   first-run screen appears once, no elevation prompt. Proves: installer runs and the app starts.
2. **Edition boundary.** Install Lite and Max on the same machine, one at a time. Expect: each opens, and a page the
   edition does not carry is absent, not greyed. Proves: edition packaging.
3. **Theme rendering.** Switch through 20 themes spanning the eight clock faces. Expect: no clipped text, no invisible
   controls, Arabic themes mirror the interface. Proves: rendering on real Windows fonts and DPI.
4. **Widgets and a second display.** Drag a widget to the second monitor, restart the app, confirm the position
   survived. Unplug the second monitor, restart, confirm the widget comes back on screen. Proves: multi-monitor and the
   clamp.
5. **Media widget.** Play a track in any player that publishes MPRIS-equivalent Windows media sessions, confirm title,
   length, position and the three controls. Proves: the media path on Windows.
6. **Gaming Center.** With Steam, Epic and GOG installed separately, confirm each library is discovered, a profile
   applies, launch works, and closing the game returns the profile. Proves: per-launcher support.
7. **GPU and FPS telemetry.** On a machine with a GPU: confirm FPS, frame time, 1% low, GPU load and temperatures, or
   confirm the interface says "not available" rather than inventing numbers. Proves: telemetry honesty.
8. **Integration Manager.** With Desktop Infinity and AI Infinity installed: integrate, check status, disable, re-enable,
   remove. Then repeat with the mismatched editions and confirm it refuses with a clear reason. Proves: the nine
   combinations, at least the two that must work and the ones that must refuse.
9. **Audio.** Play a Lisa answer through the selected output device, switch devices, stop mid-sentence. Proves: real
   audio, not a file written to disk.
10. **Repair and interrupted install.** Interrupt an install, then run repair, then uninstall. Expect: no half-written
    state left behind, user data preserved. Proves: recovery paths.
11. **Defender and SmartScreen.** Confirm the build runs without asking anyone to disable either. The installer is
    self-signed, so SmartScreen will show an unknown-publisher warning; that is expected and must be stated, never
    bypassed by instructing anyone to weaken security.

## What stays WINDOWS-UNVERIFIED until this runs

Every step above, plus the Windows installer build itself, which needs Windows jmods this environment does not have.
