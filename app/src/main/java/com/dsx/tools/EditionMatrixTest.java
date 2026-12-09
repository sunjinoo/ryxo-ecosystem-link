package com.dsx.tools;

import com.dsx.integration.EditionMatrix;

/** The edition compatibility matrix: every pairing decided explicitly rather than by an Infinity-only rule. */
public final class EditionMatrixTest {

    private static int failed = 0;

    public static void main(String[] a) {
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
                EditionMatrix.decide("lite", "infinity").reason.equals("desktop-has-no-integration"));
        check("desktop Max is refused for the desktop's own reason",
                EditionMatrix.decide("max", "max").reason.equals("desktop-has-no-integration"));
        check("AI Lite is refused for the bridge's absence",
                EditionMatrix.decide("infinity", "lite").reason.equals("ai-has-no-bridge"));

        EditionMatrix.Pair max = EditionMatrix.decide("infinity", "max");
        check("desktop Infinity with AI Max integrates", max.integrate);
        check("desktop Infinity with AI Max has machine control", max.machineControl);
        check("that pair carries no refusal", max.reason.isEmpty());

        EditionMatrix.Pair inf = EditionMatrix.decide("infinity", "infinity");
        check("desktop Infinity with AI Infinity integrates", inf.integrate && inf.machineControl);

        check("an edition nobody knows is refused, not guessed",
                !EditionMatrix.decide("infinity", "ultimate").integrate
                        && EditionMatrix.decide("infinity", "ultimate").reason.equals("unknown-edition"));
        check("a blank edition is refused", !EditionMatrix.decide("", "").integrate);

        String t = EditionMatrix.table();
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
