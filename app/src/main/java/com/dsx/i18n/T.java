package com.dsx.i18n;

import com.dsx.core.Log;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Source-string translation. The key is the English text exactly as it appears in the interface, so a
 * missing entry shows the English rather than a key name, and a translator can work straight from the
 * table without reading the Java.
 *
 * Table files live in /i18n/&lt;code&gt;.tsv, one entry per line: English TAB translation. Lines starting
 * with # are comments. Loaded once per language.
 *
 * Deliberately not a scene-graph pass: the dashboard rewrites its labels from the metrics sampler every
 * second, and a one-shot pass over the built nodes would revert live text to English.
 */
public final class T {

    private static String loadedFor = null;
    private static final Map<String, String> table = new HashMap<>();
    private static final Map<String, String> reverse = new HashMap<>();

    private T() { }

    private static synchronized void ensure() {
        String code = I18n.code();
        if (code.equals(loadedFor)) return;
        table.clear();
        reverse.clear();
        loadedFor = code;
        if ("en".equals(code)) return;
        String path = "/i18n/" + code + ".tsv";
        try (InputStream in = T.class.getResourceAsStream(path)) {
            if (in == null) { Log.warn("no translation table at " + path); return; }
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                String k = unescape(line.substring(0, tab));
                String v = unescape(line.substring(tab + 1));
                table.put(k, v);
                reverse.put(v, k);
            }
            Log.info("translation table " + path + ": " + table.size() + " entries");
        } catch (Exception e) {
            Log.error("translation table " + path + " failed to load", e);
        }
    }

    /** \t, \n and \\ escapes so one entry stays on one line. */
    private static String unescape(String s) {
        return s.replace("\\t", "\t").replace("\\n", "\n").replace("\\\\", "\\");
    }

    /** The text to show for this English source string in the active language. */
    public static String t(String en) {
        if (en == null || en.isEmpty()) return en;
        ensure();
        if (table.isEmpty()) { I18n.noteMissing(en); return en; }
        String v = table.get(en);
        if (v == null || v.isBlank()) { I18n.noteMissing(en); return en; }
        return v;
    }

    /**
     * The separator between items in a list. Punctuation is not the same in every language - a comma sits low and to
     * the left in Latin text and low and to the right in Arabic - so the separator is a table entry like any other
     * string, and a list built in code reads it instead of hard-coding a Latin comma into an Arabic sentence.
     */
    public static String listSep() {
        return t(", ");
    }

    /** Translate known keys; leave already formatted diagnostics intact. */
    public static String tIfPresent(String text) {
        return has(text) ? t(text) : text;
    }

    /**
     * A count with its noun in the right number: "1 core", "4 cores". The singular is its own table entry, not an
     * "s" glued on by code: English is the only one of the six languages where that trick works, and a sentence
     * reading "1 cores" is the kind of thing a person has to notice and correct for us.
     */
    public static String count(long n, String one, String many) {
        return fmt(n == 1 ? one : many, n);
    }

    /** Translate a pattern and fill {0}, {1}... so a sentence built at runtime stays one translatable unit. */
    public static String fmt(String en, Object... args) {
        String s = t(en);
        for (int i = 0; i < args.length; i++) s = s.replace("{" + i + "}", String.valueOf(args[i]));
        return s;
    }

    /**
     * How many entries a language's table holds. Used to decide whether a language may be offered at all: a
     * language with only the navigation labels translated is not a language, it is a half-translated interface.
     */
    public static int tableSize(String code) {
        if (code == null || code.isBlank()) return 0;
        if ("en".equals(code)) return Integer.MAX_VALUE;
        String path = "/i18n/" + code + ".tsv";
        int n = 0;
        try (InputStream in = T.class.getResourceAsStream(path)) {
            if (in == null) return 0;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                if (line.indexOf('\t') > 0) n++;
            }
        } catch (Exception e) {
            return 0;
        }
        return n;
    }

    /** The number of content keys the interface asks for. tools/i18n-audit.py reports the same figure. */
    public static final int REQUIRED_CONTENT_KEYS = 781;

    /** True when this exact English string has a translation in the active language. */
    public static boolean has(String en) {
        ensure();
        String v = table.get(en);
        return v != null && !v.isBlank();
    }

    /** The English source string for a translated one, so a translated control value can still be compared. */
    public static String en(String shown) {
        if (shown == null) return null;
        ensure();
        return reverse.getOrDefault(shown, shown);
    }

    /** How many entries the active language's table holds, for the honest counter in Settings. */
    public static int size() { ensure(); return table.size(); }
}
