# Installation modes — what landed and where the next piece starts

Landed in this commit:

- `pkg/InstallModes.java` — Minimal, Custom and Complete, with every size measured from the built package's own entries
  (uncompressed bytes per group), never estimated. Groups: program files (always installed), theme backgrounds, the
  skin library, other bundled assets, other files. `bytesFor` always counts the program group, so a user cannot end up
  with a size that excludes it, and Custom reports no size until something is chosen.
- `tools/InstallModesReport.java` — writes `dist/packages/install-modes.json` from the built jar, so the installer and
  any page read a number the build wrote rather than a number a person typed.
- `tools/InstallModesTest.java` — 26 headless checks on a synthetic package (exact measured sizes per group, program
  required and listed first, minimal/complete/custom arithmetic, unknown group adding nothing, the JSON contents) plus
  a measurement of the real `build/ryxo.jar` when it exists. ALL PASS.

Measured on `build/ryxo.jar` today: program 1.9 MB (330 entries), theme backgrounds 31.5 MB (281 entries), skin library
1.7 MB (2 entries), other bundled assets 347.6 KB (7 entries), other files 136.7 KB (12 entries).
**Minimal 1.9 MB, Complete 35.6 MB.** These are package-internal sizes; the shipped installers are larger because they
carry their own runtime, and that number must come from the installer, not from here.

Where the next piece starts (not done):

1. The installer does not yet offer the choice: `packaging/` still builds one shape. The next step is to have the
   installer read `dist/packages/install-modes.json` and install only the groups the user ticked.
2. Minimal and Custom have never been installed on a real machine, so the state is IMPLEMENTED AND TESTED HEADLESSLY,
   not verified by an installation.
