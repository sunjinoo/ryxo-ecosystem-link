package com.dsx.sensors;

import com.dsx.core.Log;

/**
 * Why a reading is missing, as one of a small set of causes rather than a sentence.
 *
 * <p>The providers used to return an English sentence and the Hardware page printed it, which put English on a
 * Chinese card and made forty-nine sentences out of what is really a handful of causes. A provider now names the
 * cause, the card resolves that through the table, and the provider's own sentence goes to the log, where a support
 * conversation can quote it and a customer is not shown our plumbing.
 *
 * <p>Each cause is a key: the string here is the English source the translation tables carry.
 */
public final class Cause {

    private Cause() {
    }

    /** Nothing on this machine measures it at all. A person stops looking. */
    public static final String NO_SENSOR = "This machine has no sensor for it";

    /** The hardware is there and the driver will not report it. A person tries again or updates the driver. */
    public static final String DRIVER = "The driver does not report it";

    /** The interface exists on one platform only. */
    public static final String WINDOWS_ONLY = "Only Windows reports this";
    public static final String LINUX_ONLY = "Only Linux reports this";

    /** The source is present and answered with nothing - a sample was missed, not a fault. */
    public static final String NO_READING = "The source answered but gave no reading";

    /** The tool it reads through is not on this machine. */
    public static final String TOOL_MISSING = "The tool this needs is not installed";

    /** The feature is not in this version of the app. */
    public static final String NOT_IN_VERSION = "Not available in this version";

    /** Nothing is playing, running or open, so there is nothing to read. */
    public static final String NOTHING_RUNNING = "Nothing is playing or running";

    /** Nothing above fits: the card says this, the log says why. */
    public static final String UNKNOWN = "No source could report this";

    /** Every cause, so a check can assert that a reason is one of them rather than a sentence. */
    public static java.util.Set<String> all() {
        return java.util.Set.of(NO_SENSOR, DRIVER, WINDOWS_ONLY, LINUX_ONLY, NO_READING,
                TOOL_MISSING, NOT_IN_VERSION, NOTHING_RUNNING, UNKNOWN);
    }

    /**
     * The detail the card no longer prints, written to the log, and the cause the card shows.
     *
     * <p>A provider calls this instead of returning a sentence: nothing is lost, and nothing English reaches a screen.
     */
    public static String of(String cause, String detail) {
        if (detail != null && !detail.isBlank()) Log.info("sensors: " + detail);
        return cause;
    }
}
