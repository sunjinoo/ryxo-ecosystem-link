package com.dsx.sensors;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Frame statistics from a stream of frame intervals. Everything here is arithmetic on frames that were actually
 * presented: nothing is estimated, and with no frames there is no figure at all.
 *
 * <p>1% low is the average frame rate over the slowest 1% of frames in the window, which is the definition that
 * matches what players see as stutter. It is computed from the frame intervals, not from an average of averages.
 */
public final class FrameStats {

    private final int windowFrames;
    private final Deque<Double> recent = new ArrayDeque<>();
    private final List<Double> window = new ArrayList<>();
    private double lastSecondFrames;
    private long lastSecondAt = System.currentTimeMillis();

    public FrameStats(int windowFrames) {
        this.windowFrames = Math.max(60, windowFrames);
    }

    public synchronized void reset() {
        recent.clear();
        window.clear();
        lastSecondFrames = 0;
        lastSecondAt = System.currentTimeMillis();
    }

    /** One presented frame, given the milliseconds since the previous one. */
    public synchronized void frame(double msBetweenPresents) {
        if (!(msBetweenPresents > 0) || Double.isNaN(msBetweenPresents) || msBetweenPresents > 5000) return;
        recent.addLast(msBetweenPresents);
        window.add(msBetweenPresents);
        while (window.size() > windowFrames) window.remove(0);
        lastSecondFrames++;
        long now = System.currentTimeMillis();
        if (now - lastSecondAt >= 1000) {
            lastSecondFrames = 0;
            lastSecondAt = now;
        }
    }

    /** Frames presented in the last second, which is what a player reads as the current frame rate. */
    public synchronized double currentFps() {
        return lastSecondFrames;
    }

    public synchronized double averageFps() {
        if (window.isEmpty()) return 0;
        double sum = 0;
        for (double ms : window) sum += ms;
        return 1000.0 / (sum / window.size());
    }

    public synchronized double averageFrameTimeMs() {
        if (window.isEmpty()) return 0;
        double sum = 0;
        for (double ms : window) sum += ms;
        return sum / window.size();
    }

    /** The average frame rate across the slowest 1% of frames in the window. */
    public synchronized double low1PercentFps() {
        if (window.size() < 20) return 0;
        List<Double> sorted = new ArrayList<>(window);
        sorted.sort((a, b) -> Double.compare(b, a));
        int take = Math.max(1, (int) Math.ceil(sorted.size() * 0.01));
        double sum = 0;
        for (int i = 0; i < take; i++) sum += sorted.get(i);
        return 1000.0 / (sum / take);
    }

    public synchronized int sampleCount() {
        return window.size();
    }
}
