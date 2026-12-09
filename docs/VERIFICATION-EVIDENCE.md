# Verification evidence ledger

The final verification phase asks for each result to belong to a commit and to a test that actually ran. This file is
that ledger: one row per result, with the commit it was measured against, the command or workflow used, and what it
proved. It is filled as work happens, not reconstructed at the end.

Status vocabulary is the one the verification phase uses: VERIFIED WORKS, VERIFIED PARTIAL, NOT IMPLEMENTED,
NOT TESTED, BLOCKED BY ENVIRONMENT. No percentages.

| # | What | Commit | How it was tested | Result | Status |
|---|------|--------|-------------------|--------|--------|
| 1 | Encrypted theme store: opaque names, authenticated encryption, round trip | 40278f2, extended at f6eacd7 | `java com.dsx.tools.ThemeVaultTest` | 24 checks, 0 failures. Stored bytes contain neither the id, the name nor the accent colour; the file name is a SHA-256 of the id; a composed theme keeps scope, base id and parts through the store; export is the only plain-JSON path | VERIFIED WORKS |
| 2 | Theme Studio page opens, renders and is reachable from the navigation | 00e0267, 316741e | `Main --view=themestudio --snapshot`, capture inspected | Page opens with its own rail entry and title; all cards render; captured twice, before and after removing the three dead controls | VERIFIED WORKS |
| 3 | No control exists for a property the renderer does not read | 316741e | Read `Theme.toCss`, the function that builds the running stylesheet, and checked every field it references | gradientAngle, uppercaseTitles and animated are serialised but never read, so their controls were removed rather than left inert | VERIFIED WORKS |
| 4 | Composition provenance survives storage | f6eacd7 | Three checks inside ThemeVaultTest | scope, baseId and target survive the encrypted store | VERIFIED WORKS |
| 5 | Studio composition through the running window (take a part, save, reopen) | f6eacd7 | Not run | The store round trip is proved; the click path is not | NOT TESTED |
| 6 | Single instance: a second launch asks the running copy to come forward and exits | 5675fbd | Two launches against one profile under Xvfb | Second launch exited 0; the first logged "brought it to the front" one second later | VERIFIED WORKS |
| 7 | One autostart mechanism per OS, carrying the layer flag | 5675fbd | Wrote the entry on Linux and read it back | Entry carries `--tray --desktop-layer` when the switch is on; the duplicate `--tray` the adapters used to append is gone | VERIFIED WORKS |
| 8 | Desktop layer starts when the switch is on, at login, hidden main window | 5675fbd | `Main --tray --desktop-layer` under Xvfb | "desktop layer: window opened"; the layer window measured 1600x1000 at 0,0 | VERIFIED WORKS |
| 9 | Windows desktop layer behind the real icons | 5a643bd, 1281dfc | Not run on Windows | Written against the documented APIs; never executed on Windows | NOT TESTED |
| 10 | Tray icon, close-to-tray | 5675fbd | Ran on this Linux desktop | No tray host here; the app says so and the window closes normally | BLOCKED BY ENVIRONMENT |
| 11 | Edition packages cut as one file each, archive replaced not merged | 61178cd | `build-edition.sh` for all three, measured with `stat` and `unzip -l` | Lite 162,908,317, Max 215,672,029, Infinity 436,730,923 | VERIFIED WORKS |
| 12 | Package size minimums (250,000,000 / 500,000,000 / 800,000,000) | 653741b | Measured the single downloaded file in bytes | Short by 87,091,683 / 284,327,971 / 363,269,077 | VERIFIED PARTIAL |
| 13 | 300 theme renders ship inside the packages | 653741b | `assets/renders` in the repo, packaging picks it up, `unzip -l` counts 314 files in Lite | 300 renders, 38,754,896 bytes, in every edition | VERIFIED WORKS |
| 14 | Video wallpapers ship in Max and Infinity | 653741b | `unzip -l` on both archives | Three 4K clips present in Max and Infinity, absent from Lite | VERIFIED WORKS |
| 15 | Windows launcher: a start that fails is reported instead of doing nothing | 257e23b | `java com.dsx.tools.LauncherScriptTest`, 21 checks, plus a read of both edition scripts | The double-clicked launcher starts no java itself and hands off to `bin\launch-hidden.vbs`; the app's output goes to `launcher.log`; a box carrying the exit code and the last 24 lines appears only on a non-zero exit; a missing runtime is named before anything starts; both edition scripts ship the script and give it Windows line endings | NOT TESTED (no Windows run yet) |
| 16 | Click routing between our own surfaces: the dock band belongs to the dock, and both respond at the default level | cdbecbc | `java com.dsx.tools.LayerPlacementTest`, 16 checks | Each surface window is fitted to what it draws, so it takes only its own clicks; the dock is ordered above the widgets; the default level is directly above the icon host instead of the bottom of the window order; a widget drag widens the widget window to the screen so it can travel; the widget menu is untouched | NOT TESTED (awaits the Windows click measurement) |
