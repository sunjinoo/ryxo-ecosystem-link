# Separating application skins from desktop themes

Status of this document: written before any code changes, as the owner asked. It names what is shared
today, exactly where, and how existing settings move without resetting anything.

Scope: the theming layer only. Profiles, the Lite / Full / Infinity editions, the published releases and
the packages are not touched. The Java architecture stays; nothing is rewritten.

## 1. What exists today

- One engine, `app/src/main/java/com/dsx/theme/ThemeEngine.java`, holds the active `Theme`, generates one
  stylesheet from it, and attaches that stylesheet to every registered `Scene` (`attach`, `scenes`).
  A scene is the application window. So whatever is applied dresses RYXO's own interface.
- `app/resources/app.css` draws the interface from CSS variables named `-dsx-*` (text, surface, accent,
  border, glass, font family, corner radius, glow). A theme's generated CSS redefines those variables at
  the root, which is why applying a theme changes the whole application rather than one area.
- The library, `app/resources/skins/library.rsk`, holds 3135 entries. Each has a `scope`:
  - `full`: a complete theme;
  - `component`: one surface only, with a `target` such as `taskbar`, `folders`, `clock`, `window-frame`;
  - `composite`: a saved arrangement of parts over a base.
- `Theme.selectorFor(target)` maps those targets to interface selectors: `taskbar` → `.nav-rail`,
  `clock` → `.topbar`, `window-frame` → `.card`, `folders` → `.folder-tile`, `desktop-area` →
  `.scroll-pane > .viewport`, `icon-shapes` → `.chip`. Every one of them is an application surface.
- Selection and persistence live in settings under `ui.theme` and `ui.themeBase`, restored at startup in
  `ui/DsxApp.java`, written by the theme pages, and recorded in profile files (`core/Profile.java`,
  fields `themeId`, `themeBase`, `parts`) and in backup restore points (`core/BackupService.java`).
- Previews are drawn by `ui/components/ThemePreview.java` from a `Theme` object.

So the coupling is not in one place. It is one engine, one stylesheet, one set of settings keys, and a
library whose targets are all application surfaces.

## 2. The shared dependencies, named

| # | Shared thing | Where it lives | Why it couples the two systems today | What the split does with it |
|---|---|---|---|---|
| 1 | The active `Theme` object | `ThemeEngine.current` | Both "which theme is on" and "how the app looks" are the same field | Becomes two fields: `activeSkin` and `activeTheme`, each with its own accessor |
| 2 | The generated stylesheet | `ThemeEngine.writeCss`, `attach` | One sheet on the scene, so any change repaints the app | Two sheets: `skin-<n>.css` on the scene root, `theme-<n>.css` attached only to the desktop surface node |
| 3 | `-dsx-*` variables | `app/resources/app.css` | The app reads them, and a theme sets them | The app reads `-dsx-*` from the skin only; the desktop surface reads `-dsk-*` from the theme |
| 4 | Part targets | `Theme.selectorFor` | They name application surfaces, not desktop ones | Split into two maps: skin surfaces (`.nav-rail`, `.topbar`, `.card`, `.chip`) and desktop surfaces (desktop area, widgets, wallpaper, folders on the desktop) |
| 5 | `ui.theme` / `ui.themeBase` | `ui/DsxApp.java`, theme pages | One pair of keys for both ideas | New keys `ui.skin` and `ui.desktopTheme`; the old keys are read once and mapped, never deleted |
| 6 | Profiles | `core/Profile.java` (`themeId`, `themeBase`, `parts`) | A profile stores a theme and, through it, the app's look | Profile keeps `themeId` meaning the desktop theme, gains `skinId`; profiles that have no `skinId` keep the current skin instead of changing it |
| 7 | Backup restore | `core/BackupService.java` | A restore rewrites settings that both systems read | Restore validates both ids; a missing skin refuses the restore exactly as a missing theme does today |
| 8 | Automation rules | `automation/AutomationEngine.java` | A rule's theme action changes the app's look as a side effect | Rule gains an explicit target: desktop theme or application skin; a rule written before the split is treated as a desktop-theme rule, which is what it did |
| 9 | Previews | `ui/components/ThemePreview.java` | One preview component for one kind of thing | Two components: a skin preview drawn from the skin's tokens, a theme preview drawn from the theme |
| 10 | Library file | `app/resources/skins/library.rsk` | Holds full themes, components and composites in one catalogue | Read as before, but a `full` entry is a desktop theme; skins get their own catalogue file `app/resources/skins/skins.rsk` |

## 3. Target model

Two systems, independent in state, persistence, preview and selection:

- **Application skin**: owns RYXO's interface. Colours, surfaces, panels, buttons, navigation, typography,
  effects, corner radius, density. Catalogue `skins.rsk`. Setting `ui.skin`. At least 20 built-in skins,
  each a full identity rather than a recolour.
- **Desktop theme**: owns the desktop experience. Wallpaper, desktop area, widgets, desktop folders,
  desktop clock, widget arrangement. Catalogue stays `library.rsk`. Setting `ui.desktopTheme`.

Neither reads the other. Applying a desktop theme does not touch the scene's `-dsx-*` variables; applying
a skin does not touch the desktop surface or the desktop theme setting.

## 4. Migration, without resetting anyone

1. On first start after the change, read `ui.theme` and `ui.themeBase`.
2. If `ui.skin` is absent: choose the skin that matches the theme's character where a matching skin exists,
   otherwise the default skin. Write the choice to `ui.skin` and record one line in the application log and
   one notice in the window: which theme the user had, which skin was chosen for the interface, and that the
   desktop theme is unchanged.
3. If `ui.desktopTheme` is absent: copy `ui.theme` into it unchanged. The desktop keeps exactly the theme it
   had.
4. The old keys stay on disk, unread after migration, so a downgrade loses nothing.
5. A profile without `skinId` keeps the skin that is active when it is applied; it never silently changes it.
6. A backup restore point that names no skin restores the desktop theme and leaves the skin alone, and says so.

Nothing is deleted, nothing is silently replaced, and every choice made on the user's behalf is named in
the interface the first time it happens.

## 5. Regression tests to add before this is called done

- Applying a desktop theme leaves the active skin unchanged (identity, not just equality).
- Applying a skin leaves the active desktop theme unchanged.
- Both selections survive a restart and are read back from their own keys.
- Migrating a settings file that has only `ui.theme` produces a desktop theme equal to it and a skin that is
  recorded, with a note saying what happened.
- A profile with no `skinId` does not change the skin when applied.
- A restore point naming a missing skin is refused, and the settings are byte-identical afterwards.
- An automation rule written before the split changes the desktop theme and not the skin.
- No desktop theme id can be applied to the skin slot and vice versa.

## 6. Limits of this change

- The 20 skins are not in this document. Each one is a full interface identity and is captured and verified
  one at a time, with its own screenshot, before it counts.
- The 270 desktop themes stay on hold until this separation is implemented and verified, as instructed.
- Anything that needs a real Windows machine stays unverified here and is reported that way.

## 7. What is built so far

Implemented and build verified:
- `com.dsx.appskin.AppSkin`, `AppSkins`, `AppSkinEngine`: six application skins, each with its own palette,
  typography, corner radius, density and effects, applied as a stylesheet attached after the desktop theme's.
- `com.dsx.theme.SkinMigration`: the one-time move onto `ui.skin` and `ui.desktopTheme`, with the note the
  window shows. Wired into startup.
- `ThemeEngine.withoutInterfaceChrome`: every stylesheet the theme engine produces is stripped of the
  interface selectors before it is attached, so a desktop theme can no longer set `-dsx-*`, restyle the
  navigation, cards, chips, hero panels or accent bars. Desktop selectors (`.folder-tile`, the desktop
  viewport) pass through untouched.
- A skin picker in Settings, writing `ui.skin` and applying immediately.

Tested here (self-test, 118 checks, 0 failed) including: a theme cannot set the interface background,
restyle the navigation or a chip; it keeps the desktop folders and the desktop area; the applied stylesheet
carries no `-dsx-*` and no `.nav-rail`; skins have unique ids, distinct palettes and differ in more than
colour; an unknown skin is refused and changes nothing; the two keys are read and written independently;
migration keeps the desktop theme and names the skin.

Remaining before this can be called complete:
- 14 more skins to reach 20, each captured from the running application before it counts.
- The six that exist are captured (Obsidian, Porcelain, Neon Grid seen; Terminal, Aurora Glass, Slate Pro not
  yet captured).
- The desktop area still shares one stylesheet selector (`.scroll-pane > .viewport`) with the application's
  pages, so a desktop-area style reaches other scroll panes. Named here rather than hidden.
- Nothing tested on Windows.
