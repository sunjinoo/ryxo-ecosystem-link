package com.dsx.voice.tts;

/**
 * One file a speech model needs, with the size and checksum the publisher declares for it, and which repository it
 * comes from - a fine-tune and its base are two sources, and a manifest that blurs them would misreport attribution.
 */
public final class TtsComponent {

    public final String name;
    /** The name the file has in the publisher's repository, when it differs from the local name. */
    public final String remoteName;
    public final String repoUrl;
    public final String revision;
    public final long bytes;
    /** The publisher's SHA-256 for this file, or empty when only its size could be recorded. */
    public final String sha256;
    /** False for files the engine can run without, so a failed optional file does not block speech. */
    public final boolean required;

    public TtsComponent(String name, String remoteName, String repoUrl, String revision, long bytes,
                        String sha256, boolean required) {
        this.name = name;
        this.remoteName = remoteName == null ? name : remoteName;
        this.repoUrl = repoUrl;
        this.revision = revision;
        this.bytes = bytes;
        this.sha256 = sha256 == null ? "" : sha256;
        this.required = required;
    }

    /** The exact URL this file is fetched from. */
    public String url() {
        return repoUrl + "/resolve/" + revision + "/" + remoteName;
    }

    public String humanSize() {
        double mb = bytes / (1024.0 * 1024.0);
        return mb >= 1024 ? String.format("%.2f GB", mb / 1024.0) : String.format("%.1f MB", mb);
    }
}
