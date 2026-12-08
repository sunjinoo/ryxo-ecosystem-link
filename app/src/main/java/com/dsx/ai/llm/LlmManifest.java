package com.dsx.ai.llm;

import java.util.List;

/** The models this build knows how to verify. Sizes and checksums come from the publisher, not from a guess. */
public final class LlmManifest {

    public static final class Entry {
        public final String id;
        public final String fileName;
        public final long bytes;
        public final String sha256;
        public final int contextSize;
        public final int minRamMb;
        public final String licence;
        public final String source;
        public final String knowledgeCutoff;
        public final boolean vision;      // can it look at an image?
        public final boolean audio;       // can it hear audio?

        public Entry(String id, String fileName, long bytes, String sha256, int contextSize, int minRamMb,
                     String licence, String source, String knowledgeCutoff, boolean vision, boolean audio) {
            this.id = id; this.fileName = fileName; this.bytes = bytes; this.sha256 = sha256;
            this.contextSize = contextSize; this.minRamMb = minRamMb; this.licence = licence; this.source = source;
            this.knowledgeCutoff = knowledgeCutoff;
            this.vision = vision; this.audio = audio;
        }
    }

    /**
     * Qwen2.5-0.5B-Instruct, Q4_K_M. Size and SHA-256 are the values the publisher lists for the file, and the
     * downloaded file was checked against them on this machine before anything else was built on it.
     */
    public static final Entry QWEN_05B_Q4KM = new Entry(
            "qwen2.5-0.5b-instruct-q4_k_m",
            "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            491400032L,
            "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db",
            512,
            900,
            "Apache-2.0",
            "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            "The publisher does not declare a knowledge cut-off date for this model; it was published in 2024, "
                    + "so it does not know anything after that.",
            false, false);

    public static final List<Entry> ALL = List.of(QWEN_05B_Q4KM);

    public static Entry byId(String id) {
        for (Entry e : ALL) if (e.id.equals(id)) return e;
        return null;
    }

    public static Entry byFileName(String name) {
        for (Entry e : ALL) if (e.fileName.equals(name)) return e;
        return null;
    }
}
