package com.dsx.modforge;

import java.util.ArrayList;
import java.util.List;

/** One mod project: what it is called, and which real RYXO components it changes. */
public final class ModProject {

    /** The three starting points the forge offers. */
    public enum Template {
        // No description: nothing in the interface ever drew one. A sentence kept for nobody is copy someone will
        // later translate, test and maintain, so it went rather than gaining a row in six tables.
        THEME_TWEAK("theme-tweak", "Theme tweak"),
        SKIN_VARIANT("skin-variant", "Skin variant"),
        WIDGET_SET("widget-set", "Widget set");

        public final String id;
        public final String label;

        Template(String id, String label) {
            this.id = id;
            this.label = label;
        }

        public static Template byId(String id) {
            for (Template t : values()) if (t.id.equals(id)) return t;
            return THEME_TWEAK;
        }
    }

    public String id = "";
    public String name = "";
    public String version = "1.0.0";
    public String author = "";
    public String description = "";
    public String template = Template.THEME_TWEAK.id;
    /** A desktop theme number, or 0 for none. */
    public int themeNumber;
    /** An installed skin id, or null for none. */
    public String skinId;
    public String accent = "";
    public final List<String> widgets = new ArrayList<>();

    public String fileName() {
        return (id.isEmpty() ? "mod" : id) + "-" + (version.isEmpty() ? "0.0.0" : version) + ".ryxomod";
    }
}
