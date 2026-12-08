package com.dsx.components;

import java.util.List;

/**
 * One thing a person can choose to install: the application itself, a theme pack, Lisa's voice engine.
 *
 * <p>Everything the wizard and the app are required to show before a download lives here - what it is responsible
 * for, how big it is, what it is licensed under, where it comes from, and whether the size is a measured number or
 * not yet known. A component whose size has not been measured says so instead of showing an estimate dressed up as
 * a measurement.
 */
public final class Component {

    /** Where the component sits in the wizard. */
    public enum Group {
        CORE("Core application"),
        DESKTOP("Desktop customisation"),
        LISA("Lisa - the assistant");

        public final String label;

        Group(String label) { this.label = label; }
    }

    /** How ready a component is. PENDING means no file has been chosen for it yet, and it says so. */
    public enum Readiness { READY, PENDING }

    public final String id;
    public final Group group;
    public final String name;
    /** What this component is responsible for, in one sentence a person can act on. */
    public final String purpose;
    public final long bytes;
    public final boolean sizeMeasured;
    public final String license;
    public final String licenseUrl;
    /** Where the file comes from, or empty for a component that ships inside the installer payload. */
    public final String sourceUrl;
    public final String sha256;
    public final boolean required;
    public final Readiness readiness;
    public final List<String> dependsOn;
    /** Extra line shown in the wizard and in the app: a caveat that must not be hidden. */
    public final String note;

    public Component(String id, Group group, String name, String purpose, long bytes, boolean sizeMeasured,
                     String license, String licenseUrl, String sourceUrl, String sha256, boolean required,
                     Readiness readiness, List<String> dependsOn, String note) {
        this.id = id;
        this.group = group;
        this.name = name;
        this.purpose = purpose;
        this.bytes = bytes;
        this.sizeMeasured = sizeMeasured;
        this.license = license;
        this.licenseUrl = licenseUrl;
        this.sourceUrl = sourceUrl;
        this.sha256 = sha256;
        this.required = required;
        this.readiness = readiness;
        this.dependsOn = dependsOn;
        this.note = note;
    }

    /** The size as it should be shown: a real number, or a plain statement that it is not measured yet. */
    public String humanSize() {
        if (!sizeMeasured) return "size measured when the package is built";
        double mb = bytes / (1024.0 * 1024.0);
        return mb >= 1024 ? String.format("%.2f GB", mb / 1024.0) : String.format("%.1f MB", mb);
    }

    public boolean downloadable() {
        return readiness == Readiness.READY && !sourceUrl.isEmpty() && !sha256.isEmpty();
    }
}
