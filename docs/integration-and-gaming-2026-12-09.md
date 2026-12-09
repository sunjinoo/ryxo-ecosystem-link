# Launcher detection and the Integration Manager

## Steam, Epic and GOG

`com.dsx.gaming.InstalledGames` reads what the launchers themselves wrote and offers candidates; it never adds a game
to the library on its own, and each candidate carries the file it came from.

| Launcher | Read from | Notes |
| --- | --- | --- |
| Steam | `libraryfolders.vdf`, then each `appmanifest_*.acf` | every library, not only the first; a manifest that is not a manifest is skipped |
| Epic | `%PROGRAMDATA%\Epic\EpicGamesLauncher\Data\Manifests\*.item` | the manifest names the executable |
| GOG (Galaxy) | each game folder's `goggame-<id>.info` | the play task names the executable; a folder with no info file is not a game |
| GOG (no Galaxy) | Heroic's `store_cache/gog_library.json` | how GOG games exist on a Linux machine without Galaxy |

Windows reads the Galaxy Games folders under Program Files and Program Files (x86). Linux reads Heroic's library.
Anything not read is named in the report's "not read" list rather than guessed at.

`InstalledGamesTest` covers 13 checks, three of them new for GOG: an info file is read with its play-task executable,
a folder without an info file is skipped, and Heroic's library is read without Galaxy.

## The Integration Manager

New page, `com.dsx.ui.views.IntegrationView`, id `integration`, gated by a new `desktop-bridge` capability: Infinity
carries it, Max carries it, Lite does not, and the Lite packaging excludes `IntegrationView*.class` from the jar.

`com.dsx.integration.AiLink` is the desktop half of the contract:

- one request, one connection, one answer, on loopback only; nothing is sent until a person presses connect
- the request is exactly one line of JSON (`oneLine()` collapses a nested record), never more than 8192 bytes
- the answer is read into a state of `off`, `assisted` or `full`; a state this build does not know is treated as `off`
- a line that is not a JSON object is refused as `malformed`, never read as a grant
- the refusal sentences are the contract's own words, verbatim
- no automatic retry, and never a second attempt with a different edition string

`IntegrationLinkTest` proves it against a stand-in for the AI app over a real socket: 12 checks, including that one ask
opens exactly one connection.

## What is not there yet, and is said on the page

The page opens the connection, reads the answer and shows it, then closes. It does not hold a session open after the
answer, so "assisted" is shown as the AI app's verdict on the pair, not as a live session this build is holding. The
page says that in words under "What this build can reach".

The build record the contract's section 6a defines is not shipped yet, so a pair can never reach `full` from this
build: it sends no `record` field at all rather than an empty or unsigned one. That is the next piece, and it needs
the release key (free, self-signed, kept outside the repository) and the public certificate handed to the AI side to
pin.

The AI app is not running on this machine, so the two halves have not been run against each other here. The desktop
half is proved against a stand-in that answers with the contract's own payloads; the AI half is the AI side's 226
tests.

## Editions, built and opened

Each edition is the master build with classes removed and a capability list to match. Built with
`packaging/build-edition.sh`'s own exclusion lists, then opened once from a fresh data folder.

| Edition | Classes removed | Rail, as opened | Capture |
| --- | --- | --- | --- |
| Lite | StudioView, WidgetStudioView, IconStudioView, ModForgeView, GamingView, IntegrationView | Dashboard, Theme Engine, Skins, Desktop, Screens, Automation, Clipboard, Start X, Launcher, Profiles, Plugins, Recovery, Components, System Info, Settings, About | `/downloads/edition3-lite.png` |
| Max | StudioView, WidgetStudioView, IconStudioView, ModForgeView | Lite's rail plus Gaming Center and Integration Manager | `/downloads/edition4-max.png` |
| Infinity | none | Max's rail plus Visual Studio, Icon Studio, Widget Studio, Mod Forge | `/downloads/edition4-infinity.png` |

Two defects were behind this and both are fixed:

1. `Shell` built the widget studio with `new WidgetStudioView(...)`, a hard reference, so removing its class for Lite
   and Max crashed the application at start ("Exception in Application start method"). It is now registered the
   optional way, like the other edition pages.
2. The widget studio had no capability, so Lite listed a page its own edition description says it does not carry.
   It is now gated by `widget-studio`, the same capability Visual Studio uses, and its class is excluded from Lite
   and Max.

Also noticed and fixed while opening Lite: a saved start page that the edition does not carry already falls back to
the dashboard with a notice saying which page is missing, rather than a blank window.

The nine pairs (three desktop editions against three AI editions) are the AI side's matrix to run; the desktop can
only open its own three editions, which it now does. Nothing here pairs with the AI app on this machine because the
AI app is not running on it.

## Per-edition state, and the banner that should never have been there

Lite, Max and Infinity are three products on one machine, so they now keep three separate states:

- `settings-<edition>.json` and `window-effects-<edition>.json` in the data folder, chosen by `AppPaths.edition()`
  from the stamp the packaging script bakes into the jar. A jar with no stamp is the master build.
- Everything remembered lives in that one settings file - last page, theme, skin, window geometry, pinned widgets,
  widget layout - so separating the file separates all of it.

Proved with a shared data folder: an Infinity settings file holding theme `neon-noir`, start page `studio` and one
widget was left untouched, and Lite started on `stealth-black`, `dashboard`, with no widgets, in its own
`settings-lite.json` and `window-effects-lite.json`.

The "The saved page (studio) is not in this build" banner is gone: a page an edition does not carry now opens the
dashboard silently and writes a log line. It was never something a person should have to dismiss.

The three packages in `dist/` were cut before this change and will be rebuilt in the final packaging pass, which is
also when the release key and the signed build record go in. They are honest as test artifacts, not as release
artifacts.

## Two wiring errors found by reading the log

1. `DsxApp` resolved the application theme from `savedTheme`, which is a **desktop** theme id (`01`, `77`) from the
   desktop catalogue, not from `ui.theme`. So on every start the resolver missed, logged
   `theme id not in this build: 01`, fell back to `stealth-black`, and then wrote that fallback back over the
   person's `ui.themeBase`. Their interface theme could never survive a restart. The two catalogues are separate
   lists; the application theme now comes from `ui.theme`, and a saved base is only repaired when it does not
   resolve, never overwritten when it does. A start with `ui.theme` set to `cyberpunk-neon` now logs no warning at
   all (before: one warning every start).
2. The one-time "The interface now uses its own skin (ryxo-nexus)" banner is gone. It explained a migration the
   person cannot act on; it is a log line now, like the missing-page notice.
