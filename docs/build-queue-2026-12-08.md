# Build queue, parked 2026-12-08 23:09

The user asked for the Gaming Center at 23:08 ("اعمل مركز الالعاب يلا"), so the theme work stops
here in a state that builds and is committed, and resumes after the Gaming Center is done.

## Where the themes are

- The theme set is complete: `tools/build-theme-catalogue.py` reports **300 built of 300, 0 outstanding,
  highest number 300**. Themes 290-300 are in `DesktopThemesDeep.TAIL` (290 Dwarf Hall, 291 Chamfered
  Steel, 292 Paper Cut, 293 Inner Workshop, 294 Terminal Skin, 295 Ledger Green, 296 Blueprint Room,
  297 Diwani Flow, 298 Andalus Garden, 299 Kufic Ledger, 300 Solar Tide).
- Theme 290 carries the two axes the publisher asked for: appearance (Carved stone, Forged iron, Painted
  wood, Cut crystal) and environment (Cavern hall, Mountain forge, Night market, Snowfield), 4 x 4 = 16
  combinations, remembered in settings under `desktop.dwarf.*`. The dwarfs were rebuilt as figures -
  boots, barrel torso, belt, beard to the belt, big head with a nose, helmet with a brim, one hand on a
  tool - and each appearance carries its own marks (chisel facets, riveted plate seams, wood grain, cut
  facets). Verified by rendering four combinations and looking at each: cavern/stone, forge/iron,
  market/wood, snow/crystal all differ in ground, light, props and dwarf material.
- Known cosmetic gap on 290: the wall clock card sits as a plain panel over the scene rather than
  following the theme's material. Not a contrast failure, a looks issue.

## Order when the themes resume (the user's order, set at 23:03)

1. Nothing is outstanding in the build itself. The sweep is stopped, per the user.
2. One contrast pass across all 300 themes with the corrected gate (`tools/theme-check.sh`,
   `tools/theme-sweep-report.py`), producing `build/sweep/results.json`. Do not run it in chunks and do
   not report partial numbers.
3. Fix pass on the must-fix readings; shade pass where a colour change settles it.
4. The consolidated review: measured count against 300, must-fix list with before/after, at least four
   before/after captures of drawing faults, captures of the dwarfs theme in more than one combination,
   the three editions' full-install sizes from their manifests, and anything unfixed named plainly.

## Open question still unanswered by the user

Where the download page's Linux size and hash come from. Either `dist/packages/desktop-*.json` becomes
the source the page reads, or the page stops pretending it is one. Asked 23:13, no reply yet.

## Gate history (why earlier numbers were void)

Every reading taken before commit 8229e2f is void; `docs/gate-notes-2026-12-08.md` records the three
gate defects (rect dump per layout pass, 1000-wide snapshot against a 1080 scene, empty captions
measured as text). Old 22-must-fix list was withdrawn to the user.

## Note added 23:16

The one-shot wake `wakeschedule-01M9BPRF2T6B609NKB2Y28YVD6` (23:05, "continue the sweep, eight themes per
command") has fired and is spent. Its sweep instruction is void: the publisher stopped the sweep at 23:03 and
the set is now complete at 300, so the next measurement is the single contrast pass across all 300, not chunks.
Nothing was measured from that wake.
