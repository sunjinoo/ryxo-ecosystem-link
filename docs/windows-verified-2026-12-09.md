# The verified Windows result, and exactly what it covers

## The verified build

| Field | Value |
|---|---|
| Commit | `d4524fe` (branch `ryxo-desktop-final`) |
| Tag | `windows-appimage-green-d4524fe` (pushed to the remote) |
| Workflow run | 48192088371 |
| Run URL | https://github.com/sunjinoo/desktop-studio-x/actions/runs/48192088371 |
| Runner | `windows-latest`, headless, default GitHub Windows Server image |
| JDK | Temurin 17.0.21 |
| Artifact | `ryxo-desktop-windows` (the jar, the self-test log and the launch screenshot) |
| Output type | **jpackage app-image**, not an MSI |

Every step of that run passed: set up job, checkout, record the environment, setup-java, build the jar, check the
component manifest against the files, run the application's own self-test, build the app-image with jpackage, start
the application and capture the screen, upload the artifact, then the post-job steps.

## What that proves

- The jar builds from that commit on Windows.
- The component manifest matches the files in that build.
- All nine test programs pass on Windows: SelfTest at 190 passed and 0 failed, and SkinFormTest, EditionTest,
  SensorsTest, BackupTest, ComponentTest, ThemeContrastTest, SkinDistinctTest and WeatherLocalisationTest each ending
  "all checks passed". The POSIX-permissions check prints SKIP with its reason on Windows instead of throwing.
- jpackage produces a runnable app-image from that jar.
- The packaged application starts and is captured on screen.

## What it does not prove, and must never be read as proving

- **No MSI.** The output is an app-image. Installation, extraction, upgrade, repair and uninstallation of an MSI are
  **WINDOWS-UNVERIFIED**. An app-image run is not evidence about an installer.
- One headless runner. It shows the app starts and draws, not that every page, studio, skin, widget or integration
  behaves on a real desktop.
- Lite and Max were not packaged or exercised in that run; it built the tree's default output.
- Nothing about macOS or Linux runtime behaviour follows from it.

## The runs before it, for the record

| Run | Commit | Result | Cause |
|---|---|---|---|
| 48190254849 | `f0ae3e4` | red at self-test | Two POSIX-only assertions: `Files.getPosixFilePermissions` threw on Windows, and a sensor-reason check asserted a path that Windows deliberately does not quote. Both were test defects, fixed in `b3b3151`. |
| 48191557808 | `80df9a1` | red at self-test | The step's own wrapper: PowerShell `-match 'FAIL'` is case-insensitive, so it matched SelfTest's "passed: 190 failed: 0" and a check named "a payload that fails its checksum is refused". Two passing programs were scored as failures. Fixed in `d8aaf8f`. |
| 48191896171 | `d8aaf8f` | red at jpackage | PowerShell consumed `-Dprism` from `--java-options -Dprism.order=sw`; jpackage reported `Invalid Option: [.order=sw]`. Fixed in `d4524fe` by quoting the option. |
| 48192088371 | `d4524fe` | **green** | The verified build above. |
