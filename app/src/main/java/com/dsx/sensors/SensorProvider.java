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

    /** Whether the source exists on this machine right now. */
    boolean available();

    /** Why it cannot run, with the file, library or service it looked for. Empty when available. */
    String unavailableReason();

    /** The readings this provider can produce now. Empty when it is not available. */
    List<Reading> read();
}
