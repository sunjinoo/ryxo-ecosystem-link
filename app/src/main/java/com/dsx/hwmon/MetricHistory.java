package com.dsx.hwmon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The recent past of one metric, plus what the whole session has seen.
 *
 * <p>Two different questions live here and they are kept apart on purpose. The ring holds the last few minutes at
 * the sampling interval, which is what a graph draws. The session figures are running totals over every sample
 * since the monitor started, which is what a summary states. A session figure that quietly reset when the ring
 * wrapped would be a lie about a long session, so the totals are kept as counts and sums rather than recomputed
 * from the ring.
 *
 * <p>Only measured values enter either one. A sample where the sensor was absent is not a zero, and averaging
 * absences in with numbers would pull every average down.
 */
public final class MetricHistory {

    private final int capacity;
    private final Deque<double[]> ring = new ArrayDeque<>();
    private long measuredCount;
    private double sum;
    private double min = Double.POSITIVE_INFINITY;
    private double max = Double.NEGATIVE_INFINITY;
    private long firstAt;
    private long lastAt;

    public MetricHistory(int capacity) {
        this.capacity = Math.max(2, capacity);
    }

    public synchronized void add(double value, long at) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return;
        if (firstAt == 0) firstAt = at;
        lastAt = at;
        measuredCount++;
        sum += value;
        min = Math.min(min, value);
        max = Math.max(max, value);
        ring.addLast(new double[]{at, value});
        while (ring.size() > capacity) ring.removeFirst();
    }

    public synchronized int size() { return ring.size(); }

    public synchronized int capacity() { return capacity; }

    public synchronized long measuredCount() { return measuredCount; }

    public synchronized boolean empty() { return measuredCount == 0; }

    public synchronized double average() { return measuredCount == 0 ? 0 : sum / measuredCount; }

    public synchronized double sessionMin() { return measuredCount == 0 ? 0 : min; }

    public synchronized double sessionMax() { return measuredCount == 0 ? 0 : max; }

    public synchronized long firstAt() { return firstAt; }

    public synchronized long lastAt() { return lastAt; }

    public synchronized double last() { return ring.isEmpty() ? 0 : ring.peekLast()[1]; }

    /** The ring's values, oldest first, for a sparkline. */
    public synchronized double[] series() {
        double[] out = new double[ring.size()];
        int i = 0;
        for (double[] p : ring) out[i++] = p[1];
        return out;
    }

    /**
     * A percentile over the values still in the ring, nearest-rank, computed only over measured samples. Used for
     * frame times, where the 99th percentile is the stutter a person actually notices.
     */
    public synchronized double percentile(double fraction) {
        if (ring.isEmpty()) return 0;
        List<Double> v = new ArrayList<>(ring.size());
        for (double[] p : ring) v.add(p[1]);
        v.sort(Double::compare);
        double f = Math.max(0, Math.min(1, fraction));
        int index = (int) Math.ceil(f * v.size()) - 1;
        if (index < 0) index = 0;
        if (index >= v.size()) index = v.size() - 1;
        return v.get(index);
    }

    public synchronized void clear() {
        ring.clear();
        measuredCount = 0;
        sum = 0;
        min = Double.POSITIVE_INFINITY;
        max = Double.NEGATIVE_INFINITY;
        firstAt = 0;
        lastAt = 0;
    }
}
