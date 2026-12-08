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

    /**
     * The NAMAA Egyptian Arabic model as it actually loads: the Egyptian fine-tune supplies the text-to-speech
     * transformer, and the rest of the pipeline comes from the Chatterbox base repository the publisher names.
     * Both are MIT; each file is attributed to the repository it comes from.
     */
    public static TtsModelManifest namaa() {
        final String namaa = "https://huggingface.co/NAMAA-Space/NAMAA-Egyptian-TTS";
        final String namaaRev = "bee585b6bc3a3180e257f57d5fd84fa14c31db83";
        final String base = "https://huggingface.co/ResembleAI/chatterbox";
        final String baseRev = "5bb1f6ee58e50c3b8d408bc82a6d3740c2db6e18";

        List<TtsComponent> files = new ArrayList<>();
        // the Egyptian fine-tune itself: the multilingual text-to-speech transformer
        files.add(new TtsComponent("t3_mtl23ls_v2.safetensors", "t3_mtl23ls_v2.safetensors", namaa, namaaRev,
                2143989752L, "091507e8c2b2918061879f5477f5b43b15d13a7569ac38edc32def959fedc567", true));
        // the rest of the pipeline, from the base repository the publisher's own example loads it from
        files.add(new TtsComponent("s3gen.pt", "s3gen.pt", base, baseRev,
                1057165844L, "9b9ff07e60b20c136e2b1b3d7563a24604e8d2c4c267888d1ee929dd0151d2a3", true));
        files.add(new TtsComponent("ve.pt", "ve.pt", base, baseRev,
                5698626L, "4b16d836bc598509860f6fa068165a8bb5e9ac84f05582dfcf278a5a372879f1", true));
        files.add(new TtsComponent("conds.pt", "conds.pt", base, baseRev,
                107374L, "6552d70568833628ba019c6b03459e77fe71ca197d5c560cef9411bee9d87f4e", true));
        files.add(new TtsComponent("grapheme_mtl_merged_expanded_v1.json", "grapheme_mtl_merged_expanded_v1.json",
                base, baseRev, 69989L, "69632f47220a788a52ce2661d096453c5655e9bf25289d89a8d832c46ee07dbf", true));
        files.add(new TtsComponent("tokenizer.json", "tokenizer.json", base, baseRev,
                25470L, "d71e3a44eabb1784df9a68e9f95b251ecbf1a7af6a9f50835856b2ca9d8c14a5", true));
        // only the Chinese path reads this; speech works without it
        files.add(new TtsComponent("Cangjie5_TC.json", "Cangjie5_TC.json", base, baseRev,
                1920163L, "7073fd9de919443ae88e0bd2449917a65fe54898a4413ed1edcc4b67f28bce8c", false));

        List<String> open = new ArrayList<>();
        open.add("The reference voice in conds.pt: the MIT licence covers the file, but the speaker's own permission "
                + "to be used as a synthetic voice is not documented by the publisher.");
        open.add("Training data: the publisher states no data provenance, so no training-data restriction can be confirmed or ruled out.");
        open.add("The Python package pykakasi, pulled in by the Chatterbox runtime for Japanese, is GPL-3.0-or-later. "
                + "RYXO must not redistribute a bundle containing it; the runtime is installed on the user's machine instead.");
        open.add("The model loads through the Chatterbox multilingual pipeline, not through the model card's own example "
                + "verbatim: the card loads the base weights first and then the Egyptian transformer over them, which "
                + "needs a network fetch. This build downloads the same files up front and loads them from disk, so it "
                + "can run offline.");

        return new TtsModelManifest(
                "namaa-egyptian-tts",
                "NAMAA-Egyptian-TTS",
                namaaRev,
                namaa,
                "ResembleAI/chatterbox",
                base,
                "MIT",
                true,
                true,
                "NAMAA-Egyptian-TTS by NAMAA Community (MIT), built on Chatterbox by Resemble AI (MIT). "
                        + "Audio produced by Chatterbox carries Resemble AI's Perth watermark.",
                "Not documented by the publisher.",
                "Not documented by the publisher.",
                4096,
                4900,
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
