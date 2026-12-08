package com.dsx.ai.llm;

import java.util.List;

/**
 * The three AI engines, with the sizes and checksums the publisher publishes for the files themselves.
 *
 * <p>The large engine is served as a set of files, so it is described as a set: every part carries its own size
 * and its own SHA-256, and the engine counts as installed only when every part has been verified.
 */
public final class EngineManifest {

    /** One file of an engine. An engine with one file has a single part. */
    public static final class Part {
        public final String name;
        public final long bytes;
        public final String sha256;
        public final String url;
        public Part(String name, long bytes, String sha256, String url) {
            this.name = name; this.bytes = bytes; this.sha256 = sha256; this.url = url;
        }
    }

    public static final class Engine {
        public final String id;
        public final String label;
        public final String licence;
        public final List<Part> parts;
        public Engine(String id, String label, String licence, List<Part> parts) {
            this.id = id; this.label = label; this.licence = licence; this.parts = parts;
        }
        public long bytes() { long n = 0; for (Part p : parts) n += p.bytes; return n; }
        public boolean isSet() { return parts.size() > 1; }
    }

    private static final String QWEN = "https://huggingface.co/";

    public static final Engine SMALL = new Engine("ai-engine-small", "Small, about 500 MB", "Apache-2.0",
            List.of(new Part("qwen2.5-0.5b-instruct-q5_k_m.gguf", 522186592L,
                    "041474553fcabfc2a2d67903f9d2c2e50bd92528e670da4f33b5d0ce6e59fd55",
                    QWEN + "Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q5_k_m.gguf")));

    public static final Engine MEDIUM = new Engine("ai-engine-medium", "Medium, about 1.4 GB", "Apache-2.0",
            List.of(new Part("qwen2.5-1.5b-instruct-q6_k.gguf", 1464178720L,
                    "e16d94f3b1eb243f6f6be9eee51090ef5dfd741324394fd5b6e0e425c33df5c7",
                    QWEN + "Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q6_k.gguf")));

    public static final Engine LARGE = new Engine("ai-engine-large", "Large, about 8 GB", "Apache-2.0",
            List.of(
                    new Part("qwen2.5-7b-instruct-q8_0-00001-of-00003.gguf", 3980069248L,
                            "26e30cb4559f0d9e9e11f34d351292af6f42199ce3fa742b5e7c5af4bc35b0f0",
                            QWEN + "Qwen/Qwen2.5-7B-Instruct-GGUF/resolve/main/qwen2.5-7b-instruct-q8_0-00001-of-00003.gguf"),
                    new Part("qwen2.5-7b-instruct-q8_0-00002-of-00003.gguf", 3942935680L,
                            "e93856ce0cb05d5abd698eb439c0fea3acd412d9040f5ab7d2d4d088add5287d",
                            QWEN + "Qwen/Qwen2.5-7B-Instruct-GGUF/resolve/main/qwen2.5-7b-instruct-q8_0-00002-of-00003.gguf"),
                    new Part("qwen2.5-7b-instruct-q8_0-00003-of-00003.gguf", 175520480L,
                            "8f29c0e4173d4d92d35c52a7c5807c34a3edfe6bb078ea785d145b7d88c16e44",
                            QWEN + "Qwen/Qwen2.5-7B-Instruct-GGUF/resolve/main/qwen2.5-7b-instruct-q8_0-00003-of-00003.gguf")));

    public static final List<Engine> ALL = List.of(SMALL, MEDIUM, LARGE);

    public static Engine byId(String id) {
        for (Engine e : ALL) if (e.id.equals(id)) return e;
        return null;
    }
}
