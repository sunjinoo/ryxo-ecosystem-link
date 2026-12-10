package com.dsx.integration;

/**
 * Whether this build is linked to the rest of the ecosystem, asked in a way that a build without the linking class can
 * answer.
 *
 * <p>Lite and Max are cut without {@code EcosystemLink}, so any class that ships in every edition must not reference it
 * directly: a direct call is a NoClassDefFoundError the moment the class is loaded, which killed those two editions
 * before their window opened. The linking class is therefore asked for by name, and a build that does not carry it
 * answers "not linked" - the same answer an unlinked build gives, so nothing else in the app changes.
 */
public final class LinkStatus {

    /** The class an edition may or may not carry. */
    public static final String LINKER = "com.dsx.integration.EcosystemLink";

    private LinkStatus() { }

    /**
     * What is wrong with the linking code this build carries, in words the page can show, or empty when nothing is.
     *
     * <p>R-10: an edition cut without the linker, or a linker that fails, has nothing to report, which is the same
     * answer as a good code - the page says nothing either way.
     */
    public static String codeProblem() {
        return codeProblem(LINKER);
    }

    /** The same question for a named linker. */
    public static String codeProblem(String linkerClassName) {
        try {
            Class<?> linker = Class.forName(linkerClassName);
            Object problem = linker.getMethod("codeProblem").invoke(null);
            return problem instanceof String text ? text : "";
        } catch (ReflectiveOperationException | RuntimeException absent) {
            return "";
        }
    }

    private static volatile String inboundProblem = "";

    /**
     * Records that the person's confirmation for inbound actions could not be installed, with the reason, or clears it.
     *
     * <p>An install that fails used to leave one warning in a log while the page went on saying Full integration: the
     * page was reporting the strongest state the build could have while the desktop could no longer ask anybody to
     * allow an action, so every inbound action was refused for a reason nobody could see.
     */
    public static void setInboundProblem(String problem) {
        inboundProblem = problem == null ? "" : problem.trim();
    }

    /** The reason the confirmation could not be installed, or empty when it is in place. */
    public static String inboundProblem() {
        return inboundProblem;
    }

    /**
     * The state this build may claim, given what the peer said: "full" stands only when the confirmation for inbound
     * actions is in place, because Full integration is a claim about what this desktop can do and it cannot ask anybody.
     */
    public static String stateFor(String claimed) {
        if ("full".equals(claimed) && !inboundProblem.isEmpty()) return "session";
        return claimed;
    }

    /** Whether this build is linked, using the linker every edition may carry. */
    public static boolean linked(String app, String edition, String version) {
        return linked(LINKER, app, edition, version);
    }

    /**
     * The same question for a named linker, so a test can ask about a class this build does not have.
     *
     * <p>False means "not linked", which is the defined behaviour for a build without the class, a class that is not a
     * linker at all, and a linker that fails: an unlinked build is a working build, and a broken link must not be a
     * reason for the app not to start.
     */
    public static boolean linked(String linkerClassName, String app, String edition, String version) {
        try {
            Class<?> linker = Class.forName(linkerClassName);
            Object pair = linker.getMethod("sync", String.class, String.class, String.class)
                    .invoke(null, app, edition, version);
            if (pair == null) return false;
            Object linked = pair.getClass().getField("linked").get(pair);
            return Boolean.TRUE.equals(linked);
        } catch (ClassNotFoundException absent) {
            // This edition does not carry linking. That is a normal cut, not a failure.
            return false;
        } catch (ReflectiveOperationException | RuntimeException broken) {
            com.dsx.core.Log.warn("ecosystem link: could not be asked, so this build runs unlinked: " + broken);
            return false;
        }
    }
}
