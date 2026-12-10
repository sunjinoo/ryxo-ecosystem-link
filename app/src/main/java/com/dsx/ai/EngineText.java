package com.dsx.ai;

import com.dsx.i18n.T;

/**
 * Text for the assistant pages, taken from the app's own translation table when the key is there.
 *
 * <p>The table is the single place the seven languages live, so nothing here hard-codes a translated sentence. When
 * a key has not been added yet the English default is used instead of showing a raw key, which is what the app does
 * for a missing string everywhere else it matters.
 */
public final class EngineText {

    private EngineText() {
    }

    public static String t(String key, String fallback) {
        try {
            if (T.has(key)) {
                String s = T.t(key);
                if (s != null && !s.isBlank() && !s.equals(key)) return s;
            }
        } catch (RuntimeException ignored) {
            // a missing table must not stop an answer
        }
        return fallback;
    }

    public static String fmt(String key, String fallback, Object... args) {
        try {
            if (T.has(key)) {
                String s = T.t(key);
                if (s != null && !s.isBlank() && !s.equals(key)) return T.fmt(key, args);
            }
        } catch (RuntimeException ignored) {
            // a missing table must not stop an answer
        }
        String out = fallback;
        for (int i = 0; i < args.length; i++) {
            out = out.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return out;
    }
}
