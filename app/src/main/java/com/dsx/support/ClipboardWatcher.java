package com.dsx.support;

import com.dsx.core.Log;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Watches the system clipboard and feeds new text into the history.
 *
 * Two honest limits, both stated rather than hidden:
 *  - a machine with no clipboard (headless, or a session without a window server) gets {@link #unavailable()}
 *    set to a sentence saying so, and nothing else happens;
 *  - the poll only sees text. Images and files are not stored, because storing them would mean copying
 *    the whole payload on every poll and the history file would grow without a bound the user set.
 */
public final class ClipboardWatcher {

    private final ClipboardStore store;
    private final long intervalMs;
    private ScheduledExecutorService exec;
    private volatile String last;
    private volatile String unavailable;
    private volatile int seen;

    public ClipboardWatcher(ClipboardStore store) { this(store, 900); }

    public ClipboardWatcher(ClipboardStore store, long intervalMs) {
        this.store = store;
        this.intervalMs = Math.max(200, intervalMs);
    }

    /** Why the watcher is not running, or null when it is. */
    public String unavailable() { return unavailable; }

    /** How many distinct clipboard values were handed to the history since the app started. */
    public int seen() { return seen; }

    public boolean running() { return exec != null && !exec.isShutdown(); }

    /** Starts polling. Returns false when this machine has no clipboard to poll. */
    public synchronized boolean start() {
        if (running()) return true;
        if (GraphicsEnvironment.isHeadless()) {
            unavailable = "This machine has no display session, so the clipboard cannot be read.";
            Log.warn("clipboard watcher not started: headless");
            return false;
        }
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard();
        } catch (Throwable t) {
            unavailable = "The system clipboard is not available in this session.";
            Log.warn("clipboard watcher not started: " + Log.describe(t));
            return false;
        }
        unavailable = null;
        exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ryxo-clipboard");
            t.setDaemon(true);
            return t;
        });
        exec.scheduleWithFixedDelay(this::poll, intervalMs, intervalMs, TimeUnit.MILLISECONDS);
        return true;
    }

    public synchronized void stop() {
        if (exec != null) { exec.shutdownNow(); exec = null; }
    }

    /** Reads the clipboard once. Public so a test or a manual refresh can use the same path the timer uses. */
    public String pollOnce() {
        String text = read();
        if (text == null || text.isBlank()) return null;
        if (text.equals(last)) return null;
        last = text;
        seen++;
        store.add(text);
        return text;
    }

    private void poll() {
        try { pollOnce(); } catch (Throwable t) { Log.warn("clipboard poll failed: " + Log.describe(t)); }
    }

    private String read() {
        try {
            Clipboard c = Toolkit.getDefaultToolkit().getSystemClipboard();
            if (c == null || !c.isDataFlavorAvailable(DataFlavor.stringFlavor)) return null;
            Object o = c.getData(DataFlavor.stringFlavor);
            return o instanceof String ? (String) o : null;
        } catch (IllegalStateException busy) {
            return null; // another application is holding the clipboard; the next poll will see it
        } catch (Throwable t) {
            return null;
        }
    }
}
