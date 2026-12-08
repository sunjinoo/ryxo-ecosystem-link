package com.dsx.voice;

/**
 * A speech engine this machine really has.
 *
 * There is no bundled speech synthesiser in this build: each implementation shells out to an engine that is
 * already installed on the operating system, and says which one it is. When none is installed the engine reports
 * itself unavailable with the reason, and Lisa stays silent rather than pretending to speak.
 */
public interface SpeechEngine {

    /** True only when the engine was found on this machine and can be started. */
    boolean available();

    /** What is actually doing the speaking, in plain words, for the interface and the log. */
    String mechanism();

    /** Why the engine is unavailable, in plain words. Empty when it is available. */
    String reason();

    /** Speaks the text; returns immediately, the caller does not block on the sound. */
    void speak(String text, VoiceProfile profile, String languageCode) throws Exception;

    /** Stops anything currently being spoken. */
    void stop();

    boolean speaking();
}
