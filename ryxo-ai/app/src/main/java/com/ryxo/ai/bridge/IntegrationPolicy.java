package com.ryxo.ai.bridge;

/**
 * The decision half of the desktop integration contract (docs/integration-contract.md, section 7): given what the
 * Desktop claimed and what this package carries, what state the pair runs in.
 *
 * <p>No sockets and no files here on purpose, so each of the nine combinations can be asserted directly. The one rule
 * it encodes: full integration is Desktop Infinity with AI Infinity and nothing else, and an unverified Desktop never
 * gets full.
 */
public final class IntegrationPolicy {

    public static final String FULL = "full";
    public static final String ASSISTED = "assisted";
    public static final String OFF = "off";

    /** What the pair may do, and why. */
    public static final class Decision {
        public final String state;
        public final boolean control;
        public final boolean voice;
        public final String reason;

        Decision(String state, boolean control, boolean voice, String reason) {
            this.state = state;
            this.control = control;
            this.voice = voice;
            this.reason = reason;
        }

        public boolean isOff() { return OFF.equals(state); }
    }

    private IntegrationPolicy() { }

    private static Decision off(String reason) { return new Decision(OFF, false, false, reason); }

    /**
     * @param version       the protocol version the Desktop sent
     * @param product       the product the Desktop says it is
     * @param edition       the Desktop edition it says it is
     * @param record        the verdict on the Desktop's build record (section 6a)
     * @param aiEdition     the edition this package is, from its own stamp
     * @param aiHasBridge   whether this package carries desktop-bridge
     * @param aiHasControl  whether this package carries lisa-desktop-control
     * @param aiHasVoice    whether this package carries lisa-voice
     */
    public static Decision decide(String version, String product, String edition, IntegrationRecord.Verdict record,
                                  String aiEdition, boolean aiHasBridge, boolean aiHasControl,
                                  boolean aiHasVoice) {
        if (!"1".equals(trim(version))) return off("version");
        if (!"RYXO Desktop".equals(trim(product))) return off("wrong-product");
        String desktop = trim(edition).toLowerCase(java.util.Locale.ROOT);
        if (!desktop.equals("lite") && !desktop.equals("max") && !desktop.equals("infinity")) {
            return off("unknown-edition");
        }
        if (desktop.equals("lite")) return off("desktop-has-no-integration");
        if (!aiHasBridge) return off("ai-has-no-bridge");
        boolean bothInfinity = desktop.equals("infinity") && "infinity".equals(trim(aiEdition).toLowerCase(java.util.Locale.ROOT));
        if (bothInfinity && record == IntegrationRecord.Verdict.VERIFIED) {
            return new Decision(FULL, aiHasControl, aiHasVoice, "both-infinity");
        }
        // Both Infinity but the record did not verify: say which step failed rather than a bare cap.
        String reason = bothInfinity ? record.reason : "pair-capped";
        return new Decision(ASSISTED, aiHasControl, aiHasVoice, reason);
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }
}
