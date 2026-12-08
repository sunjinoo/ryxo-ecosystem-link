package com.dsx.voice;

import java.util.List;

/**
 * The wake word: what was said, which persona it was said to, and the command that followed.
 *
 * <p>Matching is plain text over the transcript the recogniser produced. A phrase only counts when it stands as
 * words of its own, so "hey lisa" inside "they lisa" is not a wake.
 */
public final class WakeWord {

    public static final class Hit {
        public final String phrase;
        public final String command;

        Hit(String phrase, String command) { this.phrase = phrase; this.command = command; }

        @Override public String toString() { return phrase + " -> " + command; }
    }

    private WakeWord() { }

    /** Lower case, punctuation turned into spaces, runs of spaces collapsed. */
    static String normalise(String text) {
        if (text == null) return "";
        String t = text.toLowerCase(java.util.Locale.ROOT);
        t = t.replaceAll("[\\p{Punct}،؛؟«»]", " ");
        return t.replaceAll("\\s+", " ").trim();
    }

    /**
     * Null when no wake phrase was said. The command is everything after the phrase, empty when nothing followed.
     */
    public static Hit match(String transcript, List<String> phrases) {
        String text = normalise(transcript);
        if (text.isEmpty() || phrases == null) return null;
        Hit best = null;
        for (String raw : phrases) {
            String phrase = normalise(raw);
            if (phrase.isEmpty()) continue;
            int at = (" " + text + " ").indexOf(" " + phrase + " ");
            if (at < 0) continue;
            String before = (" " + text + " ").substring(0, at).trim();
            String after = (" " + text + " ").substring(at + phrase.length() + 2).trim();
            // the earliest phrase in the sentence wins, so "hey lisa" beats a later "lisa"
            if (best == null || before.length() < text.indexOf(best.phrase)) {
                best = new Hit(phrase, after);
            }
        }
        return best;
    }
}
