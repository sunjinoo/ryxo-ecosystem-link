# Editions: what actually exists, 8 December 2026

Built from the code, the packaging scripts and the published artifacts, not from names or labels.
Nothing here was renamed, merged or removed.

## The five names, in one table

| Edition | Included | Excluded | Installation behaviour | Differences from the others |
|---|---|---|---|---|
| **Standard Edition** | Nothing. No artifact, label, installer entry, code path or document uses this name. | Everything. The name has no implementation behind it. | None. There is no package, no setup and no launcher that produces it. | It cannot be compared: there is nothing to compare it to. |
| **Mixed Edition** | Nothing published under this name. The nearest real thing is the unpublished full-edition tree at `build/full/ryxo` (1.13 GB), which holds both runtimes (`runtime-linux`, `runtime-win`), both JDKs (`jdk-linux`, `jdk-win`), the wallpaper pack, the offline docs and the SDK in one folder. That is a structural resemblance only; it is not named Mixed, it has no installer, and it is not in `dist/` or on the download host. | Everything that would make it a shipped edition: no label, no installer, no archive. | None. The tree has two launchers (`bin/ryxo`, `bin/ryxo.bat`) and must be copied by hand. | If it were ever published it would be the only package carrying two platforms at once, and the only one carrying the wallpaper pack. Today it is a build output. |
| **Lite** | The application jar (identical bytes to Full), the third-party libraries (OSHI, JNA, sqlite-jdbc, slf4j), javafx-base/graphics/controls, a jlink runtime with the smaller module set, the SDK folder (Linux zips), the notices, a README and a launcher. Published as `ryxo-2.0.0-infinity.1-linux-x64-lite.zip` (59,997,555 B) and `ryxo-2.0.0.1-infinity.1-windows-x64-lite.zip` (66,421,340 B). The payload inside `RyxoSetup.exe` (83,447,560 B unpacked, 196 files) is this same Lite set: it contains no javafx-media. | javafx-media and javafx-web; the `jdk.jshell` and `jdk.compiler` modules (Windows Lite also omits `jdk.javadoc`); the wallpaper pack; the offline docs; the bundled JDKs. | Windows: `RyxoSetup.exe` installs per user into `%LOCALAPPDATA%\Ryxo`, adds Start menu and desktop shortcuts, writes a `HKCU` Run entry and an uninstall entry. Unsigned. There is no edition choice inside the setup. Linux: unzip and run `bin/ryxo`. The AppImage and the .deb are separate Linux packages built from the same application. | Cannot compile plugins on the machine (no javac, no jshell). No JavaFX media or web classes. The application itself imports neither, so no in-app feature is lost today. No wallpapers, no offline docs, no JDK. |
| **Full** | Everything in Lite plus javafx-media, javafx-web, `jdk.jshell`, `jdk.compiler` (Windows also `jdk.javadoc`). Published as `ryxo-2.0.0-infinity.1-linux-x64-full.zip` (70,131,824 B) and `ryxo-2.0.0.1-infinity.1-windows-x64-full.zip` (110,840,283 B). | The published zips do **not** contain the wallpaper pack, the offline docs or a second runtime. Those exist only in the unpublished `build/full` tree. | Same launchers as Lite. `installer.cmd` offers it as option 1 and downloads the zip from the download host, verifying its SHA-256 before unpacking. | The only difference from Lite is those modules and jars. The application jar is byte-identical: 352,053 B in both Windows zips, 352,295 B in both Linux zips. |
| **Infinity** | Not a content profile. It is the release label for version `2.0.0-infinity.1`, carried in the window title, the tray tooltip, the About page, the header, the notices file, the READMEs, the installers and `release.json`. | Nothing is gated on it: no code branches on the word Infinity, so it adds no feature and removes none. | Applies to every artifact of this release, Lite and Full alike. | It is a name, not a variant. Every package published today is Infinity. |

## Two mismatches found while building this table

1. `packaging/windows/installer.cmd` tells the user that option 1 is the full edition "(everything, including
   wallpapers and both runtimes)". Neither published zip contains a wallpaper pack, and neither contains a second
   runtime: `unzip -l` finds zero wallpaper entries in both, and the Windows Full zip carries one runtime. The menu
   text is wrong; the packages are what they are.
2. The download host's landing page is still titled "DESKTOP STUDIO X - release artifacts (staging)" and still lists
   the old file names, sizes and checksums. The old name is therefore visible to anyone who opens the download link.

## What this means for the Standard / Mixed question

Standard and Mixed do not exist here under other names. Lite and Full are genuine feature combinations (runtime
modules and JavaFX jars differ), but both ship the same application and the same interface; the difference is what
can be done on the machine around it, not what the app shows. Infinity is a label on the release, not a variant.

So no existing edition is equivalent to either name. Nothing was renamed to make the table fit.
