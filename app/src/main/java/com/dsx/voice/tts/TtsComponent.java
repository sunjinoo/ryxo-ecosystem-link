package com.dsx.voice.tts;

/** One file a speech model needs, with the size and checksum the publisher declares for it. */
public final class TtsComponent {

    public final String name;
    public final long bytes;
    /** The publisher's SHA-256 for this file, or empty when the file is small enough that only its size is recorded. */
    public final String sha256;
    /** False for files the engine can run without, so a failed optional file does not block speech. */
    public final boolean required;

    public TtsComponent(String name, long bytes, String sha256, boolean required) {
        this.name = name;
        this.bytes = bytes;
        this.sha256 = sha256 == null ? "" : sha256;
        this.required = required;
    }

    public String humanSize() {
        double mb = bytes / (1024.0 * 1024.0);
        return mb >= 1024 ? String.format("%.2f GB", mb / 1024.0) : String.format("%.1f MB", mb);
    }
}
