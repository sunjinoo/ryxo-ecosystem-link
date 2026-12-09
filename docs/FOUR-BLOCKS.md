# The four blocks: what exists today, and what is missing

Grounded in the code as it stands, read at the start of this pass. This is the working plan for the four blocks the
owner put ahead of the theme render. Each block states what is already there, what is genuinely missing, and what can
be enforced honestly on this platform.

## Block 1 - Resource management and consumption limits in Settings

Exists: the Performance and appearance card holds reduce-effects, safe mode, application skin and the metric sampling
interval (500-5000 ms, applied live). The dashboard samples CPU, RAM, storage and network every second.

Missing: there is no limit control of any kind, no distinction between what the user configured, what the app measured
and what the app can only attempt, and no view of the app's own consumption.

What can be enforced honestly, and what cannot:
- Sampling interval: real, already enforced, and the cheapest lever on the app's own CPU use.
- Heap ceiling: real, but only as a JVM launch flag. It belongs in the launcher and the jlink image, and must be
  described as a heap ceiling for this application, never as a system memory limit.
- Process priority for our own process: real where the platform allows it, refused where it does not. The existing
  ProcessPriority raises another process for gaming mode; nothing sets our own.
- Visual effect level: real, already enforced.
- GPU: nothing enforceable, no portable API exposes a cap. The card must say so rather than show a slider that does
  nothing.
Every control therefore carries a badge saying enforced, configured only, or not available, and a monitor line showing
measured use beside the configured value.

## Block 2 - Configuration export and import with schema versioning and safe rollback

Exists: two different mechanisms. BackupService makes restore points of settings plus every user theme, checks a point
before restoring it, reports what it refused and why, and copies nothing when the check fails. recovery/Backup writes
the app's whole data folder with a SHA-256 per entry, can inspect a file, and can restore it.

Missing: a single-file JSON export of configuration that a person can keep, carry and re-import; a schema version
identifier written into that file and checked on import; validation before anything is applied; and the rule that a
bad file leaves the current configuration untouched. Restore points cover the rollback need inside the app, but they
are not an export.

Plan: one ConfigTransfer class owning the file format, a version constant, validate-then-apply in that order, an
automatic restore point taken before any import applies, and a refusal that names the field that failed. The export is
JSON, the format is documented, and the importer accepts only what the schema says.

## Block 3 - Safe Windows customisation with a restoration path

Exists: wallpaper changes go through each system's own API and refuse where the platform will not allow it. Nothing
patches Explorer, the taskbar or any protected file, and nothing claims a Windows result that was not run here.

Missing: a recorded original per customisation and a one-click restore for each, and a failure path that rolls back
when the system refuses halfway. The restore has to be per customisation, not one global undo, so the user can undo
the wallpaper without undoing everything else.

Plan: a small journal of customisations (what was changed, the previous value, when, and the route back), written
before the change and confirmed after it. Where the platform refuses, the journal records the refusal and the
interface says so. Windows paths are written against the real API and labelled unverified-on-Windows exactly as the
owner ruled.

## Block 4 - Maintenance and development safety

Exists: one master capability list for the editions, with a test that proves a lower edition cannot gain a capability;
restore points and git history as checkpoints; documented formats in docs/; adapters per platform rather than branches
scattered through the views.

Missing: an explicit statement of which classes are shared and which are platform-specific, so the Lite/Max/Infinity
builds cannot drift into duplicate implementations.

The owner's nine verification items, received verbatim and to be reported one by one against evidence actually produced:

1. Resource limits are actually applied, not just displayed in Settings.
2. Resource monitoring reports measured values accurately.
3. Exported JSON files can be imported successfully.
4. Invalid JSON files are rejected safely.
5. Configuration files from supported older versions are handled correctly.
6. Failed imports preserve the previous working configuration.
7. Windows customization rollback works as intended.
8. Existing application functionality remains intact after configuration restoration.
9. Lite, Max, and Infinity remain compatible with their shared systems.

Item 7 cannot be verified in this environment: it needs real Windows. It is reported as written-against-the-API and
unverified, never as passed. Every other item is reported only against output from a run here.

## Order of work
1. Block 2, because a configuration that cannot be exported safely is the one with real user cost.
2. Block 1, the Settings card with the three honest states.
3. Block 3, the customisation journal and per-item restore.
4. Block 4, the shared/platform split and the nine checks.
