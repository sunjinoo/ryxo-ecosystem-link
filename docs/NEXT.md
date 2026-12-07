# Queue and standing decisions (updated as work lands)

Order set by the publisher on 7 December 2026.

1. **Arabic localisation to completion.** Source-string table `app/resources/i18n/ar.tsv`, looked up with
   `T.t("English source")`, patterns through `T.fmt`. Pages done: dashboard, settings, theme engine, visual
   studio, system information, desktop customisation, plugins, automation. Remaining: gaming, assistant,
   about, the generated rule summaries, the desktop widget area (being rewritten for desktop-level widgets),
   and the top bar.
2. **Skin descriptions generated, not hand-translated.** Approved: the 430 descriptions are built from a
   vocabulary (26 palette identity lines, 10 shape phrases, the glue sentence), so the vocabulary goes in the
   table and the description is composed in the active language. Skin and theme names stay Latin. Any
   hand-written description that does not decompose goes in the table individually and gets reported.
3. **Five missing themes**: Infinity Neon, Quantum Glass, Phantom Dark, Solar Orange, Minimal Studio. Each has
   to differ in layout, navigation, card structure, typography, borders, animation and transparency, not in
   accent colour alone. One capture each when they land.
4. **Desktop-level widget host**: widgets as separate always-on-top, title-bar-less, transparent, draggable
   windows on the real desktop; position saved per widget; the host survives the app being closed to the tray
   and positions persist across a restart. Where a platform cannot do it, the page says so.
5. **Real now-playing widget**: MPRIS over D-Bus on Linux, system transport controls on Windows (written,
   unverified). Shows title, artist and play state, honest when nothing is playing. Prove with a real track.
6. **Installer work**: full-edition installer that installs the whole 1.13 GB tree, plus CMD and PowerShell
   install, uninstall, repair and diagnostics scripts with documented switches, alongside the wizard.

Standing rules: no fabricated values, no fake captures, no claimed compatibility, Windows-only paths marked
unverified, the stack stays Java 17 + JavaFX, the site is not touched from this task.
