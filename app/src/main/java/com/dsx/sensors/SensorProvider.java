package com.dsx.sensors;

import java.util.List;

/**
 * One source of sensor readings. A provider says whether it can run on this machine, why not when it cannot, and
 * then returns readings for the metrics it owns. A new source of numbers is a new class here and nothing else:
 * no page and no overlay knows a provider by name.
 */
public interface SensorProvider {

    /** Stable id, used in the source line of every reading it produces. */
    String id();

    /** One line a person can read, saying what this provider reads and from where. */
    String describe();

    /**
     * Whether this source could exist on this platform at all.
     *
     * <p>Different from {@link #available()}: a Linux counter on a Windows machine is not "absent", it was never an
     * option, and its reason - which is about a path or a library this machine does not have - must never be asked for
     * or joined into a sentence. The hub skips a provider that does not apply before it calls anything on it.
     */
    default boolean applies() { return true; }

    /** Whether the source exists on this machine right now. */
    boolean available();

    /** Why it cannot run, with the file, library or service it looked for. Empty when available. */
    String unavailableReason();

    /** The readings this provider can produce now. Empty when it is not available. */
    List<Reading> read();

    /**
     * The readings this provider can produce now for the metrics named, and no work spent on the rest.
     *
     * <p>The default reads everything, which is always correct and sometimes wasteful: a source that enumerates the
     * disks to answer a question about the processor costs milliseconds the caller never asked to pay. A provider
     * that can tell which metrics it was asked for overrides this and skips the rest. The answer may be a subset of
     * the requested ids; the caller reports a requested metric this provider did not produce as not measured, so a
     * narrowing mistake cannot turn into an invented figure.
     */
    default List<Reading> read(java.util.Collection<String> only) { return read(); }
}
