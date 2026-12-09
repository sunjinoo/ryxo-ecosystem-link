package com.dsx.desktop;

import com.dsx.core.Json;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One named combination of per-element colours.
 *
 * A theme sets one palette for the whole desktop. This lets the clock, the dock, the widget cards, the media card and
 * the visualiser each carry a colour of their own, and saves the whole set under one name, so choosing the name puts
 * every element back the way it was.
 */
public final class ElementTheme {

    /** The elements that can carry a colour of their own. */
    public static final String CLOCK = "CLOCK";
    public static final String DOCK = "DOCK";
    public static final String WIDGETS = "WIDGETS";
    public static final String MEDIA = "MEDIA";
    public static final String VISUALIZER = "VISUALIZER";
    public static final String[] ELEMENTS = {CLOCK, DOCK, WIDGETS, MEDIA, VISUALIZER};

    public String name = "";
    /** element -> #RRGGBB. An element with no entry keeps the theme's own colour. */
    public final Map<String, String> accents = new LinkedHashMap<>();
    /** element -> theme key ("01"): the theme that element is drawn from. Empty means the desktop's own theme. */
    public final Map<String, String> sources = new LinkedHashMap<>();

    public ElementTheme() { }

    public ElementTheme(String name) { this.name = name; }

    public ElementTheme set(String element, String colour) {
        if (colour == null || colour.isBlank()) accents.remove(element);
        else accents.put(element, normalise(colour));
        return this;
    }

    public String accent(String element) { return accents.getOrDefault(element, ""); }

    /** Which theme this element is drawn from; empty puts it back on the desktop's own theme. */
    public ElementTheme setSource(String element, String themeKey) {
        if (themeKey == null || themeKey.isBlank()) sources.remove(element);
        else sources.put(element, themeKey.trim());
        return this;
    }

    public String source(String element) { return sources.getOrDefault(element, ""); }

    /** How many elements take their look from another theme. */
    public int sourced() { return sources.size(); }

    /** How many elements this combination sets, for the list the owner sees. */
    public int size() { return accents.size(); }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        Map<String, Object> colours = new LinkedHashMap<>(accents);
        m.put("accents", colours);
        m.put("sources", new LinkedHashMap<>(sources));
        return m;
    }

    public static ElementTheme fromMap(Map<String, Object> m) {
        ElementTheme t = new ElementTheme(Json.str(m, "name", ""));
        Object colours = m.get("accents");
        if (colours instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) colours).entrySet()) {
                if (e.getKey() != null && e.getValue() != null) t.set(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            }
        }
        Object src = m.get("sources");
        if (src instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) src).entrySet()) {
                if (e.getKey() != null && e.getValue() != null) t.setSource(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            }
        }
        return t;
    }

    /** #RGB and bare hex are accepted; anything that is not a colour is refused rather than stored. */
    static String normalise(String colour) {
        String c = colour.trim();
        if (!c.startsWith("#")) c = "#" + c;
        if (c.length() == 4) c = "#" + c.charAt(1) + c.charAt(1) + c.charAt(2) + c.charAt(2) + c.charAt(3) + c.charAt(3);
        if (!c.matches("#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("not a colour: " + colour);
        return c.toUpperCase(java.util.Locale.ROOT);
    }
}
