package com.dsx.voice.tts;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything a person is owed before a speech model is downloaded: what it is, how big it is, what it needs, who
 * made it, and under which licence.
 *
 * <p>The sizes and checksums are the publisher's own, read from the model repository, not estimates. The licence
 * fields record what was verified, and {@link #openQuestions} records what could not be verified - a manifest that
 * hides an open question would be worse than no manifest.
 */
public final class TtsModelManifest {

    public final String id;
    public final String name;
    public final String revision;
    public final String sourceUrl;
    public final String baseModel;
    public final String baseModelUrl;
    public final String license;
    public final boolean commercialUse;
    public final boolean redistribution;
    public final String attribution;
    public final String trainingDataNote;
    public final String voiceRightsNote;
    public final int minRamMb;
    public final int diskMb;
    public final String runtime;
    public final List<TtsComponent> components;
    public final List<String> openQuestions;

    public TtsModelManifest(String id, String name, String revision, String sourceUrl, String baseModel,
                            String baseModelUrl, String license, boolean commercialUse, boolean redistribution,
                            String attribution, String trainingDataNote, String voiceRightsNote, int minRamMb,
                            int diskMb, String runtime, List<TtsComponent> components, List<String> openQuestions) {
        this.id = id;
        this.name = name;
        this.revision = revision;
        this.sourceUrl = sourceUrl;
        this.baseModel = baseModel;
        this.baseModelUrl = baseModelUrl;
        this.license = license;
        this.commercialUse = commercialUse;
        this.redistribution = redistribution;
        this.attribution = attribution;
        this.trainingDataNote = trainingDataNote;
        this.voiceRightsNote = voiceRightsNote;
        this.minRamMb = minRamMb;
        this.diskMb = diskMb;
        this.runtime = runtime;
        this.components = components;
        this.openQuestions = openQuestions;
    }

    /** The NAMAA Egyptian Arabic model, as the publisher publishes it. */
    public static TtsModelManifest namaa() {
        List<TtsComponent> files = new ArrayList<>();
        // the four checkpoints the multilingual Chatterbox pipeline loads, then the two tokenizers
        files.add(new TtsComponent("t3_mtl23ls_v2.safetensors", 2143989752L,
                "091507e8c2b2918061879f5477f5b43b15d13a7569ac38edc32def959fedc567", true));
        files.add(new TtsComponent("s3gen.safetensors", 1056486308L,
                "fce6ae1147836ca28ad31696e6dafb9963bfbbbdc293765d3948b44ea9835035", true));
        files.add(new TtsComponent("ve.safetensors", 5695784L,
                "f0921cab452fa278bc25cd23ffd59d36f816d7dc5181dd1bef9751a7fb61f63c", true));
        files.add(new TtsComponent("conds.pt", 107374L,
                "6552d70568833628ba019c6b03459e77fe71ca197d5c560cef9411bee9d87f4e", true));
        files.add(new TtsComponent("tokenizer.json", 25470L,
                "d71e3a44eabb1784df9a68e9f95b251ecbf1a7af6a9f50835856b2ca9d8c14a5", true));
        files.add(new TtsComponent("mtl_tokenizer.json", 68125L,
                "e7f9364e2c279b2de19f417a83624d9887532a56daec2ddddac470cc71693253", true));
        // published alongside the checkpoints; not needed by the multilingual pipeline, so a failed copy does not block speech
        files.add(new TtsComponent("model.safetensors", 2143990656L,
                "450cca6349f1cb31ac7c48611956ac8d64bfb18c782a31ccba075be4512c9eb0", false));

        List<String> open = new ArrayList<>();
        open.add("The reference voice in conds.pt: the MIT licence covers the file, but the speaker's own permission "
                + "to be used as a synthetic voice is not documented by the publisher.");
        open.add("Training data: the publisher states no data provenance, so no training-data restriction can be confirmed or ruled out.");
        open.add("The Python package pykakasi, pulled in by the Chatterbox runtime for Japanese, is GPL-3.0-or-later. "
                + "RYXO must not redistribute a bundle containing it; the runtime is installed on the user's machine instead.");

        return new TtsModelManifest(
                "namaa-egyptian-tts",
                "NAMAA-Egyptian-TTS",
                "bee585b6bc3a3180e257f57d5fd84fa14c31db83",
                "https://huggingface.co/NAMAA-Space/NAMAA-Egyptian-TTS",
                "ResembleAI/chatterbox",
                "https://huggingface.co/ResembleAI/chatterbox",
                "MIT",
                true,
                true,
                "NAMAA-Egyptian-TTS by NAMAA Community (MIT), built on Chatterbox by Resemble AI (MIT). "
                        + "Audio produced by Chatterbox carries Resemble AI's Perth watermark.",
                "Not documented by the publisher.",
                "Not documented by the publisher.",
                4096,
                6100,
                "Python 3.10 or newer with torch 2.6, torchaudio, transformers 5.2, diffusers 0.29 and the chatterbox-tts package",
                files,
                open);
    }

    public long totalBytes() {
        long t = 0;
        for (TtsComponent c : components) t += c.bytes;
        return t;
    }

    public long requiredBytes() {
        long t = 0;
        for (TtsComponent c : components) if (c.required) t += c.bytes;
        return t;
    }

    public String humanTotal() {
        return String.format("%.2f GB", totalBytes() / (1024.0 * 1024.0 * 1024.0));
    }
}
