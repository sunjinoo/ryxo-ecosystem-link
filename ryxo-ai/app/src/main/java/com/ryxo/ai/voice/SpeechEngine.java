package com.ryxo.ai.voice;

/**
 * A speech engine this machine really has. Each implementation drives an engine that is installed or downloaded and
 * verified; when none is available the engine says why and Lisa stays silent instead of pretending to speak.
 */
public interface SpeechEngine {
    boolean available();

    String mechanism();

    String reason();

    void speak(String text, VoiceProfile profile, String languageCode) throws Exception;

    /**
     * The same utterance as a WAV file instead of sound from the speaker, for a caller that carries the audio
     * somewhere else. Engines that can only play throw with the reason a person can read.
     */
    default byte[] wav(String text, VoiceProfile profile, String languageCode) throws Exception {
        String why = reason();
        throw new java.io.IOException(why == null || why.isEmpty()
                ? "this voice can only play, it cannot hand back an audio file" : why);
    }

    void stop();

    boolean speaking();

    /**
     * The voice this engine can actually produce: "female" (Lisa) or "male" (Alex). The interface names the assistant
     * from this, so it never calls a male voice Lisa.
     */
    default String builtinPersona() { return "female"; }
}
