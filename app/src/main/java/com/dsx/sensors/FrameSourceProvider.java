package com.dsx.sensors;

import java.util.List;

/**
 * Frame rate, frame times and 1% low. This build has no frame capture source, so every frame metric comes back as
 * not available and this provider is the thing that says so, in the same list as the sources that do work.
 *
 * <p>Frame rate cannot be read from a counter: it needs a frame source, either a per-frame trace from the
 * operating system or a shared-memory block published by a tool the user runs. Neither is present in this build.
 */
public final class FrameSourceProvider implements SensorProvider {

    @Override public String id() { return "framesource"; }

    @Override public String describe() { return "Frame rate, frame times and 1% low, from a per-frame source"; }

    @Override public boolean available() { return false; }

    @Override public String unavailableReason() {
        return "this build has no frame capture source, so frame rate, frame times and 1% low are not measured";
    }

    @Override public List<Reading> read() { return List.of(); }
}
