package com.dsx.gaming;

import com.dsx.core.Log;

import java.util.function.LongConsumer;

/**
 * Notices when the machine has been asleep. A lid close suspends the machine and no portable event for it is
 * offered to an ordinary application, so this compares the wall clock with the monotonic clock: if wall time
 * moved much further than the machine's own uptime counter, the difference is time spent suspended.
 * Nothing is guessed - the length of the gap is what is reported.
 */
public final class SessionWatcher {

    /** A gap longer than this is treated as a suspend, not as a slow tick. */
    public static final long SUSPEND_THRESHOLD_MS = 60_000L;

    private final LongConsumer onResume;
    private volatile boolean running;
    private Thread thread;

    public SessionWatcher(LongConsumer onResume) {
        this.onResume = onResume;
    }

    /** Time the machine spent asleep between two samples, in milliseconds. */
    public static long suspendMs(long wallDeltaMs, long monoDeltaMs) {
        return Math.max(0L, wallDeltaMs - monoDeltaMs);
    }

    public static boolean looksLikeSuspend(long wallDeltaMs, long monoDeltaMs) {
        return suspendMs(wallDeltaMs, monoDeltaMs) >= SUSPEND_THRESHOLD_MS;
    }

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(() -> {
            long lastWall = System.currentTimeMillis();
            long lastMono = System.nanoTime() / 1_000_000L;
            while (running) {
                try {
                    Thread.sleep(5_000L);
                } catch (InterruptedException e) {
                    return;
                }
                long wall = System.currentTimeMillis();
                long mono = System.nanoTime() / 1_000_000L;
                long wallDelta = wall - lastWall;
                long monoDelta = mono - lastMono;
                lastWall = wall;
                lastMono = mono;
                if (looksLikeSuspend(wallDelta, monoDelta)) {
                    long slept = suspendMs(wallDelta, monoDelta);
                    Log.info("the machine was asleep for about " + (slept / 1000) + " s");
                    try {
                        onResume.accept(slept);
                    } catch (Exception e) {
                        Log.warn("resume handler failed: " + Log.describe(e));
                    }
                }
            }
        }, "dsx-session-watch");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) { thread.interrupt(); thread = null; }
    }
}
