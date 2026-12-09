package com.ryxo.ai.net;

import com.ryxo.ai.core.Log;
import com.ryxo.ai.core.Settings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * The switch that lets RYXO AI reach the internet, and the audit line for every change to it.
 *
 * <p>Rules this class enforces, in code rather than in a caption:
 * <ul>
 *   <li>Off unless a person turned it on. A fresh install is off.</li>
 *   <li>Off again after an update. The stored state carries the version that wrote it; a state written by another
 *       version is discarded on load, so an update cannot leave the app reachable without the person saying so.</li>
 *   <li>Absent, not merely disabled, where the edition does not include it: the panel does not build the control at
 *       all when {@code available} is false, and every lookup is refused with that reason.</li>
 * </ul>
 *
 * <p>Nothing here opens a connection. {@link InternetLookup} does that, and only when this gate is on and a person
 * confirmed the specific request.
 */
public final class InternetGate {

    /** The setting that remembers the switch, with the version that wrote it beside it. */
    public static final String SETTING = "internet.enabled";
    public static final String SETTING_VERSION = "internet.enabledVersion";

    private final Settings settings;
    private final String version;
    private final boolean available;
    private final Path auditFile;

    public InternetGate(Settings settings, String version, boolean available, Path auditFile) {
        this.settings = settings;
        this.version = version == null ? "" : version;
        this.available = available;
        this.auditFile = auditFile;
        discardStateFromAnotherVersion();
    }

    private void discardStateFromAnotherVersion() {
        if (settings == null) return;
        String wrote = settings.getString(SETTING_VERSION, "");
        if (settings.getBool(SETTING, false) && !version.equals(wrote)) {
            settings.setQuiet(SETTING, false);
            settings.setQuiet(SETTING_VERSION, version);
            try { settings.save(); } catch (Exception ignored) { }
        }
    }

    /** Whether this edition includes internet access at all. False means the control is not shown and lookups are refused. */
    public boolean available() { return available; }

    /** On only when the edition has it and a person turned it on in this version. */
    public boolean on() {
        return available && settings != null && settings.getBool(SETTING, false) && version.equals(settings.getString(SETTING_VERSION, ""));
    }

    /** Turns it on or off, records the version, saves, and writes one audit line. Refused where the edition has none. */
    public boolean set(boolean on) {
        if (!available) {
            audit("refused: this edition has no internet access");
            return false;
        }
        if (settings == null) return false;
        settings.setQuiet(SETTING, on);
        settings.setQuiet(SETTING_VERSION, version);
        try { settings.save(); } catch (Exception e) { Log.warn("internet", "cannot save the switch: " + e.getMessage()); }
        audit(on ? "on by the person" : "off by the person");
        return true;
    }

    /** One line in the record of what the app did: every change to the switch and every search that left it. */
    public void audit(String what) {
        if (auditFile == null) return;
        try {
            Files.createDirectories(auditFile.getParent());
            Files.writeString(auditFile, java.time.Instant.now() + " internet " + what + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Log.warn("internet", "cannot write the audit line: " + e.getMessage());
        }
    }
}
