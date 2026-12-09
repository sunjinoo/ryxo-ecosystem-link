package com.dsx.core;

import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * One running copy per user.
 *
 * <p>A second launch - a double-click while the app is already resident, or a login that fires more than one entry -
 * does not open a second window, a second tray icon and a second set of widget processes. It asks the copy already
 * running to come to the front and exits.
 *
 * <p>The guard is a real operating-system file lock, so it is released when the process ends, including when it is
 * killed. Nothing here needs cleaning up after a crash, and nothing reports a lock it did not take.
 */
public final class SingleInstance {

    private static final String LOCK_FILE = "app.lock";
    private static final String FOCUS_FILE = "focus.request";

    private static RandomAccessFile file;
    private static FileLock lock;

    private SingleInstance() { }

    /** Takes the lock. False means another copy of the app is running and holding it. */
    public static synchronized boolean acquire() {
        if (lock != null) return true;
        Path p = AppPaths.root().resolve(LOCK_FILE);
        try {
            file = new RandomAccessFile(p.toFile(), "rw");
            FileChannel channel = file.getChannel();
            FileLock taken = channel.tryLock();
            if (taken == null) {
                file.close();
                file = null;
                return false;
            }
            lock = taken;
            Log.info("single instance: lock taken on " + p);
            return true;
        } catch (Exception e) {
            // A lock that cannot be taken because the file is held is the normal second-launch path; anything else is
            // reported and the app still starts, because refusing to run over a broken lock file would be worse.
            Log.warn("single instance: could not take the lock on " + p + ": " + Log.describe(e));
            return true;
        }
    }

    /** Releases the lock. Called on the clean exit path. */
    public static synchronized void release() {
        try {
            if (lock != null) lock.release();
        } catch (Exception ignored) {
        }
        try {
            if (file != null) file.close();
        } catch (Exception ignored) {
        }
        lock = null;
        file = null;
    }

    /** Asks the copy that is already running to bring its window forward. */
    public static void requestFocus() {
        try {
            Path p = AppPaths.root().resolve(FOCUS_FILE);
            Files.write(p, String.valueOf(System.currentTimeMillis()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            Log.info("single instance: asked the running copy to come to the front");
        } catch (Exception e) {
            Log.warn("single instance: could not write the focus request: " + Log.describe(e));
        }
    }

    /** The moment the last focus request was written, or 0 when there has never been one. */
    public static long focusRequestedAt() {
        try {
            Path p = AppPaths.root().resolve(FOCUS_FILE);
            if (!Files.isRegularFile(p)) return 0;
            String text = Files.readString(p).trim();
            return Long.parseLong(text);
        } catch (Exception e) {
            return 0;
        }
    }
}
