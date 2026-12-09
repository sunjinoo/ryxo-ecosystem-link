package com.ryxo.ai.bridge;

/**
 * What the desktop may ask of the assistant over the paired socket: a written answer, and the same answer read aloud.
 *
 * <p>The bridge never answers a question itself and never invents audio. When the capability is missing, the
 * implementation throws with a reason a person can read, and the bridge sends that reason back as the error kind the
 * contract names.
 */
public interface Assistant {

    /** The answer to one question, or a thrown exception with a readable reason. */
    String answer(String question) throws Exception;

    /** One utterance as a WAV file, or a thrown exception with a readable reason. */
    byte[] wav(String text) throws Exception;

    /** False when this build has no answer path at all, so the desktop can say so before asking. */
    default boolean canAnswer() { return true; }

    /** False when this build has no voice at all. */
    default boolean canSpeak() { return true; }

    default String noAnswerReason() { return "no answer path is available in this build"; }

    default String noSpeakReason() { return "no voice is available in this build"; }
}
