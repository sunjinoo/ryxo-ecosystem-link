package com.dsx.components;

import java.util.ArrayList;
import java.util.List;

/** The editions as they are named on the site, defined once and read by the site, the installer and the app. */
public final class Editions {

    private Editions() {
    }

    public static Edition infinity() {
        List<String> all = new ArrayList<>();
        for (Component c : ComponentCatalogue.all()) all.add(c.id);
        return new Edition("infinity", "Infinity",
                "Everything, including Lisa's voice and every optional component.",
                "The complete RYXO: the application, the desktop themes and skins, and Lisa with her Egyptian voice "
                        + "engine and the assistant components as they become available.",
                List.of("Every page and every editor", "170 desktop themes and 20 skins",
                        "Lisa's chat, tools and Egyptian voice engine", "Components installable later, encrypted at rest"),
                "Lisa's language model and her hearing are not packaged yet, so they appear in this edition as parts that are not available.",
                all);
    }

    public static Edition max() {
        List<String> ids = new ArrayList<>();
        for (Component c : ComponentCatalogue.all()) if (c.group != Component.Group.LISA) ids.add(c.id);
        return new Edition("max", "Max",
                "The full application, without the assistant.",
                "Every page, editor, theme and skin, and none of Lisa. For someone who wants the desktop work and not the assistant.",
                List.of("Every page and every editor", "170 desktop themes and 20 skins", "No assistant components at all"),
                "Nothing from this edition is left out; the assistant is the only thing it does not include.",
                ids);
    }

    public static Edition lite() {
        List<String> ids = new ArrayList<>();
        ids.add("core-app");
        ids.add("core-runtime");
        return new Edition("lite", "Lite",
                "The essentials only.",
                "The application and its runtime, with nothing optional downloaded. The smallest thing that runs.",
                List.of("The core application and its runtime", "No themes pack, no assistant"),
                "The icon editor, Mod Forge and the other editors are inside the application payload today, so a Lite "
                        + "build that physically leaves them out needs the application split into parts, which is not done yet.",
                ids);
    }

    public static List<Edition> all() {
        return List.of(infinity(), max(), lite());
    }

    public static Edition byId(String id) {
        for (Edition e : all()) if (e.id.equals(id)) return e;
        return null;
    }
}
