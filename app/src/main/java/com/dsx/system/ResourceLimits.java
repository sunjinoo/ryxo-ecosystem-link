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

    /**
     * The smallest memory cap that can work. The model file alone is 522 MB, and the program that runs it needs room
     * for the context and its own buffers beside the weights, so a cap under a gigabyte cannot load the model at all.
     * A smaller number is raised to this, on the way in and on the way out, so no page and no old settings file can
     * leave a person with a cap that makes every turn fail.
     */
    public static final int MEMORY_FLOOR_MB = 1024;

    private final Settings settings;

    public ResourceLimits(Settings settings) {
        this.settings = settings;
    }

    /** The memory cap in force: zero for none, and never a number below the floor. */
    public int memoryMb() {
        int saved = Math.max(0, settings.getInt(MEMORY, 0));
        return saved > 0 && saved < MEMORY_FLOOR_MB ? MEMORY_FLOOR_MB : saved;
    }
    public int downloads() { return Math.max(1, settings.getInt(DOWNLOADS, 2)); }
    public int threads() { return Math.max(0, settings.getInt(THREADS, 0)); }

    /** Writes the cap, raising anything below the floor to it rather than storing a number that cannot work. */
    public void setMemoryMb(int mb) {
        settings.set(MEMORY, mb <= 0 ? 0 : Math.max(mb, MEMORY_FLOOR_MB));
        settings.save();
    }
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
