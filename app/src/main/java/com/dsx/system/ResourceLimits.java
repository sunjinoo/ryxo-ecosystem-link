package com.dsx.system;

import com.dsx.core.Settings;

/**
 * The limits this machine is allowed to spend on the heavy parts of the product.
 *
 * <p>Three of them, each enforced where the cost is actually paid rather than only displayed: memory for an
 * engine, how many downloads may run at once, and how many threads a model may use. A limit of zero means no
 * limit, and every refusal carries the reason and the number.
 */
public final class ResourceLimits {

    public static final String MEMORY = "limits.memoryMb";
    public static final String DOWNLOADS = "limits.downloads";
    public static final String THREADS = "limits.threads";

    private final Settings settings;

    public ResourceLimits(Settings settings) {
        this.settings = settings;
    }

    public int memoryMb() { return Math.max(0, settings.getInt(MEMORY, 0)); }
    public int downloads() { return Math.max(1, settings.getInt(DOWNLOADS, 2)); }
    public int threads() { return Math.max(0, settings.getInt(THREADS, 0)); }

    public void setMemoryMb(int mb) { settings.set(MEMORY, Math.max(0, mb)); settings.save(); }
    public void setDownloads(int n) { settings.set(DOWNLOADS, Math.max(1, Math.min(8, n))); settings.save(); }
    public void setThreads(int n) { settings.set(THREADS, Math.max(0, Math.min(64, n))); settings.save(); }

    /** The threads a model may use: the limit when one is set, otherwise every processor. */
    public int threadsForModel() {
        int all = Runtime.getRuntime().availableProcessors();
        int limit = threads();
        return limit == 0 ? all : Math.min(all, limit);
    }

    /** How many downloads may run together, never more than the limit and never fewer than one. */
    public int downloadsAllowed(int wanted) {
        return Math.max(1, Math.min(wanted, downloads()));
    }
}
