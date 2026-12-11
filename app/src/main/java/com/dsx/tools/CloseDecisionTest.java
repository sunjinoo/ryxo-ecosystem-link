package com.dsx.tools;

import com.dsx.ui.CloseDecision;

/**
 * The close path's decision, and proof that the app is wired to it.
 *
 * <p>Closing the window was covered only by a manual probe that asserts nothing, so "the app keeps running in the
 * background when you close it" was a claim with nothing behind it. The conditions are now a pure function, checked here
 * branch by branch; and because a pure function with an unconnected caller is the failure this release keeps finding,
 * the last check reads the compiled app class and fails when it does not reference the decision.
 */
public final class CloseDecisionTest {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        // Close to tray on, the icon is up: the window hides and the app keeps running.
        failures += check("close to tray on with a live icon hides the window",
                CloseDecision.decide(true, false, true, "ready", false) == CloseDecision.Outcome.HIDE);
        // Still being installed counts as a place to hide to.
        failures += check("an icon still being installed is a place to hide to",
                CloseDecision.decide(true, false, false, "installing", false) == CloseDecision.Outcome.HIDE);
        // Close to tray off: the app quits.
        failures += check("close to tray off exits",
                CloseDecision.decide(false, false, true, "ready", false) == CloseDecision.Outcome.EXIT);
        // A capture session exits whatever the setting says.
        failures += check("a capture session exits even with close to tray on",
                CloseDecision.decide(true, true, true, "ready", false) == CloseDecision.Outcome.EXIT);
        // No tray at all and no layer: quit.
        failures += check("no notification area and no desktop layer exits",
                CloseDecision.decide(true, false, false, "failed", false) == CloseDecision.Outcome.EXIT);
        // Desktop layer up and no tray: refuse, because quitting would take the desktop with it.
        failures += check("the desktop layer up with no notification area refuses the close",
                CloseDecision.decide(true, false, false, "failed", true) == CloseDecision.Outcome.REFUSE_LAYER_NO_TRAY);
        // Layer up, tray up: hide as usual.
        failures += check("the desktop layer up with a live icon hides the window",
                CloseDecision.decide(true, false, true, "ready", true) == CloseDecision.Outcome.HIDE);
        // Layer up but close to tray switched off by the person: quit, as it always did.
        failures += check("the desktop layer up with close to tray off exits",
                CloseDecision.decide(false, false, false, "failed", true) == CloseDecision.Outcome.EXIT);

        // The wiring: the app's own close handler must reference the decision, or the checks above prove nothing about
        // what closing the window does. This reads the compiled class's constant pool.
        String refs = references("com.dsx.ui.DsxApp");
        failures += check("DsxApp's close path is wired to CloseDecision (compiled class names it "
                + (refs == null ? "nowhere" : "in its constant pool") + ")", refs != null);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** The class file's bytes as text, or null when the class or the reference is not there. */
    private static String references(String className) {
        try {
            java.io.InputStream in = Class.forName(className).getResourceAsStream(
                    className.substring(className.lastIndexOf('.') + 1) + ".class");
            if (in == null) return null;
            byte[] bytes = in.readAllBytes();
            in.close();
            String text = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
            // The enum's name alone is not enough: a caller that mentions the type but never asks it anything would pass.
            // The descriptor of decide(boolean, boolean, boolean, String, boolean) is what a real call puts in the pool.
            boolean calls = text.contains("decide") && text.contains("(ZZZLjava/lang/String;Z)");
            return calls ? text : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static int check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        return ok ? 0 : 1;
    }
}
