package com.dsx.integration;

/**
 * Which Desktop edition and which RYXO AI edition may link, and what the link carries.
 *
 * <p>This replaces the earlier rule that only Desktop Infinity with AI Infinity could integrate. That rule was wrong:
 * the publisher's instruction of 2026-12-09 05:56 is that RYXO AI Max supports the integration system too, connects
 * through the Integration Manager and the local IPC path, and keeps its own edition limits without unlocking
 * Infinity-exclusive features. Machine control is part of the integration system rather than an Infinity feature, so Max
 * carries it; what Max must not gain is anything the AI product reserves for its own top edition.
 *
 * <p>Both products read this one table, so the desktop's outbound gate, the inbound listener and the contract cannot
 * drift apart, and the matrix can be published to the AI side verbatim.
 */
public final class EditionMatrix {

    public static final String LITE = "lite";
    public static final String MAX = "max";
    public static final String INFINITY = "infinity";

    /** What one pairing gets. {@code reason} is the refusal code when {@code integrate} is false. */
    public static final class Pair {
        public final boolean integrate;
        public final boolean machineControl;
        public final String reason;

        Pair(boolean integrate, boolean machineControl, String reason) {
            this.integrate = integrate;
            this.machineControl = machineControl;
            this.reason = reason;
        }
    }

    private EditionMatrix() {
    }

    private static String norm(String edition) {
        return edition == null ? "" : edition.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /** Whether a Desktop edition ships the integration at all. The other two editions carry none of the classes. */
    public static boolean desktopCarriesIntegration(String desktopEdition) {
        return INFINITY.equals(norm(desktopEdition));
    }

    /** Whether a Desktop edition ships the inbound listener that carries the AI's commands. */
    public static boolean desktopCarriesListener(String desktopEdition) {
        return desktopCarriesIntegration(desktopEdition);
    }

    /** Whether an AI edition ships the desktop bridge. */
    public static boolean aiCarriesBridge(String aiEdition) {
        String a = norm(aiEdition);
        return MAX.equals(a) || INFINITY.equals(a);
    }

    // N-5: the two-argument decide() is gone. It answered with actionsPublished=true, so any caller on the old
    // signature kept the promise that machine control exists on a system where nothing is published. Every caller now
    // says what this desktop publishes.

    /**
     * The decision for one pairing, given whether this desktop publishes a machine action on this system at all.
     *
     * <p>Machine control is granted only when something is actually published. A desktop that carries the integration
     * but publishes nothing here - Windows today, where the launcher and the player interface this build drives are
     * absent - says so in the pairing instead of promising control the person can never use. Nothing else about the
     * pairing changes: the session is still granted, and only the machine-control claim is withheld.
     */
    public static Pair decide(String desktopEdition, String aiEdition, boolean actionsPublished) {
        String d = norm(desktopEdition);
        String a = norm(aiEdition);
        if (!known(d) || !known(a)) return new Pair(false, false, "unknown-edition");
        if (!desktopCarriesIntegration(d)) return new Pair(false, false, "desktop-has-no-integration");
        if (!aiCarriesBridge(a)) return new Pair(false, false, "ai-has-no-bridge");
        return new Pair(true, actionsPublished, actionsPublished ? "" : "no-published-action");
    }

    private static boolean known(String edition) {
        return LITE.equals(edition) || MAX.equals(edition) || INFINITY.equals(edition);
    }

    /**
     * The whole matrix as a table: every pairing, what it gets, and why it does not when it does not. The machine-control
     * column needs to know whether the desktop asking publishes anything, so it is a parameter and not an assumption.
     */
    public static String table(boolean actionsPublished) {
        StringBuilder b = new StringBuilder();
        b.append("Desktop edition | RYXO AI edition | Integrates | Machine control | Otherwise\n");
        for (String d : new String[]{LITE, MAX, INFINITY}) {
            for (String a : new String[]{LITE, MAX, INFINITY}) {
                Pair p = decide(d, a, actionsPublished);
                b.append(d).append(" | ").append(a).append(" | ")
                        .append(p.integrate ? "yes" : "no").append(" | ")
                        .append(p.machineControl ? "yes" : "no").append(" | ")
                        .append(p.reason.isEmpty() ? "" : p.reason).append('\n');
            }
        }
        return b.toString();
    }
}
