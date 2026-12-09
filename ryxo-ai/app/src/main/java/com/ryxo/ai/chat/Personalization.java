package com.ryxo.ai.chat;

import com.ryxo.ai.core.Settings;

/**
 * The person's own standing instructions and the length they want answers at.
 *
 * <p>This is the only place the assistant's behaviour is shaped by the person rather than by the edition, and it is
 * inspectable and switchable: the same text that reaches the model is the text the settings screen shows, and one
 * switch removes it. It never leaves the machine, and it is not stored anywhere except the settings file.
 */
public final class Personalization {

    public static final String SHORT = "short";
    public static final String BALANCED = "balanced";
    public static final String DETAILED = "detailed";

    /** Off means the model is sent nothing from this class, whatever is saved. */
    public static volatile boolean enabled = true;
    /** The person's own words, as typed. */
    public static volatile String instructions = "";
    /** One of SHORT, BALANCED, DETAILED. */
    public static volatile String style = BALANCED;

    private Personalization() { }

    public static void load(Settings settings) {
        if (settings == null) return;
        enabled = settings.getBool("personalization.enabled", true);
        instructions = settings.getString("personalization.instructions", "");
        style = normalise(settings.getString("personalization.style", BALANCED));
    }

    public static void save(Settings settings, boolean on, String text, String wanted) {
        enabled = on;
        instructions = text == null ? "" : text.trim();
        style = normalise(wanted);
        if (settings == null) return;
        settings.set("personalization.enabled", enabled);
        settings.set("personalization.instructions", instructions);
        settings.set("personalization.style", style);
    }

    /** What the model is told, or an empty string when the person turned this off or wrote nothing. */
    public static String block() {
        if (!enabled) return "";
        StringBuilder b = new StringBuilder();
        String text = instructions == null ? "" : instructions.trim();
        if (!text.isEmpty()) {
            b.append("\n\nThe user's own instructions. Follow them: ").append(text);
        }
        String length = switch (normalise(style)) {
            case SHORT -> "Answer briefly: the shortest answer that is still correct.";
            case DETAILED -> "Answer in detail, with the steps, when the question needs them.";
            default -> "Answer at the length the question needs: no padding, no cutting what is needed.";
        };
        if (b.length() == 0) return "\n\n" + length;
        return b.append("\n\n").append(length).toString();
    }

    /** A name the settings screen can show for the current length. */
    public static String styleId() { return normalise(style); }

    private static String normalise(String s) {
        if (s == null) return BALANCED;
        String t = s.trim().toLowerCase(java.util.Locale.ROOT);
        return t.equals(SHORT) || t.equals(DETAILED) ? t : BALANCED;
    }
}
