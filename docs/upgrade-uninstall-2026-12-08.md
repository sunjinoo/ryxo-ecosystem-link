# Upgrade and uninstallation — what landed and where the next piece starts

Landed in this commit:

- `core/UninstallInventory.java` — an inventory of everything the app keeps in its data folder, sorted into program
  files, settings, profiles, downloaded themes, downloaded skins, optional resources, the user's own files and logs.
  Sizes are read from disk, never estimated.
  Two rules live in the model rather than the interface:
  - A removal plan that would take the user's own files is refused unless the caller passes an explicit flag, and the
    refusal names each file it kept. `execute` refuses to delete a user file even when handed a plan that contains one.
  - `planUpgrade()` keeps everything except program files and logs, and `upgradeMustKeep()` lists what an upgrade must
    find afterwards: settings, profiles, themes, skins and the user's own files.
- `ui/views/RecoveryView.java` — an "Uninstall and upgrade" card: one row per kind present with its file count and
  size, a Keep checkbox per kind (checked by default for everything except logs and program files), "Show the plan"
  (files, bytes, and how many of the user's own files stay whatever is chosen), "Remove what is not kept" behind a
  confirmation dialog that names the plan first, and the upgrade promise in one line.
- `tools/UninstallInventoryTest.java` — 32 headless checks: classification of every kind, sizes adding up, defaults,
  the refusal for user content, explicit inclusion, execute refusing a user file, the upgrade plan and its must-keep
  list, human-readable sizes, and a missing data folder being an empty inventory rather than an error. ALL PASS.
- Rendered at 1600x2000 with a populated data folder and looked at: seven kinds listed with counts and sizes, logs the
  only unchecked Keep, and the upgrade line reporting 11 files kept.

Where the next piece starts (not done):

1. The upgrade itself is not executed: there is a promise and a check-list, but no code that swaps program files while
   verifying the must-keep list afterwards. That is the next step, and it belongs beside the packaging path.
2. Installation modes (Minimal / Custom / Complete) are still missing from `packaging/`; their sizes must be measured
   from the files, not estimated.
