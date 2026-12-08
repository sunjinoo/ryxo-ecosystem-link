package com.dsx.modforge;

import java.util.ArrayList;
import java.util.List;

/** One mod project: what it is called, and which real RYXO components it changes. */
public final class ModProject {

    /** The three starting points the forge offers. */
    public enum Template {
        THEME_TWEAK("theme-tweak", "Theme tweak", "Change the accent and widget set of an installed desktop theme."),
        SKIN_VARIANT("skin-variant", "Skin variant", "Build on an installed skin and change a few surface colours."),
        WIDGET_SET("widget-set", "Widget set", "Pick a set of widgets and the layout they sit in.");

        public final String id;
        public final String label;
        public final String description;

        Template(String id, String label, String description) {
            this.id = id;
            this.label = label;
            this.description = description;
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
