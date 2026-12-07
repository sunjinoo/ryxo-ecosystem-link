package com.dsx.theme;

import com.dsx.core.Json;
import com.dsx.core.Log;
import com.dsx.i18n.I18n;
import com.dsx.i18n.T;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Composes a skin description in the active language from the skin vocabulary rather than translating
 * 430 sentences by hand.
 *
 * The library's descriptions are built from 26 palette identity lines, 10 shape names, 10 shape phrases,
 * 6 component element labels and two templates. The vocabulary lives in /skins/vocabulary.json; the
 * Arabic for each token lives in the translation table. Names stay Latin: a translated skin name would be
 * a different skin.
 */
public final class SkinText {

    private static final Map<String, String> identity = new HashMap<>();
    private static final Map<String, String> phrase = new HashMap<>();
    private static List<Object> labels = List.of();
    private static String tplFull = "{0}, cut as {1}: {2}. Changes the whole interface.";
    private static String tplPart = "{0}, applied to the {1} only. Rest of the interface keeps the current skin.";
    private static boolean loaded;

    private SkinText() { }

    private static synchronized void ensure() {
        if (loaded) return;
        loaded = true;
        try (InputStream in = SkinText.class.getResourceAsStream("/skins/vocabulary.json")) {
            if (in == null) { Log.warn("no skin vocabulary found; descriptions stay in English"); return; }
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            Map<String, Object> v = Json.parseObject(text);
            for (Map.Entry<String, Object> e : Json.obj(v, "palette_identity").entrySet()) {
                identity.put(e.getKey(), String.valueOf(e.getValue()));
            }
            for (Map.Entry<String, Object> e : Json.obj(v, "shape_phrase").entrySet()) {
                phrase.put(e.getKey(), String.valueOf(e.getValue()));
            }
            labels = Json.list(v, "component_labels");
            Map<String, Object> t = Json.obj(v, "templates");
            if (t.get("comprehensive") != null) tplFull = String.valueOf(t.get("comprehensive"));
            if (t.get("component") != null) tplPart = String.valueOf(t.get("component"));
        } catch (Exception e) {
            Log.error("skin vocabulary failed to load", e);
        }
    }

    /** The description to show for this skin in the active language, falling back to the stored English. */
    public static String describe(Theme th) {
        if (th == null) return "";
        if ("en".equals(I18n.code())) return th.description;
        ensure();
        if (identity.isEmpty()) return T.t(th.description);
        String name = th.name == null ? "" : th.name;
        int slash = name.indexOf(" / ");
        if (slash > 0) {
            String palette = name.substring(0, slash);
            String shape = name.substring(slash + 3);
            String id = identity.get(palette);
            String ph = phrase.get(shape);
            if (id != null && ph != null) {
                return T.fmt(tplFull, T.t(id), T.t(shape.toLowerCase()), T.t(ph));
            }
            return T.t(th.description);
        }
        for (Object o : labels) {
            String label = String.valueOf(o);
            if (name.endsWith(" " + label)) {
                String palette = name.substring(0, name.length() - label.length() - 1);
                String id = identity.get(palette);
                if (id != null) return T.fmt(tplPart, T.t(id), T.t(label.toLowerCase()));
            }
        }
        return T.t(th.description);
    }

    /**
     * Breaks a description into at most {@code lines} short lines so a card can show it in a fixed box.
     *
     * A wrapped label or Text inside a mirrored (right-to-left) card is measured against the wrong edge in
     * JavaFX and spills out of the card, so the card lays out explicit line breaks instead. The character
     * budget is deliberately conservative: at 11px, 34 Arabic characters stay inside a 200px box.
     */
    public static String fit(String s, int perLine, int lines) {
        if (s == null) return "";
        String[] words = s.trim().split("\\s+");
        StringBuilder out = new StringBuilder();
        int lineLen = 0, line = 1;
        for (String w : words) {
            if (lineLen > 0 && lineLen + 1 + w.length() > perLine) {
                if (line >= lines) { out.append("\u2026"); break; }
                out.append('\n');
                line++;
                lineLen = 0;
            }
            if (lineLen > 0) { out.append(' '); lineLen++; }
            out.append(w);
            lineLen += w.length();
        }
        return out.toString();
    }
}
