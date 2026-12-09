package com.dsx.components;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The one list of components that both the installer wizard and the app read.
 *
 * <p>Sizes are measured or marked as not measured; there is no third kind of number here. The application payload
 * is the real size of the built jar. Anything not yet chosen is listed as pending rather than left out, so nothing
 * looks missing. RYXO Desktop installs and runs with nothing from this list but the application and its runtime: no
 * assistant, no chat engine and no voice model is a component of this product.
 */
public final class ComponentCatalogue {

    private ComponentCatalogue() {
    }

    /** The application payload as it exists on this machine: the size of the jar this build is running from. */
    private static long measuredAppBytes() {
        try {
            var src = ComponentCatalogue.class.getProtectionDomain().getCodeSource();
            if (src == null) return 0;
            Path p = Path.of(src.getLocation().toURI());
            if (Files.isRegularFile(p) && p.getFileName().toString().endsWith(".jar")) return Files.size(p);
        } catch (Exception ignored) {
            // Running from loose class files rather than a jar: the size is then not measurable here.
        }
        return 0;
    }

    public static List<Component> all() {
        List<Component> out = new ArrayList<>();
        long appBytes = measuredAppBytes();

        out.add(new Component("core-app", Component.Group.CORE, "RYXO application",
                "The desktop, the theme engine, the editors and the pages. Nothing else runs without it.",
                appBytes, appBytes > 0, "Proprietary - RYXO", "", "", "", true,
                Component.Readiness.READY, List.of(),
                "Measured from the built application jar on this machine; the packaged installer payload is checksummed at build time.",
                512, 120, false));

        out.add(new Component("core-runtime", Component.Group.CORE, "Java runtime",
                "The runtime RYXO runs on. Without it the application cannot start.",
                0L, false, "GPL-2.0 with the Classpath Exception", "https://openjdk.org/legal/gplv2+ce.html", "", "", true,
                Component.Readiness.PENDING, List.of(),
                "The bundled runtime is not built yet, so its size is not claimed. It is measured when the installer is packaged.",
                256, 0, false));

        out.add(new Component("themes-pack", Component.Group.DESKTOP, "Desktop themes and skins",
                "The 170 desktop themes, the 20 skins and their wallpapers.",
                0L, false, "Proprietary - RYXO", "", "", "", false,
                Component.Readiness.PENDING, List.of("core-app"),
                "Today these ship inside the application jar. Split into a downloadable pack only once it is packaged and measured.",
                0, 0, false));

        return out;
    }

    public static Component byId(String id) {
        for (Component c : all()) if (c.id.equals(id)) return c;
        return null;
    }
}
