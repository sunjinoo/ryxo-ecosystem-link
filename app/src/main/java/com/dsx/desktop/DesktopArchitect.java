package com.dsx.desktop;

import java.util.ArrayList;
import java.util.List;

/**
 * Composes a desktop from a few answers.
 *
 * <p>This is rules, not a model: the same answers always produce the same desktop, every choice carries the reason it
 * was made, and nothing here pretends to have understood anything. The rules are small and readable on purpose, so a
 * user can see why they were given the desktop they were given.
 */
public final class DesktopArchitect {

    /** What the person says they do with the machine. */
    public enum Purpose { WORK, GAMING, STUDIO, MEDIA }

    /** How much they want on screen at once. */
    public enum Density { CALM, BALANCED, BUSY }

    /** The light they want. */
    public enum Palette { WARM, COOL, NEUTRAL }

    /** The answers. */
    public static final class Answers {
        public final Purpose purpose;
        public final Density density;
        public final Palette palette;
        public final boolean nightUse;

        public Answers(Purpose purpose, Density density, Palette palette, boolean nightUse) {
            this.purpose = purpose;
            this.density = density;
            this.palette = palette;
            this.nightUse = nightUse;
        }
    }

    /** The desktop the rules produce, with the reason behind each part. */
    public static final class Plan {
        public final String themeKey;
        public final String layout;
        public final List<String> widgets = new ArrayList<>();
        public final List<String> reasons = new ArrayList<>();
        public String summary;

        Plan(String themeKey, String layout, String summary) {
            this.themeKey = themeKey;
            this.layout = layout;
            this.summary = summary;
        }
    }

    private DesktopArchitect() { }

    /** Rules in, desktop out. Every branch states its reason so the result can be argued with. */
    public static Plan design(Answers a) {
        if (a == null) return design(new Answers(Purpose.WORK, Density.BALANCED, Palette.NEUTRAL, false));
        String theme;
        switch (a.purpose) {
            case GAMING:
                theme = "12";
                break;
            case STUDIO:
                theme = "290";
                break;
            case MEDIA:
                theme = "17";
                break;
            default:
                theme = "02";
        }

        String layout;
        switch (a.density) {
            case CALM:
                layout = "focus";
                break;
            case BUSY:
                layout = "grid";
                break;
            default:
                layout = "stack";
        }

        Plan plan = new Plan(theme, layout, "");
        plan.reasons.add("Theme " + theme + " because the desktop is used mostly for "
                + a.purpose.name().toLowerCase(java.util.Locale.ROOT) + ".");
        plan.reasons.add("Layout " + layout + " because you asked for a "
                + a.density.name().toLowerCase(java.util.Locale.ROOT) + " screen.");
        plan.reasons.add("Palette " + a.palette.name().toLowerCase(java.util.Locale.ROOT)
                + ": it decides which of the bundled backgrounds is offered first.");

        // widgets follow the purpose, then density trims or adds
        if (a.purpose == Purpose.GAMING) {
            plan.widgets.add("fps");
            plan.widgets.add("gpu-temp");
            plan.reasons.add("Frame counter and GPU temperature, because a gaming desktop is read while playing.");
        } else if (a.purpose == Purpose.STUDIO) {
            plan.widgets.add("cpu");
            plan.widgets.add("memory");
            plan.reasons.add("CPU and memory, because a studio desktop is read while something renders.");
        } else if (a.purpose == Purpose.MEDIA) {
            plan.widgets.add("now-playing");
            plan.reasons.add("Now playing, because the media desktop is about what is on.");
        } else {
            plan.widgets.add("clock");
            plan.widgets.add("tasks");
            plan.reasons.add("Clock and tasks, because a work desktop is read for time and for what is next.");
        }
        if (a.density == Density.BUSY) {
            plan.widgets.add("storage");
            plan.widgets.add("network");
            plan.reasons.add("Storage and network added because you asked for a busy screen.");
        }
        if (a.density == Density.CALM) {
            plan.widgets.remove("network");
            plan.reasons.add("Only what the purpose needs, because you asked for a calm screen.");
        }
        if (a.nightUse) {
            plan.reasons.add("Night use noted: the darker of the bundled backgrounds is offered first.");
        }
        plan.summary = describe(plan);
        return plan;
    }

    private static String describe(Plan plan) {
        StringBuilder b = new StringBuilder();
        b.append("Theme ").append(plan.themeKey).append(" · layout ").append(plan.layout).append(" · widgets ");
        for (int i = 0; i < plan.widgets.size(); i++) {
            b.append(plan.widgets.get(i));
            if (i + 1 < plan.widgets.size()) b.append(", ");
        }
        return b.toString();
    }

    /** Says what this is, in the words the interface shows above the answers. */
    public static String statement() {
        return "These are rules, not a model. The same answers always produce the same desktop, and every choice below "
                + "says why it was made.";
    }
}
