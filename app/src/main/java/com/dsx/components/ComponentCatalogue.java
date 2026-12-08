package com.dsx.components;

import java.util.ArrayList;
import java.util.List;

/**
 * The one list of components that both the installer wizard and the app read.
 *
 * <p>Sizes are measured or marked as not measured; there is no third kind of number here. The application payload
 * is the real size of the built jar. The voice engine is the sum of the files its publisher serves, each with its
 * own checksum. Anything not yet chosen is listed as pending rather than left out, so nothing looks missing.
 */
public final class ComponentCatalogue {

    private ComponentCatalogue() {
    }

    public static List<Component> all() {
        List<Component> out = new ArrayList<>();

        out.add(new Component("core-app", Component.Group.CORE, "RYXO application",
                "The desktop, the theme engine, the editors, the pages and Lisa's chat. Nothing else runs without it.",
                15763097L, true, "Proprietary - RYXO", "", "", "", true,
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

        out.add(new Component("lisa-voice-namaa", Component.Group.LISA, "Lisa's Egyptian voice (NAMAA)",
                "Speaks Lisa's answers in Egyptian Arabic, locally, with no network and no account.",
                3208977218L, true, "MIT", "https://huggingface.co/NAMAA-Space/NAMAA-Egyptian-TTS", "", "", false,
                Component.Readiness.READY, List.of("core-app"),
                "Seven files from two MIT repositories, each with the publisher's own checksum. The reference voice's "
                        + "speaker rights are not documented, and the runtime pulls in a GPL package that RYXO must not redistribute.",
                4096, 4900, false));

        out.add(new Component("lisa-llm", Component.Group.LISA, "Lisa's language model",
                "Answers questions offline instead of the preset rules.",
                0L, false, "not chosen yet", "", "", "", false,
                Component.Readiness.PENDING, List.of("core-app"),
                "No model has been selected for this yet, so no size and no licence are claimed. It appears here so it "
                        + "is visibly not installed rather than silently missing.",
                0, 0, false));

        out.add(new Component("lisa-asr", Component.Group.LISA, "Lisa's hearing",
                "Turns your speech into text on this machine. Separate from the voice engine and left untouched by it.",
                0L, false, "not chosen yet", "", "", "", false,
                Component.Readiness.PENDING, List.of("core-app"),
                "Not packaged yet. The speech-recognition engine stays independent of the voice engine by design.",
                0, 0, false));

        return out;
    }

    public static Component byId(String id) {
        for (Component c : all()) if (c.id.equals(id)) return c;
        return null;
    }
}
