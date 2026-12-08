# Queued scope, recorded as given

Ordering: skins (in progress), then themes 251-275, then the items below. (Corrected 2026-12-08: the theme
target is 275, not 300; the tree holds 275 and every edition carries all of them.) Nothing here is built yet; each
line is what was asked, not what exists.

## 1. Theme maker (Infinity only)
- Lives inside the app. Takes a source - the desktop wallpaper, a photo, or the system's own colours - and
  produces a complete theme: five palette values, the four card treatments, a type scale, an English and an
  Arabic name. It must pass the same checks as a built-in theme, and the result must be saved and
  re-selectable later, not only a live preview.
- It ends up in the theme catalogue like any other theme.
- The Theme Engine and Visual Studio pages already exist and must be checked first: the maker either
  extends one of them or gets its own surface. Not yet decided, because the two pages have not been read
  for this purpose yet.
- System-side reach is bounded by what was ruled in: Explorer, the Start menu, the taskbar and application
  window frames. Not the interior of third-party applications, which was ruled out.

## 2. Connections page (الربط) in Settings (Infinity only)
- A list the owner maintains. Each entry: name, icon, and the file it launches from.
- Lisa opens an entry on command, by voice or text: "open my game", "open CapCut", "run GTA".
- Web intents need no registration: the default browser opens and the query is typed for it
  ("search for the price of X").
- Rules for the build: nothing appears in the list that will not open, and a launch failure states the real
  reason rather than a canned line. Which programs are launchable and which are not has to be established
  before the page claims anything.

## 3. System-side theming (Windows UI pillar)
- Targets, exactly: File Explorer, the Start menu, the taskbar, and application window frames (title bar and
  frame only).
- One piece of work, not two: the per-theme taskbar form already planned and these shell surfaces are the
  same build. The window-frame part is the DWM path (dwmapi, DWMWA attributes). Whether every window can be
  framed or only windows that opt in has to be established on Windows before the app claims it.
- Linux gets the equivalent through its own desktop environment where it exposes it; where it does not, the
  app says so rather than pretending.

## 4. Editions and delivery
- One master build. Infinity carries every capability; Max and Lite are the master with capabilities removed
  (implemented, commit 9ab9cf5).
- Linux ships as ONE file: the full master with nothing removed. No Lite and no Max on Linux.
- Windows keeps three editions. Four files in total: three Windows, one Linux.
- The website's description of the app is updated at the release, not now.

## 5. Theme arithmetic settled by the owner
- Total is 275. 275 built. (Was written as 300 when 250 were built.)
- The remaining 50: 30 new (27 in the four sets plus the 3 Arabic-interface themes) and 20 of his own named
  themes. The animated backgrounds and the gnome scene sit inside the 275.
- Ten of the thirty named themes (271-300) are dropped, chosen on similarity; the worse of each pair goes.
  Recorded in docs/THEME-DROPS.md.

## 6. The gnome scene (inside the 300; one wallpaper any theme can wear)
Interaction, not a video loop. A small physics loop plus a per-gnome state machine, so the interactions
compose instead of breaking each other.

Required behaviours:
- flee the pointer when it approaches;
- a hit reaction on left click;
- drag and carry while the button is held;
- release throws the gnome with a real trajectory (velocity from the drag, gravity, landing);
- collision transfers the hit to the gnome that was struck and knocks it about;
- on a track starting: dance, chase, and the pyramid sequence.

Composition rule: a thrown gnome landing on a dancing one has to produce something sensible, so state
transitions are defined for every pair (carried, thrown, hit, dancing, chasing, pyramid) rather than only for
the calm state.

Art: drawn procedurally, because there is no artist. If the first style reads as poor, change the style and
say so; it does not ship presented as good. No stock, no AI art, no mockup.

### Gnome scene, further detail
- Count: between 11 and 15 gnomes. The number is chosen by measurement, not by taste: enough for the crowd to
  read as a crowd and for the pyramid to hold, few enough that the physics and the frame budget stay sound.
  The chosen number and the reason are reported when the scene lands.
- Options inside the theme, not fixed: the choice of how the gnomes look, and the choice of their environment.
  Both are theme options the owner picks, and both have to survive a restart like any other theme setting.

## 7. Queue after the themes (owner's order, do not reorder)
1. Theme 258's contrast on its light wallpaper: one ink rule, and a defect he would see.
2. Dock and taskbar variants, including the real Windows taskbar form; the Windows package cannot be honest
   without it and the Windows package is next after the themes.
3. Widget Studio.
4. Theme Compatibility Scanner.
5. Icon Studio's generation engine, audited and completed.
6. Architect to a real page.
7. Upgrade and uninstall.
8. Multi-monitor.
9. Localisation coverage, which is the largest and can run alongside.

Nothing above starts before the theme correction is finished.

## 8. The Windows rule (owner's ruling, this run)

A part that fundamentally needs Windows is finished here once it is written properly against the real Windows API
and labelled with its true state. It is then closed, with one line saying what would confirm it on a real Windows
machine (for example: "start a media player and check the card fills; enable Focus Assist and check the badge
appears"). What the owner will not accept is a fake: a stub that pretends, a simulated value, or a Windows claim
that was never run. Writing against the API and saying exactly what is unverified is the accepted form.

This replaces the older habit of leaving every Windows part open until a Windows machine was available.
