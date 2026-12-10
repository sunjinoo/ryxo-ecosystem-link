package com.dsx.tools;

import com.dsx.integration.EditionMatrix;

/** The edition compatibility matrix: every pairing decided explicitly rather than by an Infinity-only rule. */
public final class EditionMatrixTest {

    private static int failed = 0;

    public static void main(String[] a) {
        // N-5: the two-argument decide() answered with actionsPublished=true, so any caller left on it got a yes it
        // had no evidence for. It is gone, and this is what keeps it gone.
        try {
            com.dsx.integration.EditionMatrix.class.getMethod("decide", String.class, String.class);
            check("decide/2 is gone", false);
        } catch (NoSuchMethodException gone) {
            check("decide/2 is gone", true);
        }
        check("desktop Lite carries no integration",
                !EditionMatrix.desktopCarriesIntegration("lite"));
        check("desktop Max carries no integration",
                !EditionMatrix.desktopCarriesIntegration("max"));
        check("desktop Infinity carries the integration",
                EditionMatrix.desktopCarriesIntegration("infinity"));

        check("AI Lite has no bridge", !EditionMatrix.aiCarriesBridge("lite"));
        check("AI Max has a bridge", EditionMatrix.aiCarriesBridge("max"));
        check("AI Infinity has a bridge", EditionMatrix.aiCarriesBridge("infinity"));

        check("desktop Lite is refused for the desktop's own reason",
                EditionMatrix.decide("lite", "infinity", true).reason.equals("desktop-has-no-integration"));
        check("desktop Max is refused for the desktop's own reason",
                EditionMatrix.decide("max", "max", true).reason.equals("desktop-has-no-integration"));
        check("AI Lite is refused for the bridge's absence",
                EditionMatrix.decide("infinity", "lite", true).reason.equals("ai-has-no-bridge"));

        EditionMatrix.Pair max = EditionMatrix.decide("infinity", "max", true);
        check("desktop Infinity with AI Max integrates", max.integrate);
        check("desktop Infinity with AI Max has machine control", max.machineControl);
        check("that pair carries no refusal", max.reason.isEmpty());

        EditionMatrix.Pair inf = EditionMatrix.decide("infinity", "infinity", true);
        check("desktop Infinity with AI Infinity integrates", inf.integrate && inf.machineControl);

        check("an edition nobody knows is refused, not guessed",
                !EditionMatrix.decide("infinity", "ultimate", true).integrate
                        && EditionMatrix.decide("infinity", "ultimate", true).reason.equals("unknown-edition"));
        check("a blank edition is refused", !EditionMatrix.decide("", "", true).integrate);

        // N-5: the two-argument decide() assumed a machine action was published. It is gone, so no caller can keep
        // the old promise by accident.
        boolean gone;
        try {
            EditionMatrix.class.getMethod("decide", String.class, String.class);
            gone = false;
        } catch (NoSuchMethodException absent) {
            gone = true;
        }
        check("N-5 the matrix cannot be asked with no word about what this desktop publishes", gone);
        check("N-5 and it still answers a pairing that publishes nothing without machine control",
                !EditionMatrix.decide("infinity", "infinity", false).machineControl);

        String t = EditionMatrix.table(true);
        int rows = t.split("\n").length - 1;
        check("the table lists all nine pairings", rows == 9);
        check("the table says AI Max integrates with a desktop that carries it",
                t.contains("infinity | max | yes | yes"));

        if (failed > 0) {
            System.out.println(failed + " FAILED");
            System.exit(1);
        }
        System.out.println("ALL PASS");
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
        if (!ok) failed++;
    }
}
